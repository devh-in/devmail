package `in`.devh.mail.theme

import androidx.compose.ui.graphics.Color
import `in`.devh.mail.core.data.settings.ThemePrefs
import `in`.devh.mail.ui.design.DesignStyle
import `in`.devh.mail.ui.theme.ThemeConfig

/** A stored theme as what DevmailTheme draws. */
fun ThemePrefs.toConfig(systemFont: Boolean = false) = ThemeConfig(
    style = DesignStyle.from(style),
    mode = mode.uppercase(),
    amoled = amoled,
    dynamic = dynamic,
    seed = Color(seedArgb),
    systemFont = systemFont,
    glass = glass,
    glassStyle = glassStyle,
    nav = nav,
)
