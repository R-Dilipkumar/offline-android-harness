package io.github.rdilipkumar.companion.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.core.view.WindowCompat

/** The colours of the App Control design canvas, light and dark, shared so both apps look alike. */
@Immutable
data class HarnessColors(
  val bg: Color,
  val surface: Color,
  val ink: Color,
  val ink2: Color,
  val line: Color,
  val accent: Color,
  val onAccent: Color,
  val accentSoft: Color,
  val heavy: Color,
  val heavySoft: Color,
  val good: Color,
  val goodSoft: Color,
  val core: Color,
  val free: Color,
  val isDark: Boolean,
)

private val Light = HarnessColors(
  bg = Color(0xFFF4F6F8), surface = Color(0xFFFFFFFF), ink = Color(0xFF14202B), ink2 = Color(0xFF4A5866),
  line = Color(0xFFDCE2E8), accent = Color(0xFF1F5FD1), onAccent = Color(0xFFFFFFFF), accentSoft = Color(0xFFE3ECFB),
  heavy = Color(0xFFB9470F), heavySoft = Color(0xFFFBE9DC), good = Color(0xFF1E7A4C), goodSoft = Color(0xFFE2F3EA),
  core = Color(0xFF8593A1), free = Color(0xFFE3E8ED), isDark = false,
)

private val Dark = HarnessColors(
  bg = Color(0xFF0E1419), surface = Color(0xFF17212A), ink = Color(0xFFE8EEF3), ink2 = Color(0xFFA6B3BF),
  line = Color(0xFF283540), accent = Color(0xFF8AB0F7), onAccent = Color(0xFF0E1419), accentSoft = Color(0xFF1D2E4B),
  heavy = Color(0xFFF2A06B), heavySoft = Color(0xFF3B2618), good = Color(0xFF6FCF9D), goodSoft = Color(0xFF16301F),
  core = Color(0xFF5E6D7B), free = Color(0xFF24323D), isDark = true,
)

val LocalHarnessColors = staticCompositionLocalOf { Light }

/** Shortcut for the current theme's colours inside composables. */
val harness: HarnessColors
  @Composable get() = LocalHarnessColors.current

enum class ThemeChoice(val id: String, val label: String) {
  PHONE("phone", "Like the phone"),
  LIGHT("light", "Light"),
  DARK("dark", "Dark");

  companion object {
    fun byId(id: String?): ThemeChoice = entries.firstOrNull { it.id == id } ?: PHONE
  }
}

@Composable
fun HarnessTheme(choice: ThemeChoice, content: @Composable () -> Unit) {
  val dark = when (choice) {
    ThemeChoice.PHONE -> isSystemInDarkTheme()
    ThemeChoice.LIGHT -> false
    ThemeChoice.DARK -> true
  }
  val c = if (dark) Dark else Light
  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window ?: return@SideEffect
      WindowCompat.getInsetsController(window, view).apply {
        isAppearanceLightStatusBars = !dark
        isAppearanceLightNavigationBars = !dark
      }
    }
  }
  val roles = if (dark) darkColorScheme() else lightColorScheme()
  val scheme = roles.copy(
    primary = c.accent, onPrimary = c.onAccent, primaryContainer = c.accentSoft, onPrimaryContainer = c.accent,
    inversePrimary = c.accent,
    secondary = c.ink2, onSecondary = c.surface, secondaryContainer = c.accentSoft, onSecondaryContainer = c.ink,
    tertiary = c.heavy, onTertiary = c.surface, tertiaryContainer = c.heavySoft, onTertiaryContainer = c.ink,
    error = c.heavy, onError = c.surface, errorContainer = c.heavySoft, onErrorContainer = c.heavy,
    background = c.bg, onBackground = c.ink,
    surface = c.surface, onSurface = c.ink, surfaceVariant = c.free, onSurfaceVariant = c.ink2, surfaceTint = c.accent,
    inverseSurface = c.ink, inverseOnSurface = c.bg,
    outline = c.core, outlineVariant = c.line, scrim = Color(0xFF0A1016),
    surfaceBright = c.surface, surfaceDim = c.bg,
    surfaceContainerLowest = c.surface, surfaceContainerLow = c.surface, surfaceContainer = c.surface,
    surfaceContainerHigh = c.surface, surfaceContainerHighest = c.surface,
  )
  val base = Typography()
  val heading = FontWeight.SemiBold
  val typography = base.copy(
    headlineSmall = base.headlineSmall.copy(fontWeight = heading, letterSpacing = (-0.01).em),
    titleLarge = base.titleLarge.copy(fontWeight = heading, letterSpacing = (-0.01).em),
    titleMedium = base.titleMedium.copy(fontWeight = heading),
    titleSmall = base.titleSmall.copy(fontWeight = heading),
    bodyLarge = base.bodyLarge.copy(lineHeight = 1.35.em),
    bodyMedium = base.bodyMedium.copy(lineHeight = 1.35.em),
    bodySmall = base.bodySmall.copy(lineHeight = 1.4.em),
    labelLarge = base.labelLarge.copy(fontWeight = heading),
  )
  val shapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )
  CompositionLocalProvider(LocalHarnessColors provides c) {
    MaterialTheme(colorScheme = scheme, typography = typography, shapes = shapes, content = content)
  }
}
