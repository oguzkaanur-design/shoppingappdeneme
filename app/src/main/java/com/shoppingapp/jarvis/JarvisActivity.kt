package com.shoppingapp.jarvis

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.ActivityManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.net.http.SslError
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.provider.Settings
import android.util.Base64
import android.view.View
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import android.widget.FrameLayout
import android.widget.Toast
import com.shoppingapp.data.dao.ShoppingDao
import com.shoppingapp.data.model.ListItem
import com.shoppingapp.di.BackgroundEntryPoint
import com.shoppingapp.notifications.NotificationHelper
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import java.io.OutputStream

/**
 * Jarvis HUD'ın kabuğu. Korb uygulamasının içinde yaşar: açılışta bu ekran
 * gelir, dock'taki "Alışveriş" düğmesi [com.shoppingapp.MainActivity]'yi açar.
 * Korb'un ekranları, teması ve verisi hiç değişmez; web tarafı da aynı adresten
 * yüklendiği için oturum çerezi ve senkronizasyon aynı kaynakta çalışır.
 */
class JarvisActivity : Activity() {
    private companion object {
        const val MIC_REQUEST = 1002
        const val NOTIFY_REQUEST = 1003
        const val BACK_SCRIPT =
            "(function(){try{return window.murekkepBack?window.murekkepBack():false}catch(e){return false}})()"
        const val STATE_SHARED_TEXT = "jarvis.sharedText"
        const val STATE_SHARED_TRUNCATED = "jarvis.sharedTruncated"
        const val MAX_SHARED_TEXT = 4000
        val REQUEST_ID = Regex("[A-Za-z0-9_-]{8,80}")
    }

    private lateinit var web: WebView
    private lateinit var root: FrameLayout
    private var fallback: View? = null
    private var pendingMic: PermissionRequest? = null
    private var backCallback: OnBackInvokedCallback? = null

    /** Pending ACTION_SEND text, consumed once by the narrow JarvisBridge. */
    private val shareLock = Any()
    @Volatile private var pendingSharedText: String? = null
    @Volatile private var pendingSharedTruncated = false

    /** A failed main-frame load or a crashed renderer keeps the native screen. */
    private var webFailed = false
    private var rendererGone = false

    /** Web app has a note, panel or menu open; back closes that first. */
    @Volatile private var backAvailable = false
    private var backPending = false

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        // A reminder notification also silences a ringing alarm.
        AlarmRing.stop()

        if (state == null) {
            rememberSharedText(intent)
        } else {
            pendingSharedText = state.getString(STATE_SHARED_TEXT)
            pendingSharedTruncated = state.getBoolean(STATE_SHARED_TRUNCATED, false)
        }

        web = WebView(this)
        val settings = web.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.loadWithOverviewMode = true
        settings.useWideViewPort = true
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.mediaPlaybackRequiresUserGesture = false
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        web.setBackgroundColor(0xFFF2EEE6.toInt())

        // Oturum çerezi uygulama kapanınca da kalsın.
        val cookies = CookieManager.getInstance()
        cookies.setAcceptCookie(true)
        cookies.setAcceptThirdPartyCookies(web, true)
        cookies.flush()

        web.addJavascriptInterface(Bridge(), "MurekkepNative")
        web.addJavascriptInterface(NarrowBridge(), "JarvisBridge")

        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest,
            ): Boolean {
                val uri = request.url
                val scheme = uri.scheme ?: return true
                if (scheme == "http" || scheme == "https") {
                    if (uri.toString().startsWith(JarvisConfig.APP_URL)) return false
                    startActivity(Intent(Intent.ACTION_VIEW, uri))
                    return true
                }
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, uri))
                } catch (_: Exception) {
                    // mailto:, tel: and friends may have no handler installed.
                }
                return true
            }

            override fun onPageFinished(view: WebView, url: String?) {
                if (!webFailed && !rendererGone) showWeb()
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError,
            ) {
                if (request.isForMainFrame) failWeb()
            }

            override fun onReceivedHttpError(
                view: WebView,
                request: WebResourceRequest,
                errorResponse: WebResourceResponse,
            ) {
                if (request.isForMainFrame && errorResponse.statusCode >= 400) failWeb()
            }

            override fun onReceivedSslError(
                view: WebView,
                handler: SslErrorHandler,
                error: SslError,
            ) {
                handler.cancel()
                failWeb()
            }

            override fun onRenderProcessGone(
                view: WebView,
                detail: RenderProcessGoneDetail,
            ): Boolean {
                rendererGone = true
                failWeb()
                return true
            }
        }

        web.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest) {
                runOnUiThread {
                    val audio = request.resources
                        .contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)
                    if (!audio) {
                        request.deny()
                        return@runOnUiThread
                    }
                    if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                        == PackageManager.PERMISSION_GRANTED
                    ) {
                        request.grant(arrayOf(PermissionRequest.RESOURCE_AUDIO_CAPTURE))
                    } else {
                        pendingMic = request
                        requestPermissions(
                            arrayOf(Manifest.permission.RECORD_AUDIO),
                            MIC_REQUEST,
                        )
                    }
                }
            }
        }

        root = FrameLayout(this)
        root.addView(
            web,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        val fallbackView = JarvisFallbackView(this, ::openShopping, ::retryWeb)
        fallback = fallbackView
        root.addView(
            fallbackView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        setContentView(root)

        // Android 13+ gesture back goes through the predictive back dispatcher.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val callback = OnBackInvokedCallback { handleBack() }
            backCallback = callback
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                callback,
            )
        }

        val start = startUrlFrom(intent)
        if (state == null) {
            web.loadUrl(start ?: JarvisConfig.APP_URL)
        } else {
            web.restoreState(state)
            if (start != null) web.loadUrl(start)
        }
    }

    /**
     * JarvisBridge v1. The JavaScript object exposes only the named actions,
     * never a generic invoke(), Intent, class name, URI or filesystem handle.
     *
     * Exposed now: [takeSharedText]. Reserved for the same three-action
     * contract, but deliberately not exposed until they are implemented:
     * `openQuickCapture(requestId)` and `navigateTo(requestId, "shopping")`.
     */
    private inner class NarrowBridge {
        /**
         * Takes the pending ACTION_SEND text once. The reply is one versioned
         * JSON envelope: data is null when nothing is waiting.
         */
        @JavascriptInterface
        fun takeSharedText(requestId: String?): String {
            val id = requestId?.trim()?.take(80).orEmpty()
            if (!REQUEST_ID.matches(id)) return bridgeError(id, "invalid_request")

            val pending = synchronized(shareLock) {
                val text = pendingSharedText
                val truncated = pendingSharedTruncated
                pendingSharedText = null
                pendingSharedTruncated = false
                text to truncated
            }
            val text = pending.first
            val data: Any = if (text.isNullOrEmpty()) {
                JSONObject.NULL
            } else {
                JSONObject()
                    .put("kind", "shared-text")
                    .put("text", text)
                    .put("truncated", pending.second)
            }
            return JSONObject()
                .put("v", 1)
                .put("requestId", id)
                .put("ok", true)
                .put("data", data)
                .toString()
        }

        private fun bridgeError(id: String, code: String): String = JSONObject()
            .put("v", 1)
            .put("requestId", id)
            .put("ok", false)
            .put("error", JSONObject().put("code", code))
            .toString()
    }

    private inner class Bridge {
        @JavascriptInterface
        fun setBackAvailable(available: Boolean) {
            backAvailable = available
        }

        /** Dock'taki "Alışveriş": Korb'un kendi ekranlarına geçer. */
        @JavascriptInterface
        fun openShopping() {
            runOnUiThread { this@JarvisActivity.openShopping() }
        }

        /** Web panosundaki "Fiş tara": mevcut native OCR akışını açar. */
        @JavascriptInterface
        fun openKorbReceipt() {
            runOnUiThread { this@JarvisActivity.openShopping("receipt") }
        }

        /** Web panosundaki "Barkod tara": mevcut native kamera akışını açar. */
        @JavascriptInterface
        fun openKorbBarcode() {
            runOnUiThread { this@JarvisActivity.openShopping("scanner") }
        }

        /**
         * HUD'daki "Alışveriş" kaydı: tek ürünü Korb'un Room listesine yazar.
         * WebView köprüsü arka plan iş parçacığında çalışır; kısa DB yazımı
         * için runBlocking kullanılır. Sonuç: "ok:<id>" veya "error:...".
         */
        @JavascriptInterface
        fun addShoppingItem(name: String?): String {
            val clean = name?.trim().orEmpty()
            if (clean.isBlank()) return "error:empty"
            return try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    applicationContext,
                    BackgroundEntryPoint::class.java,
                )
                val id = runBlocking(Dispatchers.IO) {
                    entryPoint.shoppingRepository().quickAddToList(clean)
                }
                if (id != null) "ok:$id" else "error:empty"
            } catch (_: Exception) {
                "error:save"
            }
        }

        /**
         * Read model for the Jarvis shopping dashboard. The combined app owns
         * the Room database, so the web page can show the same list and summary
         * without a second backend.
         */
        @JavascriptInterface
        fun korbSnapshot(): String {
            return try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    applicationContext,
                    BackgroundEntryPoint::class.java,
                )
                runBlocking(Dispatchers.IO) {
                    val dao = entryPoint.shoppingDao()
                    KorbSnapshot.build(
                        products = dao.getProductsOnce(),
                        stores = dao.getStoresOnce(),
                        categories = dao.getCategoriesOnce(),
                        listItems = dao.getAllListItemsOnce(),
                        pantryRows = dao.getPantryRowsOnce(),
                        pfandEntries = dao.getPendingPfandOnce() + dao.getReturnedPfandOnce(),
                        moneyEntries = dao.getMoneyEntriesOnce(),
                        history = dao.getPurchaseHistoryOnce(),
                    )
                }
            } catch (_: Exception) {
                "{}"
            }
        }

        @JavascriptInterface
        fun setKorbItemDone(id: String?, done: Boolean): String = mutateListItem(id) { dao, item ->
            dao.updateListItem(
                item.copy(isPurchased = done, updatedAt = System.currentTimeMillis())
            )
        }

        @JavascriptInterface
        fun setKorbItemQty(id: String?, qty: Double): String = mutateListItem(id) { dao, item ->
            dao.updateListItem(
                item.copy(
                    quantity = qty.coerceIn(0.1, 999.0),
                    updatedAt = System.currentTimeMillis()
                )
            )
        }

        @JavascriptInterface
        fun removeKorbItem(id: String?): String = mutateListItem(id) { dao, item ->
            dao.deleteListItem(item)
        }

        @JavascriptInterface
        fun clearKorbDone(): String = try {
            val entryPoint = EntryPointAccessors.fromApplication(
                applicationContext,
                BackgroundEntryPoint::class.java,
            )
            runBlocking(Dispatchers.IO) { entryPoint.shoppingDao().clearPurchasedItems() }
            "ok"
        } catch (_: Exception) {
            "error:clear"
        }

        // ---- Kiler ----

        @JavascriptInterface
        fun addKorbPantryItem(
            name: String?,
            qty: Double,
            min: Double,
            expiry: Double,
            unit: String?,
        ): String {
            val clean = name?.trim()?.take(120).orEmpty()
            if (clean.isBlank()) return "error:empty"
            if (!qty.isFinite() || !min.isFinite() || qty <= 0.0) {
                return "error:amount"
            }
            return try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    applicationContext,
                    BackgroundEntryPoint::class.java,
                )
                val id = runBlocking(Dispatchers.IO) {
                    entryPoint.shoppingRepository().addPantryItem(
                        name = clean,
                        quantity = qty.coerceIn(0.1, 9999.0),
                        minThreshold = min.coerceIn(0.0, 9999.0),
                        expiryDate = expiry.takeIf { it > 0.0 }?.toLong(),
                        unit = unit?.trim()?.take(24)?.ifBlank { "Adet" } ?: "Adet",
                    )
                }
                if (id != null) "ok:$id" else "error:save"
            } catch (_: Exception) {
                "error:save"
            }
        }

        @JavascriptInterface
        fun setKorbPantryQty(id: String?, qty: Double): String {
            val itemId = id?.toLongOrNull() ?: return "error:id"
            if (!qty.isFinite()) return "error:amount"
            return try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    applicationContext,
                    BackgroundEntryPoint::class.java,
                )
                runBlocking(Dispatchers.IO) {
                    entryPoint.shoppingDao().setPantryQuantity(
                        itemId,
                        qty.coerceIn(0.0, 9999.0),
                    )
                }
                "ok"
            } catch (_: Exception) {
                "error:save"
            }
        }

        @JavascriptInterface
        fun deleteKorbPantryItem(id: String?): String {
            val itemId = id?.toLongOrNull() ?: return "error:id"
            return try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    applicationContext,
                    BackgroundEntryPoint::class.java,
                )
                runBlocking(Dispatchers.IO) {
                    val dao = entryPoint.shoppingDao()
                    val item = dao.getPantryItemsOnce().firstOrNull { it.id == itemId }
                        ?: return@runBlocking "error:missing"
                    dao.deletePantryItem(item)
                    "ok"
                }
            } catch (_: Exception) {
                "error:delete"
            }
        }

        @JavascriptInterface
        fun addKorbPantryToList(id: String?): String {
            val itemId = id?.toLongOrNull() ?: return "error:id"
            return try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    applicationContext,
                    BackgroundEntryPoint::class.java,
                )
                runBlocking(Dispatchers.IO) {
                    val repository = entryPoint.shoppingRepository()
                    val row = entryPoint.shoppingDao().getPantryRowsOnce()
                        .firstOrNull { it.id == itemId }
                        ?: return@runBlocking "error:missing"
                    repository.addPantryRowToList(row)
                    "ok"
                }
            } catch (_: Exception) {
                "error:save"
            }
        }

        // ---- Pfand ----

        @JavascriptInterface
        fun addKorbPfandEntry(label: String?, unitAmount: Double, qty: Int): String {
            val clean = label?.trim()?.take(80)?.ifBlank { "Pfand" } ?: "Pfand"
            if (!unitAmount.isFinite() || unitAmount <= 0.0 || unitAmount > 9999.0) {
                return "error:amount"
            }
            return try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    applicationContext,
                    BackgroundEntryPoint::class.java,
                )
                runBlocking(Dispatchers.IO) {
                    entryPoint.shoppingRepository().addPfandEntry(
                        clean,
                        unitAmount,
                        qty.coerceIn(1, 999),
                    )
                }
                "ok"
            } catch (_: Exception) {
                "error:save"
            }
        }

        @JavascriptInterface
        fun setKorbPfandQty(id: String?, qty: Int): String {
            val itemId = id?.toLongOrNull() ?: return "error:id"
            return try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    applicationContext,
                    BackgroundEntryPoint::class.java,
                )
                runBlocking(Dispatchers.IO) {
                    entryPoint.shoppingDao().updatePfandQuantity(
                        itemId,
                        qty.coerceIn(1, 999),
                    )
                }
                "ok"
            } catch (_: Exception) {
                "error:save"
            }
        }

        @JavascriptInterface
        fun deleteKorbPfandEntry(id: String?): String {
            val itemId = id?.toLongOrNull() ?: return "error:id"
            return try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    applicationContext,
                    BackgroundEntryPoint::class.java,
                )
                runBlocking(Dispatchers.IO) {
                    val dao = entryPoint.shoppingDao()
                    val entry = dao.getPfandEntriesOnce().firstOrNull { it.id == itemId }
                        ?: return@runBlocking "error:missing"
                    dao.deletePfandEntry(entry)
                    "ok"
                }
            } catch (_: Exception) {
                "error:delete"
            }
        }

        /** Kasadan bu kaydın tutarını iade alır; para Cebim'e nakit girer. */
        @JavascriptInterface
        fun cashInKorbPfand(id: String?): String {
            val itemId = id?.toLongOrNull() ?: return "error:id"
            return try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    applicationContext,
                    BackgroundEntryPoint::class.java,
                )
                runBlocking(Dispatchers.IO) {
                    val result = entryPoint.shoppingDao().cashInPfandEntry(itemId)
                    if (result.success) "ok:${result.amountCents}" else "error:${result.error}"
                }
            } catch (_: Exception) {
                "error:save"
            }
        }

        @JavascriptInterface
        fun cashInAllKorbPfand(): String = try {
            val entryPoint = EntryPointAccessors.fromApplication(
                applicationContext,
                BackgroundEntryPoint::class.java,
            )
            val amount = runBlocking(Dispatchers.IO) {
                entryPoint.shoppingRepository().cashInAllPfand()
            }
            "ok:$amount"
        } catch (_: Exception) {
            "error:save"
        }

        @JavascriptInterface
        fun clearReturnedKorbPfand(): String = try {
            val entryPoint = EntryPointAccessors.fromApplication(
                applicationContext,
                BackgroundEntryPoint::class.java,
            )
            runBlocking(Dispatchers.IO) { entryPoint.shoppingDao().clearReturnedPfand() }
            "ok"
        } catch (_: Exception) {
            "error:delete"
        }

        // ---- Cebim ----

        @JavascriptInterface
        fun addKorbMoneyEntry(account: String?, amount: Double, note: String?): String {
            if (!amount.isFinite() || amount == 0.0) return "error:amount"
            if (account != "CASH" && account != "BANK") return "error:account"
            return try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    applicationContext,
                    BackgroundEntryPoint::class.java,
                )
                val id = runBlocking(Dispatchers.IO) {
                    entryPoint.shoppingRepository().addMoneyEntry(
                        account = account,
                        amount = amount.coerceIn(-999999.0, 999999.0),
                        note = note?.trim()?.take(200).orEmpty(),
                    )
                }
                if (id != null) "ok:$id" else "error:save"
            } catch (_: Exception) {
                "error:save"
            }
        }

        @JavascriptInterface
        fun deleteKorbMoneyEntry(id: String?): String {
            val itemId = id?.toLongOrNull() ?: return "error:id"
            return try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    applicationContext,
                    BackgroundEntryPoint::class.java,
                )
                runBlocking(Dispatchers.IO) {
                    val dao = entryPoint.shoppingDao()
                    val entry = dao.getMoneyEntriesOnce().firstOrNull { it.id == itemId }
                        ?: return@runBlocking "error:missing"
                    dao.deleteMoneyEntry(entry)
                    "ok"
                }
            } catch (_: Exception) {
                "error:delete"
            }
        }

        private fun mutateListItem(
            id: String?,
            update: suspend (ShoppingDao, ListItem) -> Unit,
        ): String {
            val itemId = id?.toLongOrNull() ?: return "error:id"
            return try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    applicationContext,
                    BackgroundEntryPoint::class.java,
                )
                runBlocking(Dispatchers.IO) {
                    val dao = entryPoint.shoppingDao()
                    val item = dao.getListItemById(itemId) ?: return@runBlocking "error:missing"
                    update(dao, item)
                    "ok"
                }
            } catch (_: Exception) {
                "error:save"
            }
        }

        /** Replaces every scheduled note reminder; returns how many were armed. */
        @JavascriptInterface
        fun syncReminders(json: String?): Int = Reminders.sync(this@JarvisActivity, json)

        @JavascriptInterface
        fun cancelReminder(noteId: String?) {
            Reminders.cancel(this@JarvisActivity, noteId)
        }

        /** Android 13+ needs its own notification permission; ask from here. */
        @JavascriptInterface
        fun requestNotifications() {
            runOnUiThread {
                Reminders.ensureChannel(this@JarvisActivity)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    requestPermissions(
                        arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                        NOTIFY_REQUEST,
                    )
                }
            }
        }

        @JavascriptInterface
        fun notificationsAllowed(): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED

        /** Battery, RAM, internal storage and core count for the HUD widget. */
        @JavascriptInterface
        fun systemStats(): String {
            val out = JSONObject()
            try {
                val battery = registerReceiver(
                    null,
                    IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                )
                if (battery != null) {
                    val level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                    if (level >= 0 && scale > 0) {
                        out.put("battery", Math.round(level * 100f / scale))
                    }
                    val status = battery.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                    out.put(
                        "charging",
                        status == BatteryManager.BATTERY_STATUS_CHARGING ||
                            status == BatteryManager.BATTERY_STATUS_FULL,
                    )
                }
                val activity = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                if (activity != null) {
                    val memory = ActivityManager.MemoryInfo()
                    activity.getMemoryInfo(memory)
                    out.put("ramTotal", memory.totalMem)
                    out.put("ramFree", memory.availMem)
                }
                val disk = StatFs(Environment.getDataDirectory().path)
                out.put("diskTotal", disk.totalBytes)
                out.put("diskFree", disk.availableBytes)
                out.put("cpuCores", Runtime.getRuntime().availableProcessors())
            } catch (_: Exception) {
                // A restricted OEM build simply gets a partial payload.
            }
            return out.toString()
        }

        /** Writes a base64 file from the web app into the public Downloads folder. */
        @JavascriptInterface
        fun saveFile(name: String, mime: String, base64: String): String {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return "error:unsupported"
            return try {
                val bytes = Base64.decode(base64, Base64.DEFAULT)
                val values = ContentValues()
                values.put(MediaStore.Downloads.DISPLAY_NAME, name)
                values.put(MediaStore.Downloads.MIME_TYPE, mime)
                values.put(MediaStore.Downloads.IS_PENDING, 1)
                val uri = contentResolver
                    .insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return "error:no-uri"
                contentResolver.openOutputStream(uri).use { out: OutputStream? ->
                    if (out == null) return "error:no-stream"
                    out.write(bytes)
                    out.flush()
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                contentResolver.update(uri, values, null, null)
                runOnUiThread {
                    Toast.makeText(this@JarvisActivity, "İndirilenler: $name", Toast.LENGTH_SHORT)
                        .show()
                }
                "ok"
            } catch (error: Exception) {
                "error:$error"
            }
        }

        @JavascriptInterface
        fun microphoneAllowed(): Boolean =
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED

        @JavascriptInterface
        fun requestMicrophone() {
            runOnUiThread {
                if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED
                ) {
                    tellMicGranted()
                } else {
                    requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), MIC_REQUEST)
                }
            }
        }

        @JavascriptInterface
        fun openAppSettings() {
            runOnUiThread {
                val settings = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:$packageName"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try {
                    startActivity(settings)
                } catch (_: Exception) {
                    // Some OEMs hide the details page; there is nowhere else to go.
                }
            }
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        if (requestCode == MIC_REQUEST) {
            val request = pendingMic
            pendingMic = null
            val granted = grantResults.isNotEmpty() &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED
            if (request != null) {
                if (granted) {
                    try {
                        request.grant(arrayOf(PermissionRequest.RESOURCE_AUDIO_CAPTURE))
                    } catch (_: Exception) {
                        // The page may have cancelled the request meanwhile.
                    }
                } else {
                    request.deny()
                }
            }
            if (granted) tellMicGranted()
            return
        }
        if (requestCode == NOTIFY_REQUEST) {
            Reminders.ensureChannel(this)
            Reminders.reschedule(this)
            return
        }
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
    }

    private fun openShopping(route: String? = null) {
        val intent = Intent(this, com.shoppingapp.MainActivity::class.java)
        if (route != null) {
            intent.putExtra(NotificationHelper.EXTRA_ROUTE, route)
            intent.putExtra(com.shoppingapp.MainActivity.EXTRA_RETURN_TO_JARVIS, true)
        }
        startActivity(intent)
    }

    private fun showWeb() {
        webFailed = false
        if (::web.isInitialized) web.visibility = View.VISIBLE
        fallback?.visibility = View.GONE
    }

    private fun failWeb() {
        webFailed = true
        if (::web.isInitialized) web.visibility = View.GONE
        fallback?.visibility = View.VISIBLE
    }

    private fun retryWeb() {
        if (rendererGone) {
            // A crashed renderer cannot be reused; rebuilding the activity also
            // restores any share text saved in onSaveInstanceState.
            recreate()
            return
        }
        showWeb()
        web.loadUrl(startUrlFrom(intent) ?: JarvisConfig.APP_URL)
    }

    private data class SharedIntentText(val text: String, val truncated: Boolean)

    private fun sharedTextFrom(intent: Intent?): SharedIntentText? {
        if (intent == null || Intent.ACTION_SEND != intent.action) return null
        val type = intent.type
        if (type == null || !type.startsWith("text/")) return null
        val shared = intent.getStringExtra(Intent.EXTRA_TEXT)
        if (shared.isNullOrBlank()) return null
        return SharedIntentText(
            text = shared.take(MAX_SHARED_TEXT),
            truncated = shared.length > MAX_SHARED_TEXT,
        )
    }

    private fun rememberSharedText(intent: Intent?) {
        val shared = sharedTextFrom(intent) ?: return
        synchronized(shareLock) {
            pendingSharedText = shared.text
            pendingSharedTruncated = shared.truncated
        }
    }

    /**
     * A reminder notification opens the note it belongs to; the web app reads
     * the ?open= parameter. Everything else simply opens the HUD.
     */
    private fun startUrlFrom(intent: Intent?): String? {
        if (intent == null) return null
        val shared = sharedTextFrom(intent)
        if (shared != null) {
            return JarvisConfig.APP_URL + "?capture=1&text=" + Uri.encode(shared.text)
        }
        val data = intent.data
        if (data != null && data.toString().startsWith(JarvisConfig.APP_URL)) {
            return data.toString()
        }
        val note = intent.getStringExtra("note")
        if (!note.isNullOrEmpty()) {
            return JarvisConfig.APP_URL + "?open=" + Uri.encode(note)
        }
        return null
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        AlarmRing.stop()
        rememberSharedText(intent)
        val start = startUrlFrom(intent) ?: return
        if (::web.isInitialized) web.loadUrl(start)
    }

    private fun tellMicGranted() {
        if (!::web.isInitialized) return
        web.evaluateJavascript(
            "window.dispatchEvent(new Event('murekkep:mic-granted'))",
            null,
        )
    }

    /** Same contract as the notes-only shell: the web app decides per layer. */
    private fun handleBack() {
        if (fallback?.visibility == View.VISIBLE) {
            finish()
            return
        }
        if (!::web.isInitialized) {
            finish()
            return
        }
        if (backPending) return
        backPending = true
        web.evaluateJavascript(BACK_SCRIPT) { value ->
            backPending = false
            if ("true" == value) return@evaluateJavascript
            if (backAvailable) return@evaluateJavascript
            finish()
        }
    }

    @SuppressLint("GestureBackNavigation")
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        handleBack()
    }

    override fun onResume() {
        super.onResume()
        // Returning from the native Korb screens is the moment new rows exist;
        // the web page pulls a fresh snapshot instead of keeping a stale list.
        if (::web.isInitialized) {
            web.evaluateJavascript(
                "window.dispatchEvent(new Event('murekkep:korb-sync'))",
                null,
            )
        }
    }

    override fun onPause() {
        super.onPause()
        CookieManager.getInstance().flush()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::web.isInitialized) web.saveState(outState)
        val shared = synchronized(shareLock) {
            pendingSharedText?.let { text -> text to pendingSharedTruncated }
        }
        if (shared != null) {
            outState.putString(STATE_SHARED_TEXT, shared.first)
            outState.putBoolean(STATE_SHARED_TRUNCATED, shared.second)
        }
        CookieManager.getInstance().flush()
    }

    override fun onDestroy() {
        val callback = backCallback
        if (callback != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            onBackInvokedDispatcher.unregisterOnBackInvokedCallback(callback)
            backCallback = null
        }
        if (::web.isInitialized) web.destroy()
        super.onDestroy()
    }
}
