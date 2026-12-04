package com.shoppingapp.data.backup

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.shoppingapp.data.dao.ShoppingDao
import com.shoppingapp.data.local.ShoppingDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * v11 öncesi bir yedekte aynı ürün için birden fazla kiler satırı bulunabilir.
 * Geri yükleme bunları tek satırda toplamalı; unique index yüzünden son satırın
 * kazanıp diğer miktarların kaybolması kabul edilemez. Veritabanı bellek içidir,
 * kullanıcı verisine dokunulmaz.
 */
@RunWith(AndroidJUnit4::class)
class PantryRestoreMergeTest {

    private lateinit var context: Context
    private lateinit var db: ShoppingDatabase
    private lateinit var dao: ShoppingDao
    private lateinit var manager: BackupManager
    private val tempFiles = mutableListOf<File>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ShoppingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.shoppingDao()
        manager = BackupManager(context, db, dao, db.flyerListDao())
    }

    @After
    fun tearDown() {
        if (::db.isInitialized) db.close()
        tempFiles.forEach { it.delete() }
    }

    @Test
    fun legacyDuplicatePantryRowsAreMergedInsteadOfDropped() {
        runBlocking {
            val json = """
                {"schemaVersion":1,
                 "stores":[{"id":1,"name":"PENNY","colorHex":"#E2001A","aisleOrderJson":"[]"}],
                 "categories":[{"id":1,"nameDe":"Milch","nameTr":"Süt","iconName":"milk","colorHex":"#2196F3"}],
                 "products":[{"id":1,"name":"Vollmilch","barcode":"LEGACY_1","categoryId":1,"unit":"L","defaultStoreId":1,"pfandAmount":0.25,"priceEuro":1.19}],
                 "pantryItems":[
                   {"id":1,"productId":1,"currentQuantity":3.0,"minThreshold":1.0,"expiryDate":111},
                   {"id":2,"productId":1,"currentQuantity":4.0,"minThreshold":2.0,"expiryDate":222}
                 ]}
            """.trimIndent()

            val result = manager.restoreLocal(fileFor(json).toBackupFile())

            assertTrue("Yedek geri yüklenmeliydi: ${result.exceptionOrNull()}", result.isSuccess)
            assertEquals("Özet tek kayıt bildirmeli", 1, result.getOrThrow().pantryItems)

            val row = dao.getPantryItemForProduct(1)!!
            assertEquals("Kopyaların miktarı toplanmalı", 7.0, row.currentQuantity, 0.001)
            assertEquals("Eşik en eski satırdan korunmalı", 1.0, row.minThreshold, 0.001)
            assertEquals("Tarih en eski satırdan korunmalı", 111L, row.expiryDate)
            assertEquals("Ürün başına tek satır olmalı", 1, dao.getPantryRowsOnce().size)
        }
    }

    private fun fileFor(content: String): File =
        File(context.cacheDir, "pantry-restore-${System.nanoTime()}.json").also { file ->
            file.writeText(content)
            tempFiles += file
        }

    private fun File.toBackupFile() = BackupFile(
        path = absolutePath,
        name = name,
        createdAt = lastModified(),
        sizeBytes = length(),
        isAuto = false
    )
}
