package `in`.devh.mail.feature.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import `in`.devh.mail.ui.design.*
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Everything a design's reading chrome shows, and what its buttons do. */
internal class ReaderModel(
    val subject: String,
    val fromName: String,
    val fromEmail: String,
    val to: String,
    val dateMillis: Long,
    val messageCount: Int,
    val attachmentCount: Int,
    val starred: Boolean,
    val use24: Boolean,
    val onBack: () -> Unit,
    val onStar: () -> Unit,
    val onArchive: () -> Unit,
    val onTrash: () -> Unit,
    val onUnread: () -> Unit,
    val onReply: () -> Unit,
    val onReplyAll: () -> Unit,
    val onForward: () -> Unit,
    val onSnooze: (Long) -> Unit,
)

private fun fmt(ms: Long, p: String) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern(p, Locale.getDefault()))
private fun clock(ms: Long, use24: Boolean) = fmt(ms, if (use24) "HH:mm" else "h:mm a")
private fun longDate(ms: Long, use24: Boolean) = fmt(ms, "EEE d MMM") + ", " + clock(ms, use24)

/** Snooze presets as (label, clock label, epoch millis). */
internal fun snoozePresets(use24: Boolean): List<Triple<String, String, Long>> {
    val now = java.time.ZonedDateTime.now()
    val later = now.plusHours(3).withMinute(0).withSecond(0).withNano(0)
    var evening = now.withHour(18).withMinute(0).withSecond(0).withNano(0)
    if (!evening.isAfter(now.plusMinutes(30))) evening = evening.plusDays(1)
    val tomorrow = now.plusDays(1).withHour(9).withMinute(0).withSecond(0).withNano(0)
    fun c(z: java.time.ZonedDateTime) = clock(z.toInstant().toEpochMilli(), use24)
    return listOf(
        Triple("In a few hours", c(later), later.toInstant().toEpochMilli()),
        Triple("Evening", c(evening), evening.toInstant().toEpochMilli()),
        Triple("Tomorrow", c(tomorrow), tomorrow.toInstant().toEpochMilli()),
    )
}

@Composable
private fun SnoozeMenu(open: Boolean, onDismiss: () -> Unit, m: ReaderModel) {
    DropdownMenu(open, onDismiss) {
        snoozePresets(m.use24).forEach { (label, at, ms) ->
            DropdownMenuItem(text = { Text("$label · $at") }, onClick = { onDismiss(); m.onSnooze(ms) })
        }
    }
}

/** Top chrome plus the subject block, per design. */
@Composable
internal fun DesignReaderTop(style: DesignStyle, t: DesignTokens, m: ReaderModel) {
    when (style) {
        DesignStyle.SHELL -> {
            val f = JetBrainsMono
            Column(Modifier.fillMaxWidth().background(t.bg).statusBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                    DText("‹ q inbox", 14f, t.ink, Modifier.fillMaxHeight().press(m.onBack, "Back").wrapContentHeight(Alignment.CenterVertically), family = f)
                    Spacer(Modifier.weight(1f))
                    DText(if (m.starred) "* starred" else "s star", 13f, if (m.starred) t.acc else t.dim, Modifier.press(m.onStar, "Star").padding(vertical = 12.dp), family = f)
                }
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp)) {
                    DText(m.subject, 22f, t.ink, weight = 800, family = f, ls = -0.02f, lh = 1.2f)
                    Row(Modifier.padding(top = 16.dp).fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("from" to "${m.fromName} <${m.fromEmail}>", "to" to m.to.ifBlank { "me" }, "date" to longDate(m.dateMillis, m.use24), "thread" to "${m.messageCount} message${if (m.messageCount == 1) "" else "s"}" + if (m.attachmentCount > 0) " · ${m.attachmentCount} att" else "").forEach { (k, v) ->
                                Row { DText(k, 13f, t.dim, Modifier.width(56.dp), family = f); DText(v, 13f, t.ink, Modifier.weight(1f), family = f, maxLines = 2) }
                            }
                        }
                        Box(Modifier.size(52.dp).border(1.dp, t.ink).background(t.line.copy(alpha = .35f)), contentAlignment = Alignment.Center) {
                            DText(m.fromName.take(1).uppercase().ifBlank { "?" }, 22f, t.acc, weight = 800, family = f)
                        }
                    }
                }
                Box(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp).fillMaxWidth().height(1.dp).background(t.line))
            }
        }
        DesignStyle.MATERIAL -> Unit
    }
}



/** Action bar, per design. */
@Composable
internal fun DesignReaderBottom(style: DesignStyle, t: DesignTokens, m: ReaderModel) {
    var snooze by remember { mutableStateOf(false) }
    when (style) {
        DesignStyle.SHELL -> {
            val f = JetBrainsMono
            Column(Modifier.fillMaxWidth().background(t.bg).bTop(1.dp, t.ink).navigationBarsPadding().padding(bottom = 14.dp)) {
                Row(Modifier.fillMaxWidth().height(52.dp)) {
                    Box(Modifier.weight(1f).fillMaxHeight().background(t.acc).press(m.onReply), contentAlignment = Alignment.Center) { DText("r reply", 13.5f, t.accInk, weight = 700, family = f) }
                    ShellCell("R all", t, f, Modifier.weight(1f)) { m.onReplyAll() }
                    ShellCell("f fwd", t, f, Modifier.weight(1f)) { m.onForward() }
                }
                Row(Modifier.fillMaxWidth().height(52.dp).bTop(1.dp, t.line)) {
                    ShellCell("a archive", t, f, Modifier.weight(1f), left = false) { m.onArchive() }
                    Box(Modifier.weight(1f)) { ShellCell("s snooze", t, f, Modifier.fillMaxWidth()) { snooze = true }; SnoozeMenu(snooze, { snooze = false }, m) }
                    ShellCell("d delete", t, f, Modifier.weight(1f)) { m.onTrash() }
                }
            }
        }
        DesignStyle.MATERIAL -> Unit
    }
}

private fun Modifier.bordered(c: Color, r: androidx.compose.ui.unit.Dp = 14.dp): Modifier = this.then(Modifier.border(1.dp, c, RoundedCornerShape(r)))

@Composable
private fun ShellCell(label: String, t: DesignTokens, f: androidx.compose.ui.text.font.FontFamily, modifier: Modifier, left: Boolean = true, onClick: () -> Unit) {
    Box(modifier.height(52.dp).then(if (left) Modifier.bLeft(1.dp, t.line) else Modifier).press(onClick), contentAlignment = Alignment.Center) { DText(label, 13.5f, t.ink, family = f) }
}





/** Text / HTML / HTML+images switch in Shell's voice. Returns true when drawn (false on Material). */
@Composable
internal fun DesignBodyModes(labels: List<String>, selected: Int, onSelect: (Int) -> Unit): Boolean {
    val style = LocalDesignStyle.current
    if (style == DesignStyle.MATERIAL) return false
    val dark = LocalDesignDark.current
    val t = remember(style, dark) { designTokens(style, dark) }
    val f = JetBrainsMono
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        labels.forEachIndexed { i, l -> DText(if (i == selected) "[$l]" else " $l ", 12f, if (i == selected) t.ink else t.dim, Modifier.press({ onSelect(i) }).padding(vertical = 6.dp), weight = if (i == selected) 800 else 400, family = f) }
    }
    return true
}

/** A small text action (quoted text, copy raw) in Shell's voice. Returns true when drawn (false on Material). */
@Composable
internal fun DesignTextAction(label: String, glyph: String, onClick: () -> Unit): Boolean {
    val style = LocalDesignStyle.current
    if (style == DesignStyle.MATERIAL) return false
    val dark = LocalDesignDark.current
    val t = remember(style, dark) { designTokens(style, dark) }
    DText("[$glyph] $label", 12f, t.ink, Modifier.press(onClick).padding(horizontal = 20.dp, vertical = 10.dp), weight = 700, family = JetBrainsMono)
    return true
}
