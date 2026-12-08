package `in`.devh.mail.ui.design

import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/** The active design resolved for generic screens: who is the page, who is a surface, and the type. */
@Immutable
class DK(val style: DesignStyle, val t: DesignTokens) {
    val family: FontFamily get() = when (style) {
        DesignStyle.SHELL -> JetBrainsMono; DesignStyle.DECK -> SpaceGrotesk; DesignStyle.DAY -> InstrumentSans; else -> FamiljenGrotesk
    }
    /** Text on the page background. */
    val fg: Color get() = if (style == DesignStyle.DECK) t.onBg else t.ink
    val dim: Color get() = if (style == DesignStyle.DECK) t.onBgDim else t.dim
    /** A raised surface (card, dialog, sheet) and the text on it. */
    val surface: Color get() = when (style) { DesignStyle.DECK -> t.card; DesignStyle.DAY -> t.soft; else -> t.bg }
    val onSurface: Color get() = t.ink
    val onSurfaceDim: Color get() = t.dim
    /** Primary action fill and its text. */
    val action: Color get() = when (style) { DesignStyle.DECK -> t.onBg; DesignStyle.DAY -> t.ink; else -> t.acc }
    val onAction: Color get() = when (style) { DesignStyle.DECK -> t.bg; DesignStyle.DAY -> t.bg; DesignStyle.SLAB -> Color.Black; else -> t.accInk }
    val sharp: Boolean get() = style == DesignStyle.SHELL || style == DesignStyle.SLAB
    val radius get() = when (style) { DesignStyle.DECK -> 24.dp; DesignStyle.DAY -> 22.dp; else -> 0.dp }
    val shape: Shape get() = if (sharp) RectangleShape else RoundedCornerShape(radius)
    val pill: Shape get() = if (sharp) RectangleShape else CircleShape
    val outline: Color get() = if (style == DesignStyle.SLAB) t.ink else t.line
    val outlineW get() = if (style == DesignStyle.SLAB) 3.dp else 1.dp
}

/** Null on the Material fallback, so callers keep their original layout there. */
@Composable
fun rememberDK(): DK? {
    val s = LocalDesignStyle.current
    if (s == DesignStyle.MATERIAL) return null
    val d = LocalDesignDark.current
    return remember(s, d) { DK(s, designTokens(s, d)) }
}

/** Surface look for a block of content. */
fun Modifier.dSurface(k: DK): Modifier = when (k.style) {
    DesignStyle.SHELL -> this.border(1.dp, k.t.line)
    DesignStyle.SLAB -> this.border(3.dp, k.t.ink)
    DesignStyle.DECK -> this.clip(k.shape).background(k.surface)
    else -> this.clip(k.shape).background(k.surface)
}

/** Page header: back affordance and a title in the design's voice. */
@Composable
fun DesignHeader(k: DK, title: String, onBack: (() -> Unit)?, trailing: @Composable RowScope.() -> Unit = {}) {
    val t = k.t; val f = k.family
    when (k.style) {
        DesignStyle.SHELL -> Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp).height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) DText("‹ q", 14f, k.fg, Modifier.press(onBack, "Back").padding(end = 14.dp, top = 12.dp, bottom = 12.dp), family = f)
            DText("~/${title.lowercase().replace(" & ", "-").replace(" ", "-")}", 20f, k.fg, Modifier.weight(1f), weight = 800, family = f, maxLines = 1)
            trailing()
        }
        DesignStyle.SLAB -> Row(Modifier.fillMaxWidth().statusBarsPadding().height(IntrinsicSize.Min).bBottom(3.dp, t.ink)) {
            if (onBack != null) Box(Modifier.width(64.dp).fillMaxHeight().bRight(2.dp, t.ink).press(onBack, "Back"), contentAlignment = Alignment.Center) { DText("←", 22f, t.ink, weight = 700, family = f) }
            DText(title, 36f, t.ink, Modifier.weight(1f).padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 8.dp), weight = 700, family = f, ls = -0.05f, lh = 1f, maxLines = 2)
            trailing()
        }
        else -> Column(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 12.dp, end = 20.dp, bottom = 8.dp)) {
            Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) Box(Modifier.size(44.dp).press(onBack, "Back"), contentAlignment = Alignment.Center) { DText("←", 22f, k.fg, family = f) }
                Spacer(Modifier.weight(1f)); trailing()
            }
            DText(title, if (k.style == DesignStyle.DECK) 36f else 32f, k.fg, Modifier.padding(start = 8.dp), weight = 700, family = f, ls = -0.04f, lh = 1.05f)
        }
    }
}

/** A full page: background, header, scrolling content slot. */
@Composable
fun DesignPage(k: DK, title: String, onBack: (() -> Unit)?, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxSize().background(k.t.bg)) {
        DesignHeader(k, title, onBack, trailing)
        Column(Modifier.weight(1f).fillMaxWidth(), content = content)
    }
}

/** Primary / secondary / destructive button. */
@Composable
fun DesignButton(k: DK, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, primary: Boolean = true, enabled: Boolean = true, onPage: Boolean = false) {
    val f = k.family
    val alpha = if (enabled) 1f else .4f
    val fillC = if (primary) k.action else Color.Transparent
    val textC = when {
        primary -> k.onAction
        onPage -> k.fg
        else -> k.onSurface
    }
    val borderC = if (primary) Color.Transparent else (if (onPage) k.fg.copy(alpha = .5f) else k.outline)
    val bw = if (k.style == DesignStyle.SLAB) 3.dp else 1.dp
    Box(
        modifier.height(if (k.sharp) 48.dp else 52.dp).clip(k.pill).background(fillC.copy(alpha = fillC.alpha * alpha)).border(bw, borderC.copy(alpha = borderC.alpha * alpha), k.pill)
            .then(if (enabled) Modifier.press(onClick) else Modifier).padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        DText(if (k.style == DesignStyle.SHELL) "[ $label ]" else label, if (k.style == DesignStyle.SHELL) 14f else 16f, textC.copy(alpha = alpha), weight = 700, family = f, maxLines = 1)
    }
}

/** Selected / unselected chip. */
@Composable
fun DesignChip(k: DK, label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, onPage: Boolean = true) {
    val f = k.family
    val base = if (onPage) k.fg else k.onSurface
    val on = k.action; val onT = k.onAction
    when (k.style) {
        DesignStyle.SHELL -> DText(if (selected) "[$label]" else " $label ", 13f, if (selected) k.t.acc else k.dim, modifier.press(onClick).padding(vertical = 6.dp), weight = if (selected) 800 else 400, family = f)
        DesignStyle.SLAB -> Box(modifier.border(2.dp, k.t.ink).background(if (selected) k.t.ink else Color.Transparent).press(onClick).padding(horizontal = 12.dp, vertical = 7.dp)) { DText(label, 13f, if (selected) k.t.bg else k.t.ink, weight = 700, family = f, maxLines = 1) }
        else -> Box(modifier.clip(CircleShape).background(if (selected) on else (if (k.style == DesignStyle.DECK) k.t.card else k.t.soft)).press(onClick).padding(horizontal = 14.dp, vertical = 8.dp)) {
            DText(label, 13f, if (selected) onT else (if (onPage && k.style == DesignStyle.DECK) k.t.ink else base), weight = 600, family = f, maxLines = 1)
        }
    }
}

/** Round (or square) icon button with arbitrary icon content. */
@Composable
fun DesignIconButton(k: DK, onClick: () -> Unit, modifier: Modifier = Modifier, on: Boolean = true, danger: Boolean = false, size: Int = 56, label: String? = null, icon: @Composable (Color) -> Unit) {
    val fill = when {
        danger -> Color(0xFFD92D20)
        on -> if (k.style == DesignStyle.DECK) k.t.card else if (k.style == DesignStyle.DAY) k.t.soft else Color.Transparent
        else -> k.action
    }
    val fg = when { danger -> Color.White; on -> k.onSurface; else -> k.onAction }
    val shape = if (k.sharp) RectangleShape else CircleShape
    val bw = if (k.style == DesignStyle.SLAB) 3.dp else 1.dp
    val bc = if (!k.sharp || danger) Color.Transparent else if (on) k.outline else Color.Transparent
    Box(modifier.size(size.dp).clip(shape).background(fill).border(bw, bc, shape).press(onClick, label), contentAlignment = Alignment.Center) { icon(fg) }
}

/** Empty / error state that fills its parent. */
@Composable
fun DesignMessage(k: DK, title: String, body: String? = null, actionLabel: String? = null, onAction: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    val f = k.family
    Column(modifier.fillMaxSize().padding(28.dp), horizontalAlignment = if (k.style == DesignStyle.SHELL || k.style == DesignStyle.SLAB) Alignment.Start else Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        when (k.style) {
            DesignStyle.SHELL -> { DText("$ $title", 16f, k.fg, weight = 800, family = f); if (body != null) DText("# $body", 13f, k.dim, Modifier.padding(top = 8.dp), family = f, lh = 1.5f) }
            DesignStyle.SLAB -> { DText(title, 34f, k.fg, weight = 700, family = f, ls = -0.04f, lh = 1f); if (body != null) DText(body, 14f, k.fg, Modifier.padding(top = 10.dp), family = PlexMono, lh = 1.5f) }
            else -> { DText(title, 22f, k.fg, weight = 700, family = f, ls = -0.02f, align = androidx.compose.ui.text.style.TextAlign.Center); if (body != null) DText(body, 14f, k.dim, Modifier.padding(top = 8.dp), family = f, lh = 1.45f, align = androidx.compose.ui.text.style.TextAlign.Center) }
        }
        if (actionLabel != null && onAction != null) DesignButton(k, actionLabel, onAction, Modifier.padding(top = 20.dp), primary = true)
    }
}

/** Loading indicator in the design's voice. */
@Composable
fun DesignLoading(k: DK, label: String = "Loading", modifier: Modifier = Modifier) {
    val f = k.family
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when (k.style) {
            DesignStyle.SHELL -> DText("$label…_", 14f, k.fg, family = f)
            DesignStyle.SLAB -> DText("$label…", 28f, k.fg, weight = 700, family = f, ls = -0.04f)
            else -> {
                val tr = androidx.compose.animation.core.rememberInfiniteTransition(label = "dl")
                val w by tr.animateFloat(.2f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(900), androidx.compose.animation.core.RepeatMode.Reverse), label = "w")
                Box(Modifier.width(120.dp).height(6.dp).clip(CircleShape).background(k.dim.copy(alpha = .25f))) { Box(Modifier.fillMaxWidth(w).fillMaxHeight().clip(CircleShape).background(if (k.style == DesignStyle.DECK) k.t.onBg else k.t.acc)) }
            }
        }
    }
}

/** Confirmation / alert dialog. [content] replaces [body] for custom content. */
@Composable
fun DesignDialog(
    k: DK, onDismiss: () -> Unit, title: String, body: String? = null, confirmLabel: String, onConfirm: () -> Unit,
    dismissLabel: String? = "Cancel", destructive: Boolean = false, content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val f = k.family
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().then(if (k.style == DesignStyle.DECK || k.style == DesignStyle.DAY) Modifier.clip(k.shape).background(k.surface) else Modifier.background(k.t.bg).border(k.outlineW, k.outline))
                .padding(20.dp)
        ) {
            if (k.style == DesignStyle.SHELL) DText("# $title", 15f, k.t.acc, weight = 800, family = f)
            else DText(title, if (k.style == DesignStyle.SLAB) 26f else 20f, k.onSurface, weight = 700, family = f, ls = -0.03f, lh = 1.1f)
            if (body != null) DText(body, 14f, k.onSurfaceDim, Modifier.padding(top = 10.dp), family = if (k.style == DesignStyle.SLAB) PlexMono else f, lh = 1.5f)
            if (content != null) Column(Modifier.padding(top = 12.dp), content = content)
            Row(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                if (dismissLabel != null) DesignButton(k, dismissLabel, onDismiss, primary = false)
                if (destructive) {
                    Box(Modifier.height(if (k.sharp) 48.dp else 52.dp).clip(k.pill).background(Color(0xFFD92D20)).press(onConfirm).padding(horizontal = 20.dp), contentAlignment = Alignment.Center) { DText(if (k.style == DesignStyle.SHELL) "[ $confirmLabel ]" else confirmLabel, 15f, Color.White, weight = 700, family = f) }
                } else DesignButton(k, confirmLabel, onConfirm)
            }
        }
    }
}

/** Modal bottom sheet in the design's surface. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DesignSheet(k: DK, onDismiss: () -> Unit, title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val f = k.family
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = if (k.sharp) RectangleShape else RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = if (k.style == DesignStyle.DAY || k.style == DesignStyle.DECK) k.surface else k.t.bg,
        contentColor = k.onSurface,
        tonalElevation = 0.dp,
        dragHandle = {
            if (k.sharp) Box(Modifier.fillMaxWidth().height(if (k.style == DesignStyle.SLAB) 3.dp else 1.dp).background(k.outline))
            else Box(Modifier.padding(top = 10.dp, bottom = 6.dp).size(width = 36.dp, height = 4.dp).clip(CircleShape).background(k.onSurfaceDim.copy(alpha = .5f)))
        },
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
            if (title != null) {
                if (k.style == DesignStyle.SHELL) DText("# $title", 14f, k.t.acc, Modifier.padding(vertical = 12.dp), weight = 800, family = f)
                else DText(title, if (k.style == DesignStyle.SLAB) 28f else 20f, k.onSurface, Modifier.padding(vertical = 12.dp), weight = 700, family = f, ls = -0.03f)
            }
            content()
        }
    }
}

/** One selectable row inside a sheet or menu. */
@Composable
fun DesignRow(k: DK, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, detail: String? = null, selected: Boolean = false, destructive: Boolean = false, lead: String? = null) {
    val f = k.family
    val c = if (destructive) Color(0xFFD92D20) else k.onSurface
    Row(modifier.fillMaxWidth().press(onClick).padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        if (lead != null) DText(lead, 14f, k.onSurfaceDim, Modifier.width(30.dp), family = f)
        Column(Modifier.weight(1f)) {
            DText(label, 16f, c, weight = if (selected) 700 else 500, family = f)
            if (detail != null) DText(detail, 12f, k.onSurfaceDim, Modifier.padding(top = 2.dp), family = f)
        }
        if (selected) DText(if (k.style == DesignStyle.SHELL) "[x]" else "●", 14f, if (k.style == DesignStyle.DECK && !k.t.dark) k.t.tagInk else k.t.acc, family = f, weight = 800)
    }
}

/** Snackbar / toast strip. */
@Composable
fun DesignSnackbar(k: DK, message: String, actionLabel: String? = null, onAction: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    val f = k.family
    val bg = if (k.style == DesignStyle.DECK || k.style == DesignStyle.DAY) k.t.ink else (if (k.style == DesignStyle.SLAB) k.t.ink else k.t.line)
    val fg = when (k.style) { DesignStyle.SHELL -> k.t.ink; DesignStyle.SLAB -> k.t.bg; else -> if (k.t.dark) Color(0xFF0D0F1C) else Color.White }
    Row(modifier.fillMaxWidth().padding(12.dp).clip(k.shape).background(bg).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        DText(if (k.style == DesignStyle.SHELL) "> $message" else message, 14f, fg, Modifier.weight(1f), family = f, weight = 500)
        if (actionLabel != null && onAction != null) DText(actionLabel, 14f, if (k.style == DesignStyle.SHELL) k.t.acc else fg, Modifier.press(onAction).padding(start = 16.dp, top = 4.dp, bottom = 4.dp), weight = 800, family = f)
    }
}

// ── Drop-in replacements for the Material components ────────────────────────────

/** AlertDialog that takes the active design's layout, and plain Material on the fallback. */
@Composable
fun DevmailAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
) {
    val k = rememberDK()
    if (k == null) {
        androidx.compose.material3.AlertDialog(onDismissRequest = onDismissRequest, confirmButton = confirmButton, modifier = modifier, dismissButton = dismissButton, icon = icon, title = title, text = text)
        return
    }
    Dialog(onDismissRequest = onDismissRequest) {
        DesignDialogBody(k, confirmButton, dismissButton, title, text, modifier)
    }
}

/** The dialog's content on its own, so it can also be drawn and checked outside a window. */
@Composable
fun DesignDialogBody(k: DK, confirmButton: @Composable () -> Unit, dismissButton: (@Composable () -> Unit)?, title: (@Composable () -> Unit)?, text: (@Composable () -> Unit)?, modifier: Modifier = Modifier) {
    val f = k.family
    val titleStyle = androidx.compose.ui.text.TextStyle(fontFamily = f, fontSize = if (k.style == DesignStyle.SLAB) 26.sp else 20.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = if (k.style == DesignStyle.SHELL) k.t.acc else k.onSurface, letterSpacing = (-0.02f * 20).sp)
    val bodyStyle = androidx.compose.ui.text.TextStyle(fontFamily = if (k.style == DesignStyle.SLAB) PlexMono else f, fontSize = 14.sp, color = k.onSurfaceDim, lineHeight = 21.sp)
    Column(
        modifier.fillMaxWidth().then(if (k.style == DesignStyle.DECK || k.style == DesignStyle.DAY) Modifier.clip(k.shape).background(k.surface) else Modifier.background(k.t.bg).border(k.outlineW, k.outline)).padding(20.dp)
    ) {
        if (title != null) androidx.compose.material3.ProvideTextStyle(titleStyle) { Box(Modifier.padding(bottom = 10.dp)) { title() } }
        if (text != null) androidx.compose.material3.ProvideTextStyle(bodyStyle) { androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides k.onSurfaceDim) { text() } }
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
            val btn = when (k.style) { DesignStyle.DECK -> if (k.t.dark) k.t.ink else k.t.bg; DesignStyle.SLAB -> k.t.ink; else -> k.t.acc }
            androidx.compose.material3.MaterialTheme(colorScheme = androidx.compose.material3.MaterialTheme.colorScheme.copy(primary = btn), typography = androidx.compose.material3.MaterialTheme.typography, shapes = androidx.compose.material3.MaterialTheme.shapes) {
                androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides btn) {
                    dismissButton?.invoke()
                    confirmButton()
                }
            }
        }
    }
}

/** ModalBottomSheet that takes the active design's surface. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevmailSheet(onDismissRequest: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val k = rememberDK()
    if (k == null) { ModalBottomSheet(onDismissRequest = onDismissRequest, content = content); return }
    DesignSheet(k, onDismissRequest, null) { content() }
}

/** Snackbar for a SnackbarHost: the design's strip, or Material's on the fallback. */
@Composable
fun DevmailSnackbar(data: androidx.compose.material3.SnackbarData) {
    val k = rememberDK()
    if (k == null) { androidx.compose.material3.Snackbar(data); return }
    DesignSnackbar(k, data.visuals.message, data.visuals.actionLabel, { data.performAction() })
}

/** Top bar for full-screen viewers: the design's header on a styled app, Material's TopAppBar otherwise. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevmailTopBar(title: String, onBack: () -> Unit, modifier: Modifier = Modifier, overlay: Boolean = false) {
    val k = rememberDK()
    if (k == null) {
        androidx.compose.material3.TopAppBar(
            title = { androidx.compose.material3.Text(title, style = androidx.compose.material3.MaterialTheme.typography.titleMedium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
            navigationIcon = {
                androidx.compose.material3.IconButton(onClick = onBack) {
                    androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                }
            },
            colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface.copy(alpha = if (overlay) 0.72f else 1f)
            ),
            modifier = modifier
        )
        return
    }
    val f = k.family
    val bg = k.t.bg.copy(alpha = if (overlay) 0.88f else 1f)
    val fg = k.fg
    when (k.style) {
        DesignStyle.SHELL -> Row(modifier.fillMaxWidth().background(bg).statusBarsPadding().padding(horizontal = 20.dp).height(52.dp), verticalAlignment = Alignment.CenterVertically) {
            DText("‹ q", 14f, fg, Modifier.press(onBack, "Back").padding(end = 14.dp, top = 12.dp, bottom = 12.dp), family = f)
            DText(title, 14f, fg, Modifier.weight(1f), weight = 800, family = f, maxLines = 1)
        }
        DesignStyle.SLAB -> Row(modifier.fillMaxWidth().background(bg).statusBarsPadding().height(56.dp).bBottom(3.dp, k.t.ink)) {
            Box(Modifier.width(56.dp).fillMaxHeight().bRight(2.dp, k.t.ink).press(onBack, "Back"), contentAlignment = Alignment.Center) { DText("←", 22f, k.t.ink, weight = 700, family = f) }
            Box(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) { DText(title, 18f, k.t.ink, weight = 700, family = f, maxLines = 1) }
        }
        else -> Row(modifier.fillMaxWidth().background(bg).statusBarsPadding().padding(horizontal = 12.dp).height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).press(onBack, "Back"), contentAlignment = Alignment.Center) { DText("←", 22f, fg, family = f) }
            DText(title, 18f, fg, Modifier.weight(1f).padding(start = 4.dp), weight = 700, family = f, maxLines = 1)
        }
    }
}
