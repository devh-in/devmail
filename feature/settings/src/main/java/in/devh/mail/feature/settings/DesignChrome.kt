package `in`.devh.mail.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import `in`.devh.mail.ui.design.*

/** The active design's tokens, or null on the Material fallback. */
@Composable
internal fun designOrNull(): Pair<DesignStyle, DesignTokens>? {
    val s = LocalDesignStyle.current
    if (s == DesignStyle.MATERIAL) return null
    val d = LocalDesignDark.current
    return s to remember(s, d) { designTokens(s, d) }
}

internal fun DesignStyle.family() = JetBrainsMono

/** The page header for a settings screen (Shell): `‹ q  ~/title`. */
@Composable
internal fun DesignSettingsHeader(style: DesignStyle, t: DesignTokens, title: String, onBack: () -> Unit) {
    val f = style.family()
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp).height(56.dp), verticalAlignment = Alignment.CenterVertically) {
        DText("‹ q", 14f, t.ink, Modifier.press(onBack, "Back").padding(end = 14.dp, top = 12.dp, bottom = 12.dp), family = f)
        DText("~/${title.lowercase().replace(" & ", "-").replace(" ", "-")}", 22f, t.ink, weight = 800, family = f, maxLines = 1)
    }
}

internal fun Modifier.designCard(style: DesignStyle, t: DesignTokens): Modifier = this.border(1.dp, t.line)

/** On/off control for Shell: `[x]` / `[ ]`. */
@Composable
internal fun DesignSwitch(style: DesignStyle, t: DesignTokens, checked: Boolean, enabled: Boolean = true) {
    DText(if (checked) "[x]" else "[ ]", 14f, (if (checked) t.ink else t.dim).copy(alpha = if (enabled) 1f else .4f), family = style.family(), weight = 800)
}
