package com.shoppingapp.ui

import com.shoppingapp.data.model.Category
import com.shoppingapp.data.model.ListItem
import com.shoppingapp.data.model.Product
import com.shoppingapp.data.model.Store
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarketTripGroupingTest {

    @Test
    fun `market reyon sirasinda bilinenler gruplanir bilinmeyenler ayri kalir`() {
        val store = Store(
            id = 1,
            name = "Aldi Süd",
            colorHex = "#000000",
            aisleOrderJson = "[3,1]"
        )
        val items = listOf(
            item(1, "Süt", categoryId = 3, categoryName = "Süt ürünleri"),
            item(2, "Domates", categoryId = 1, categoryName = "Meyve"),
            item(3, "Bilinmeyen", categoryId = 2, categoryName = "Sırada yok"),
            item(4, "Kategorisiz", categoryId = null)
        )

        val groups = MarketTripGrouping.groups(items, store)

        assertEquals(listOf(3L, 1L), groups.dropLast(1).map { it.categoryId })
        assertEquals(listOf(1, 2), groups.dropLast(1).map { it.aisleNumber })
        assertEquals(listOf(1L), groups[0].items.map { it.listItem.id })
        assertEquals("Süt ürünleri", groups[0].categoryName)
        assertTrue(groups.last().isUncertain)
        assertEquals(listOf(3L, 4L), groups.last().items.map { it.listItem.id })
    }

    @Test
    fun `market secilmezse kategori adina gore gruplanir`() {
        val items = listOf(
            item(1, "Ekmek", categoryId = 2, categoryName = "Fırın"),
            item(2, "Elma", categoryId = 1, categoryName = "Meyve"),
            item(3, "Kategorisiz", categoryId = null)
        )

        val groups = MarketTripGrouping.groups(items, selectedStore = null)

        assertEquals(listOf(2L, 1L), groups.dropLast(1).map { it.categoryId })
        assertEquals(listOf("Fırın", "Meyve"), groups.dropLast(1).map { it.categoryName })
        assertTrue(groups.last().isUncertain)
        assertEquals(listOf(3L), groups.last().items.map { it.listItem.id })
    }

    @Test
    fun `bos reyon sirasi kategori gruplamasina duser`() {
        val store = Store(id = 1, name = "Markt", colorHex = "#000000", aisleOrderJson = "[]")
        val items = listOf(
            item(1, "A", categoryId = 1, categoryName = "A"),
            item(2, "B", categoryId = 2, categoryName = "B")
        )

        val groups = MarketTripGrouping.groups(items, store)

        assertEquals(listOf(1L, 2L), groups.map { it.categoryId })
        assertTrue(groups.none { it.isUncertain })
    }

    private fun item(
        id: Long,
        name: String,
        categoryId: Long?,
        categoryName: String = "Kategori"
    ): UiShoppingItem = UiShoppingItem(
        listItem = ListItem(
            id = id,
            productId = id,
            storeId = 1,
            quantity = 1.0,
            addedAt = id
        ),
        product = Product(
            id = id,
            name = name,
            barcode = "TEST_$id",
            categoryId = categoryId ?: 0L,
            unit = "Adet"
        ),
        store = null,
        category = categoryId?.let {
            Category(
                id = it,
                nameDe = categoryName,
                nameTr = categoryName,
                iconName = "cart",
                colorHex = "#000000"
            )
        }
    )
}
