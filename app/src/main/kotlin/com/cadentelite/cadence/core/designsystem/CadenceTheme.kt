package com.cadentelite.cadence.core.designsystem

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.cadentelite.cadence.data.local.datastore.AccentPreset
import com.cadentelite.cadence.data.local.datastore.ThemeMode
import com.cadentelite.cadence.data.local.datastore.ThemeSettings

val LocalCadenceSettings = staticCompositionLocalOf { ThemeSettings() }
val LocalCadenceAccent = staticCompositionLocalOf { Color.Unspecified }
val LocalCadenceIsDarkTheme = staticCompositionLocalOf { false }

@Composable
fun CadenceTheme(settings: ThemeSettings = ThemeSettings(), content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()
    val dark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val accent = resolveAccent(settings, dark)
    val onAccent = if (accent.luminance() > 0.5f) Color.Black else Color.White
    val background = if (dark) {
        if (settings.amoledBlack) Color.Black else CadencePalette.DarkBackground
    } else CadencePalette.LightBackground
    val surface = if (dark) CadencePalette.DarkSurface else CadencePalette.LightSurface
    val elevated = if (dark) CadencePalette.DarkElevated else CadencePalette.LightElevated
    val textPrimary = if (dark) CadencePalette.DarkTextPrimary else CadencePalette.LightTextPrimary
    val textSecondary = if (dark) CadencePalette.DarkTextSecondary else CadencePalette.LightTextSecondary
    val outline = if (dark) CadencePalette.DarkDivider else CadencePalette.LightDivider
    val scheme = if (dark) {
        darkColorScheme(primary = accent, onPrimary = onAccent, secondary = accent, onSecondary = onAccent,
            background = background, onBackground = textPrimary, surface = surface, onSurface = textPrimary,
            surfaceVariant = elevated, onSurfaceVariant = textSecondary, outline = outline, outlineVariant = outline,
            surfaceTint = accent)
    } else {
        lightColorScheme(primary = accent, onPrimary = onAccent, secondary = accent, onSecondary = onAccent,
            background = background, onBackground = textPrimary, surface = surface, onSurface = textPrimary,
            surfaceVariant = elevated, onSurfaceVariant = textSecondary, outline = outline, outlineVariant = outline,
            surfaceTint = accent)
    }
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale * settings.fontScale),
        LocalCadenceSettings provides settings,
        LocalCadenceAccent provides accent,
        LocalCadenceIsDarkTheme provides dark
    ) {
        MaterialTheme(colorScheme = scheme, typography = CadenceTypography, shapes = CadenceShapes, content = content)
    }
}

private fun resolveAccent(settings: ThemeSettings, dark: Boolean): Color = when (settings.accentPreset) {
    AccentPreset.MONOCHROME -> if (dark) Color.White else Color.Black
    AccentPreset.GOLD -> Color(0xFFD9C58E)
    AccentPreset.ICE -> Color(0xFFA9D6F2)
    AccentPreset.VIOLET -> Color(0xFFC9B8F5)
    AccentPreset.DANGER -> Color(0xFFFF6673)
    AccentPreset.SUCCESS -> Color(0xFF73C69B)
    AccentPreset.CUSTOM -> parseHexColor(settings.customAccentHex) ?: if (dark) Color.White else Color.Black
}

private fun parseHexColor(hex: String): Color? = runCatching {
    Color(AndroidColor.parseColor(if (hex.startsWith("#")) hex else "#$hex"))
}.getOrNull()
