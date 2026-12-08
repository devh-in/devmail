package `in`.devh.mail.feature.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import `in`.devh.mail.ui.design.*
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

internal class ComposeChrome(
    val title: String,
    val to: String, val onTo: (String) -> Unit, val toEnabled: Boolean,
    val cc: String, val onCc: (String) -> Unit,
    val bcc: String, val onBcc: (String) -> Unit,
    val subject: String, val onSubject: (String) -> Unit,
    val canSend: Boolean, val sending: Boolean, val use24: Boolean,
    val attachmentCount: Int,
    val scheduledAt: Long?,
    val onClose: () -> Unit, val onTemplates: () -> Unit, val onSchedulePicker: () -> Unit,
    val onSchedule: (Long) -> Unit, val onAttach: () -> Unit, val onDrafts: () -> Unit, val onSend: () -> Unit,
)

private val emailKb = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Email)
private fun clock(ms: Long, use24: Boolean) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern(if (use24) "HH:mm" else "h:mm a"))

/** Header per design. */
@Composable
internal fun DesignComposeTop(style: DesignStyle, t: DesignTokens, c: ComposeChrome) {
    when (style) {
        DesignStyle.SHELL -> {
            val f = JetBrainsMono
            Row(Modifier.fillMaxWidth().background(t.bg).statusBarsPadding().padding(horizontal = 20.dp).height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                DText("~/compose", 16f, t.ink, weight = 800, family = f)
                Spacer(Modifier.weight(1f))
                DText(if (c.scheduledAt != null) "later ${clock(c.scheduledAt, c.use24)}" else "draft autosaves", 12.5f, t.dim, family = f)
            }
        }
        DesignStyle.DECK -> {
            val f = SpaceGrotesk
            Row(Modifier.fillMaxWidth().background(t.bg).statusBarsPadding().padding(start = 22.dp, end = 22.dp, top = 8.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(44.dp).clip(CircleShape).border(2.dp, t.onBg, CircleShape).press(c.onClose, "Discard"), contentAlignment = Alignment.Center) { DText("×", 22f, t.onBg, family = f) }
                Column(Modifier.weight(1f)) {
                    DText(c.title, 13f, t.onBgDim, family = f)
                    DText(c.subject.ifBlank { "No subject yet" }, 16f, t.onBg, weight = 600, family = f, maxLines = 1)
                }
                Box(Modifier.clip(RoundedCornerShape(20.dp)).border(1.dp, t.onBgDim, RoundedCornerShape(20.dp)).press(c.onTemplates).padding(horizontal = 14.dp, vertical = 10.dp)) { DText("Template", 13f, t.onBg, family = f) }
            }
        }
        DesignStyle.DAY -> {
            val f = InstrumentSans
            Row(Modifier.fillMaxWidth().background(t.bg).statusBarsPadding().padding(horizontal = 20.dp).height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                DText("Close", 16f, t.ink, Modifier.press(c.onClose, "Close").padding(vertical = 12.dp), family = f)
                Spacer(Modifier.weight(1f))
                DText("Draft saved", 13f, t.dim, family = f)
            }
        }
        DesignStyle.SLAB -> {
            val f = FamiljenGrotesk
            Row(Modifier.fillMaxWidth().background(t.bg).statusBarsPadding().height(IntrinsicSize.Min).bBottom(3.dp, t.ink)) {
                DText("Write", 52f, t.ink, Modifier.weight(1f).padding(start = 16.dp, end = 8.dp, top = 2.dp, bottom = 6.dp), weight = 700, family = f, ls = -0.06f, lh = 1f, maxLines = 1)
                Box(Modifier.width(96.dp).fillMaxHeight().bLeft(3.dp, t.ink).press(c.onClose, "Discard"), contentAlignment = Alignment.Center) { DText("Discard", 15f, t.ink, weight = 700, family = f) }
            }
        }
        DesignStyle.MATERIAL -> Unit
    }
}

/** To / Cc / Subject in the design's own form. */
@Composable
internal fun DesignComposeFields(style: DesignStyle, t: DesignTokens, c: ComposeChrome, showCc: Boolean, onToggleCc: () -> Unit) {
    when (style) {
        DesignStyle.SHELL -> {
            val f = JetBrainsMono
            Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                ShellLine("To:", c.to, c.onTo, t, f, c.toEnabled, emailKb)
                ShellLine("Cc:", c.cc, c.onCc, t, f, true, emailKb)
                if (showCc) ShellLine("Bcc:", c.bcc, c.onBcc, t, f, true, emailKb)
                ShellLine("Subject:", c.subject, c.onSubject, t, f, true, KeyboardOptions.Default)
                Box(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth().height(1.dp).background(t.line))
            }
        }
        DesignStyle.DECK -> {
            val f = SpaceGrotesk
            Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DText("To", 14f, t.dim, Modifier.width(28.dp), family = f)
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(t.tag).padding(horizontal = 12.dp, vertical = 6.dp)) {
                        DField(c.to, c.onTo, "recipient@domain", t.tagInk, t.tagInk.copy(alpha = .5f), f, 14f, 600, enabled = c.toEnabled, keyboard = emailKb)
                    }
                    Box(Modifier.size(34.dp).clip(CircleShape).border(1.dp, t.line, CircleShape).press(onToggleCc, "Add recipient"), contentAlignment = Alignment.Center) { DText("+", 18f, t.dim, family = f) }
                }
                if (showCc) {
                    Row(verticalAlignment = Alignment.CenterVertically) { DText("Cc", 14f, t.dim, Modifier.width(36.dp), family = f); DField(c.cc, c.onCc, "Cc", t.ink, t.dim, f, 14f, modifier = Modifier.weight(1f), keyboard = emailKb) }
                    Row(verticalAlignment = Alignment.CenterVertically) { DText("Bcc", 14f, t.dim, Modifier.width(36.dp), family = f); DField(c.bcc, c.onBcc, "Bcc", t.ink, t.dim, f, 14f, modifier = Modifier.weight(1f), keyboard = emailKb) }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(t.line))
                DField(c.subject, c.onSubject, "Subject", t.ink, t.dim, f, 22f, 700)
            }
        }
        DesignStyle.DAY -> {
            val f = InstrumentSans
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                DayRow("To", c.to, c.onTo, t, f, c.toEnabled, emailKb)
                if (showCc) { DayRow("Cc", c.cc, c.onCc, t, f, true, emailKb); DayRow("Bcc", c.bcc, c.onBcc, t, f, true, emailKb) }
                DayRow("Subject", c.subject, c.onSubject, t, f, true, KeyboardOptions.Default)
                if (!showCc) DText("Add Cc and Bcc", 13f, t.dim, Modifier.press(onToggleCc).padding(vertical = 10.dp), family = f)
            }
        }
        DesignStyle.SLAB -> {
            val f = FamiljenGrotesk
            val mono = PlexMono
            Column(Modifier.fillMaxWidth()) {
                SlabRow("To", c.to, c.onTo, t, f, mono, c.toEnabled, emailKb, 2.dp)
                SlabRow("Cc", c.cc, c.onCc, t, f, mono, true, emailKb, 2.dp)
                if (showCc) SlabRow("Bcc", c.bcc, c.onBcc, t, f, mono, true, emailKb, 2.dp)
                SlabRow("Subject", c.subject, c.onSubject, t, f, mono, true, KeyboardOptions.Default, 3.dp)
            }
        }
        DesignStyle.MATERIAL -> Unit
    }
}

@Composable
private fun ShellLine(k: String, v: String, on: (String) -> Unit, t: DesignTokens, f: androidx.compose.ui.text.font.FontFamily, enabled: Boolean, kb: KeyboardOptions) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
        DText(k, 14f, t.acc, Modifier.width(82.dp), family = f)
        DField(v, on, "", t.ink, t.dim, f, 14f, modifier = Modifier.weight(1f), enabled = enabled, keyboard = kb, cursor = t.acc)
    }
}

@Composable
private fun DayRow(k: String, v: String, on: (String) -> Unit, t: DesignTokens, f: androidx.compose.ui.text.font.FontFamily, enabled: Boolean, kb: KeyboardOptions) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).bBottom(1.dp, t.line), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        DText(k, 15f, t.dim, Modifier.width(56.dp), family = f, maxLines = 1)
        DField(v, on, "", t.ink, t.dim, f, 15f, modifier = Modifier.weight(1f), enabled = enabled, keyboard = kb, cursor = t.acc)
    }
}

@Composable
private fun SlabRow(k: String, v: String, on: (String) -> Unit, t: DesignTokens, f: androidx.compose.ui.text.font.FontFamily, mono: androidx.compose.ui.text.font.FontFamily, enabled: Boolean, kb: KeyboardOptions, rule: androidx.compose.ui.unit.Dp) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).bBottom(rule, t.ink)) {
        DText(k, 13f, t.ink, Modifier.width(92.dp).fillMaxHeight().bRight(2.dp, t.ink).padding(12.dp, 14.dp), family = mono)
        DField(v, on, "", t.ink, t.dim, f, 16f, if (k == "To") 700 else 400, Modifier.weight(1f).padding(12.dp), enabled = enabled, keyboard = kb)
    }
}

/** Day's "lands at" control: a slider from now to 23:00. Reads and writes the scheduled time. */
@Composable
internal fun DayLandsAt(t: DesignTokens, c: ComposeChrome, pick: Long?, onPick: (Long?) -> Unit) {
    val f = InstrumentSans
    val now = remember { ZonedDateTime.now() }
    val startMin = now.hour * 60 + now.minute
    val endMin = 23 * 60 + 30
    val pickMin = pick?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).let { z -> z.hour * 60 + z.minute } }
    val frac = pickMin?.let { ((it - startMin).toFloat() / (endMin - startMin)).coerceIn(0f, 1f) } ?: 0f
    Column(Modifier.fillMaxWidth().bBottom(1.dp, t.line).padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 18.dp)) {
        DText("Lands at", 13f, t.dim, family = f)
        Row(verticalAlignment = Alignment.Bottom) {
            DText(if (pick == null) "Now" else clock(pick, c.use24), 44f, t.acc, weight = 700, family = f, ls = -0.03f, lh = 1.05f, tabular = true)
            if (pick != null) DText("  today", 20f, t.ink, Modifier.padding(bottom = 6.dp), family = f)
        }
        BoxWithConstraints(Modifier.fillMaxWidth().height(44.dp).padding(top = 12.dp).pointerInput(Unit) {
            detectTapGestures { o ->
                val v = (o.x / size.width).coerceIn(0f, 1f)
                val m = startMin + ((endMin - startMin) * v).toInt()
                onPick(now.toLocalDate().atStartOfDay(now.zone).plusMinutes(((m + 2) / 5 * 5).toLong()).toInstant().toEpochMilli())
            }
        }.pointerInput(Unit) {
            detectHorizontalDragGestures { change, _ ->
                change.consume()
                val v = (change.position.x / size.width).coerceIn(0f, 1f)
                val m = startMin + ((endMin - startMin) * v).toInt()
                onPick(now.toLocalDate().atStartOfDay(now.zone).plusMinutes(((m + 2) / 5 * 5).toLong()).toInstant().toEpochMilli())
            }
        }) {
            Box(Modifier.fillMaxWidth().padding(top = 8.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(t.line))
            Box(Modifier.width(maxWidth * frac).padding(top = 8.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(t.acc))
            Box(Modifier.offset(x = maxWidth * frac - 16.dp).size(32.dp).clip(CircleShape).background(t.acc), contentAlignment = Alignment.Center) {
                DText(pickMin?.let { "%02d".format(it / 60) } ?: "·", 11f, t.accInk, weight = 700, family = f)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            DText("now ${"%02d:%02d".format(now.hour, now.minute)}", 11.5f, t.dim, family = f, tabular = true)
            listOf("12", "15", "18", "21").forEach { DText(it, 11.5f, t.dim, family = f, tabular = true) }
        }
    }
}

/** Action area per design. [pick] is only used by Day. */
@Composable
internal fun DesignComposeBottom(style: DesignStyle, t: DesignTokens, c: ComposeChrome, pick: Long?) {
    when (style) {
        DesignStyle.SHELL -> {
            val f = JetBrainsMono
            Column(Modifier.fillMaxWidth().background(t.bg).navigationBarsPadding().imePadding()) {
                Row(Modifier.fillMaxWidth().background(t.ink).padding(horizontal = 20.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    DText("-- INSERT --", 12f, t.bg, family = f); DText("${c.attachmentCount} att · utf-8", 12f, t.bg, family = f)
                }
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f).height(52.dp).background(if (c.canSend) t.acc else t.line).press({ if (c.canSend && !c.sending) c.onSend() }), contentAlignment = Alignment.Center) { DText(if (c.sending) ":sending…" else ":send", 13.5f, if (c.canSend) t.accInk else t.dim, weight = 700, family = f) }
                        ShellBtn(":later", t, f, Modifier.weight(1f), 52) { c.onSchedulePicker() }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ShellBtn(":attach", t, f, Modifier.weight(1f), 44) { c.onAttach() }
                        ShellBtn(":drafts", t, f, Modifier.weight(1f), 44) { c.onDrafts() }
                        ShellBtn(":discard", t, f, Modifier.weight(1f), 44) { c.onClose() }
                    }
                }
            }
        }
        DesignStyle.DECK -> {
            val f = SpaceGrotesk
            Column(Modifier.fillMaxWidth().background(t.card).navigationBarsPadding().imePadding().padding(start = 22.dp, end = 22.dp, top = 8.dp, bottom = 22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DeckChip("Attach${if (c.attachmentCount > 0) " ${c.attachmentCount}" else ""}", t, f) { c.onAttach() }
                    DeckChip(if (c.scheduledAt != null) "Send at ${clock(c.scheduledAt, c.use24)}" else "Send later", t, f) { c.onSchedulePicker() }
                    DeckChip("Drafts", t, f) { c.onDrafts() }
                }
                var drag by remember { mutableStateOf(0f) }
                Box(
                    Modifier.fillMaxWidth().height(60.dp).offset(y = (-drag.coerceIn(0f, 40f) / 2).dp).clip(RoundedCornerShape(30.dp)).background(if (c.canSend) t.bg else t.line)
                        .pointerInput(c.canSend) {
                            detectVerticalDragGestures(onDragEnd = { if (drag > 60f && c.canSend && !c.sending) c.onSend(); drag = 0f }) { ch, d -> ch.consume(); if (d < 0) drag += -d else drag = (drag - d).coerceAtLeast(0f) }
                        }.press({ if (c.canSend && !c.sending) c.onSend() }),
                    contentAlignment = Alignment.Center
                ) { DText(if (c.sending) "Sending…" else "↑  Slide up to send", 17f, if (c.canSend) Color.White else t.dim, weight = 600, family = f) }
            }
        }
        DesignStyle.DAY -> {
            val f = InstrumentSans
            Row(Modifier.fillMaxWidth().background(t.bg).navigationBarsPadding().imePadding().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.height(56.dp).clip(RoundedCornerShape(28.dp)).border(1.dp, t.line, RoundedCornerShape(28.dp)).press(c.onAttach).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) { DText("Attach", 15f, t.ink, family = f) }
                Box(Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(28.dp)).border(1.dp, t.line, RoundedCornerShape(28.dp)).press({ if (c.canSend && !c.sending) c.onSend() }), contentAlignment = Alignment.Center) { DText(if (c.sending) "Sending…" else "Send now", 15f, if (c.canSend) t.ink else t.dim, family = f) }
                Box(Modifier.weight(1.4f).height(56.dp).clip(RoundedCornerShape(28.dp)).background(if (c.canSend && pick != null) t.ink else t.soft).press({ if (c.canSend && pick != null) c.onSchedule(pick) }), contentAlignment = Alignment.Center) {
                    DText(if (pick != null) "Schedule for ${clock(pick, c.use24)}" else "Pick a time above", 15f, if (c.canSend && pick != null) t.bg else t.dim, weight = 600, family = f, maxLines = 1)
                }
            }
        }
        DesignStyle.SLAB -> {
            val f = FamiljenGrotesk
            Column(Modifier.fillMaxWidth().background(t.bg).navigationBarsPadding().imePadding()) {
                Row(Modifier.fillMaxWidth().height(54.dp).bTop(3.dp, t.ink)) {
                    Box(Modifier.weight(1f).fillMaxHeight().press(c.onAttach), contentAlignment = Alignment.Center) { DText("Attach", 15f, t.ink, weight = 700, family = f) }
                    Box(Modifier.weight(1f).fillMaxHeight().bLeft(2.dp, t.ink).press(c.onSchedulePicker), contentAlignment = Alignment.Center) { DText(if (c.scheduledAt != null) clock(c.scheduledAt, c.use24) else "Later", 15f, t.ink, weight = 700, family = f) }
                    Box(Modifier.weight(1f).fillMaxHeight().bLeft(2.dp, t.ink).press(c.onTemplates), contentAlignment = Alignment.Center) { DText("Template", 15f, t.ink, weight = 700, family = f) }
                }
                Box(Modifier.fillMaxWidth().height(92.dp).bTop(3.dp, t.ink).background(if (c.canSend) t.acc else t.line).press({ if (c.canSend && !c.sending) c.onSend() }).padding(start = 16.dp, bottom = 14.dp), contentAlignment = Alignment.BottomStart) {
                    DText(if (c.sending) "Sending…" else "Send →", 34f, Color.Black, weight = 700, family = f, ls = -0.04f)
                }
            }
        }
        DesignStyle.MATERIAL -> Unit
    }
}

@Composable
private fun ShellBtn(label: String, t: DesignTokens, f: androidx.compose.ui.text.font.FontFamily, modifier: Modifier, h: Int, onClick: () -> Unit) {
    Box(modifier.height(h.dp).border(1.dp, t.line).press(onClick), contentAlignment = Alignment.Center) { DText(label, 13.5f, t.ink, family = f) }
}

@Composable
private fun DeckChip(label: String, t: DesignTokens, f: androidx.compose.ui.text.font.FontFamily, onClick: () -> Unit) {
    Box(Modifier.height(40.dp).clip(RoundedCornerShape(20.dp)).border(1.dp, t.line, RoundedCornerShape(20.dp)).press(onClick).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) { DText(label, 14f, t.ink, family = f) }
}
