package com.shoppingapp.data.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Parmak izi yalnızca gerçek veriye bakmalı: dışa aktarma zamanı, uygulama
 * sürümü ve satır sırası değişince aynı kalmalı; veri değişince değişmeli.
 */
class BackupChecksumTest {

    private fun backup(
        createdAt: Long = 1L,
        appVersion: String = "3.17",
        schemaVersion: Int = 1,
        quantity: String = "2.0",
        rowOrder: Boolean = false,
        tables: Map<String, String> = emptyMap()
    ): String {
        val items = mutableListOf(
            """{"id":1,"productId":1,"storeId":1,"quantity":$quantity,"isPurchased":false,"addedAt":100}""",
            """{"id":2,"productId":1,"storeId":1,"quantity":1.0,"isPurchased":true,"addedAt":200}"""
        )
        if (rowOrder) items.reverse()

        val payload = linkedMapOf(
            "products" to
                """[{"id":1,"name":"Süt","barcode":"1","categoryId":2,"unit":"L","pfandAmount":0.0,"priceEuro":1.0}]""",
            "stores" to """[{"id":1,"name":"Rewe","colorHex":"#E2001A","aisleOrderJson":"[1,2]"}]""",
            "categories" to "[]",
            "listItems" to "[${items.joinToString(",")}]",
            "pantryItems" to "[]",
            "purchaseHistory" to "[]",
            "purchaseHistoryItems" to "[]",
            "pfandEntries" to "[]",
            "flyerListItems" to "[]"
        )
        tables.forEach { (table, rows) -> payload[table] = rows }

        val body = payload.entries.joinToString(",") { (table, rows) -> "\"$table\":$rows" }
        return """{"schemaVersion":$schemaVersion,"appVersion":"$appVersion","createdAt":$createdAt,$body}"""
    }

    @Test
    fun `disa aktarma metadata'si parmak izini degistirmez`() {
        val first = backup(createdAt = 1, appVersion = "3.17")
        val second = backup(createdAt = 9_999_999, appVersion = "4.1")

        assertEquals(BackupChecksum.of(first), BackupChecksum.of(second))
    }

    @Test
    fun `satir sirasi parmak izini degistirmez`() {
        assertEquals(BackupChecksum.of(backup()), BackupChecksum.of(backup(rowOrder = true)))
    }

    @Test
    fun `sayi bicimi parmak izini degistirmez`() {
        assertEquals(
            BackupChecksum.of(backup(quantity = "2.0")),
            BackupChecksum.of(backup(quantity = "2"))
        )
    }

    @Test
    fun `gercek veri degisikligi parmak izini degistirir`() {
        assertNotEquals(
            BackupChecksum.of(backup(quantity = "2.0")),
            BackupChecksum.of(backup(quantity = "3.0"))
        )
    }

    @Test
    fun `tum veri tablolari parmak izine dahildir`() {
        val empty = BackupChecksum.of(backup())
        BackupValidator.tables.forEach { table ->
            val rows = when (table) {
                "products" ->
                    """[{"id":5,"name":"Ekmek","barcode":"2","categoryId":1,"unit":"Adet","pfandAmount":0.0,"priceEuro":2.0}]"""
                "stores" ->
                    """[{"id":5,"name":"Lidl","colorHex":"#000000","aisleOrderJson":"[]"}]"""
                "categories" ->
                    """[{"id":5,"nameDe":"A","nameTr":"B","iconName":"x","colorHex":"#111111"}]"""
                "listItems" ->
                    """[{"id":5,"productId":1,"storeId":1,"quantity":1.0,"isPurchased":false,"addedAt":300}]"""
                "pantryItems" ->
                    """[{"id":5,"productId":1,"currentQuantity":1.0,"minThreshold":0.0}]"""
                "purchaseHistory" ->
                    """[{"id":5,"storeId":1,"totalAmount":1.0,"pfandTotal":0.0,"purchaseDate":1}]"""
                "purchaseHistoryItems" ->
                    """[{"id":5,"historyId":5,"productId":1,"priceEuro":1.0,"quantity":1.0}]"""
                "pfandEntries" ->
                    """[{"id":5,"label":"Kutu","unitAmount":0.25,"quantity":1,"createdAt":1,"isReturned":false}]"""
                else ->
                    """[{"id":5,"offerId":1,"storeName":"X","storeColor":1,"productName":"Y","description":"","unitPrice":1.0,"quantity":1,"validFromEpochMs":1,"validToEpochMs":2,"addedAt":1}]"""
            }
            val changed = BackupChecksum.of(backup(tables = mapOf(table to rows)))
            assertNotEquals("$table parmak izine dahil olmalı", empty, changed)
        }
    }

    @Test
    fun `yalnizca yapilandirma tablolari kullanici verisi sayilmaz`() {
        val configOnly = backup(tables = mapOf("products" to "[]", "listItems" to "[]"))
        assertFalse(BackupChecksum.hasUserData(configOnly))
        assertTrue(BackupChecksum.hasUserData(backup()))
    }

    @Test
    fun `bozuk JSON parmak izi uretmez`() {
        assertThrows(IllegalArgumentException::class.java) {
            BackupChecksum.of("{bozuk")
        }
    }
}
