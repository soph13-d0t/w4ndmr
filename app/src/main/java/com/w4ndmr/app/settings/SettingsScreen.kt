package com.w4ndmr.app.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoDelete
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.w4ndmr.app.BuildConfig
import com.w4ndmr.app.data.prefs.SearchEngine
import com.w4ndmr.app.data.prefs.ThemeMode
import com.w4ndmr.app.ui.theme.Accents
import com.w4ndmr.app.ui.components.W4ndmrDivider
import com.w4ndmr.app.ui.components.W4ndmrTopBar
import com.w4ndmr.app.ui.components.SectionCard
import com.w4ndmr.app.ui.components.SettingIcon
import com.w4ndmr.app.ui.components.SettingSlider
import com.w4ndmr.app.ui.components.SettingSwitch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    vm: SettingsViewModel,
    adBlockRules: Int,
    onBack: () -> Unit,
    onOpenSiteSettings: () -> Unit = {},
    onOpenFilterSources: () -> Unit = {},
    onOpenBackup: () -> Unit = {},
    onOpenUserScripts: () -> Unit = {}
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    var showHomepage by remember { mutableStateOf(false) }
    var showSubdir by remember { mutableStateOf(false) }
    var showTimeout by remember { mutableStateOf(false) }
    var showRetention by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            W4ndmrTopBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            SectionCard("Download") {
                SettingSlider(
                    title = "Concurrent downloads",
                    valueLabel = "${settings.maxConcurrent}",
                    value = settings.maxConcurrent.toFloat(),
                    valueRange = 1f..8f,
                    steps = 6,
                    onValueChange = { vm.setMaxConcurrent(it.toInt()) },
                    icon = Icons.Default.Download
                )
                SettingSlider(
                    title = "Segments per download",
                    valueLabel = "${settings.segments}",
                    value = settings.segments.toFloat(),
                    valueRange = 1f..16f,
                    steps = 14,
                    onValueChange = { vm.setSegments(it.toInt()) },
                    icon = Icons.Default.Layers
                )
                SettingSlider(
                    title = "Retries per download",
                    valueLabel = if (settings.maxRetries == 0) "None" else "${settings.maxRetries}",
                    value = settings.maxRetries.toFloat(),
                    valueRange = 0f..10f,
                    steps = 9,
                    onValueChange = { vm.setMaxRetries(it.toInt()) },
                    icon = Icons.Default.Refresh
                )
                SettingSlider(
                    title = "Speed limit",
                    valueLabel = if (settings.speedLimitKbps == 0) "Unlimited" else "${settings.speedLimitKbps} KB/s",
                    value = settings.speedLimitKbps.toFloat(),
                    valueRange = 0f..10240f,
                    steps = 19,
                    onValueChange = { vm.setSpeedLimit(it.toInt()) },
                    icon = Icons.Default.Speed
                )
                SettingSwitch(
                    title = "Wi-Fi only",
                    subtitle = "Only start downloads on unmetered networks",
                    checked = settings.wifiOnly,
                    onCheckedChange = vm::setWifiOnly,
                    icon = Icons.Default.Wifi
                )
                SettingSlider(
                    title = "Pause on low battery",
                    valueLabel = if (settings.batteryPauseBelowPercent == 0) {
                        "Off"
                    } else {
                        "\u2264 ${settings.batteryPauseBelowPercent}%"
                    },
                    value = settings.batteryPauseBelowPercent.toFloat(),
                    valueRange = 0f..50f,
                    steps = 9,
                    onValueChange = { vm.setBatteryPauseBelowPercent(it.toInt()) },
                    icon = Icons.Default.BatterySaver
                )
                SettingSwitch(
                    title = "Keep device awake",
                    subtitle = "Hold a partial wake lock while downloads run",
                    checked = settings.acquireWakeLock,
                    onCheckedChange = vm::setAcquireWakeLock,
                    icon = Icons.Default.Lock
                )
                SettingSwitch(
                    title = "Keep Wi-Fi awake",
                    subtitle = "Hold a high-performance Wi-Fi lock while downloads run",
                    checked = settings.keepWifiLock,
                    onCheckedChange = vm::setKeepWifiLock,
                    icon = Icons.Default.WifiTethering
                )
                SettingRow(
                    title = "Connection timeout",
                    value = "${settings.connectionTimeoutSeconds}s",
                    icon = Icons.Default.Timer,
                    onClick = { showTimeout = true }
                )
                SettingSwitch(
                    title = "Remove finished from list",
                    subtitle = "Keep the file, drop the list row once it completes",
                    checked = settings.removeFinishedFromList,
                    onCheckedChange = vm::setRemoveFinishedFromList,
                    icon = Icons.Default.AutoDelete
                )
                SettingRow(
                    title = "Remove links after",
                    value = if (settings.removeLinksAfterDays == 0) {
                        "Never"
                    } else {
                        "${settings.removeLinksAfterDays} days"
                    },
                    icon = Icons.Default.DeleteSweep,
                    onClick = { showRetention = true }
                )
                SettingRow(
                    title = "Default folder",
                    value = settings.downloadSubdir.ifBlank { "w4ndmr (default)" },
                    icon = Icons.Default.Folder,
                    onClick = { showSubdir = true }
                )
            }

            SectionCard("Notifications") {
                SettingSwitch(
                    title = "Notifications",
                    subtitle = "Show progress notifications",
                    checked = settings.notifications,
                    onCheckedChange = vm::setNotifications,
                    icon = Icons.Default.Notifications
                )
                SettingSwitch(
                    title = "Quiet while screen is off",
                    subtitle = "Suppress running and queued progress rows when the screen is off",
                    checked = settings.quietNotificationsWhenScreenOff,
                    onCheckedChange = vm::setQuietNotificationsWhenScreenOff,
                    icon = Icons.Default.VisibilityOff
                )
                SettingSwitch(
                    title = "Hide on lock screen",
                    subtitle = "Keep download notifications out of the lock screen",
                    checked = settings.hideNotificationsOnLockScreen,
                    onCheckedChange = vm::setHideNotificationsOnLockScreen,
                    icon = Icons.Default.Lock
                )
                SettingSwitch(
                    title = "Vibrate when a download finishes",
                    subtitle = "Short vibration on completion and failure",
                    checked = settings.vibrateOnDownloadEvents,
                    onCheckedChange = vm::setVibrateOnDownloadEvents,
                    icon = Icons.Default.Vibration
                )
            }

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

            SectionCard("Appearance") {
                ThemeRow(current = settings.theme, onSelect = vm::setTheme)
                AccentRow(current = settings.accentColor, onSelect = vm::setAccentColor)
            }

            SectionCard("About") {
                SettingRow(
                    title = "Version",
                    value = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    icon = Icons.Default.Info
                )
                SettingRow(
                    title = "ABI",
                    value = "arm64-v8a only",
                    icon = Icons.Default.Memory
                )
                Text(
                    "HLS/DASH stream sniffing and segmented downloads are supported. Torrent and cloud sync remain stubbed extension points.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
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

    if (showSubdir) {
        TextInputDialog(
            title = "Default folder",
            initial = settings.downloadSubdir,
            onDismiss = { showSubdir = false },
            onConfirm = {
                vm.setDownloadSubdir(it)
                showSubdir = false
            }
        )
    }

    if (showTimeout) {
        NumberInputDialog(
            title = "Connection timeout (seconds)",
            initial = settings.connectionTimeoutSeconds.toString(),
            range = 5..120,
            onDismiss = { showTimeout = false },
            onConfirm = {
                vm.setConnectionTimeoutSeconds(it)
                showTimeout = false
            }
        )
    }

    if (showRetention) {
        NumberInputDialog(
            title = "Remove links after (days, 0 = never)",
            initial = settings.removeLinksAfterDays.toString(),
            range = 0..365,
            onDismiss = { showRetention = false },
            onConfirm = {
                vm.setRemoveLinksAfterDays(it)
                showRetention = false
            }
        )
    }
}

@Composable
private fun NumberInputDialog(
    title: String,
    initial: String,
    range: IntRange,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var value by remember { mutableStateOf(initial) }
    val parsed = value.trim().toIntOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it.filter(Char::isDigit) },
                singleLine = true,
                label = { Text("${range.first}-${range.last}") }
            )
        },
        confirmButton = {
            TextButton(
                onClick = { parsed?.let(onConfirm) },
                enabled = parsed != null && parsed in range
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun TextInputDialog(
    title: String,
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                singleLine = true,
                label = { Text("Value") }
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value.trim()) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun SettingRow(
    title: String,
    value: String,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = onClick != null) { onClick?.invoke() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            SettingIcon(icon)
            Spacer(Modifier.width(12.dp))
        }
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 12.dp)
        )
        if (onClick != null) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
    W4ndmrDivider()
}

@Composable
private fun SearchEngineRow(current: SearchEngine, onSelect: (SearchEngine) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier.fillMaxWidth().clickable { expanded = true }.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SettingIcon(Icons.Default.Search)
            Spacer(Modifier.width(12.dp))
            Text("Search engine", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(
                current.label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            SearchEngine.entries.forEach { engine ->
                DropdownMenuItem(
                    text = { Text(engine.label) },
                    onClick = {
                        onSelect(engine)
                        expanded = false
                    }
                )
            }
        }
    }
    W4ndmrDivider()
}

@Composable
private fun AccentRow(current: Long, onSelect: (Long) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SettingIcon(Icons.Default.ColorLens)
            Spacer(Modifier.width(12.dp))
            Text("Accent colour", style = MaterialTheme.typography.bodyLarge)
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 46.dp, top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Accents.presets.forEach { color ->
                val selected = color.toInt() == current.toInt()
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(color))
                        .border(
                            width = if (selected) 3.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.outlineVariant,
                            shape = CircleShape
                        )
                        .clickable { onSelect(color) }
                )
            }
        }
    }
    W4ndmrDivider()
}

@Composable
private fun ThemeRow(current: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SettingIcon(Icons.Default.Palette)
            Spacer(Modifier.width(12.dp))
            Text("Theme", style = MaterialTheme.typography.bodyLarge)
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 46.dp, top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ThemeMode.entries.forEach { mode ->
                FilterChip(
                    selected = current == mode,
                    onClick = { onSelect(mode) },
                    label = { Text(mode.label) }
                )
            }
        }
    }
    W4ndmrDivider()
}
