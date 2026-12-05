package com.shoppingapp.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shoppingapp.R
import com.shoppingapp.data.model.Product
import com.shoppingapp.ui.UiShoppingItem
import com.shoppingapp.ui.money
import com.shoppingapp.ui.quantity
import com.shoppingapp.ui.theme.MarketTokens
import com.shoppingapp.ui.theme.marketPalette

/**
 * MARKET stili liste satırı (K2 + K3).
 *
 * Kart yok: 48 dp görsel, iki satır metin ve sağda 22 dp daire. Onay hep aynı
 * yerde durduğu için göz satırı tek nefeste okur. Adet stepper'ı varsayılanda
 * gizlidir; ikincil "miktar · fiyat" satırına dokununca satırın altında açılır,
 * böylece sade görünüm bozulmadan adet dokunuşla açılan hızlı aksiyondan değişir.
 */
@Composable
fun MarketRow(
    item: UiShoppingItem,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onQuantityChange: (Double) -> Unit,
    onAvatarClick: ((Product) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = marketPalette()
    val purchased = item.listItem.isPurchased
    val rowId = item.listItem.id
    var expanded by rememberSaveable(rowId) { mutableStateOf(false) }
    // Onay işareti bir anda zıplamaz: daire dolarken ürün adı da solar, böylece
    // "işaretledim" geri bildirimi kaydırma sırasında bile görüllür.
    val checkFill by animateColorAsState(
        targetValue = if (purchased) palette.accent else Color.Transparent,
        label = "market_check_fill"
    )
    val checkOutline by animateColorAsState(
        targetValue = if (purchased) palette.accent else palette.ink2.copy(alpha = 0.55f),
        label = "market_check_outline"
    )
    val thumbAlpha by animateFloatAsState(
        targetValue = if (purchased) 0.45f else 1f,
        label = "market_thumb_alpha"
    )

    val quantityLabel = stringResource(
        R.string.p_x_x_4,
        quantity(item.listItem.quantity),
        item.product.unit
    )
    val priceLabel = if (item.product.priceEuro > 0) {
        money(item.product.priceEuro * item.listItem.quantity)
    } else {
        null
    }
    val pfandLabel = if (item.product.pfandAmount > 0) {
        stringResource(
            R.string.p_pfand_x,
            money(item.product.pfandAmount * item.listItem.quantity)
        )
    } else {
        null
    }
    val meta = listOfNotNull(quantityLabel, priceLabel, pfandLabel).joinToString("  ·  ")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.surface)
            .testTag("market_row_$rowId")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MarketTokens.rowHeight)
                // Tüm satır tek bir onay kutusu gibi davranır: TalkBack adı,
                // miktarı ve işaretli durumunu tek düğümde okur.
                .toggleable(value = purchased, role = Role.Checkbox) { onToggle() }
                // Ad + miktar/fiyat tek düğümde birleşir; TalkBack "checkbox,
                // işaretli/işaretsiz" durumunu aynı düğümde okur.
                .semantics(mergeDescendants = true) {
                    contentDescription = "${item.product.name}, $meta"
                }
                .testTag("market_check_$rowId")
                .padding(start = MarketTokens.space4, end = MarketTokens.space2),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProductThumb(
                product = item.product,
                modifier = Modifier
                    .size(MarketTokens.rowThumb)
                    .alpha(thumbAlpha),
                cornerRadius = MarketTokens.radiusSm,
                onClick = onAvatarClick?.let { click -> { click(item.product) } }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = MarketTokens.space3, end = MarketTokens.space2)
            ) {
                Text(
                    text = item.product.name,
                    color = if (purchased) palette.ink2 else palette.ink,
                    fontSize = MarketTokens.rowTitleSize,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (purchased) TextDecoration.LineThrough else TextDecoration.None
                )
                Surface(
                    onClick = { expanded = !expanded },
                    shape = RoundedCornerShape(MarketTokens.radiusXs),
                    color = Color.Transparent,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .testTag("market_qty_$rowId")
                ) {
                    Text(
                        text = meta,
                        color = palette.ink2,
                        fontSize = MarketTokens.rowMetaSize,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(MarketTokens.touchTarget)
                    // Daire yalnızca görsel; dokunuşu üstteki satır karşılar.
                    .testTag("market_check_visual_$rowId"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(MarketTokens.checkSize)
                        .background(color = checkFill, shape = CircleShape)
                        .border(width = 1.5.dp, color = checkOutline, shape = CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (purchased) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        // Animasyonsuz koşullu çizim: animasyon ölçeği 0 olan cihazlarda da
        // hızlı adet aksiyonları görünür kalır.
        if (expanded) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = MarketTokens.space4 + MarketTokens.rowThumb + MarketTokens.space3,
                        end = MarketTokens.space4,
                        bottom = MarketTokens.space2
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MarketTokens.space2)
            ) {
                // Alınan satırda adet değişmez ama Sil her zaman erişilebilir kalır.
                if (!purchased) {
                    MarketStepButton(
                        icon = Icons.Outlined.Remove,
                        enabled = item.listItem.quantity > 1.0,
                        description = stringResource(R.string.s_azalt),
                        tag = "market_minus_$rowId"
                    ) { onQuantityChange(-1.0) }

                    Text(
                        text = quantityLabel,
                        color = palette.ink,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(min = 56.dp)
                    )

                    MarketStepButton(
                        icon = Icons.Default.Add,
                        enabled = item.listItem.quantity < 999.0,
                        description = stringResource(R.string.s_artir),
                        tag = "market_plus_$rowId"
                    ) { onQuantityChange(1.0) }
                }

                Spacer(Modifier.weight(1f))

                TextButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("market_delete_$rowId")
                ) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = palette.danger,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(MarketTokens.space1))
                    Text(
                        text = stringResource(R.string.s_sil),
                        color = palette.danger,
                        fontSize = 13.sp
                    )
                }
            }
        }

        // Çizgi metinle aynı hizada başlar: görsel, adın solunda biter.
        HorizontalDivider(
            modifier = Modifier.padding(
                start = MarketTokens.space4 + MarketTokens.rowThumb + MarketTokens.space3
            ),
            thickness = 1.dp,
            color = palette.line
        )
    }
}

@Composable
private fun MarketStepButton(
    icon: ImageVector,
    enabled: Boolean,
    description: String,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .size(MarketTokens.touchTarget)
            .alpha(if (enabled) 1f else 0.35f)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .testTag(tag)
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(11.dp)
        )
    }
}
