package com.w4ndmr.app.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Public
import androidx.compose.runtime.Composable
import com.w4ndmr.app.ui.components.SectionCard

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenDownload: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenBrowser: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenAbout: () -> Unit
) {
    SettingsPage("Settings", onBack) {
        SectionCard("Categories") {
            SettingNavRow(
                title = "Download",
                subtitle = "Queue, speed, storage and automation",
                icon = Icons.Default.Download,
                onClick = onOpenDownload
            )
            SettingNavRow(
                title = "Notifications",
                subtitle = "Progress, quiet hours and vibration",
                icon = Icons.Default.Notifications,
                onClick = onOpenNotifications
            )
            SettingNavRow(
                title = "Browser",
                subtitle = "Search, privacy and page rendering",
                icon = Icons.Default.Public,
                onClick = onOpenBrowser
            )
            SettingNavRow(
                title = "Appearance",
                subtitle = "Theme and accent colour",
                icon = Icons.Default.Palette,
                onClick = onOpenAppearance
            )
            SettingNavRow(
                title = "About",
                subtitle = "Version and build details",
                icon = Icons.Default.Info,
                onClick = onOpenAbout
            )
        }
    }
}
