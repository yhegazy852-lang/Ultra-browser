package com.agon.app

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.webkit.WebChromeClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.agon.app.ui.screens.BookmarksScreen
import com.agon.app.ui.screens.BrowserScreen
import com.agon.app.ui.screens.DownloadsScreen
import com.agon.app.ui.screens.HistoryScreen
import com.agon.app.ui.screens.PrivacyDashboardScreen
import com.agon.app.ui.screens.SettingsScreen
import com.agon.app.ui.screens.UserAgentScreen
import com.agon.app.ui.theme.AgonAppTheme
import com.agon.app.viewmodel.BrowserViewModel

class MainActivity : ComponentActivity() {

    private val vm: BrowserViewModel by viewModels()
    private var downloadReceiver: BroadcastReceiver? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        var pendingPermissionCb: ((Map<String, Boolean>) -> Unit)? = null
        val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            pendingPermissionCb?.invoke(result)
            pendingPermissionCb = null
        }
        val fileChooserLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (vm.fileChooser != null) {
                vm.resolveFileChooser(WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data))
            }
        }
        val filterFileLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { vm.importFiltersFromUri(it) }
        }
        vm.systemPermissionRequester = { perms, cb ->
            pendingPermissionCb = cb
            permissionLauncher.launch(perms)
        }
        vm.filterFilePicker = { filterFileLauncher.launch(arrayOf("text/plain")) }

        downloadReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                val id = intent?.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) ?: -1L
                if (id >= 0) vm.refreshDownload(id)
            }
        }
        ContextCompat.registerReceiver(
            this,
            downloadReceiver,
            IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
            ContextCompat.RECEIVER_EXPORTED,
        )

        lifecycle.addObserver(LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> vm.onAppStart()
                Lifecycle.Event.ON_STOP -> vm.onAppStop()
                else -> Unit
            }
        })

        handleViewIntent(intent)

        setContent {
            UltraApp(vm) { intent -> fileChooserLauncher.launch(intent) }
        }
    }

    private fun handleViewIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.toString()?.let { vm.tabs.newTab(false, url = it) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleViewIntent(intent)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        vm.onTrim(level)
    }

    override fun onDestroy() {
        downloadReceiver?.let { runCatching { unregisterReceiver(it) } }
        downloadReceiver = null
        super.onDestroy()
    }
}

@Composable
fun UltraApp(vm: BrowserViewModel, launchFileChooser: (Intent) -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val dark = when (settings.themeMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    AgonAppTheme(darkTheme = dark) {
        val nav: NavHostController = rememberNavController()
        val snackbar = remember { SnackbarHostState() }
        LaunchedEffect(Unit) {
            vm.messages.collect { snackbar.showSnackbar(it, duration = SnackbarDuration.Short) }
        }
        LaunchedEffect(vm.fileChooser) {
            vm.fileChooser?.let { launchFileChooser(it.intent) }
        }
        Surface(color = MaterialTheme.colorScheme.background) {
            Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
                NavHost(
                    navController = nav,
                    startDestination = "browser",
                    modifier = Modifier.fillMaxSize().padding(padding),
                ) {
                    composable("browser") { BrowserScreen(vm, nav) }
                    composable("privacy") { PrivacyDashboardScreen(vm, nav) }
                    composable("ua") { UserAgentScreen(vm, nav) }
                    composable("settings") { SettingsScreen(vm, nav) }
                    composable("bookmarks") { BookmarksScreen(vm, nav) }
                    composable("history") { HistoryScreen(vm, nav) }
                    composable("downloads") { DownloadsScreen(vm, nav) }
                }
            }
        }
    }
}
