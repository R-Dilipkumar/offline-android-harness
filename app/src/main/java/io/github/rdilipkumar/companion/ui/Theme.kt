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

/** The colours one look uses everywhere in the app. */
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

// Colours from each theme's published palette (all MIT licensed); the soft tints are mixed to match.
private val TerminalColors = HarnessColors(
  bg = Color(0xFF0B0F0C), surface = Color(0xFF111813), ink = Color(0xFFD7E4D9), ink2 = Color(0xFF7F9585),
  line = Color(0xFF1E2A22), accent = Color(0xFF5BE08A), onAccent = Color(0xFF0B0F0C), accentSoft = Color(0xFF15301F),
  heavy = Color(0xFFFFB454), heavySoft = Color(0xFF2E2414), good = Color(0xFF5BE08A), goodSoft = Color(0xFF15301F),
  core = Color(0xFF3A4A3F), free = Color(0xFF18221B), isDark = true,
)

/** GitHub's light theme (Primer). */
private val GitHubLightColors = HarnessColors(
  bg = Color(0xFFF6F8FA), surface = Color(0xFFFFFFFF), ink = Color(0xFF1F2328), ink2 = Color(0xFF59636E),
  line = Color(0xFFD1D9E0), accent = Color(0xFF0969DA), onAccent = Color(0xFFFFFFFF), accentSoft = Color(0xFFDDF4FF),
  heavy = Color(0xFFBC4C00), heavySoft = Color(0xFFFFF1E5), good = Color(0xFF1A7F37), goodSoft = Color(0xFFDAFBE1),
  core = Color(0xFF818B98), free = Color(0xFFEFF2F5), isDark = false,
)

/** Catppuccin Latte: soft pastels on a cool light grey. */
private val LatteColors = HarnessColors(
  bg = Color(0xFFE6E9EF), surface = Color(0xFFEFF1F5), ink = Color(0xFF4C4F69), ink2 = Color(0xFF6C6F85),
  line = Color(0xFFCCD0DA), accent = Color(0xFF8839EF), onAccent = Color(0xFFEFF1F5), accentSoft = Color(0xFFE4D8FA),
  heavy = Color(0xFFD20F39), heavySoft = Color(0xFFF7DCE2), good = Color(0xFF40A02B), goodSoft = Color(0xFFDCEED6),
  core = Color(0xFF9CA0B0), free = Color(0xFFDCE0E8), isDark = false,
)

/** Dracula: purple and pink on a grey-violet dark. */
private val DraculaColors = HarnessColors(
  bg = Color(0xFF282A36), surface = Color(0xFF343746), ink = Color(0xFFF8F8F2), ink2 = Color(0xFFA9B0D3),
  line = Color(0xFF44475A), accent = Color(0xFFBD93F9), onAccent = Color(0xFF282A36), accentSoft = Color(0xFF433C5E),
  heavy = Color(0xFFFF79C6), heavySoft = Color(0xFF4D2F45), good = Color(0xFF50FA7B), goodSoft = Color(0xFF26443A),
  core = Color(0xFF6272A4), free = Color(0xFF3B3D4F), isDark = true,
)

/** Tokyo Night: soft blue on deep navy. */
private val TokyoNightColors = HarnessColors(
  bg = Color(0xFF1A1B26), surface = Color(0xFF24283B), ink = Color(0xFFC0CAF5), ink2 = Color(0xFF9AA5CE),
  line = Color(0xFF3B4261), accent = Color(0xFF7AA2F7), onAccent = Color(0xFF1A1B26), accentSoft = Color(0xFF283457),
  heavy = Color(0xFFFF9E64), heavySoft = Color(0xFF3D2C27), good = Color(0xFF9ECE6A), goodSoft = Color(0xFF283326),
  core = Color(0xFF565F89), free = Color(0xFF292E42), isDark = true,
)

/** Gruvbox dark: warm yellow and orange on brown-black, retro. */
private val GruvboxColors = HarnessColors(
  bg = Color(0xFF282828), surface = Color(0xFF32302F), ink = Color(0xFFEBDBB2), ink2 = Color(0xFFA89984),
  line = Color(0xFF504945), accent = Color(0xFFFABD2F), onAccent = Color(0xFF282828), accentSoft = Color(0xFF4A3F1F),
  heavy = Color(0xFFFE8019), heavySoft = Color(0xFF4A3220), good = Color(0xFFB8BB26), goodSoft = Color(0xFF3A3A1C),
  core = Color(0xFF7C6F64), free = Color(0xFF3C3836), isDark = true,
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
  val Terminal = HarnessLook("Terminal", "JetBrains Mono", TerminalColors, JetBrainsMono, JetBrainsMono, listOf(4, 6, 6, 8, 8))
  val GitHubLight = HarnessLook("GitHub Light", "Phone's own font", GitHubLightColors, FontFamily.Default, FontFamily.Default, listOf(6, 8, 12, 12, 16))
  val Latte = HarnessLook("Catppuccin Latte", "Atkinson Hyperlegible", LatteColors, Atkinson, Atkinson, listOf(10, 16, 22, 26, 30))
  val Dracula = HarnessLook("Dracula", "Space Grotesk + Inter", DraculaColors, SpaceGrotesk, Inter, RoundCorners)
  val TokyoNight = HarnessLook("Tokyo Night", "Inter", TokyoNightColors, Inter, Inter, listOf(8, 12, 18, 22, 26))
  val Gruvbox = HarnessLook("Gruvbox", "Fraunces + Inter", GruvboxColors, Fraunces, Inter, listOf(2, 4, 6, 8, 10))
}

val LocalHarnessColors = staticCompositionLocalOf { TerminalColors }

/** Shortcut for the current theme's colours inside composables. */
val harness: HarnessColors
  @Composable get() = LocalHarnessColors.current

/** What's saved as the theme. FOLLOW_PHONE shows GitHub Light when the phone is light and Terminal when it's dark. */
enum class ThemeChoice(val id: String) {
  TERMINAL("terminal"),
  GITHUB_LIGHT("github_light"),
  LATTE("latte"),
  DRACULA("dracula"),
  TOKYO_NIGHT("tokyo_night"),
  GRUVBOX("gruvbox"),
  FOLLOW_PHONE("follow_phone");

  val followsPhone: Boolean get() = this == FOLLOW_PHONE

  /** The look this choice shows, given whether the phone is in dark mode. */
  fun look(phoneDark: Boolean): HarnessLook = when (this) {
    TERMINAL -> HarnessLooks.Terminal
    GITHUB_LIGHT -> HarnessLooks.GitHubLight
    LATTE -> HarnessLooks.Latte
    DRACULA -> HarnessLooks.Dracula
    TOKYO_NIGHT -> HarnessLooks.TokyoNight
    GRUVBOX -> HarnessLooks.Gruvbox
    FOLLOW_PHONE -> if (phoneDark) HarnessLooks.Terminal else HarnessLooks.GitHubLight
  }

  /** "Match phone's light / dark" switched on or off; switching off keeps the look that's showing. */
  fun withFollowPhone(on: Boolean, phoneDark: Boolean): ThemeChoice = when {
    on -> FOLLOW_PHONE
    this == FOLLOW_PHONE -> if (phoneDark) TERMINAL else GITHUB_LIGHT
    else -> this
  }

  companion object {
    /** The fixed themes shown as cards in Settings, in order. */
    val cards = listOf(TERMINAL, GITHUB_LIGHT, LATTE, DRACULA, TOKYO_NIGHT, GRUVBOX)

    /** Themes saved by earlier versions, mapped to the nearest one now. */
    private val earlier = mapOf(
      "phone" to FOLLOW_PHONE, "day_night" to FOLLOW_PHONE, "light" to GITHUB_LIGHT, "clear" to GITHUB_LIGHT,
      "paper" to LATTE, "dark" to TOKYO_NIGHT, "midnight" to TOKYO_NIGHT,
    )

    fun byId(id: String?): ThemeChoice = entries.firstOrNull { it.id == id } ?: earlier[id] ?: TERMINAL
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
