package com.agon.app.viewmodel

import android.Manifest
import android.app.Application
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.view.View
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.agon.app.browser.BrowserHost
import com.agon.app.browser.BrowserTab
import com.agon.app.browser.FileChooserSpec
import com.agon.app.browser.JsDialogSpec
import com.agon.app.browser.LinkMenuSpec
import com.agon.app.browser.TabManager
import com.agon.app.browser.UrlUtils
import com.agon.app.data.BookmarkRepository
import com.agon.app.data.BrowserSettings
import com.agon.app.data.CustomFilters
import com.agon.app.data.DownloadRecord
import com.agon.app.data.DownloadRepository
import com.agon.app.data.HistoryRepository
import com.agon.app.data.JsonStore
import com.agon.app.data.PrivacyTotals
import com.agon.app.data.SettingsRepository
import com.agon.app.data.UaRepository
import com.agon.app.privacy.TrackerBlocker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

class BrowserViewModel(app: Application) : AndroidViewModel(app), BrowserHost {

    private val ctx: Context = app.applicationContext

    val settingsRepo = SettingsRepository(ctx)
    val bookmarks = BookmarkRepository(ctx)
    val history = HistoryRepository(ctx)
    val uaProfiles = UaRepository(ctx)
    val downloads = DownloadRepository(ctx)
    val blocker = TrackerBlocker()
    val tabs = TabManager(ctx, this, blocker)

    val settings: StateFlow<BrowserSettings> =
        settingsRepo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, BrowserSettings())
    val totals: StateFlow<PrivacyTotals> =
        settingsRepo.totals.stateIn(viewModelScope, SharingStarted.Eagerly, PrivacyTotals())

    // Session privacy stats
    var sessionTrackers by mutableStateOf(0L)
        private set
    var sessionUpgrades by mutableStateOf(0L)
        private set
    var sessionPages by mutableStateOf(0L)
        private set
    private var pendingTrackers = 0L
    private var pendingUpgrades = 0L
    private var pendingPages = 0L

    // UI state
    var showTabSwitcher by mutableStateOf(false)
    var showMenu by mutableStateOf(false)
    var showFind by mutableStateOf(false)
    var findQuery by mutableStateOf("")
    var findIndex by mutableStateOf(0)
    var findCount by mutableStateOf(0)
    var showQr by mutableStateOf(false)
    var chromeHidden by mutableStateOf(false)
    var customView by mutableStateOf<View?>(null)
        private set
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    var jsDialog by mutableStateOf<JsDialogSpec?>(null)
    var permissionRequest by mutableStateOf<PermissionRequest?>(null)
    var geoRequest by mutableStateOf<Pair<String, GeolocationPermissions.Callback>?>(null)
    var sslPrompt by mutableStateOf<Pair<SslErrorHandler, String>?>(null)
    var linkMenu by mutableStateOf<LinkMenuSpec?>(null)
    var fileChooser by mutableStateOf<FileChooserSpec?>(null)
    var filterInfo by mutableStateOf(CustomFilters())
    var filterBusy by mutableStateOf(false)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages

    var systemPermissionRequester: ((Array<String>, (Map<String, Boolean>) -> Unit) -> Unit)? = null
    var filterFilePicker: (() -> Unit)? = null

    private val http by lazy { OkHttpClient() }

    init {
        viewModelScope.launch {
            val stored = withContext(Dispatchers.IO) { JsonStore.load(ctx, "filters.json", CustomFilters()) }
            filterInfo = stored
            blocker.custom = stored
        }
        viewModelScope.launch {
            settings.collect { s ->
                blocker.builtInEnabled = s.blockTrackers
                blocker.customEnabled = s.customFiltersEnabled
                tabs.applySettings(s)
            }
        }
    }

    fun toast(message: String) {
        _messages.tryEmit(message)
    }

    fun updateSettings(transform: (BrowserSettings) -> BrowserSettings) {
        viewModelScope.launch { settingsRepo.save(transform(settings.value)) }
    }

    // ------------------------------------------------------------------
    // BrowserHost implementation
    // ------------------------------------------------------------------

    override fun settings(): BrowserSettings = settings.value

    override fun activeCustomUa(): String? {
        val s = settings.value
        if (!s.customUaEnabled) return null
        val profiles = uaProfiles.items.value
        return profiles.firstOrNull { it.id == s.activeUaProfileId }?.userAgent
            ?: profiles.firstOrNull { it.isDefault }?.userAgent
    }

    override fun onVisit(url: String, title: String, incognito: Boolean) {
        if (!incognito && settings.value.saveHistory && url.startsWith("http")) history.record(url, title)
    }

    override fun onTitle(url: String, title: String, incognito: Boolean) {
        if (!incognito && settings.value.saveHistory && url.startsWith("http")) history.updateTitle(url, title)
    }

    override fun onTrackerBlocked(category: String) {
        sessionTrackers += 1
        pendingTrackers += 1
    }

    override fun onHttpsUpgrade() {
        sessionUpgrades += 1
        pendingUpgrades += 1
    }

    override fun onPageProtected() {
        sessionPages += 1
        pendingPages += 1
    }

    override fun onPageFinished(tab: BrowserTab) {
        flushTotals()
    }

    private fun flushTotals() {
        val t = pendingTrackers
        val u = pendingUpgrades
        val p = pendingPages
        if (t == 0L && u == 0L && p == 0L) return
        pendingTrackers = 0
        pendingUpgrades = 0
        pendingPages = 0
        viewModelScope.launch { settingsRepo.addTotals(t, u, p) }
    }

    override fun onDownload(url: String, userAgent: String, contentDisposition: String?, mimeType: String?, contentLength: Long, incognito: Boolean) {
        startDownload(url, userAgent, contentDisposition, mimeType, contentLength, incognito)
    }

    override fun onJsDialog(spec: JsDialogSpec) {
        jsDialog = spec
    }

    override fun onPermissionRequest(request: PermissionRequest) {
        if (settings.value.blockMediaRequests) {
            request.deny()
            toast("Camera / microphone request blocked")
        } else {
            permissionRequest = request
        }
    }

    override fun onGeolocationRequest(origin: String, callback: GeolocationPermissions.Callback) {
        if (settings.value.blockLocationRequests) {
            callback.invoke(origin, false, false)
            toast("Location request blocked")
        } else {
            geoRequest = origin to callback
        }
    }

    override fun onGeolocationHidden() {
        geoRequest = null
    }

    override fun onSslError(handler: SslErrorHandler, url: String) {
        sslPrompt = handler to url
    }

    override fun onCustomView(view: View?, callback: WebChromeClient.CustomViewCallback?) {
        if (view == null) {
            customView = null
            customViewCallback = null
        } else {
            customView = view
            customViewCallback = callback
        }
    }

    override fun onFileChooser(callback: ValueCallback<Array<Uri>>, params: WebChromeClient.FileChooserParams) {
        val intent = params.createIntent()
        if (intent == null) {
            callback.onReceiveValue(null)
            return
        }
        fileChooser = FileChooserSpec(callback, intent)
    }

    override fun onExternalScheme(url: String, incognito: Boolean) {
        try {
            val intent = if (url.startsWith("intent:")) {
                Intent.parseUri(url, Intent.URI_INTENT_SCHEME).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    component = null
                    selector = null
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
            } else {
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
            }
            ctx.startActivity(intent)
        } catch (e: Exception) {
            toast("No app found to open this link")
        }
    }

    override fun onLongPress(tab: BrowserTab, url: String, isLink: Boolean) {
        linkMenu = LinkMenuSpec(url, isLink, tab.incognito)
    }

    override fun onPrivateSessionEnded() {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        WebStorage.getInstance().deleteAllData()
        tabs.clearCaches()
        toast("Private session ended — browsing data cleared")
    }

    override fun onRenderProcessGone(tab: BrowserTab) {
        tabs.recoverTab(tab)
        toast("Page reloaded after a memory interruption")
    }

    // ------------------------------------------------------------------
    // Prompt resolution
    // ------------------------------------------------------------------

    fun resolveWebRequest(allow: Boolean) {
        val request = permissionRequest ?: return
        permissionRequest = null
        if (!allow) {
            request.deny()
            return
        }
        val wanted = request.resources.filter {
            it == PermissionRequest.RESOURCE_VIDEO_CAPTURE || it == PermissionRequest.RESOURCE_AUDIO_CAPTURE
        }
        val perms = wanted.mapNotNull {
            when (it) {
                PermissionRequest.RESOURCE_VIDEO_CAPTURE -> Manifest.permission.CAMERA
                PermissionRequest.RESOURCE_AUDIO_CAPTURE -> Manifest.permission.RECORD_AUDIO
                else -> null
            }
        }.toTypedArray()
        val requester = systemPermissionRequester
        if (wanted.isEmpty() || requester == null) {
            request.grant(wanted.toTypedArray())
            return
        }
        requester(perms) { result ->
            val granted = wanted.filter { res ->
                val perm = if (res == PermissionRequest.RESOURCE_VIDEO_CAPTURE) Manifest.permission.CAMERA else Manifest.permission.RECORD_AUDIO
                result[perm] == true
            }
            if (granted.isEmpty()) request.deny() else request.grant(granted.toTypedArray())
        }
    }

    fun resolveGeo(allow: Boolean) {
        val (origin, callback) = geoRequest ?: return
        geoRequest = null
        if (!allow) {
            callback.invoke(origin, false, false)
            return
        }
        val requester = systemPermissionRequester
        if (requester == null) {
            callback.invoke(origin, true, false)
            return
        }
        requester(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)) { result ->
            callback.invoke(origin, result[Manifest.permission.ACCESS_FINE_LOCATION] == true, false)
        }
    }

    fun resolveSsl(proceed: Boolean) {
        val (handler, _) = sslPrompt ?: return
        sslPrompt = null
        if (proceed) handler.proceed() else handler.cancel()
    }

    fun resolveFileChooser(uris: Array<Uri>?) {
        fileChooser?.callback?.onReceiveValue(uris)
        fileChooser = null
    }

    fun exitCustomView() {
        val callback = customViewCallback
        customView = null
        customViewCallback = null
        callback?.onCustomViewHidden()
    }

    // ------------------------------------------------------------------
    // Actions
    // ------------------------------------------------------------------

    fun toggleBookmark(url: String, title: String) {
        if (url.isEmpty()) return
        if (bookmarks.isBookmarked(url)) {
            bookmarks.removeByUrl(url)
            toast("Bookmark removed")
        } else {
            bookmarks.add(title.ifBlank { UrlUtils.prettyHost(url) }, url)
            toast("Bookmarked")
        }
    }

    fun sharePage(context: Context) {
        val tab = tabs.activeTab ?: return
        if (tab.url.isEmpty()) return
        try {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, tab.url)
                putExtra(Intent.EXTRA_SUBJECT, tab.title)
            }
            context.startActivity(Intent.createChooser(send, "Share page").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            toast("Sharing unavailable")
        }
    }

    fun shareLink(context: Context, url: String) {
        try {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, url)
            }
            context.startActivity(Intent.createChooser(send, "Share link").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            toast("Sharing unavailable")
        }
    }

    fun toggleDesktopMode() {
        val tab = tabs.activeTab ?: return
        tab.desktopMode = !tab.desktopMode
        tabs.applyUserAgent(tab)
        tab.webView?.reload()
        toast(if (tab.desktopMode) "Desktop site enabled" else "Mobile site enabled")
    }

    fun applySessionUa(userAgent: String) {
        tabs.sessionUserAgent = userAgent
        tabs.refreshUserAgents()
        toast("User agent applied to this session")
    }

    fun clearSessionUa() {
        tabs.sessionUserAgent = null
        tabs.refreshUserAgents()
        toast("Session user agent cleared")
    }

    fun startFind() {
        showFind = true
        val wv = tabs.activeTab?.webView ?: return
        wv.setFindListener { activeMatchOrdinal, numberOfMatches, isDoneCounting ->
            if (isDoneCounting) {
                findCount = numberOfMatches
                findIndex = if (numberOfMatches > 0) activeMatchOrdinal else 0
            }
        }
        if (findQuery.isNotEmpty()) wv.findAllAsync(findQuery)
    }

    fun updateFind(query: String) {
        findQuery = query
        tabs.activeTab?.webView?.findAllAsync(query)
    }

    fun findNext(forward: Boolean) {
        tabs.activeTab?.webView?.findNext(forward)
    }

    fun closeFind() {
        showFind = false
        tabs.activeTab?.webView?.clearMatches()
    }

    fun resetStats() {
        sessionTrackers = 0
        sessionUpgrades = 0
        sessionPages = 0
        viewModelScope.launch { settingsRepo.resetTotals() }
        toast("Protection statistics reset")
    }

    fun clearBrowsingData(clearHistory: Boolean, clearCookies: Boolean, clearCache: Boolean) {
        if (clearHistory) history.clear()
        if (clearCookies) {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
            WebStorage.getInstance().deleteAllData()
        }
        if (clearCache) tabs.clearCaches()
        toast("Browsing data cleared")
    }

    fun onExit() {
        flushTotals()
        if (settings.value.clearOnExit) clearBrowsingData(clearHistory = true, clearCookies = true, clearCache = true)
    }

    // ------------------------------------------------------------------
    // Downloads
    // ------------------------------------------------------------------

    private fun downloadManager(): DownloadManager? =
        ctx.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager

    fun startDownload(url: String, userAgent: String, contentDisposition: String?, mimeType: String?, contentLength: Long, incognito: Boolean) {
        if (url.startsWith("blob:") || url.startsWith("data:")) {
            toast("This download type is not supported")
            return
        }
        val dm = downloadManager()
        if (dm == null) {
            toast("Downloads are unavailable on this device")
            return
        }
        if (Build.VERSION.SDK_INT < 29 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) {
            val requester = systemPermissionRequester
            if (requester != null) {
                requester(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE)) { result ->
                    if (result[Manifest.permission.WRITE_EXTERNAL_STORAGE] == true) {
                        enqueueDownload(dm, url, userAgent, contentDisposition, mimeType, contentLength, incognito)
                    } else {
                        toast("Storage permission is required to save downloads")
                    }
                }
                return
            }
        }
        enqueueDownload(dm, url, userAgent, contentDisposition, mimeType, contentLength, incognito)
    }

    private fun enqueueDownload(
        dm: DownloadManager,
        url: String,
        userAgent: String,
        contentDisposition: String?,
        mimeType: String?,
        contentLength: Long,
        incognito: Boolean,
    ) {
        try {
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                systemPermissionRequester?.invoke(arrayOf(Manifest.permission.POST_NOTIFICATIONS)) {}
            }
            val name = URLUtil.guessFileName(url, contentDisposition, mimeType)
            val request = DownloadManager.Request(Uri.parse(url)).apply {
                setTitle(name)
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
                setAllowedOverMetered(true)
                setAllowedOverRoaming(true)
                addRequestHeader("User-Agent", userAgent)
                CookieManager.getInstance().getCookie(url)?.let { addRequestHeader("Cookie", it) }
                if (settings.value.doNotTrack) addRequestHeader("DNT", "1")
            }
            val id = dm.enqueue(request)
            downloads.add(DownloadRecord(id, name, url, mimeType ?: "", contentLength, System.currentTimeMillis(), DownloadRecord.STATUS_RUNNING, 0, incognito))
            toast("Download started")
        } catch (e: Exception) {
            toast("Download failed to start")
        }
    }

    fun refreshDownload(id: Long) {
        val dm = downloadManager() ?: return
        try {
            val cursor = dm.query(DownloadManager.Query().setFilterById(id)) ?: return
            cursor.use {
                if (it.moveToFirst()) {
                    val status = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                    val total = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                    val soFar = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                    val progress = if (total > 0) ((soFar * 100) / total).toInt() else 0
                    val mapped = when (status) {
                        DownloadManager.STATUS_SUCCESSFUL -> DownloadRecord.STATUS_DONE
                        DownloadManager.STATUS_FAILED -> DownloadRecord.STATUS_FAILED
                        else -> DownloadRecord.STATUS_RUNNING
                    }
                    downloads.updateStatus(id, mapped, if (mapped == DownloadRecord.STATUS_DONE) 100 else progress)
                }
            }
        } catch (e: Exception) {
            // Query failed — leave record untouched.
        }
    }

    fun refreshAllDownloads() {
        downloads.items.value.filter { it.status == DownloadRecord.STATUS_RUNNING }.forEach { refreshDownload(it.id) }
    }

    fun openDownload(record: DownloadRecord) {
        val dm = downloadManager() ?: return
        try {
            val uri = dm.getUriForDownloadedFile(record.id)
            if (uri == null) {
                toast("File is not available yet")
                return
            }
            val mime = dm.getMimeTypeForDownloadedFile(record.id) ?: "*/*"
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(intent)
        } catch (e: Exception) {
            toast("No app can open this file")
        }
    }

    fun cancelDownload(record: DownloadRecord) {
        downloadManager()?.remove(record.id)
        downloads.updateStatus(record.id, DownloadRecord.STATUS_FAILED, record.progress)
        toast("Download cancelled")
    }

    // ------------------------------------------------------------------
    // Filter lists
    // ------------------------------------------------------------------

    private suspend fun applyFilterText(text: String, label: String) {
        val parsed = withContext(Dispatchers.Default) { blocker.parse(text) }
        val result = parsed.copy(updatedAt = System.currentTimeMillis(), sourceLabel = label)
        withContext(Dispatchers.IO) { JsonStore.save(ctx, "filters.json", result) }
        blocker.custom = result
        filterInfo = result
        toast("${result.domains.size + result.thirdPartyOnly.size} filter rules active")
    }

    fun importFilters(text: String) {
        if (text.isBlank()) {
            toast("Nothing to import")
            return
        }
        viewModelScope.launch {
            filterBusy = true
            try {
                applyFilterText(text, "Pasted rules")
            } catch (e: Exception) {
                toast("Import failed")
            } finally {
                filterBusy = false
            }
        }
    }

    fun importFiltersFromUri(uri: Uri) {
        viewModelScope.launch {
            filterBusy = true
            try {
                val text = withContext(Dispatchers.IO) {
                    ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                }
                applyFilterText(text, "Imported file")
            } catch (e: Exception) {
                toast("Could not read the file")
            } finally {
                filterBusy = false
            }
        }
    }

    fun updateEasyList() {
        viewModelScope.launch {
            filterBusy = true
            try {
                val body = withContext(Dispatchers.IO) {
                    val request = Request.Builder().url("https://easylist.to/easylist/easylist.txt").build()
                    http.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) error("HTTP ${response.code}")
                        response.body?.string() ?: ""
                    }
                }
                applyFilterText(body, "EasyList")
            } catch (e: Exception) {
                toast("EasyList update failed — check connection")
            } finally {
                filterBusy = false
            }
        }
    }

    fun clearCustomFilters() {
        viewModelScope.launch {
            val empty = CustomFilters()
            withContext(Dispatchers.IO) { JsonStore.save(ctx, "filters.json", empty) }
            blocker.custom = empty
            filterInfo = empty
            toast("Custom filters removed")
        }
    }

    // ------------------------------------------------------------------
    // Lifecycle
    // ------------------------------------------------------------------

    fun onAppStart() {
        tabs.resumeTimers()
    }

    fun onAppStop() {
        tabs.pauseTimers()
        CookieManager.getInstance().flush()
        flushTotals()
    }

    fun onTrim(level: Int) {
        tabs.onTrim(level)
    }

    override fun onCleared() {
        tabs.destroyAll()
        super.onCleared()
    }
}
