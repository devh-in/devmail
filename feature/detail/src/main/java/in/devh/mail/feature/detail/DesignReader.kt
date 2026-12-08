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
                    Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("from" to "${m.fromName} <${m.fromEmail}>", "to" to m.to.ifBlank { "me" }, "date" to longDate(m.dateMillis, m.use24), "thread" to "${m.messageCount} message${if (m.messageCount == 1) "" else "s"}" + if (m.attachmentCount > 0) " · ${m.attachmentCount} att" else "").forEach { (k, v) ->
                            Row { DText(k, 13f, t.dim, Modifier.width(64.dp), family = f); DText(v, 13f, t.ink, Modifier.weight(1f), family = f, maxLines = 1) }
                        }
                    }
                }
                Box(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp).fillMaxWidth().height(1.dp).background(t.line))
            }
        }
        DesignStyle.DECK -> {
            val f = SpaceGrotesk
            Column(Modifier.fillMaxWidth().background(t.bg).statusBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(CircleShape).press(m.onBack, "Back to deck"), contentAlignment = Alignment.Center) { DText("⌃", 22f, t.onBg, weight = 700, family = f) }
                    Spacer(Modifier.weight(1f))
                    DText("${m.messageCount} message${if (m.messageCount == 1) "" else "s"}", 14f, t.onBgDim, family = f)
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.size(44.dp).clip(CircleShape).press(m.onStar, "Star"), contentAlignment = Alignment.Center) { DText(if (m.starred) "★" else "☆", 22f, if (m.starred) t.tag else t.onBg, family = f) }
                }
                Box(Modifier.padding(horizontal = 10.dp).fillMaxWidth().height(10.dp).clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(t.card3))
                Box(Modifier.padding(horizontal = 5.dp).fillMaxWidth().height(10.dp).clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(t.card2))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(t.card).padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    DText(m.subject, 30f, t.ink, weight = 700, family = f, ls = -0.03f, lh = 1.08f)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(36.dp).clip(CircleShape).background(t.bg), contentAlignment = Alignment.Center) { DText(m.fromName.take(1).uppercase(), 15f, Color.White, weight = 700, family = f) }
                        Column(Modifier.weight(1f)) {
                            Row { DText(m.fromName, 14f, t.ink, weight = 600, family = f, maxLines = 1); DText("  to ${m.to.ifBlank { "you" }.substringBefore(',')}", 14f, t.dim, family = f, maxLines = 1) }
                            DText(longDate(m.dateMillis, m.use24), 13f, t.dim, family = f)
                        }
                    }
                }
            }
        }
        DesignStyle.DAY -> {
            val f = InstrumentSans
            Column(Modifier.fillMaxWidth().background(t.bg).statusBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).press(m.onBack, "Back to today"), contentAlignment = Alignment.Center) { DText("←", 22f, t.ink, family = f) }
                    Spacer(Modifier.weight(1f))
                    val ago = ((System.currentTimeMillis() - m.dateMillis) / 60000).coerceAtLeast(0)
                    val agoText = when { ago < 1 -> "just now"; ago < 60 -> "$ago min ago"; ago < 1440 -> "${ago / 60} h ago"; else -> "${ago / 1440} d ago" }
                    DText("Arrived ${clock(m.dateMillis, m.use24)} · $agoText", 13.5f, t.dim, family = f, tabular = true)
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.size(44.dp).press(m.onArchive, "Archive"), contentAlignment = Alignment.Center) { DText("⤓", 20f, t.ink, family = f) }
                }
                DayTimeline(t, m.dateMillis, Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp))
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 6.dp)) {
                    DText(m.subject, 28f, t.ink, weight = 700, family = f, ls = -0.03f, lh = 1.1f)
                    Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(36.dp).clip(CircleShape).background(t.ev), contentAlignment = Alignment.Center) { DText(m.fromName.take(1).uppercase(), 15f, t.evInk, weight = 700, family = f) }
                        Column {
                            DText(m.fromName, 14f, t.ink, weight = 600, family = f, maxLines = 1)
                            DText("to ${m.to.ifBlank { "you" }.substringBefore(',')} · thread of ${m.messageCount}", 13f, t.dim, family = f, maxLines = 1)
                        }
                    }
                }
            }
        }
        DesignStyle.SLAB -> {
            val f = FamiljenGrotesk
            val mono = PlexMono
            Column(Modifier.fillMaxWidth().background(t.bg).statusBarsPadding()) {
                Row(Modifier.fillMaxWidth().height(52.dp).bBottom(3.dp, t.ink)) {
                    Box(Modifier.width(64.dp).fillMaxHeight().bRight(2.dp, t.ink).press(m.onBack, "Back"), contentAlignment = Alignment.Center) { DText("←", 22f, t.ink, weight = 700, family = f) }
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) { DText("${m.messageCount} mail${if (m.messageCount == 1) "" else "s"}", 13f, t.ink, family = mono) }
                    Box(Modifier.width(64.dp).fillMaxHeight().bLeft(2.dp, t.ink).press(m.onStar, "Star"), contentAlignment = Alignment.Center) { DText(if (m.starred) "★" else "☆", 20f, t.ink, weight = 700, family = f) }
                }
                Box(Modifier.fillMaxWidth().background(t.acc).bBottom(3.dp, t.ink).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 18.dp)) {
                    DText(m.subject, 38f, Color.Black, weight = 700, family = f, ls = -0.05f, lh = 0.98f, maxLines = 4)
                }
                Column(Modifier.fillMaxWidth().bBottom(3.dp, t.ink)) {
                    listOf("from" to m.fromName, "when" to longDate(m.dateMillis, m.use24), "thread" to "${m.messageCount} mail${if (m.messageCount == 1) "" else "s"}").forEachIndexed { i, (k, v) ->
                        Row(Modifier.fillMaxWidth().then(if (i < 2) Modifier.bBottom(1.dp, t.ink) else Modifier).height(IntrinsicSize.Min)) {
                            DText(k, 12.5f, t.ink, Modifier.width(76.dp).fillMaxHeight().bRight(2.dp, t.ink).padding(12.dp, 8.dp), family = mono)
                            DText(v, 12.5f, t.ink, Modifier.weight(1f).padding(12.dp, 8.dp), family = mono, weight = if (i == 0) 600 else 400, maxLines = 1)
                        }
                    }
                }
            }
        }
        DesignStyle.MATERIAL -> Unit
    }
}

/** Day's time strip: the arrival hour as a dot on a 06 to 23 rule. */
@Composable
private fun DayTimeline(t: DesignTokens, arrived: Long, modifier: Modifier) {
    val f = InstrumentSans
    val z = Instant.ofEpochMilli(arrived).atZone(ZoneId.systemDefault())
    val h = (z.hour + z.minute / 60f).coerceIn(6f, 23f)
    val nowH = LocalTime.now().let { it.hour + it.minute / 60f }.coerceIn(6f, 23f)
    Column(modifier) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(26.dp)) {
            Box(Modifier.fillMaxWidth().padding(top = 12.dp).height(2.dp).background(t.line))
            val w = maxWidth
            Box(Modifier.offset(x = w * ((nowH - 6f) / 17f), y = 11.dp).size(3.dp).background(t.ink))
            Box(Modifier.offset(x = w * ((h - 6f) / 17f) - 8.dp, y = 5.dp).size(16.dp).clip(CircleShape).background(t.acc))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { listOf("06", "09", "12", "15", "18", "21").forEach { DText(it, 11.5f, t.dim, family = f, tabular = true) } }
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
        DesignStyle.DECK -> {
            val f = SpaceGrotesk
            Row(Modifier.fillMaxWidth().background(t.card).bTop(1.dp, t.line).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DeckPill("Archive", false, t, f, Modifier.weight(1f)) { m.onArchive() }
                Box(Modifier.weight(1f)) { DeckPill("Later", false, t, f, Modifier.fillMaxWidth()) { snooze = true }; SnoozeMenu(snooze, { snooze = false }, m) }
                DeckPill("Reply", true, t, f, Modifier.weight(1f)) { m.onReply() }
            }
        }
        DesignStyle.DAY -> {
            val f = InstrumentSans
            Column(Modifier.fillMaxWidth().background(t.bg).bTop(1.dp, t.line).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DText("Bring it back", 13f, t.dim, family = f)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    snoozePresets(m.use24).forEach { (label, at, ms) ->
                        Column(Modifier.weight(1f).height(52.dp).bordered(t.line).clip(RoundedCornerShape(14.dp)).press({ m.onSnooze(ms) }), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            DText(label, 14f, t.ink, family = f, lh = 1.2f, maxLines = 1); DText(at, 12f, t.dim, family = f, tabular = true)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f).height(54.dp).clip(RoundedCornerShape(27.dp)).background(t.ink).press(m.onReply), contentAlignment = Alignment.Center) { DText("Reply", 16f, t.bg, weight = 600, family = f) }
                    Box(Modifier.height(54.dp).bordered(t.line, 27.dp).clip(RoundedCornerShape(27.dp)).press(m.onForward).padding(horizontal = 20.dp), contentAlignment = Alignment.Center) { DText("Fwd", 15f, t.ink, family = f) }
                    Box(Modifier.height(54.dp).bordered(t.line, 27.dp).clip(RoundedCornerShape(27.dp)).press(m.onTrash).padding(horizontal = 20.dp), contentAlignment = Alignment.Center) { DText("Delete", 15f, t.ink, family = f) }
                }
            }
        }
        DesignStyle.SLAB -> {
            val f = FamiljenGrotesk
            Column(Modifier.fillMaxWidth().background(t.bg).bTop(3.dp, t.ink).navigationBarsPadding().padding(bottom = 18.dp)) {
                Row(Modifier.fillMaxWidth().height(58.dp)) {
                    Box(Modifier.weight(1f).fillMaxHeight().background(t.ink).press(m.onReply), contentAlignment = Alignment.Center) { DText("Reply", 15f, t.bg, weight = 700, family = f) }
                    SlabCell("All", t, f, Modifier.weight(1f), left = true) { m.onReplyAll() }
                    SlabCell("Fwd", t, f, Modifier.weight(1f), left = true) { m.onForward() }
                }
                Row(Modifier.fillMaxWidth().height(58.dp).bTop(2.dp, t.ink)) {
                    SlabCell("Archive", t, f, Modifier.weight(1f)) { m.onArchive() }
                    Box(Modifier.weight(1f)) { SlabCell("Later", t, f, Modifier.fillMaxWidth(), left = true) { snooze = true }; SnoozeMenu(snooze, { snooze = false }, m) }
                    SlabCell("Delete", t, f, Modifier.weight(1f), left = true) { m.onTrash() }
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

@Composable
private fun SlabCell(label: String, t: DesignTokens, f: androidx.compose.ui.text.font.FontFamily, modifier: Modifier, left: Boolean = false, onClick: () -> Unit) {
    Box(modifier.height(58.dp).then(if (left) Modifier.bLeft(2.dp, t.ink) else Modifier).press(onClick), contentAlignment = Alignment.Center) { DText(label, 15f, t.ink, weight = 700, family = f) }
}

@Composable
private fun DeckPill(label: String, primary: Boolean, t: DesignTokens, f: androidx.compose.ui.text.font.FontFamily, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier.height(52.dp).clip(shape).then(if (primary) Modifier.background(t.bg) else Modifier.border(1.dp, t.line, shape)).press(onClick),
        contentAlignment = Alignment.Center
    ) { DText(label, 15f, if (primary) Color.White else t.ink, weight = 600, family = f) }
}

/** Text / HTML / HTML+images switch in the active design's voice. Returns true when drawn. */
@Composable
internal fun DesignBodyModes(labels: List<String>, selected: Int, onSelect: (Int) -> Unit): Boolean {
    val style = LocalDesignStyle.current
    if (style == DesignStyle.MATERIAL) return false
    val dark = LocalDesignDark.current
    val t = remember(style, dark) { designTokens(style, dark) }
    val f = when (style) { DesignStyle.SHELL -> JetBrainsMono; DesignStyle.DECK -> SpaceGrotesk; DesignStyle.DAY -> InstrumentSans; else -> FamiljenGrotesk }
    val fg = if (style == DesignStyle.DECK) t.onBg else t.ink
    val dim = if (style == DesignStyle.DECK) t.onBgDim else t.dim
    when (style) {
        DesignStyle.SHELL -> Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            labels.forEachIndexed { i, l -> DText(if (i == selected) "[$l]" else " $l ", 12f, if (i == selected) t.acc else dim, Modifier.press({ onSelect(i) }).padding(vertical = 6.dp), weight = if (i == selected) 800 else 400, family = f) }
        }
        DesignStyle.SLAB -> Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).border(3.dp, t.ink)) {
            labels.forEachIndexed { i, l ->
                Box(Modifier.weight(1f).background(if (i == selected) t.ink else Color.Transparent).press({ onSelect(i) }).padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                    DText(l, 13f, if (i == selected) t.bg else t.ink, weight = 700, family = f, maxLines = 1)
                }
            }
        }
        else -> Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            labels.forEachIndexed { i, l ->
                val on = i == selected
                Box(Modifier.clip(CircleShape).background(if (on) t.ink else (if (style == DesignStyle.DECK) t.card2 else t.soft)).press({ onSelect(i) }).padding(horizontal = 14.dp, vertical = 8.dp)) {
                    DText(l, 12f, if (on) (if (style == DesignStyle.DECK) t.card else t.bg) else t.dim, weight = 600, family = f, maxLines = 1)
                }
            }
        }
    }
    return true
}

/** A small text action (quoted text, copy raw) in the active design's voice. Returns true when drawn. */
@Composable
internal fun DesignTextAction(label: String, glyph: String, onClick: () -> Unit): Boolean {
    val style = LocalDesignStyle.current
    if (style == DesignStyle.MATERIAL) return false
    val dark = LocalDesignDark.current
    val t = remember(style, dark) { designTokens(style, dark) }
    val f = when (style) { DesignStyle.SHELL -> JetBrainsMono; DesignStyle.DECK -> SpaceGrotesk; DesignStyle.DAY -> InstrumentSans; else -> FamiljenGrotesk }
    val c = when (style) { DesignStyle.DECK -> t.onBg; DesignStyle.SLAB -> t.ink; else -> t.acc }
    when (style) {
        DesignStyle.SHELL -> DText("[$glyph] $label", 12f, c, Modifier.press(onClick).padding(horizontal = 20.dp, vertical = 10.dp), family = f)
        DesignStyle.SLAB -> Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).border(2.dp, t.ink).press(onClick).padding(horizontal = 12.dp, vertical = 6.dp)) { DText(label, 13f, t.ink, weight = 700, family = f) }
        else -> Box(Modifier.padding(horizontal = 20.dp, vertical = 6.dp).clip(CircleShape).background(if (style == DesignStyle.DECK) t.card2 else t.soft).press(onClick).padding(horizontal = 14.dp, vertical = 8.dp)) { DText(label, 12f, if (style == DesignStyle.DECK) t.ink else c, weight = 600, family = f) }
    }
    return true
}
