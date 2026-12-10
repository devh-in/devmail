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
                DText("$ ", 16f, t.acc, weight = 800, family = f)
                DText("mail --compose", 16f, t.ink, weight = 800, family = f)
                Spacer(Modifier.weight(1f))
                DText(if (c.scheduledAt != null) "[later ${clock(c.scheduledAt, c.use24)}]" else "[autosave on]", 12.5f, t.dim, family = f)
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
                ShellLine("to", c.to, c.onTo, t, f, c.toEnabled, emailKb)
                ShellLine("cc", c.cc, c.onCc, t, f, true, emailKb)
                if (showCc) ShellLine("bcc", c.bcc, c.onBcc, t, f, true, emailKb)
                ShellLine("subj", c.subject, c.onSubject, t, f, true, KeyboardOptions.Default)
                DText("-- body " + "-".repeat(40), 12f, t.dim, Modifier.padding(horizontal = 20.dp, vertical = 8.dp), family = f, maxLines = 1)
            }
        }
        DesignStyle.MATERIAL -> Unit
    }
}

@Composable
private fun ShellLine(k: String, v: String, on: (String) -> Unit, t: DesignTokens, f: androidx.compose.ui.text.font.FontFamily, enabled: Boolean, kb: KeyboardOptions) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
        DText("$k >", 14f, t.acc, Modifier.width(64.dp), family = f)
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





/** Action area per design. [pick] is only used by Day. */
@Composable
internal fun DesignComposeBottom(style: DesignStyle, t: DesignTokens, c: ComposeChrome, pick: Long?) {
    when (style) {
        DesignStyle.SHELL -> {
            val f = JetBrainsMono
            Column(Modifier.fillMaxWidth().background(t.bg).navigationBarsPadding().imePadding()) {
                Row(Modifier.fillMaxWidth().background(t.line).padding(horizontal = 20.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    DText("-- INSERT --", 12f, t.acc, weight = 700, family = f); DText("${c.attachmentCount} att · utf-8", 12f, t.dim, family = f)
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
