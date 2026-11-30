package com.shoppingapp.ui

import com.shoppingapp.data.model.PantryRow
import com.shoppingapp.feature.pantry.PantryRowUi
import com.shoppingapp.feature.pantry.PantrySummary
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId

class MarketTripSuggestionsTest {

    private val zone = ZoneId.of("Europe/Berlin")
    private val now = 1_700_000_000_000L

    @Test
    fun `listede bekleyen urun onerilmez`() {
        val suggestions = MarketTripSuggestions.rows(
            critical = listOf(
                entry(1L, "Süt", currentQuantity = 0.0),
                entry(2L, "Ekmek", currentQuantity = 1.0)
            ),
            pendingProductIds = setOf(2L)
        )

        assertEquals(listOf(1L), suggestions.map { it.productId })
    }

    @Test
    fun `kritik sira korunur ve ayni urun tek kez onerilir`() {
        val suggestions = MarketTripSuggestions.rows(
            critical = listOf(
                entry(1L, "Süt", currentQuantity = 0.0),
                entry(2L, "Ekmek", currentQuantity = 0.0),
                entry(1L, "Süt", currentQuantity = 0.0)
            ),
            pendingProductIds = emptySet()
        )

        assertEquals(listOf(1L, 2L), suggestions.map { it.productId })
    }

    private fun entry(
        productId: Long,
        name: String,
        currentQuantity: Double
    ): PantryRowUi {
        val row = PantryRow(
            id = productId,
            productId = productId,
            name = name,
            unit = "Adet",
            categoryId = 0L,
            currentQuantity = currentQuantity,
            minThreshold = 2.0,
            expiryDate = null,
            defaultStoreId = 1L,
            priceEuro = 0.0
        )
        return PantryRowUi(
            row = row,
            status = PantrySummary.evaluate(row, nowMillis = now, zone = zone)
        )
    }
}
