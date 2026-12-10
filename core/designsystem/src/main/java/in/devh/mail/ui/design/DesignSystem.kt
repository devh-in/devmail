package `in`.devh.mail.ui.design

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.devh.mail.core.designsystem.R

/** The app's two looks: Material 3 Expressive, and Shell (a black and white terminal). */
enum class DesignStyle(val label: String, val blurb: String) {
    MATERIAL("Material", "Material 3 Expressive: wallpaper or your own colour, light or dark"),
    SHELL("Shell", "A black and white terminal: every list is a log, every action is a key");

    companion object {
        /** Older installs stored DECK and DAY; both are Material now. */
        fun from(name: String?): DesignStyle = if (name.equals("SHELL", ignoreCase = true)) SHELL else MATERIAL
    }
}

val LocalDesignStyle = staticCompositionLocalOf { DesignStyle.MATERIAL }
val LocalDesignDark = staticCompositionLocalOf { false }

/**
 * Shell's palette. Black, white and greys only: [acc] is the ink itself, so prompts, selections
 * and primary actions stand out by weight, brackets and inversion, never by hue.
 */
data class DesignTokens(
    val bg: Color, val ink: Color, val dim: Color, val line: Color,
    val acc: Color, val accInk: Color,
    val dark: Boolean = false,
)

private fun c(hex: Long) = Color(0xFF000000 or hex)

fun designTokens(style: DesignStyle, dark: Boolean): DesignTokens =
    if (dark) DesignTokens(bg = c(0x0e0e0e), ink = c(0xebebeb), dim = c(0x9a9a9a), line = c(0x2c2c2c), acc = c(0xffffff), accInk = c(0x000000), dark = true)
    else DesignTokens(bg = c(0xffffff), ink = c(0x111111), dim = c(0x5c5c5c), line = c(0xdcdcdc), acc = c(0x000000), accInk = c(0xffffff))

// ── Fonts ────────────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalTextApi::class)
private fun variable(resId: Int, weights: IntRange = 400..800): FontFamily = FontFamily(
    weights.step(100).map { w ->
        Font(resId, FontWeight(w), FontStyle.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    }
)

val JetBrainsMono: FontFamily by lazy { variable(R.font.jetbrains_mono) }
val FamiljenGrotesk: FontFamily by lazy { variable(R.font.familjen_grotesk, 500..700) }
val PlexMono: FontFamily by lazy {
    FontFamily(Font(R.font.plex_mono_regular, FontWeight.Normal), Font(R.font.plex_mono_semibold, FontWeight.SemiBold), Font(R.font.plex_mono_semibold, FontWeight.Bold))
}

/** Display face (artboards' `.hd`) and body face for each style. */
fun displayFont(style: DesignStyle): FontFamily? = if (style == DesignStyle.SHELL) JetBrainsMono else null

fun bodyFont(style: DesignStyle): FontFamily? = if (style == DesignStyle.SHELL) JetBrainsMono else null

// ── Material mapping, so every screen (not just the bespoke ones) inherits the design ────────

/** Shell as a Material scheme, so plain Material components drawn inside Shell stay monochrome. */
fun designColorScheme(style: DesignStyle, dark: Boolean): ColorScheme {
    val t = designTokens(style, dark)
    val page = t.bg
    val tint = if (dark) Color.White else Color.Black
    val c1 = overlay(page, tint.copy(alpha = 0.04f))
    val c2 = overlay(page, tint.copy(alpha = 0.07f))
    val c3 = overlay(page, tint.copy(alpha = 0.10f))
    val c4 = overlay(page, tint.copy(alpha = 0.14f))
    val scheme = if (dark) darkColorScheme() else lightColorScheme()
    return scheme.copy(
        primary = t.acc, onPrimary = t.accInk,
        primaryContainer = c3, onPrimaryContainer = t.ink,
        secondary = t.ink, onSecondary = page,
        secondaryContainer = c3, onSecondaryContainer = t.ink,
        tertiary = t.ink, onTertiary = page,
        tertiaryContainer = c3, onTertiaryContainer = t.ink,
        background = page, onBackground = t.ink,
        surface = page, onSurface = t.ink,
        surfaceVariant = c3, onSurfaceVariant = t.dim,
        surfaceDim = page, surfaceBright = page,
        surfaceContainerLowest = page, surfaceContainerLow = c1, surfaceContainer = c2,
        surfaceContainerHigh = c3, surfaceContainerHighest = c4,
        outline = t.dim, outlineVariant = t.line,
        inverseSurface = t.ink, inverseOnSurface = page,
        inversePrimary = t.ink,
        surfaceTint = Color.Transparent,
        scrim = Color.Black,
        // No red in Shell: errors are ink, and read as errors by their "!" text.
        error = t.ink, onError = page,
        errorContainer = c3, onErrorContainer = t.ink,
    )
}

fun designShapes(style: DesignStyle): Shapes = if (style == DesignStyle.SHELL) Shapes(
    extraSmall = RoundedCornerShape(0.dp), small = RoundedCornerShape(0.dp), medium = RoundedCornerShape(0.dp),
    large = RoundedCornerShape(0.dp), largeIncreased = RoundedCornerShape(0.dp), extraLarge = RoundedCornerShape(0.dp),
    extraLargeIncreased = RoundedCornerShape(0.dp), extraExtraLarge = RoundedCornerShape(0.dp),
) else Shapes()

fun designTypography(style: DesignStyle): Typography {
    val head = displayFont(style) ?: return Typography()
    val body = bodyFont(style) ?: head
    val d = FontWeight.Bold
    fun h(size: Int, lh: Int, ls: Double) = TextStyle(fontFamily = head, fontWeight = d, fontSize = size.sp, lineHeight = lh.sp, letterSpacing = ls.sp)
    fun b(size: Int, lh: Int, w: FontWeight = FontWeight.Normal) = TextStyle(fontFamily = body, fontWeight = w, fontSize = size.sp, lineHeight = lh.sp)
    val tight = -0.03
    return Typography(
        displayLarge = h(57, 60, tight * 57), displayMedium = h(45, 48, tight * 45), displaySmall = h(36, 40, tight * 36),
        headlineLarge = h(32, 36, tight * 32), headlineMedium = h(28, 32, tight * 28), headlineSmall = h(24, 28, tight * 24),
        titleLarge = h(22, 26, tight * 22), titleMedium = b(16, 22, FontWeight.SemiBold), titleSmall = b(14, 20, FontWeight.SemiBold),
        bodyLarge = b(16, 24), bodyMedium = b(14, 20), bodySmall = b(12, 16),
        labelLarge = b(14, 20, FontWeight.SemiBold), labelMedium = b(12, 16, FontWeight.SemiBold), labelSmall = b(11, 16, FontWeight.SemiBold),
    )
}

private fun overlay(base: Color, over: Color): Color {
    val a = over.alpha
    return Color(
        red = over.red * a + base.red * (1 - a),
        green = over.green * a + base.green * (1 - a),
        blue = over.blue * a + base.blue * (1 - a),
        alpha = 1f,
    )
}
