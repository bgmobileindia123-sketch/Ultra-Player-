package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

enum class UltraThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    AMOLED("AMOLED"),
    BLUE("Ocean"),
    PURPLE("Royal"),
    GREEN("Emerald"),
    CUSTOM("Custom"),
    SYSTEM("System"),
}

val UltraShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private fun buildDarkScheme(
    bg: Color = ObsidianVoid,
    surface: Color = ObsidianSurface,
    card: Color = ObsidianCard,
    elevated: Color = ObsidianElevated,
    outline: Color = ObsidianOutline,
    primary: Color = CyanPrimary,
    primaryContainer: Color = CyanContainer,
    onPrimaryContainer: Color = OnCyanContainer,
    secondary: Color = IndigoSecondary,
    secondaryContainer: Color = IndigoContainer,
    tertiary: Color = VioletTertiary,
    tertiaryContainer: Color = VioletContainer,
): ColorScheme {
    val onPrimary = if (primary.luminance() > 0.45f) Color(0xFF041016) else Color.White
    return darkColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = Color(0xFF0A0F24),
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = Color(0xFFE0E7FF),
        tertiary = tertiary,
        onTertiary = Color(0xFF1A082E),
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = Color(0xFFF3E8FF),
        background = bg,
        onBackground = TextPrimaryDark,
        surface = surface,
        onSurface = TextPrimaryDark,
        surfaceVariant = card,
        onSurfaceVariant = TextSecondaryDark,
        surfaceContainerLowest = bg,
        surfaceContainerLow = surface,
        surfaceContainer = card,
        surfaceContainerHigh = elevated,
        surfaceContainerHighest = elevated,
        outline = outline,
        outlineVariant = outline.copy(alpha = 0.6f),
        error = DangerRed,
        onError = Color(0xFF2B0008),
    )
}

private fun buildLightScheme(accent: Color = LightPrimary): ColorScheme {
    return lightColorScheme(
        primary = accent,
        onPrimary = Color.White,
        primaryContainer = LightPrimaryContainer,
        onPrimaryContainer = LightOnPrimaryContainer,
        secondary = Color(0xFF4F46E5),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFE0E7FF),
        onSecondaryContainer = Color(0xFF1E1B4B),
        tertiary = Color(0xFF7E22CE),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFF3E8FF),
        onTertiaryContainer = Color(0xFF3B0764),
        background = LightBackground,
        onBackground = LightText,
        surface = LightSurface,
        onSurface = LightText,
        surfaceVariant = LightCard,
        onSurfaceVariant = LightTextMuted,
        surfaceContainerLowest = LightSurface,
        surfaceContainerLow = LightSurface,
        surfaceContainer = LightCard,
        surfaceContainerHigh = Color(0xFFE4EAF3),
        surfaceContainerHighest = Color(0xFFD9E1EE),
        outline = LightOutline,
        outlineVariant = LightOutline.copy(alpha = 0.7f),
        error = Color(0xFFD11F3E),
        onError = Color.White,
    )
}

@Composable
fun UltraPlayerTheme(
    themeMode: UltraThemeMode = UltraThemeMode.DARK,
    customAccentHex: Long = 0xFF00E5FF,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val accentColor = Color(customAccentHex or 0xFF000000)

    val colorScheme = when (themeMode) {
        UltraThemeMode.DARK -> buildDarkScheme(primary = accentColor, primaryContainer = accentColor.copy(alpha = 0.22f), onPrimaryContainer = accentColor)
        UltraThemeMode.LIGHT -> buildLightScheme(accent = if (customAccentHex == 0xFF00E5FFL) LightPrimary else accentColor)
        UltraThemeMode.AMOLED -> buildDarkScheme(
            bg = AmoledBackground,
            surface = AmoledSurface,
            card = AmoledCard,
            elevated = Color(0xFF181B24),
            outline = Color(0xFF232836),
            primary = accentColor,
            primaryContainer = accentColor.copy(alpha = 0.22f),
            onPrimaryContainer = accentColor,
        )
        UltraThemeMode.BLUE -> buildDarkScheme(
            bg = BlueBg,
            surface = BlueSurface,
            card = BlueCard,
            elevated = Color(0xFF183154),
            outline = Color(0xFF22426E),
            primary = BluePrimary,
            primaryContainer = BlueContainer,
            onPrimaryContainer = Color(0xFFBAE6FD),
        )
        UltraThemeMode.PURPLE -> buildDarkScheme(
            bg = PurpleBg,
            surface = PurpleSurface,
            card = PurpleCard,
            elevated = Color(0xFF2D1B4A),
            outline = Color(0xFF3E2666),
            primary = PurplePrimary,
            primaryContainer = PurpleContainer,
            onPrimaryContainer = Color(0xFFE9D5FF),
        )
        UltraThemeMode.GREEN -> buildDarkScheme(
            bg = GreenBg,
            surface = GreenSurface,
            card = GreenCard,
            elevated = Color(0xFF183D32),
            outline = Color(0xFF245747),
            primary = GreenPrimary,
            primaryContainer = GreenContainer,
            onPrimaryContainer = Color(0xFFA7F3D0),
        )
        UltraThemeMode.CUSTOM -> buildDarkScheme(
            primary = accentColor,
            primaryContainer = accentColor.copy(alpha = 0.24f),
            onPrimaryContainer = Color.White,
            secondary = accentColor.copy(alpha = 0.8f),
        )
        UltraThemeMode.SYSTEM -> {
            if (systemDark) {
                buildDarkScheme(primary = accentColor, primaryContainer = accentColor.copy(alpha = 0.22f), onPrimaryContainer = accentColor)
            } else {
                buildLightScheme(accent = if (customAccentHex == 0xFF00E5FFL) LightPrimary else accentColor)
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = UltraTypography,
        shapes = UltraShapes,
        content = content,
    )
}
