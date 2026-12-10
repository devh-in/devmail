package `in`.devh.mail.feature.inbox.design

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import `in`.devh.mail.ui.design.*

/** One app on Shell's key row: its `:x` shortcut, name and action. */
internal data class ShellApp(val key: String, val short: String, val name: String, val go: () -> Unit)

internal fun shellApps(a: DesignInboxActions) = listOf(
    ShellApp("chat", "t", "chat", a.onChat),
    ShellApp("meet", "m", "meet", a.onMeet),
    ShellApp("calendar", "k", "cal", a.onCalendar),
    ShellApp("drive", "v", "drive", a.onDrive),
    ShellApp("forms", "o", "forms", a.onForms),
    ShellApp("docs", "d", "docs", a.onDocs),
)

/** Shell's bottom sheet: a square, bordered terminal pane rising from the bottom. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ShellSheet(t: DesignTokens, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = t.bg,
        shape = RectangleShape,
        dragHandle = null,
        tonalElevation = 0.dp,
    ) {
        Column(Modifier.fillMaxWidth().bTop(1.dp, t.ink).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(vertical = 12.dp)) {
            DText("──", 14f, t.dim, Modifier.align(Alignment.CenterHorizontally).padding(bottom = 4.dp), family = JetBrainsMono)
            content()
        }
    }
}

@Composable
private fun ShellLine(t: DesignTokens, text: String, on: Boolean = false, color: androidx.compose.ui.graphics.Color = t.ink, trailing: (@Composable () -> Unit)? = null, onClick: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.press(onClick) else Modifier).padding(horizontal = 20.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DText(if (on) ">" else " ", 14f, t.acc, Modifier.width(18.dp), weight = 800, family = JetBrainsMono)
        DText(text, 14f, color, Modifier.weight(1f), weight = 700, family = JetBrainsMono)
        trailing?.invoke()
    }
}

/** `:more`: the apps not on the key row, and the bar editor (Mail first, up to five, synced with the profile). */
@Composable
internal fun ShellMoreSheet(t: DesignTokens, actions: DesignInboxActions, bar: List<String>, onDismiss: () -> Unit) {
    var editing by remember { mutableStateOf(false) }
    val apps = shellApps(actions)
    ShellSheet(t, onDismiss) {
        if (!editing) {
            DText("# apps", 13f, t.acc, Modifier.padding(horizontal = 20.dp, vertical = 6.dp), weight = 800, family = JetBrainsMono)
            apps.filter { it.key !in bar }.forEach { a ->
                ShellLine(t, ":${a.short} ${a.name}", trailing = { DText("↵", 14f, t.dim, family = JetBrainsMono) }) { onDismiss(); a.go() }
            }
            Box(Modifier.padding(vertical = 6.dp).fillMaxWidth().height(1.dp).bTop(1.dp, t.line))
            ShellLine(t, ":edit bar", color = t.acc) { editing = true }
        } else {
            val all = listOf("mail") + apps.map { it.key }
            var order by remember { mutableStateOf(bar + all.filter { it !in bar }) }
            var chosen by remember { mutableStateOf(bar.toSet()) }
            DText("# bar   mail first · max 5 · synced", 13f, t.acc, Modifier.padding(horizontal = 20.dp, vertical = 6.dp), weight = 800, family = JetBrainsMono)
            order.forEachIndexed { i, key ->
                val on = key in chosen
                val locked = key == "mail"
                val name = if (key == "mail") "mail" else apps.first { it.key == key }.name
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    DText(
                        if (on) "[x]" else "[ ]", 14f, if (on) t.acc else t.dim,
                        Modifier.then(if (!locked && (on || chosen.size < 5)) Modifier.press({ chosen = if (on) chosen - key else chosen + key }) else Modifier).padding(vertical = 9.dp, horizontal = 2.dp),
                        weight = 800, family = JetBrainsMono,
                    )
                    DText(name + if (locked) "  (fixed)" else "", 14f, if (on) t.ink else t.dim, Modifier.weight(1f).padding(start = 12.dp), weight = 700, family = JetBrainsMono)
                    if (!locked) {
                        if (i <= 1) Spacer(Modifier.width(39.dp)) else DText("↑", 15f, t.ink, Modifier.press({ order = order.toMutableList().also { java.util.Collections.swap(it, i, i - 1) } }, "Move $name up").padding(horizontal = 12.dp, vertical = 8.dp), weight = 800, family = JetBrainsMono)
                        if (i >= order.lastIndex) Spacer(Modifier.width(39.dp)) else DText("↓", 15f, t.ink, Modifier.press({ order = order.toMutableList().also { java.util.Collections.swap(it, i, i + 1) } }, "Move $name down").padding(horizontal = 12.dp, vertical = 8.dp), weight = 800, family = JetBrainsMono)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f).height(40.dp).border(1.dp, t.line).press({ editing = false }), contentAlignment = Alignment.Center) {
                    DText(":q cancel", 13f, t.ink, family = JetBrainsMono)
                }
                Box(Modifier.weight(1f).height(40.dp).border(1.dp, t.ink).press({ actions.onNavChange(order.filter { it in chosen }); onDismiss() }), contentAlignment = Alignment.Center) {
                    DText(":w save", 13f, t.acc, weight = 800, family = JetBrainsMono)
                }
            }
        }
    }
}
