package com.w4ndmr.app.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.w4ndmr.app.ui.components.SectionCard
import com.w4ndmr.app.ui.components.SettingSwitch

@Composable
fun NotificationSettingsScreen(vm: SettingsViewModel, onBack: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()

    SettingsPage("Notifications", onBack) {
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
    }
}
