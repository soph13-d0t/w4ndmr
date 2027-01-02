package com.w4ndmr.app.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoDelete
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.w4ndmr.app.ui.components.SectionCard
import com.w4ndmr.app.ui.components.SettingSlider
import com.w4ndmr.app.ui.components.SettingSwitch

@Composable
fun DownloadSettingsScreen(vm: SettingsViewModel, onBack: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    var showSubdir by remember { mutableStateOf(false) }
    var showTimeout by remember { mutableStateOf(false) }
    var showRetention by remember { mutableStateOf(false) }

    SettingsPage("Download", onBack) {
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
                valueLabel = if (settings.speedLimitKbps == 0) {
                    "Unlimited"
                } else {
                    "${settings.speedLimitKbps} KB/s"
                },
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
