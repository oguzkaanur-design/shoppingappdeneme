package com.shoppingapp.feature.pantry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.shoppingapp.R
import com.shoppingapp.text.quantityTextResource
import com.shoppingapp.ui.components.ProductIcons
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * "Önce bunu kullan": mevcut kiler kayıtlarını gerçek son kullanma tarihine
 * göre sıralar. Tarihi olmayanlar ayrı bölümde kalır; tarih tahmin edilmez.
 *
 * "Kullanıldı" mevcut stok düşme akışını, "Listeye ekle" mevcut kiler→liste
 * köprüsünü kullanır. Silme veya başka geri alınamaz bir işlem yoktur.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UseFirstScreen(
    onNavigateBack: () -> Unit,
    viewModel: PantryViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val message by viewModel.message.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    val groups = remember(state.entries) {
        UseFirstPlanner.groups(state.entries.map { it.row })
    }

    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.dismissMessage()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.use_first_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = quantityTextResource(
                                R.plurals.p_x_urun_plural,
                                R.string.p_x_urun,
                                state.entries.size,
                                state.entries.size
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.Default.ArrowBack,
                            contentDescription = stringResource(R.string.s_geri)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        when {
            state.loading -> Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }

            groups.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.s_kiler_bos),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                groups.forEach { group ->
                    item(key = "header-${group.bucket}") {
                        UseFirstSectionHeader(group)
                    }
                    items(group.entries, key = { "${group.bucket}-${it.row.id}" }) { entry ->
                        UseFirstItemCard(
                            entry = entry,
                            onUsed = { viewModel.changeQuantity(entry.row, -1.0) },
                            onAddToList = { viewModel.addToList(entry.row) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UseFirstSectionHeader(group: UseFirstGroup) {
    val (title, hint) = when (group.bucket) {
        UseFirstBucket.EXPIRED -> stringResource(R.string.pantry_expired) to null
        UseFirstBucket.SOON -> stringResource(R.string.pantry_expiring_title) to
            quantityTextResource(
                R.plurals.pantry_expiring_hint_plural,
                R.string.pantry_expiring_hint,
                PantrySummary.EXPIRY_SOON_DAYS.toInt(),
                PantrySummary.EXPIRY_SOON_DAYS.toInt()
            )
        UseFirstBucket.LATER -> stringResource(R.string.use_first_later) to null
        UseFirstBucket.UNDATED -> stringResource(R.string.use_first_undated) to null
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (group.bucket == UseFirstBucket.EXPIRED) 4.dp else 12.dp, bottom = 2.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = when (group.bucket) {
                    UseFirstBucket.EXPIRED -> MaterialTheme.colorScheme.error
                    UseFirstBucket.SOON -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.weight(1f)
            )
            Text(
                text = quantityTextResource(
                    R.plurals.p_x_urun_plural,
                    R.string.p_x_urun,
                    group.entries.size,
                    group.entries.size
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        hint?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun UseFirstItemCard(
    entry: PantryRowUi,
    onUsed: () -> Unit,
    onAddToList: () -> Unit
) {
    val row = entry.row
    val status = entry.status
    val container = when (status.expiryLevel) {
        ExpiryLevel.EXPIRED -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
        ExpiryLevel.SOON -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    }
    val dateColor = when (status.expiryLevel) {
        ExpiryLevel.EXPIRED -> MaterialTheme.colorScheme.error
        ExpiryLevel.SOON -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = container)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = ProductIcons.forCategory(row.categoryId),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(
                        text = row.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.padding(top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(
                                R.string.p_x_x_4,
                                quantity(row.currentQuantity),
                                row.unit
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        StatusLabel(status)
                    }
                    row.expiryDate?.let { expiry ->
                        Text(
                            text = stringResource(R.string.pantry_expiry_chip, dateLabel(expiry)),
                            style = MaterialTheme.typography.bodySmall,
                            color = dateColor,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onUsed,
                    enabled = row.currentQuantity > 0.0,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.use_first_used))
                }
                OutlinedButton(
                    onClick = onAddToList,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Default.AddShoppingCart,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.s_listeye_ekle))
                }
            }
        }
    }
}

@Composable
private fun StatusLabel(status: PantryStatus) {
    val labelRes: Int? = when {
        status.expiryLevel == ExpiryLevel.EXPIRED -> R.string.pantry_expired
        status.expiryLevel == ExpiryLevel.SOON -> R.string.pantry_status_expiring
        status.level == PantryLevel.EMPTY -> R.string.pantry_status_empty
        else -> null
    }
    if (labelRes != null) {
        val background = when {
            status.expiryLevel == ExpiryLevel.EXPIRED -> MaterialTheme.colorScheme.errorContainer
            status.expiryLevel == ExpiryLevel.SOON -> MaterialTheme.colorScheme.tertiaryContainer
            else -> MaterialTheme.colorScheme.surfaceVariant
        }
        Surface(
            shape = MaterialTheme.shapes.small,
            color = background
        ) {
            Text(
                text = stringResource(labelRes),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

private fun quantity(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString()
    else String.format(Locale.GERMANY, "%.1f", value)

private fun dateLabel(epochMs: Long): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
        .format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalDate())
