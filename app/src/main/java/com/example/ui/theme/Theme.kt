package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class RedJellyPalette(
    val voidBackdrop: Color,
    val glassSurface: Color,
    val elevatedGlass: Color,
    val specularSheen: Color,
    val rimGlow: Color,
    val emeraldSafe: Color,
    val emeraldBg: Color,
    val amberWarn: Color,
    val amberBg: Color,
    val crimsonAlert: Color,
    val primaryBright: Color
)

val LocalRedJellyPalette = staticCompositionLocalOf {
    RedJellyPalette(
        voidBackdrop = JellyVoid,
        glassSurface = JellySurfaceGlass,
        elevatedGlass = JellySurfaceElevated,
        specularSheen = JellySpecularSheen,
        rimGlow = JellyRimGlow,
        emeraldSafe = JellyEmeraldSafe,
        emeraldBg = JellyEmeraldBg,
        amberWarn = JellyAmberWarn,
        amberBg = JellyAmberBg,
        crimsonAlert = JellyCrimsonAlert,
        primaryBright = CrimsonPrimaryBright
    )
}

private val DarkRedJellyColorScheme = darkColorScheme(
    primary = CrimsonPrimary,
    onPrimary = CrimsonOnPrimary,
    primaryContainer = CrimsonContainer,
    onPrimaryContainer = CrimsonOnContainer,
    secondary = RubySecondary,
    onSecondary = RubyOnSecondary,
    secondaryContainer = RubyContainer,
    onSecondaryContainer = RubyOnContainer,
    tertiary = GarnetTertiary,
    onTertiary = GarnetOnTertiary,
    background = JellyVoid,
    onBackground = JellyTextPrimary,
    surface = JellySurfaceBase,
    onSurface = JellyTextPrimary,
    surfaceVariant = JellySurfaceElevated,
    onSurfaceVariant = JellyTextSecondary,
    surfaceContainerLow = JellySurfaceBase,
    surfaceContainer = JellySurfaceGlass,
    surfaceContainerHigh = JellySurfaceElevated,
    surfaceContainerHighest = JellySurfaceHighest,
    outline = JellyOutline,
    outlineVariant = JellyOutlineSubtle,
    error = JellyCrimsonAlert,
    onError = Color.White
)

private val LightRedJellyColorScheme = lightColorScheme(
    primary = LightJellyPrimary,
    onPrimary = Color.White,
    primaryContainer = LightJellySurfaceVariant,
    onPrimaryContainer = LightJellyOnSurface,
    secondary = CrimsonPrimaryBright,
    onSecondary = Color.White,
    secondaryContainer = LightJellySurface,
    onSecondaryContainer = LightJellyOnSurface,
    background = LightJellyBackground,
    onBackground = LightJellyOnSurface,
    surface = LightJellySurface,
    onSurface = LightJellyOnSurface,
    surfaceVariant = LightJellySurfaceVariant,
    onSurfaceVariant = CrimsonContainer,
    outline = RubySecondary
)

val JellyShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

@Composable
fun RedJellyShieldTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkRedJellyColorScheme else LightRedJellyColorScheme
    val extendedPalette = if (darkTheme) {
        RedJellyPalette(
            voidBackdrop = JellyVoid,
            glassSurface = JellySurfaceGlass,
            elevatedGlass = JellySurfaceElevated,
            specularSheen = JellySpecularSheen,
            rimGlow = JellyRimGlow,
            emeraldSafe = JellyEmeraldSafe,
            emeraldBg = JellyEmeraldBg,
            amberWarn = JellyAmberWarn,
            amberBg = JellyAmberBg,
            crimsonAlert = JellyCrimsonAlert,
            primaryBright = CrimsonPrimaryBright
        )
    } else {
        RedJellyPalette(
            voidBackdrop = LightJellyBackground,
            glassSurface = LightJellySurface,
            elevatedGlass = LightJellySurfaceVariant,
            specularSheen = Color.White.copy(alpha = 0.7f),
            rimGlow = LightJellyPrimary.copy(alpha = 0.45f),
            emeraldSafe = JellyEmeraldSafe,
            emeraldBg = JellyEmeraldBg,
            amberWarn = JellyAmberWarn,
            amberBg = JellyAmberBg,
            crimsonAlert = LightJellyPrimary,
            primaryBright = CrimsonPrimary
        )
    }

    CompositionLocalProvider(LocalRedJellyPalette provides extendedPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = JellyShapes,
            content = content
        )
    }
}
