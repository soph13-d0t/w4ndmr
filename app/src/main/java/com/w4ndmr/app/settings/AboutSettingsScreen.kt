package com.w4ndmr.app.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.w4ndmr.app.BuildConfig
import com.w4ndmr.app.ui.components.SectionCard

@Composable
fun AboutSettingsScreen(onBack: () -> Unit) {
    SettingsPage("About", onBack) {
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
                "HLS/DASH stream sniffing and segmented downloads are supported. " +
                    "Torrent and cloud sync remain stubbed extension points.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}
