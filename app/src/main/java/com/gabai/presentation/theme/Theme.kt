package com.gabai.presentation.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// M3's ColorScheme only exposes 3 general-purpose accent roles (primary/secondary/
// tertiary), which isn't enough for the dashboard's 4-color category-card system.
// This extended palette is intentionally scoped to those solid tiles (white
// content on a logo-colored fill), not general UI chrome -- everything else
// should keep using MaterialTheme.colorScheme as normal.
data class GabAIAccentColors(
    val teal: Color,
    val periwinkle: Color,
    val mint: Color,
    val ocean: Color
)

// The tile fills are deep enough for white content and sit fine on both the
// light and the dark background, so one set serves both themes.
private val TileAccents = GabAIAccentColors(
    teal = TileTeal,
    periwinkle = TilePeriwinkle,
    mint = TileMint,
    ocean = TileOcean
)

val LocalGabAIAccents = staticCompositionLocalOf { TileAccents }

// One dashboard tile's colors: its fill, the icon badge and the icon on it,
// and the title/description text.
data class TileStyle(
    val container: Color,
    val badge: Color,
    val onBadge: Color,
    val content: Color,
    val contentMuted: Color
)

data class GabAIDashboardColors(
    val teal: TileStyle,
    val periwinkle: TileStyle,
    val mint: TileStyle,
    val ocean: TileStyle,
    // The menu cards' original solid colors (see MenuGreen in Color.kt).
    val menuGreen: TileStyle,
    val menuIndigo: TileStyle,
    val menuPink: TileStyle,
    val menuCoral: TileStyle,
    val emergencyContainer: Color,
    val emergencyBorder: Color,
    val emergencyBadge: Color,
    val onEmergencyContainer: Color
)

// A solid card with white content and a translucent white icon badge -- how
// the menu cards looked in the original palette.
private fun solidMenuTile(fill: Color) = TileStyle(
    container = fill,
    badge = Color.White.copy(alpha = 0.22f),
    onBadge = Color.White,
    content = Color.White,
    contentMuted = Color.White.copy(alpha = 0.85f)
)

// Dark mode's version: a deep fill of the same color, a bright badge (which
// also tints the card's border), and near-white text.
private fun darkMenuTile(fill: Color, badge: Color, onBadge: Color) = TileStyle(
    container = fill,
    badge = badge,
    onBadge = onBadge,
    content = DarkMenuTitle,
    contentMuted = DarkMenuSubtitle
)

private val LightDashboard = GabAIDashboardColors(
    teal = TileStyle(LightTintTeal, TileTeal, Color.White, LightOnSurface, LightOnSurfaceVariant),
    periwinkle = TileStyle(LightTintPeriwinkle, TilePeriwinkle, Color.White, LightOnSurface, LightOnSurfaceVariant),
    mint = TileStyle(LightTintMint, TileMint, Color.White, LightOnSurface, LightOnSurfaceVariant),
    ocean = TileStyle(LightTintOcean, TileOcean, Color.White, LightOnSurface, LightOnSurfaceVariant),
    menuGreen = solidMenuTile(MenuGreen),
    menuIndigo = solidMenuTile(MenuIndigo),
    menuPink = solidMenuTile(MenuPink),
    menuCoral = solidMenuTile(MenuCoral),
    emergencyContainer = LightEmergencyContainer,
    emergencyBorder = LightEmergencyBorder,
    emergencyBadge = LightEmergencyBadge,
    onEmergencyContainer = LightOnErrorContainer
)

private val DarkDashboard = GabAIDashboardColors(
    teal = TileStyle(DarkTintTeal, DarkPrimary, DarkOnPrimary, DarkOnSurface, DarkOnSurfaceVariant),
    periwinkle = TileStyle(DarkTintPeriwinkle, DarkSecondary, DarkOnSecondary, DarkOnSurface, DarkOnSurfaceVariant),
    mint = TileStyle(DarkTintMint, DarkTertiary, DarkOnTertiary, DarkOnSurface, DarkOnSurfaceVariant),
    ocean = TileStyle(DarkTintOcean, DarkBadgeOcean, DarkOnPrimary, DarkOnSurface, DarkOnSurfaceVariant),
    menuGreen = darkMenuTile(DarkMenuGreenFill, DarkMenuGreenBadge, DarkMenuGreenOnBadge),
    menuIndigo = darkMenuTile(DarkMenuIndigoFill, DarkMenuIndigoBadge, DarkMenuIndigoOnBadge),
    menuPink = darkMenuTile(DarkMenuPinkFill, DarkMenuPinkBadge, DarkMenuPinkOnBadge),
    menuCoral = darkMenuTile(DarkMenuCoralFill, DarkMenuCoralBadge, DarkMenuCoralOnBadge),
    emergencyContainer = DarkEmergencyContainer,
    emergencyBorder = DarkEmergencyBorder,
    emergencyBadge = DarkEmergencyBadge,
    onEmergencyContainer = DarkOnErrorContainer
)

val LocalGabAIDashboard = staticCompositionLocalOf { LightDashboard }

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    outline = DarkOutline
)

private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
    outline = LightOutline
)

@Composable
fun GabAITheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Dynamic color is available on Android 12+
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    CompositionLocalProvider(
        LocalGabAIAccents provides TileAccents,
        LocalGabAIDashboard provides if (darkTheme) DarkDashboard else LightDashboard
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = GabAIShapes,
            content = content
        )
    }
}
