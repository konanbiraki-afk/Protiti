package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import com.example.model.AppThemeId

data class ThemePalettePreview(
  val themeId: AppThemeId,
  val background: Color,
  val surface: Color,
  val accent: Color,
  val secondary: Color,
)

val MidnightCyanScheme =
  darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF062535),
    primaryContainer = Color(0xFF0C4A6E),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = Color(0xFF818CF8),
    onSecondary = Color(0xFF171B45),
    secondaryContainer = Color(0xFF2B3166),
    onSecondaryContainer = Color(0xFFE0E7FF),
    tertiary = Color(0xFF34D399),
    onTertiary = Color(0xFF052E1E),
    tertiaryContainer = Color(0xFF064E3B),
    onTertiaryContainer = Color(0xFFD1FAE5),
    background = Color(0xFF0B1120),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF0F172A),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFF94A3B8),
    surfaceContainerLowest = Color(0xFF080D18),
    surfaceContainerLow = Color(0xFF11192C),
    surfaceContainer = Color(0xFF162036),
    surfaceContainerHigh = Color(0xFF1E293B),
    surfaceContainerHighest = Color(0xFF273449),
    outline = Color(0xFF475569),
    outlineVariant = Color(0xFF283548),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
  )

val SlateEmeraldScheme =
  darkColorScheme(
    primary = Color(0xFF34D399),
    onPrimary = Color(0xFF032C1E),
    primaryContainer = Color(0xFF065F46),
    onPrimaryContainer = Color(0xFFD1FAE5),
    secondary = Color(0xFF2DD4BF),
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = Color(0xFF115E59),
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF3D2700),
    tertiaryContainer = Color(0xFF78350F),
    onTertiaryContainer = Color(0xFFFEF3C7),
    background = Color(0xFF0C1417),
    onBackground = Color(0xFFECFDF5),
    surface = Color(0xFF111C20),
    onSurface = Color(0xFFECFDF5),
    surfaceVariant = Color(0xFF1C2C32),
    onSurfaceVariant = Color(0xFF94A3B8),
    surfaceContainerLowest = Color(0xFF090F12),
    surfaceContainerLow = Color(0xFF132024),
    surfaceContainer = Color(0xFF18282D),
    surfaceContainerHigh = Color(0xFF1F3238),
    surfaceContainerHighest = Color(0xFF283E45),
    outline = Color(0xFF3D5A63),
    outlineVariant = Color(0xFF24383E),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
  )

val AbyssalAmberScheme =
  darkColorScheme(
    primary = Color(0xFFFBBF24),
    onPrimary = Color(0xFF332000),
    primaryContainer = Color(0xFF78350F),
    onPrimaryContainer = Color(0xFFFEF3C7),
    secondary = Color(0xFF60A5FA),
    onSecondary = Color(0xFF082447),
    secondaryContainer = Color(0xFF1E3A8A),
    onSecondaryContainer = Color(0xFFDBEAFE),
    tertiary = Color(0xFF34D399),
    onTertiary = Color(0xFF052E1E),
    tertiaryContainer = Color(0xFF064E3B),
    onTertiaryContainer = Color(0xFFD1FAE5),
    background = Color(0xFF0F121B),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF151926),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF23283B),
    onSurfaceVariant = Color(0xFFA1A1AA),
    surfaceContainerLowest = Color(0xFF0B0D14),
    surfaceContainerLow = Color(0xFF181D2B),
    surfaceContainer = Color(0xFF1E2436),
    surfaceContainerHigh = Color(0xFF252C40),
    surfaceContainerHighest = Color(0xFF2E364D),
    outline = Color(0xFF4B5563),
    outlineVariant = Color(0xFF2D3448),
    error = Color(0xFFFB7185),
    onError = Color(0xFF4C0519),
    errorContainer = Color(0xFF881337),
    onErrorContainer = Color(0xFFFFE4E6),
  )

val ObsidianRoseScheme =
  darkColorScheme(
    primary = Color(0xFFFB7185),
    onPrimary = Color(0xFF420614),
    primaryContainer = Color(0xFF881337),
    onPrimaryContainer = Color(0xFFFFE4E6),
    secondary = Color(0xFFC084FC),
    onSecondary = Color(0xFF2E0B4F),
    secondaryContainer = Color(0xFF581C87),
    onSecondaryContainer = Color(0xFFF3E8FF),
    tertiary = Color(0xFF38BDF8),
    onTertiary = Color(0xFF062535),
    tertiaryContainer = Color(0xFF0C4A6E),
    onTertiaryContainer = Color(0xFFE0F2FE),
    background = Color(0xFF110F18),
    onBackground = Color(0xFFF4F4F5),
    surface = Color(0xFF171421),
    onSurface = Color(0xFFF4F4F5),
    surfaceVariant = Color(0xFF242033),
    onSurfaceVariant = Color(0xFFA1A1AA),
    surfaceContainerLowest = Color(0xFF0C0A11),
    surfaceContainerLow = Color(0xFF1A1726),
    surfaceContainer = Color(0xFF211D30),
    surfaceContainerHigh = Color(0xFF28233A),
    surfaceContainerHighest = Color(0xFF312B47),
    outline = Color(0xFF524B69),
    outlineVariant = Color(0xFF322C45),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
  )

fun colorSchemeFor(themeId: AppThemeId): ColorScheme =
  when (themeId) {
    AppThemeId.MIDNIGHT_CYAN -> MidnightCyanScheme
    AppThemeId.SLATE_EMERALD -> SlateEmeraldScheme
    AppThemeId.ABYSSAL_AMBER -> AbyssalAmberScheme
    AppThemeId.OBSIDIAN_ROSE -> ObsidianRoseScheme
  }

val themePreviews =
  listOf(
    ThemePalettePreview(
      themeId = AppThemeId.MIDNIGHT_CYAN,
      background = Color(0xFF0B1120),
      surface = Color(0xFF162036),
      accent = Color(0xFF38BDF8),
      secondary = Color(0xFF818CF8),
    ),
    ThemePalettePreview(
      themeId = AppThemeId.SLATE_EMERALD,
      background = Color(0xFF0C1417),
      surface = Color(0xFF18282D),
      accent = Color(0xFF34D399),
      secondary = Color(0xFF2DD4BF),
    ),
    ThemePalettePreview(
      themeId = AppThemeId.ABYSSAL_AMBER,
      background = Color(0xFF0F121B),
      surface = Color(0xFF1E2436),
      accent = Color(0xFFFBBF24),
      secondary = Color(0xFF60A5FA),
    ),
    ThemePalettePreview(
      themeId = AppThemeId.OBSIDIAN_ROSE,
      background = Color(0xFF110F18),
      surface = Color(0xFF211D30),
      accent = Color(0xFFFB7185),
      secondary = Color(0xFFC084FC),
    ),
  )
