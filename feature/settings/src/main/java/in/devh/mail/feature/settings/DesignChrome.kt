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

internal fun DesignStyle.family() = when (this) {
    DesignStyle.SHELL -> JetBrainsMono; DesignStyle.DECK -> SpaceGrotesk; DesignStyle.DAY -> InstrumentSans; else -> FamiljenGrotesk
}

/** The page header for a settings screen. */
@Composable
internal fun DesignSettingsHeader(style: DesignStyle, t: DesignTokens, title: String, onBack: () -> Unit) {
    val f = style.family()
    val onBg = if (style == DesignStyle.DECK) t.onBg else t.ink
    val dim = if (style == DesignStyle.DECK) t.onBgDim else t.dim
    when (style) {
        DesignStyle.SHELL -> Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp).height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            DText("‹ q", 14f, onBg, Modifier.press(onBack, "Back").padding(end = 14.dp, top = 12.dp, bottom = 12.dp), family = f)
            DText("~/${title.lowercase().replace(" & ", "-").replace(" ", "-")}", 22f, onBg, weight = 800, family = f, maxLines = 1)
        }
        DesignStyle.SLAB -> Row(Modifier.fillMaxWidth().statusBarsPadding().height(IntrinsicSize.Min).bBottom(3.dp, t.ink)) {
            Box(Modifier.width(64.dp).fillMaxHeight().bRight(2.dp, t.ink).press(onBack, "Back"), contentAlignment = Alignment.Center) { DText("←", 22f, t.ink, weight = 700, family = f) }
            DText(title, 40f, t.ink, Modifier.weight(1f).padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 8.dp), weight = 700, family = f, ls = -0.05f, lh = 1f, maxLines = 2)
        }
        else -> Column(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 12.dp, end = 20.dp, bottom = 10.dp)) {
            Box(Modifier.size(44.dp).press(onBack, "Back"), contentAlignment = Alignment.Center) { DText("←", 22f, onBg, family = f) }
            DText(title, if (style == DesignStyle.DECK) 38f else 34f, onBg, Modifier.padding(start = 8.dp, top = 2.dp), weight = 700, family = f, ls = -0.04f, lh = 1.05f)
        }
    }
}

internal fun Modifier.designCard(style: DesignStyle, t: DesignTokens): Modifier = when (style) {
    DesignStyle.SHELL -> this.border(1.dp, t.line)
    DesignStyle.SLAB -> this.border(3.dp, t.ink)
    DesignStyle.DECK -> this.clip(RoundedCornerShape(24.dp)).background(t.card)
    else -> this.clip(RoundedCornerShape(22.dp)).background(t.soft)
}

/** On/off control for the sharp designs. */
@Composable
internal fun DesignSwitch(style: DesignStyle, t: DesignTokens, checked: Boolean, enabled: Boolean = true) {
    val f = style.family()
    when (style) {
        DesignStyle.SHELL -> DText(if (checked) "[x]" else "[ ]", 14f, if (checked) t.acc else t.dim, family = f, weight = 800)
        DesignStyle.SLAB -> Box(Modifier.size(width = 52.dp, height = 30.dp).border(3.dp, t.ink).background(if (checked) t.acc else Color.Transparent)) {
            Box(Modifier.align(if (checked) Alignment.CenterEnd else Alignment.CenterStart).padding(3.dp).size(18.dp).background(t.ink))
        }
        else -> Unit
    }
}
