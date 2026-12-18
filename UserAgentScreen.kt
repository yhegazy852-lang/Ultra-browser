package com.agon.app.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.agon.app.data.UaProfile
import com.agon.app.data.UaRepository
import com.agon.app.ui.components.SectionHeader
import com.agon.app.ui.components.SettingSwitch
import com.agon.app.viewmodel.BrowserViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserAgentScreen(vm: BrowserViewModel, nav: NavController) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val profiles by vm.uaProfiles.items.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val defaultUa = vm.tabs.defaultUserAgent
    val sessionUa = vm.tabs.sessionUserAgent
    val activeProfile = if (settings.customUaEnabled) {
        profiles.firstOrNull { it.id == settings.activeUaProfileId } ?: profiles.firstOrNull { it.isDefault }
    } else null
    val activeUa = sessionUa ?: activeProfile?.userAgent ?: defaultUa
    val sourceLabel = when {
        sessionUa != null -> "Session override"
        activeProfile != null -> "Profile: ${activeProfile.name}"
        else -> "Browser default"
    }
    var editorOpen by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<UaProfile?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Custom User Agent") },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                editingProfile = null
                editorOpen = true
            }) { Icon(Icons.Rounded.Add, "Add profile") }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Active user agent", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)) {
                            Text(
                                sourceLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        activeUa,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row {
                        TextButton(onClick = {
                            clipboard.setText(AnnotatedString(activeUa))
                            vm.toast("User agent copied")
                        }) {
                            Icon(Icons.Rounded.ContentCopy, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy")
                        }
                        if (sessionUa != null) {
                            TextButton(onClick = { vm.clearSessionUa() }) { Text("Clear session override") }
                        }
                    }
                }
            }

            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                SettingSwitch("Enable custom user agent", "Applies the selected profile to every tab", Icons.Rounded.Code, settings.customUaEnabled) {
                    vm.updateSettings { s -> s.copy(customUaEnabled = it) }
                }
            }

            SectionHeader("Profiles (${profiles.size})")
            profiles.forEach { profile ->
                val isActive = settings.customUaEnabled &&
                    (settings.activeUaProfileId == profile.id || (settings.activeUaProfileId == null && profile.isDefault))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = if (isActive) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(profile.name, style = MaterialTheme.typography.titleSmall)
                                if (profile.isDefault) {
                                    Text("Default profile", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            IconButton(onClick = { vm.uaProfiles.setDefault(profile.id) }) {
                                Icon(
                                    if (profile.isDefault) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    "Set as default",
                                    Modifier.size(20.dp),
                                    tint = if (profile.isDefault) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = {
                                editingProfile = profile
                                editorOpen = true
                            }) { Icon(Icons.Rounded.Edit, "Edit profile", Modifier.size(20.dp)) }
                            IconButton(onClick = {
                                vm.uaProfiles.delete(profile.id)
                                if (settings.activeUaProfileId == profile.id) {
                                    vm.updateSettings { it.copy(activeUaProfileId = null) }
                                }
                                vm.toast("Profile deleted")
                            }) { Icon(Icons.Rounded.Delete, "Delete profile", Modifier.size(20.dp)) }
                        }
                        Text(
                            profile.userAgent,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    vm.updateSettings { it.copy(customUaEnabled = true, activeUaProfileId = profile.id) }
                                    vm.toast("Profile applied to all tabs")
                                },
                                modifier = Modifier.weight(1f),
                                enabled = !isActive,
                            ) { Text(if (isActive) "Active" else "Use profile") }
                            OutlinedButton(onClick = { vm.applySessionUa(profile.userAgent) }, modifier = Modifier.weight(1f)) {
                                Text("This session")
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    vm.clearSessionUa()
                    vm.updateSettings { it.copy(customUaEnabled = false, activeUaProfileId = null) }
                    vm.toast("Reset to browser default")
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.RestartAlt, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Reset to browser default")
            }

            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.tertiaryContainer, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp)) {
                    Icon(Icons.Rounded.Info, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onTertiaryContainer)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Changes apply to new page loads and persist across navigation and reloads. Reload the current page to apply immediately.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
            }
            TextButton(
                onClick = {
                    vm.tabs.activeTab?.let { vm.tabs.reload(it) }
                    vm.toast("Reloading current page")
                },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) { Text("Reload current page") }
            Spacer(Modifier.height(80.dp))
        }
    }

    if (editorOpen) {
        UaEditorDialog(
            initial = editingProfile,
            onDismiss = { editorOpen = false },
            onSave = { name, ua ->
                val target = editingProfile
                if (target == null) vm.uaProfiles.add(name, ua) else vm.uaProfiles.update(target.copy(name = name, userAgent = ua))
                editorOpen = false
                vm.toast("Profile saved")
            },
        )
    }
}

@Composable
private fun UaEditorDialog(initial: UaProfile?, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var ua by remember(initial) { mutableStateOf(initial?.userAgent ?: "") }
    val presets = listOf(
        "Chrome · Windows" to UaRepository.DESKTOP_CHROME,
        "Firefox · Windows" to UaRepository.DESKTOP_FIREFOX,
        "Safari · iPhone" to UaRepository.IPHONE_SAFARI,
        "Edge · Windows" to UaRepository.DESKTOP_EDGE,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New profile" else "Edit profile") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Profile name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = ua,
                    onValueChange = { ua = it },
                    label = { Text("User agent string") },
                    minLines = 3,
                    maxLines = 5,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Text("Presets", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(6.dp))
                presets.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { (label, value) ->
                            AssistChip(
                                onClick = {
                                    name = label
                                    ua = value
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name.ifBlank { "Custom profile" }, ua.trim()) },
                enabled = ua.isNotBlank(),
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
