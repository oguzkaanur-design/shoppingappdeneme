package com.shoppingapp.feature.stats

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.shoppingapp.money.CurrencyStore
import com.shoppingapp.money.MoneyFormat
import com.shoppingapp.R
import com.shoppingapp.text.quantityTextResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    onNavigateBack: () -> Unit = {},
    onNavigateToReport: () -> Unit = {},
    viewModel: StatsViewModel = hiltViewModel()
) {
    val statsState by viewModel.statsState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.s_istatistikler), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.s_geri))
                    }
                },
                actions = {
                    // Rapor (PDF) artık Cebim'den değil, alışveriş istatistiklerinden açılır.
                    IconButton(
                        onClick = onNavigateToReport,
                        modifier = Modifier.testTag("stats_report")
                    ) {
                        Icon(
                            Icons.Default.PictureAsPdf,
                            contentDescription = stringResource(R.string.report_title),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                // Diğer ekranlardaki gibi durum çubuğu ve zeminle aynı renk:
                // beyaz bir şerit yerine tek parça başlık alanı.
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(paddingValues),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                StatCard(
                    title = stringResource(R.string.stats_total_spending),
                    value = money(statsState.totalSpending),
                    subtitle = quantityTextResource(
                        R.plurals.stats_purchase_count_plural,
                        R.string.stats_purchase_count,
                        statsState.purchaseCount,
                        statsState.purchaseCount
                    ),
                    icon = Icons.Default.ShoppingCart
                )
            }
            item {
                BudgetCard(state = statsState, onSave = viewModel::setMonthlyLimit)
            }
            item {
                StatCard(
                    title = stringResource(R.string.stats_pfand_title),
                    value = money(statsState.pfandTotal),
                    subtitle = quantityTextResource(
                        R.plurals.stats_pfand_waiting_plural,
                        R.string.stats_pfand_waiting,
                        statsState.pfandUnits,
                        statsState.pfandUnits
                    ),
                    icon = Icons.Default.Refresh
                )
            }
            item {
                StatCard(
                    title = stringResource(R.string.stats_active_title),
                    value = quantityTextResource(
                        R.plurals.stats_active_value_plural,
                        R.string.stats_active_value,
                        statsState.activeItemCount,
                        statsState.activeItemCount
                    ),
                    subtitle = quantityTextResource(
                        R.plurals.stats_purchased_before_plural,
                        R.string.stats_purchased_before,
                        statsState.purchasedItemCount,
                        statsState.purchasedItemCount
                    ),
                    icon = Icons.Default.Star
                )
            }

            if (!statsState.hasHistory) {
                item { EmptyHistoryNotice() }
            } else {
                item { SpendingChartCard(statsState) }
                if (statsState.categories.isNotEmpty()) {
                    item { CategoryCard(statsState.categories) }
                }
                if (statsState.stores.isNotEmpty()) {
                    item { StoreCard(statsState) }
                }
                if (statsState.trends.isNotEmpty()) {
                    item { PriceTrendCard(statsState.trends) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpendingChartCard(state: StatsUiState) {
    var monthly by remember { mutableStateOf(false) }
    val periods = if (monthly) state.monthly else state.weekly

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.s_harcama_grafigi), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        if (monthly) {
                            quantityTextResource(
                                R.plurals.stats_last_months_plural,
                                R.string.stats_last_months,
                                periods.size,
                                periods.size
                            )
                        } else {
                            quantityTextResource(
                                R.plurals.stats_last_weeks_plural,
                                R.string.stats_last_weeks,
                                periods.size,
                                periods.size
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilterChip(
                    selected = !monthly,
                    onClick = { monthly = false },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    label = { Text(stringResource(R.string.s_hafta)) }
                )
                Spacer(Modifier.width(6.dp))
                FilterChip(
                    selected = monthly,
                    onClick = { monthly = true },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    label = { Text(stringResource(R.string.s_ay)) }
                )
            }
            if (periods.any { it.total > 0.0 }) {
                SpendBarChart(periods = periods, modifier = Modifier.padding(top = 12.dp))
            } else {
                // Aralıkta harcama yokken boş sütunlar göstermek yerine bunu söyle.
                Text(
                    stringResource(R.string.s_grafikler_icin_henuz_veri_yok),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp)
                )
            }
        }
    }
}

/** Compose Canvas ile çizilen basit sütun grafiği: ek kütüphane gerektirmez. */
@Composable
fun SpendBarChart(periods: List<PeriodSpend>, modifier: Modifier = Modifier) {
    if (periods.isEmpty()) return
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val valueColor = MaterialTheme.colorScheme.onSurface
    val max = periods.maxOf { it.total }.coerceAtLeast(0.01)

    Canvas(modifier = modifier.fillMaxWidth().height(178.dp)) {
        val labelHeight = 20.dp.toPx()
        val valueSpace = 16.dp.toPx()
        val chartHeight = size.height - labelHeight - valueSpace
        val slot = size.width / periods.size
        val barWidth = (slot * 0.52f).coerceAtMost(38.dp.toPx())
        val paint = Paint().apply {
            isAntiAlias = true
            textSize = 10.sp.toPx()
            textAlign = Paint.Align.CENTER
        }

        periods.forEachIndexed { index, period ->
            val centerX = slot * index + slot / 2f
            val barHeight = (period.total / max).toFloat().coerceIn(0f, 1f) * chartHeight

            drawRoundRect(
                color = trackColor.copy(alpha = 0.45f),
                topLeft = Offset(centerX - barWidth / 2f, valueSpace),
                size = Size(barWidth, chartHeight),
                cornerRadius = CornerRadius(barWidth / 2f)
            )
            if (barHeight > 0f) {
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(centerX - barWidth / 2f, valueSpace + chartHeight - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f)
                )
                paint.color = valueColor.toArgb()
                // Grafikteki tutar da kartlardakiyle aynı para biçimini kullanır:
                // 1,58 € "2" diye yuvarlanmaz.
                drawContext.canvas.nativeCanvas.drawText(
                    money(period.total),
                    centerX,
                    (valueSpace + chartHeight - barHeight - 4.dp.toPx()).coerceAtLeast(10.sp.toPx()),
                    paint
                )
            }
            paint.color = labelColor.toArgb()
            drawContext.canvas.nativeCanvas.drawText(
                period.label,
                centerX,
                size.height - 4.dp.toPx(),
                paint
            )
        }
    }
}

@Composable
private fun CategoryCard(categories: List<CategorySlice>) {
    AnalyticsCard(
        title = stringResource(R.string.stats_category_title),
        hint = stringResource(R.string.stats_category_hint)
    ) {
        categories.take(6).forEach { category ->
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        category.name,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        stringResource(R.string.p_x_3, amount(category.total)),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.width(8.dp))
                    // Yüzde, sayının ardında küçük nötr bir rozet olarak durur.
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            "%${(category.share * 100).toInt()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = category.share.toFloat().coerceIn(0f, 1f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StoreCard(state: StatsUiState) {
    AnalyticsCard(
        title = stringResource(R.string.stats_store_title),
        hint = stringResource(R.string.stats_store_hint)
    ) {
        state.stores.forEach { store ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(parseColor(store.colorHex))
                )
                Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(store.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(
                        quantityTextResource(
                            R.plurals.p_x_alisveris_x_toplam_plural,
                            R.string.p_x_alisveris_x_toplam,
                            store.visits,
                            store.visits,
                            amount(store.total)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        stringResource(R.string.p_x_3, amount(store.averageBasket)),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (state.cheapestBasket?.storeId == store.storeId) {
                        Text(stringResource(R.string.s_en_dusuk_sepet),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PriceTrendCard(trends: List<PriceTrend>) {
    val dateFormat = remember { SimpleDateFormat("d MMM", Locale.GERMANY) }
    AnalyticsCard(
        title = stringResource(R.string.stats_price_title),
        hint = stringResource(R.string.stats_price_hint)
    ) {
        trends.forEach { trend ->
            val change = trend.change
            val up = (change ?: 0.0) > 0.0
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        trend.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2
                    )
                    Text(
                        buildString {
                            append(stringResource(R.string.stats_trend_last, amount(trend.lastPrice)))
                            trend.previousPrice?.let {
                                append(" · ")
                                append(stringResource(R.string.stats_trend_previous, amount(it)))
                            }
                            append(" · ${dateFormat.format(Date(trend.lastPurchaseAt))}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (change != null) {
                    Icon(
                        if (up) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (up) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                    trend.changePercent?.let { percent ->
                        Spacer(Modifier.width(4.dp))
                        Text(
                            String.format(Locale.GERMANY, "%+.0f%%", percent),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (up) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsCard(
    title: String,
    hint: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

/**
 * Geçmiş yokken uyarı kutusu değil, diğer boş durumlarla aynı dil: yumuşak
 * daire içinde simge, ortalanmış başlık ve açıklama.
 */
@Composable
private fun EmptyHistoryNotice() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        // Kart sistemine ait görünsün diye yarı saydam değil, tam ton.
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Insights,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Text(
                stringResource(R.string.s_grafikler_icin_henuz_veri_yok),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp)
            )
            Text(
                stringResource(R.string.stats_empty_history),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

/**
 * Tek bir ölçü kartı: kart yüzeyi nötrdür, vurgu yalnızca simgede ve değerde.
 * Her karta farklı renk vermek yerine tutarlı bir hiyerarşi kullanılır.
 */
@Composable
fun StatCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Column(modifier = Modifier.padding(start = 14.dp).weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    value,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}

/**
 * Aylık bütçe kartı: bu ayın harcaması, limit ve kalan tutar. Limit yoksa
 * kart kullanıcıyı tek dokunuşla limit belirlemeye yönlendirir.
 */
@Composable
private fun BudgetCard(state: StatsUiState, onSave: (Double) -> Unit) {
    var showDialog by remember { mutableStateOf(false) }
    val overBudget = state.hasBudget && state.budgetRemaining < 0.0

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.s_aylik_butce), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        if (state.hasBudget) {
                            stringResource(
                                R.string.stats_budget_month,
                                money(state.monthSpending),
                                money(state.monthlyLimit)
                            )
                        } else {
                            stringResource(R.string.stats_budget_spent, money(state.monthSpending))
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { showDialog = true }) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = stringResource(R.string.s_butceyi_duzenle),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (state.hasBudget) {
                LinearProgressIndicator(
                    progress = state.budgetProgress,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (overBudget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Text(
                    if (overBudget) {
                        stringResource(R.string.stats_budget_over, money(-state.budgetRemaining))
                    } else {
                        stringResource(R.string.stats_budget_left, money(state.budgetRemaining))
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (overBudget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 6.dp)
                )
            } else {
                Text(stringResource(R.string.s_aylik_limit_koy_harcama_bu_kartta_ilerleme_olara),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }

    if (showDialog) {
        BudgetDialog(
            current = state.monthlyLimit,
            onDismiss = { showDialog = false },
            onSave = { value ->
                onSave(value)
                showDialog = false
            }
        )
    }
}

@Composable
private fun BudgetDialog(current: Double, onDismiss: () -> Unit, onSave: (Double) -> Unit) {
    var text by remember {
        mutableStateOf(
            if (current > 0.0) {
                if (current % 1.0 == 0.0) current.toInt().toString()
                else String.format(Locale.GERMANY, "%.2f", current).replace('.', ',')
            } else {
                ""
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.s_aylik_butce), fontWeight = FontWeight.Bold) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { value ->
                        text = value.filter { it.isDigit() || it == ',' || it == '.' }
                    },
                    label = { Text(stringResource(R.string.s_limit_euro, CurrencyStore.symbol())) },
                    placeholder = { Text(stringResource(R.string.s_orn_250)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                Text(stringResource(R.string.s_bos_birakip_kaydedersen_butce_takibi_kapanir),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(text.replace(',', '.').toDoubleOrNull() ?: 0.0)
                }
            ) { Text(stringResource(R.string.s_kaydet)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.s_vazgec)) }
        }
    )
}

private fun parseColor(hex: String): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }
        .getOrDefault(Color(0xFF047857))

private fun money(value: Double): String = MoneyFormat.amount(value)

private fun amount(value: Double): String = MoneyFormat.amount(value)
