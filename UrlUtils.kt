package com.agon.app.browser

import android.net.Uri
import com.agon.app.data.SearchEngine
import java.net.URLEncoder

object UrlUtils {

    const val DESKTOP_UA =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    fun isProbablyUrl(input: String): Boolean {
        val t = input.trim()
        if (t.isEmpty() || t.contains(' ')) return false
        val lower = t.lowercase()
        if (lower.startsWith("http://") || lower.startsWith("https://") ||
            lower.startsWith("about:") || lower.startsWith("file://") || lower.startsWith("data:")
        ) return true
        if (lower == "localhost" || lower.startsWith("localhost:") || lower.startsWith("localhost/")) return true
        val hostPart = t.substringBefore('/').substringBefore(':')
        if (hostPart.contains('.') && !hostPart.startsWith(".") && !hostPart.endsWith(".")) {
            val tld = hostPart.substringAfterLast('.')
            if (tld.length >= 2 && tld.all { it.isLetter() || it.isDigit() }) return true
        }
        // Bare IPv4
        val parts = hostPart.split('.')
        if (parts.size == 4 && parts.all { p -> p.isNotEmpty() && p.all { it.isDigit() } && p.toIntOrNull() in 0..255 }) return true
        return false
    }

    /** Returns resolved URL and whether an HTTPS upgrade was applied. */
    fun resolve(input: String, engine: SearchEngine, httpsOnly: Boolean): Pair<String, Boolean> {
        val t = input.trim()
        if (t.isEmpty()) return "" to false
        if (isProbablyUrl(t)) {
            var url = t
            val lower = url.lowercase()
            if (!lower.startsWith("http://") && !lower.startsWith("https://") && !lower.startsWith("about:") &&
                !lower.startsWith("file://") && !lower.startsWith("data:")
            ) {
                url = "https://$url"
            }
            var upgraded = false
            if (httpsOnly && url.lowercase().startsWith("http://")) {
                url = "https://" + url.substring(7)
                upgraded = true
            }
            return url to upgraded
        }
        val encoded = URLEncoder.encode(t, "UTF-8")
        return engine.template.replace("%s", encoded) to false
    }

    fun host(url: String): String = try {
        Uri.parse(url).host ?: url
    } catch (e: Exception) {
        url
    }

    fun prettyHost(url: String): String = host(url).removePrefix("www.")

    fun isSecure(url: String): Boolean = url.lowercase().startsWith("https://")

    fun letterFor(title: String, url: String): String {
        val source = title.ifBlank { prettyHost(url) }
        val c = source.firstOrNull { it.isLetterOrDigit() } ?: 'U'
        return c.uppercaseChar().toString()
    }
}
