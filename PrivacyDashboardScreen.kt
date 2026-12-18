package com.agon.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FrontHand
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.agon.app.R
import com.agon.app.browser.UrlUtils
import com.agon.app.data.PrivacyLevel
import com.agon.app.ui.components.SectionHeader
import com.agon.app.ui.components.SettingSwitch
import com.agon.app.ui.components.StatCard
import com.agon.app.ui.components.dayLabel
import com.agon.app.ui.theme.UltraGlow
import com.agon.app.viewmodel.BrowserViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyDashboardScreen(vm: BrowserViewModel, nav: NavController) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val totals by vm.totals.collectAsStateWithLifecycle()
    val tab = vm.tabs.activeTab
    var showImport by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Privacy dashboard") },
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
            Box(Modifier.fillMaxWidth().height(130.dp).clip(RoundedCornerShape(22.dp))) {
                Image(painterResource(R.drawable.home_hero), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent))))
                Column(Modifier.align(Alignment.CenterStart).padding(18.dp)) {
                    Icon(Icons.Rounded.Security, null, Modifier.size(26.dp), tint = UltraGlow)
                    Spacer(Modifier.height(6.dp))
                    Text("Protection level", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.75f))
                    Text(settings.privacyLevel.label, style = MaterialTheme.typography.headlineSmall, color = Color.White)
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrivacyLevel.entries.forEach { level ->
                    val selected = settings.privacyLevel == level
                    Surface(
                        onClick = { vm.updateSettings { it.copy(privacyLevel = level, fingerprintShield = true) } },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                when (level) {
                                    PrivacyLevel.STANDARD -> Icons.Rounded.GppGood
                                    PrivacyLevel.STRICT -> Icons.Rounded.Security
                                    PrivacyLevel.MAXIMUM -> Icons.Rounded.VerifiedUser
                                },
                                null,
                                Modifier.size(20.dp),
                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                level.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
            Text(settings.privacyLevel.tagline, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("${vm.sessionTrackers}", "Blocked this session", Icons.Rounded.Block, Modifier.weight(1f))
                StatCard("${totals.trackers}", "Blocked all-time", Icons.Rounded.GppGood, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("${totals.pages}", "Pages shielded", Icons.Rounded.Fingerprint, Modifier.weight(1f))
                StatCard("${totals.upgrades}", "HTTPS upgrades", Icons.Rounded.ArrowUpward, Modifier.weight(1f))
            }

            SectionHeader("Protections")
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    SettingSwitch("Tracker & ad blocking", "Blocks known ad, tracker, fingerprinter and miner domains", Icons.Rounded.Block, settings.blockTrackers) {
                        vm.updateSettings { s -> s.copy(blockTrackers = it) }
                    }
                    SettingSwitch("Block third-party cookies", "Cross-site cookies are rejected in every tab", Icons.Rounded.Cookie, settings.blockThirdPartyCookies) {
                        vm.updateSettings { s -> s.copy(blockThirdPartyCookies = it) }
                    }
                    SettingSwitch("HTTPS-only mode", "Upgrades http:// links and blocks mixed content", Icons.Rounded.Lock, settings.httpsOnly) {
                        vm.updateSettings { s -> s.copy(httpsOnly = it) }
                    }
                    SettingSwitch("Do Not Track + GPC", "Sends DNT and Sec-GPC privacy signals with requests", Icons.Rounded.FrontHand, settings.doNotTrack) {
                        vm.updateSettings { s -> s.copy(doNotTrack = it) }
                    }
                    SettingSwitch("Anti-fingerprinting shield", "Canvas noise, WebGL standardization, hardware & sensor limits", Icons.Rounded.Fingerprint, settings.fingerprintShield) {
                        vm.updateSettings { s -> s.copy(fingerprintShield = it) }
                    }
                    SettingSwitch("Block camera & microphone", "Denied by default; ask per request when off", Icons.Rounded.CameraAlt, settings.blockMediaRequests) {
                        vm.updateSettings { s -> s.copy(blockMediaRequests = it) }
                    }
                    SettingSwitch("Block location", "Sites cannot read your location", Icons.Rounded.LocationOn, settings.blockLocationRequests) {
                        vm.updateSettings { s -> s.copy(blockLocationRequests = it) }
                    }
                }
            }

            if (tab != null && !tab.isHome) {
                SectionHeader("Current site")
                Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(UrlUtils.prettyHost(tab.url), style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (tab.httpsSecure) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                null,
                                Modifier.size(15.dp),
                                tint = if (tab.httpsSecure) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (tab.httpsSecure) "Encrypted connection" else "Not encrypted",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${tab.blockedCount} requests blocked on this page",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            SectionHeader("Filter lists")
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Built-in protection", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${vm.blocker.builtInCount} curated tracker, fingerprinter and cryptominer domains",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(8.dp))
                    SettingSwitch(
                        "Custom filter rules",
                        if (vm.filterInfo.updatedAt > 0) {
                            "${vm.filterInfo.domains.size + vm.filterInfo.thirdPartyOnly.size} rules · ${vm.filterInfo.sourceLabel} · ${dayLabel(vm.filterInfo.updatedAt)}"
                        } else "No custom rules imported yet",
                        Icons.Rounded.Tune,
                        settings.customFiltersEnabled,
                    ) { vm.updateSettings { s -> s.copy(customFiltersEnabled = it) } }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { vm.updateEasyList() }, enabled = !vm.filterBusy, modifier = Modifier.weight(1f)) {
                            if (vm.filterBusy) {
                                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.Refresh, null, Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text("EasyList")
                        }
                        OutlinedButton(onClick = { showImport = true }, enabled = !vm.filterBusy, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.FileUpload, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import")
                        }
                    }
                    if (vm.filterInfo.updatedAt > 0) {
                        TextButton(onClick = { vm.clearCustomFilters() }) { Text("Remove custom rules") }
                    }
                    Text(
                        "Supports EasyList-style ||domain^ rules, third-party options, @@ exceptions and hosts files. Cosmetic and regex rules are ignored.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.tertiaryContainer, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp)) {
                    Icon(Icons.Rounded.Info, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onTertiaryContainer)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Ultra reduces fingerprinting at the JavaScript layer. Android WebView still exposes some device and network signals — complete hardware fingerprint hiding is not possible without a custom browser engine.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
            }
            TextButton(onClick = { vm.resetStats() }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Reset statistics")
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showImport) {
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImport = false },
            title = { Text("Import filter rules") },
            text = {
                Column {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        placeholder = { Text("Paste EasyList-compatible rules or a hosts file…") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = {
                        vm.filterFilePicker?.invoke()
                        showImport = false
                    }) { Text("Load from a .txt file instead") }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.importFilters(text)
                    showImport = false
                }) { Text("Import") }
            },
            dismissButton = { TextButton(onClick = { showImport = false }) { Text("Cancel") } },
        )
    }
}
