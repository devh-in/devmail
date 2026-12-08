package `in`.devh.mail.ui.theme
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private fun systemTextStyle() = TextStyle(fontFamily = FontFamily.Default)

/** Heavy square grotesque for titles: the poster voice. Same variable font, wght 700-900, ROND 0. */
val EditorialFamily: FontFamily get() = GoogleSansFamily

val AppTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = EditorialFamily,
        fontWeight = FontWeight.W500,
        fontSize = 57.sp,
        lineHeight = 64.sp,
        letterSpacing = (-0.25).sp
    ),
    displayMedium = TextStyle(
        fontFamily = EditorialFamily,
        fontWeight = FontWeight.W800,
        fontSize = 45.sp,
        lineHeight = 52.sp,
        letterSpacing = -0.2.sp
    ),
    displaySmall = TextStyle(
        fontFamily = EditorialFamily,
        fontWeight = FontWeight.W800,
        fontSize = 36.sp,
        lineHeight = 44.sp,
        letterSpacing = -0.2.sp
    ),
    headlineLarge = TextStyle(
        fontFamily = EditorialFamily,
        fontWeight = FontWeight.W800,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = -0.2.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = EditorialFamily,
        fontWeight = FontWeight.W800,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = -0.2.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = EditorialFamily,
        fontWeight = FontWeight.W700,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = -0.3.sp
    ),
    titleLarge = TextStyle(
        fontFamily = EditorialFamily,
        fontWeight = FontWeight.W700,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = -0.2.sp
    ),
    titleMedium = TextStyle(
        fontFamily = GoogleSansFamily,
        fontWeight = FontWeight.W600,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp
    ),
    titleSmall = TextStyle(
        fontFamily = GoogleSansFamily,
        fontWeight = FontWeight.W600,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = GoogleSansFamily,
        fontWeight = FontWeight.W400,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.1.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = GoogleSansFamily,
        fontWeight = FontWeight.W400,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    bodySmall = TextStyle(
        fontFamily = GoogleSansFamily,
        fontWeight = FontWeight.W400,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    ),
    labelLarge = TextStyle(
        fontFamily = GoogleSansFamily,
        fontWeight = FontWeight.W500,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = GoogleSansFamily,
        fontWeight = FontWeight.W500,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    ),
    labelSmall = TextStyle(
        fontFamily = GoogleSansFamily,
        fontWeight = FontWeight.W500,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    )
)

/** Same structure as [AppTypography] but uses [FontFamily.Default] (system font). */
val SystemTypography = Typography(
    displayLarge = AppTypography.displayLarge.copy(fontFamily = FontFamily.Default),
    displayMedium = AppTypography.displayMedium.copy(fontFamily = FontFamily.Default),
    displaySmall = AppTypography.displaySmall.copy(fontFamily = FontFamily.Default),
    headlineLarge = AppTypography.headlineLarge.copy(fontFamily = FontFamily.Default),
    headlineMedium = AppTypography.headlineMedium.copy(fontFamily = FontFamily.Default),
    headlineSmall = AppTypography.headlineSmall.copy(fontFamily = FontFamily.Default),
    titleLarge = AppTypography.titleLarge.copy(fontFamily = FontFamily.Default),
    titleMedium = AppTypography.titleMedium.copy(fontFamily = FontFamily.Default),
    titleSmall = AppTypography.titleSmall.copy(fontFamily = FontFamily.Default),
    bodyLarge = AppTypography.bodyLarge.copy(fontFamily = FontFamily.Default),
    bodyMedium = AppTypography.bodyMedium.copy(fontFamily = FontFamily.Default),
    bodySmall = AppTypography.bodySmall.copy(fontFamily = FontFamily.Default),
    labelLarge = AppTypography.labelLarge.copy(fontFamily = FontFamily.Default),
    labelMedium = AppTypography.labelMedium.copy(fontFamily = FontFamily.Default),
    labelSmall = AppTypography.labelSmall.copy(fontFamily = FontFamily.Default),
)

/**
 * Special typography style for large display numbers (stats, email counts).
 * Uses the non-rounded, sharp variant of Google Sans Flex.
 */
val DisplayNumberStyle = TextStyle(
    fontFamily = GoogleSansFamily, // Non-rounded
    fontWeight = FontWeight.W600,
    fontSize = 32.sp,
    lineHeight = 40.sp,
    letterSpacing = 0.5.sp
)