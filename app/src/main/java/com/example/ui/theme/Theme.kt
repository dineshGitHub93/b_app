package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.example.data.preferences.ThemeMode

private val ZestLightColorScheme = lightColorScheme(
    primary = CoralPrimaryLight,
    onPrimary = CoralOnPrimaryLight,
    primaryContainer = CoralContainerLight,
    onPrimaryContainer = CoralOnContainerLight,
    secondary = EmeraldSecondaryLight,
    onSecondary = EmeraldOnSecondaryLight,
    secondaryContainer = EmeraldContainerLight,
    onSecondaryContainer = EmeraldOnContainerLight,
    tertiary = SaffronTertiaryLight,
    onTertiary = SaffronOnTertiaryLight,
    tertiaryContainer = SaffronContainerLight,
    onTertiaryContainer = SaffronOnContainerLight,
    background = AlabasterBgLight,
    onBackground = SlateInkLight,
    surface = PureSurfaceLight,
    onSurface = SlateInkLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = MutedInkLight,
    surfaceContainerLowest = PureSurfaceLight,
    surfaceContainerLow = ColorTokens.LightCardLow,
    surfaceContainer = ColorTokens.LightCardMed,
    surfaceContainerHigh = SurfaceVariantLight,
    outline = OutlineLight,
    outlineVariant = ColorTokens.LightOutlineSoft,
    error = ErrorLight,
    errorContainer = ErrorContainerLight
)

private val ZestDarkColorScheme = darkColorScheme(
    primary = CoralPrimaryDark,
    onPrimary = CoralOnPrimaryDark,
    primaryContainer = CoralContainerDark,
    onPrimaryContainer = CoralOnContainerDark,
    secondary = EmeraldSecondaryDark,
    onSecondary = EmeraldOnSecondaryDark,
    secondaryContainer = EmeraldContainerDark,
    onSecondaryContainer = EmeraldOnContainerDark,
    tertiary = SaffronTertiaryDark,
    onTertiary = SaffronOnTertiaryDark,
    tertiaryContainer = SaffronContainerDark,
    onTertiaryContainer = SaffronOnContainerDark,
    background = ObsidianBgDark,
    onBackground = CrispInkDark,
    surface = ObsidianSurfaceDark,
    onSurface = CrispInkDark,
    surfaceVariant = ObsidianSurfaceVariantDark,
    onSurfaceVariant = MutedInkDark,
    surfaceContainerLowest = ObsidianBgDark,
    surfaceContainerLow = ObsidianSurfaceDark,
    surfaceContainer = ObsidianSurfaceVariantDark,
    surfaceContainerHigh = ColorTokens.DarkCardHigh,
    outline = OutlineDark,
    outlineVariant = ColorTokens.DarkOutlineSoft,
    error = ErrorDark,
    errorContainer = ErrorContainerDark
)

private object ColorTokens {
    val LightCardLow = androidx.compose.ui.graphics.Color(0xFFFDFCFA)
    val LightCardMed = androidx.compose.ui.graphics.Color(0xFFF5F2EC)
    val LightOutlineSoft = androidx.compose.ui.graphics.Color(0xFFE9E4DA)
    val DarkCardHigh = androidx.compose.ui.graphics.Color(0xFF28303D)
    val DarkOutlineSoft = androidx.compose.ui.graphics.Color(0xFF242B35)
}

val ZestShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ZestPosTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDarkTheme = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (useDarkTheme) ZestDarkColorScheme else ZestLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ZestTypography,
        shapes = ZestShapes,
        content = content
    )
}
