package com.shoppingapp.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.EmojiFoodBeverage
import androidx.compose.material.icons.outlined.LocalDrink
import androidx.compose.material.icons.outlined.LunchDining
import androidx.compose.material.icons.outlined.ShoppingBasket
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Kategori simgesi: kategori başlıklarında (Kiler, ilk kullanım) kullanılan tek
 * renkli yerel vektör. Ürün satırlarındaki avatar artık emoji'dir
 * (bkz. [com.shoppingapp.data.catalog.ProductAvatars]); burada yalnızca
 * kategori kimliği → genel simge eşlemesi kalır.
 */
internal object ProductIcons {

    fun forCategory(categoryId: Long): ImageVector = when (categoryId) {
        1L -> Icons.Outlined.Eco
        2L -> Icons.Outlined.LocalDrink
        3L -> Icons.Outlined.EmojiFoodBeverage
        4L -> Icons.Outlined.LunchDining
        5L -> Icons.Outlined.CleaningServices
        else -> Icons.Outlined.ShoppingBasket
    }
}
