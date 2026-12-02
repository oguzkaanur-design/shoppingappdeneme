package com.shoppingapp.ui

import com.shoppingapp.data.aisle.AisleGroup
import com.shoppingapp.data.aisle.AisleOrder

/**
 * MARKET listesinin bölümleri.
 *
 * [AisleOrder.group] yalnızca ürünü olan kategorileri döndürür; MARKET
 * tasarımında ise marketin reyon sırasındaki her kategori ince bir şerit
 * olarak görünür, boş olsa bile sağındaki "Ekle" ile ürün eklenebilir.
 * Bu yüzden sıra bilinen kategorilerle genişletilir; ürünü olmayanlar boş
 * grup olarak kalır. Liste tamamen boşken de seçili marketin reyon planı
 * şerit olarak görünür. Kategorisi olmayan ürünler en sonda tek grupta toplanır.
 */
object MarketGroups {

    fun <T> build(
        items: List<T>,
        aisleOrder: List<Long>,
        categoryIds: Collection<Long>,
        categoryOf: (T) -> Long?
    ): List<AisleGroup<T>> {
        val byCategory = items.groupBy { categoryOf(it) }
        val ordered = AisleOrder.forCategories(aisleOrder, categoryIds)

        val groups = ordered.mapIndexed { index, categoryId ->
            AisleGroup(
                aisleNumber = index + 1,
                categoryId = categoryId,
                items = byCategory[categoryId].orEmpty()
            )
        }.toMutableList()

        // Sırada yer almayan ya da kategorisi olmayan ürünler: "Diğer".
        val rest = items.filter { item ->
            val id = categoryOf(item)
            id == null || !ordered.contains(id)
        }
        if (rest.isNotEmpty()) {
            groups.add(
                AisleGroup(
                    aisleNumber = ordered.size + 1,
                    categoryId = null,
                    items = rest
                )
            )
        }
        return groups
    }
}
