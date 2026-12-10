package `in`.devh.mail.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

// Shared pieces for the Shell layouts of Calendar, Drive and Forms, in the voice of Shell mail and
// chat: a `~/path` header, ruled log lines, `# comments`, `[actions]` and a `:command` bar.

/** `←  ~/drive/photos` with text actions on the right. [path] is shown as given (already lowercased). */
@Composable
fun ShellHeader(k: DK, path: String, onBack: (() -> Unit)?, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 12.dp).height(56.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) ShellBack(k.fg, k.t.line, onBack)
        DText(path, 20f, k.fg, Modifier.weight(1f), weight = 800, family = k.family, maxLines = 1)
        trailing()
    }
}

/** A text action in a Shell header or row: `[label]` bold when [strong], dim otherwise. */
@Composable
fun ShellAction(k: DK, label: String, onClick: () -> Unit, strong: Boolean = false, enabled: Boolean = true) {
    DText(if (strong) "[$label]" else label, 13f, (if (strong) k.fg else k.dim).copy(alpha = if (enabled) 1f else .4f),
        Modifier.then(if (enabled) Modifier.press(onClick, label) else Modifier).padding(horizontal = 8.dp, vertical = 10.dp),
        weight = if (strong) 800 else 400, family = k.family)
}

/** One ruled log line: a fixed-width [mark], the [title] and a dim [meta] line, then [trailing]. */
@Composable
fun ShellLine(k: DK, mark: String, title: String, meta: String?, onClick: (() -> Unit)?, bold: Boolean = false, onLong: (() -> Unit)? = null, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().bTop(1.dp, k.t.line).then(if (onClick != null) Modifier.press(onClick, onLong = onLong) else Modifier).padding(start = 20.dp, end = 12.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        DText(mark, 13.5f, k.fg, Modifier.width(22.dp), weight = 800, family = k.family, maxLines = 1)
        Column(Modifier.weight(1f)) {
            DText(title, 13.5f, k.fg, weight = if (bold) 800 else 400, family = k.family, maxLines = 1)
            if (!meta.isNullOrBlank()) DText(meta, 12.5f, k.dim, family = k.family, maxLines = 1)
        }
        trailing()
    }
}

/** `# a comment`, dim: section labels, notes and empty states. */
@Composable
fun ShellComment(k: DK, text: String, modifier: Modifier = Modifier) {
    DText("# $text", 12.5f, k.dim, modifier.padding(horizontal = 20.dp, vertical = 10.dp), weight = 700, family = k.family, lh = 1.4f)
}

/** `! error` and a retry. */
@Composable
fun ShellError(k: DK, text: String, onRetry: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
        DText("! $text", 13.5f, k.fg, weight = 800, family = k.family)
        if (onRetry != null) ShellAction(k, "retry", onRetry, strong = true)
    }
}

/** The page's main action as a floating key in the bottom corner. The caller handles window insets. */
@Composable
fun ShellFab(k: DK, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.padding(16.dp).background(k.action).press(onClick, label).padding(horizontal = 18.dp, vertical = 14.dp)) {
        DText(":$label", 13.5f, k.onAction, weight = 700, family = k.family)
    }
}

/** A text meter: `[#######.......] 48%`. */
fun shellMeter(frac: Float, width: Int = 16): String {
    val n = (frac.coerceIn(0f, 1f) * width).toInt()
    return "[" + "#".repeat(n) + ".".repeat(width - n) + "]"
}

/** Shell's back key: a bordered square arrow with a full-size touch target. */
@Composable
fun ShellBack(ink: androidx.compose.ui.graphics.Color, line: androidx.compose.ui.graphics.Color, onBack: () -> Unit) {
    Box(Modifier.size(width = 46.dp, height = 48.dp).press(onBack, "Back"), Alignment.CenterStart) {
        Box(Modifier.size(34.dp).border(1.dp, line), Alignment.Center) { DText("←", 16f, ink, weight = 700, family = JetBrainsMono) }
    }
}

/** A Shell form field: a dim `# label` over a ruled line. */
@Composable
fun ShellInput(k: DK, label: String, value: String, onChange: (String) -> Unit, single: Boolean = true, keyboard: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default, onDone: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        DText("# $label", 12.5f, k.dim, family = k.family, weight = 700)
        DField(value, onChange, "", k.fg, k.dim, k.family, 14f,
            modifier = Modifier.fillMaxWidth().bBottom(1.dp, k.t.line).semantics { contentDescription = label },
            lines = if (single) 1 else 5, keyboard = keyboard, actions = androidx.compose.foundation.text.KeyboardActions(onDone = onDone?.let { f -> { f() } }))
    }
}

/** `[x] label`: Shell's switch. */
@Composable
fun ShellToggle(k: DK, label: String, on: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    DText("${if (on) "[x]" else "[ ]"} $label", 14f, k.fg, modifier.fillMaxWidth().press({ onChange(!on) }).padding(vertical = 12.dp), family = k.family)
}
