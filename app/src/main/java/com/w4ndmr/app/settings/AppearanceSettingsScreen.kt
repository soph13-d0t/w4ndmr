package com.w4ndmr.app.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.w4ndmr.app.ui.components.SectionCard

@Composable
fun AppearanceSettingsScreen(vm: SettingsViewModel, onBack: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()

    SettingsPage("Appearance", onBack) {
        SectionCard("Appearance") {
            ThemeRow(current = settings.theme, onSelect = vm::setTheme)
            AccentRow(current = settings.accentColor, onSelect = vm::setAccentColor)
        }
    }
}
