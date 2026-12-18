package com.agon.app.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

class BookmarkRepository(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _items = MutableStateFlow(JsonStore.load(context, "bookmarks.json", emptyList<Bookmark>()))
    val items: StateFlow<List<Bookmark>> = _items

    fun add(title: String, url: String) {
        if (_items.value.any { it.url == url }) return
        _items.update { listOf(Bookmark(UUID.randomUUID().toString(), title, url, System.currentTimeMillis())) + it }
        persist()
    }

    fun remove(id: String) {
        _items.update { list -> list.filterNot { it.id == id } }
        persist()
    }

    fun removeByUrl(url: String) {
        _items.update { list -> list.filterNot { it.url == url } }
        persist()
    }

    fun clear() {
        _items.value = emptyList()
        persist()
    }

    fun isBookmarked(url: String): Boolean = _items.value.any { it.url == url }

    private fun persist() {
        val snapshot = _items.value
        scope.launch { JsonStore.save(context, "bookmarks.json", snapshot) }
    }
}

class HistoryRepository(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _items = MutableStateFlow(JsonStore.load(context, "history.json", emptyList<HistoryEntry>()))
    val items: StateFlow<List<HistoryEntry>> = _items
    private var persistJob: Job? = null

    fun record(url: String, title: String) {
        if (!url.startsWith("http")) return
        _items.update { list ->
            val existing = list.firstOrNull { it.url == url }
            val entry = HistoryEntry(
                id = existing?.id ?: UUID.randomUUID().toString(),
                url = url,
                title = title.ifBlank { existing?.title ?: url },
                visitedAt = System.currentTimeMillis(),
            )
            (listOf(entry) + list.filterNot { it.url == url }).take(2000)
        }
        persistDebounced()
    }

    fun updateTitle(url: String, title: String) {
        if (title.isBlank()) return
        _items.update { list -> list.map { if (it.url == url && it.title != title) it.copy(title = title) else it } }
        persistDebounced()
    }

    fun remove(id: String) {
        _items.update { list -> list.filterNot { it.id == id } }
        persistDebounced()
    }

    fun clear() {
        _items.value = emptyList()
        persistDebounced()
    }

    private fun persistDebounced() {
        persistJob?.cancel()
        persistJob = scope.launch {
            delay(500)
            JsonStore.save(context, "history.json", _items.value)
        }
    }
}

class UaRepository(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _items = MutableStateFlow(loadInitial())
    val items: StateFlow<List<UaProfile>> = _items

    private fun loadInitial(): List<UaProfile> {
        val seeded = JsonStore.load<List<UaProfile>?>(context, "ua_profiles.json", null)
        if (seeded != null) return seeded
        val presets = listOf(
            UaProfile(UUID.randomUUID().toString(), "Chrome · Windows", DESKTOP_CHROME, true, System.currentTimeMillis()),
            UaProfile(UUID.randomUUID().toString(), "Firefox · Windows", DESKTOP_FIREFOX, false, System.currentTimeMillis()),
            UaProfile(UUID.randomUUID().toString(), "Safari · iPhone", IPHONE_SAFARI, false, System.currentTimeMillis()),
            UaProfile(UUID.randomUUID().toString(), "Edge · Windows", DESKTOP_EDGE, false, System.currentTimeMillis()),
        )
        JsonStore.save(context, "ua_profiles.json", presets)
        return presets
    }

    fun add(name: String, userAgent: String) {
        _items.update {
            it + UaProfile(UUID.randomUUID().toString(), name, userAgent, it.isEmpty(), System.currentTimeMillis())
        }
        persist()
    }

    fun update(profile: UaProfile) {
        _items.update { list -> list.map { if (it.id == profile.id) profile else it } }
        persist()
    }

    fun delete(id: String) {
        _items.update { list ->
            val remaining = list.filterNot { it.id == id }
            if (remaining.isNotEmpty() && remaining.none { it.isDefault }) {
                remaining.mapIndexed { i, p -> if (i == 0) p.copy(isDefault = true) else p }
            } else remaining
        }
        persist()
    }

    fun setDefault(id: String) {
        _items.update { list -> list.map { it.copy(isDefault = it.id == id) } }
        persist()
    }

    private fun persist() {
        val snapshot = _items.value
        scope.launch { JsonStore.save(context, "ua_profiles.json", snapshot) }
    }

    companion object {
        const val DESKTOP_CHROME =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        const val DESKTOP_FIREFOX =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:133.0) Gecko/20100101 Firefox/133.0"
        const val IPHONE_SAFARI =
            "Mozilla/5.0 (iPhone; CPU iPhone OS 17_5 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.5 Mobile/15E148 Safari/604.1"
        const val DESKTOP_EDGE =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36 Edg/131.0.0.0"
    }
}

class DownloadRepository(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _items = MutableStateFlow(JsonStore.load(context, "downloads.json", emptyList<DownloadRecord>()))
    val items: StateFlow<List<DownloadRecord>> = _items

    fun add(record: DownloadRecord) {
        _items.update { listOf(record) + it }
        persist()
    }

    fun updateStatus(id: Long, status: Int, progress: Int) {
        val current = _items.value.firstOrNull { it.id == id } ?: return
        if (current.status == status && current.progress == progress) return
        _items.update { list -> list.map { if (it.id == id) it.copy(status = status, progress = progress) else it } }
        persist()
    }

    fun remove(id: String) {
        _items.update { list -> list.filterNot { it.id.toString() == id } }
        persist()
    }

    fun clearFinished() {
        _items.update { list -> list.filter { it.status == DownloadRecord.STATUS_RUNNING } }
        persist()
    }

    private fun persist() {
        val snapshot = _items.value
        scope.launch { JsonStore.save(context, "downloads.json", snapshot) }
    }
}
