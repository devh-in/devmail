package `in`.devh.mail.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val LightColors = lightColorScheme(
    primary                = Black,
    onPrimary              = White,
    primaryContainer       = Black,
    onPrimaryContainer     = White,
    secondary              = Black,
    onSecondary            = White,
    secondaryContainer     = LightSurfaceContainer,
    onSecondaryContainer   = Black,
    tertiary               = Black,
    onTertiary             = White,
    tertiaryContainer      = LightSurfaceContainerHigh,
    onTertiaryContainer    = Black,
    background             = LightBackground,
    onBackground           = Black,
    surface                = LightSurface,
    onSurface              = Black,
    surfaceVariant         = LightSurfaceContainer,
    onSurfaceVariant       = Black,
    surfaceContainer       = LightSurfaceContainer,
    surfaceContainerHigh   = LightSurfaceContainerHigh,
    surfaceContainerHighest= Color(0xFFE0E0E0),
    surfaceContainerLow    = Color(0xFFF6F6F6),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceBright          = Color(0xFFFFFFFF),
    surfaceDim             = Color(0xFFE8E8E8),
    surfaceTint            = Color.Transparent,
    outline                = Black,
    outlineVariant         = LightOutlineVariant,
    inverseSurface         = Black,
    inverseOnSurface       = White,
    scrim                  = Black,
    error                  = Black,
    onError                = White,
    errorContainer         = LightSurfaceContainerHigh,
    onErrorContainer       = Black,
)


/**
 * Two-spot print palette. Paper stock, a deep blue ink and a fluorescent orange ink; where the two
 * inks overlap they make a third colour. Blue carries structure and actions, orange marks state.
 */
/** Fallback scheme (violet seed, expressive chroma) used when dynamic colour is off or unavailable. */
private val BrandLightColors = lightColorScheme(
primary = Color(0xFF6552BF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE8DEFE),
    onPrimaryContainer = Color(0xFF000F6C),
    secondary = Color(0xFF63597C),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE8DEFE),
    onSecondaryContainer = Color(0xFF221B39),
    tertiary = Color(0xFFAB3674),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFED8E8),
    onTertiaryContainer = Color(0xFF450029),
    error = Color(0xFFBF002C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEDAD7),
    onErrorContainer = Color(0xFF490005),
    background = Color(0xFFFAF8FF),
    onBackground = Color(0xFF1C1B20),
    surface = Color(0xFFFAF8FF),
    onSurface = Color(0xFF1C1B20),
    surfaceVariant = Color(0xFFE5E0EF),
    onSurfaceVariant = Color(0xFF494551),
    outline = Color(0xFF797582),
    outlineVariant = Color(0xFFC9C4D3),
    inverseSurface = Color(0xFF312F35),
    inverseOnSurface = Color(0xFFF2F0F7),
    inversePrimary = Color(0xFFCFBCFF),
    surfaceDim = Color(0xFFDBD9E0),
    surfaceBright = Color(0xFFFAF8FF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F2FA),
    surfaceContainer = Color(0xFFEFEDF4),
    surfaceContainerHigh = Color(0xFFE9E7EE),
    surfaceContainerHighest = Color(0xFFE4E1E9)
)

private val BrandDarkColors = darkColorScheme(
primary = Color(0xFFCFBCFF),
    onPrimary = Color(0xFF221F84),
    primaryContainer = Color(0xFF42359E),
    onPrimaryContainer = Color(0xFFE8DEFE),
    secondary = Color(0xFFCDC0E9),
    onSecondary = Color(0xFF332B4B),
    secondaryContainer = Color(0xFF4B4263),
    onSecondaryContainer = Color(0xFFE8DEFE),
    tertiary = Color(0xFFFFAFD3),
    onTertiary = Color(0xFF64003D),
    tertiaryContainer = Color(0xFF890C57),
    onTertiaryContainer = Color(0xFFFED8E8),
    error = Color(0xFFFFB3AE),
    onError = Color(0xFF680013),
    errorContainer = Color(0xFF930020),
    onErrorContainer = Color(0xFFFEDAD7),
    background = Color(0xFF141218),
    onBackground = Color(0xFFE4E1E9),
    surface = Color(0xFF141218),
    onSurface = Color(0xFFE4E1E9),
    surfaceVariant = Color(0xFF494551),
    onSurfaceVariant = Color(0xFFC9C4D3),
    outline = Color(0xFF938F9C),
    outlineVariant = Color(0xFF494551),
    inverseSurface = Color(0xFFE4E1E9),
    inverseOnSurface = Color(0xFF312F35),
    inversePrimary = Color(0xFF5F4DBA),
    surfaceDim = Color(0xFF141218),
    surfaceBright = Color(0xFF3A383E),
    surfaceContainerLowest = Color(0xFF100D14),
    surfaceContainerLow = Color(0xFF1C1B20),
    surfaceContainer = Color(0xFF201F24),
    surfaceContainerHigh = Color(0xFF2B292F),
    surfaceContainerHighest = Color(0xFF36343A)
)

private val DarkColors = darkColorScheme(
    primary                = White,
    onPrimary              = Black,
    primaryContainer       = White,
    onPrimaryContainer     = Black,
    secondary              = White,
    onSecondary            = Black,
    secondaryContainer     = DarkSurfaceContainer,
    onSecondaryContainer   = White,
    tertiary               = White,
    onTertiary             = Black,
    tertiaryContainer      = DarkSurfaceContainerHigh,
    onTertiaryContainer    = White,
    background             = DarkBackground,
    onBackground           = White,
    surface                = DarkSurface,
    onSurface              = White,
    surfaceVariant         = DarkSurfaceContainer,
    onSurfaceVariant       = White,
    surfaceContainer       = DarkSurfaceContainer,
    surfaceContainerHigh   = DarkSurfaceContainerHigh,
    surfaceContainerHighest= Color(0xFF242424),
    surfaceContainerLow    = Color(0xFF0F0F0F),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceBright          = Color(0xFF2A2A2A),
    surfaceDim             = Color(0xFF0A0A0A),
    surfaceTint            = Color.Transparent,
    outline                = White,
    outlineVariant         = DarkOutlineVariant,
    inverseSurface         = White,
    inverseOnSurface       = Black,
    scrim                  = Black,
    error                  = White,
    onError                = Black,
    errorContainer         = DarkSurfaceContainerHigh,
    onErrorContainer       = White,
)


/**
 * Tokens Material3's ColorScheme has no slot for. They are derived from the active scheme,
 * so they follow dynamic colour (wallpaper) as well as the fallback scheme, in light and dark.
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
)

private fun extendedFrom(c: androidx.compose.material3.ColorScheme) = DevmailExtendedColors(
    onSurfaceMuted = c.onSurfaceVariant,
    ink = c.primary, onInk = c.onPrimary,
    highlight = c.tertiaryContainer, onHighlight = c.onTertiaryContainer,
    overprint = c.tertiary,
)

private val LightExtendedColors = extendedFrom(BrandLightColors)

val LocalDevmailExtendedColors = staticCompositionLocalOf { LightExtendedColors }

/** Access via `DevmailTheme.extendedColors.onSurfaceMuted` inside composables. */
object DevmailTheme {
    val extendedColors: DevmailExtendedColors
        @Composable get() = LocalDevmailExtendedColors.current
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DevmailTheme(
    themeMode: String = "SYSTEM",
    useSystemFont: Boolean = false,
    cornerStyle: String = "ROUNDED",
    monochrome: Boolean = false,
    dynamicColor: Boolean = true,
    designStyle: `in`.devh.mail.ui.design.DesignStyle = `in`.devh.mail.ui.design.DesignStyle.MATERIAL,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        "LIGHT" -> false
        "DARK"  -> true
        else    -> isSystemInDarkTheme()
    }
    val styled = designStyle != `in`.devh.mail.ui.design.DesignStyle.MATERIAL
    val colorScheme = when {
        styled -> `in`.devh.mail.ui.design.designColorScheme(designStyle, darkTheme)
        monochrome -> if (darkTheme) DarkColors else LightColors
        dynamicColor && Build.VERSION.SDK_INT >= 31 -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        else -> if (darkTheme) BrandDarkColors else BrandLightColors
    }
    val extendedColors = extendedFrom(colorScheme)
    val typography = if (styled) `in`.devh.mail.ui.design.designTypography(designStyle) else if (useSystemFont) SystemTypography else AppTypography
    val shapes = if (styled) `in`.devh.mail.ui.design.designShapes(designStyle) else getDevmailShapes(cornerStyle)

    CompositionLocalProvider(
        LocalDevmailExtendedColors provides extendedColors,
        `in`.devh.mail.ui.design.LocalDesignStyle provides designStyle,
        `in`.devh.mail.ui.design.LocalDesignDark provides darkTheme,
        LocalCornerStyle provides cornerStyle
    ) {
        MaterialExpressiveTheme(
            colorScheme  = colorScheme,
            typography   = typography,
            shapes       = shapes,
            motionScheme = MotionScheme.expressive(),
            content      = content
        )
    }
}
