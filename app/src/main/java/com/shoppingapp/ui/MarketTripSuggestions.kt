package com.shoppingapp.ui

import com.shoppingapp.data.model.PantryRow
import com.shoppingapp.feature.pantry.PantryRowUi

/**
 * "Markete çıkıyorum" ekranındaki kritik kiler önerileri.
 *
 * Girdi, [com.shoppingapp.feature.pantry.PantryViewModel.uiState] içindeki
 * `critical` listesidir; kritik tanımı burada yeniden yazılmaz. Yalnızca
 * alışveriş listesinde bekleyen ürünler ayıklanır ve aynı ürün tek kez önerilir.
 */
internal object MarketTripSuggestions {

    fun rows(
        critical: List<PantryRowUi>,
        pendingProductIds: Set<Long>
    ): List<PantryRow> = critical
        .asSequence()
        .map { it.row }
        .filterNot { it.productId in pendingProductIds }
        .distinctBy { it.productId }
        .toList()
}
