package `in`.devh.mail.feature.inbox.design

import androidx.compose.foundation.background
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

internal fun shellApps(open: (String) -> Unit) = listOf(
    Triple("chat", "t", "chat"),
    Triple("meet", "m", "meet"),
    Triple("calendar", "k", "cal"),
    Triple("drive", "v", "drive"),
    Triple("forms", "o", "forms"),
    Triple("docs", "d", "docs"),
).map { (key, short, name) -> ShellApp(key, short, name) { open(key) } }

/** Shell's main frame: the key row stays at the bottom and only the page above it changes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ShellFrame(
    tab: String, bar: List<String>, barsHidden: Boolean,
    onTab: (String) -> Unit, onNavChange: (List<String>) -> Unit,
    chatUnread: Int = 0,
    page: @Composable () -> Unit,
) {
    val dark = LocalDesignDark.current
    val t = remember(dark) { designTokens(DesignStyle.SHELL, dark) }
    var more by remember { mutableStateOf(false) }
    val apps = shellApps(onTab)
    // The keyboard covers the row, so drop it then; otherwise it takes the navigation bar inset from the page.
    val showBar = !barsHidden && !WindowInsets.isImeVisible
    Column(Modifier.fillMaxSize().background(t.bg)) {
        Box(Modifier.weight(1f).then(if (showBar) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier)) { page() }
        if (showBar) Row(
            Modifier.fillMaxWidth().bTop(1.dp, t.line).navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            bar.ifEmpty { listOf("mail") }.forEach { key ->
                val name = if (key == "mail") "mail" else apps.firstOrNull { it.key == key }?.name
                val label = if (key == "chat" && chatUnread > 0) "$name(${if (chatUnread > 99) "99+" else chatUnread})" else name
                if (name != null) ShellKey(label.orEmpty(), Modifier.weight(1f), t, selected = key == tab) { onTab(key) }
            }
            ShellKey("⋯", Modifier.weight(.6f), t) { more = true }
        }
    }
    if (more) ShellMoreSheet(t, apps, bar, onNavChange, onDismiss = { more = false })
}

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
internal fun ShellMoreSheet(t: DesignTokens, apps: List<ShellApp>, bar: List<String>, onNavChange: (List<String>) -> Unit, onDismiss: () -> Unit) {
    var editing by remember { mutableStateOf(false) }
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
                Box(Modifier.weight(1f).height(40.dp).border(1.dp, t.ink).press({ onNavChange(order.filter { it in chosen }); onDismiss() }), contentAlignment = Alignment.Center) {
                    DText(":w save", 13f, t.acc, weight = 800, family = JetBrainsMono)
                }
            }
        }
    }
}
