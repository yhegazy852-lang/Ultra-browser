package com.agon.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.agon.app.data.SearchEngine
import com.agon.app.ui.components.SectionHeader
import com.agon.app.ui.components.SettingClick
import com.agon.app.ui.components.SettingSwitch
import com.agon.app.viewmodel.BrowserViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: BrowserViewModel, nav: NavController) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    var zoomSlider by remember(settings.textZoom) { mutableStateOf(settings.textZoom.toFloat()) }
    var showClear by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SectionHeader("Appearance")
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(vertical = 6.dp)) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Palette, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(14.dp))
                        Text("Theme", style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("System" to 0, "Light" to 1, "Dark" to 2).forEach { (label, mode) ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { vm.updateSettings { it.copy(themeMode = mode) } },
                                label = { Text(label) },
                                leadingIcon = {
                                    Icon(
                                        when (mode) {
                                            1 -> Icons.Rounded.LightMode
                                            2 -> Icons.Rounded.DarkMode
                                            else -> Icons.Rounded.BrightnessAuto
                                        },
                                        null,
                                        Modifier.size(16.dp),
                                    )
                                },
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    SettingSwitch("Auto-darken web pages", "Applies a dark theme to sites while in dark mode", Icons.Rounded.DarkMode, settings.webDarkening) {
                        vm.updateSettings { s -> s.copy(webDarkening = it) }
                    }
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Text size", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text("${zoomSlider.toInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = zoomSlider,
                            onValueChange = { zoomSlider = it },
                            onValueChangeFinished = { vm.updateSettings { it.copy(textZoom = zoomSlider.toInt()) } },
                            valueRange = 70f..170f,
                        )
                    }
                }
            }

            SectionHeader("Search engine")
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(vertical = 6.dp)) {
                    SearchEngine.entries.forEach { engine ->
                        val selected = settings.searchEngineId == engine.id
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { vm.updateSettings { it.copy(searchEngineId = engine.id) } }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                if (selected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                                null,
                                Modifier.size(20.dp),
                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(engine.label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            SectionHeader("Privacy & security")
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    SettingClick("Privacy dashboard", "Protection level: ${settings.privacyLevel.label} · blocking · filter lists", Icons.Rounded.Security) {
                        nav.navigate("privacy")
                    }
                    SettingClick("Custom user agent", if (settings.customUaEnabled) "Enabled" else "Using browser default", Icons.Rounded.Code) {
                        nav.navigate("ua")
                    }
                    SettingSwitch("JavaScript", "Disabling maximizes privacy but breaks most sites", Icons.Rounded.DataObject, settings.javascriptEnabled) {
                        vm.updateSettings { s -> s.copy(javascriptEnabled = it) }
                    }
                    SettingSwitch("Safe Browsing", "Warns about known dangerous sites and downloads", Icons.Rounded.GppGood, settings.safeBrowsing) {
                        vm.updateSettings { s -> s.copy(safeBrowsing = it) }
                    }
                    SettingSwitch("Save browsing history", "Private tabs are never recorded", Icons.Rounded.History, settings.saveHistory) {
                        vm.updateSettings { s -> s.copy(saveHistory = it) }
                    }
                    SettingSwitch("Clear data on exit", "History, cookies and cache are wiped when you exit", Icons.Rounded.CleaningServices, settings.clearOnExit) {
                        vm.updateSettings { s -> s.copy(clearOnExit = it) }
                    }
                }
            }

            SectionHeader("Downloads")
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                SettingClick("Download manager", "Files are saved to the device Downloads folder", Icons.Rounded.FileDownload) {
                    nav.navigate("downloads")
                }
            }

            SectionHeader("Data")
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                SettingClick("Clear browsing data", "History, cookies, site data and cache", Icons.Rounded.DeleteSweep) {
                    showClear = true
                }
            }

            SectionHeader("About")
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Ultra Browser", style = MaterialTheme.typography.titleMedium)
                    Text("Version 1.0.0 · lightweight privacy browser", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Built on Android WebView with tracker blocking, anti-fingerprinting scripts and strict permission controls. No background services, no analytics, no ads.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showClear) {
        ClearDataDialog(
            onDismiss = { showClear = false },
            onClear = { h, c, cache ->
                vm.clearBrowsingData(h, c, cache)
                showClear = false
            },
        )
    }
}

@Composable
private fun ClearDataDialog(onDismiss: () -> Unit, onClear: (Boolean, Boolean, Boolean) -> Unit) {
    var clearHistory by remember { mutableStateOf(true) }
    var clearCookies by remember { mutableStateOf(true) }
    var clearCache by remember { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Clear browsing data") },
        text = {
            Column {
                Row(
                    Modifier.fillMaxWidth().clickable { clearHistory = !clearHistory },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = clearHistory, onCheckedChange = { clearHistory = it })
                    Text("Browsing history", style = MaterialTheme.typography.bodyMedium)
                }
                Row(
                    Modifier.fillMaxWidth().clickable { clearCookies = !clearCookies },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = clearCookies, onCheckedChange = { clearCookies = it })
                    Text("Cookies & site data", style = MaterialTheme.typography.bodyMedium)
                }
                Row(
                    Modifier.fillMaxWidth().clickable { clearCache = !clearCache },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = clearCache, onCheckedChange = { clearCache = it })
                    Text("Cache", style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Bookmarks, user agent profiles and filter lists are kept.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onClear(clearHistory, clearCookies, clearCache) },
                enabled = clearHistory || clearCookies || clearCache,
            ) { Text("Clear") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
