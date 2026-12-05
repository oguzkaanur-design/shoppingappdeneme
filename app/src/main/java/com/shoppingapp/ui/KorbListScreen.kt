package com.shoppingapp.ui

import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Recycling
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.ShoppingBasket
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.shoppingapp.R
import com.shoppingapp.data.catalog.ProductAvatars
import com.shoppingapp.data.model.Category
import com.shoppingapp.data.model.LastPriceRow
import com.shoppingapp.data.model.Product
import com.shoppingapp.data.model.Store
import com.shoppingapp.feature.share.ListShare
import com.shoppingapp.feature.share.ShareLine
import com.shoppingapp.feature.share.ShareStrings
import com.shoppingapp.text.quantityText
import com.shoppingapp.ui.components.AddProductSheet
import com.shoppingapp.ui.components.ProductAvatarPickerDialog
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.launch

/**
 * Ana listenin ekran ölçüsü eşikleri. Ekran da testler de aynı değerleri
 * kullanır; eşiği değiştirmek için tek yer burasıdır.
 */
internal object KorbLayoutSpec {
    /** Bu yüksekliğin altında başlık kompakt çizilir (yatay telefon ≈360-430 dp). */
    const val COMPACT_HEIGHT_DP = 520

    /** Bu genişliğin altında punto ve boşluklar küçülür. */
    const val NARROW_WIDTH_DP = 360
}

/** Başlık ve liste satırlarının yan boşluğu; dar ekranda bir kademe azalır. */
private fun korbSidePadding(narrow: Boolean): Dp = if (narrow) 12.dp else 16.dp

/**
 * Ana ekran — "Market Listesi".
 *
 * Tasarım, kullanıcının verdiği çalışan HTML prototipinin birebir Compose
 * karşılığıdır: büyük başlık, üç istatistik kartı, ilerleme çubuğu, tek satır
 * ürün ekleme, arama, market çipleri, kategori başlıkları, emoji avatarlı
 * satırlar ve "Alındı" bölümü. Prospektüs, kiler ve diğer ekranlar bu tasarıma
 * dahil değildir.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KorbListScreen(
    onNavigateToStats: () -> Unit,
    onNavigateToPfand: () -> Unit = {},
    onNavigateToScanner: () -> Unit,
    onNavigateToBackup: () -> Unit = {},
    onNavigateToReceipt: () -> Unit = {},
    onNavigateToMarketTrip: () -> Unit = {},
    openAddOnStart: Boolean = false,
    onAddRequestHandled: () -> Unit = {},
    closeAddOnStart: Boolean = false,
    onCloseAddRequestHandled: () -> Unit = {},
    viewModel: ShoppingViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val receipt by viewModel.receipt.collectAsState()
    val message by viewModel.message.collectAsState()
    val palette = korbListPalette()
    // Kısa ekranda (yatay telefon, küçük portre, kısa pencere) başlık kompakt
    // çizilir ve eylemler üstte sabit kalır; dar genişlikte punto/boşluklar
    // küçülür, böylece liste ekrandan taşmaz.
    val configuration = LocalConfiguration.current
    val compactHeight = configuration.screenHeightDp < KorbLayoutSpec.COMPACT_HEIGHT_DP
    val narrowWidth = configuration.screenWidthDp < KorbLayoutSpec.NARROW_WIDTH_DP
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    // Başlık blok kaydırılıp ekrandan çıkınca kompakt tamamlama çubuğu görünür.
    val compactActionsVisible by remember(compactHeight) {
        derivedStateOf { compactHeight && listState.firstVisibleItemIndex > 0 }
    }

    var addText by remember { mutableStateOf("") }
    var searchText by remember { mutableStateOf("") }
    var storeFilterId by remember { mutableStateOf<Long?>(null) }
    var sheetItemId by remember { mutableStateOf<Long?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showCompleteDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var avatarTarget by remember { mutableStateOf<Product?>(null) }

    val addSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val itemSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val visibleItems = uiState.items.filter { item ->
        (storeFilterId == null || item.listItem.storeId == storeFilterId) &&
            (searchText.isBlank() ||
                item.product.name.contains(searchText.trim(), ignoreCase = true))
    }
    val pending = visibleItems.filter { !it.listItem.isPurchased }
    val purchased = visibleItems.filter { it.listItem.isPurchased }
    val basketEstimate = visibleItems.sumOf { it.product.priceEuro * it.listItem.quantity }
    val progress = if (visibleItems.isEmpty()) {
        0f
    } else {
        purchased.size.toFloat() / visibleItems.size.toFloat()
    }
    val remainingByStore = uiState.pendingItems
        .groupBy { it.listItem.storeId }
        .mapValues { entry -> entry.value.size }

    // Kategori sırası: tanımlı kategoriler, en sonda "Diğer".
    val groups: List<Pair<String, List<UiShoppingItem>>> = buildList {
        uiState.categories.forEach { category ->
            val rows = pending.filter { it.category?.id == category.id }
            if (rows.isNotEmpty()) {
                add(
                    (categoryEmoji(category) + " " + category.displayName()) to rows
                )
            }
        }
        val rest = pending.filter { row ->
            uiState.categories.none { it.id == row.category?.id }
        }
        if (rest.isNotEmpty()) {
            add(("🛍️ " + context.getString(R.string.aisle_other)) to rest)
        }
    }

    val suggestions = remember(addText, uiState.items) {
        if (addText.isBlank() || addText.any { it == ',' || it == ';' }) {
            emptyList()
        } else {
            uiState.items
                .filter { it.product.name.contains(addText.trim(), ignoreCase = true) }
                .take(6)
        }
    }

    val sheetItem = sheetItemId?.let { id -> uiState.items.firstOrNull { it.listItem.id == id } }

    fun addEntry(entry: QuickEntry) {
        val existing = uiState.pendingItems.firstOrNull {
            it.product.name.equals(entry.name, ignoreCase = true)
        }
        if (existing != null) {
            viewModel.changeQuantity(existing.listItem, entry.quantity)
        } else {
            viewModel.quickAdd(entry.name, entry.storeId, entry.quantity, entry.unit)
        }
    }

    fun submitAdd() {
        val text = addText.trim()
        if (text.isBlank()) return
        parseQuickEntries(text, uiState.stores).forEach(::addEntry)
        addText = ""
    }

    fun deleteWithUndo(item: UiShoppingItem) {
        viewModel.deleteItem(item.listItem)
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = context.getString(R.string.korb_deleted, item.product.name),
                actionLabel = context.getString(R.string.korb_undo),
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.restoreItem(item)
            }
        }
    }

    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.dismissMessage()
        }
    }

    LaunchedEffect(openAddOnStart) {
        if (!openAddOnStart) return@LaunchedEffect
        showAddDialog = true
        onAddRequestHandled()
    }

    LaunchedEffect(closeAddOnStart) {
        if (!closeAddOnStart) return@LaunchedEffect
        showAddDialog = false
        onCloseAddRequestHandled()
    }

    Scaffold(
        containerColor = palette.bg,
        topBar = {
            if (compactActionsVisible) {
                KorbCompactActionBar(
                    pendingCount = pending.size,
                    purchasedCount = purchased.size,
                    palette = palette,
                    onComplete = { showCompleteDialog = true }
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .testTag(ShoppingScreenTestTags.LIST),
            contentPadding = PaddingValues(bottom = if (compactHeight) 12.dp else 24.dp)
        ) {
            item(key = "header") {
                KorbListHeader(
                    palette = palette,
                    pendingCount = pending.size,
                    purchasedCount = purchased.size,
                    basketEstimate = basketEstimate,
                    progress = progress,
                    addText = addText,
                    onAddTextChange = { addText = it },
                    onAdd = { submitAdd() },
                    suggestions = suggestions,
                    onSuggestion = { item ->
                        addText = ""
                        addEntry(
                            QuickEntry(
                                name = item.product.name,
                                storeId = item.listItem.storeId,
                                quantity = 1.0,
                                unit = item.product.unit
                            )
                        )
                    },
                    searchText = searchText,
                    onSearchTextChange = { searchText = it },
                    stores = uiState.stores,
                    storeFilterId = storeFilterId,
                    onStoreFilter = { storeFilterId = it },
                    remainingByStore = remainingByStore,
                    compact = compactHeight,
                    narrow = narrowWidth,
                    onComplete = { showCompleteDialog = true }
                ) { closeMenu ->
                    if (uiState.pendingItems.isNotEmpty()) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.s_alisverisi_tamamla)) },
                            leadingIcon = { Icon(Icons.Default.CheckCircle, contentDescription = null) },
                            modifier = Modifier.testTag(ShoppingScreenTestTags.SUMMARY_COMPLETE),
                            onClick = {
                                closeMenu()
                                showCompleteDialog = true
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.korb_add_details)) },
                        leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                        onClick = {
                            closeMenu()
                            showAddDialog = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.s_pfand)) },
                        leadingIcon = { Icon(Icons.Outlined.Recycling, contentDescription = null) },
                        modifier = Modifier.testTag("shopping_menu_pfand"),
                        onClick = {
                            closeMenu()
                            onNavigateToPfand()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.s_listeyi_paylas)) },
                        leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                        enabled = uiState.pendingItems.isNotEmpty(),
                        onClick = {
                            closeMenu()
                            shareKorbList(context, uiState)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.s_fisle_tamamla)) },
                        leadingIcon = { Icon(Icons.Default.ReceiptLong, contentDescription = null) },
                        onClick = {
                            closeMenu()
                            onNavigateToReceipt()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.s_son_alisverisi_tekrarla)) },
                        leadingIcon = { Icon(Icons.Default.History, contentDescription = null) },
                        enabled = uiState.frequent.isNotEmpty(),
                        onClick = {
                            closeMenu()
                            viewModel.repeatLastPurchase()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.s_istatistikler)) },
                        leadingIcon = { Icon(Icons.Default.Insights, contentDescription = null) },
                        modifier = Modifier.testTag("shopping_menu_stats"),
                        onClick = {
                            closeMenu()
                            onNavigateToStats()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.market_trip_title)) },
                        leadingIcon = { Icon(Icons.Default.Storefront, contentDescription = null) },
                        onClick = {
                            closeMenu()
                            onNavigateToMarketTrip()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.s_barkod_tara)) },
                        leadingIcon = { Icon(Icons.Default.QrCodeScanner, contentDescription = null) },
                        onClick = {
                            closeMenu()
                            onNavigateToScanner()
                        }
                    )
                    if (uiState.purchasedItems.isNotEmpty()) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.korb_clear_done)) },
                            leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
                            onClick = {
                                closeMenu()
                                viewModel.clearPurchased()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.s_yedekleme_ve_ayarlar)) },
                        leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                        onClick = {
                            closeMenu()
                            onNavigateToBackup()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.s_alisveris_verilerini_sifirla)) },
                        leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
                        onClick = {
                            closeMenu()
                            showResetDialog = true
                        }
                    )
                }
            }

            groups.forEach { (title, rows) ->
                item(key = "group-$title") {
                    KorbCategoryHeader(title = title, palette = palette)
                }
                items(rows, key = { it.listItem.id }) { item ->
                    KorbItemRow(
                        item = item,
                        palette = palette,
                        onToggle = { viewModel.togglePurchased(item.listItem) },
                        onOpen = { sheetItemId = item.listItem.id },
                        onDelete = { deleteWithUndo(item) },
                        onAvatar = { avatarTarget = item.product },
                        narrow = narrowWidth,
                        onPrice = { price -> viewModel.changePrice(item.product, price) },
                        lastPriceOf = { productId -> viewModel.lastPriceFor(productId) }
                    )
                }
            }

            if (pending.isEmpty() && purchased.isEmpty()) {
                item(key = "empty") {
                    // Boş liste bir cümle değil, bir durum: simge alanı listenin
                    // bittiğini söyler, mesaj tek satırda kutlar.
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = korbSidePadding(narrowWidth),
                                end = korbSidePadding(narrowWidth),
                                top = 28.dp,
                                bottom = 20.dp
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(palette.soft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.ShoppingBasket,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.korb_empty_list),
                            fontSize = 16.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.text,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 14.dp)
                        )
                    }
                }
            }

            if (purchased.isNotEmpty()) {
                item(key = "done-header") {
                    KorbCategoryHeader(
                        title = "✅ " + stringResource(R.string.korb_done),
                        palette = palette
                    )
                }
                items(purchased, key = { "done-${it.listItem.id}" }) { item ->
                    KorbItemRow(
                        item = item,
                        palette = palette,
                        onToggle = { viewModel.togglePurchased(item.listItem) },
                        onOpen = { sheetItemId = item.listItem.id },
                        onDelete = { deleteWithUndo(item) },
                        onAvatar = { avatarTarget = item.product },
                        narrow = narrowWidth,
                        onPrice = { price -> viewModel.changePrice(item.product, price) },
                        lastPriceOf = { productId -> viewModel.lastPriceFor(productId) }
                    )
                }
            }

            item(key = "footer") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.korb_swipe_hint),
                        fontSize = 12.sp,
                        color = palette.muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 18.dp)
                    )
                    Text(
                        text = stringResource(R.string.korb_local_only),
                        fontSize = 11.sp,
                        color = palette.muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 8.dp)
                    )
                }
            }
        }
    }

    if (sheetItem != null) {
        ModalBottomSheet(
            onDismissRequest = { sheetItemId = null },
            sheetState = itemSheetState,
            containerColor = palette.card
        ) {
            KorbItemSheet(
                item = sheetItem,
                stores = uiState.stores,
                palette = palette,
                onStore = { storeId -> viewModel.changeStore(sheetItem.listItem, storeId) },
                onQuantity = { delta -> viewModel.changeQuantity(sheetItem.listItem, delta) },
                onPrice = { price -> viewModel.changePrice(sheetItem.product, price) },
                onDelete = {
                    sheetItemId = null
                    deleteWithUndo(sheetItem)
                },
                onDismiss = { sheetItemId = null }
            )
        }
    }

    if (showAddDialog) {
        AddProductSheet(
            stores = uiState.stores,
            categories = uiState.categories,
            sheetState = addSheetState,
            onDismiss = { showAddDialog = false },
            onConfirm = { name, storeId, categoryId, qty, unit, pfand, price ->
                viewModel.addNewItem(name, storeId, categoryId, qty, unit, pfand, price)
                showAddDialog = false
            }
        )
    }

    if (showResetDialog) {
        KorbResetDialog(
            onDismiss = { showResetDialog = false },
            onConfirm = {
                viewModel.resetShoppingData()
                showResetDialog = false
            }
        )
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

    avatarTarget?.let { product ->
        ProductAvatarPickerDialog(
            productName = product.name,
            currentKey = product.avatarKey,
            categories = uiState.categories,
            onDismiss = { avatarTarget = null },
            onSelect = { key ->
                viewModel.changeAvatar(product, key)
                avatarTarget = null
            }
        )
    }
}

/**
 * HTML prototipinin renk rolleri. Değerler sabit değil, seçili paletin
 * (Yeşil / Beyaz / Siyah / Gece / Sistem) Material şemasından okunur; böylece
 * görünüm ayarındaki renk seçimi ana listede de geçerli olur.
 */
@Immutable
internal data class KorbListPalette(
    val bg: Color,
    val card: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val soft: Color,
    val line: Color,
    /** İlerleme çubuğunun boş rayı; kenarlık renginden bağımsız, her temada soluk. */
    val track: Color,
    val red: Color
)

@Composable
internal fun korbListPalette(): KorbListPalette {
    val colors = MaterialTheme.colorScheme
    // Açık paletlerde HTML'deki gibi beyaz kart + ince çizgi kalır. Koyu
    // paletlerde (Siyah/Gece) `surface` zeminden neredeyse ayırt edilmiyor ve
    // `outlineVariant` çizgisi kayboluyordu; kartı bir ton yukarı (yüzey
    // konteyneri) alıp çizgiyi temanın `outline` rengine çekiyoruz.
    // Siyah: zemin #000000, kart #141414, çizgi #525252.
    // Gece:  zemin #100818, kart #29173C, çizgi #7E5A9E.
    // Ray ise kenarlığa bağlı değil: her temada HTML'deki gibi soluk kalır.
    val dark = colors.background.luminance() < 0.5f
    return KorbListPalette(
        bg = colors.background,
        card = if (dark) colors.surfaceContainerHigh else colors.surface,
        text = colors.onSurface,
        muted = colors.onSurfaceVariant,
        accent = colors.primary,
        onAccent = colors.onPrimary,
        soft = colors.primaryContainer,
        line = if (dark) colors.outline else colors.outlineVariant,
        track = colors.outlineVariant,
        red = colors.error
    )
}

@Composable
private fun KorbListHeader(
    palette: KorbListPalette,
    pendingCount: Int,
    purchasedCount: Int,
    basketEstimate: Double,
    progress: Float,
    addText: String,
    onAddTextChange: (String) -> Unit,
    onAdd: () -> Unit,
    suggestions: List<UiShoppingItem>,
    onSuggestion: (UiShoppingItem) -> Unit,
    searchText: String,
    onSearchTextChange: (String) -> Unit,
    stores: List<Store>,
    storeFilterId: Long?,
    onStoreFilter: (Long?) -> Unit,
    remainingByStore: Map<Long, Int>,
    compact: Boolean,
    narrow: Boolean,
    onComplete: () -> Unit,
    menuContent: @Composable ColumnScope.(close: () -> Unit) -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    // Kısa yatay ekranda arama alanı yer kaplamasın diye simgeyle açılır.
    val showSearch = !compact || searchOpen || searchText.isNotBlank()
    val titleSize = when {
        compact -> 20.sp
        narrow -> 22.sp
        else -> 26.sp
    }
    val titleLineHeight = when {
        compact -> 24.sp
        narrow -> 27.sp
        else -> 32.sp
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = korbSidePadding(narrow),
                end = korbSidePadding(narrow),
                // Kısa yatay ekranda başlık bloğu 130 dp civarında kalsın ki
                // listenin ilk satırları kaydırmadan görünsün.
                top = if (compact) 6.dp else 16.dp
            )
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "🛒 " + stringResource(R.string.korb_list_title),
                fontSize = titleSize,
                lineHeight = titleLineHeight,
                fontWeight = FontWeight.Bold,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            // Kısa yatay ekranda üç istatistik kartı yerine tek dokunuşla
            // tamamlama: alt satırdaki özet zaten sayıları taşıyor.
            if (compact && pendingCount > 0) {
                Surface(
                    onClick = onComplete,
                    shape = RoundedCornerShape(10.dp),
                    color = palette.soft,
                    border = BorderStroke(1.dp, palette.accent),
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .widthIn(max = 150.dp)
                        .testTag(ShoppingScreenTestTags.SUMMARY_COMPLETE)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "$pendingCount · " + stringResource(R.string.s_tamamla),
                            fontSize = 12.sp,
                            color = palette.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                }
            }
            Box {
                Surface(
                    onClick = { menuOpen = true },
                    shape = RoundedCornerShape(12.dp),
                    color = palette.card,
                    border = BorderStroke(1.dp, palette.line),
                    modifier = Modifier.testTag("shopping_overflow")
                ) {
                    Text(
                        text = "⋯",
                        fontSize = 18.sp,
                        color = palette.text,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    content = { menuContent { menuOpen = false } }
                )
            }
        }

        // Üç sayı zaten kartlarda duruyor. Aynı sayıları bir cümlede tekrarlamak
        // başlığı kalabalıklaştırdığı için o satır kaldırıldı; kartlar başlığın
        // hemen altında başlar ve liste bir satır daha erken görünür.
        if (!compact) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(if (narrow) 6.dp else 8.dp),
                modifier = Modifier.padding(top = 12.dp)
            ) {
                KorbQuickStat(
                    palette = palette,
                    value = pendingCount.toString(),
                    label = stringResource(R.string.korb_left_items),
                    narrow = narrow,
                    modifier = Modifier.weight(1f)
                )
                KorbQuickStat(
                    palette = palette,
                    value = purchasedCount.toString(),
                    label = stringResource(R.string.korb_bought_items),
                    narrow = narrow,
                    modifier = Modifier.weight(1f)
                )
                KorbQuickStat(
                    palette = palette,
                    value = money(basketEstimate),
                    label = stringResource(R.string.korb_basket_estimate),
                    narrow = narrow,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // İlerleme kaydırılarak değil, işaretlemeyle değişir; yumuşak dolum
        // kullanıcının az önce ne yaptığını gösterir. Animasyon ölçeği 0 ise
        // değer anında atanır, çubuk yine görünür.
        val animatedProgress by animateFloatAsState(
            targetValue = progress.coerceIn(0f, 1f),
            label = "korb_progress"
        )
        // Liste boşken ilerleme çubuğu yalnızca boş bir çizgi gibi durur;
        // ölçülecek bir şey yoksa çizilmez.
        if (pendingCount + purchasedCount > 0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = if (compact) 0.dp else 14.dp,
                        bottom = if (compact) 8.dp else 14.dp
                    )
                    .height(if (compact) 4.dp else 6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(palette.track)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .fillMaxHeight()
                        .background(palette.accent)
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            KorbTextField(
                value = addText,
                onValueChange = onAddTextChange,
                placeholder = stringResource(R.string.korb_add_hint),
                palette = palette,
                onDone = onAdd,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = onAdd,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                contentPadding = PaddingValues(horizontal = if (compact) 12.dp else 16.dp),
                modifier = Modifier
                    .height(if (compact) 40.dp else 46.dp)
                    .testTag("korb_add_button")
            ) {
                Text(
                    text = stringResource(R.string.s_ekle),
                    fontSize = if (compact) 14.sp else 16.sp
                )
            }
            // Kısa yatay ekranda arama alanı gizli kalır; simge açıp kapatır.
            if (compact) {
                Surface(
                    onClick = {
                        searchOpen = !searchOpen
                        if (!searchOpen) onSearchTextChange("")
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = palette.card,
                    border = BorderStroke(1.dp, palette.line),
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (searchOpen) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = stringResource(R.string.korb_search_hint),
                            tint = if (searchOpen) palette.accent else palette.text,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        if (suggestions.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            ) {
                items(suggestions, key = { it.listItem.id }) { item ->
                    KorbChip(
                        label = ProductAvatars.emojiFor(item.product) + " " + item.product.name,
                        count = null,
                        selected = false,
                        palette = palette,
                        onClick = { onSuggestion(item) }
                    )
                }
            }
        }

        if (showSearch) {
            KorbTextField(
                value = searchText,
                onValueChange = onSearchTextChange,
                placeholder = stringResource(R.string.korb_search_hint),
                palette = palette,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = if (compact) 6.dp else 8.dp)
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = if (compact) 4.dp else 8.dp)
        ) {
            item {
                KorbChip(
                    label = stringResource(R.string.korb_store_all),
                    count = null,
                    selected = storeFilterId == null,
                    palette = palette,
                    onClick = { onStoreFilter(null) }
                )
            }
            items(stores, key = { it.id }) { store ->
                KorbChip(
                    label = store.name,
                    count = remainingByStore[store.id]?.takeIf { it > 0 },
                    selected = storeFilterId == store.id,
                    palette = palette,
                    onClick = { onStoreFilter(store.id) }
                )
            }
        }
    }
}

/**
 * Kısa yatay ekranda başlık blok kaydırılıp listeden çıkınca üstte kalan
 * tamamlama çubuğu; liste sonuna kadar kaydırılsa da eylem erişilebilir olur.
 */
@Composable
private fun KorbCompactActionBar(
    pendingCount: Int,
    purchasedCount: Int,
    palette: KorbListPalette,
    onComplete: () -> Unit
) {
    Surface(color = palette.bg) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(
                    R.string.korb_sub_remaining,
                    pendingCount,
                    purchasedCount
                ),
                fontSize = 13.sp,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = onComplete,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier
                    .height(38.dp)
                    .widthIn(max = 220.dp)
                    .testTag(ShoppingScreenTestTags.COMPACT_COMPLETE)
            ) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.s_alisverisi_tamamla),
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun KorbQuickStat(
    palette: KorbListPalette,
    value: String,
    label: String,
    narrow: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(palette.card)
            .border(1.dp, palette.line, RoundedCornerShape(13.dp))
            .padding(horizontal = if (narrow) 6.dp else 8.dp, vertical = 10.dp)
    ) {
        Text(
            text = value,
            fontSize = if (narrow) 15.sp else 17.sp,
            lineHeight = if (narrow) 19.sp else 21.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.2).sp,
            color = palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            fontSize = if (narrow) 10.5.sp else 11.sp,
            lineHeight = 14.sp,
            letterSpacing = 0.1.sp,
            color = palette.muted,
            // Dar kartta etiket kırpılmasın; iki satıra kadar sarar.
            maxLines = if (narrow) 2 else 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 3.dp)
        )
    }
}

@Composable
private fun KorbTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    palette: KorbListPalette,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    onDone: (() -> Unit)? = null
) {
    // Odaklanan alan vurgu rengiyle çerçevelenir; klavyeyle gezinirken de
    // imlecin hangi alanda olduğu kenardan okunur.
    var focused by remember { mutableStateOf(false) }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(fontSize = 16.sp, color = palette.text),
        cursorBrush = SolidColor(palette.accent),
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = if (onDone != null) ImeAction.Done else ImeAction.Default
        ),
        keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
        modifier = modifier.onFocusChanged { focused = it.isFocused },
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.card)
                    .border(
                        width = if (focused) 1.5.dp else 1.dp,
                        color = if (focused) palette.accent else palette.line,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 11.dp)
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 16.sp,
                        color = palette.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                innerTextField()
            }
        }
    )
}

@Composable
private fun KorbChip(
    label: String,
    count: Int?,
    selected: Boolean,
    palette: KorbListPalette,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (selected) palette.accent else palette.card,
        border = BorderStroke(1.dp, if (selected) palette.accent else palette.line)
    ) {
        Row(
            // Filtre çipi listenin en sık dokunulan kontrolü: 44 dp hedef.
            modifier = Modifier
                .heightIn(min = 44.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontSize = 14.sp,
                color = if (selected) palette.onAccent else palette.text,
                maxLines = 1
            )
            if (count != null) {
                Text(
                    text = count.toString(),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) palette.onAccent.copy(alpha = 0.85f) else palette.muted,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun KorbCategoryHeader(title: String, palette: KorbListPalette) {
    Text(
        text = title.uppercase(Locale.getDefault()),
        fontSize = 12.sp,
        lineHeight = 16.sp,
        // Sıkı izleme + yarım kalın ağırlık: başlık bağırmadan satırları böler.
        letterSpacing = 0.6.sp,
        fontWeight = FontWeight.SemiBold,
        color = palette.muted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp)
    )
}

@Composable
private fun KorbItemRow(
    item: UiShoppingItem,
    palette: KorbListPalette,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    onAvatar: () -> Unit,
    narrow: Boolean,
    onPrice: (Double) -> Unit,
    lastPriceOf: suspend (Long) -> LastPriceRow?
) {
    val done = item.listItem.isPurchased
    val quantity = quantity(item.listItem.quantity)
    val unit = item.product.unit
    // Satır içi fiyat düzenlemesi: alt sayfayı açmadan birim fiyat yazılır.
    var editingPrice by remember(item.listItem.id) { mutableStateOf(false) }
    var lastPrice by remember(item.listItem.id) { mutableStateOf<LastPriceRow?>(null) }
    LaunchedEffect(editingPrice) {
        if (editingPrice) lastPrice = lastPriceOf(item.product.id)
    }
    val meta = buildList {
        if (item.listItem.quantity > 1.0) add("×$quantity")
        if (unit.isNotBlank() && unit != "Adet") add(unit)
    }.joinToString(" · ")
    val swipeThreshold = with(LocalDensity.current) { 80.dp.toPx() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = korbSidePadding(narrow), vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.card)
            .border(1.dp, palette.line, RoundedCornerShape(14.dp))
            .pointerInput(item.listItem.id) {
                var dx = 0f
                detectHorizontalDragGestures(
                    onDragStart = { dx = 0f },
                    onHorizontalDrag = { _, dragAmount -> dx += dragAmount },
                    onDragEnd = {
                        if (abs(dx) > swipeThreshold) {
                            if (dx > 0) onToggle() else onDelete()
                        }
                    }
                )
            }
            .clickable(onClick = onToggle)
            .testTag("korb_row")
            .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = ProductAvatars.emojiFor(item.product),
            fontSize = if (narrow) 24.sp else 28.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .width(if (narrow) 32.dp else 38.dp)
                .alpha(if (done) 0.5f else 1f)
                .clickable(
                    onClickLabel = stringResource(R.string.s_avatar_sec),
                    onClick = onAvatar
                )
                .testTag("korb_avatar_" + item.product.id)
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 10.dp)
        ) {
            Text(
                text = item.product.name,
                fontSize = if (narrow) 16.sp else 17.sp,
                lineHeight = if (narrow) 21.sp else 23.sp,
                /* Satır adı listede en sık okunan metin: yarım kalın ağırlık
                   adı ikincil satırdan ayırır, gövde metni kalınlaştırmaz. */
                fontWeight = FontWeight.Medium,
                color = if (done) palette.muted else palette.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 2.dp)
            ) {
                if (meta.isNotEmpty()) {
                    Text(
                        text = meta,
                        fontSize = 12.sp,
                        color = palette.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        // Fiyat her zaman görünsün: meta uzunsa kırpılır, fiyatı itmez.
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                if (editingPrice) {
                    KorbPriceEditor(
                        initial = if (item.product.priceEuro > 0.0) {
                            String.format(Locale.GERMANY, "%.2f", item.product.priceEuro)
                        } else {
                            ""
                        },
                        lastPrice = lastPrice,
                        palette = palette,
                        narrow = narrow,
                        onCommit = onPrice,
                        onClose = { editingPrice = false }
                    )
                } else {
                    val hasPrice = item.product.priceEuro > 0.0
                    Text(
                        text = if (hasPrice) {
                            money(item.product.priceEuro)
                        } else {
                            "＋ " + stringResource(R.string.korb_price)
                        },
                        fontSize = 12.sp,
                        fontWeight = if (hasPrice) FontWeight.Normal else FontWeight.SemiBold,
                        color = if (hasPrice) palette.muted else palette.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(start = if (meta.isNotEmpty()) 6.dp else 0.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { editingPrice = true }
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                            .testTag("korb_row_price_" + item.listItem.id)
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        KorbStorePill(
            storeName = item.store?.name,
            done = done,
            palette = palette,
            maxWidth = if (narrow) 92.dp else 180.dp,
            onClick = onOpen
        )
    }
}

/**
 * Satır içi hızlı fiyat: alan açılınca klavye doğrudan buraya gelir, "son fiyat"
 * (alışveriş geçmişindeki son ödenen birim fiyat, barkodla aynı kaynak) tek
 * dokunuşla uygulanır. Onay "Bitti" ile ya da odak kaybında yazılır.
 */
@Composable
private fun KorbPriceEditor(
    initial: String,
    lastPrice: LastPriceRow?,
    palette: KorbListPalette,
    narrow: Boolean,
    onCommit: (Double) -> Unit,
    onClose: () -> Unit
) {
    var text by remember(initial) { mutableStateOf(initial) }
    var closed by remember(initial) { mutableStateOf(false) }
    // Alan ilk açılışta odak almadan önce "odak yok" yayını gelir; o an
    // yazmayalım, yoksa düzenleyici hemen kapanır.
    var focusedOnce by remember(initial) { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    fun commit() {
        if (closed) return
        closed = true
        onCommit(text.replace(',', '.').toDoubleOrNull() ?: 0.0)
        onClose()
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        BasicTextField(
            value = text,
            onValueChange = { raw ->
                text = raw
                    .filter { it.isDigit() || it == ',' || it == '.' }
                    .take(7)
            },
            singleLine = true,
            textStyle = TextStyle(fontSize = 13.sp, color = palette.text),
            cursorBrush = SolidColor(palette.accent),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { commit() }),
            modifier = Modifier
                .width(if (narrow) 64.dp else 74.dp)
                .focusRequester(focusRequester)
                .onFocusChanged { focus ->
                    if (focus.isFocused) {
                        focusedOnce = true
                    } else if (focusedOnce) {
                        commit()
                    }
                }
                .testTag("korb_inline_price"),
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.bg)
                        .border(1.dp, palette.accent, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    if (text.isEmpty()) {
                        Text(text = "0,00", fontSize = 13.sp, color = palette.muted)
                    }
                    innerTextField()
                }
            }
        )
        lastPrice?.takeIf { it.priceEuro > 0.0 }?.let { last ->
            Text(
                text = "↺ " + money(last.priceEuro),
                fontSize = 11.sp,
                color = palette.accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(start = 6.dp)
                    .widthIn(max = if (narrow) 84.dp else 96.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.soft)
                    .clickable {
                        text = String.format(Locale.GERMANY, "%.2f", last.priceEuro)
                        commit()
                    }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .testTag("korb_last_price")
            )
        }
    }
}

@Composable
private fun KorbStorePill(
    storeName: String?,
    done: Boolean,
    palette: KorbListPalette,
    maxWidth: Dp,
    onClick: () -> Unit
) {
    val set = storeName != null
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .widthIn(max = maxWidth)
            .alpha(if (done) 0.5f else 1f)
            .clip(shape)
            .background(Color.Transparent)
            .drawBehind {
                // Seçili market ince, nötr bir çerçeveyle sakin kalır: vurgu
                // rengi yalnızca eylemlerin (ekle, tamamla) hakkıdır. Market
                // seçilmemişse kesikli çizgi eksik seçimi gösterir.
                val stroke = Stroke(
                    width = 1.dp.toPx(),
                    pathEffect = if (set) null else PathEffect.dashPathEffect(
                        floatArrayOf(6f, 6f),
                        0f
                    )
                )
                drawRoundRect(
                    color = palette.line,
                    cornerRadius = CornerRadius(12.dp.toPx()),
                    style = stroke
                )
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.Storefront,
                contentDescription = null,
                tint = palette.muted,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = storeName ?: stringResource(R.string.korb_store_pill),
                fontSize = 12.5.sp,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun KorbItemSheet(
    item: UiShoppingItem,
    stores: List<Store>,
    palette: KorbListPalette,
    onStore: (Long) -> Unit,
    onQuantity: (Double) -> Unit,
    onPrice: (Double) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var priceText by remember(item.product.id) {
        mutableStateOf(
            if (item.product.priceEuro > 0.0) {
                String.format(Locale.GERMANY, "%.2f", item.product.priceEuro)
            } else {
                ""
            }
        )
    }
    val labelStyle = TextStyle(fontSize = 14.sp, color = palette.muted)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 18.dp)
    ) {
        Text(
            text = ProductAvatars.emojiFor(item.product) + " " + item.product.name,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = palette.text
        )

        Text(
            text = stringResource(R.string.korb_store_any),
            style = labelStyle,
            modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                KorbChip(
                    label = stringResource(R.string.korb_store_any),
                    count = null,
                    selected = item.store == null,
                    palette = palette,
                    onClick = { onStore(0L) }
                )
            }
            items(stores, key = { it.id }) { store ->
                KorbChip(
                    label = store.name,
                    count = null,
                    selected = item.store?.id == store.id,
                    palette = palette,
                    onClick = { onStore(store.id) }
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 16.dp)
        ) {
            Text(text = stringResource(R.string.korb_quantity), style = labelStyle)
            Spacer(Modifier.weight(1f))
            Surface(
                onClick = { onQuantity(-1.0) },
                shape = CircleShape,
                color = palette.bg,
                border = BorderStroke(1.dp, palette.line),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Outlined.Remove,
                        contentDescription = stringResource(R.string.korb_decrease),
                        tint = palette.text,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = quantity(item.listItem.quantity) + " " + item.product.unit,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.text,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
            Surface(
                onClick = { onQuantity(1.0) },
                shape = CircleShape,
                color = palette.bg,
                border = BorderStroke(1.dp, palette.line),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = stringResource(R.string.s_artir),
                        tint = palette.text,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Text(
            text = stringResource(R.string.korb_price),
            style = labelStyle,
            modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
        )
        KorbTextField(
            value = priceText,
            onValueChange = { raw ->
                val filtered = raw.filter { it.isDigit() || it == ',' || it == '.' }
                priceText = filtered
                onPrice(filtered.replace(',', '.').toDoubleOrNull() ?: 0.0)
            },
            placeholder = stringResource(R.string.s_0_00),
            palette = palette,
            keyboardType = KeyboardType.Decimal,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = onDelete,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.card,
                contentColor = palette.red
            ),
            border = BorderStroke(1.dp, palette.line),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 18.dp)
        ) {
            Text(text = stringResource(R.string.korb_delete_item))
        }
        Button(
            onClick = onDismiss,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.accent,
                contentColor = palette.onAccent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
        ) {
            Text(text = stringResource(R.string.korb_ok))
        }
    }
}

@Composable
private fun KorbResetDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.s_alisveris_verilerini_sifirla),
                fontWeight = FontWeight.Bold
            )
        },
        text = { Text(stringResource(R.string.data_delete_text)) },
        confirmButton = {
            Button(onClick = onConfirm) { Text(stringResource(R.string.s_sifirla)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.s_vazgec)) }
        }
    )
}

private fun categoryEmoji(category: Category): String = when (category.iconName) {
    "eco" -> "🥬"
    "local_drink" -> "🥛"
    "local_bar" -> "🧃"
    "cookie" -> "🍪"
    "cleaning_services" -> "🧴"
    else -> "🛍️"
}

private fun shareKorbList(context: Context, state: ShoppingUiState) {
    val lines = state.pendingItems.map { entry ->
        ShareLine(
            name = entry.product.name,
            quantity = entry.listItem.quantity,
            unit = entry.product.unit,
            storeName = entry.store?.name,
            purchased = entry.listItem.isPurchased
        )
    }
    val title = state.selectedStore
        ?.let { context.getString(R.string.share_title_store, it.name) }
        ?: context.getString(R.string.s_alisveris_listesi)
    val text = ListShare.text(
        lines = lines,
        title = title,
        strings = ShareStrings(
            empty = context.getString(R.string.share_empty),
            noStore = context.getString(R.string.s_market_yok),
            itemCount = { count ->
                context.quantityText(
                    R.plurals.share_item_count_plural,
                    R.string.share_item_count,
                    count,
                    count
                )
            }
        )
    )
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(
        Intent.createChooser(intent, context.getString(R.string.s_listeyi_paylas))
    )
}
