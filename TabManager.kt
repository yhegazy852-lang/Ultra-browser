package com.agon.app.browser

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.net.http.SslError
import android.os.Bundle
import android.os.Message
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.agon.app.data.BrowserSettings
import com.agon.app.data.PrivacyLevel
import com.agon.app.data.SearchEngine
import com.agon.app.privacy.FingerprintShield
import com.agon.app.privacy.TrackerBlocker
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicLong

enum class JsKind { ALERT, CONFIRM, PROMPT, UNLOAD }

class JsDialogSpec(
    val kind: JsKind,
    val origin: String,
    val message: String,
    val defaultText: String,
    val onDismiss: () -> Unit,
    val onConfirm: (String) -> Unit,
)

class LinkMenuSpec(val url: String, val isLink: Boolean, val incognito: Boolean)

class FileChooserSpec(val callback: ValueCallback<Array<Uri>>, val intent: Intent)

interface BrowserHost {
    fun settings(): BrowserSettings
    fun activeCustomUa(): String?
    fun onVisit(url: String, title: String, incognito: Boolean)
    fun onTitle(url: String, title: String, incognito: Boolean)
    fun onTrackerBlocked(category: String)
    fun onHttpsUpgrade()
    fun onPageProtected()
    fun onPageFinished(tab: BrowserTab)
    fun onDownload(url: String, userAgent: String, contentDisposition: String?, mimeType: String?, contentLength: Long, incognito: Boolean)
    fun onJsDialog(spec: JsDialogSpec)
    fun onPermissionRequest(request: PermissionRequest)
    fun onGeolocationRequest(origin: String, callback: GeolocationPermissions.Callback)
    fun onGeolocationHidden()
    fun onSslError(handler: SslErrorHandler, url: String)
    fun onCustomView(view: View?, callback: WebChromeClient.CustomViewCallback?)
    fun onFileChooser(callback: ValueCallback<Array<Uri>>, params: WebChromeClient.FileChooserParams)
    fun onExternalScheme(url: String, incognito: Boolean)
    fun onLongPress(tab: BrowserTab, url: String, isLink: Boolean)
    fun onPrivateSessionEnded()
    fun onRenderProcessGone(tab: BrowserTab)
}

/**
 * Owns all tabs and their WebView instances. Keeps at most [MAX_LIVE] live
 * WebViews; least-recently-used background tabs are snapshotted, their
 * back/forward list saved, and the WebView destroyed to keep RAM flat.
 */
class TabManager(
    private val context: Context,
    private val host: BrowserHost,
    private val blocker: TrackerBlocker,
) {
    val tabs = mutableStateListOf<BrowserTab>()
    var activeTabId by mutableStateOf(-1L)
        private set
    var sessionUserAgent by mutableStateOf<String?>(null)

    private val idGen = AtomicLong(1)
    val defaultUserAgent: String = WebSettings.getDefaultUserAgent(context)
    private val docStartSupported = WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)

    val activeTab: BrowserTab? get() = tabs.firstOrNull { it.id == activeTabId }

    init {
        newTab(false)
    }

    fun newTab(incognito: Boolean = false, url: String? = null, select: Boolean = true): BrowserTab {
        val tab = BrowserTab(idGen.getAndIncrement(), incognito)
        tabs.add(tab)
        if (select) selectTab(tab.id)
        if (!url.isNullOrEmpty()) loadUrl(tab, url)
        return tab
    }

    fun selectTab(id: Long) {
        val previous = activeTab
        if (previous != null && previous.id != id) captureSnapshot(previous)
        activeTabId = id
        val tab = tabs.firstOrNull { it.id == id } ?: return
        tab.lastAccess = SystemClock.elapsedRealtime()
        if (tab.webView == null && (tab.url.isNotEmpty() || tab.savedState != null)) ensureWebView(tab)
        evictIfNeeded()
    }

    fun closeTab(id: Long) {
        val index = tabs.indexOfFirst { it.id == id }
        if (index < 0) return
        val tab = tabs[index]
        val wasIncognito = tab.incognito
        destroyWebView(tab)
        tabs.removeAt(index)
        if (activeTabId == id) {
            val next = tabs.getOrNull(index) ?: tabs.getOrNull(index - 1)
            if (next != null) selectTab(next.id) else newTab(false)
        }
        if (wasIncognito && tabs.none { it.incognito }) host.onPrivateSessionEnded()
    }

    fun closeAll(incognito: Boolean) {
        val doomed = tabs.filter { it.incognito == incognito }
        doomed.forEach { destroyWebView(it) }
        tabs.removeAll(doomed.toSet())
        if (tabs.none { it.id == activeTabId }) {
            val first = tabs.firstOrNull()
            if (first != null) selectTab(first.id) else newTab(false)
        }
        if (incognito && tabs.none { it.incognito }) host.onPrivateSessionEnded()
    }

    fun navigate(input: String) {
        activeTab?.let { loadUrl(it, input) }
    }

    fun loadUrl(tab: BrowserTab, input: String) {
        val s = host.settings()
        val (url, upgraded) = UrlUtils.resolve(input, SearchEngine.byId(s.searchEngineId), s.httpsOnly)
        if (url.isEmpty()) return
        if (upgraded) host.onHttpsUpgrade()
        tab.url = url
        tab.title = ""
        tab.errorText = null
        tab.blockedCount = 0
        tab.isLoading = true
        tab.progress = 8
        tab.httpsSecure = UrlUtils.isSecure(url)
        val wv = ensureWebView(tab, autoLoad = false)
        wv.loadUrl(url, dntHeaders())
    }

    fun reload(tab: BrowserTab) {
        if (tab.url.isEmpty()) return
        tab.errorText = null
        val wv = tab.webView
        if (wv == null) ensureWebView(tab) else wv.reload()
    }

    fun stop(tab: BrowserTab) {
        tab.webView?.stopLoading()
        tab.isLoading = false
    }

    fun goBack(tab: BrowserTab) {
        val wv = tab.webView ?: return
        if (wv.canGoBack()) wv.goBack()
    }

    fun goForward(tab: BrowserTab) {
        val wv = tab.webView ?: return
        if (wv.canGoForward()) wv.goForward()
    }

    fun goHome(tab: BrowserTab) {
        destroyWebView(tab)
        tab.savedState = null
        tab.url = ""
        tab.title = ""
        tab.errorText = null
        tab.progress = 0
        tab.isLoading = false
        tab.canGoBack = false
        tab.canGoForward = false
        tab.favicon = null
        tab.snapshot = null
        tab.blockedCount = 0
    }

    fun captureActiveSnapshot() {
        activeTab?.let { captureSnapshot(it) }
    }

    fun applySettings(s: BrowserSettings) {
        tabs.forEach { tab ->
            val wv = tab.webView ?: return@forEach
            val st = wv.settings
            st.javaScriptEnabled = s.javascriptEnabled
            st.textZoom = s.textZoom
            st.userAgentString = effectiveUserAgent(tab)
            st.mixedContentMode = mixedContentMode(s)
            st.setGeolocationEnabled(!s.blockLocationRequests)
            applyCompatSettings(st, s)
            CookieManager.getInstance().setAcceptThirdPartyCookies(wv, !s.blockThirdPartyCookies && !tab.incognito)
            wv.setBackgroundColor(if (isAppDark(s)) 0xFF0B100E.toInt() else 0xFFFFFFFF.toInt())
            installShield(wv, tab)
        }
    }

    fun refreshUserAgents() {
        tabs.forEach { tab ->
            tab.webView?.settings?.userAgentString = effectiveUserAgent(tab)
        }
    }

    fun applyUserAgent(tab: BrowserTab) {
        tab.webView?.settings?.userAgentString = effectiveUserAgent(tab)
    }

    fun clearCaches() {
        tabs.forEach { tab ->
            tab.webView?.apply {
                clearCache(true)
                clearFormData()
            }
        }
    }

    /** pauseTimers/resumeTimers act globally; any live WebView instance works. */
    fun pauseTimers() {
        tabs.firstNotNullOfOrNull { it.webView }?.pauseTimers()
    }

    fun resumeTimers() {
        tabs.firstNotNullOfOrNull { it.webView }?.resumeTimers()
    }

    fun onTrim(level: Int) {
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            tabs.filter { it.webView != null && it.id != activeTabId }.forEach { tab ->
                captureSnapshot(tab)
                val bundle = Bundle()
                tab.webView?.saveState(bundle)
                tab.savedState = bundle
                destroyWebView(tab)
            }
        }
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_COMPLETE) {
            activeTab?.webView?.clearCache(false)
            tabs.forEach { it.snapshot = null }
        }
    }

    fun recoverTab(tab: BrowserTab) {
        val url = tab.url
        destroyWebView(tab)
        tab.savedState = null
        if (tab.id == activeTabId && url.isNotEmpty()) {
            ensureWebView(tab, autoLoad = false).loadUrl(url, dntHeaders())
        }
    }

    fun destroyAll() {
        tabs.forEach { destroyWebView(it) }
        tabs.clear()
    }

    // ------------------------------------------------------------------
    // WebView lifecycle
    // ------------------------------------------------------------------

    fun ensureWebView(tab: BrowserTab, autoLoad: Boolean = true): WebView {
        tab.webView?.let { return it }
        val wv = WebView(context)
        configure(wv, tab)
        wv.webViewClient = UltraWebViewClient(tab)
        wv.webChromeClient = UltraChromeClient(tab)
        wv.setDownloadListener { url, ua, disposition, mime, length ->
            host.onDownload(url, ua, disposition, mime, length, tab.incognito)
        }
        wv.setOnLongClickListener {
            val result = wv.hitTestResult
            val type = result.type
            val extra = result.extra
            if (extra != null && (type == WebView.HitTestResult.IMAGE_TYPE ||
                    type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE ||
                    type == WebView.HitTestResult.SRC_ANCHOR_TYPE)
            ) {
                host.onLongPress(tab, extra, type == WebView.HitTestResult.SRC_ANCHOR_TYPE)
                true
            } else {
                false
            }
        }
        installShield(wv, tab)
        tab.webView = wv
        val state = tab.savedState
        if (state != null) {
            wv.restoreState(state)
            tab.savedState = null
            if (autoLoad && wv.url.isNullOrEmpty() && tab.url.isNotEmpty()) wv.loadUrl(tab.url, dntHeaders())
        } else if (autoLoad && tab.url.isNotEmpty()) {
            wv.loadUrl(tab.url, dntHeaders())
        }
        return wv
    }

    private fun destroyWebView(tab: BrowserTab) {
        runCatching { tab.scriptHandler?.remove() }
        tab.scriptHandler = null
        val wv = tab.webView ?: return
        tab.webView = null
        wv.stopLoading()
        (wv.parent as? ViewGroup)?.removeView(wv)
        wv.removeAllViews()
        wv.destroy()
    }

    private fun captureSnapshot(tab: BrowserTab) {
        val wv = tab.webView ?: return
        if (wv.width <= 0 || wv.height <= 0 || tab.url.isEmpty()) return
        try {
            val scale = 0.5f
            val bmp = Bitmap.createBitmap(
                (wv.width * scale).toInt().coerceAtLeast(1),
                (wv.height * scale).toInt().coerceAtLeast(1),
                Bitmap.Config.ARGB_8888,
            )
            val canvas = Canvas(bmp)
            canvas.scale(scale, scale)
            wv.draw(canvas)
            tab.snapshot = bmp
        } catch (e: Throwable) {
            // Out of memory or drawing failure — snapshot is best-effort.
        }
    }

    private fun evictIfNeeded() {
        while (tabs.count { it.webView != null } > MAX_LIVE) {
            val victim = tabs.filter { it.webView != null && it.id != activeTabId }
                .minByOrNull { it.lastAccess } ?: break
            captureSnapshot(victim)
            val bundle = Bundle()
            victim.webView?.saveState(bundle)
            victim.savedState = bundle
            destroyWebView(victim)
        }
    }

    // ------------------------------------------------------------------
    // Configuration
    // ------------------------------------------------------------------

    private fun isAppDark(s: BrowserSettings): Boolean = when (s.themeMode) {
        1 -> false
        2 -> true
        else -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }

    private fun mixedContentMode(s: BrowserSettings): Int =
        if (s.httpsOnly) WebSettings.MIXED_CONTENT_NEVER_ALLOW else WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE

    private fun effectiveUserAgent(tab: BrowserTab): String {
        if (tab.desktopMode) return UrlUtils.DESKTOP_UA
        return sessionUserAgent ?: host.activeCustomUa() ?: defaultUserAgent
    }

    private fun dntHeaders(): Map<String, String> =
        if (host.settings().doNotTrack) mapOf("DNT" to "1", "Sec-GPC" to "1") else emptyMap()

    private fun applyCompatSettings(st: WebSettings, s: BrowserSettings) {
        WebSettingsCompat.setSafeBrowsingEnabled(st, s.safeBrowsing)
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(st, s.webDarkening && isAppDark(s))
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configure(wv: WebView, tab: BrowserTab) {
        val s = host.settings()
        val st = wv.settings
        st.javaScriptEnabled = s.javascriptEnabled
        st.domStorageEnabled = !tab.incognito
        @Suppress("DEPRECATION")
        st.databaseEnabled = !tab.incognito
        st.setSupportMultipleWindows(true)
        st.javaScriptCanOpenWindowsAutomatically = false
        st.mediaPlaybackRequiresUserGesture = true
        st.setGeolocationEnabled(!s.blockLocationRequests)
        st.loadWithOverviewMode = true
        st.useWideViewPort = true
        st.setSupportZoom(true)
        st.builtInZoomControls = true
        st.displayZoomControls = false
        st.textZoom = s.textZoom
        st.userAgentString = effectiveUserAgent(tab)
        st.mixedContentMode = mixedContentMode(s)
        st.cacheMode = WebSettings.LOAD_DEFAULT
        st.allowFileAccess = false
        st.allowContentAccess = false
        applyCompatSettings(st, s)
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(wv, !s.blockThirdPartyCookies && !tab.incognito)
        }
        wv.setBackgroundColor(if (isAppDark(s)) 0xFF0B100E.toInt() else 0xFFFFFFFF.toInt())
        wv.overScrollMode = View.OVER_SCROLL_NEVER
    }

    private fun installShield(wv: WebView, tab: BrowserTab) {
        val s = host.settings()
        if (!s.fingerprintShield && !s.doNotTrack) return
        if (!docStartSupported) return // fallback injection happens in onPageStarted
        runCatching { tab.scriptHandler?.remove() }
        val level = if (s.fingerprintShield) s.privacyLevel else PrivacyLevel.STANDARD
        val script = FingerprintShield.build(level, s.doNotTrack, tab.id * 7919L + tab.createdAt)
        tab.scriptHandler = runCatching {
            WebViewCompat.addDocumentStartJavaScript(wv, script, setOf("*"))
        }.getOrNull()
    }

    // ------------------------------------------------------------------
    // Clients
    // ------------------------------------------------------------------

    private inner class UltraWebViewClient(private val tab: BrowserTab) : WebViewClient() {

        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            val s = host.settings()
            if (!s.blockTrackers) return null
            val uri = request.url
            val hostName = uri.host ?: return null
            val pageHost = runCatching { Uri.parse(tab.url).host }.getOrNull()
            val category = blocker.blockedCategory(
                requestHost = hostName,
                path = uri.path ?: "",
                query = runCatching { uri.query }.getOrNull(),
                isMainFrame = request.isForMainFrame,
                pageHost = pageHost,
            )
            if (category != null) {
                tab.blockedCount += 1
                host.onTrackerBlocked(category)
                return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
            }
            return null
        }

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val uri = request.url
            when (uri.scheme?.lowercase()) {
                "http", "https" -> {
                    if (request.isForMainFrame && host.settings().httpsOnly && uri.scheme?.lowercase() == "http") {
                        val upgraded = uri.buildUpon().scheme("https").build().toString()
                        host.onHttpsUpgrade()
                        tab.url = upgraded
                        tab.httpsSecure = true
                        view.loadUrl(upgraded, dntHeaders())
                        return true
                    }
                    return false
                }
                "about", "data", "blob", "javascript" -> return false
                else -> {
                    host.onExternalScheme(uri.toString(), tab.incognito)
                    return true
                }
            }
        }

        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
            tab.url = url
            tab.isLoading = true
            tab.errorText = null
            tab.httpsSecure = UrlUtils.isSecure(url)
            tab.canGoBack = view.canGoBack()
            tab.canGoForward = view.canGoForward()
            val s = host.settings()
            if (!docStartSupported && (s.fingerprintShield || s.doNotTrack)) {
                val level = if (s.fingerprintShield) s.privacyLevel else PrivacyLevel.STANDARD
                view.evaluateJavascript(FingerprintShield.build(level, s.doNotTrack, tab.id * 7919L + tab.createdAt), null)
            }
            if (s.fingerprintShield) host.onPageProtected()
        }

        override fun onPageFinished(view: WebView, url: String) {
            tab.isLoading = false
            tab.progress = 100
            tab.canGoBack = view.canGoBack()
            tab.canGoForward = view.canGoForward()
            if (tab.title.isEmpty()) tab.title = UrlUtils.prettyHost(url)
            host.onPageFinished(tab)
        }

        override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
            tab.url = url
            tab.httpsSecure = UrlUtils.isSecure(url)
            tab.canGoBack = view.canGoBack()
            tab.canGoForward = view.canGoForward()
            host.onVisit(url, tab.title, tab.incognito)
        }

        override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
            host.onSslError(handler, error.url ?: tab.url)
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (request.isForMainFrame) {
                tab.errorText = error.description?.toString() ?: "The page could not be loaded"
                tab.isLoading = false
            }
        }

        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            host.onRenderProcessGone(tab)
            return true
        }
    }

    private inner class UltraChromeClient(private val tab: BrowserTab) : WebChromeClient() {

        override fun onProgressChanged(view: WebView, newProgress: Int) {
            tab.progress = newProgress
        }

        override fun onReceivedTitle(view: WebView, title: String) {
            tab.title = title
            host.onTitle(tab.url, title, tab.incognito)
        }

        override fun onReceivedIcon(view: WebView, icon: Bitmap) {
            tab.favicon = runCatching { Bitmap.createScaledBitmap(icon, 64, 64, true) }.getOrNull()
        }

        override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean {
            val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
            val created = newTab(tab.incognito, select = false)
            transport.webView = ensureWebView(created, autoLoad = false)
            resultMsg.sendToTarget()
            selectTab(created.id)
            return true
        }

        override fun onCloseWindow(window: WebView) {
            closeTab(tab.id)
        }

        override fun onShowCustomView(view: View, callback: CustomViewCallback) {
            host.onCustomView(view, callback)
        }

        override fun onHideCustomView() {
            host.onCustomView(null, null)
        }

        override fun onPermissionRequest(request: PermissionRequest) {
            host.onPermissionRequest(request)
        }

        override fun onGeolocationPermissionsShowPrompt(origin: String, callback: GeolocationPermissions.Callback) {
            host.onGeolocationRequest(origin, callback)
        }

        override fun onGeolocationPermissionsHidePrompt() {
            host.onGeolocationHidden()
        }

        override fun onJsAlert(view: WebView, url: String, message: String, result: JsResult): Boolean {
            host.onJsDialog(JsDialogSpec(JsKind.ALERT, url, message, "", { result.cancel() }, { result.confirm() }))
            return true
        }

        override fun onJsConfirm(view: WebView, url: String, message: String, result: JsResult): Boolean {
            host.onJsDialog(JsDialogSpec(JsKind.CONFIRM, url, message, "", { result.cancel() }, { result.confirm() }))
            return true
        }

        override fun onJsPrompt(view: WebView, url: String, message: String, defaultValue: String, result: JsPromptResult): Boolean {
            host.onJsDialog(JsDialogSpec(JsKind.PROMPT, url, message, defaultValue, { result.cancel() }, { text -> result.confirm(text) }))
            return true
        }

        override fun onJsBeforeUnload(view: WebView, url: String, message: String, result: JsResult): Boolean {
            host.onJsDialog(JsDialogSpec(JsKind.UNLOAD, url, message, "", { result.cancel() }, { result.confirm() }))
            return true
        }

        override fun onShowFileChooser(view: WebView, filePathCallback: ValueCallback<Array<Uri>>, fileChooserParams: FileChooserParams): Boolean {
            host.onFileChooser(filePathCallback, fileChooserParams)
            return true
        }
    }

    companion object {
        private const val MAX_LIVE = 6
    }
}
