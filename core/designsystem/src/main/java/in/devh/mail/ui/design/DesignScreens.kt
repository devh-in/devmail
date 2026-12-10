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
    val family: FontFamily get() = JetBrainsMono
    /** Text on the page background. */
    val fg: Color get() = t.ink
    val dim: Color get() = t.dim
    /** A raised surface (card, dialog, sheet) and the text on it. Shell has one surface: the page. */
    val surface: Color get() = t.bg
    val onSurface: Color get() = t.ink
    val onSurfaceDim: Color get() = t.dim
    /** Primary action fill and its text: inverted ink. */
    val action: Color get() = t.acc
    val onAction: Color get() = t.accInk
    val sharp: Boolean get() = true
    val radius get() = 0.dp
    val shape: Shape get() = RectangleShape
    val pill: Shape get() = RectangleShape
    val outline: Color get() = t.line
    val outlineW get() = 1.dp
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
fun Modifier.dSurface(k: DK): Modifier = this.border(1.dp, k.t.line)

/** Page header: `‹ q  ~/title`. */
@Composable
fun DesignHeader(k: DK, title: String, onBack: (() -> Unit)?, trailing: @Composable RowScope.() -> Unit = {}) {
    val f = k.family
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp).height(56.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) DText("‹ q", 14f, k.fg, Modifier.press(onBack, "Back").padding(end = 14.dp, top = 12.dp, bottom = 12.dp), family = f)
        DText("~/${title.lowercase().replace(" & ", "-").replace(" ", "-")}", 20f, k.fg, Modifier.weight(1f), weight = 800, family = f, maxLines = 1)
        trailing()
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

/** `[ label ]`: primary is inverted ink, secondary is outlined. Destructive is primary with a `!`. */
@Composable
fun DesignButton(k: DK, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, primary: Boolean = true, enabled: Boolean = true, onPage: Boolean = false) {
    val alpha = if (enabled) 1f else .4f
    val fillC = if (primary) k.action else Color.Transparent
    val textC = if (primary) k.onAction else k.fg
    val borderC = if (primary) Color.Transparent else k.outline
    Box(
        modifier.height(48.dp).background(fillC.copy(alpha = fillC.alpha * alpha)).border(1.dp, borderC.copy(alpha = borderC.alpha * alpha))
            .then(if (enabled) Modifier.press(onClick) else Modifier).padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        DText("[ $label ]", 14f, textC.copy(alpha = alpha), weight = 700, family = k.family, maxLines = 1)
    }
}

/** `[label]` when selected (bold ink), ` label ` otherwise (dim). */
@Composable
fun DesignChip(k: DK, label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, onPage: Boolean = true) {
    DText(if (selected) "[$label]" else " $label ", 13f, if (selected) k.fg else k.dim, modifier.press(onClick).padding(vertical = 6.dp), weight = if (selected) 800 else 400, family = k.family)
}

/** Square icon button. [on] = outlined, off = inverted; [danger] is inverted too (no red in Shell). */
@Composable
fun DesignIconButton(k: DK, onClick: () -> Unit, modifier: Modifier = Modifier, on: Boolean = true, danger: Boolean = false, size: Int = 56, label: String? = null, icon: @Composable (Color) -> Unit) {
    val inverted = danger || !on
    val fill = if (inverted) k.action else Color.Transparent
    val fg = if (inverted) k.onAction else k.onSurface
    val bc = if (inverted) Color.Transparent else k.outline
    Box(modifier.size(size.dp).background(fill).border(1.dp, bc).press(onClick, label), contentAlignment = Alignment.Center) { icon(fg) }
}

/** Empty / error state that fills its parent: `$ title` and a `# comment`. */
@Composable
fun DesignMessage(k: DK, title: String, body: String? = null, actionLabel: String? = null, onAction: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    val f = k.family
    Column(modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.Center) {
        DText("$ $title", 16f, k.fg, weight = 800, family = f)
        if (body != null) DText("# $body", 13f, k.dim, Modifier.padding(top = 8.dp), family = f, lh = 1.5f)
        if (actionLabel != null && onAction != null) DesignButton(k, actionLabel, onAction, Modifier.padding(top = 20.dp), primary = true)
    }
}

/** Loading: `label…_` with a blinking cursor. */
@Composable
fun DesignLoading(k: DK, label: String = "Loading", modifier: Modifier = Modifier) {
    val tr = androidx.compose.animation.core.rememberInfiniteTransition(label = "cursor")
    val blink by tr.animateFloat(1f, 0f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(530, easing = androidx.compose.animation.core.LinearEasing), androidx.compose.animation.core.RepeatMode.Reverse), label = "b")
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DText("${label.lowercase()}…", 14f, k.fg, family = k.family)
            Box(Modifier.padding(start = 2.dp).size(8.dp, 15.dp).background(k.fg.copy(alpha = if (blink > .5f) 1f else 0f)))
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
        Column(Modifier.fillMaxWidth().background(k.t.bg).border(1.dp, k.outline).padding(20.dp)) {
            DText("# $title", 15f, k.fg, weight = 800, family = f)
            if (body != null) DText(body, 14f, k.onSurfaceDim, Modifier.padding(top = 10.dp), family = f, lh = 1.5f)
            if (content != null) Column(Modifier.padding(top = 12.dp), content = content)
            Row(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                if (dismissLabel != null) DesignButton(k, dismissLabel, onDismiss, primary = false)
                DesignButton(k, if (destructive) "!$confirmLabel" else confirmLabel, onConfirm)
            }
        }
    }
}

/** Modal bottom sheet: square, page-coloured, a rule on top. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DesignSheet(k: DK, onDismiss: () -> Unit, title: String? = null, fullHeight: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val f = k.family
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = fullHeight),
        shape = RectangleShape,
        containerColor = k.t.bg,
        contentColor = k.onSurface,
        tonalElevation = 0.dp,
        dragHandle = { Box(Modifier.fillMaxWidth().height(1.dp).background(k.outline)) },
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
            if (title != null) DText("# $title", 14f, k.fg, Modifier.padding(vertical = 12.dp), weight = 800, family = f)
            content()
        }
    }
}

/** One selectable row inside a sheet or menu; `[x]` marks the selected one. */
@Composable
fun DesignRow(k: DK, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, detail: String? = null, selected: Boolean = false, destructive: Boolean = false, lead: String? = null) {
    val f = k.family
    Row(modifier.fillMaxWidth().press(onClick).padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        if (lead != null) DText(lead, 14f, k.onSurfaceDim, Modifier.width(30.dp), family = f)
        Column(Modifier.weight(1f)) {
            DText(if (destructive) "!$label" else label, 16f, k.onSurface, weight = if (selected || destructive) 700 else 500, family = f)
            if (detail != null) DText(detail, 12f, k.onSurfaceDim, Modifier.padding(top = 2.dp), family = f)
        }
        if (selected) DText("[x]", 14f, k.fg, family = f, weight = 800)
    }
}

/** Snackbar: `> message` on the line colour, action in bold ink. */
@Composable
fun DesignSnackbar(k: DK, message: String, actionLabel: String? = null, onAction: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    val f = k.family
    Row(modifier.fillMaxWidth().padding(12.dp).background(k.t.bg).border(1.dp, k.fg).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        DText("> $message", 14f, k.fg, Modifier.weight(1f), family = f, weight = 500)
        if (actionLabel != null && onAction != null) DText("[ ${actionLabel.lowercase()} ]", 14f, k.fg, Modifier.press(onAction).padding(start = 16.dp, top = 4.dp, bottom = 4.dp), weight = 800, family = f)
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
    val titleStyle = androidx.compose.ui.text.TextStyle(fontFamily = f, fontSize = 18.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = k.onSurface)
    val bodyStyle = androidx.compose.ui.text.TextStyle(fontFamily = f, fontSize = 14.sp, color = k.onSurfaceDim, lineHeight = 21.sp)
    Column(
        modifier.fillMaxWidth().background(k.t.bg).border(k.outlineW, k.outline).padding(20.dp)
    ) {
        if (title != null) androidx.compose.material3.ProvideTextStyle(titleStyle) { Box(Modifier.padding(bottom = 10.dp)) { title() } }
        if (text != null) androidx.compose.material3.ProvideTextStyle(bodyStyle) { androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides k.onSurfaceDim) { text() } }
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
            val btn = k.fg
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
fun DevmailSheet(onDismissRequest: () -> Unit, fullHeight: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val k = rememberDK()
    if (k == null) { ModalBottomSheet(onDismissRequest = onDismissRequest, sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = fullHeight), content = content); return }
    DesignSheet(k, onDismissRequest, null, fullHeight) { content() }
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
    Row(modifier.fillMaxWidth().background(bg).statusBarsPadding().padding(horizontal = 20.dp).height(52.dp), verticalAlignment = Alignment.CenterVertically) {
        DText("‹ q", 14f, fg, Modifier.press(onBack, "Back").padding(end = 14.dp, top = 12.dp, bottom = 12.dp), family = f)
        DText(title, 14f, fg, Modifier.weight(1f), weight = 800, family = f, maxLines = 1)
    }
}

/** A popup menu in the active design's surface (square and bordered in Shell, a soft card in Deck and Day). */
@Composable
fun DevmailMenu(expanded: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val k = rememberDK()
    if (k == null) { androidx.compose.material3.DropdownMenu(expanded, onDismiss, content = content); return }
    androidx.compose.material3.DropdownMenu(
        expanded = expanded, onDismissRequest = onDismiss,
        shape = RectangleShape,
        containerColor = k.t.bg, tonalElevation = 0.dp, shadowElevation = 0.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, k.t.line),
        content = content,
    )
}

@Composable
fun DevmailMenuItem(label: String, destructive: Boolean = false, onClick: () -> Unit) {
    val k = rememberDK()
    if (k == null) { androidx.compose.material3.DropdownMenuItem(text = { androidx.compose.material3.Text(label) }, onClick = onClick); return }
    DText(if (destructive) ":!${label.lowercase()}" else ":${label.lowercase()}", 14f, k.onSurface, Modifier.widthIn(min = 180.dp).press(onClick).padding(horizontal = 18.dp, vertical = 12.dp), weight = 600, family = k.family)
}
