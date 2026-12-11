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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.core.view.WindowCompat
import io.github.rdilipkumar.companion.R

/** The colours one look uses everywhere in the app. Classic comes from the App Control design canvas. */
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

private val ClassicLightColors = HarnessColors(
  bg = Color(0xFFF4F6F8), surface = Color(0xFFFFFFFF), ink = Color(0xFF14202B), ink2 = Color(0xFF4A5866),
  line = Color(0xFFDCE2E8), accent = Color(0xFF1F5FD1), onAccent = Color(0xFFFFFFFF), accentSoft = Color(0xFFE3ECFB),
  heavy = Color(0xFFB9470F), heavySoft = Color(0xFFFBE9DC), good = Color(0xFF1E7A4C), goodSoft = Color(0xFFE2F3EA),
  core = Color(0xFF8593A1), free = Color(0xFFE3E8ED), isDark = false,
)

private val ClassicDarkColors = HarnessColors(
  bg = Color(0xFF0E1419), surface = Color(0xFF17212A), ink = Color(0xFFE8EEF3), ink2 = Color(0xFFA6B3BF),
  line = Color(0xFF283540), accent = Color(0xFF8AB0F7), onAccent = Color(0xFF0E1419), accentSoft = Color(0xFF1D2E4B),
  heavy = Color(0xFFF2A06B), heavySoft = Color(0xFF3B2618), good = Color(0xFF6FCF9D), goodSoft = Color(0xFF16301F),
  core = Color(0xFF5E6D7B), free = Color(0xFF24323D), isDark = true,
)

// The four Voice Companion themes. Main colours are the canvas's own; the soft tints are mixed to match.
private val MidnightColors = HarnessColors(
  bg = Color(0xFF0E1116), surface = Color(0xFF171B22), ink = Color(0xFFE8EAED), ink2 = Color(0xFF9AA3AE),
  line = Color(0xFF2A303A), accent = Color(0xFF7C9CFF), onAccent = Color(0xFF0E1116), accentSoft = Color(0xFF232A36),
  heavy = Color(0xFFF2B46D), heavySoft = Color(0xFF33291D), good = Color(0xFF6FD39B), goodSoft = Color(0xFF182B22),
  core = Color(0xFF3A4250), free = Color(0xFF1E2635), isDark = true,
)

private val PaperColors = HarnessColors(
  bg = Color(0xFFF6F2EA), surface = Color(0xFFFFFFFF), ink = Color(0xFF1F1B16), ink2 = Color(0xFF6B6257),
  line = Color(0xFFDDD3C2), accent = Color(0xFF2F5D50), onAccent = Color(0xFFF6F2EA), accentSoft = Color(0xFFDDE7E1),
  heavy = Color(0xFFA14A15), heavySoft = Color(0xFFF5E2D3), good = Color(0xFF2F6B45), goodSoft = Color(0xFFE1EDE3),
  core = Color(0xFFCFC4B1), free = Color(0xFFEDE6D9), isDark = false,
)

private val TerminalColors = HarnessColors(
  bg = Color(0xFF0B0F0C), surface = Color(0xFF111813), ink = Color(0xFFD7E4D9), ink2 = Color(0xFF7F9585),
  line = Color(0xFF1E2A22), accent = Color(0xFF5BE08A), onAccent = Color(0xFF0B0F0C), accentSoft = Color(0xFF15301F),
  heavy = Color(0xFFFFB454), heavySoft = Color(0xFF2E2414), good = Color(0xFF5BE08A), goodSoft = Color(0xFF15301F),
  core = Color(0xFF3A4A3F), free = Color(0xFF18221B), isDark = true,
)

/** High contrast: black on white, black outlines. */
private val ClearColors = HarnessColors(
  bg = Color(0xFFFFFFFF), surface = Color(0xFFFFFFFF), ink = Color(0xFF000000), ink2 = Color(0xFF333333),
  line = Color(0xFF000000), accent = Color(0xFF0B57D0), onAccent = Color(0xFFFFFFFF), accentSoft = Color(0xFFE3ECFB),
  heavy = Color(0xFF8A3B00), heavySoft = Color(0xFFFFF4E5), good = Color(0xFF1B5E20), goodSoft = Color(0xFFE6F2E7),
  core = Color(0xFF000000), free = Color(0xFFF1F1F1), isDark = false,
)

// Fonts are bundled in res/font (SIL Open Font License, see docs/fonts.md), so they work offline.
private val Inter = FontFamily(
  Font(R.font.inter_400, FontWeight.Normal),
  Font(R.font.inter_500, FontWeight.Medium),
  Font(R.font.inter_600, FontWeight.SemiBold),
)
private val SpaceGrotesk = FontFamily(
  Font(R.font.space_grotesk_500, FontWeight.Medium),
  Font(R.font.space_grotesk_600, FontWeight.SemiBold),
  Font(R.font.space_grotesk_700, FontWeight.Bold),
)
private val Fraunces = FontFamily(
  Font(R.font.fraunces_500, FontWeight.Medium),
  Font(R.font.fraunces_600, FontWeight.SemiBold),
)
private val JetBrainsMono = FontFamily(
  Font(R.font.jetbrains_mono_400, FontWeight.Normal),
  Font(R.font.jetbrains_mono_500, FontWeight.Medium),
  Font(R.font.jetbrains_mono_700, FontWeight.Bold),
)
private val Atkinson = FontFamily(
  Font(R.font.atkinson_hyperlegible_400, FontWeight.Normal),
  Font(R.font.atkinson_hyperlegible_700, FontWeight.Bold),
)

/** One look: its colours, its heading and body fonts, and how round its corners are. */
@Immutable
data class HarnessLook(
  val name: String,
  val fontNames: String,
  val colors: HarnessColors,
  val heading: FontFamily,
  val body: FontFamily,
  /** Corner sizes in dp for the extraSmall, small, medium, large and extraLarge shapes. */
  val corners: List<Int>,
)

private val RoundCorners = listOf(8, 14, 20, 24, 28)

object HarnessLooks {
  val ClassicLight = HarnessLook("Classic light", "Phone's own font", ClassicLightColors, FontFamily.Default, FontFamily.Default, RoundCorners)
  val ClassicDark = HarnessLook("Classic dark", "Phone's own font", ClassicDarkColors, FontFamily.Default, FontFamily.Default, RoundCorners)
  val Midnight = HarnessLook("Midnight", "Space Grotesk + Inter", MidnightColors, SpaceGrotesk, Inter, listOf(8, 12, 18, 22, 26))
  val Paper = HarnessLook("Paper", "Fraunces + Inter", PaperColors, Fraunces, Inter, RoundCorners)
  val Terminal = HarnessLook("Terminal", "JetBrains Mono", TerminalColors, JetBrainsMono, JetBrainsMono, listOf(4, 6, 6, 8, 8))
  val Clear = HarnessLook("Clear", "Atkinson Hyperlegible", ClearColors, Atkinson, Atkinson, listOf(8, 12, 16, 16, 20))
}

val LocalHarnessColors = staticCompositionLocalOf { ClassicLightColors }

/** Shortcut for the current theme's colours inside composables. */
val harness: HarnessColors
  @Composable get() = LocalHarnessColors.current

/**
 * What's saved as the theme. PHONE and DAY_NIGHT follow the phone's light or dark mode; the rest are fixed.
 * The first three ids are the ones saved before the Voice Companion themes, so old choices still work.
 */
enum class ThemeChoice(val id: String, val label: String) {
  PHONE("phone", "Classic, like the phone"),
  LIGHT("light", "Classic light"),
  DARK("dark", "Classic dark"),
  MIDNIGHT("midnight", "Midnight"),
  PAPER("paper", "Paper"),
  TERMINAL("terminal", "Terminal"),
  CLEAR("clear", "Clear"),
  DAY_NIGHT("day_night", "Paper, or Midnight when the phone is dark");

  val followsPhone: Boolean get() = this == PHONE || this == DAY_NIGHT
  val isClassic: Boolean get() = this == PHONE || this == LIGHT || this == DARK

  /** The look this choice shows, given whether the phone is in dark mode. */
  fun look(phoneDark: Boolean): HarnessLook = when (this) {
    PHONE -> if (phoneDark) HarnessLooks.ClassicDark else HarnessLooks.ClassicLight
    LIGHT -> HarnessLooks.ClassicLight
    DARK -> HarnessLooks.ClassicDark
    MIDNIGHT -> HarnessLooks.Midnight
    PAPER -> HarnessLooks.Paper
    TERMINAL -> HarnessLooks.Terminal
    CLEAR -> HarnessLooks.Clear
    DAY_NIGHT -> if (phoneDark) HarnessLooks.Midnight else HarnessLooks.Paper
  }

  /** The same family with "Match phone's light / dark" switched on or off. */
  fun withFollowPhone(on: Boolean, phoneDark: Boolean): ThemeChoice = when {
    on -> if (isClassic) PHONE else DAY_NIGHT
    this == PHONE -> if (phoneDark) DARK else LIGHT
    this == DAY_NIGHT -> if (phoneDark) MIDNIGHT else PAPER
    else -> this
  }

  companion object {
    /** The fixed themes shown as cards in Settings, in order. */
    val cards = listOf(LIGHT, DARK, MIDNIGHT, PAPER, TERMINAL, CLEAR)

    fun byId(id: String?): ThemeChoice = entries.firstOrNull { it.id == id } ?: PHONE
  }
}

/** Text size on top of the phone's own font size setting. */
enum class TextSizeChoice(val id: String, val label: String, val scale: Float) {
  SMALL("small", "Small", 0.9f),
  MEDIUM("medium", "Medium", 1f),
  LARGE("large", "Large", 1.2f);

  companion object {
    fun byId(id: String?): TextSizeChoice = entries.firstOrNull { it.id == id } ?: MEDIUM
  }
}

private fun Typography.withFonts(heading: FontFamily, body: FontFamily) = copy(
  displayLarge = displayLarge.copy(fontFamily = heading),
  displayMedium = displayMedium.copy(fontFamily = heading),
  displaySmall = displaySmall.copy(fontFamily = heading),
  headlineLarge = headlineLarge.copy(fontFamily = heading),
  headlineMedium = headlineMedium.copy(fontFamily = heading),
  headlineSmall = headlineSmall.copy(fontFamily = heading),
  titleLarge = titleLarge.copy(fontFamily = heading),
  titleMedium = titleMedium.copy(fontFamily = heading),
  titleSmall = titleSmall.copy(fontFamily = heading),
  bodyLarge = bodyLarge.copy(fontFamily = body),
  bodyMedium = bodyMedium.copy(fontFamily = body),
  bodySmall = bodySmall.copy(fontFamily = body),
  labelLarge = labelLarge.copy(fontFamily = body),
  labelMedium = labelMedium.copy(fontFamily = body),
  labelSmall = labelSmall.copy(fontFamily = body),
)

@Composable
fun HarnessTheme(
  choice: ThemeChoice,
  textSize: TextSizeChoice = TextSizeChoice.MEDIUM,
  content: @Composable () -> Unit,
) {
  val look = choice.look(isSystemInDarkTheme())
  val c = look.colors
  val dark = c.isDark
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
  val base = Typography().withFonts(look.heading, look.body)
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
  val r = look.corners
  val shapes = Shapes(
    extraSmall = RoundedCornerShape(r[0].dp),
    small = RoundedCornerShape(r[1].dp),
    medium = RoundedCornerShape(r[2].dp),
    large = RoundedCornerShape(r[3].dp),
    extraLarge = RoundedCornerShape(r[4].dp),
  )
  // Text size scales every sp in the app, on top of the phone's own font size. Medium leaves the phone's
  // density untouched, so it looks exactly as before.
  val density = LocalDensity.current
  val scaled = if (textSize.scale == 1f) density else Density(density.density, density.fontScale * textSize.scale)
  CompositionLocalProvider(LocalHarnessColors provides c, LocalDensity provides scaled) {
    MaterialTheme(colorScheme = scheme, typography = typography, shapes = shapes, content = content)
  }
}
