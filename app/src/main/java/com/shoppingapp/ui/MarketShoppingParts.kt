package com.shoppingapp.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shoppingapp.R
import com.shoppingapp.data.model.Store
import com.shoppingapp.text.quantityTextResource
import com.shoppingapp.ui.theme.MarketTokens
import com.shoppingapp.ui.theme.marketPalette
import java.util.Locale

/**
 * MARKET başlığı (K4): büyük başlık, liste seçici pill, sağda sepet toplamı.
 * Fotoğraftaki üye avatarları bilinçli olarak yok; gerçek paylaşım (K9) gelene
 * kadar sahte bir sosyal katman göstermiyoruz.
 */
@Composable
internal fun MarketListHeader(
    stores: List<Store>,
    selectedStoreId: Long?,
    onSelectStore: (Long?) -> Unit,
    pendingCount: Int,
    euroTotal: Double,
    pfandTotal: Double,
    compact: Boolean = false,
    onComplete: () -> Unit
) {
    val palette = marketPalette()
    val selectedStore = stores.firstOrNull { it.id == selectedStoreId }
    var pickerOpen by remember { mutableStateOf(false) }
    val countText = quantityTextResource(
        R.plurals.p_x_urun_plural,
        R.string.p_x_urun,
        pendingCount,
        pendingCount
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = MarketTokens.space5,
                end = MarketTokens.space4,
                top = if (compact) MarketTokens.space1 else MarketTokens.space2
            )
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.s_alisveris_listesi),
                color = palette.ink,
                fontSize = if (compact) MarketTokens.headerTitleCompactSize else MarketTokens.headerTitleSize,
                lineHeight = if (compact) 24.sp else 32.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (compact) {
                // Yatay kısa ekranda başlık tek satır kalır, adet yanında durur.
                Text(
                    text = countText,
                    color = palette.ink2,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(end = MarketTokens.space1)
                )
            }
            if (pendingCount > 0) {
                if (compact) {
                    IconButton(
                        onClick = onComplete,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag(ShoppingScreenTestTags.SUMMARY_COMPLETE)
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = stringResource(R.string.s_alisverisi_tamamla),
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    TextButton(
                        onClick = onComplete,
                        contentPadding = PaddingValues(horizontal = MarketTokens.space2),
                        modifier = Modifier.testTag(ShoppingScreenTestTags.SUMMARY_COMPLETE)
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(MarketTokens.space1))
                        Text(
                            text = stringResource(R.string.s_tamamla),
                            color = palette.accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        if (!compact) {
            Text(
                text = countText,
                color = palette.ink2,
                fontSize = MarketTokens.rowMetaSize,
                modifier = Modifier.padding(top = 1.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    top = if (compact) MarketTokens.space1 else MarketTokens.space3,
                    bottom = if (compact) MarketTokens.space1 else MarketTokens.space2
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                Surface(
                    onClick = { pickerOpen = true },
                    shape = RoundedCornerShape(MarketTokens.pill),
                    color = palette.surfaceRaised,
                    border = BorderStroke(1.dp, palette.line),
                    modifier = Modifier.testTag("market_store_pill")
                ) {
                    Row(
                        // Market filtresi tek dokunuşluk bir kontrol: 44 dp hedef.
                        modifier = Modifier
                            .heightIn(min = MarketTokens.touchTarget)
                            .wrapContentHeight()
                            .padding(start = MarketTokens.space3, end = MarketTokens.space2),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            // Pill bir market filtresi açar; etiketi de onu söyler.
                            text = selectedStore?.name
                                ?: stringResource(R.string.s_tum_marketler),
                            color = palette.ink,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = palette.ink2,
                            modifier = Modifier
                                .padding(start = MarketTokens.space1)
                                .size(16.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = pickerOpen,
                    onDismissRequest = { pickerOpen = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.store_all)) },
                        modifier = Modifier.testTag("market_store_all"),
                        onClick = {
                            pickerOpen = false
                            onSelectStore(null)
                        }
                    )
                    stores.forEach { store ->
                        DropdownMenuItem(
                            text = { Text(store.name) },
                            onClick = {
                                pickerOpen = false
                                onSelectStore(store.id)
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = money(euroTotal),
                    color = palette.ink,
                    fontSize = if (compact) 14.sp else 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (pfandTotal > 0.0 && !compact) {
                    Text(
                        text = stringResource(R.string.p_pfand_x, money(pfandTotal)),
                        color = palette.ink2,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

/**
 * Kategori şeridi: ince zemin, küçük büyük harfli ad, adet ve sağda "Ekle".
 * Boş kategoride de görünür; ürün eklemek için mağazanın reyon sırasını izler.
 */
@Composable
internal fun MarketCategoryStrip(
    title: String,
    count: Int,
    tag: String,
    onAdd: () -> Unit
) {
    val palette = marketPalette()
    val addLabel = stringResource(R.string.s_ekle)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surfaceRaised)
            .heightIn(min = MarketTokens.touchTarget)
            .padding(start = MarketTokens.space5, end = MarketTokens.space1),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title.uppercase(Locale.getDefault()),
            color = palette.ink2,
            fontSize = MarketTokens.stripSize,
            lineHeight = 15.sp,
            // Yarım kalın + sıkı izleme: reyon başlığı bağırmadan ayrışır.
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = count.toString(),
            color = palette.ink2,
            fontSize = 11.sp,
            modifier = Modifier.padding(start = MarketTokens.space2)
        )
        TextButton(
            onClick = onAdd,
            contentPadding = PaddingValues(horizontal = MarketTokens.space2),
            modifier = Modifier
                .height(MarketTokens.touchTarget)
                .testTag(tag)
                // Düğüm adı kategoriyi de söyler: "Ekle Süt Ürünleri".
                .semantics(mergeDescendants = true) {
                    contentDescription = "$addLabel $title"
                }
        ) {
            Text(
                text = addLabel,
                color = palette.accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/**
 * K5 — yüzen "Ürün ekle" pill'i. Tek ana aksiyon; barkod tarama pill'in içinde
 * ikincil bir ikon olarak durur. Liste kaydırılınca görünürlüğü çağıran taraf
 * yönetir, böylece alt gezinme çubuğuyla çakışmaz.
 */
@Composable
internal fun MarketAddPill(
    visible: Boolean,
    onAdd: () -> Unit,
    onScan: () -> Unit
) {
    val palette = marketPalette()
    val onAccent = MaterialTheme.colorScheme.onPrimary

    // Görünürlük animasyona bağlı değil: Android'de animasyon ölçeği 0 olan
    // cihazlarda AnimatedVisibility içeriği hiç çizilmeyebiliyor. Kaydırınca
    // gizleme davranışı korunur, ilk karede pill her zaman görünür.
    if (visible) {
        Surface(
            shape = RoundedCornerShape(MarketTokens.pill),
            color = palette.accent,
            contentColor = onAccent,
            shadowElevation = 6.dp
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clickable(role = Role.Button, onClick = onAdd)
                        .testTag("market_add_pill")
                        .padding(
                            start = MarketTokens.space5,
                            end = MarketTokens.space3,
                            top = 14.dp,
                            bottom = 14.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = null,
                        tint = onAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(MarketTokens.space2))
                    Text(
                        text = stringResource(R.string.s_urun_ekle),
                        color = onAccent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(22.dp)
                        .background(onAccent.copy(alpha = 0.35f))
                )
                IconButton(
                    onClick = onScan,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("market_scan")
                ) {
                    Icon(
                        Icons.Default.QrCodeScanner,
                        contentDescription = stringResource(R.string.s_barkod_tara),
                        tint = onAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
