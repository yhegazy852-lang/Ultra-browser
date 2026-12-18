package com.agon.app.ui.screens

import android.app.Activity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WebAsset
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.agon.app.R
import com.agon.app.browser.BrowserTab
import com.agon.app.browser.UrlUtils
import com.agon.app.data.Bookmark
import com.agon.app.data.HistoryEntry
import com.agon.app.data.SearchEngine
import com.agon.app.data.Suggestion
import com.agon.app.ui.theme.IncognitoBackground
import com.agon.app.ui.theme.IncognitoContainer
import com.agon.app.ui.theme.IncognitoOnSurface
import com.agon.app.ui.theme.IncognitoPrimary
import com.agon.app.ui.theme.IncognitoSurface
import com.agon.app.viewmodel.BrowserViewModel

@Composable
fun BrowserScreen(vm: BrowserViewModel, nav: NavController) {
    val tab = vm.tabs.activeTab ?: return
    val settings by vm.settings.collectAsStateWithLifecycle()
    val bookmarkList by vm.bookmarks.items.collectAsStateWithLifecycle()
    val historyList by vm.history.items.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current
    val incognito = tab.incognito
    val accent = if (incognito) IncognitoPrimary else MaterialTheme.colorScheme.primary
    val barColor = if (incognito) IncognitoSurface else MaterialTheme.colorScheme.surface
    val pageBg = if (incognito) IncognitoBackground else MaterialTheme.colorScheme.background

    var editing by remember { mutableStateOf(false) }
    var addressText by remember { mutableStateOf(TextFieldValue("")) }

    LaunchedEffect(tab.id, tab.url) {
        if (!editing) addressText = TextFieldValue(tab.url)
    }

    val suggestions = remember(addressText.text, editing, historyList, bookmarkList, settings.searchEngineId) {
        if (!editing || addressText.text.isBlank()) emptyList()
        else buildSuggestions(addressText.text.trim(), historyList, bookmarkList, SearchEngine.byId(settings.searchEngineId))
    }

    val canConsumeBack = vm.customView != null || vm.showTabSwitcher || vm.showMenu || vm.showFind ||
        editing || vm.chromeHidden || tab.canGoBack || !tab.isHome
    BackHandler(enabled = canConsumeBack) {
        when {
            vm.customView != null -> vm.exitCustomView()
            vm.showTabSwitcher -> vm.showTabSwitcher = false
            vm.showMenu -> vm.showMenu = false
            vm.showFind -> vm.closeFind()
            editing -> {
                editing = false
                focusManager.clearFocus()
            }
            vm.chromeHidden -> vm.chromeHidden = false
            tab.canGoBack -> vm.tabs.goBack(tab)
            !tab.isHome -> vm.tabs.goHome(tab)
        }
    }

    Box(Modifier.fillMaxSize().background(pageBg)) {
        Column(Modifier.fillMaxSize().imePadding()) {
            AnimatedVisibility(visible = !vm.chromeHidden) {
                AddressBar(
                    tab = tab,
                    incognito = incognito,
                    accent = accent,
                    barColor = barColor,
                    addressText = addressText,
                    onTextChange = { addressText = it },
                    onFocus = { focused ->
                        editing = focused
                        if (focused) {
                            addressText = addressText.copy(selection = TextRange(0, addressText.text.length))
                        } else {
                            addressText = TextFieldValue(tab.url)
                        }
                    },
                    onSubmit = {
                        editing = false
                        focusManager.clearFocus()
                        vm.tabs.loadUrl(tab, addressText.text)
                    },
                    onReloadStop = { if (tab.isLoading) vm.tabs.stop(tab) else vm.tabs.reload(tab) },
                    onBookmark = { vm.toggleBookmark(tab.url, tab.title) },
                    bookmarked = bookmarkList.any { it.url == tab.url },
                    onShield = { nav.navigate("privacy") },
                )
            }
            if (tab.isLoading) {
                LinearProgressIndicator(
                    progress = { tab.progress / 100f },
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                    color = accent,
                    trackColor = Color.Transparent,
                )
            } else {
                Spacer(Modifier.height(2.dp))
            }
            Box(Modifier.weight(1f)) {
                WebViewHost(tab)
                if (tab.isHome) {
                    HomeContent(vm, incognito, accent, bookmarkList, nav) { input -> vm.tabs.loadUrl(tab, input) }
                }
                val error = tab.errorText
                if (error != null && !tab.isHome) {
                    ErrorOverlay(error, accent, onRetry = { vm.tabs.reload(tab) }, onHome = { vm.tabs.goHome(tab) })
                }
                if (editing && suggestions.isNotEmpty()) {
                    SuggestionsOverlay(suggestions, incognito) { suggestion ->
                        editing = false
                        focusManager.clearFocus()
                        when (suggestion) {
                            is Suggestion.Search -> vm.tabs.loadUrl(tab, suggestion.query)
                            is Suggestion.Open -> vm.tabs.loadUrl(tab, suggestion.url)
                        }
                    }
                }
                if (vm.chromeHidden) {
                    Surface(
                        onClick = { vm.chromeHidden = false },
                        modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                        shape = CircleShape,
                        color = barColor.copy(alpha = 0.9f),
                        shadowElevation = 4.dp,
                    ) {
                        Icon(Icons.Rounded.ExpandLess, "Show controls", Modifier.padding(10.dp), tint = accent)
                    }
                }
                vm.customView?.let { view -> FullscreenVideo(view) { vm.exitCustomView() } }
            }
            if (vm.showFind) FindBar(vm, accent)
            AnimatedVisibility(visible = !vm.chromeHidden) {
                BottomToolbar(vm, tab, incognito, accent, barColor)
            }
        }
        AnimatedVisibility(
            visible = vm.showTabSwitcher,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        ) {
            TabSwitcherScreen(vm)
        }
    }
    if (vm.showMenu) MenuSheet(vm, nav)
    BrowserDialogs(vm)
}

@Composable
private fun AddressBar(
    tab: BrowserTab,
    incognito: Boolean,
    accent: Color,
    barColor: Color,
    addressText: TextFieldValue,
    onTextChange: (TextFieldValue) -> Unit,
    onFocus: (Boolean) -> Unit,
    onSubmit: () -> Unit,
    onReloadStop: () -> Unit,
    onBookmark: () -> Unit,
    bookmarked: Boolean,
    onShield: () -> Unit,
) {
    Surface(color = barColor) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = if (incognito) IncognitoContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.weight(1f).height(50.dp),
            ) {
                Row(
                    Modifier.fillMaxSize().padding(start = 4.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onShield, modifier = Modifier.size(38.dp)) {
                        Icon(
                            imageVector = when {
                                tab.isHome -> Icons.Rounded.Search
                                tab.httpsSecure -> Icons.Rounded.Lock
                                else -> Icons.Rounded.LockOpen
                            },
                            contentDescription = "Site security and privacy",
                            modifier = Modifier.size(17.dp),
                            tint = if (tab.httpsSecure) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    BasicTextField(
                        value = addressText,
                        onValueChange = onTextChange,
                        modifier = Modifier.weight(1f).onFocusChanged { onFocus(it.isFocused) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = if (incognito) IncognitoOnSurface else MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(accent),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { onSubmit() }),
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (addressText.text.isEmpty()) {
                                    Text(
                                        "Search or enter address",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                                inner()
                            }
                        },
                    )
                    if (tab.blockedCount > 0) {
                        Surface(onClick = onShield, shape = RoundedCornerShape(12.dp), color = accent.copy(alpha = 0.15f)) {
                            Row(
                                Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Security, null, Modifier.size(12.dp), tint = accent)
                                Spacer(Modifier.width(3.dp))
                                Text("${tab.blockedCount}", style = MaterialTheme.typography.labelSmall, color = accent)
                            }
                        }
                    }
                    IconButton(onClick = onReloadStop, modifier = Modifier.size(38.dp)) {
                        Icon(
                            if (tab.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                            if (tab.isLoading) "Stop loading" else "Reload",
                            Modifier.size(19.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            IconButton(onClick = onBookmark, enabled = !tab.isHome) {
                Icon(
                    if (bookmarked) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    "Bookmark page",
                    tint = if (bookmarked) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun WebViewHost(tab: BrowserTab) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            FrameLayout(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            }
        },
        update = { frame ->
            val wv = tab.webView
            if (frame.getChildAt(0) !== wv) {
                frame.removeAllViews()
                if (wv != null) {
                    (wv.parent as? ViewGroup)?.removeView(wv)
                    frame.addView(wv, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                }
            }
        },
        onRelease = { it.removeAllViews() },
    )
}

@Composable
private fun HomeContent(
    vm: BrowserViewModel,
    incognito: Boolean,
    accent: Color,
    bookmarks: List<Bookmark>,
    nav: NavController,
    onNavigate: (String) -> Unit,
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf(TextFieldValue("")) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(28.dp))
        Box(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(24.dp))) {
            Image(painterResource(R.drawable.home_hero), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(
                Modifier.fillMaxSize().background(
                    Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)),
                ),
            )
            Column(Modifier.align(Alignment.BottomStart).padding(18.dp)) {
                Text("Ultra", style = MaterialTheme.typography.headlineMedium, color = Color.White, fontWeight = FontWeight.Bold)
                Text(
                    if (incognito) "Private tab — nothing is saved" else "Fast. Private. Yours.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.8f),
                )
            }
            if (incognito) {
                Surface(
                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = IncognitoPrimary.copy(alpha = 0.3f),
                ) {
                    Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.VisibilityOff, null, Modifier.size(13.dp), tint = Color.White)
                        Spacer(Modifier.width(4.dp))
                        Text("Private", style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = if (incognito) IncognitoContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth().height(54.dp),
        ) {
            Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Search, null, Modifier.size(20.dp), tint = accent)
                Spacer(Modifier.width(10.dp))
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = if (incognito) IncognitoOnSurface else MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            if (query.text.isNotBlank()) {
                                onNavigate(query.text)
                                query = TextFieldValue("")
                            }
                        },
                    ),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (query.text.isEmpty()) {
                                Text(
                                    "Search ${SearchEngine.byId(settings.searchEngineId).label} or type a URL",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            inner()
                        }
                    },
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        val shortcuts = bookmarks.take(8)
        if (shortcuts.isEmpty()) {
            Text("Quick links", style = MaterialTheme.typography.titleSmall, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            val defaults = listOf(
                "Wikipedia" to "https://www.wikipedia.org",
                "DuckDuckGo" to "https://duckduckgo.com",
                "GitHub" to "https://github.com",
                "Archive" to "https://archive.org",
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                defaults.forEach { (name, url) ->
                    ShortcutTile(name, url, accent, Modifier.weight(1f), onNavigate)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Tap the star in the address bar to pin your own shortcuts here.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Shortcuts", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                TextButton(onClick = { nav.navigate("bookmarks") }) { Text("All bookmarks") }
            }
            shortcuts.chunked(4).forEach { row ->
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    row.forEach { bookmark ->
                        ShortcutTile(bookmark.title, bookmark.url, accent, Modifier.weight(1f), onNavigate)
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Surface(
            onClick = { nav.navigate("privacy") },
            shape = RoundedCornerShape(20.dp),
            color = if (incognito) IncognitoSurface else MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Security, null, Modifier.size(18.dp), tint = accent)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Protection: ${settings.privacyLevel.label}",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(Icons.Rounded.ChevronRight, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth()) {
                    HomeStat("${vm.sessionTrackers}", "Blocked", Modifier.weight(1f), accent)
                    HomeStat("${vm.sessionPages}", "Shielded", Modifier.weight(1f), accent)
                    HomeStat("${vm.sessionUpgrades}", "HTTPS+", Modifier.weight(1f), accent)
                }
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun ShortcutTile(name: String, url: String, accent: Color, modifier: Modifier, onNavigate: (String) -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).clickable { onNavigate(url) }.padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(shape = RoundedCornerShape(14.dp), color = accent.copy(alpha = 0.12f), modifier = Modifier.size(46.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Text(UrlUtils.letterFor(name, url), style = MaterialTheme.typography.titleMedium, color = accent)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(name, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun HomeStat(value: String, label: String, modifier: Modifier, accent: Color) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun buildSuggestions(
    query: String,
    history: List<HistoryEntry>,
    bookmarks: List<Bookmark>,
    engine: SearchEngine,
): List<Suggestion> {
    val q = query.lowercase()
    val out = mutableListOf<Suggestion>()
    if (UrlUtils.isProbablyUrl(query)) {
        val url = if (query.lowercase().startsWith("http")) query else "https://$query"
        out.add(Suggestion.Open(url, "Open directly", false))
    }
    out.add(Suggestion.Search(query, engine.label))
    bookmarks.filter { it.title.lowercase().contains(q) || it.url.lowercase().contains(q) }
        .take(3)
        .forEach { out.add(Suggestion.Open(it.url, it.title, true)) }
    history.filter { it.title.lowercase().contains(q) || it.url.lowercase().contains(q) }
        .filter { h -> out.none { it is Suggestion.Open && it.url == h.url } }
        .take(5)
        .forEach { out.add(Suggestion.Open(it.url, it.title.ifBlank { it.url }, false)) }
    return out.take(8)
}

@Composable
private fun SuggestionsOverlay(suggestions: List<Suggestion>, incognito: Boolean, onClick: (Suggestion) -> Unit) {
    Surface(
        Modifier.fillMaxSize(),
        color = if (incognito) IncognitoBackground else MaterialTheme.colorScheme.background,
    ) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            suggestions.forEach { suggestion ->
                Row(
                    Modifier.fillMaxWidth().clickable { onClick(suggestion) }.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val icon = when (suggestion) {
                        is Suggestion.Search -> Icons.Rounded.Search
                        is Suggestion.Open -> if (suggestion.bookmarked) Icons.Rounded.Star else Icons.Rounded.History
                    }
                    Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        when (suggestion) {
                            is Suggestion.Search -> {
                                Text(suggestion.query, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Search with ${suggestion.engineLabel}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            is Suggestion.Open -> {
                                Text(suggestion.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(UrlUtils.prettyHost(suggestion.url), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorOverlay(message: String, accent: Color, onRetry: () -> Unit, onHome: () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Rounded.CloudOff, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            Text("Page couldn't load", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onHome) { Text("Home") }
                Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = accent)) { Text("Retry") }
            }
        }
    }
}

@Composable
private fun FindBar(vm: BrowserViewModel, accent: Color) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = vm.findQuery,
                onValueChange = { vm.updateFind(it) },
                modifier = Modifier.weight(1f),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(accent),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (vm.findQuery.isEmpty()) {
                            Text("Find in page", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        inner()
                    }
                },
            )
            Text(
                "${if (vm.findCount > 0) vm.findIndex + 1 else 0}/${vm.findCount}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            IconButton(onClick = { vm.findNext(false) }, enabled = vm.findCount > 0) {
                Icon(Icons.Rounded.KeyboardArrowUp, "Previous match")
            }
            IconButton(onClick = { vm.findNext(true) }, enabled = vm.findCount > 0) {
                Icon(Icons.Rounded.KeyboardArrowDown, "Next match")
            }
            IconButton(onClick = { vm.closeFind() }) { Icon(Icons.Rounded.Close, "Close find bar") }
        }
    }
}

@Composable
private fun BottomToolbar(vm: BrowserViewModel, tab: BrowserTab, incognito: Boolean, accent: Color, barColor: Color) {
    Surface(color = barColor, shadowElevation = 8.dp) {
        Row(
            Modifier.fillMaxWidth().height(54.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { vm.tabs.goBack(tab) }, enabled = tab.canGoBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
            }
            IconButton(onClick = { vm.tabs.goForward(tab) }, enabled = tab.canGoForward) {
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, "Forward")
            }
            IconButton(onClick = { vm.tabs.goHome(tab) }) {
                Icon(Icons.Rounded.Home, "Home")
            }
            IconButton(onClick = {
                vm.tabs.captureActiveSnapshot()
                vm.showTabSwitcher = true
            }) {
                BadgedBox(
                    badge = {
                        Badge(
                            containerColor = accent,
                            contentColor = if (incognito) IncognitoBackground else MaterialTheme.colorScheme.onPrimary,
                        ) { Text("${vm.tabs.tabs.size}") }
                    },
                ) {
                    Icon(Icons.Rounded.WebAsset, "Tabs")
                }
            }
            IconButton(onClick = { vm.showMenu = true }) {
                Icon(Icons.Rounded.MoreVert, "Menu")
            }
        }
    }
}

@Composable
private fun FullscreenVideo(view: View, onExit: () -> Unit) {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val activity = context as? Activity
        val controller = activity?.window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx -> FrameLayout(ctx) },
            modifier = Modifier.fillMaxSize(),
            update = { frame ->
                frame.removeAllViews()
                ;(view.parent as? ViewGroup)?.removeView(view)
                frame.addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            },
            onRelease = { it.removeAllViews() },
        )
        Surface(
            onClick = onExit,
            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.5f),
        ) {
            Icon(Icons.Rounded.FullscreenExit, "Exit full screen", Modifier.padding(10.dp), tint = Color.White)
        }
    }
}
