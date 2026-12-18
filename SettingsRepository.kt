package com.agon.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsStore by preferencesDataStore(name = "ultra_settings")

class SettingsRepository(private val context: Context) {

    val settings: Flow<BrowserSettings> = context.settingsStore.data.map { p ->
        BrowserSettings(
            themeMode = p[K_THEME] ?: 0,
            webDarkening = p[K_WEB_DARK] ?: true,
            textZoom = p[K_ZOOM] ?: 100,
            searchEngineId = p[K_ENGINE] ?: SearchEngine.DUCKDUCKGO.id,
            privacyLevel = PrivacyLevel.entries.getOrElse(p[K_LEVEL] ?: 1) { PrivacyLevel.STRICT },
            blockTrackers = p[K_TRACKERS] ?: true,
            customFiltersEnabled = p[K_CUSTOM_FILTERS] ?: true,
            blockThirdPartyCookies = p[K_3P_COOKIES] ?: true,
            httpsOnly = p[K_HTTPS] ?: true,
            doNotTrack = p[K_DNT] ?: true,
            fingerprintShield = p[K_FP] ?: true,
            blockMediaRequests = p[K_MEDIA] ?: true,
            blockLocationRequests = p[K_GEO] ?: true,
            javascriptEnabled = p[K_JS] ?: true,
            safeBrowsing = p[K_SAFE] ?: true,
            saveHistory = p[K_HISTORY] ?: true,
            clearOnExit = p[K_CLEAR_EXIT] ?: false,
            customUaEnabled = p[K_UA_ENABLED] ?: false,
            activeUaProfileId = p[K_UA_ACTIVE],
        )
    }

    suspend fun save(s: BrowserSettings) {
        context.settingsStore.edit { p ->
            p[K_THEME] = s.themeMode
            p[K_WEB_DARK] = s.webDarkening
            p[K_ZOOM] = s.textZoom
            p[K_ENGINE] = s.searchEngineId
            p[K_LEVEL] = s.privacyLevel.ordinal
            p[K_TRACKERS] = s.blockTrackers
            p[K_CUSTOM_FILTERS] = s.customFiltersEnabled
            p[K_3P_COOKIES] = s.blockThirdPartyCookies
            p[K_HTTPS] = s.httpsOnly
            p[K_DNT] = s.doNotTrack
            p[K_FP] = s.fingerprintShield
            p[K_MEDIA] = s.blockMediaRequests
            p[K_GEO] = s.blockLocationRequests
            p[K_JS] = s.javascriptEnabled
            p[K_SAFE] = s.safeBrowsing
            p[K_HISTORY] = s.saveHistory
            p[K_CLEAR_EXIT] = s.clearOnExit
            p[K_UA_ENABLED] = s.customUaEnabled
            if (s.activeUaProfileId != null) p[K_UA_ACTIVE] = s.activeUaProfileId else p.remove(K_UA_ACTIVE)
        }
    }

    val totals: Flow<PrivacyTotals> = context.settingsStore.data.map { p ->
        PrivacyTotals(
            trackers = p[K_T_TRACK] ?: 0L,
            upgrades = p[K_T_UP] ?: 0L,
            pages = p[K_T_PAGES] ?: 0L,
        )
    }

    suspend fun addTotals(trackers: Long, upgrades: Long, pages: Long) {
        if (trackers == 0L && upgrades == 0L && pages == 0L) return
        context.settingsStore.edit { p ->
            p[K_T_TRACK] = (p[K_T_TRACK] ?: 0L) + trackers
            p[K_T_UP] = (p[K_T_UP] ?: 0L) + upgrades
            p[K_T_PAGES] = (p[K_T_PAGES] ?: 0L) + pages
        }
    }

    suspend fun resetTotals() {
        context.settingsStore.edit { p ->
            p[K_T_TRACK] = 0L
            p[K_T_UP] = 0L
            p[K_T_PAGES] = 0L
        }
    }

    private companion object {
        val K_THEME = intPreferencesKey("theme_mode")
        val K_WEB_DARK = booleanPreferencesKey("web_darkening")
        val K_ZOOM = intPreferencesKey("text_zoom")
        val K_ENGINE = stringPreferencesKey("search_engine")
        val K_LEVEL = intPreferencesKey("privacy_level")
        val K_TRACKERS = booleanPreferencesKey("block_trackers")
        val K_CUSTOM_FILTERS = booleanPreferencesKey("custom_filters")
        val K_3P_COOKIES = booleanPreferencesKey("third_party_cookies")
        val K_HTTPS = booleanPreferencesKey("https_only")
        val K_DNT = booleanPreferencesKey("dnt")
        val K_FP = booleanPreferencesKey("fingerprint_shield")
        val K_MEDIA = booleanPreferencesKey("block_media")
        val K_GEO = booleanPreferencesKey("block_geo")
        val K_JS = booleanPreferencesKey("javascript")
        val K_SAFE = booleanPreferencesKey("safe_browsing")
        val K_HISTORY = booleanPreferencesKey("save_history")
        val K_CLEAR_EXIT = booleanPreferencesKey("clear_on_exit")
        val K_UA_ENABLED = booleanPreferencesKey("ua_enabled")
        val K_UA_ACTIVE = stringPreferencesKey("ua_active")
        val K_T_TRACK = longPreferencesKey("total_trackers")
        val K_T_UP = longPreferencesKey("total_upgrades")
        val K_T_PAGES = longPreferencesKey("total_pages")
    }
}
