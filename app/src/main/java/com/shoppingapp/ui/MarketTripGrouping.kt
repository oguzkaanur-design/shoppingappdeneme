package com.shoppingapp.ui

import com.shoppingapp.data.aisle.AisleOrder
import com.shoppingapp.data.model.Store

/**
 * "Markete çıkıyorum" ekranındaki bir bölüm.
 *
 * [aisleNumber] yalnızca seçili marketin reyon sırası kullanıldığında doludur.
 * [isUncertain] kategorisi olmayan veya seçili marketin reyon sırasında
 * bulunmayan ürünleri işaretler; bu ürünler hiçbir zaman kaybolmaz.
 */
internal data class MarketTripGroup(
    val categoryId: Long?,
    val categoryName: String?,
    val aisleNumber: Int?,
    val isUncertain: Boolean,
    val items: List<UiShoppingItem>
)

/**
 * Mevcut liste satırlarını yalnızca ürün/kategori ve market reyonu bilgisiyle
 * gruplar. Yeni bir veri kaynağı kullanmaz.
 */
internal object MarketTripGrouping {

    fun groups(
        items: List<UiShoppingItem>,
        selectedStore: Store?
    ): List<MarketTripGroup> {
        if (items.isEmpty()) return emptyList()
        val order = selectedStore?.let { AisleOrder.parse(it.aisleOrderJson) }.orEmpty()
        return if (order.isNotEmpty()) {
            aisleGroups(items, order)
        } else {
            categoryGroups(items)
        }
    }

    /** Seçili marketin gerçek reyon sırasına göre bilinen kategoriler. */
    private fun aisleGroups(
        items: List<UiShoppingItem>,
        order: List<Long>
    ): List<MarketTripGroup> {
        val knownIds = order.toSet()
        val known = items.filter { item ->
            val id = categoryId(item)
            id != null && id in knownIds
        }
        val uncertain = items.filterNot { item ->
            val id = categoryId(item)
            id != null && id in knownIds
        }

        val groups = order.mapIndexedNotNull { index, id ->
            val groupItems = known.filter { categoryId(it) == id }
            if (groupItems.isEmpty()) {
                null
            } else {
                MarketTripGroup(
                    categoryId = id,
                    categoryName = categoryName(groupItems.first()),
                    aisleNumber = index + 1,
                    isUncertain = false,
                    items = groupItems
                )
            }
        }
        return groups + uncertainGroup(uncertain)
    }

    /**
     * Reyon sırası yoksa (market seçilmemiş veya sıra boşsa) kategori adına
     * göre grupla. Kategorisi olmayanlar yine en sonda ayrı kalır.
     */
    private fun categoryGroups(items: List<UiShoppingItem>): List<MarketTripGroup> {
        val known = items.filter { categoryId(it) != null }
        val groups = known
            .groupBy { categoryId(it)!! }
            .values
            .sortedBy { categoryName(it.first()).lowercase() }
            .map { groupItems ->
                MarketTripGroup(
                    categoryId = categoryId(groupItems.first()),
                    categoryName = categoryName(groupItems.first()),
                    aisleNumber = null,
                    isUncertain = false,
                    items = groupItems
                )
            }
        return groups + uncertainGroup(items.filter { categoryId(it) == null })
    }

    private fun uncertainGroup(items: List<UiShoppingItem>): List<MarketTripGroup> =
        if (items.isEmpty()) {
            emptyList()
        } else {
            listOf(
                MarketTripGroup(
                    categoryId = null,
                    categoryName = null,
                    aisleNumber = null,
                    isUncertain = true,
                    items = items
                )
            )
        }

    private fun categoryId(item: UiShoppingItem): Long? =
        item.category?.id?.takeIf { it > 0L }

    private fun categoryName(item: UiShoppingItem): String =
        item.category?.let { it.nameTr.ifBlank { it.nameDe } }.orEmpty()
}
