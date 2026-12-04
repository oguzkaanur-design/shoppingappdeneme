package com.shoppingapp.data.pantry

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.shoppingapp.data.backup.BackupManager
import com.shoppingapp.data.dao.ShoppingDao
import com.shoppingapp.data.local.SeedState
import com.shoppingapp.data.local.ShoppingDatabase
import com.shoppingapp.data.model.Product
import com.shoppingapp.data.repository.ShoppingRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Kiler miktarının SQL'de atomik artırıldığını doğrular: mevcut satıra ekleme,
 * ilk kaydın oluşturulması, aynı ürüne eşzamanlı güncellemeler, sıfır/negatif
 * miktarlar ve ürün başına tek satır garantisi. Veritabanı bellek içidir;
 * kullanıcı verisine dokunulmaz.
 */
@RunWith(AndroidJUnit4::class)
class PantryQuantityTest {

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
            repository = ShoppingRepository(
                shoppingDao = dao,
                database = db,
                seedState = SeedState(context),
                backupManager = BackupManager(context, db, dao, db.flyerListDao())
            )
        }
    }

    @After
    fun tearDown() {
        if (::db.isInitialized) db.close()
    }

    @Test
    fun addsToExistingRowWithoutReplacingItAndKeepsExpiry() {
        runBlocking {
            val milk = product("Süt")
            repository.addPantryItemForProduct(milk.id, 2.0, 1.0, expiryDate = 111L)
            val before = dao.getPantryItemForProduct(milk.id)!!

            val returnedId = repository.addPantryItemForProduct(
                productId = milk.id,
                quantity = 3.0,
                minThreshold = 2.0
            )

            val after = dao.getPantryItemForProduct(milk.id)!!
            assertEquals("Satır kimliği değişmemeli", before.id, after.id)
            assertEquals("Aynı satır dönmeli", after.id, returnedId)
            assertEquals(5.0, after.currentQuantity, EPS)
            assertEquals("Eşik güncellenmeli", 2.0, after.minThreshold, EPS)
            assertEquals("Tarih verilmediyse mevcut tarih korunmalı", 111L, after.expiryDate)

            // Yeni tarih verilirse mevcut tarihin üzerine yazılmalı.
            repository.addPantryItemForProduct(milk.id, 1.0, 2.0, expiryDate = 222L)
            val replaced = dao.getPantryItemForProduct(milk.id)!!
            assertEquals(6.0, replaced.currentQuantity, EPS)
            assertEquals("Verilen yeni tarih yazılmalı", 222L, replaced.expiryDate)
            assertEquals("Kopya satır oluşmamalı", 1, dao.getPantryRowsOnce().size)
        }
    }

    @Test
    fun firstAddCreatesTheRowWithTheGivenValues() {
        runBlocking {
            val milk = product("Süt")

            val id = repository.addPantryItemForProduct(
                productId = milk.id,
                quantity = 2.5,
                minThreshold = 1.0,
                expiryDate = 123L
            )

            val row = dao.getPantryItemForProduct(milk.id)!!
            assertEquals("Oluşturulan satırın kimliği dönmeli", row.id, id)
            assertEquals(2.5, row.currentQuantity, EPS)
            assertEquals(1.0, row.minThreshold, EPS)
            assertEquals(123L, row.expiryDate)
            assertEquals(1, dao.getPantryRowsOnce().size)

            // Sonraki ekleme aynı satırı artırmalı.
            repository.addPantryItemForProduct(milk.id, 0.5, 0.5)
            val after = dao.getPantryItemForProduct(milk.id)!!
            assertEquals(row.id, after.id)
            assertEquals(3.0, after.currentQuantity, EPS)
            assertEquals(0.5, after.minThreshold, EPS)
            assertEquals("Tarih korunmalı", 123L, after.expiryDate)
        }
    }

    @Test
    fun concurrentAddsToTheSameProductDoNotLoseUpdates() {
        runBlocking {
            withTimeout(60_000) {
                val milk = product("Süt")
                repository.addPantryItemForProduct(milk.id, 5.0, 1.0)

                val adds = 32
                coroutineScope {
                    (1..adds).map {
                        async(Dispatchers.IO) {
                            repository.addPantryItemForProduct(milk.id, 1.0, 1.0)
                        }
                    }.awaitAll()
                }

                val row = dao.getPantryItemForProduct(milk.id)!!
                assertEquals(
                    "Eşzamanlı artırmaların hiçbiri kaybolmamalı",
                    5.0 + adds,
                    row.currentQuantity,
                    EPS
                )
                assertEquals("Kopya satır oluşmamalı", 1, dao.getPantryRowsOnce().size)
            }
        }
    }

    @Test
    fun concurrentFirstAddsCreateExactlyOneRow() {
        runBlocking {
            withTimeout(60_000) {
                val bread = product("Ekmek")

                val adds = 16
                coroutineScope {
                    (1..adds).map {
                        async(Dispatchers.IO) {
                            repository.addPantryItemForProduct(bread.id, 1.0, 1.0)
                        }
                    }.awaitAll()
                }

                val row = dao.getPantryItemForProduct(bread.id)!!
                assertEquals(
                    "İlk eşzamanlı eklemelerin toplamı korunmalı",
                    adds.toDouble(),
                    row.currentQuantity,
                    EPS
                )
                assertEquals("Tek satır kalmalı", 1, dao.getPantryRowsOnce().size)
            }
        }
    }

    @Test
    fun zeroAndNegativeAmountsNeverReduceStock() {
        runBlocking {
            val milk = product("Süt")
            repository.addPantryItemForProduct(milk.id, 4.0, 1.0, expiryDate = 111L)

            // Sıfır: miktar değişmez, eşik güncellenir (kiler ekranındaki eşik düzenlemesi).
            repository.addPantryItemForProduct(milk.id, 0.0, 2.0)
            var row = dao.getPantryItemForProduct(milk.id)!!
            assertEquals(4.0, row.currentQuantity, EPS)
            assertEquals(2.0, row.minThreshold, EPS)
            assertEquals(111L, row.expiryDate)

            // Negatif: stoğu azaltmamalı.
            repository.addPantryItemForProduct(milk.id, -3.0, 1.0)
            row = dao.getPantryItemForProduct(milk.id)!!
            assertEquals("Negatif miktar stoğu azaltmamalı", 4.0, row.currentQuantity, EPS)
            assertEquals(1.0, row.minThreshold, EPS)

            // Sıfır ile ilk kayıt: miktar 0, negatif asla kayda geçmez.
            val bread = product("Ekmek")
            repository.addPantryItemForProduct(bread.id, 0.0, 0.5)
            assertEquals(0.0, dao.getPantryItemForProduct(bread.id)!!.currentQuantity, EPS)

            val water = product("Su")
            repository.addPantryItemForProduct(water.id, -5.0, 0.0)
            assertEquals(
                "Negatif miktar kayda geçmemeli",
                0.0,
                dao.getPantryItemForProduct(water.id)!!.currentQuantity,
                EPS
            )
        }
    }

    @Test
    fun schemaRejectsASecondRowForTheSameProduct() {
        runBlocking {
            val milk = product("Süt")
            repository.addPantryItemForProduct(milk.id, 1.0, 0.0)

            val duplicate = runCatching {
                db.openHelper.writableDatabase.execSQL(
                    "INSERT INTO pantry_items (productId, currentQuantity, minThreshold, expiryDate) " +
                        "VALUES (?, 1.0, 0.0, NULL)",
                    arrayOf<Any?>(milk.id)
                )
            }.exceptionOrNull()

            assertTrue(
                "Aynı ürün için ikinci satır yazılamamalı, gelen: $duplicate",
                duplicate is SQLiteConstraintException
            )
        }
    }

    // ---- Yardımcılar ----

    private suspend fun product(name: String): Product {
        val product = Product(
            name = name,
            barcode = "PANTRY_TEST_${System.nanoTime()}_${barcodeSeq++}",
            categoryId = 1,
            unit = "Adet",
            defaultStoreId = 1,
            priceEuro = 0.0
        )
        return product.copy(id = dao.insertProduct(product))
    }

    private companion object {
        const val EPS = 0.001
    }
}
