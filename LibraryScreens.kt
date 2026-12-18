package com.agon.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.agon.app.browser.UrlUtils
import com.agon.app.data.DownloadRecord
import com.agon.app.ui.components.EmptyState
import com.agon.app.ui.components.LetterAvatar
import com.agon.app.ui.components.SearchField
import com.agon.app.ui.components.dayLabel
import com.agon.app.ui.components.formatBytes
import com.agon.app.ui.components.timeLabel
import com.agon.app.viewmodel.BrowserViewModel
import kotlinx.coroutines.delay

private fun openInCurrentTab(vm: BrowserViewModel, nav: NavController, url: String) {
    vm.tabs.activeTab?.let { vm.tabs.loadUrl(it, url) }
    nav.popBackStack()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksScreen(vm: BrowserViewModel, nav: NavController) {
    val items by vm.bookmarks.items.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    val filtered = remember(items, query) {
        if (query.isBlank()) items
        else items.filter { it.title.contains(query, ignoreCase = true) || it.url.contains(query, ignoreCase = true) }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Bookmarks") },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            SearchField(query, { query = it }, "Search bookmarks")
            if (filtered.isEmpty()) {
                EmptyState(
                    Icons.Rounded.Bookmarks,
                    if (items.isEmpty()) "No bookmarks yet" else "No matches",
                    if (items.isEmpty()) "Tap the star in the address bar to save pages. Bookmarks also appear as home shortcuts."
                    else "Try a different search.",
                    Modifier.fillMaxSize(),
                )
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                    items(filtered, key = { it.id }) { bookmark ->
                        var menuOpen by remember { mutableStateOf(false) }
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { openInCurrentTab(vm, nav, bookmark.url) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LetterAvatar(UrlUtils.letterFor(bookmark.title, bookmark.url))
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(bookmark.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    UrlUtils.prettyHost(bookmark.url),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Box {
                                IconButton(onClick = { menuOpen = true }) { Icon(Icons.Rounded.MoreVert, "More options") }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Open in new tab") },
                                        leadingIcon = { Icon(Icons.Rounded.OpenInNew, null) },
                                        onClick = {
                                            menuOpen = false
                                            vm.tabs.newTab(false, url = bookmark.url)
                                            nav.popBackStack()
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Open in private tab") },
                                        leadingIcon = { Icon(Icons.Rounded.VisibilityOff, null) },
                                        onClick = {
                                            menuOpen = false
                                            vm.tabs.newTab(true, url = bookmark.url)
                                            nav.popBackStack()
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete") },
                                        leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                                        onClick = {
                                            menuOpen = false
                                            vm.bookmarks.remove(bookmark.id)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(vm: BrowserViewModel, nav: NavController) {
    val items by vm.history.items.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }
    val filtered = remember(items, query) {
        if (query.isBlank()) items
        else items.filter { it.title.contains(query, ignoreCase = true) || it.url.contains(query, ignoreCase = true) }
    }
    val grouped = remember(filtered) { filtered.groupBy { dayLabel(it.visitedAt) } }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("History") },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                },
                actions = {
                    IconButton(onClick = { confirmClear = true }, enabled = items.isNotEmpty()) {
                        Icon(Icons.Rounded.DeleteSweep, "Clear history")
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            SearchField(query, { query = it }, "Search history")
            if (filtered.isEmpty()) {
                EmptyState(
                    Icons.Rounded.History,
                    if (items.isEmpty()) "No history" else "No matches",
                    if (items.isEmpty()) "Pages you visit appear here. Private tabs are never recorded."
                    else "Try a different search.",
                    Modifier.fillMaxSize(),
                )
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                    grouped.forEach { (day, entries) ->
                        item(key = day) {
                            Text(
                                day,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                        items(entries, key = { it.id }) { entry ->
                            Row(
                                Modifier.fillMaxWidth()
                                    .clickable { openInCurrentTab(vm, nav, entry.url) }
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LetterAvatar(UrlUtils.letterFor(entry.title, entry.url))
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        entry.title.ifBlank { entry.url },
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "${UrlUtils.prettyHost(entry.url)} · ${timeLabel(entry.visitedAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = { vm.history.remove(entry.id) }) {
                                    Icon(Icons.Rounded.Delete, "Remove entry", Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear all history?") },
            text = { Text("This removes every recorded page. Bookmarks are kept.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.history.clear()
                    confirmClear = false
                    vm.toast("History cleared")
                }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(vm: BrowserViewModel, nav: NavController) {
    val items by vm.downloads.items.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        while (true) {
            vm.refreshAllDownloads()
            delay(1000)
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Downloads") },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                },
                actions = {
                    IconButton(
                        onClick = { vm.downloads.clearFinished() },
                        enabled = items.any { it.status != DownloadRecord.STATUS_RUNNING },
                    ) { Icon(Icons.Rounded.DeleteSweep, "Clear finished") }
                },
            )
        },
    ) { padding ->
        if (items.isEmpty()) {
            EmptyState(
                Icons.Rounded.FileDownload,
                "No downloads",
                "Files you download appear here and in your device's Downloads folder.",
                Modifier.fillMaxSize().padding(padding),
            )
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(vertical = 8.dp),
            ) {
                items(items, key = { it.id }) { record ->
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.InsertDriveFile,
                            null,
                            Modifier.size(30.dp),
                            tint = when (record.status) {
                                DownloadRecord.STATUS_DONE -> MaterialTheme.colorScheme.primary
                                DownloadRecord.STATUS_FAILED -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(record.fileName, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${formatBytes(record.sizeBytes)} · " + when (record.status) {
                                    DownloadRecord.STATUS_RUNNING -> "Downloading ${record.progress}%"
                                    DownloadRecord.STATUS_DONE -> "Completed"
                                    else -> "Failed or cancelled"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (record.status == DownloadRecord.STATUS_RUNNING) {
                                Spacer(Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { record.progress / 100f },
                                    modifier = Modifier.fillMaxWidth().height(3.dp),
                                )
                            }
                        }
                        when (record.status) {
                            DownloadRecord.STATUS_RUNNING -> {
                                IconButton(onClick = { vm.cancelDownload(record) }) {
                                    Icon(Icons.Rounded.Close, "Cancel download")
                                }
                            }
                            DownloadRecord.STATUS_DONE -> {
                                IconButton(onClick = { vm.openDownload(record) }) {
                                    Icon(Icons.Rounded.OpenInNew, "Open file")
                                }
                                IconButton(onClick = { vm.downloads.remove(record.id.toString()) }) {
                                    Icon(Icons.Rounded.Delete, "Remove from list", Modifier.size(20.dp))
                                }
                            }
                            else -> {
                                IconButton(onClick = { vm.downloads.remove(record.id.toString()) }) {
                                    Icon(Icons.Rounded.Delete, "Remove from list", Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
