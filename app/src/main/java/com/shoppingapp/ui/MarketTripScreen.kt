package com.shoppingapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.shoppingapp.R
import com.shoppingapp.data.model.PantryRow
import com.shoppingapp.data.model.Store
import com.shoppingapp.feature.pantry.PantryViewModel
import com.shoppingapp.text.quantityTextResource

internal object MarketTripTestTags {
    const val LIST = "market_trip_list"
    const val QUICK_ADD = "market_trip_quick_add"
    const val PANTRY_SUGGESTIONS = "market_trip_pantry_suggestions"
    const val COMPLETE = "market_trip_complete"
}

/**
 * "Markete çıkıyorum": mevcut alışveriş listesinin raf/reyon odaklı görünümü.
 *
 * Liste verisi [ShoppingViewModel] üzerinden gelir; kritik kiler önerileri ise
 * `PantrySummary` durumlarından üretilen [PantryViewModel] kritik listesidir.
 * Yeni DAO, ağ çağrısı veya mağaza entegrasyonu yoktur. Hızlı ekleme mevcut
 * `addNewItem` akışını, satıra dokunma ise mevcut `togglePurchased` akışını
 * kullanır. Alışverişi bitirme de mevcut `completePurchase` ve receipt akışını
 * yeniden kullanır.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketTripScreen(
    onNavigateBack: () -> Unit,
    viewModel: ShoppingViewModel = hiltViewModel(),
    pantryViewModel: PantryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val pantryState by pantryViewModel.uiState.collectAsState()
    val receipt by viewModel.receipt.collectAsState()
    val selectedStore = uiState.selectedStore
    val focusManager = LocalFocusManager.current
    var quickName by rememberSaveable { mutableStateOf("") }
    var showCompleteDialog by rememberSaveable { mutableStateOf(false) }

    val groups = MarketTripGrouping.groups(uiState.pendingItems, selectedStore)
    val suggestions = MarketTripSuggestions.rows(
        critical = pantryState.critical,
        pendingProductIds = uiState.pendingItems.map { it.product.id }.toSet()
    )
    val uncertainLabel = stringResource(R.string.market_trip_uncertain)
    val storeLabel = selectedStore?.name ?: stringResource(R.string.store_all)
    // Mağaza filtresi tüm listeyi gizliyorsa "liste boş" demek yanıltıcı olur.
    val filterHidesAll = uiState.items.isEmpty() &&
        uiState.totalItemCount > 0 &&
        uiState.selectedStoreId != null

    fun addQuickItem() {
        val name = quickName.trim()
        if (name.isEmpty()) return
        // Alanı hemen temizle: klavye ve düğme aynı anda ikinci bir satır eklemesin.
        quickName = ""
        focusManager.clearFocus()
        viewModel.addNewItem(
            name = name,
            storeId = uiState.selectedStoreId ?: 0L,
            categoryId = 0L,
            quantity = 1.0,
            unit = "Adet",
            pfandAmount = 0.0,
            priceEuro = 0.0
        )
    }

    fun addPantrySuggestion(row: PantryRow) {
        pantryViewModel.addToList(row, storeId = uiState.selectedStoreId)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    // Sayılar hemen altındaki özet kartında var; başlıkta tekrar yok.
                    Text(
                        text = stringResource(R.string.market_trip_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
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
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .imePadding()
        ) {
            StoreFilterRow(
                stores = uiState.stores,
                selectedStoreId = uiState.selectedStoreId,
                onSelect = viewModel::selectStoreFilter
            )
            QuickAddRow(
                value = quickName,
                onValueChange = { quickName = it },
                onAdd = ::addQuickItem
            )

            when {
                uiState.isLoading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }

                else -> LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(MarketTripTestTags.LIST),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Liste tamamen boşken "0 alınacak · 0 alındı" kartı boş durum
                    // mesajını tekrar eder; yalnızca işaretlenecek bir şey varsa göster.
                    if (uiState.items.isNotEmpty()) {
                        item(key = "market-trip-summary") {
                            MarketTripSummary(
                                pending = uiState.pendingItems.size,
                                purchased = uiState.purchasedItems.size,
                                storeLabel = storeLabel,
                                onComplete = { showCompleteDialog = true }
                            )
                        }
                    }

                    if (suggestions.isNotEmpty()) {
                        item(key = "market-trip-pantry-suggestions") {
                            MarketTripPantrySuggestions(
                                rows = suggestions,
                                onAdd = ::addPantrySuggestion
                            )
                        }
                    }

                    if (uiState.items.isEmpty() && suggestions.isEmpty()) {
                        item(key = "market-trip-empty") {
                            MarketTripEmpty(
                                // Boş durum kalan alanın ortasında dursun; üstte
                                // toplanmış simge ekranın boşluğunu vurguluyordu.
                                modifier = Modifier.fillParentMaxHeight(),
                                filterHidesAll = filterHidesAll,
                                onShowAll = { viewModel.selectStoreFilter(null) }
                            )
                        }
                    }

                    groups.forEach { group ->
                        item(
                            key = "market-trip-header-${group.categoryId ?: "uncertain"}-${group.aisleNumber ?: 0}"
                        ) {
                            MarketTripSectionHeader(
                                group = group,
                                uncertainLabel = uncertainLabel
                            )
                        }
                        items(group.items, key = { "market-trip-${it.listItem.id}" }) { item ->
                            MarketTripRow(
                                item = item,
                                checked = false,
                                onToggle = { viewModel.togglePurchased(item.listItem) }
                            )
                        }
                    }

                    if (uiState.purchasedItems.isNotEmpty()) {
                        item(key = "market-trip-purchased-divider") {
                            HorizontalDivider(
                                modifier = Modifier.padding(top = 18.dp),
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                        }
                        item(key = "market-trip-purchased-header") {
                            Text(
                                text = stringResource(
                                    R.string.p_alinanlar_x,
                                    uiState.purchasedItems.size
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
                            )
                        }
                        items(
                            uiState.purchasedItems,
                            key = { "market-trip-purchased-${it.listItem.id}" }
                        ) { item ->
                            MarketTripRow(
                                item = item,
                                checked = true,
                                onToggle = { viewModel.togglePurchased(item.listItem) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCompleteDialog) {
        CompletePurchaseDialog(
            lines = uiState.pendingItems,
            onDismiss = { showCompleteDialog = false },
            onConfirm = { prices ->
                viewModel.completePurchase(prices)
                showCompleteDialog = false
            }
        )
    }

    receipt?.let {
        ReceiptDialog(receipt = it, onDismiss = viewModel::dismissReceipt)
    }
}

@Composable
private fun MarketTripPantrySuggestions(
    rows: List<PantryRow>,
    onAdd: (PantryRow) -> Unit
) {
    val addLabel = stringResource(R.string.s_listeye_ekle)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(MarketTripTestTags.PANTRY_SUGGESTIONS),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.pantry_critical_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = quantityTextResource(
                        R.plurals.p_x_urun_plural,
                        R.string.p_x_urun,
                        rows.size,
                        rows.size
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.7f)
                )
            }
            Text(
                text = stringResource(R.string.pantry_critical_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.75f)
            )
            rows.forEachIndexed { index, row ->
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 2.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClickLabel = addLabel) { onAdd(row) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = row.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(
                                R.string.p_x_x_4,
                                quantity(row.currentQuantity),
                                row.unit
                            ) + " · " + stringResource(
                                R.string.p_esik_x,
                                quantity(row.minThreshold)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.75f)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Icon(
                        imageVector = Icons.Default.AddShoppingCart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickAddRow(
    value: String,
    onValueChange: (String) -> Unit,
    onAdd: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .weight(1f)
                .testTag(MarketTripTestTags.QUICK_ADD),
            placeholder = { Text(stringResource(R.string.s_urun_adi)) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onAdd() })
        )
        FilledIconButton(
            onClick = onAdd,
            enabled = value.isNotBlank(),
            modifier = Modifier
                .padding(start = 8.dp)
                .size(52.dp),
            // Pasifken koyu gri blok yerine sakin, açık bir daire.
            colors = IconButtonDefaults.filledIconButtonColors(
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
            )
        ) {
            Icon(
                Icons.Default.Add,
                contentDescription = stringResource(R.string.s_listeye_ekle)
            )
        }
    }
}

/**
 * Liste boşken tek satırlık metin yerine diğer ekranlardaki boş durum dili:
 * yumuşak daire içinde simge, ortalanmış başlık ve kısa açıklama.
 */
@Composable
private fun MarketTripEmpty(
    modifier: Modifier = Modifier,
    filterHidesAll: Boolean,
    onShowAll: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 36.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Storefront,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
        }
        Text(
            stringResource(
                if (filterHidesAll) R.string.market_trip_filter_empty else R.string.s_liste_henuz_bos
            ),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 14.dp)
        )
        if (filterHidesAll) {
            // Mağaza çubuğundaki "Tümü" ile aynı eylem, ama boş ekranda görünür.
            TextButton(
                onClick = onShowAll,
                modifier = Modifier.padding(top = 6.dp)
            ) {
                Text(stringResource(R.string.store_all))
            }
        } else {
            Text(
                stringResource(R.string.market_trip_empty_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

@Composable
private fun MarketTripSummary(
    pending: Int,
    purchased: Int,
    storeLabel: String,
    onComplete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.s_bugunku_liste),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                    )
                    Text(
                        text = stringResource(R.string.p_x_alinacak_x_alindi, pending, purchased),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                // Seçili mağaza bir eylem gibi değil, etiket gibi okunur.
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.08f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Storefront,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = storeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (pending > 0) {
                Button(
                    onClick = onComplete,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .testTag(MarketTripTestTags.COMPLETE)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.s_alisverisi_tamamla))
                }
            }
        }
    }
}

@Composable
private fun MarketTripSectionHeader(
    group: MarketTripGroup,
    uncertainLabel: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        group.aisleNumber?.let { number ->
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = stringResource(R.string.p_reyon_x, number),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = if (group.isUncertain) {
                uncertainLabel
            } else {
                group.categoryName ?: stringResource(R.string.aisle_other)
            },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = if (group.isUncertain) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = quantityTextResource(
                R.plurals.p_x_urun_plural,
                R.string.p_x_urun,
                group.items.size,
                group.items.size
            ),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MarketTripRow(
    item: UiShoppingItem,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(onClick = onToggle),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (checked) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (checked) 0.dp else 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = { onToggle() }
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 2.dp)
            ) {
                Text(
                    text = item.product.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
                    color = if (checked) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(
                            R.string.p_x_x_4,
                            quantity(item.listItem.quantity),
                            item.product.unit
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    item.store?.let { store: Store ->
                        // Marka rengi yerine nötr etiket: açık paletlerde kontrast
                        // garanti, ana listedeki mağaza etiketiyle aynı dil.
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Storefront,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = store.name,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
