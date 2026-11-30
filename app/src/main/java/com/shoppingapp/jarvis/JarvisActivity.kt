package com.shoppingapp.jarvis

import android.Manifest
import android.app.Activity
import android.app.ActivityManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.provider.Settings
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import android.widget.Toast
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
    }

    private lateinit var web: WebView
    private var pendingMic: PermissionRequest? = null
    private var backCallback: OnBackInvokedCallback? = null

    /** Web app has a note, panel or menu open; back closes that first. */
    @Volatile private var backAvailable = false
    private var backPending = false

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        // A reminder notification also silences a ringing alarm.
        AlarmRing.stop()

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

        setContentView(web)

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

    private inner class Bridge {
        @JavascriptInterface
        fun setBackAvailable(available: Boolean) {
            backAvailable = available
        }

        /** Dock'taki "Alışveriş": Korb'un kendi ekranlarına geçer. */
        @JavascriptInterface
        fun openShopping() {
            runOnUiThread {
                startActivity(
                    Intent(this@JarvisActivity, com.shoppingapp.MainActivity::class.java),
                )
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

    /**
     * A reminder notification opens the note it belongs to; the web app reads
     * the ?open= parameter. Everything else simply opens the HUD.
     */
    private fun startUrlFrom(intent: Intent?): String? {
        if (intent == null) return null
        if (Intent.ACTION_SEND == intent.action) {
            val type = intent.type
            if (type == null || !type.startsWith("text/")) return null
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (shared.isNullOrBlank()) return null
            val clipped = if (shared.length > 4000) shared.substring(0, 4000) else shared
            return JarvisConfig.APP_URL + "?capture=1&text=" + Uri.encode(clipped)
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

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        handleBack()
    }

    override fun onPause() {
        super.onPause()
        CookieManager.getInstance().flush()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::web.isInitialized) web.saveState(outState)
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
