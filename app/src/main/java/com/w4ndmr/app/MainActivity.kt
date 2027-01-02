package com.w4ndmr.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.w4ndmr.app.browser.BrowserViewModel
import com.w4ndmr.app.browser.ExitCleanup
import com.w4ndmr.app.data.net.WebUrlPolicy
import com.w4ndmr.app.data.prefs.AppSettings
import com.w4ndmr.app.files.FilesViewModel
import com.w4ndmr.app.navigation.AppRoot
import com.w4ndmr.app.navigation.Routes
import com.w4ndmr.app.settings.SettingsViewModel
import com.w4ndmr.app.ui.downloads.DownloadsViewModel
import com.w4ndmr.app.ui.theme.W4ndmrTheme
import com.w4ndmr.app.util.VMFactory
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val container by lazy { (application as W4ndmrApp).container }

    private val browserVm: BrowserViewModel by viewModels {
        VMFactory { BrowserViewModel(application, container) }
    }
    private val downloadsVm: DownloadsViewModel by viewModels {
        VMFactory { DownloadsViewModel(application, container) }
    }
    private val filesVm: FilesViewModel by viewModels {
        VMFactory { FilesViewModel(application, container) }
    }
    private val settingsVm: SettingsViewModel by viewModels {
        VMFactory { SettingsViewModel(container.settings) }
    }

    private var latestSettings = AppSettings()

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private val initialRoute: String by lazy {
        if (intent?.getStringExtra(EXTRA_ROUTE) == ROUTE_DOWNLOADS) Routes.DOWNLOADS else Routes.BROWSER
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        requestNotificationPermission()

        setContent {
            val settings by container.settings.settings
                .collectAsStateWithLifecycle(initialValue = AppSettings())
            SideEffect { latestSettings = settings }
            W4ndmrTheme(settings.theme, settings.accentColor) {
                AppRoot(
                    container = container,
                    browserVm = browserVm,
                    downloadsVm = downloadsVm,
                    filesVm = filesVm,
                    settingsVm = settingsVm,
                    settings = settings,
                    startRoute = initialRoute
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val data = intent?.data?.toString() ?: return
        if (WebUrlPolicy.isHttpUrl(data)) {
            browserVm.openExternalUrl(data)
        }
        intent?.setData(null)
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            val targets = ExitCleanup.targets(latestSettings)
            if (targets.isNotEmpty()) {
                browserVm.clearBrowsingData(targets)
                if (ExitCleanup.Target.HISTORY in targets) {
                    val app = application as W4ndmrApp
                    app.appScope.launch { container.library.clearHistory(null) }
                }
            }
        }
        super.onDestroy()
    }

    companion object {
        const val EXTRA_ROUTE = "route"
        const val ROUTE_DOWNLOADS = "downloads"
    }
}
