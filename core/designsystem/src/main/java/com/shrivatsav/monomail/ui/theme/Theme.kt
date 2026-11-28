package com.shrivatsav.monomail.ui.theme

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


/** Devmail brand palette: teal accent matching the mail.devh.in webmail. */
private val BrandLightColors = lightColorScheme(
    primary = Color(0xFF0F766E), onPrimary = Color.White,
    primaryContainer = Color(0xFFCCEFEA), onPrimaryContainer = Color(0xFF00201D),
    secondary = Color(0xFF4A6360), onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCE8E4), onSecondaryContainer = Color(0xFF05201E),
    tertiary = Color(0xFF456179), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCCE5FF), onTertiaryContainer = Color(0xFF001E31),
    background = Color(0xFFF7FAF9), onBackground = Color(0xFF161D1C),
    surface = Color(0xFFF7FAF9), onSurface = Color(0xFF161D1C),
    surfaceVariant = Color(0xFFDAE5E2), onSurfaceVariant = Color(0xFF3F4947),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF1F5F4),
    surfaceContainer = Color(0xFFEBF0EF), surfaceContainerHigh = Color(0xFFE5EAE9),
    surfaceContainerHighest = Color(0xFFDFE4E3),
    outline = Color(0xFF6F7977), outlineVariant = Color(0xFFBEC9C6),
    error = Color(0xFFBA1A1A), onError = Color.White,
    errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
)

private val BrandDarkColors = darkColorScheme(
    primary = Color(0xFF5ED6C8), onPrimary = Color(0xFF003733),
    primaryContainer = Color(0xFF00504A), onPrimaryContainer = Color(0xFF9CF2E6),
    secondary = Color(0xFFB1CCC8), onSecondary = Color(0xFF1C3532),
    secondaryContainer = Color(0xFF324B48), onSecondaryContainer = Color(0xFFCCE8E4),
    tertiary = Color(0xFFADCAE6), onTertiary = Color(0xFF153349),
    tertiaryContainer = Color(0xFF2D4961), onTertiaryContainer = Color(0xFFCCE5FF),
    background = Color(0xFF0A0F0E), onBackground = Color(0xFFDDE5E3),
    surface = Color(0xFF0A0F0E), onSurface = Color(0xFFDDE5E3),
    surfaceVariant = Color(0xFF3F4947), onSurfaceVariant = Color(0xFFBEC9C6),
    surfaceContainerLowest = Color(0xFF050808), surfaceContainerLow = Color(0xFF111716),
    surfaceContainer = Color(0xFF151B1A), surfaceContainerHigh = Color(0xFF1F2524),
    surfaceContainerHighest = Color(0xFF2A302F),
    outline = Color(0xFF889391), outlineVariant = Color(0xFF3F4947),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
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
data class MonoMailExtendedColors(
    val onSurfaceMuted: Color,
)

private val LightExtendedColors = MonoMailExtendedColors(onSurfaceMuted = LightOnSurfaceMuted)
private val DarkExtendedColors  = MonoMailExtendedColors(onSurfaceMuted = DarkOnSurfaceMuted)

val LocalMonoMailExtendedColors = staticCompositionLocalOf { LightExtendedColors }

/** Access via `MonoMailTheme.extendedColors.onSurfaceMuted` inside composables. */
object MonoMailTheme {
    val extendedColors: MonoMailExtendedColors
        @Composable get() = LocalMonoMailExtendedColors.current
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MonoMailTheme(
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
    val shapes = getMonoMailShapes(cornerStyle)

    CompositionLocalProvider(
        LocalMonoMailExtendedColors provides extendedColors,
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
