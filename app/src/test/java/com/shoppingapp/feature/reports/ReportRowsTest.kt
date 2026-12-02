package com.shoppingapp.feature.reports

import com.shoppingapp.data.model.PantryRow
import com.shoppingapp.data.model.PfandEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportRowsTest {

    private val labels = ReportLabels(
        date = "Date", type = "Type", units = "Units",
        unitPrice = "Unit", total = "Total", status = "Status", pending = "Pending",
        returned = "Returned", product = "Product", stock = "Stock",
        threshold = "Threshold", empty = "No records"
    )

    @Test
    fun `pfand lists pending and returned with totals`() {
        val table = ReportRows.pfand(
            pending = listOf(PfandEntry(label = "Can", unitAmount = 0.25, quantity = 4, createdAt = 2_000)),
            returned = listOf(PfandEntry(label = "Crate", unitAmount = 1.5, quantity = 2, createdAt = 1_000, isReturned = true)),
            labels = labels
        )
        assertEquals(2, table.rows.size)
        assertEquals(listOf("Can", "4", "0,25 €", "1,00 €", "Pending"), table.rows[0])
        assertEquals(listOf("Crate", "2", "1,50 €", "3,00 €", "Returned"), table.rows[1])
    }

    @Test
    fun `empty pfand table still renders a placeholder row`() {
        val table = ReportRows.pfand(emptyList(), emptyList(), labels)
        assertEquals(listOf("No records", "", "", "", ""), table.rows.single())
        assertEquals(listOf("Type", "Units", "Unit", "Total", "Status"), table.headers)
    }

    @Test
    fun `pantry shows quantity units and expiry`() {
        val table = ReportRows.pantry(
            listOf(
                PantryRow(
                    id = 1, productId = 1, name = "Milk", unit = "L", categoryId = 2,
                    currentQuantity = 1.5, minThreshold = 2.0, expiryDate = 1_700_000_000_000,
                    defaultStoreId = 1, priceEuro = 1.09
                )
            ),
            labels
        )
        assertEquals("Milk", table.rows[0][0])
        assertEquals("1,5 L", table.rows[0][1])
        assertEquals("2 L", table.rows[0][2])
        assertTrue(table.rows[0][3].matches(Regex("""\d{2}\.\d{2}\.\d{4}""")))
        assertEquals("No records", ReportRows.pantry(emptyList(), labels).rows.single().first())
    }

    @Test
    fun `amounts use the selected currency formatting and whole numbers stay short`() {
        assertEquals("1", ReportRows.quantity(1.0))
        assertEquals("1,5", ReportRows.quantity(1.5))
        assertEquals("1.234,50 €", ReportRows.money(1234.5))
    }
}
