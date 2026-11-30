package com.shoppingapp.feature.pantry

import com.shoppingapp.data.model.PantryRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class UseFirstPlannerTest {

    private val zone = ZoneId.of("Europe/Berlin")
    private val now: Long = LocalDate.of(2026, 10, 24)
        .atStartOfDay(zone).toInstant().toEpochMilli()

    @Test
    fun `gercek tarihler aciliyet sirasina gore gruplanir tarihsizler ayri kalir`() {
        val rows = listOf(
            row(id = 1, name = "Geçmiş", expiry = LocalDate.of(2026, 10, 20)),
            row(id = 2, name = "Yakın", expiry = LocalDate.of(2026, 10, 26)),
            row(id = 3, name = "Sonra", expiry = LocalDate.of(2026, 11, 10)),
            row(id = 4, name = "Tarihsiz", expiry = null)
        )

        val groups = UseFirstPlanner.groups(rows, now, zone)

        assertEquals(
            listOf(
                UseFirstBucket.EXPIRED,
                UseFirstBucket.SOON,
                UseFirstBucket.LATER,
                UseFirstBucket.UNDATED
            ),
            groups.map { it.bucket }
        )
        assertEquals(listOf(1L), groups[0].entries.map { it.row.id })
        assertEquals(listOf(2L), groups[1].entries.map { it.row.id })
        assertEquals(listOf(3L), groups[2].entries.map { it.row.id })
        assertEquals(listOf(4L), groups[3].entries.map { it.row.id })
        assertNull(groups[3].entries.single().row.expiryDate)
        assertTrue(groups[3].entries.all { it.row.expiryDate == null })
    }

    @Test
    fun `tarihli grup icinde once en yakin tarih gelir`() {
        val rows = listOf(
            row(id = 1, name = "Daha geç", expiry = LocalDate.of(2026, 10, 27)),
            row(id = 2, name = "Daha yakın", expiry = LocalDate.of(2026, 10, 25)),
            row(id = 3, name = "En geç", expiry = LocalDate.of(2026, 11, 2))
        )

        val groups = UseFirstPlanner.groups(rows, now, zone)

        assertEquals(listOf(2L, 1L), groups.first { it.bucket == UseFirstBucket.SOON }.entries.map { it.row.id })
        assertEquals(listOf(3L), groups.first { it.bucket == UseFirstBucket.LATER }.entries.map { it.row.id })
    }

    @Test
    fun `tarihsiz kayitlar ada gore siralanir ve tarih uretilmez`() {
        val rows = listOf(
            row(id = 1, name = "Zeytin", expiry = null),
            row(id = 2, name = "Ekmek", expiry = null)
        )

        val groups = UseFirstPlanner.groups(rows, now, zone)

        assertEquals(listOf(2L, 1L), groups.single().entries.map { it.row.id })
        assertTrue(groups.single().entries.all { it.row.expiryDate == null })
    }

    @Test
    fun `bos kiler bos sonuc verir`() {
        assertTrue(UseFirstPlanner.groups(emptyList(), now, zone).isEmpty())
    }

    private fun row(
        id: Long,
        name: String,
        expiry: LocalDate?
    ): PantryRow = PantryRow(
        id = id,
        productId = id,
        name = name,
        unit = "Adet",
        categoryId = 1L,
        currentQuantity = 2.0,
        minThreshold = 1.0,
        expiryDate = expiry?.atStartOfDay(zone)?.toInstant()?.toEpochMilli(),
        defaultStoreId = 1L,
        priceEuro = 1.0
    )
}
