package com.ricardofrango.firebook.presentation.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Colors from the FireBook design system (Claude Design, "FireBook — Ecrãs iniciais").
// The orange-red tertiary is the brand accent, never an error color.

val LightColors = lightColorScheme(
    primary = Color(0xFF1D3557),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD9E3F2),
    onPrimaryContainer = Color(0xFF0F2442),
    secondary = Color(0xFF4A5565),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDDE3EA),
    onSecondaryContainer = Color(0xFF1B2430),
    tertiary = Color(0xFFC2410C),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDBCB),
    onTertiaryContainer = Color(0xFF3A1200),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    background = Color(0xFFF7F8FA),
    onBackground = Color(0xFF14191F),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF14191F),
    surfaceVariant = Color(0xFFE9EDF2),
    onSurfaceVariant = Color(0xFF4A5361),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    outline = Color(0xFF6B7480),
    outlineVariant = Color(0xFFC9D0D9),
)

val DarkColors = darkColorScheme(
    primary = Color(0xFF9DB8DE),
    onPrimary = Color(0xFF0B1F3A),
    primaryContainer = Color(0xFF1D3557),
    onPrimaryContainer = Color(0xFFD6E4F7),
    secondary = Color(0xFFB4BEC9),
    onSecondary = Color(0xFF1F2832),
    secondaryContainer = Color(0xFF333D48),
    onSecondaryContainer = Color(0xFFDDE3EA),
    tertiary = Color(0xFFFFB59A),
    onTertiary = Color(0xFF5A1A00),
    tertiaryContainer = Color(0xFF7A2B0C),
    onTertiaryContainer = Color(0xFFFFDBCB),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0F1419),
    onBackground = Color(0xFFE3E8EE),
    surface = Color(0xFF161C23),
    onSurface = Color(0xFFE3E8EE),
    surfaceVariant = Color(0xFF2A323C),
    onSurfaceVariant = Color(0xFFC2CAD4),
    surfaceContainer = Color(0xFF161C23),
    surfaceContainerLow = Color(0xFF161C23),
    surfaceContainerHigh = Color(0xFF161C23),
    outline = Color(0xFF8B95A3),
    outlineVariant = Color(0xFF3A434E),
)

/** Environment banner colors. Both pass AA contrast and never use the error red. */
object EnvironmentColors {
    val Dev = Color(0xFFFFD54F)
    val OnDev = Color(0xFF1A1200)
    val Stg = Color(0xFF8FD3CC)
    val OnStg = Color(0xFF00302B)
}

/** "A 30 dias" alert (see the alert legend): amber, in light and dark. */
object WarningColors {
    val Container = Color(0xFFFFE8A3)
    val OnContainer = Color(0xFF3D2B00)
    val DarkContainer = Color(0xFF5C4500)
    val DarkOnContainer = Color(0xFFFFE8A3)
}
