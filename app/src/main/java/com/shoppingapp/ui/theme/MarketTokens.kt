package com.shoppingapp.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Faz 0 — ortak tasarım dili sözleşmesi.
 *
 * Aynı isimler Mürekkep'te CSS değişkeni olarak duruyor:
 * `--mk-surface`, `--mk-raised`, `--mk-line`, `--mk-ink`, `--mk-ink-2`,
 * `--mk-accent`, `--mk-accent-soft`, `--mk-ok`, `--mk-warn`, `--mk-danger`.
 * Compose tarafında MARKET
 * stili renk, yarıçap, boşluk ve puntoyu yalnızca buradan okur; böylece yeni
 * stil tema matrisini büyütmeden (5 stil × 5 palet) aynı dili konuşur.
 */
object MarketTokens {
    // Yarıçap ölçeği — 4 / 8 / 12 / 16 / 24
    val radiusXs: Dp = 4.dp
    val radiusSm: Dp = 8.dp
    val radiusMd: Dp = 12.dp
    val radiusLg: Dp = 16.dp
    val radiusXl: Dp = 24.dp
    val pill: Dp = 999.dp

    // Boşluk ölçeği — 4 / 8 / 12 / 16 / 24 / 32
    val space1: Dp = 4.dp
    val space2: Dp = 8.dp
    val space3: Dp = 12.dp
    val space4: Dp = 16.dp
    val space5: Dp = 24.dp
    val space6: Dp = 32.dp

    // İki tonlu tipografi: ad güçlü, ikincil satır küçük ve gri.
    val rowTitleSize = 16.sp
    val rowMetaSize = 12.5.sp
    val stripSize = 10.5.sp
    val headerTitleSize = 26.sp
    val headerTitleCompactSize = 20.sp

    // Dokunma hedefleri ve satır ölçüsü.
    val rowHeight: Dp = 64.dp
    val rowThumb: Dp = 48.dp
    val checkSize: Dp = 22.dp
    val touchTarget: Dp = 44.dp
}

/** MARKET yüzeyleri; palet seçiminden bağımsız olarak tek vurgu rengi taşır. */
@Immutable
data class MarketPalette(
    val surface: Color,
    val surfaceRaised: Color,
    val line: Color,
    val ink: Color,
    val ink2: Color,
    val accent: Color,
    val accentSoft: Color,
    val ok: Color,
    val warn: Color,
    val danger: Color
)

@Composable
fun marketPalette(): MarketPalette {
    val colors = MaterialTheme.colorScheme
    return MarketPalette(
        surface = colors.background,
        surfaceRaised = colors.surfaceContainerLow,
        line = colors.outlineVariant,
        ink = colors.onSurface,
        ink2 = colors.onSurfaceVariant,
        accent = colors.primary,
        accentSoft = colors.primaryContainer,
        ok = colors.primary,
        warn = colors.tertiary,
        danger = colors.error
    )
}
