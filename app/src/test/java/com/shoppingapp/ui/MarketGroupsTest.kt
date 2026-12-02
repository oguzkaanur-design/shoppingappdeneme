package com.shoppingapp.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * MARKET listesinin bölümleri: marketin reyon sırası korunur, ürünü olmayan
 * kategoriler "Ekle" şeridi olarak kalır ve hiçbir ürün kaybolmaz.
 */
class MarketGroupsTest {

    private data class Row(val id: Long, val category: Long?)

    @Test
    fun emptyAisleCategoriesStayAsStrips() {
        val groups = MarketGroups.build(
            items = listOf(Row(1, 3)),
            aisleOrder = listOf(1, 3, 2),
            categoryIds = listOf(1, 2, 3),
            categoryOf = { it.category }
        )

        assertEquals(listOf(1L, 3L, 2L), groups.map { it.categoryId })
        assertEquals(listOf(0, 1, 0), groups.map { it.items.size })
        assertEquals(listOf(1, 2, 3), groups.map { it.aisleNumber })
    }

    @Test
    fun categoriesOutsideTheAisleOrderAreAppendedInIdOrder() {
        val groups = MarketGroups.build(
            items = listOf(Row(1, 2), Row(2, 1), Row(3, 3)),
            aisleOrder = listOf(2),
            categoryIds = listOf(1, 2, 3),
            categoryOf = { it.category }
        )

        assertEquals(listOf(2L, 1L, 3L), groups.map { it.categoryId })
        assertEquals(listOf(1, 1, 1), groups.map { it.items.size })
    }

    @Test
    fun uncategorisedItemsEndUpInTheOtherGroup() {
        val groups = MarketGroups.build(
            items = listOf(Row(1, 1), Row(2, null), Row(3, 9)),
            aisleOrder = listOf(1),
            categoryIds = listOf(1),
            categoryOf = { it.category }
        )

        assertEquals(2, groups.size)
        assertEquals(null, groups.last().categoryId)
        assertEquals(listOf(2L, 3L), groups.last().items.map { it.id })
        assertEquals(2, groups.last().aisleNumber)
    }

    @Test
    fun emptyListWithoutCategoriesMeansNoSections() {
        val groups = MarketGroups.build(
            items = emptyList<Row>(),
            aisleOrder = emptyList(),
            categoryIds = emptyList(),
            categoryOf = { it.category }
        )

        assertTrue(groups.isEmpty())
    }

    @Test
    fun emptyListStillShowsTheMarketsAisleStrips() {
        val groups = MarketGroups.build(
            items = emptyList<Row>(),
            aisleOrder = listOf(2, 1),
            categoryIds = listOf(1, 2),
            categoryOf = { it.category }
        )

        assertEquals(listOf(2L, 1L), groups.map { it.categoryId })
        assertEquals(listOf(0, 0), groups.map { it.items.size })
    }
}
