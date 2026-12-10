package `in`.devh.mail.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme
import com.materialkolor.dynamiccolor.ColorSpec
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * WCAG AA (4.5:1) for every text/fill pair the app draws, in light, dark and AMOLED, for each
 * preset seed and a few odd ones. Wallpaper (Monet) schemes come from the system and use the
 * same tonal roles, so the pairs hold there too; those are checked on a device.
 */
class ContrastTest {
    private fun ratio(a: Color, b: Color): Double {
        val l1 = a.luminance().toDouble(); val l2 = b.luminance().toDouble()
        return (maxOf(l1, l2) + 0.05) / (minOf(l1, l2) + 0.05)
    }

    private fun pairs(c: ColorScheme, dark: Boolean): List<Triple<String, Color, Color>> {
        val positive = if (dark) Color(0xFF6DD58C) else Color(0xFF146C2E)
        val caution = if (dark) Color(0xFFFFB95C) else Color(0xFF8A5100)
        return listOf(
            Triple("onSurface/surface", c.onSurface, c.surface),
            Triple("onSurface/background", c.onBackground, c.background),
            Triple("onSurfaceVariant/surface", c.onSurfaceVariant, c.surface),
            Triple("onSurfaceVariant/surfaceContainer", c.onSurfaceVariant, c.surfaceContainer),
            Triple("onSurfaceVariant/surfaceContainerLow", c.onSurfaceVariant, c.surfaceContainerLow),
            Triple("onSurfaceVariant/surfaceContainerHigh (search bar)", c.onSurfaceVariant, c.surfaceContainerHigh),
            Triple("onSurface/surfaceContainerHighest", c.onSurface, c.surfaceContainerHighest),
            Triple("onSurface/surfaceContainerLowest (unread row)", c.onSurface, c.surfaceContainerLowest),
            Triple("primary/surface (links, time, Mark all read)", c.primary, c.surface),
            Triple("primary/surfaceContainer", c.primary, c.surfaceContainer),
            Triple("onPrimary/primary", c.onPrimary, c.primary),
            Triple("onPrimaryContainer/primaryContainer (Compose FAB, avatar)", c.onPrimaryContainer, c.primaryContainer),
            Triple("onSecondaryContainer/secondaryContainer (New meeting, Join, nav pill)", c.onSecondaryContainer, c.secondaryContainer),
            Triple("onTertiaryContainer/tertiaryContainer", c.onTertiaryContainer, c.tertiaryContainer),
            Triple("onTertiary/tertiary", c.onTertiary, c.tertiary),
            Triple("onErrorContainer/errorContainer", c.onErrorContainer, c.errorContainer),
            Triple("onError/error (badges)", c.onError, c.error),
            Triple("error/surface", c.error, c.surface),
            Triple("positive/surface", positive, c.surface),
            Triple("caution/surface", caution, c.surface),
            // M3 disabled button: onSurface 38% on onSurface 12% over the page. M3 exempts disabled
            // controls from AA, so this only has to stay visible.
        )
    }

    private val seeds = SeedPresets + listOf(Color(0xFFFFEB3B), Color(0xFF00E5FF), Color(0xFF000000), Color(0xFFFFFFFF), Color(0xFF7CFC00))

    @Test
    fun everyPairPassesAA() {
        val fails = mutableListOf<String>()
        for (seed in seeds) for (mode in listOf("light", "dark", "amoled")) {
            val dark = mode != "light"
            val base = dynamicColorScheme(seedColor = seed, isDark = dark, isAmoled = false, style = PaletteStyle.Vibrant, specVersion = ColorSpec.SpecVersion.SPEC_2025)
            val s = if (mode == "amoled") base.amoled() else base
            for ((name, fg, bg) in pairs(s, dark)) {
                val r = ratio(fg.compositeOver(bg), bg)
                if (r < 4.5) fails += "%s %s %s: %.2f".format(Integer.toHexString(seed.hashCode()), mode, name, r)
            }
            val disabled = ratio(s.onSurface.copy(alpha = .38f).compositeOver(s.onSurface.copy(alpha = .12f).compositeOver(s.surface)), s.onSurface.copy(alpha = .12f).compositeOver(s.surface))
            if (disabled < 1.8) fails += "$mode disabled button barely visible: $disabled"
        }
        println(fails.joinToString("\n"))
        assertTrue("Contrast failures:\n" + fails.joinToString("\n"), fails.isEmpty())
    }
}
