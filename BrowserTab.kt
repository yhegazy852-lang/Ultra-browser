package com.agon.app.browser

import android.graphics.Bitmap
import android.os.Bundle
import android.os.SystemClock
import android.webkit.WebView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.webkit.ScriptHandler

/**
 * State of a single tab. The WebView itself is created lazily and may be
 * evicted under memory pressure; url/title/snapshot/savedState survive so the
 * tab can be restored cheaply.
 */
class BrowserTab(val id: Long, val incognito: Boolean) {
    var webView by mutableStateOf<WebView?>(null)
    var url by mutableStateOf("")
    var title by mutableStateOf("")
    var progress by mutableStateOf(0)
    var isLoading by mutableStateOf(false)
    var favicon by mutableStateOf<Bitmap?>(null)
    var snapshot by mutableStateOf<Bitmap?>(null)
    var blockedCount by mutableStateOf(0)
    var desktopMode by mutableStateOf(false)
    var httpsSecure by mutableStateOf(false)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var errorText by mutableStateOf<String?>(null)
    var savedState: Bundle? = null
    var scriptHandler: ScriptHandler? = null
    var lastAccess: Long = SystemClock.elapsedRealtime()
    val createdAt: Long = System.currentTimeMillis()

    val isHome: Boolean get() = url.isEmpty() || url == "about:blank"
}
