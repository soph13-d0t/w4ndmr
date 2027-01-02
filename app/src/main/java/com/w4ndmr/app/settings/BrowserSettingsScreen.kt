package com.w4ndmr.app.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.w4ndmr.app.ui.components.SectionCard
import com.w4ndmr.app.ui.components.SettingSwitch

@Composable
fun BrowserSettingsScreen(
    vm: SettingsViewModel,
    adBlockRules: Int,
    onBack: () -> Unit,
    onOpenSiteSettings: () -> Unit,
    onOpenFilterSources: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenUserScripts: () -> Unit
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    var showHomepage by remember { mutableStateOf(false) }

    SettingsPage("Browser", onBack) {
        SectionCard("Browser") {
            SearchEngineRow(
                current = settings.searchEngine,
                onSelect = vm::setSearchEngine
            )
            SettingRow(
                title = "Homepage",
                value = settings.homepage,
                icon = Icons.Default.Home,
                onClick = { showHomepage = true }
            )
            SettingSwitch(
                title = "Desktop mode by default",
                subtitle = "Request desktop sites",
                checked = settings.desktopMode,
                onCheckedChange = vm::setDesktopMode,
                icon = Icons.Default.DesktopWindows
            )
            SettingSwitch(
                title = "Swap tabs and bookmarks sides",
                subtitle = "Tabs drawer on the right, bookmarks on the left",
                checked = settings.swapDrawerSides,
                onCheckedChange = vm::setSwapDrawerSides,
                icon = Icons.Default.SwapHoriz
            )
            SettingSwitch(
                title = "Ad and tracker blocking",
                subtitle = "$adBlockRules filter rules from subscribed lists",
                checked = settings.adBlock,
                onCheckedChange = vm::setAdBlock,
                icon = Icons.Default.Block
            )
            SettingRow(
                title = "Filter lists",
                value = "Manage",
                icon = Icons.Default.FilterList,
                onClick = onOpenFilterSources
            )
            SettingRow(
                title = "Backup & restore",
                value = "Encrypted",
                icon = Icons.Default.Backup,
                onClick = onOpenBackup
            )
            SettingRow(
                title = "User scripts",
                value = "Manage",
                icon = Icons.Default.Code,
                onClick = onOpenUserScripts
            )
            SettingSwitch(
                title = "Capture audio/video",
                subtitle = "Detect HLS/DASH streams and media files on pages",
                checked = settings.captureMedia,
                onCheckedChange = vm::setCaptureMedia,
                icon = Icons.Default.Movie
            )
            SettingSwitch(
                title = "Open new tabs incognito",
                subtitle = "No history and no cache persistence",
                checked = settings.incognitoDefault,
                onCheckedChange = vm::setIncognitoDefault,
                icon = Icons.Default.VisibilityOff
            )
            SettingRow(
                title = "Site settings",
                value = "Per-site overrides",
                icon = Icons.Default.Tune,
                onClick = onOpenSiteSettings
            )
            SettingSwitch(
                title = "Block third-party cookies",
                subtitle = "Only the visited site may set cookies",
                checked = settings.blockThirdPartyCookies,
                onCheckedChange = vm::setBlockThirdPartyCookies,
                icon = Icons.Default.Block
            )
            SettingSwitch(
                title = "Dark mode in pages",
                subtitle = "Ask WebView to darken pages that have no dark theme",
                checked = settings.webViewDarkMode,
                onCheckedChange = vm::setWebViewDarkMode,
                icon = Icons.Default.DarkMode
            )
            SettingSwitch(
                title = "Force zoom on pages",
                subtitle = "Keep pages pinch-zoomable when they pin their viewport",
                checked = settings.forceZoom,
                onCheckedChange = vm::setForceZoom,
                icon = Icons.Default.ZoomIn
            )
            SettingSwitch(
                title = "Clear cache on exit",
                subtitle = "Drop the web cache when the app closes",
                checked = settings.clearCacheOnExit,
                onCheckedChange = vm::setClearCacheOnExit,
                icon = Icons.Default.DeleteSweep
            )
            SettingSwitch(
                title = "Clear history on exit",
                subtitle = "Drop browsing history when the app closes",
                checked = settings.clearHistoryOnExit,
                onCheckedChange = vm::setClearHistoryOnExit,
                icon = Icons.Default.DeleteSweep
            )
            SettingSwitch(
                title = "Clear cookies on exit",
                subtitle = "Drop persisted cookies when the app closes",
                checked = settings.clearCookiesOnExit,
                onCheckedChange = vm::setClearCookiesOnExit,
                icon = Icons.Default.DeleteSweep
            )
            SettingSwitch(
                title = "Clear site storage on exit",
                subtitle = "Drop local and session storage when the app closes",
                checked = settings.clearStorageOnExit,
                onCheckedChange = vm::setClearStorageOnExit,
                icon = Icons.Default.DeleteSweep
            )
        }
    }

    if (showHomepage) {
        TextInputDialog(
            title = "Homepage",
            initial = settings.homepage,
            onDismiss = { showHomepage = false },
            onConfirm = {
                vm.setHomepage(it)
                showHomepage = false
            }
        )
    }
}
