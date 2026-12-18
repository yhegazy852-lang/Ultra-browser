package com.agon.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WebAsset
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.agon.app.browser.BrowserTab
import com.agon.app.browser.UrlUtils
import com.agon.app.ui.components.EmptyState
import com.agon.app.ui.theme.IncognitoBackground
import com.agon.app.ui.theme.IncognitoContainer
import com.agon.app.ui.theme.IncognitoPrimary
import com.agon.app.ui.theme.IncognitoSurface
import com.agon.app.viewmodel.BrowserViewModel

@Composable
fun TabSwitcherScreen(vm: BrowserViewModel) {
    var privateView by remember { mutableStateOf(vm.tabs.activeTab?.incognito ?: false) }
    val shown = vm.tabs.tabs.filter { it.incognito == privateView }
    val accent = if (privateView) IncognitoPrimary else MaterialTheme.colorScheme.primary
    Surface(
        Modifier.fillMaxSize(),
        color = if (privateView) IncognitoBackground else MaterialTheme.colorScheme.background,
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Tabs", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                IconButton(onClick = { vm.showTabSwitcher = false }) {
                    Icon(Icons.Rounded.Close, "Close tab switcher")
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SegmentChip("Regular", Icons.Rounded.Public, vm.tabs.tabs.count { !it.incognito }, !privateView, accent) { privateView = false }
                SegmentChip("Private", Icons.Rounded.VisibilityOff, vm.tabs.tabs.count { it.incognito }, privateView, accent) { privateView = true }
            }
            Spacer(Modifier.height(12.dp))
            if (shown.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    EmptyState(
                        icon = if (privateView) Icons.Rounded.VisibilityOff else Icons.Rounded.WebAsset,
                        title = if (privateView) "No private tabs" else "No tabs",
                        subtitle = if (privateView) "Private tabs never save history and clear browsing data when the last one closes."
                        else "Open a tab to start browsing.",
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(shown, key = { it.id }) { tab ->
                        TabCard(
                            tab = tab,
                            active = tab.id == vm.tabs.activeTabId,
                            privateView = privateView,
                            accent = accent,
                            onSelect = {
                                vm.tabs.selectTab(tab.id)
                                vm.showTabSwitcher = false
                            },
                            onClose = { vm.tabs.closeTab(tab.id) },
                        )
                    }
                }
            }
            Surface(
                color = if (privateView) IncognitoSurface else MaterialTheme.colorScheme.surfaceContainer,
                shadowElevation = 8.dp,
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { vm.tabs.closeAll(privateView) }, enabled = shown.isNotEmpty()) {
                        Icon(Icons.Rounded.DeleteSweep, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Close all")
                    }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = {
                            vm.tabs.newTab(privateView)
                            vm.showTabSwitcher = false
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = if (privateView) IncognitoBackground else MaterialTheme.colorScheme.onPrimary,
                        ),
                    ) {
                        Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (privateView) "New private tab" else "New tab")
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentChip(label: String, icon: ImageVector, count: Int, selected: Boolean, accent: Color, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text("$label · $count") },
        leadingIcon = { Icon(icon, null, Modifier.size(16.dp)) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = accent.copy(alpha = 0.18f),
            selectedLabelColor = accent,
            selectedLeadingIconColor = accent,
        ),
    )
}

@Composable
private fun TabCard(
    tab: BrowserTab,
    active: Boolean,
    privateView: Boolean,
    accent: Color,
    onSelect: () -> Unit,
    onClose: () -> Unit,
) {
    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(18.dp),
        color = if (privateView) IncognitoSurface else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(if (active) 2.dp else 1.dp, if (active) accent else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Box(
                Modifier.fillMaxWidth().height(150.dp)
                    .background(if (privateView) IncognitoContainer else MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                val snap = tab.snapshot
                if (snap != null) {
                    Image(snap.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        val fav = tab.favicon
                        if (fav != null) {
                            Image(fav.asImageBitmap(), null, Modifier.size(36.dp))
                        } else {
                            Text(
                                UrlUtils.letterFor(tab.title, tab.url),
                                style = MaterialTheme.typography.headlineMedium,
                                color = accent.copy(alpha = 0.6f),
                            )
                        }
                    }
                }
                if (tab.incognito) {
                    Surface(
                        Modifier.align(Alignment.TopStart).padding(8.dp),
                        shape = CircleShape,
                        color = IncognitoPrimary.copy(alpha = 0.35f),
                    ) {
                        Icon(Icons.Rounded.VisibilityOff, null, Modifier.padding(5.dp).size(12.dp), tint = Color.White)
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 12.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        tab.title.ifBlank { if (tab.isHome) "New tab" else UrlUtils.prettyHost(tab.url) },
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        if (tab.isHome) (if (tab.incognito) "Private" else "Home") else UrlUtils.prettyHost(tab.url),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Close, "Close tab", Modifier.size(16.dp))
                }
            }
        }
    }
}
