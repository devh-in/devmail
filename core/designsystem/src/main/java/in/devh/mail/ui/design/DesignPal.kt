package `in`.devh.mail.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Colours, type and shapes of the active design (or Material), so every Docs screen reads from one place. */
@Immutable
class Pal(
    val k: DK?, val bg: Color, val fg: Color, val dim: Color, val surface: Color, val line: Color,
    val action: Color, val onAction: Color, val family: FontFamily?, val mono: FontFamily, val sharp: Boolean,
    val card: Shape, val pill: Shape, val tag: Color, val onTag: Color,
) {
    val sans: Boolean get() = k == null
}

@Composable
fun rememberPal(): Pal {
    val k = rememberDK()
    if (k != null) {
        val t = k.t
        return Pal(k, t.bg, k.fg, k.dim, k.surface, t.line, k.action, k.onAction, k.family, JetBrainsMono, true, k.shape, k.pill, t.line, t.ink)
    }
    val c = MaterialTheme.colorScheme
    return Pal(null, c.background, c.onBackground, c.onSurfaceVariant, c.surfaceContainer, c.outlineVariant, c.primary, c.onPrimary,
        null, FontFamily.Monospace, false, MaterialTheme.shapes.large, CircleShape, c.secondaryContainer, c.onSecondaryContainer)
}

fun fmtDate(iso: String): String = runCatching {
    OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT))
}.getOrDefault(iso)

fun ago(iso: String): String = runCatching {
    val s = (System.currentTimeMillis() - OffsetDateTime.parse(iso).toInstant().toEpochMilli()) / 1000
    when {
        s < 60 -> "just now"; s < 3600 -> "${s / 60} min ago"; s < 86400 -> "${s / 3600} h ago"; s < 86400 * 30 -> "${s / 86400} d ago"
        else -> fmtDate(iso).substringBefore(',').let { _ -> OffsetDateTime.parse(iso).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)) }
    }
}.getOrDefault(iso)

@Composable
fun Txt(p: Pal, text: String, size: Float = 15f, weight: Int = 400, dim: Boolean = false, color: Color? = null, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE, lh: Float = 0f, ls: Float = 0f) =
    DText(text, size, color ?: if (dim) p.dim else p.fg, modifier, weight = weight, family = p.family, maxLines = maxLines, lh = lh, ls = ls)

/** Page header: `~/title` on Shell, a top app bar with an inline title on Material. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Header(p: Pal, title: String, onBack: (() -> Unit)?, trailing: @Composable RowScope.() -> Unit = {}) {
    val k = p.k
    if (k != null) { DesignHeader(k, title, onBack, trailing); return }
    androidx.compose.material3.TopAppBar(
        title = { Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
        navigationIcon = {
            if (onBack != null) androidx.compose.material3.IconButton(onClick = onBack) {
                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.AutoMirrored.Rounded.ArrowBack, "Back")
            }
        },
        actions = { Row(Modifier.padding(end = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically, content = trailing) },
        colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
    )
}

/** Text action in a header or toolbar: `[ edit ]` on Shell; a filled (primary) or tonal button on Material. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Action(p: Pal, label: String, onClick: () -> Unit, primary: Boolean = false, modifier: Modifier = Modifier, enabled: Boolean = true) {
    if (p.k != null) {
        val a = if (enabled) 1f else .4f
        DText(if (primary) "[ $label ]" else label, 13.5f, (if (primary) p.fg else p.dim).copy(alpha = a), modifier.then(if (enabled) Modifier.press(onClick) else Modifier).padding(horizontal = 8.dp, vertical = 10.dp), weight = if (primary) 800 else 400, family = p.family)
        return
    }
    val small = androidx.compose.material3.ButtonDefaults.ExtraSmallContainerHeight
    if (primary) androidx.compose.material3.Button(onClick = onClick, modifier = modifier.heightIn(min = 40.dp), enabled = enabled, shapes = androidx.compose.material3.ButtonDefaults.shapes()) { Text(label, maxLines = 1) }
    else androidx.compose.material3.FilledTonalButton(onClick = onClick, modifier = modifier.heightIn(min = small + 4.dp), enabled = enabled, shapes = androidx.compose.material3.ButtonDefaults.shapes(),
        contentPadding = androidx.compose.material3.ButtonDefaults.contentPaddingFor(small + 4.dp)) { Text(label, maxLines = 1) }
}

@Composable
fun Chip(p: Pal, label: String, selected: Boolean, onClick: () -> Unit) {
    val k = p.k
    if (k != null) { DesignChip(k, label, selected, onClick); return }
    androidx.compose.material3.FilterChip(selected = selected, onClick = onClick, label = { Text(label) },
        leadingIcon = if (selected) ({ androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Rounded.Check, null, Modifier.size(18.dp)) }) else null)
}

/** A list row: icon/emoji, title, subtitle, optional trailing. A ruled log line on Shell, a tonal card on Material. */
@Composable
fun ListRow(p: Pal, title: String, sub: String, icon: String, depth: Int, onClick: () -> Unit, trailing: @Composable RowScope.() -> Unit = {}) {
    val shell = p.k != null
    val mod = if (shell) Modifier.fillMaxWidth().bTop(1.dp, p.line).press(onClick).padding(start = 20.dp + (depth * 16).dp, end = 20.dp, top = 10.dp, bottom = 10.dp)
    else Modifier.fillMaxWidth().padding(start = 16.dp + (depth * 14).dp, end = 16.dp, top = 3.dp, bottom = 3.dp).clip(p.card).background(MaterialTheme.colorScheme.surfaceContainerLow).press(onClick).padding(16.dp, 12.dp)
    Row(mod, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (shell) DText(icon.ifBlank { "·" }, 13.5f, p.fg, Modifier.width(18.dp), weight = 800, family = p.family)
        else Txt(p, icon.ifBlank { "📄" }, 20f, modifier = Modifier.width(26.dp))
        Column(Modifier.weight(1f)) {
            Txt(p, title.ifBlank { "Untitled" }, if (shell) 13.5f else 16f, if (shell) 400 else 600, maxLines = 1)
            if (sub.isNotBlank()) Txt(p, sub, 13f, dim = true, maxLines = 1)
        }
        trailing()
    }
}

@Composable
fun Dialog(p: Pal, title: String, onDismiss: () -> Unit, confirm: String? = null, onConfirm: () -> Unit = {}, destructive: Boolean = false, body: String? = null, content: (@Composable ColumnScope.() -> Unit)? = null) {
    val k = p.k
    if (k != null) DesignDialog(k, onDismiss, title, body, confirm ?: "Close", if (confirm != null) onConfirm else onDismiss, dismissLabel = if (confirm != null) "Cancel" else null, destructive = destructive, content = content)
    else AlertDialog(
        onDismissRequest = onDismiss, title = { Text(title) },
        text = { Column { if (body != null) Text(body); if (content != null) content() } },
        confirmButton = { TextButton(if (confirm != null) onConfirm else onDismiss) { Text(confirm ?: "Close", color = if (destructive) MaterialTheme.colorScheme.error else Color.Unspecified) } },
        dismissButton = if (confirm != null) ({ TextButton(onDismiss) { Text("Cancel") } }) else null
    )
}
