package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class AppThemeMode(val label: String) {
  AUTO("Auto"),
  DARK("Sombre"),
  LIGHT("Clair"),
  COLORED("Coloré"),
  CYBERPUNK("Cyberpunk"),
  NEON("Néon"),
}

enum class AppDensity(val label: String, val cardPadding: Dp, val itemSpacing: Dp) {
  COMPACT("Compacte", 12.dp, 8.dp),
  COMFORTABLE("Confortable", 16.dp, 12.dp),
  SPACIOUS("Spacieuse", 20.dp, 16.dp),
}

private val MidnightDarkColors =
  darkColorScheme(
    primary = CyanAccent,
    onPrimary = Color(0xFF041E26),
    primaryContainer = Color(0xFF0E3A4A),
    onPrimaryContainer = Color(0xFFCFFAFE),
    secondary = VioletAccent,
    onSecondary = Color(0xFF23063D),
    secondaryContainer = Color(0xFF3B1A5C),
    onSecondaryContainer = Color(0xFFF3E8FF),
    tertiary = EmeraldAccent,
    background = SlateBg,
    onBackground = Color(0xFFF1F5F9),
    surface = SlateSurface,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = SlateSurfaceHigh,
    onSurfaceVariant = Color(0xFFCBD5E1),
    error = RoseAccent,
  )

private val CleanLightColors =
  lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = LightSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE9FE),
    onSecondaryContainer = Color(0xFF4C1D95),
    tertiary = EmeraldAccent,
    background = LightBg,
    onBackground = LightText,
    surface = LightSurface,
    onSurface = LightText,
    surfaceVariant = LightSurfaceVar,
    onSurfaceVariant = Color(0xFF334155),
    error = RoseAccent,
  )

private val ColoredLightColors =
  lightColorScheme(
    primary = ColoredPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = Color(0xFF312E81),
    secondary = ColoredSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFCE7F3),
    onSecondaryContainer = Color(0xFF831843),
    tertiary = ColoredTertiary,
    background = ColoredBg,
    onBackground = Color(0xFF1E1B4B),
    surface = ColoredSurface,
    onSurface = Color(0xFF1E1B4B),
    surfaceVariant = Color(0xFFEDE9FE),
    onSurfaceVariant = Color(0xFF4338CA),
    error = RoseAccent,
  )

private val CyberpunkColors =
  darkColorScheme(
    primary = CyberPrimary,
    onPrimary = Color(0xFF1A1500),
    primaryContainer = Color(0xFF3D3200),
    onPrimaryContainer = Color(0xFFFEF9C3),
    secondary = CyberSecondary,
    onSecondary = Color(0xFF33001B),
    secondaryContainer = Color(0xFF5A0A35),
    onSecondaryContainer = Color(0xFFFCE7F3),
    tertiary = CyberTertiary,
    background = CyberBg,
    onBackground = Color(0xFFFDF4FF),
    surface = CyberSurface,
    onSurface = Color(0xFFFDF4FF),
    surfaceVariant = Color(0xFF231742),
    onSurfaceVariant = Color(0xFFE9D5FF),
    error = Color(0xFFFF3864),
  )

private val NeonColors =
  darkColorScheme(
    primary = NeonPrimary,
    onPrimary = Color(0xFF00241F),
    primaryContainer = Color(0xFF003D35),
    onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = NeonSecondary,
    onSecondary = Color(0xFF1D0036),
    secondaryContainer = Color(0xFF37135E),
    onSecondaryContainer = Color(0xFFF3E8FF),
    tertiary = NeonTertiary,
    background = NeonBg,
    onBackground = Color(0xFFECFEFF),
    surface = NeonSurface,
    onSurface = Color(0xFFECFEFF),
    surfaceVariant = Color(0xFF122634),
    onSurfaceVariant = Color(0xFF99F6E4),
    error = Color(0xFFFF4D6D),
  )

@Composable
fun WaifuEngineTheme(
  mode: AppThemeMode = AppThemeMode.DARK,
  content: @Composable () -> Unit,
) {
  val systemDark = isSystemInDarkTheme()
  val colorScheme =
    when (mode) {
      AppThemeMode.AUTO -> if (systemDark) MidnightDarkColors else CleanLightColors
      AppThemeMode.DARK -> MidnightDarkColors
      AppThemeMode.LIGHT -> CleanLightColors
      AppThemeMode.COLORED -> ColoredLightColors
      AppThemeMode.CYBERPUNK -> CyberpunkColors
      AppThemeMode.NEON -> NeonColors
    }

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
