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
private val BrandLightColors = lightColorScheme(
    primary = Color(0xFF2B3FD0), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFD9C6), onPrimaryContainer = Color(0xFF3A1200),
    secondary = Color(0xFF444A8C), onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE0FA), onSecondaryContainer = Color(0xFF0E1250),
    tertiary = Color(0xFFC2410C), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDBC9), onTertiaryContainer = Color(0xFF3A1200),
    background = Color(0xFFF3EEE4), onBackground = Color(0xFF14163A),
    surface = Color(0xFFF3EEE4), onSurface = Color(0xFF14163A),
    surfaceVariant = Color(0xFFE6DFCF), onSurfaceVariant = Color(0xFF4A4D6E),
    surfaceContainerLowest = Color(0xFFFBF8F1), surfaceContainerLow = Color(0xFFF7F2E8),
    surfaceContainer = Color(0xFFECE6D8), surfaceContainerHigh = Color(0xFFE4DDCC),
    surfaceContainerHighest = Color(0xFFDBD3BF),
    outline = Color(0xFF7C7F9C), outlineVariant = Color(0xFFD5CDB8),
    inverseSurface = Color(0xFF14163A), inverseOnSurface = Color(0xFFF3EEE4),
    error = Color(0xFFB3261E), onError = Color.White,
    errorContainer = Color(0xFFFADAD5), onErrorContainer = Color(0xFF410002),
)

private val BrandDarkColors = darkColorScheme(
    primary = Color(0xFF9DB0FF), onPrimary = Color(0xFF0A1060),
    primaryContainer = Color(0xFF5A2410), onPrimaryContainer = Color(0xFFFFD9C6),
    secondary = Color(0xFFB8BEF0), onSecondary = Color(0xFF1B2060),
    secondaryContainer = Color(0xFF2A3070), onSecondaryContainer = Color(0xFFDCE0FA),
    tertiary = Color(0xFFFF9B6B), onTertiary = Color(0xFF4A1700),
    tertiaryContainer = Color(0xFF6B2A0C), onTertiaryContainer = Color(0xFFFFDBC9),
    background = Color(0xFF0E1020), onBackground = Color(0xFFF1ECE0),
    surface = Color(0xFF0E1020), onSurface = Color(0xFFF1ECE0),
    surfaceVariant = Color(0xFF2A2F5C), onSurfaceVariant = Color(0xFFA9ACCB),
    surfaceContainerLowest = Color(0xFF090A16), surfaceContainerLow = Color(0xFF12142A),
    surfaceContainer = Color(0xFF181B36), surfaceContainerHigh = Color(0xFF20244A),
    surfaceContainerHighest = Color(0xFF2A2F5C),
    outline = Color(0xFF7E82A6), outlineVariant = Color(0xFF2C3060),
    inverseSurface = Color(0xFFF1ECE0), inverseOnSurface = Color(0xFF0E1020),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF8C1D18), onErrorContainer = Color(0xFFFADAD5),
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


/** Extra tokens Material3's ColorScheme doesn't have a slot for. */
data class DevmailExtendedColors(
    val onSurfaceMuted: Color,
    /** Spot ink one (blue), filled: selection bars, hero panels. */
    val ink: Color = Color(0xFF2B3FD0),
    val onInk: Color = Color(0xFFFBF8F1),
    /** Spot ink two (fluorescent orange): unread, the primary action, the active destination. */
    val highlight: Color = Color(0xFFFF6B35),
    val onHighlight: Color = Color(0xFF14163A),
    /** Where the two inks overprint. */
    val overprint: Color = Color(0xFF5A2D8F),
)

private val LightExtendedColors = DevmailExtendedColors(onSurfaceMuted = Color(0xFF55587A))
private val DarkExtendedColors  = DevmailExtendedColors(
    onSurfaceMuted = Color(0xFFA9ACCB),
    ink = Color(0xFF3446E0), onInk = Color(0xFFF1ECE0),
    highlight = Color(0xFFFF7A45), onHighlight = Color(0xFF14163A),
    overprint = Color(0xFF8A5CD6),
)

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
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        "LIGHT" -> false
        "DARK"  -> true
        else    -> isSystemInDarkTheme()
    }
    val colorScheme = when {
        monochrome -> if (darkTheme) DarkColors else LightColors
        dynamicColor && Build.VERSION.SDK_INT >= 31 -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        else -> if (darkTheme) BrandDarkColors else BrandLightColors
    }
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors
    val typography = if (useSystemFont) SystemTypography else AppTypography
    val shapes = getDevmailShapes(cornerStyle)

    CompositionLocalProvider(
        LocalDevmailExtendedColors provides extendedColors,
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
