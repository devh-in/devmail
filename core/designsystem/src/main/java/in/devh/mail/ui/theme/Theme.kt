package `in`.devh.mail.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme
import com.materialkolor.dynamiccolor.ColorSpec
import `in`.devh.mail.ui.design.DesignStyle

/**
 * Everything that decides how the app looks. One per account (see ThemeStore); the active
 * account's is applied at the root, and screens that must be dark (calls, the image viewer)
 * re-apply it with [mode] forced to dark through [DevmailDarkTheme].
 *
 * Shell ignores [amoled], [dynamic] and [seed]: it is black, white and greys only.
 */
@Immutable
data class ThemeConfig(
    val style: DesignStyle = DesignStyle.MATERIAL,
    /** SYSTEM, LIGHT or DARK. */
    val mode: String = "SYSTEM",
    val amoled: Boolean = false,
    val dynamic: Boolean = true,
    val seed: Color = DefaultSeed,
    val systemFont: Boolean = false,
    /** Material only: liquid-glass floating bottom bar. */
    val glass: Boolean = false,
    /** `devh` or `nova`: which liquid-glass bar. */
    val glassStyle: String = "devh",
    /** Material bottom bar destinations, `mail` first, at most five. */
    val nav: List<String> = listOf("mail", "chat", "meet"),
)

val DefaultSeed = Color(0xFF6750A4)

/** Seeds offered by the colour picker (the first is the devh default). */
val SeedPresets: List<Color> = listOf(
    Color(0xFF6750A4), Color(0xFF0061A4), Color(0xFF006A6A), Color(0xFF386A20),
    Color(0xFF8B5000), Color(0xFFB3261E), Color(0xFF984061), Color(0xFF5D5F5F),
)

val LocalThemeConfig = staticCompositionLocalOf { ThemeConfig() }

/**
 * Tokens Material3's ColorScheme has no slot for. Derived from the active scheme, so they
 * follow wallpaper colour, the chosen seed and Shell alike.
 */
data class DevmailExtendedColors(
    val onSurfaceMuted: Color,
    /** A strong, filled surface for selection bars and hero panels. */
    val ink: Color,
    val onInk: Color,
    /** The accent used for unread state and emphasis. */
    val highlight: Color,
    val onHighlight: Color,
    val overprint: Color,
    /** "Online" / "accepted": green in Material, ink in Shell. */
    val positive: Color,
    /** "Maybe" / "pending": amber in Material, dim ink in Shell. */
    val caution: Color,
)

private fun extendedFrom(c: ColorScheme, shell: Boolean, dark: Boolean) = DevmailExtendedColors(
    onSurfaceMuted = c.onSurfaceVariant,
    ink = c.primary, onInk = c.onPrimary,
    highlight = c.tertiaryContainer, onHighlight = c.onTertiaryContainer,
    overprint = c.tertiary,
    positive = if (shell) c.onSurface else if (dark) Color(0xFF6DD58C) else Color(0xFF146C2E),
    caution = if (shell) c.onSurfaceVariant else if (dark) Color(0xFFFFB95C) else Color(0xFF8A5100),
)

val LocalDevmailExtendedColors = staticCompositionLocalOf {
    DevmailExtendedColors(Color.Gray, Color.Black, Color.White, Color.LightGray, Color.Black, Color.Black, Color(0xFF146C2E), Color(0xFF8A5100))
}

/** Access via `DevmailTheme.extendedColors.onSurfaceMuted` inside composables. */
object DevmailTheme {
    val extendedColors: DevmailExtendedColors
        @Composable get() = LocalDevmailExtendedColors.current
}

/** Dark surfaces taken to pure black, containers stepped up from it, so OLED pixels switch off. */
fun ColorScheme.amoled(): ColorScheme {
    val k = Color.Black
    return copy(
        background = k, surface = k, surfaceDim = k, surfaceContainerLowest = k,
        // Containers stay clearly lifted off the black so cards and segmented lists still read.
        surfaceContainerLow = lerp(surfaceContainerLow, k, 0.5f),
        surfaceContainer = lerp(surfaceContainer, k, 0.3f),
        surfaceContainerHigh = lerp(surfaceContainerHigh, k, 0.18f),
        surfaceContainerHighest = lerp(surfaceContainerHighest, k, 0.1f),
        surfaceBright = lerp(surfaceBright, k, 0.2f),
        surfaceVariant = lerp(surfaceVariant, k, 0.35f),
        inverseOnSurface = k,
    )
}

/** The Material scheme for [config]: wallpaper colours, or generated from the seed (M3 2025 spec). */
@Composable
fun materialScheme(config: ThemeConfig, dark: Boolean): ColorScheme {
    val context = LocalContext.current
    val wallpaper = config.dynamic && Build.VERSION.SDK_INT >= 31
    val base = if (wallpaper) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else remember(config.seed, dark) {
        dynamicColorScheme(seedColor = config.seed, isDark = dark, isAmoled = false, style = PaletteStyle.Vibrant, specVersion = ColorSpec.SpecVersion.SPEC_2025)
    }
    return if (dark && config.amoled) base.amoled() else base
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DevmailTheme(
    config: ThemeConfig = LocalThemeConfig.current,
    content: @Composable () -> Unit
) {
    val dark = when (config.mode.uppercase()) {
        "LIGHT" -> false
        "DARK" -> true
        else -> isSystemInDarkTheme()
    }
    val shell = config.style == DesignStyle.SHELL
    val colorScheme = if (shell) `in`.devh.mail.ui.design.designColorScheme(DesignStyle.SHELL, dark) else materialScheme(config, dark)
    val typography = if (shell) `in`.devh.mail.ui.design.designTypography(DesignStyle.SHELL) else if (config.systemFont) SystemTypography else AppTypography
    val shapes = if (shell) `in`.devh.mail.ui.design.designShapes(DesignStyle.SHELL) else getDevmailShapes("ROUNDED")

    CompositionLocalProvider(
        LocalThemeConfig provides config,
        LocalDevmailExtendedColors provides extendedFrom(colorScheme, shell, dark),
        `in`.devh.mail.ui.design.LocalDesignStyle provides config.style,
        `in`.devh.mail.ui.design.LocalDesignDark provides dark,
        LocalCornerStyle provides "ROUNDED",
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = shapes,
            motionScheme = MotionScheme.expressive(),
            content = content
        )
    }
}

/** The current theme with dark mode forced: for calls and media viewers. Keeps style, seed and AMOLED. */
@Composable
fun DevmailDarkTheme(content: @Composable () -> Unit) =
    DevmailTheme(LocalThemeConfig.current.copy(mode = "DARK"), content)
