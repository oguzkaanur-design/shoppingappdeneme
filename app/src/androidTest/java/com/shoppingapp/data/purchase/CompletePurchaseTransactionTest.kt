package com.shoppingapp.data.purchase

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.shoppingapp.data.backup.BackupManager
import com.shoppingapp.data.dao.ShoppingDao
import com.shoppingapp.data.local.SeedState
import com.shoppingapp.data.local.ShoppingDatabase
import com.shoppingapp.data.model.ListItem
import com.shoppingapp.data.model.PantryItem
import com.shoppingapp.data.model.Product
import com.shoppingapp.data.model.PurchaseHistoryItem
import com.shoppingapp.data.model.Store
import com.shoppingapp.data.repository.PurchaseLine
import com.shoppingapp.data.repository.ShoppingRepository
import com.shoppingapp.feature.receipt.ReceiptLine
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Alışveriş tamamlamanın tek bir Room transaction'ı olduğunu doğrular: normal
 * akış, çok ürünlü akış, yarıda kalan işlemin rollback'i, fişten tamamlama ve
 * geçmiş/kiler/liste tutarlılığı. Veritabanı bellek içidir; kullanıcı verisine
 * dokunulmaz.
 */
@RunWith(AndroidJUnit4::class)
class CompletePurchaseTransactionTest {

    private lateinit var context: Context
    private lateinit var db: ShoppingDatabase
    private lateinit var dao: ShoppingDao
    private lateinit var repository: ShoppingRepository
    private var barcodeSeq = 0

    @Before
    fun setUp() {
        runBlocking {
            context = ApplicationProvider.getApplicationContext()
            db = Room.inMemoryDatabaseBuilder(context, ShoppingDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            dao = db.shoppingDao()
            repository = repositoryWith(dao)
            dao.insertStore(
                Store(id = STORE_ID, name = "Rewe", colorHex = "#E2001A", aisleOrderJson = "[]")
            )
        }
    }

    @After
    fun tearDown() {
        if (::db.isInitialized) db.close()
    }

    @Test
    fun normalCompletionWritesHistoryUpdatesPriceIncreasesPantryAndClearsList() {
        runBlocking {
            val milk = product("Süt", price = 0.99)
            pantry(milk.id, current = 1.0)
            listItem(milk.id, quantity = 2.0)

            val receipt = repository.completePurchase(
                lines = listOf(line(milk.id, quantity = 2.0, unitPrice = 1.09, pfand = 0.25)),
                storeId = STORE_ID
            )

            assertEquals(2.18, receipt.total, EPS)
            assertEquals(0.50, receipt.pfand, EPS)
            assertEquals(2, receipt.itemCount)
            assertEquals("Rewe", receipt.storeName)

            val history = dao.getPurchaseHistoryOnce().single()
            assertEquals(STORE_ID, history.storeId)
            assertEquals(2.18, history.totalAmount, EPS)
            assertEquals(0.50, history.pfandTotal, EPS)

            val item = dao.getPurchaseHistoryItemsOnce().single()
            assertEquals(history.id, item.historyId)
            assertEquals(milk.id, item.productId)
            assertEquals(1.09, item.priceEuro, EPS)
            assertEquals(2.0, item.quantity, EPS)

            assertEquals("Ürün fiyatı girilen fiyatla güncellenmeli", 1.09, dao.getProductById(milk.id)!!.priceEuro, EPS)
            assertEquals("Kiler stoğu satın alınan adet kadar artmalı", 3.0, pantryOf(milk.id)!!.currentQuantity, EPS)
            assertTrue("Liste temizlenmeli", dao.getAllListItemsOnce().isEmpty())
        }
    }

    @Test
    fun multipleProductsAreRecordedUnderOneHistoryTogetherWithTheirPricesAndPantry() {
        runBlocking {
            val milk = product("Süt", price = 0.99)
            val bread = product("Ekmek", price = 1.49)
            val water = product("Su", price = 0.59)
            pantry(milk.id, current = 2.0)
            pantry(water.id, current = 1.0)
            listItem(milk.id, quantity = 3.0)
            listItem(bread.id, quantity = 1.0)
            listItem(water.id, quantity = 6.0)

            val receipt = repository.completePurchase(
                lines = listOf(
                    line(milk.id, quantity = 3.0, unitPrice = 1.05),
                    line(bread.id, quantity = 1.0, unitPrice = 1.59),
                    line(water.id, quantity = 6.0, unitPrice = 0.0, pfand = 0.25)
                ),
                storeId = STORE_ID
            )

            val history = dao.getPurchaseHistoryOnce().single()
            val items = dao.getPurchaseHistoryItemsOnce()
            assertEquals(3, items.size)
            assertTrue("Tüm satırlar tek geçmişe bağlı olmalı", items.all { it.historyId == history.id })
            assertEquals(10.0, items.sumOf { it.quantity }, EPS)
            assertEquals(4.74, receipt.total, EPS)
            assertEquals(1.50, receipt.pfand, EPS)

            assertEquals(1.05, dao.getProductById(milk.id)!!.priceEuro, EPS)
            assertEquals(1.59, dao.getProductById(bread.id)!!.priceEuro, EPS)
            assertEquals(
                "Fiyatı 0 olan satır ürün fiyatını değiştirmemeli",
                0.59,
                dao.getProductById(water.id)!!.priceEuro,
                EPS
            )

            assertEquals("Kilerdeki kayıt satın alınan adet kadar artmalı", 5.0, pantryOf(milk.id)!!.currentQuantity, EPS)
            assertEquals(7.0, pantryOf(water.id)!!.currentQuantity, EPS)
            assertNull("Kilerde kaydı olmayan ürün kendiliğinden eklenmemeli", pantryOf(bread.id))
            assertTrue(dao.getAllListItemsOnce().isEmpty())
        }
    }

    @Test
    fun failureMidwayRollsBackHistoryPricesPantryAndKeepsTheList() {
        runBlocking {
            val milk = product("Süt", price = 0.99)
            val bread = product("Ekmek", price = 1.49)
            val water = product("Su", price = 0.59)
            pantry(milk.id, current = 2.0)
            listItem(milk.id, quantity = 1.0)
            listItem(bread.id, quantity = 2.0)
            listItem(water.id, quantity = 3.0)

            // İkinci geçmiş satırı yazılırken hata: birinci satırın fiyat/kiler
            // güncellemesi de geri alınmalı.
            val failingDao = object : ShoppingDao by dao {
                private var inserted = 0

                override suspend fun insertPurchaseHistoryItem(item: PurchaseHistoryItem): Long {
                    inserted += 1
                    if (inserted == 2) error("Test: ikinci geçmiş satırı yazılamadı")
                    return dao.insertPurchaseHistoryItem(item)
                }
            }
            val failingRepository = repositoryWith(failingDao)

            val result = runCatching {
                failingRepository.completePurchase(
                    lines = listOf(
                        line(milk.id, quantity = 1.0, unitPrice = 2.00),
                        line(bread.id, quantity = 2.0, unitPrice = 3.00),
                        line(water.id, quantity = 3.0, unitPrice = 4.00)
                    ),
                    storeId = STORE_ID
                )
            }

            assertTrue("İşlem başarısız olmalı", result.isFailure)
            assertTrue("Geçmiş kaydı kalmamalı", dao.getPurchaseHistoryOnce().isEmpty())
            assertTrue("Geçmiş satırı kalmamalı", dao.getPurchaseHistoryItemsOnce().isEmpty())
            assertEquals("Ürün fiyatı değişmemeli", 0.99, dao.getProductById(milk.id)!!.priceEuro, EPS)
            assertEquals("Ürün fiyatı değişmemeli", 1.49, dao.getProductById(bread.id)!!.priceEuro, EPS)
            assertEquals("Kiler miktarı değişmemeli", 2.0, pantryOf(milk.id)!!.currentQuantity, EPS)
            assertEquals("Liste korunmalı", 3, dao.getAllListItemsOnce().size)
        }
    }

    @Test
    fun failureAtTheLastStepRollsBackEverythingAndKeepsTheList() {
        runBlocking {
            val milk = product("Süt", price = 0.99)
            val bread = product("Ekmek", price = 1.49)
            pantry(milk.id, current = 2.0)
            listItem(milk.id, quantity = 1.0)
            listItem(bread.id, quantity = 2.0)

            // Tüm satırlar yazıldıktan sonra son adım (listeyi temizleme) hata
            // verirse geçmiş, fiyatlar ve kiler de geri alınmalı; liste korunmalı.
            val failingDao = object : ShoppingDao by dao {
                override suspend fun clearAllListItems(): Unit =
                    error("Test: liste temizlenemedi")
            }
            val failingRepository = repositoryWith(failingDao)

            val result = runCatching {
                failingRepository.completePurchase(
                    lines = listOf(
                        line(milk.id, quantity = 1.0, unitPrice = 2.00),
                        line(bread.id, quantity = 2.0, unitPrice = 3.00)
                    ),
                    storeId = STORE_ID
                )
            }

            assertTrue("İşlem başarısız olmalı", result.isFailure)
            assertTrue("Geçmiş kaydı kalmamalı", dao.getPurchaseHistoryOnce().isEmpty())
            assertTrue("Geçmiş satırı kalmamalı", dao.getPurchaseHistoryItemsOnce().isEmpty())
            assertEquals("Ürün fiyatı değişmemeli", 0.99, dao.getProductById(milk.id)!!.priceEuro, EPS)
            assertEquals("Kiler miktarı değişmemeli", 2.0, pantryOf(milk.id)!!.currentQuantity, EPS)
            assertEquals("Liste olduğu gibi kalmalı", 2, dao.getAllListItemsOnce().size)
        }
    }

    @Test
    fun receiptCompletionCreatesMissingProductsAndUsesTheSameSafeOperation() {
        runBlocking {
            val milk = product("Milk", price = 0.79)
            pantry(milk.id, current = 1.0)
            listItem(milk.id, quantity = 1.0)

            val receipt = repository.completePurchaseFromReceipt(
                lines = listOf(
                    ReceiptLine(name = "Milk", quantity = 2.0, unitPrice = 0.89),
                    ReceiptLine(name = "Bread", quantity = 1.0, unitPrice = 1.99)
                ),
                storeId = STORE_ID
            )

            val history = dao.getPurchaseHistoryOnce().single()
            val items = dao.getPurchaseHistoryItemsOnce()
            assertEquals(2, items.size)
            assertTrue(items.all { it.historyId == history.id })
            assertEquals(3.77, receipt.total, EPS)
            assertEquals(3, receipt.itemCount)

            val bread = dao.findProductByName("Bread")
            assertNotNull("Fişteki yeni ürün oluşturulmalı", bread)
            assertEquals(1.99, bread!!.priceEuro, EPS)
            assertEquals("Var olan ürünün fiyatı fiş fiyatıyla güncellenmeli", 0.89, dao.getProductById(milk.id)!!.priceEuro, EPS)
            assertEquals("Kilerdeki ürün fiş adedi kadar artmalı", 3.0, pantryOf(milk.id)!!.currentQuantity, EPS)
            assertNull("Fişteki yeni ürün kilere kendiliğinden eklenmemeli", pantryOf(bread.id))
            assertTrue(dao.getAllListItemsOnce().isEmpty())
        }
    }

    @Test
    fun failedReceiptCompletionLeavesNoProductAndNoHistory() {
        runBlocking {
            val milk = product("Milk", price = 0.79)
            listItem(milk.id, quantity = 1.0)
            val failingDao = object : ShoppingDao by dao {
                override suspend fun insertPurchaseHistoryItem(item: PurchaseHistoryItem): Long =
                    error("Test: fiş kaydı yarıda kaldı")
            }
            val failingRepository = repositoryWith(failingDao)

            val result = runCatching {
                failingRepository.completePurchaseFromReceipt(
                    lines = listOf(ReceiptLine(name = "Brand New Item", quantity = 1.0, unitPrice = 2.5)),
                    storeId = STORE_ID
                )
            }

            assertTrue(result.isFailure)
            assertNull("Yeni ürün oluşmamalı", dao.findProductByName("Brand New Item"))
            assertTrue("Geçmiş kaydı kalmamalı", dao.getPurchaseHistoryOnce().isEmpty())
            assertTrue("Geçmiş satırı kalmamalı", dao.getPurchaseHistoryItemsOnce().isEmpty())
            assertEquals("Liste korunmalı", 1, dao.getAllListItemsOnce().size)
        }
    }

    @Test
    fun historyPantryAndListStayConsistentAcrossConsecutivePurchases() {
        runBlocking {
            val milk = product("Süt", price = 0.99)
            pantry(milk.id, current = 1.0)
            listItem(milk.id, quantity = 2.0)

            repository.completePurchase(
                lines = listOf(line(milk.id, quantity = 2.0, unitPrice = 1.09)),
                storeId = STORE_ID
            )
            listItem(milk.id, quantity = 1.0)
            repository.completePurchase(
                lines = listOf(line(milk.id, quantity = 1.0, unitPrice = 1.19)),
                storeId = STORE_ID
            )

            val history = dao.getPurchaseHistoryOnce().sortedBy { it.purchaseDate }
            val items = dao.getPurchaseHistoryItemsOnce()
            assertEquals(2, history.size)
            assertEquals(2, items.size)
            assertEquals("Her alışveriş kendi geçmiş kaydını almalı", 2, items.map { it.historyId }.distinct().size)
            items.forEach { item ->
                assertTrue("Satır var olan bir geçmişe bağlı olmalı", history.any { it.id == item.historyId })
            }
            assertEquals(
                "Geçmiş toplamları satırlarla aynı olmalı",
                items.sumOf { it.priceEuro * it.quantity },
                history.sumOf { it.totalAmount },
                EPS
            )
            assertEquals("Kiler iki alışverişin toplamı kadar artmalı", 4.0, pantryOf(milk.id)!!.currentQuantity, EPS)
            assertEquals("Son fiyat geçerli olmalı", 1.19, dao.getProductById(milk.id)!!.priceEuro, EPS)
            assertTrue("Liste her tamamlamadan sonra boş olmalı", dao.getAllListItemsOnce().isEmpty())
        }
    }

    // ---- Yardımcılar ----

    private fun repositoryWith(dao: ShoppingDao) = ShoppingRepository(
        shoppingDao = dao,
        database = db,
        seedState = SeedState(context),
        backupManager = BackupManager(context, db, dao, db.flyerListDao())
    )

    private suspend fun product(name: String, price: Double): Product {
        val product = Product(
            name = name,
            barcode = "TEST_${System.nanoTime()}_${barcodeSeq++}",
            categoryId = 1,
            unit = "Adet",
            defaultStoreId = STORE_ID,
            priceEuro = price
        )
        return product.copy(id = dao.insertProduct(product))
    }

    private suspend fun listItem(productId: Long, quantity: Double): Long =
        dao.insertListItem(
            ListItem(
                productId = productId,
                storeId = STORE_ID,
                quantity = quantity,
                isPurchased = false,
                addedAt = 1L
            )
        )

    private suspend fun pantry(productId: Long, current: Double) {
        dao.insertPantryItem(
            PantryItem(
                productId = productId,
                currentQuantity = current,
                minThreshold = 0.0,
                expiryDate = null
            )
        )
    }

    private suspend fun pantryOf(productId: Long): PantryItem? =
        dao.getPantryItemForProduct(productId)

    private fun line(
        productId: Long,
        quantity: Double,
        unitPrice: Double,
        pfand: Double = 0.0
    ) = PurchaseLine(
        listItemId = 0L,
        productId = productId,
        quantity = quantity,
        unitPrice = unitPrice,
        pfandPerUnit = pfand
    )

    private companion object {
        const val STORE_ID = 1L
        const val EPS = 0.001
    }
}
