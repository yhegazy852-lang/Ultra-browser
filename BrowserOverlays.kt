package com.agon.app.ui.screens

import android.app.Activity
import android.webkit.PermissionRequest
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavController
import com.agon.app.browser.JsKind
import com.agon.app.browser.UrlUtils
import com.agon.app.ui.components.QrCodeDialog
import com.agon.app.viewmodel.BrowserViewModel

private data class MenuAction(
    val icon: ImageVector,
    val label: String,
    val enabled: Boolean = true,
    val active: Boolean = false,
    val onClick: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuSheet(vm: BrowserViewModel, nav: NavController) {
    val context = LocalContext.current
    val tab = vm.tabs.activeTab
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = { vm.showMenu = false },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.fillMaxWidth().padding(bottom = 28.dp)) {
            Text(
                "Quick actions",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            val actions = listOf(
                MenuAction(Icons.Rounded.Add, "New tab") { vm.tabs.newTab(false); vm.showMenu = false },
                MenuAction(Icons.Rounded.VisibilityOff, "Private tab") { vm.tabs.newTab(true); vm.showMenu = false },
                MenuAction(Icons.Rounded.Bookmarks, "Bookmarks") { vm.showMenu = false; nav.navigate("bookmarks") },
                MenuAction(Icons.Rounded.History, "History") { vm.showMenu = false; nav.navigate("history") },
                MenuAction(Icons.Rounded.FileDownload, "Downloads") { vm.showMenu = false; nav.navigate("downloads") },
                MenuAction(Icons.Rounded.Share, "Share", enabled = tab != null && !tab.isHome) { vm.sharePage(context) },
                MenuAction(Icons.Rounded.FindInPage, "Find in page", enabled = tab?.webView != null) { vm.showMenu = false; vm.startFind() },
                MenuAction(Icons.Rounded.QrCode2, "QR code", enabled = tab != null && !tab.isHome) { vm.showMenu = false; vm.showQr = true },
                MenuAction(Icons.Rounded.DesktopWindows, "Desktop site", enabled = tab?.webView != null, active = tab?.desktopMode == true) { vm.toggleDesktopMode(); vm.showMenu = false },
                MenuAction(Icons.Rounded.Fullscreen, "Full screen") { vm.chromeHidden = true; vm.showMenu = false },
                MenuAction(Icons.Rounded.Security, "Privacy") { vm.showMenu = false; nav.navigate("privacy") },
                MenuAction(Icons.Rounded.Code, "User agent") { vm.showMenu = false; nav.navigate("ua") },
                MenuAction(Icons.Rounded.Settings, "Settings") { vm.showMenu = false; nav.navigate("settings") },
                MenuAction(Icons.AutoMirrored.Rounded.ExitToApp, "Exit") {
                    vm.showMenu = false
                    vm.onExit()
                    (context as? Activity)?.finish()
                },
            )
            actions.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
                    row.forEach { action ->
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = action.enabled) { action.onClick() }
                                .padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (action.active) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.size(46.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        action.icon,
                                        action.label,
                                        Modifier.size(21.dp),
                                        tint = when {
                                            !action.enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                                            action.active -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                }
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(
                                action.label,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = if (action.enabled) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                            )
                        }
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
fun BrowserDialogs(vm: BrowserViewModel) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    vm.jsDialog?.let { spec ->
        var promptText by remember(spec) { mutableStateOf(spec.defaultText) }
        AlertDialog(
            onDismissRequest = {
                spec.onDismiss()
                vm.jsDialog = null
            },
            title = { Text(UrlUtils.prettyHost(spec.origin), style = MaterialTheme.typography.titleSmall) },
            text = {
                Column {
                    Text(spec.message, style = MaterialTheme.typography.bodyMedium)
                    if (spec.kind == JsKind.PROMPT) {
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = promptText,
                            onValueChange = { promptText = it },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    spec.onConfirm(promptText)
                    vm.jsDialog = null
                }) { Text(if (spec.kind == JsKind.UNLOAD) "Leave" else "OK") }
            },
            dismissButton = if (spec.kind != JsKind.ALERT) {
                {
                    TextButton(onClick = {
                        spec.onDismiss()
                        vm.jsDialog = null
                    }) { Text("Cancel") }
                }
            } else null,
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        )
    }

    vm.permissionRequest?.let { request ->
        val names = request.resources.mapNotNull {
            when (it) {
                PermissionRequest.RESOURCE_VIDEO_CAPTURE -> "camera"
                PermissionRequest.RESOURCE_AUDIO_CAPTURE -> "microphone"
                else -> null
            }
        }.distinct().joinToString(" and ").ifBlank { "protected device features" }
        AlertDialog(
            onDismissRequest = { vm.resolveWebRequest(false) },
            icon = { Icon(Icons.Rounded.CameraAlt, null) },
            title = { Text("Allow access?") },
            text = { Text("${UrlUtils.prettyHost(request.origin.toString())} wants to use your $names.") },
            confirmButton = { TextButton(onClick = { vm.resolveWebRequest(true) }) { Text("Allow") } },
            dismissButton = { TextButton(onClick = { vm.resolveWebRequest(false) }) { Text("Block") } },
        )
    }

    vm.geoRequest?.let { (origin, _) ->
        AlertDialog(
            onDismissRequest = { vm.resolveGeo(false) },
            icon = { Icon(Icons.Rounded.LocationOn, null) },
            title = { Text("Share location?") },
            text = { Text("$origin wants to know your location. Ultra only shares it if you allow it.") },
            confirmButton = { TextButton(onClick = { vm.resolveGeo(true) }) { Text("Allow") } },
            dismissButton = { TextButton(onClick = { vm.resolveGeo(false) }) { Text("Block") } },
        )
    }

    vm.sslPrompt?.let { (_, url) ->
        AlertDialog(
            onDismissRequest = { vm.resolveSsl(false) },
            icon = { Icon(Icons.Rounded.Warning, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Connection not private") },
            text = {
                Text(
                    "The security certificate for ${UrlUtils.prettyHost(url)} is invalid. " +
                        "Attackers could be trying to steal your information.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { vm.resolveSsl(true) },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Proceed anyway") }
            },
            dismissButton = { TextButton(onClick = { vm.resolveSsl(false) }) { Text("Go back") } },
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        )
    }

    vm.linkMenu?.let { spec ->
        AlertDialog(
            onDismissRequest = { vm.linkMenu = null },
            title = { Text(if (spec.isLink) "Link" else "Image", style = MaterialTheme.typography.titleSmall) },
            text = {
                Column {
                    Text(
                        spec.url,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(8.dp))
                    if (spec.isLink) {
                        TextButton(onClick = {
                            vm.tabs.newTab(false, url = spec.url)
                            vm.linkMenu = null
                        }) { Text("Open in new tab") }
                        TextButton(onClick = {
                            vm.tabs.newTab(true, url = spec.url)
                            vm.linkMenu = null
                        }) { Text("Open in private tab") }
                    }
                    TextButton(onClick = {
                        clipboard.setText(AnnotatedString(spec.url))
                        vm.toast("Link copied")
                        vm.linkMenu = null
                    }) { Text("Copy link") }
                    TextButton(onClick = {
                        vm.shareLink(context, spec.url)
                        vm.linkMenu = null
                    }) { Text("Share link") }
                    TextButton(onClick = {
                        vm.startDownload(spec.url, vm.tabs.defaultUserAgent, null, null, 0L, spec.incognito)
                        vm.linkMenu = null
                    }) { Text("Download") }
                }
            },
            confirmButton = { TextButton(onClick = { vm.linkMenu = null }) { Text("Close") } },
        )
    }

    if (vm.showQr) {
        val url = vm.tabs.activeTab?.url ?: ""
        if (url.isNotEmpty() && url != "about:blank") {
            QrCodeDialog(
                url = url,
                onDismiss = { vm.showQr = false },
                onShare = { vm.sharePage(context) },
            )
        }
    }
}
