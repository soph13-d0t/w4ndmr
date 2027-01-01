package com.w4ndmr.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Brand palette: teal chrome, flat gray list rows, warm yellow tab marker.
val W4ndmrTeal = Color(0xFF00796B)
val W4ndmrTealDark = Color(0xFF00564E)
val W4ndmrGreen = Color(0xFF2E9E5B)
val W4ndmrAmber = Color(0xFFF2A33C)
val W4ndmrRed = Color(0xFFD64545)
val W4ndmrYellow = Color(0xFFFFC107)

val LightColors = lightColorScheme(
    primary = W4ndmrTeal,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEDE8),
    onPrimaryContainer = Color(0xFF00201C),
    secondary = Color(0xFF37627A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD3E7F2),
    onSecondaryContainer = Color(0xFF04161F),
    tertiary = W4ndmrAmber,
    onTertiary = Color(0xFF3D2600),
    tertiaryContainer = Color(0xFFFFF0D9),
    onTertiaryContainer = Color(0xFF3D2600),
    background = Color(0xFFF5F8F7),
    onBackground = Color(0xFF191C1B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF191C1B),
    surfaceVariant = Color(0xFFE0E3E2),
    onSurfaceVariant = Color(0xFF40484A),
    outline = Color(0xFF6F7979),
    outlineVariant = Color(0xFFDDE4E3),
    error = W4ndmrRed,
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

val DarkColors = darkColorScheme(
    primary = Color(0xFF4DD0C4),
    onPrimary = Color(0xFF00312C),
    primaryContainer = Color(0xFF00504A),
    onPrimaryContainer = Color(0xFFB2F2E9),
    secondary = Color(0xFFA8CBE0),
    onSecondary = Color(0xFF0B2C3D),
    secondaryContainer = Color(0xFF254C60),
    onSecondaryContainer = Color(0xFFD3E7F2),
    tertiary = Color(0xFFFFC46B),
    onTertiary = Color(0xFF402A00),
    tertiaryContainer = Color(0xFF5C3E00),
    onTertiaryContainer = Color(0xFFFFE0AE),
    background = Color(0xFF101413),
    onBackground = Color(0xFFE1E3E1),
    surface = Color(0xFF161B1A),
    onSurface = Color(0xFFE1E3E1),
    surfaceVariant = Color(0xFF252B2A),
    onSurfaceVariant = Color(0xFFC2C8C6),
    outline = Color(0xFF8E9795),
    outlineVariant = Color(0xFF343B3A),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)
