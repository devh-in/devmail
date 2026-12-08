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
 * "Atelier" palette: warm paper and ink neutrals (60/30), a deep emerald accent, and a citron
 * highlight reserved for the one thing that matters on a screen (unread, compose, active state).
 */
private val BrandLightColors = lightColorScheme(
    primary = Color(0xFF0B5D4E), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD9F36B), onPrimaryContainer = Color(0xFF1A2300),
    secondary = Color(0xFF3E4A45), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4EAE3), onSecondaryContainer = Color(0xFF141C18),
    tertiary = Color(0xFFB4690E), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF6E2BE), onTertiaryContainer = Color(0xFF2B1800),
    background = Color(0xFFF5F3EE), onBackground = Color(0xFF141819),
    surface = Color(0xFFF5F3EE), onSurface = Color(0xFF141819),
    surfaceVariant = Color(0xFFE6E2D8), onSurfaceVariant = Color(0xFF545C58),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFBFAF7),
    surfaceContainer = Color(0xFFEFECE5), surfaceContainerHigh = Color(0xFFE8E4DB),
    surfaceContainerHighest = Color(0xFFE0DBD0),
    outline = Color(0xFF858C87), outlineVariant = Color(0xFFD9D5CA),
    inverseSurface = Color(0xFF141819), inverseOnSurface = Color(0xFFF5F3EE),
    error = Color(0xFFB3261E), onError = Color.White,
    errorContainer = Color(0xFFFADAD5), onErrorContainer = Color(0xFF410002),
)

private val BrandDarkColors = darkColorScheme(
    primary = Color(0xFF8FDCC4), onPrimary = Color(0xFF00382D),
    primaryContainer = Color(0xFFCDE95E), onPrimaryContainer = Color(0xFF1A2300),
    secondary = Color(0xFFB7C4BD), onSecondary = Color(0xFF1F2A25),
    secondaryContainer = Color(0xFF26302C), onSecondaryContainer = Color(0xFFDCE6E0),
    tertiary = Color(0xFFE8B96A), onTertiary = Color(0xFF402700),
    tertiaryContainer = Color(0xFF4A3000), onTertiaryContainer = Color(0xFFF6E2BE),
    background = Color(0xFF0C0F0E), onBackground = Color(0xFFE9ECE8),
    surface = Color(0xFF0C0F0E), onSurface = Color(0xFFE9ECE8),
    surfaceVariant = Color(0xFF2A312F), onSurfaceVariant = Color(0xFFA5AFAA),
    surfaceContainerLowest = Color(0xFF070908), surfaceContainerLow = Color(0xFF111514),
    surfaceContainer = Color(0xFF161B1A), surfaceContainerHigh = Color(0xFF1D2322),
    surfaceContainerHighest = Color(0xFF262D2B),
    outline = Color(0xFF7B8581), outlineVariant = Color(0xFF2B3230),
    inverseSurface = Color(0xFFE9ECE8), inverseOnSurface = Color(0xFF0C0F0E),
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
    /** Always-dark "ink" used by the floating dock and hero panels, in both themes. */
    val ink: Color = Color(0xFF101514),
    val onInk: Color = Color(0xFFEFF2EE),
    /** Citron highlight (unread markers, compose button, active dock pill). */
    val highlight: Color = Color(0xFFD9F36B),
    val onHighlight: Color = Color(0xFF1A2300),
)

private val LightExtendedColors = DevmailExtendedColors(onSurfaceMuted = LightOnSurfaceMuted)
private val DarkExtendedColors  = DevmailExtendedColors(onSurfaceMuted = DarkOnSurfaceMuted)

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
