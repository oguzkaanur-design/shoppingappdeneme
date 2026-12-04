package com.shoppingapp.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.shoppingapp.di.DatabaseModule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Güncellemelerde kullanıcı verisinin korunduğunu kanıtlayan geçiş testleri.
 *
 * Testler üretim yapılandırmasını ([DatabaseModule.buildDatabase]) kullanır; yani
 * `fallbackToDestructiveMigration()` geri eklenirse bu testler kırılır.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        ShoppingDatabase::class.java
    )

    private val context: Context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    private val allTestDbs = listOf(
        DB_FROM_V10,
        DB_FROM_V9,
        DB_FROM_V8,
        DB_FROM_V7,
        DB_FROM_V6,
        DB_FROM_V5,
        DB_FROM_V3,
        DB_FROM_V2,
        DB_UNKNOWN_VERSION
    )

    @After
    fun tearDown() {
        allTestDbs.forEach(::deleteDatabase)
    }

    /**
     * v3'ten yükseltme: ürünler, liste ve Pfand kayıtları yerinde kalır; yeni `priceEuro`
     * kolonu varsayılan 0 ile gelir.
     */
    @Test
    fun v3tenV4eGecisVeriyiKorur() {
        deleteDatabase(DB_FROM_V3)

        helper.createDatabase(DB_FROM_V3, 3).use { db ->
            db.execSQL(
                "INSERT INTO categories (id, nameDe, nameTr, iconName, colorHex) " +
                    "VALUES (1, 'Obst', 'Meyve', 'apple', '#FF0000')"
            )
            db.execSQL(
                "INSERT INTO stores (id, name, colorHex, aisleOrderJson) " +
                    "VALUES (1, 'Rewe', '#00FF00', '[]')"
            )
            db.execSQL(
                "INSERT INTO products (id, name, barcode, categoryId, imageUrl, unit, defaultStoreId, pfandAmount) " +
                    "VALUES (1, 'Milch', '4001234567890', 1, NULL, 'L', 1, 0.25)"
            )
            db.execSQL(
                "INSERT INTO list_items (id, productId, storeId, quantity, isPurchased, addedAt) " +
                    "VALUES (1, 1, 1, 2.0, 0, 1234)"
            )
            db.execSQL(
                "INSERT INTO pfand_entries (id, label, unitAmount, quantity, createdAt, isReturned) " +
                    "VALUES (1, 'Flaschen', 0.25, 4, 555, 0)"
            )
        }

        // Geçişler sonucunda şema v4 şemasıyla birebir eşleşmeli.
        helper.runMigrationsAndValidate(DB_FROM_V3, 4, true, AppMigrations.MIGRATION_3_4)

        val database = DatabaseModule.buildDatabase(context, DB_FROM_V3)
        try {
            val dao = database.shoppingDao()
            runBlocking {
                val product = dao.getProductById(1)
                assertNotNull("Ürün güncellemede kaybolmamalı", product)
                assertEquals("Milch", product!!.name)
                assertEquals("Barkod korunmalı", "4001234567890", product.barcode)
                assertEquals("Yeni kolon varsayılan 0 ile gelmeli", 0.0, product.priceEuro, 0.0001)

                assertEquals("Liste satırı korunmalı", 1, dao.getActiveListItemsFlow().first().size)
                assertEquals("Pfand kaydı korunmalı", 1, dao.getPendingPfand().first().size)
                assertEquals("Kategori korunmalı", 1, dao.getAllCategories().first().size)
                assertEquals("Market korunmalı", 1, dao.getAllStores().first().size)
            }
        } finally {
            database.close()
        }
    }

    /**
     * v5'ten yükseltme: cebim tablosu eklenir; liste, Pfand ve fırsat ürünleri yerinde kalır.
     */
    @Test
    fun v5tenV6eGecisVeriyiKorurVeCebimTablosunuEkler() {
        deleteDatabase(DB_FROM_V5)

        helper.createDatabase(DB_FROM_V5, 5).use { db ->
            db.execSQL(
                "INSERT INTO categories (id, nameDe, nameTr, iconName, colorHex) " +
                    "VALUES (1, 'Obst', 'Meyve', 'apple', '#FF0000')"
            )
            db.execSQL(
                "INSERT INTO stores (id, name, colorHex, aisleOrderJson) " +
                    "VALUES (1, 'Rewe', '#00FF00', '[]')"
            )
            db.execSQL(
                "INSERT INTO products (id, name, barcode, categoryId, imageUrl, unit, defaultStoreId, pfandAmount, priceEuro) " +
                    "VALUES (1, 'Milch', '4001234567890', 1, NULL, 'L', 1, 0.25, 1.19)"
            )
            db.execSQL(
                "INSERT INTO pfand_entries (id, label, unitAmount, quantity, createdAt, isReturned) " +
                    "VALUES (1, 'Flaschen', 0.25, 4, 555, 0)"
            )
        }

        helper.runMigrationsAndValidate(DB_FROM_V5, 6, true, AppMigrations.MIGRATION_5_6)

        val database = DatabaseModule.buildDatabase(context, DB_FROM_V5)
        try {
            val dao = database.shoppingDao()
            runBlocking {
                assertEquals("Ürün korunmalı", "Milch", dao.getProductById(1)?.name)
                assertEquals("Pfand korunmalı", 1, dao.getPendingPfand().first().size)
            }
        } finally {
            database.close()
        }
    }

    /**
     * v6'dan yükseltme: indeksler eklenir, tüm tablolardaki kullanıcı verisi yerinde kalır.
     */
    @Test
    fun v6danV7yeGecisVeriyiKorurVeIndeksleriEkler() {
        deleteDatabase(DB_FROM_V6)

        helper.createDatabase(DB_FROM_V6, 6).use { db ->
            db.execSQL(
                "INSERT INTO categories (id, nameDe, nameTr, iconName, colorHex) " +
                    "VALUES (1, 'Obst', 'Meyve', 'apple', '#FF0000')"
            )
            db.execSQL(
                "INSERT INTO stores (id, name, colorHex, aisleOrderJson) " +
                    "VALUES (1, 'Rewe', '#00FF00', '[]')"
            )
            db.execSQL(
                "INSERT INTO products (id, name, barcode, categoryId, imageUrl, unit, defaultStoreId, pfandAmount, priceEuro) " +
                    "VALUES (1, 'Milch', '4001234567890', 1, NULL, 'L', 1, 0.25, 1.19)"
            )
            db.execSQL(
                "INSERT INTO list_items (id, productId, storeId, quantity, isPurchased, addedAt) " +
                    "VALUES (1, 1, 1, 2.0, 0, 1234)"
            )
            db.execSQL(
                "INSERT INTO pantry_items (id, productId, currentQuantity, minThreshold, expiryDate) " +
                    "VALUES (1, 1, 3.0, 1.0, NULL)"
            )
            db.execSQL(
                "INSERT INTO purchase_history (id, storeId, totalAmount, pfandTotal, purchaseDate) " +
                    "VALUES (1, 1, 2.38, 0.0, 5000)"
            )
            db.execSQL(
                "INSERT INTO purchase_history_items (id, historyId, productId, priceEuro, quantity) " +
                    "VALUES (1, 1, 1, 1.19, 2.0)"
            )
            db.execSQL(
                "INSERT INTO pfand_entries (id, label, unitAmount, quantity, createdAt, isReturned) " +
                    "VALUES (1, 'Flaschen', 0.25, 4, 555, 0)"
            )
            db.execSQL(
                "INSERT INTO money_entries (id, account, amount, note, createdAt) " +
                    "VALUES (1, 'CASH', 12.5, 'harçlık', 999)"
            )
            db.execSQL(
                "INSERT INTO flyer_list_items (id, offerId, storeName, storeColor, productName, description, " +
                    "unitPrice, quantity, imagePath, validFromEpochMs, validToEpochMs, addedAt) " +
                    "VALUES (1, 42, 'PENNY', 1, 'Kaffee', '', 3.99, 1, NULL, 100, 200, 150)"
            )
        }

        // Şema doğrulaması indeksleri de kapsar; veri korunumu aşağıda ayrıca okunur.
        helper.runMigrationsAndValidate(DB_FROM_V6, 7, true, AppMigrations.MIGRATION_6_7)

        val database = DatabaseModule.buildDatabase(context, DB_FROM_V6)
        try {
            val dao = database.shoppingDao()
            runBlocking {
                assertEquals("Ürün korunmalı", "Milch", dao.getProductByBarcode("4001234567890")?.name)
                assertEquals("Liste satırı korunmalı", 1, dao.getActiveListItemsFlow().first().size)
                assertEquals("Kiler korunmalı", 1, dao.getPantryRowsOnce().size)
                assertEquals("Pfand korunmalı", 1, dao.getPendingPfand().first().size)
                assertEquals("Geçmiş korunmalı", 1, dao.getHistoryLines().first().size)
            }
        } finally {
            database.close()
        }
    }

    /**
     * v7'den yükseltme: `avatarKey` kolonu eklenir. Eski ürünlerde kolon boş kalır,
     * yani simge yine ürün adından tahmin edilir; liste ve fiyatlar korunur.
     */
    @Test
    fun v7denV8eGecisAvatarSeciminiEklerVeVeriyiKorur() {
        deleteDatabase(DB_FROM_V7)

        helper.createDatabase(DB_FROM_V7, 7).use { db ->
            db.execSQL(
                "INSERT INTO categories (id, nameDe, nameTr, iconName, colorHex) " +
                    "VALUES (2, 'Milch', 'Süt', 'milk', '#2196F3')"
            )
            db.execSQL(
                "INSERT INTO products (id, name, barcode, categoryId, imageUrl, unit, defaultStoreId, " +
                    "pfandAmount, priceEuro) " +
                    "VALUES (1, 'Vollmilch', '4001234567890', 2, NULL, 'L', NULL, 0.25, 1.19)"
            )
            db.execSQL(
                "INSERT INTO list_items (id, productId, storeId, quantity, isPurchased, addedAt) " +
                    "VALUES (1, 1, 0, 2.0, 0, 1234)"
            )
        }

        helper.runMigrationsAndValidate(DB_FROM_V7, 8, true, AppMigrations.MIGRATION_7_8)

        val database = DatabaseModule.buildDatabase(context, DB_FROM_V7)
        try {
            val dao = database.shoppingDao()
            runBlocking {
                val product = dao.getProductById(1)
                assertNotNull("Ürün yükseltmede kaybolmamalı", product)
                assertEquals("Vollmilch", product!!.name)
                assertEquals("Fiyat korunmalı", 1.19, product.priceEuro, 0.0001)
                assertEquals("Eski ürün otomatik simgeye düşmeli", null, product.avatarKey)
                assertEquals("Liste satırı korunmalı", 1, dao.getActiveListItemsFlow().first().size)

                // Kullanıcı simgeyi değiştirince yalnız o kolon yazılır.
                dao.setProductAvatar(1L, "cheese")
                assertEquals("Seçilen avatar saklanmalı", "cheese", dao.getProductById(1)?.avatarKey)
                assertEquals("Ad ve fiyat değişmemeli", "Vollmilch", dao.getProductById(1)?.name)

                // "Otomatik"e dönüş: kolonu boşaltmak yeterli.
                dao.setProductAvatar(1L, null)
                assertEquals(null, dao.getProductById(1)?.avatarKey)
            }
        } finally {
            database.close()
        }
    }

    /**
     * v8'den yükseltme: liste satırları `updatedAt` alanını eklenme zamanıyla
     * alır. Böylece web'in üç yönlü birleştirmesi eski kayıtları yeni düzenleme
     * sanmaz ve telefonda yapılan gerçek değişiklikler masaüstüne taşınır.
     */
    @Test
    fun v8denV9eGecisListeZamaniniKorur() {
        deleteDatabase(DB_FROM_V8)

        helper.createDatabase(DB_FROM_V8, 8).use { db ->
            db.execSQL(
                "INSERT INTO categories (id, nameDe, nameTr, iconName, colorHex) " +
                    "VALUES (2, 'Milch', 'Süt', 'milk', '#2196F3')"
            )
            db.execSQL(
                "INSERT INTO products (id, name, barcode, categoryId, imageUrl, unit, defaultStoreId, " +
                    "pfandAmount, priceEuro, avatarKey) " +
                    "VALUES (1, 'Vollmilch', '4001234567890', 2, NULL, 'L', NULL, 0.25, 1.19, NULL)"
            )
            db.execSQL(
                "INSERT INTO list_items (id, productId, storeId, quantity, isPurchased, addedAt) " +
                    "VALUES (1, 1, 0, 2.0, 0, 1234)"
            )
        }

        helper.runMigrationsAndValidate(DB_FROM_V8, 9, true, AppMigrations.MIGRATION_8_9)

        val database = DatabaseModule.buildDatabase(context, DB_FROM_V8)
        try {
            val item = runBlocking { database.shoppingDao().getActiveListItemsFlow().first() }
                .single()
            assertEquals("Adet korunmalı", 2.0, item.quantity, 0.0001)
            assertEquals("Alındı durumu korunmalı", false, item.isPurchased)
            assertEquals("Yeni zaman alanı eklenme zamanını taşımalı", 1234L, item.updatedAt)
        } finally {
            database.close()
        }
    }

    /**
     * v9'dan yükseltme: Cebim kaldırılır, yalnızca `money_entries` tablosu düşer.
     * Ürün, liste, kiler, geçmiş, Pfand ve fırsat kayıtları yerinde kalır.
     */
    @Test
    fun v9danV10aGecisYalnizcaCebimTablosunuDusurur() {
        deleteDatabase(DB_FROM_V9)

        helper.createDatabase(DB_FROM_V9, 9).use { db ->
            db.execSQL(
                "INSERT INTO categories (id, nameDe, nameTr, iconName, colorHex) " +
                    "VALUES (2, 'Milch', 'Süt', 'milk', '#2196F3')"
            )
            db.execSQL(
                "INSERT INTO stores (id, name, colorHex, aisleOrderJson) " +
                    "VALUES (1, 'Rewe', '#E2001A', '[]')"
            )
            db.execSQL(
                "INSERT INTO products (id, name, barcode, categoryId, imageUrl, unit, defaultStoreId, " +
                    "pfandAmount, priceEuro, avatarKey) " +
                    "VALUES (1, 'Vollmilch', '4001234567890', 2, NULL, 'L', 1, 0.25, 1.19, NULL)"
            )
            db.execSQL(
                "INSERT INTO list_items (id, productId, storeId, quantity, isPurchased, addedAt, updatedAt) " +
                    "VALUES (1, 1, 1, 2.0, 0, 1234, 4321)"
            )
            db.execSQL(
                "INSERT INTO pantry_items (id, productId, currentQuantity, minThreshold, expiryDate) " +
                    "VALUES (1, 1, 3.0, 1.0, NULL)"
            )
            db.execSQL(
                "INSERT INTO purchase_history (id, storeId, totalAmount, pfandTotal, purchaseDate) " +
                    "VALUES (1, 1, 2.38, 0.5, 5000)"
            )
            db.execSQL(
                "INSERT INTO purchase_history_items (id, historyId, productId, priceEuro, quantity) " +
                    "VALUES (1, 1, 1, 1.19, 2.0)"
            )
            db.execSQL(
                "INSERT INTO pfand_entries (id, label, unitAmount, quantity, createdAt, isReturned) " +
                    "VALUES (1, 'Flaschen', 0.25, 4, 555, 0)"
            )
            db.execSQL(
                "INSERT INTO money_entries (id, account, amount, note, createdAt) " +
                    "VALUES (1, 'CASH', 12.5, 'harçlık', 999)"
            )
            db.execSQL(
                "INSERT INTO flyer_list_items (id, offerId, storeName, storeColor, productName, description, " +
                    "unitPrice, quantity, imagePath, validFromEpochMs, validToEpochMs, addedAt) " +
                    "VALUES (1, 42, 'PENNY', 1, 'Kaffee', '', 3.99, 1, NULL, 100, 200, 150)"
            )
        }

        helper.runMigrationsAndValidate(DB_FROM_V9, 10, true, AppMigrations.MIGRATION_9_10)

        val database = DatabaseModule.buildDatabase(context, DB_FROM_V9)
        try {
            val dao = database.shoppingDao()
            runBlocking {
                assertEquals("Ürün korunmalı", "Vollmilch", dao.getProductById(1)?.name)
                assertEquals("Fiyat korunmalı", 1.19, dao.getProductById(1)!!.priceEuro, 0.0001)
                val item = dao.getActiveListItemsFlow().first().single()
                assertEquals("Liste adedi korunmalı", 2.0, item.quantity, 0.0001)
                assertEquals("Liste zamanı korunmalı", 4321L, item.updatedAt)
                assertEquals("Kiler korunmalı", 1, dao.getPantryRowsOnce().size)
                assertEquals("Alışveriş geçmişi korunmalı", 1, dao.getPurchaseHistory().first().size)
                assertEquals("Geçmiş satırı korunmalı", 1, dao.getHistoryLines().first().size)
                assertEquals("Pfand korunmalı", 1, dao.getPendingPfand().first().size)
                assertEquals("Fırsat ürünü korunmalı", 1, database.flyerListDao().getAll().size)
            }

            val cursor = database.openHelper.readableDatabase.query(
                "SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'money_entries'"
            )
            val stillThere = cursor.use { it.moveToFirst() }
            assertFalse("money_entries tablosu düşmeli", stillThere)
        } finally {
            database.close()
        }
    }

    /**
     * v10'dan yükseltme: aynı ürün için birden fazla kiler satırı varsa miktarları
     * tek satırda toplanır ve `productId` unique index olur; yeni kopya yazılamaz.
     */
    @Test
    fun v10danV11eGecisKilerKopyalariniBirlestirirVeTekillestirir() {
        deleteDatabase(DB_FROM_V10)

        helper.createDatabase(DB_FROM_V10, 10).use { db ->
            db.execSQL(
                "INSERT INTO products (id, name, barcode, categoryId, imageUrl, unit, defaultStoreId, " +
                    "pfandAmount, priceEuro, avatarKey) " +
                    "VALUES (1, 'Vollmilch', '4001234567890', 2, NULL, 'L', 1, 0.25, 1.19, NULL)"
            )
            db.execSQL(
                "INSERT INTO pantry_items (id, productId, currentQuantity, minThreshold, expiryDate) " +
                    "VALUES (1, 1, 3.0, 1.0, 111)"
            )
            db.execSQL(
                "INSERT INTO pantry_items (id, productId, currentQuantity, minThreshold, expiryDate) " +
                    "VALUES (2, 1, 4.0, 2.0, 222)"
            )
            db.execSQL(
                "INSERT INTO pantry_items (id, productId, currentQuantity, minThreshold, expiryDate) " +
                    "VALUES (3, 1, 5.0, 3.0, NULL)"
            )
        }

        helper.runMigrationsAndValidate(DB_FROM_V10, 11, true, AppMigrations.MIGRATION_10_11)

        val database = DatabaseModule.buildDatabase(context, DB_FROM_V10)
        try {
            val dao = database.shoppingDao()
            runBlocking {
                val merged = dao.getPantryItemForProduct(1)
                assertNotNull("Kiler kaydı korunmalı", merged)
                assertEquals("Kopyaların miktarı toplanmalı", 12.0, merged!!.currentQuantity, 0.0001)
                assertEquals("Eşik en eski satırdan korunmalı", 1.0, merged.minThreshold, 0.0001)
                assertEquals("Son kullanma tarihi en eski satırdan korunmalı", 111L, merged.expiryDate)
                assertEquals("Ürün başına tek satır kalmalı", 1, dao.getPantryRowsOnce().size)
            }

            val duplicate = runCatching {
                database.openHelper.writableDatabase.execSQL(
                    "INSERT INTO pantry_items (productId, currentQuantity, minThreshold, expiryDate) " +
                        "VALUES (1, 1.0, 0.0, NULL)"
                )
            }.exceptionOrNull()
            assertTrue(
                "Aynı ürün için ikinci kiler satırı yazılamamalı, gelen: $duplicate",
                duplicate is android.database.sqlite.SQLiteConstraintException
            )
        } finally {
            database.close()
        }
    }

    /**
     * v2'den yükseltme: en eski hâlâ geçişi olan sürüm. Pfand tablosu eklenir, ürünler kalır.
     */
    @Test
    fun v2denV4eGecisVeriyiKorurVePfandTablosunuEkler() {
        deleteDatabase(DB_FROM_V2)
        createV2Database(DB_FROM_V2)

        val database = DatabaseModule.buildDatabase(context, DB_FROM_V2)
        try {
            val dao = database.shoppingDao()
            runBlocking {
                val product = dao.getProductById(1)
                assertNotNull("Ürün v2'den yükseltmede kaybolmamalı", product)
                assertEquals("Brot", product!!.name)
                assertEquals("Yeni kolon varsayılan 0 ile gelmeli", 0.0, product.priceEuro, 0.0001)

                assertTrue("Pfand tablosu geçişle oluşmalı", dao.getPendingPfand().first().isEmpty())

                val inserted = dao.insertPfandEntry(
                    com.shoppingapp.data.model.PfandEntry(
                        label = "Dosen",
                        unitAmount = 0.25,
                        quantity = 3,
                        createdAt = 999L
                    )
                )
                assertTrue("Pfand tablosuna yazılabilmeli", inserted > 0)
                assertEquals(1, dao.getPendingPfand().first().size)
            }
        } finally {
            database.close()
        }
    }

    /**
     * Geçişi olmayan (çok eski) bir veritabanı açılırken uygulama **hata verir**;
     * sessizce silip yeniden oluşturmaz. İstenen davranışın asıl kilidi budur.
     */
    @Test
    fun gecisiOlmayanSurumVeriyiSilmedenHataVerir() {
        deleteDatabase(DB_UNKNOWN_VERSION)
        val file = context.getDatabasePath(DB_UNKNOWN_VERSION)
        file.parentFile?.mkdirs()

        SQLiteDatabase.openOrCreateDatabase(file, null).use { raw ->
            raw.execSQL("CREATE TABLE IF NOT EXISTS `marker` (`id` INTEGER PRIMARY KEY, `value` TEXT NOT NULL)")
            raw.execSQL("INSERT INTO marker (id, value) VALUES (1, 'kullanıcı verisi')")
            raw.version = 1
        }

        val database = DatabaseModule.buildDatabase(context, DB_UNKNOWN_VERSION)
        val thrown = try {
            runBlocking { database.shoppingDao().getProductById(1) }
            null
        } catch (t: Throwable) {
            t
        } finally {
            runCatching { database.close() }
        }

        assertNotNull("Geçişi olmayan sürüm sessizce açılmamalı", thrown)
        assertTrue(
            "Veri kaybı yerine açık hata bekleniyordu, gelen: $thrown",
            thrown is IllegalStateException
        )

        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { check ->
            check.rawQuery("SELECT value FROM marker WHERE id = 1", null).use { cursor ->
                assertTrue("Kullanıcı verisi silinmiş olmamalı", cursor.moveToFirst())
                assertEquals("kullanıcı verisi", cursor.getString(0))
            }
        }
    }

    /** v2 şemasını ham SQL ile oluşturur (v4 eksi `products.priceEuro` ve `pfand_entries`). */
    private fun createV2Database(name: String) {
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()

        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `products` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `barcode` TEXT NOT NULL, `categoryId` INTEGER NOT NULL, " +
                    "`imageUrl` TEXT, `unit` TEXT NOT NULL, `defaultStoreId` INTEGER, `pfandAmount` REAL NOT NULL)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `stores` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `colorHex` TEXT NOT NULL, `aisleOrderJson` TEXT NOT NULL)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `categories` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`nameDe` TEXT NOT NULL, `nameTr` TEXT NOT NULL, `iconName` TEXT NOT NULL, `colorHex` TEXT NOT NULL)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `list_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`productId` INTEGER NOT NULL, `storeId` INTEGER NOT NULL, `quantity` REAL NOT NULL, " +
                    "`isPurchased` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `pantry_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`productId` INTEGER NOT NULL, `currentQuantity` REAL NOT NULL, `minThreshold` REAL NOT NULL, " +
                    "`expiryDate` INTEGER)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `purchase_history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`storeId` INTEGER NOT NULL, `totalAmount` REAL NOT NULL, `pfandTotal` REAL NOT NULL, " +
                    "`purchaseDate` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `purchase_history_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`historyId` INTEGER NOT NULL, `productId` INTEGER NOT NULL, `priceEuro` REAL NOT NULL, " +
                    "`quantity` REAL NOT NULL)"
            )

            db.execSQL(
                "INSERT INTO products (id, name, barcode, categoryId, imageUrl, unit, defaultStoreId, pfandAmount) " +
                    "VALUES (1, 'Brot', '4009999999999', 1, NULL, 'Stk', NULL, 0.0)"
            )
            db.version = 2
        }
    }

    private fun deleteDatabase(name: String) {
        val file: File = context.getDatabasePath(name)
        listOf(file, File("${file.path}-wal"), File("${file.path}-shm"), File("${file.path}-journal"))
            .forEach { it.delete() }
    }

    private companion object {
        const val DB_FROM_V10 = "migration_from_v10.db"
        const val DB_FROM_V9 = "migration_from_v9.db"
        const val DB_FROM_V8 = "migration_from_v8.db"
        const val DB_FROM_V7 = "migration_from_v7.db"
        const val DB_FROM_V6 = "migration_from_v6.db"
        const val DB_FROM_V5 = "migration_from_v5.db"
        const val DB_FROM_V3 = "migration_from_v3.db"
        const val DB_FROM_V2 = "migration_from_v2.db"
        const val DB_UNKNOWN_VERSION = "migration_unknown.db"
    }
}
