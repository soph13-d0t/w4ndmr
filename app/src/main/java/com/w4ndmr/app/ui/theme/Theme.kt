package com.w4ndmr.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.lerp
import com.w4ndmr.app.data.prefs.DEFAULT_ACCENT
import com.w4ndmr.app.data.prefs.ThemeMode

/** Accent choices offered in settings; [DEFAULT_ACCENT] keeps the stock purple chrome. */
object Accents {
    const val DEFAULT = DEFAULT_ACCENT

    val presets: List<Long> = listOf(
        0xFF5D35B0,
        0xFF1565C0,
        0xFF00897B,
        0xFF2E7D32,
        0xFFEF6C00,
        0xFFC2185B,
        0xFF6A1B9A,
        0xFF455A64
    )
}

@Composable
fun W4ndmrTheme(
    mode: ThemeMode,
    accent: Long = Accents.DEFAULT,
    content: @Composable () -> Unit
) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val base = if (dark) DarkColors else LightColors
    MaterialTheme(
        colorScheme = if (accent.toInt() == Accents.DEFAULT.toInt()) base else accentScheme(base, dark, accent),
        typography = AppTypography,
        content = content
    )
}

/** Recolours the primary family from a single accent while keeping the neutral surfaces. */
internal fun accentScheme(base: ColorScheme, dark: Boolean, accent: Long): ColorScheme =
    base.copy(
        primary = Color(accent),
        onPrimary = if (dark) Color(0xFF15121A) else Color.White,
        primaryContainer = if (dark) lerp(Color(accent), Color.Black, 0.55f)
        else lerp(Color(accent), Color.White, 0.85f),
        onPrimaryContainer = if (dark) lerp(Color(accent), Color.White, 0.75f)
        else lerp(Color(accent), Color.Black, 0.6f),
        inversePrimary = if (dark) lerp(Color(accent), Color.White, 0.4f) else Color(accent)
    )
