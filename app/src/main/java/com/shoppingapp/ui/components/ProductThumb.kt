package com.shoppingapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.shoppingapp.R
import com.shoppingapp.data.model.Product

/**
 * Yalnızca https adresi fotoğraf olarak denenir: düz http görselleri Android'in
 * cleartext engeline takılır ve geriye boş bir kare bırakır.
 */
internal fun productPhotoUrl(imageUrl: String?): String? =
    imageUrl?.trim()?.takeIf { it.startsWith("https://", ignoreCase = true) }

/**
 * Only a product image returned for its exact barcode is shown as a photo.
 * Manually entered items use a single-tone local vector icon that matches the
 * product type (dairy, produce, cleaning …). Emoji and random per-product
 * colours are deliberately not used: the list stays calm and consistent.
 *
 * @param onClick verilirse simge dokunulabilir olur ve avatar seçimini açar;
 * null olduğu yerlerde (fiş, ödeme diyaloğu, tarayıcı) yalnızca gösterilir.
 */
@Composable
fun ProductThumb(
    product: Product,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
    onClick: (() -> Unit)? = null
) {
    val photo = productPhotoUrl(product.imageUrl)
    val hasPhoto = photo != null
    val editable = onClick != null && !hasPhoto
    val editLabel = stringResource(R.string.s_avatar_sec)

    Box(
        modifier = modifier
            .testTag("product_thumb_${product.id}")
            .clip(RoundedCornerShape(cornerRadius))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .then(
                if (editable) {
                    Modifier.clickable(onClickLabel = editLabel) { onClick?.invoke() }
                } else {
                    Modifier
                }
            )
    ) {
        // Yerel simge her zaman önce çizilir: fotoğraf yoksa, yüklenirken,
        // çevrimdışıyken ya da adres hata verirken satır boş kareye dönmez.
        Icon(
            imageVector = ProductIcons.forAvatar(product.avatarKey, product.categoryId),
            contentDescription = if (hasPhoto) null else product.name,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .align(Alignment.Center)
                // Sabit dolgu küçük boyutlarda simgeyi kaybediyordu; boyuta
                // göre ölçeklenen oran her satırda okunur kalır.
                .fillMaxSize(0.6f)
                // Testler simgenin hangi seçimle çizildiğini buradan doğrular.
                .testTag("product_icon_${product.avatarKey ?: "auto"}")
        )
        if (photo != null) {
            AsyncImage(
                model = photo,
                contentDescription = product.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
