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

/** The app's selectable designs. MATERIAL is the Material 3 Expressive design; the others are the four directions. */
enum class DesignStyle(val label: String, val blurb: String) {
    MATERIAL("Material", "Material 3 Expressive with wallpaper colour"),
    SHELL("Shell", "Mail as a terminal session: every list is a log, every action is a key"),
    DECK("Deck", "One mail at a time, as a card: swipe it away, snooze it up, answer it right"),
    DAY("Day", "Mail on a clock: today as a timeline, and every action asks when"),
    SLAB("Slab", "Raw and loud: solid blocks, hard edges, type does the work");

    companion object {
        fun from(name: String?): DesignStyle = entries.firstOrNull { it.name == name } ?: SHELL
    }
}

val LocalDesignStyle = staticCompositionLocalOf { DesignStyle.MATERIAL }
val LocalDesignDark = staticCompositionLocalOf { false }

/** Every colour the four artboards use, per style and mode. Names follow the artboards' own tokens. */
data class DesignTokens(
    val bg: Color, val ink: Color, val dim: Color, val line: Color,
    val acc: Color, val accInk: Color,
    // Deck
    val onBg: Color = ink, val onBgDim: Color = dim,
    val card: Color = bg, val card2: Color = bg, val card3: Color = bg,
    val tag: Color = acc, val tagInk: Color = accInk, val cam: Color = bg,
    // Day
    val soft: Color = line, val ev: Color = acc, val evInk: Color = accInk,
    val dark: Boolean = false,
)

private fun c(hex: Long) = Color(0xFF000000 or hex)

fun designTokens(style: DesignStyle, dark: Boolean): DesignTokens = when (style) {
    DesignStyle.SHELL -> if (dark)
        DesignTokens(bg = c(0x0f1113), ink = c(0xe6e8e6), dim = c(0x8d9592), line = c(0x262b2e), acc = c(0x9fb6ff), accInk = c(0x0b0f1f), dark = true)
    else DesignTokens(bg = c(0xffffff), ink = c(0x101214), dim = c(0x5b6266), line = c(0xdfe2e3), acc = c(0x1d3fff), accInk = c(0xffffff))
    DesignStyle.DECK -> if (dark)
        DesignTokens(bg = c(0x141833), ink = c(0xeef0ff), dim = c(0xa3a9cf), line = c(0x363c66), acc = c(0xffd84d), accInk = c(0x1a1500),
            onBg = c(0xeef0ff), onBgDim = c(0xa9afd6), card = c(0x1f2445), card2 = c(0x2a3060), card3 = c(0x353c78),
            tag = c(0xffd84d), tagInk = c(0x1a1500), cam = c(0x0c0f22), dark = true)
    else DesignTokens(bg = c(0x2433f0), ink = c(0x0d0f1c), dim = c(0x565b74), line = c(0xe1e3ee), acc = c(0x2433f0), accInk = c(0xffffff),
        onBg = c(0xffffff), onBgDim = c(0xdfe2ff), card = c(0xffffff), card2 = c(0xc9cdff), card3 = c(0x8f97ff),
        tag = c(0xffd84d), tagInk = c(0x1a1500), cam = c(0xe9ebf7))
    DesignStyle.DAY -> if (dark)
        DesignTokens(bg = c(0x0d100f), ink = c(0xeef1ef), dim = c(0x929b98), line = c(0x232a28), acc = c(0xff7043), accInk = c(0x1c0700),
            soft = c(0x171c1a), ev = c(0x1f8a5b), evInk = c(0xf2fff8), dark = true)
    else DesignTokens(bg = c(0xffffff), ink = c(0x0f1412), dim = c(0x596260), line = c(0xe6eae9), acc = c(0xe8460f), accInk = c(0xffffff),
        soft = c(0xf2f4f3), ev = c(0x0d6b45), evInk = c(0xffffff))
    DesignStyle.SLAB -> if (dark)
        DesignTokens(bg = c(0x000000), ink = c(0xffffff), dim = c(0xa6a6a6), line = c(0xffffff), acc = c(0xffe600), accInk = c(0x000000), dark = true)
    else DesignTokens(bg = c(0xffffff), ink = c(0x000000), dim = c(0x4d4d4d), line = c(0x000000), acc = c(0xffe600), accInk = c(0x000000))
    DesignStyle.MATERIAL -> DesignTokens(bg = Color.White, ink = Color.Black, dim = Color.Gray, line = Color.LightGray, acc = Color.Blue, accInk = Color.White)
}

// ── Fonts ────────────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalTextApi::class)
private fun variable(resId: Int, weights: IntRange = 400..800): FontFamily = FontFamily(
    weights.step(100).map { w ->
        Font(resId, FontWeight(w), FontStyle.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    }
)

val JetBrainsMono: FontFamily by lazy { variable(R.font.jetbrains_mono) }
val SpaceGrotesk: FontFamily by lazy { variable(R.font.space_grotesk, 500..700) }
val InterFamily: FontFamily by lazy { variable(R.font.inter, 400..700) }
val InstrumentSans: FontFamily by lazy { variable(R.font.instrument_sans, 400..700) }
val FamiljenGrotesk: FontFamily by lazy { variable(R.font.familjen_grotesk, 500..700) }
val PlexMono: FontFamily by lazy {
    FontFamily(Font(R.font.plex_mono_regular, FontWeight.Normal), Font(R.font.plex_mono_semibold, FontWeight.SemiBold), Font(R.font.plex_mono_semibold, FontWeight.Bold))
}

/** Display face (artboards' `.hd`) and body face for each style. */
fun displayFont(style: DesignStyle): FontFamily? = when (style) {
    DesignStyle.SHELL -> JetBrainsMono
    DesignStyle.DECK -> SpaceGrotesk
    DesignStyle.DAY -> InstrumentSans
    DesignStyle.SLAB -> FamiljenGrotesk
    DesignStyle.MATERIAL -> null
}

fun bodyFont(style: DesignStyle): FontFamily? = when (style) {
    DesignStyle.SHELL -> JetBrainsMono
    DesignStyle.DECK -> InterFamily
    DesignStyle.DAY -> InstrumentSans
    DesignStyle.SLAB -> FamiljenGrotesk
    DesignStyle.MATERIAL -> null
}

// ── Material mapping, so every screen (not just the bespoke ones) inherits the design ────────

fun designColorScheme(style: DesignStyle, dark: Boolean): ColorScheme {
    val t = designTokens(style, dark)
    // Deck's page is the white (or navy) card; its blue and yellow are accents.
    val page = if (style == DesignStyle.DECK) t.card else t.bg
    val primary = when (style) {
        DesignStyle.DECK -> if (dark) t.card3 else t.bg
        DesignStyle.SLAB -> t.ink
        else -> t.acc
    }
    val onPrimary = when (style) {
        DesignStyle.DECK -> if (dark) t.ink else Color.White
        DesignStyle.SLAB -> t.bg
        else -> t.accInk
    }
    val tint = if (dark) Color.White else Color.Black
    val c1 = overlay(page, tint.copy(alpha = 0.04f))
    val c2 = overlay(page, tint.copy(alpha = 0.07f))
    val c3 = overlay(page, tint.copy(alpha = 0.10f))
    val c4 = overlay(page, tint.copy(alpha = 0.14f))
    val scheme = if (dark) darkColorScheme() else lightColorScheme()
    return scheme.copy(
        primary = primary, onPrimary = onPrimary,
        primaryContainer = if (style == DesignStyle.SLAB) t.acc else if (style == DesignStyle.DECK) t.tag else c3,
        onPrimaryContainer = if (style == DesignStyle.SLAB) t.accInk else if (style == DesignStyle.DECK) t.tagInk else t.ink,
        secondary = t.acc, onSecondary = t.accInk,
        secondaryContainer = if (style == DesignStyle.DAY) t.ev else c3,
        onSecondaryContainer = if (style == DesignStyle.DAY) t.evInk else t.ink,
        tertiary = t.acc, onTertiary = t.accInk,
        tertiaryContainer = if (style == DesignStyle.SLAB) t.acc else c3,
        onTertiaryContainer = if (style == DesignStyle.SLAB) t.accInk else t.ink,
        background = page, onBackground = t.ink,
        surface = page, onSurface = t.ink,
        surfaceVariant = c3, onSurfaceVariant = t.dim,
        surfaceDim = page, surfaceBright = page,
        surfaceContainerLowest = page, surfaceContainerLow = c1, surfaceContainer = c2,
        surfaceContainerHigh = c3, surfaceContainerHighest = c4,
        outline = if (style == DesignStyle.SLAB) t.ink else t.dim,
        outlineVariant = t.line,
        inverseSurface = t.ink, inverseOnSurface = page,
        inversePrimary = t.acc,
        surfaceTint = Color.Transparent,
        scrim = Color.Black,
        error = if (dark) Color(0xFFFF8A80) else Color(0xFFB3261E), onError = if (dark) Color(0xFF3A0000) else Color.White,
        errorContainer = if (dark) Color(0xFF5A1A17) else Color(0xFFFADAD5), onErrorContainer = if (dark) Color(0xFFFADAD5) else Color(0xFF410002),
    )
}

fun designShapes(style: DesignStyle): Shapes = when (style) {
    DesignStyle.SHELL, DesignStyle.SLAB -> Shapes(
        extraSmall = RoundedCornerShape(0.dp), small = RoundedCornerShape(0.dp), medium = RoundedCornerShape(0.dp),
        large = RoundedCornerShape(0.dp), extraLarge = RoundedCornerShape(0.dp),
    )
    DesignStyle.DECK -> Shapes(
        extraSmall = RoundedCornerShape(10.dp), small = RoundedCornerShape(14.dp), medium = RoundedCornerShape(22.dp),
        large = RoundedCornerShape(28.dp), extraLarge = RoundedCornerShape(34.dp),
    )
    DesignStyle.DAY -> Shapes(
        extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(14.dp), medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(26.dp), extraLarge = RoundedCornerShape(30.dp),
    )
    DesignStyle.MATERIAL -> Shapes()
}

fun designTypography(style: DesignStyle): Typography {
    val head = displayFont(style) ?: return Typography()
    val body = bodyFont(style) ?: head
    val d = FontWeight.Bold
    fun h(size: Int, lh: Int, ls: Double) = TextStyle(fontFamily = head, fontWeight = d, fontSize = size.sp, lineHeight = lh.sp, letterSpacing = ls.sp)
    fun b(size: Int, lh: Int, w: FontWeight = FontWeight.Normal) = TextStyle(fontFamily = body, fontWeight = w, fontSize = size.sp, lineHeight = lh.sp)
    val tight = when (style) { DesignStyle.SLAB -> -0.04; DesignStyle.SHELL -> -0.03; else -> -0.03 }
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
