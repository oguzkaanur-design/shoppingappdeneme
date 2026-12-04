package com.shoppingapp.ui

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Recycling
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.shoppingapp.money.MoneyFormat
import com.shoppingapp.R
import com.shoppingapp.text.quantityText
import com.shoppingapp.text.quantityTextResource
import com.shoppingapp.data.aisle.AisleGroup
import com.shoppingapp.data.aisle.AisleOrder
import com.shoppingapp.data.model.Category
import com.shoppingapp.data.model.Product
import com.shoppingapp.data.model.Store
import com.shoppingapp.feature.share.ListShare
import com.shoppingapp.feature.share.ShareStrings
import com.shoppingapp.feature.share.ShareLine
import com.shoppingapp.data.repository.PurchaseReceipt
import com.shoppingapp.ui.components.AddProductSheet
import com.shoppingapp.ui.components.MarketRow
import com.shoppingapp.ui.components.ProductAvatarPickerDialog
import com.shoppingapp.ui.components.ProductThumb
import com.shoppingapp.ui.theme.AppUiStyle
import com.shoppingapp.ui.theme.LocalAppUiStyle
import java.util.Locale

/** Compose UI testlerinin yerelleşmiş metinlere bağlı kalmadan düğüm bulması için. */
internal object ShoppingScreenTestTags {
    const val LIST = "shopping_list"
    const val SUMMARY_COMPLETE = "summary_complete"
    const val COMPACT_COMPLETE = "compact_complete"
    const val COMPLETE_DIALOG = "complete_dialog"
    const val COMPLETE_DIALOG_DISMISS = "complete_dialog_dismiss"
}

@Composable
fun ShoppingScreen(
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
    // Ana ekran her arayüz stilinde HTML prototipindeki "Market Listesi"
    // düzenini çizer. Stil seçimi tipografiyi, köşe yarıçapını ve vurgu
    // rengini değiştirir; düzen değişmediği için hangi stil seçili olursa
    // olsun ekran prototipteki gibi görünür.
    KorbListScreen(
        onNavigateToStats = onNavigateToStats,
        onNavigateToPfand = onNavigateToPfand,
        onNavigateToScanner = onNavigateToScanner,
        onNavigateToBackup = onNavigateToBackup,
        onNavigateToReceipt = onNavigateToReceipt,
        onNavigateToMarketTrip = onNavigateToMarketTrip,
        openAddOnStart = openAddOnStart,
        onAddRequestHandled = onAddRequestHandled,
        closeAddOnStart = closeAddOnStart,
        onCloseAddRequestHandled = onCloseAddRequestHandled,
        viewModel = viewModel
    )
}

/**
 * 3.16'ya kadar Modern/Klasik/Kompakt/Vitrin stillerini çizen eski akış.
 * Düzen artık tek olduğu için çağrılmıyor; ileride geri dönmek gerekirse
 * buradan bağlanabilir.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Suppress("unused")
@Composable
private fun LegacyShoppingScreen(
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
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val context = LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }
    var showCompleteDialog by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    // Simgesine dokunulan ürün; seçim tek bir diyalogda yapılır.
    var avatarTarget by remember { mutableStateOf<Product?>(null) }
    // MARKET'te kategori şeridindeki "Ekle", hangi market/kategoriye ekleneceğini
    // bilir; diğer stillerde varsayılan (boş) kalır.
    var addSheetStoreId by remember { mutableStateOf<Long?>(null) }
    var addSheetCategoryId by remember { mutableStateOf<Long?>(null) }
    fun openAddSheet(storeId: Long? = null, categoryId: Long? = null) {
        addSheetStoreId = storeId
        addSheetCategoryId = categoryId
        showAddDialog = true
    }
    val addSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val uiStyle = LocalAppUiStyle.current
    val isGallery = uiStyle == AppUiStyle.GALLERY
    val isMarket = uiStyle == AppUiStyle.MARKET

    // Yatay telefonda dikey alan kalmadığı için geniş "Barkod tara" FAB'ı
    // özet kartındaki "Alışverişi tamamla" düğmesinin üstüne biniyordu.
    // Kısa ekranlarda tarama eylemi üst çubuğa taşınır, FAB gizlenir.
    val configuration = LocalConfiguration.current
    val compactHeight = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE &&
        configuration.screenHeightDp < 480

    // Kısa yatay ekranda başlık bloğu listenin içinde kaydırılır. Blok ekrandan
    // çıktıktan sonra "Alışverişi tamamla" eylemi üst çubukta kompakt bir simge
    // olarak kalır; böylece liste sonuna kadar kaydırılsa da eylem erişilebilir.
    val scrollHeader = compactHeight && !isGallery &&
        !uiState.isLoading && uiState.items.isNotEmpty()
    // K5: MARKET pill'i, liste başlığı kaydırılıp ekrandan çıkınca gizlenir.
    // İlk açılışta iade şeridi listenin başına sonradan eklendiği için liste bir
    // öğe kayabilir; "kaydırıldı" sayılmaması için içeriğin ilk öğesi referans alınır.
    // Boş durum kartındaki düğmeleri pill örtmesin; orada zaten tara/elle ekle var.
    val showEmptyList = !uiState.isLoading && uiState.items.isEmpty() &&
        !(isMarket && uiState.selectedStore != null && uiState.aisleOrder.isNotEmpty())
    val hideAddPill by remember(scrollHeader) {
        derivedStateOf {
            val contentStart = (if (uiState.pfandTotal > 0.0) 1 else 0) +
                (if (scrollHeader) 1 else 0)
            listState.firstVisibleItemIndex > contentStart
        }
    }
    val showCompactComplete = if (isGallery) {
        // Vitrin düzeni kaydırılabilir bir başlık kullanır; tamamlama eylemi
        // üst çubukta her zaman erişilebilir kalır.
        uiState.pendingItems.isNotEmpty()
    } else {
        scrollHeader &&
            uiState.pendingItems.isNotEmpty() &&
            listState.firstVisibleItemIndex > 0
    }

    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.dismissMessage()
        }
    }

    // Widget'taki "Ürün ekle": mevcut ürün ekleme sayfasını aç, ayrı form yapma.
    LaunchedEffect(openAddOnStart) {
        if (!openAddOnStart) return@LaunchedEffect
        openAddSheet()
        onAddRequestHandled()
    }

    // Widget'taki "Bugünkü liste": açık ekleme sayfasını kapatıp listeyi göster.
    LaunchedEffect(closeAddOnStart) {
        if (!closeAddOnStart) return@LaunchedEffect
        showAddDialog = false
        onCloseAddRequestHandled()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // K5: pill fotoğraftaki gibi ortada durur; diğer stiller sağda kalır.
        floatingActionButtonPosition = if (isMarket) FabPosition.Center else FabPosition.End,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    // MARKET'te büyük başlık listenin içinde; üst çubuk markayı taşır.
                    if (isMarket) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        Column {
                            Text(text = stringResource(R.string.s_alisveris_listesi),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = quantityTextResource(
                                    R.plurals.p_munchen_x_urun_alinacak_plural,
                                    R.string.p_munchen_x_urun_alinacak,
                                    uiState.pendingItems.size,
                                    uiState.pendingItems.size
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    if (showCompactComplete) {
                        FilledTonalIconButton(
                            onClick = { showCompleteDialog = true },
                            modifier = Modifier.testTag(ShoppingScreenTestTags.COMPACT_COMPLETE),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        ) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = stringResource(R.string.s_alisverisi_tamamla)
                            )
                        }
                    }
                    if (compactHeight) {
                        IconButton(onClick = onNavigateToScanner) {
                            Icon(
                                Icons.Default.QrCodeScanner,
                                contentDescription = stringResource(R.string.s_barkod_tara),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(
                        onClick = onNavigateToStats,
                        modifier = Modifier.testTag("shopping_stats")
                    ) {
                        Icon(
                            Icons.Default.Insights,
                            contentDescription = stringResource(R.string.s_istatistikler),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onNavigateToMarketTrip) {
                        Icon(
                            Icons.Default.Storefront,
                            contentDescription = stringResource(R.string.market_trip_title),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    // MARKET'te ekleme eylemi yüzen pill'de; üst çubuk sade kalır.
                    if (!isMarket) {
                        IconButton(onClick = { openAddSheet() }) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = stringResource(R.string.s_urun_ekle),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Box {
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier.testTag("shopping_overflow")
                        ) {
                            Icon(
                                Icons.Default.MoreVert,
                                contentDescription = stringResource(R.string.s_diger),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            DropdownMenuItem(
                                modifier = Modifier.testTag("shopping_menu_pfand"),
                                text = { Text(stringResource(R.string.s_pfand)) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Recycling, contentDescription = null)
                                },
                                onClick = {
                                    showMenu = false
                                    onNavigateToPfand()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.s_listeyi_paylas)) },
                                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                enabled = uiState.pendingItems.isNotEmpty(),
                                onClick = {
                                    showMenu = false
                                    shareList(context, uiState)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.s_fisle_tamamla)) },
                                leadingIcon = { Icon(Icons.Default.ReceiptLong, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    onNavigateToReceipt()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.s_son_alisverisi_tekrarla)) },
                                leadingIcon = { Icon(Icons.Default.History, contentDescription = null) },
                                enabled = uiState.frequent.isNotEmpty(),
                                onClick = {
                                    showMenu = false
                                    viewModel.repeatLastPurchase()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.s_yedekleme_ve_ayarlar)) },
                                leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    onNavigateToBackup()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.s_alisveris_verilerini_sifirla)) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null)
                                },
                                onClick = {
                                    showMenu = false
                                    showResetDialog = true
                                }
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            if (isMarket) {
                // K5: tek yüzen aksiyon; barkod tarama pill'in içinde ikincil.
                MarketAddPill(
                    // Yatay kısa ekranda şeritlerdeki "Ekle" ve üst çubuktaki
                    // tarayıcı yeterli; boş durumda da kartın düğmeleri var.
                    visible = !compactHeight && !hideAddPill && !showEmptyList,
                    onAdd = { openAddSheet(uiState.selectedStoreId) },
                    onScan = onNavigateToScanner
                )
            } else if (!compactHeight && uiState.items.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = onNavigateToScanner,
                    icon = { Icon(Icons.Default.QrCodeScanner, contentDescription = null) },
                    text = { Text(stringResource(R.string.s_barkod_tara)) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Yatayda kaydırılan liste, dikeyde başlık dışarıda kalacak şekilde
            // aynı ofseti korumasın; döndürmede listenin başına dönülür.
            LaunchedEffect(scrollHeader) {
                listState.scrollToItem(0)
            }

            if (!scrollHeader && !isGallery) {
                when (uiStyle) {
                        AppUiStyle.MODERN -> ShoppingHeader(
                            stores = uiState.stores,
                            selectedStoreId = uiState.selectedStoreId,
                            onSelectStore = viewModel::selectStoreFilter,
                            frequent = uiState.frequent,
                            onAddFrequent = viewModel::addFrequent,
                            pendingCount = uiState.pendingItems.size,
                            purchasedCount = uiState.purchasedItems.size,
                            pfandTotal = uiState.pfandTotal,
                            euroTotal = uiState.euroTotal,
                            onComplete = { showCompleteDialog = true }
                        )

                        AppUiStyle.CLASSIC -> ClassicShoppingHeader(
                            stores = uiState.stores,
                            selectedStoreId = uiState.selectedStoreId,
                            onSelectStore = viewModel::selectStoreFilter,
                            frequent = uiState.frequent,
                            onAddFrequent = viewModel::addFrequent,
                            pendingCount = uiState.pendingItems.size,
                            purchasedCount = uiState.purchasedItems.size,
                            pfandTotal = uiState.pfandTotal,
                            euroTotal = uiState.euroTotal,
                            onComplete = { showCompleteDialog = true }
                        )

                        AppUiStyle.COMPACT -> CompactShoppingHeader(
                            stores = uiState.stores,
                            selectedStoreId = uiState.selectedStoreId,
                            onSelectStore = viewModel::selectStoreFilter,
                            frequent = uiState.frequent,
                            onAddFrequent = viewModel::addFrequent,
                            pendingCount = uiState.pendingItems.size,
                            purchasedCount = uiState.purchasedItems.size,
                            euroTotal = uiState.euroTotal,
                            onComplete = { showCompleteDialog = true }
                        )

                        AppUiStyle.MARKET -> MarketListHeader(
                            stores = uiState.stores,
                            selectedStoreId = uiState.selectedStoreId,
                            onSelectStore = viewModel::selectStoreFilter,
                            pendingCount = uiState.pendingItems.size,
                            euroTotal = uiState.euroTotal,
                            pfandTotal = uiState.pfandTotal,
                            compact = compactHeight,
                            onComplete = { showCompleteDialog = true }
                        )

                        AppUiStyle.GALLERY -> Unit
                    }
            }

            if (uiState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (showEmptyList) {
                // MARKET'te seçili marketin reyon planı varsa liste boşken de
                // şeritler + "Ekle" gösterilir (K4); diğer durumda boş durum kartı.
                EmptyListState(
                    onScan = onNavigateToScanner,
                    onAdd = { openAddSheet() },
                    onPfand = onNavigateToPfand
                )
            } else if (isGallery) {
                GalleryShoppingList(
                    pending = uiState.pendingItems,
                    purchased = uiState.purchasedItems,
                    stores = uiState.stores,
                    selectedStoreId = uiState.selectedStoreId,
                    onSelectStore = viewModel::selectStoreFilter,
                    frequent = uiState.frequent,
                    onAddFrequent = viewModel::addFrequent,
                    pfandTotal = uiState.pfandTotal,
                    euroTotal = uiState.euroTotal,
                    onComplete = { showCompleteDialog = true },
                    onToggle = { item -> viewModel.togglePurchased(item.listItem) },
                    onDelete = { item -> viewModel.deleteItem(item.listItem) },
                    onQuantityChange = { item, delta -> viewModel.changeQuantity(item.listItem, delta) },
                    onAvatarClick = { product -> avatarTarget = product },
                    onClearPurchased = viewModel::clearPurchased
                )
            } else {
                // Seçili market varsa ürünler o marketin reyon sırasına göre gruplanır.
                // MARKET'te reyon sırasındaki boş kategoriler de şerit olarak görünür
                // (K4); diğer stiller yalnızca dolu grupları çizer.
                val groups: List<AisleGroup<UiShoppingItem>> = when {
                    isMarket -> MarketGroups.build(
                        items = uiState.pendingItems,
                        aisleOrder = uiState.aisleOrder,
                        // Şeritler marketin reyon planındaki kategoriler + elde
                        // ürünü olan kategoriler; uygulamadaki tüm kategoriler
                        // listeye dökülmez, boş reyonlar yalnızca planlı olanlar.
                        categoryIds = (uiState.aisleOrder +
                            uiState.pendingItems.mapNotNull { it.category?.id }).distinct(),
                        categoryOf = { it.category?.id }
                    )

                    uiState.selectedStore != null -> AisleOrder.group(
                        items = uiState.pendingItems,
                        order = uiState.aisleOrder,
                        categoryOf = { it.category?.id }
                    )

                    uiState.pendingItems.isEmpty() -> emptyList()
                    else -> listOf(AisleGroup(1, null, uiState.pendingItems))
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(ShoppingScreenTestTags.LIST),
                    contentPadding = PaddingValues(bottom = 130.dp)
                ) {
                    // Bekleyen iade yoksa şerit yer kaplamasın; erişim menüde ve boş durumda.
                    // Yatay kısa ekranda yer kazanmak için MARKET'te atlanır;
                    // iade toplamı başlıkta görünmeye devam eder.
                    if (uiState.pfandTotal > 0.0 && !(isMarket && compactHeight)) {
                        item(key = "pfand-strip") {
                            PfandStrip(
                                total = uiState.pfandTotal,
                                onOpen = onNavigateToPfand
                            )
                        }
                    }

                    if (scrollHeader) {
                        item(key = "compact-header") {
                            when (uiStyle) {
                                AppUiStyle.CLASSIC -> ClassicShoppingHeader(
                                    stores = uiState.stores,
                                    selectedStoreId = uiState.selectedStoreId,
                                    onSelectStore = viewModel::selectStoreFilter,
                                    frequent = uiState.frequent,
                                    onAddFrequent = viewModel::addFrequent,
                                    pendingCount = uiState.pendingItems.size,
                                    purchasedCount = uiState.purchasedItems.size,
                                    pfandTotal = uiState.pfandTotal,
                                    euroTotal = uiState.euroTotal,
                                    onComplete = { showCompleteDialog = true }
                                )

                                AppUiStyle.COMPACT -> CompactShoppingHeader(
                                    stores = uiState.stores,
                                    selectedStoreId = uiState.selectedStoreId,
                                    onSelectStore = viewModel::selectStoreFilter,
                                    frequent = uiState.frequent,
                                    onAddFrequent = viewModel::addFrequent,
                                    pendingCount = uiState.pendingItems.size,
                                    purchasedCount = uiState.purchasedItems.size,
                                    euroTotal = uiState.euroTotal,
                                    onComplete = { showCompleteDialog = true }
                                )

                                AppUiStyle.MARKET -> MarketListHeader(
                                    stores = uiState.stores,
                                    selectedStoreId = uiState.selectedStoreId,
                                    onSelectStore = viewModel::selectStoreFilter,
                                    pendingCount = uiState.pendingItems.size,
                                    euroTotal = uiState.euroTotal,
                                    pfandTotal = uiState.pfandTotal,
                                    compact = compactHeight,
                                    onComplete = { showCompleteDialog = true }
                                )

                                else -> ShoppingHeader(
                                    stores = uiState.stores,
                                    selectedStoreId = uiState.selectedStoreId,
                                    onSelectStore = viewModel::selectStoreFilter,
                                    frequent = uiState.frequent,
                                    onAddFrequent = viewModel::addFrequent,
                                    pendingCount = uiState.pendingItems.size,
                                    purchasedCount = uiState.purchasedItems.size,
                                    pfandTotal = uiState.pfandTotal,
                                    euroTotal = uiState.euroTotal,
                                    onComplete = { showCompleteDialog = true }
                                )
                            }
                        }
                    }

                    // MARKET'te seçili marketin reyon şeritleri, liste boşken de
                    // "Ekle" ile görünür (K4); diğer stiller boş bölüm çizmez.
                    if (isMarket || uiState.pendingItems.isNotEmpty()) {
                        if (!isMarket) {
                            item {
                                SectionHeader(
                                    stringResource(R.string.section_to_buy),
                                    uiState.pendingItems.size
                                )
                            }
                        }
                        groups.forEach { group ->
                            if (isMarket) {
                                item(key = "market-strip-${group.categoryId ?: "other"}") {
                                    val title = if (group.categoryId == null) {
                                        if (uiState.selectedStore == null) {
                                            stringResource(R.string.section_to_buy)
                                        } else {
                                            stringResource(R.string.aisle_other)
                                        }
                                    } else {
                                        uiState.categories.firstOrNull { it.id == group.categoryId }
                                            ?.displayName()
                                            ?: stringResource(R.string.aisle_other)
                                    }
                                    MarketCategoryStrip(
                                        title = title,
                                        count = group.items.size,
                                        tag = "market_add_${group.categoryId ?: 0}",
                                        onAdd = {
                                            openAddSheet(
                                                storeId = uiState.selectedStoreId,
                                                categoryId = group.categoryId
                                            )
                                        }
                                    )
                                }
                            } else if (uiState.selectedStore != null) {
                                item(key = "aisle-${group.aisleNumber}-${group.categoryId}") {
                                    AisleHeader(
                                        number = group.aisleNumber,
                                        title = group.categoryId?.let { id ->
                                            uiState.categories.firstOrNull { it.id == id }?.displayName()
                                        } ?: stringResource(R.string.aisle_other),
                                        count = group.items.size
                                    )
                                }
                            }
                            items(group.items, key = { it.listItem.id }) { item ->
                                StyleShoppingItem(
                                    style = uiStyle,
                                    item = item,
                                    onToggle = { viewModel.togglePurchased(item.listItem) },
                                    onDelete = { viewModel.deleteItem(item.listItem) },
                                    onQuantityChange = { delta -> viewModel.changeQuantity(item.listItem, delta) },
                                    onAvatarClick = { product -> avatarTarget = product }
                                )
                            }
                        }
                    }

                    if (uiState.purchasedItems.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 8.dp, top = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.p_alinanlar_x, uiState.purchasedItems.size),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { viewModel.clearPurchased() }) {
                                    Text(stringResource(R.string.s_temizle))
                                }
                            }
                        }
                        items(uiState.purchasedItems, key = { it.listItem.id }) { item ->
                            StyleShoppingItem(
                                style = uiStyle,
                                item = item,
                                onToggle = { viewModel.togglePurchased(item.listItem) },
                                onDelete = { viewModel.deleteItem(item.listItem) },
                                onQuantityChange = { delta -> viewModel.changeQuantity(item.listItem, delta) },
                                onAvatarClick = { product -> avatarTarget = product }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddProductSheet(
            stores = uiState.stores,
            categories = uiState.categories,
            sheetState = addSheetState,
            initialStoreId = addSheetStoreId,
            initialCategoryId = addSheetCategoryId,
            onDismiss = {
                showAddDialog = false
                addSheetStoreId = null
                addSheetCategoryId = null
            },
            onConfirm = { name, storeId, categoryId, qty, unit, pfand, price ->
                viewModel.addNewItem(name, storeId, categoryId, qty, unit, pfand, price)
                showAddDialog = false
                addSheetStoreId = null
                addSheetCategoryId = null
            }
        )
    }

    if (showResetDialog) {
        ResetShoppingDialog(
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StoreChip(label: String, color: Color, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        },
        shape = RoundedCornerShape(12.dp),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    )
}

@Composable
internal fun StoreFilterRow(
    stores: List<Store>,
    selectedStoreId: Long?,
    onSelect: (Long?) -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            StoreChip(
                label = stringResource(R.string.store_all),
                color = MaterialTheme.colorScheme.primary,
                selected = selectedStoreId == null,
                onClick = { onSelect(null) }
            )
        }
        items(stores, key = { it.id }) { store ->
            StoreChip(
                label = store.name,
                color = parseColor(store.colorHex),
                selected = selectedStoreId == store.id,
                onClick = { onSelect(store.id) }
            )
        }
    }
}

@Composable
private fun ShoppingHeader(
    stores: List<Store>,
    selectedStoreId: Long?,
    onSelectStore: (Long?) -> Unit,
    frequent: List<com.shoppingapp.data.model.FrequentProductRow>,
    onAddFrequent: (com.shoppingapp.data.model.FrequentProductRow) -> Unit,
    pendingCount: Int,
    purchasedCount: Int,
    pfandTotal: Double,
    euroTotal: Double,
    onComplete: () -> Unit
) {
    Column {
        StoreFilterRow(
            stores = stores,
            selectedStoreId = selectedStoreId,
            onSelect = onSelectStore
        )
        if (frequent.isNotEmpty()) {
            FrequentStrip(rows = frequent, onAdd = onAddFrequent)
        }
        SummaryCard(
            pendingCount = pendingCount,
            purchasedCount = purchasedCount,
            pfandTotal = pfandTotal,
            euroTotal = euroTotal,
            onComplete = onComplete
        )
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun SummaryCard(
    pendingCount: Int,
    purchasedCount: Int,
    pfandTotal: Double,
    euroTotal: Double,
    onComplete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = stringResource(R.string.s_bugunku_liste),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                    )
                    Text(
                        text = stringResource(R.string.p_x_alinacak_x_alindi, pendingCount, purchasedCount),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(text = stringResource(R.string.s_sepet),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                    )
                    Text(
                        text = money(euroTotal),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.p_pfand_x, money(pfandTotal)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                    )
                }
            }

            if (pendingCount > 0) {
                Button(
                    onClick = onComplete,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .testTag(ShoppingScreenTestTags.SUMMARY_COMPLETE)
                ) {
                    Icon(
                        Icons.Default.CheckCircle,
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

/**
 * Pfand'a liste ekranından tek dokunuşla ulaşılır. Kendi alt sekmesi yoktur:
 * şerit, bekleyen iade tutarını gösterir ve Pfand ekranını açar.
 */
@Composable
private fun PfandStrip(total: Double, onOpen: () -> Unit) {
    Surface(
        onClick = onOpen,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Outlined.Recycling,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 10.dp)
            ) {
                Text(
                    stringResource(R.string.s_pfand),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    stringResource(R.string.s_iade_edilecek_sise_teneke_ve_kasalar),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                money(total),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String, count: Int) {
    Text(
        text = stringResource(R.string.p_x_x_6, title, count),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 4.dp)
    )
}

@Composable
private fun EmptyListState(onScan: () -> Unit, onAdd: () -> Unit, onPfand: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.ic_logo_mark),
                contentDescription = null,
                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(
                    MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier.size(48.dp)
            )
        }
        Text(text = stringResource(R.string.s_liste_henuz_bos),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 20.dp)
        )
        Text(text = stringResource(R.string.s_barkod_okutarak_alinanlara_ekle_ya_da_elle_urun_),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp)
        )
        Button(onClick = onScan, modifier = Modifier.padding(top = 20.dp)) {
            Icon(Icons.Default.QrCodeScanner, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.s_barkod_tara))
        }
        TextButton(onClick = onAdd) { Text(stringResource(R.string.s_elle_urun_ekle)) }
        // Liste boşken de Pfand'a doğrudan erişim kalsın (yalnızca menüye mahkûm olmasın).
        TextButton(onClick = onPfand) { Text(stringResource(R.string.nav_pfand)) }
    }
}

@Composable
fun ShoppingItemCard(
    item: UiShoppingItem,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onQuantityChange: (Double) -> Unit,
    onAvatarClick: ((Product) -> Unit)? = null
) {
    val isPurchased = item.listItem.isPurchased
    val container = if (isPurchased) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp),
        colors = CardDefaults.cardColors(containerColor = container),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isPurchased) 0.dp else 1.dp),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggle() }
                .padding(start = 4.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = isPurchased,
                onCheckedChange = { onToggle() }
            )

            ProductThumb(
                product = item.product,
                modifier = Modifier
                    .size(44.dp)
                    .alpha(if (isPurchased) 0.45f else 1f),
                onClick = onAvatarClick?.let { click -> { click(item.product) } }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp)
            ) {
                Text(
                    text = item.product.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (isPurchased) TextDecoration.LineThrough else TextDecoration.None,
                    color = if (isPurchased) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 3.dp)
                ) {
                    item.store?.let { store ->
                        StoreTag(name = store.name, color = parseColor(store.colorHex))
                    }
                    if (item.product.pfandAmount > 0) {
                        Tag(
                            text = stringResource(
                                R.string.p_pfand_x,
                                money(item.product.pfandAmount * item.listItem.quantity)
                            )
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    QuantityButton(
                        icon = Icons.Outlined.Remove,
                        enabled = item.listItem.quantity > 1.0,
                        description = "Azalt"
                    ) { onQuantityChange(-1.0) }
                    Text(
                        text = stringResource(R.string.p_x_x_4, quantity(item.listItem.quantity), item.product.unit),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    QuantityButton(
                        icon = Icons.Default.Add,
                        enabled = true,
                        description = stringResource(R.string.s_artir)
                    ) { onQuantityChange(1.0) }

                    if (item.product.priceEuro > 0) {
                        Text(
                            text = money(item.product.priceEuro * item.listItem.quantity),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 10.dp)
                        )
                    }
                }
            }

            IconButton(onClick = onDelete, modifier = Modifier.size(44.dp)) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.s_sil),
                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun QuantityButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    description: String,
    onClick: () -> Unit
) {
    // 44 dp: parmakla güvenilir basış alanı; yeşil vurgu, sarı ikincil renk değil.
    FilledTonalIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(44.dp),
        shape = CircleShape,
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    ) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(18.dp))
    }
}

/** Market adı nötr bir çipte, rengi yalnızca küçük noktada taşır. */
@Composable
private fun StoreTag(name: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(
                text = name,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 5.dp)
            )
        }
    }
}

@Composable
private fun Tag(text: String) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun ResetShoppingDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.s_alisveris_verilerini_sifirla), fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text(stringResource(R.string.s_sunlar_silinir))
                Text(stringResource(R.string.s_alinacaklar_ve_alinanlar_listesi))
                Text(stringResource(R.string.s_alisveris_gecmisi_ve_istatistikler))
                Text(stringResource(R.string.s_kayitli_urunler_ve_kaydedilmis_fiyatlar))
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.s_market_ve_kategori_ayarlari_ile_pfand_kayitlari_),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = onConfirm) { Text(stringResource(R.string.s_sifirla)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.s_vazgec)) }
        }
    )
}

@Composable
internal fun CompletePurchaseDialog(
    lines: List<UiShoppingItem>,
    onDismiss: () -> Unit,
    onConfirm: (Map<Long, Double>) -> Unit
) {
    val priceTexts = remember {
        mutableStateMapOf<Long, String>().apply {
            lines.forEach { entry ->
                put(
                    entry.listItem.id,
                    if (entry.product.priceEuro > 0.0) amount(entry.product.priceEuro) else ""
                )
            }
        }
    }

    fun priceOf(id: Long): Double =
        priceTexts[id]?.replace(',', '.')?.toDoubleOrNull() ?: 0.0

    val total = lines.sumOf { priceOf(it.listItem.id) * it.listItem.quantity }
    val pfand = lines.sumOf { it.product.pfandAmount * it.listItem.quantity }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(Modifier.testTag(ShoppingScreenTestTags.COMPLETE_DIALOG)) {
                Text(stringResource(R.string.s_alisverisi_tamamla), fontWeight = FontWeight.Bold)
                Text(
                    quantityTextResource(
                        R.plurals.p_x_kalem_birim_fiyatlari_kontrol_et_plural,
                        R.string.p_x_kalem_birim_fiyatlari_kontrol_et,
                        lines.size,
                        lines.size
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(lines, key = { it.listItem.id }) { entry ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ProductThumb(
                                product = entry.product,
                                modifier = Modifier.size(42.dp),
                                cornerRadius = 10.dp
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 10.dp)
                            ) {
                                Text(
                                    text = entry.product.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.p_x_x_4, quantity(entry.listItem.quantity), entry.product.unit),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedTextField(
                                value = priceTexts[entry.listItem.id].orEmpty(),
                                onValueChange = { value ->
                                    priceTexts[entry.listItem.id] = value.filter {
                                        it.isDigit() || it == ',' || it == '.'
                                    }
                                },
                                placeholder = { Text(stringResource(R.string.s_0_00)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.width(104.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.s_toplam), style = MaterialTheme.typography.titleMedium)
                    Text(
                        money(total),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.s_pfand),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        money(pfand),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(stringResource(R.string.s_tamamlayinca_liste_temizlenir_ve_harcama_gecmise),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        },
        confirmButton = {
            Button(
                enabled = total > 0.0,
                onClick = {
                    onConfirm(lines.associate { it.listItem.id to priceOf(it.listItem.id) })
                }
            ) {
                Text(stringResource(R.string.s_alisverisi_tamamla))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag(ShoppingScreenTestTags.COMPLETE_DIALOG_DISMISS)
            ) { Text(stringResource(R.string.s_vazgec)) }
        }
    )
}

@Composable
internal fun ReceiptDialog(receipt: PurchaseReceipt, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.s_alisveris_kaydedildi), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = quantityTextResource(
                            R.plurals.p_x_urun_x_plural,
                            R.string.p_x_urun_x,
                            receipt.itemCount,
                            receipt.itemCount,
                            receipt.storeName
                        ),
                        modifier = Modifier.padding(start = 10.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.s_toplam))
                    Text(money(receipt.total), fontWeight = FontWeight.Bold)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.s_pfand), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(money(receipt.pfand), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(stringResource(R.string.s_harcama_istatistiklere_islendi),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text(stringResource(R.string.s_tamam)) }
        }
    )
}

@Composable
internal fun FrequentStrip(
    rows: List<com.shoppingapp.data.model.FrequentProductRow>,
    onAdd: (com.shoppingapp.data.model.FrequentProductRow) -> Unit
) {
    Column(modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)) {
        Text(stringResource(R.string.s_sik_alinanlar_dokun_ekle),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 20.dp, bottom = 4.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(rows, key = { it.productId }) { row ->
                AssistChip(
                    onClick = { onAdd(row) },
                    label = {
                        Text(
                            row.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun AisleHeader(number: Int, title: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.primary
        ) {
            Text(
                stringResource(R.string.p_reyon_x, number),
                color = MaterialTheme.colorScheme.onPrimary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 8.dp).weight(1f)
        )
        Text(
            quantityTextResource(
                R.plurals.p_x_urun_plural,
                R.string.p_x_urun,
                count,
                count
            ),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StyleShoppingItem(
    style: AppUiStyle,
    item: UiShoppingItem,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onQuantityChange: (Double) -> Unit,
    onAvatarClick: ((Product) -> Unit)? = null
) {
    when (style) {
        AppUiStyle.MODERN -> ShoppingItemCard(
            item = item,
            onToggle = onToggle,
            onDelete = onDelete,
            onQuantityChange = onQuantityChange,
            onAvatarClick = onAvatarClick
        )

        AppUiStyle.CLASSIC -> ClassicShoppingItem(
            item = item,
            onToggle = onToggle,
            onDelete = onDelete,
            onQuantityChange = onQuantityChange
        )

        AppUiStyle.COMPACT -> CompactShoppingItem(
            item = item,
            onToggle = onToggle,
            onDelete = onDelete,
            onQuantityChange = onQuantityChange,
            onAvatarClick = onAvatarClick
        )

        AppUiStyle.MARKET -> MarketRow(
            item = item,
            onToggle = onToggle,
            onDelete = onDelete,
            onQuantityChange = onQuantityChange,
            onAvatarClick = onAvatarClick
        )

        // Vitrin düzeni kendi iki sütunlu ızgarasını kullanır.
        AppUiStyle.GALLERY -> Unit
    }
}

private fun shareList(context: Context, state: ShoppingUiState) {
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
    context.startActivity(Intent.createChooser(intent, context.getString(R.string.s_listeyi_paylas)))
}

internal fun parseColor(hex: String): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }
        .getOrDefault(Color(0xFF047857))

internal fun money(value: Double): String = MoneyFormat.amount(value)

private fun amount(value: Double): String = String.format(Locale.GERMANY, "%.2f", value)

internal fun quantity(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString()
    else String.format(Locale.GERMANY, "%.1f", value)
