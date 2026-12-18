package com.agon.app.data

import kotlinx.serialization.Serializable

@Serializable
data class Bookmark(
    val id: String,
    val title: String,
    val url: String,
    val createdAt: Long,
)

@Serializable
data class HistoryEntry(
    val id: String,
    val url: String,
    val title: String,
    val visitedAt: Long,
)

@Serializable
data class DownloadRecord(
    val id: Long,
    val fileName: String,
    val url: String,
    val mimeType: String,
    val sizeBytes: Long,
    val startedAt: Long,
    val status: Int = STATUS_RUNNING,
    val progress: Int = 0,
    val incognito: Boolean = false,
) {
    companion object {
        const val STATUS_RUNNING = 0
        const val STATUS_DONE = 1
        const val STATUS_FAILED = 2
    }
}

@Serializable
data class UaProfile(
    val id: String,
    val name: String,
    val userAgent: String,
    val isDefault: Boolean = false,
    val createdAt: Long = 0L,
)

enum class PrivacyLevel(val label: String, val tagline: String) {
    STANDARD("Standard", "Blocks trackers and third-party cookies. Best compatibility."),
    STRICT("Strict", "Adds canvas, WebGL, hardware and sensor fingerprint protection."),
    MAXIMUM("Maximum", "Aggressive spoofing. Some sites may break (WebGL, WebRTC, canvas)."),
}

enum class SearchEngine(val id: String, val label: String, val template: String) {
    DUCKDUCKGO("duckduckgo", "DuckDuckGo", "https://duckduckgo.com/?q=%s"),
    GOOGLE("google", "Google", "https://www.google.com/search?q=%s"),
    BING("bing", "Bing", "https://www.bing.com/search?q=%s"),
    STARTPAGE("startpage", "Startpage", "https://www.startpage.com/sp/search?query=%s"),
    BRAVE("brave", "Brave Search", "https://search.brave.com/search?q=%s"),
    ECOSIA("ecosia", "Ecosia", "https://www.ecosia.org/search?q=%s");

    companion object {
        fun byId(id: String): SearchEngine = entries.firstOrNull { it.id == id } ?: DUCKDUCKGO
    }
}

data class BrowserSettings(
    val themeMode: Int = 0, // 0 system, 1 light, 2 dark
    val webDarkening: Boolean = true,
    val textZoom: Int = 100,
    val searchEngineId: String = SearchEngine.DUCKDUCKGO.id,
    val privacyLevel: PrivacyLevel = PrivacyLevel.STRICT,
    val blockTrackers: Boolean = true,
    val customFiltersEnabled: Boolean = true,
    val blockThirdPartyCookies: Boolean = true,
    val httpsOnly: Boolean = true,
    val doNotTrack: Boolean = true,
    val fingerprintShield: Boolean = true,
    val blockMediaRequests: Boolean = true,
    val blockLocationRequests: Boolean = true,
    val javascriptEnabled: Boolean = true,
    val safeBrowsing: Boolean = true,
    val saveHistory: Boolean = true,
    val clearOnExit: Boolean = false,
    val customUaEnabled: Boolean = false,
    val activeUaProfileId: String? = null,
)

data class PrivacyTotals(
    val trackers: Long = 0L,
    val upgrades: Long = 0L,
    val pages: Long = 0L,
)

sealed interface Suggestion {
    data class Search(val query: String, val engineLabel: String) : Suggestion
    data class Open(val url: String, val title: String, val bookmarked: Boolean) : Suggestion
}

@Serializable
data class CustomFilters(
    val domains: Set<String> = emptySet(),
    val thirdPartyOnly: Set<String> = emptySet(),
    val exceptions: Set<String> = emptySet(),
    val updatedAt: Long = 0L,
    val sourceLabel: String = "",
)
