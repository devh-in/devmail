package `in`.devh.mail.feature.inbox.design

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.devh.mail.data.model.EmailThread
import `in`.devh.mail.ui.design.*
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** Deck: one message at a time. Left archives, up snoozes, right opens. */
@Composable
internal fun DeckInbox(t: DesignTokens, model: DesignInboxModel, actions: DesignInboxActions) {
    val fam = SpaceGrotesk
    var more by remember { mutableStateOf(false) }
    val seen = remember { mutableStateListOf<String>() }
    val queue = model.threads.filter { (it.accountId + it.threadId) !in seen }
    val top = queue.firstOrNull()
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                DText(if (queue.isEmpty()) "All clear" else "${queue.size} to go", 30f, t.onBg, weight = 700, family = fam, ls = -0.03f)
                DText(model.tabTitle.lowercase() + (model.accountEmail?.let { " · $it" } ?: ""), 13f, t.onBgDim, family = fam, maxLines = 1)
            }
            Box {
                Box(Modifier.size(42.dp).clip(CircleShape).background(t.card).press({ more = true }, "Folders"), contentAlignment = Alignment.Center) { DText("≡", 20f, t.ink, family = fam, weight = 700) }
                FolderMenu(more, { more = false }, model, actions, listOf("Settings" to actions.onSettings, "Refresh" to actions.onRefresh))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val n = minOf(model.threads.size, 12).coerceAtLeast(1)
            val done = (model.threads.size - queue.size).coerceAtLeast(0)
            repeat(n) { i -> Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(if (i < done) t.onBg else t.onBg.copy(alpha = .25f))) }
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
            if (top == null) {
                DText(if (model.isLoading) "loading…" else model.errorMessage ?: "Nothing left. Go outside.", 18f, t.onBgDim, family = fam)
            } else {
                queue.drop(1).take(2).reversed().forEachIndexed { i, m ->
                    val depth = 2 - i
                    Box(Modifier.fillMaxWidth().fillMaxHeight(0.92f - depth * 0.04f).offset(y = (depth * 14).dp).clip(RoundedCornerShape(28.dp)).background(if (depth == 1) t.card2 else t.card3))
                }
                key(top.accountId + top.threadId) {
                    val off = remember { Animatable(androidx.compose.ui.geometry.Offset.Zero, androidx.compose.animation.core.TwoWayConverter({ androidx.compose.animation.core.AnimationVector2D(it.x, it.y) }, { androidx.compose.ui.geometry.Offset(it.v1, it.v2) })) }
                    Column(
                        Modifier.fillMaxWidth().fillMaxHeight().offset { IntOffset(off.value.x.roundToInt(), off.value.y.roundToInt()) }
                            .rotate((off.value.x / 40f).coerceIn(-10f, 10f))
                            .clip(RoundedCornerShape(28.dp)).background(t.card)
                            .pointerInput(top.threadId) {
                                detectDragGestures(
                                    onDragEnd = {
                                        val o = off.value
                                        scope.launch {
                                            when {
                                                o.x < -220f -> { off.animateTo(androidx.compose.ui.geometry.Offset(-1400f, o.y)); actions.onArchive(top); seen.add(top.accountId + top.threadId) }
                                                o.y < -260f && abs(o.x) < 200f -> { off.animateTo(androidx.compose.ui.geometry.Offset(o.x, -1800f)); actions.onSnooze(top); seen.add(top.accountId + top.threadId) }
                                                o.x > 220f -> { off.animateTo(androidx.compose.ui.geometry.Offset.Zero); actions.onOpen(top) }
                                                else -> off.animateTo(androidx.compose.ui.geometry.Offset.Zero)
                                            }
                                        }
                                    },
                                    onDrag = { c, d -> c.consume(); scope.launch { off.snapTo(off.value + androidx.compose.ui.geometry.Offset(d.x, d.y)) } }
                                )
                            }
                            .press({ actions.onOpen(top) }, onLong = { actions.onLongPress(top) })
                            .padding(24.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.size(44.dp).clip(CircleShape).background(t.acc), contentAlignment = Alignment.Center) { DText(senderName(top.from).take(1).uppercase(), 18f, t.accInk, weight = 700, family = fam) }
                            Column(Modifier.weight(1f)) {
                                DText(senderName(top.from), 16f, t.ink, weight = 700, family = fam, maxLines = 1)
                                DText(top.fromEmail, 12f, t.dim, family = fam, maxLines = 1)
                            }
                            DText(dayLabel(top.date, model.use24HourTime), 12f, t.dim, family = fam)
                        }
                        DText(top.subject, 28f, t.ink, Modifier.padding(top = 22.dp), weight = 700, family = fam, ls = -0.03f, lh = 1.1f, maxLines = 4)
                        DText(top.snippet.orEmpty(), 16f, t.dim, Modifier.padding(top = 14.dp).weight(1f), family = fam, lh = 1.45f, maxLines = 9)
                        if (top.messageCount > 1) DText("${top.messageCount} messages", 12f, t.dim, family = fam)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 14.dp).navigationBarsPadding(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            DeckBtn("Archive", t.card, t.ink, fam, top != null) { top?.let { actions.onArchive(it); seen.add(it.accountId + it.threadId) } }
            DeckBtn("Later", t.card, t.ink, fam, top != null) { top?.let { actions.onSnooze(it); seen.add(it.accountId + it.threadId) } }
            DeckBtn("Open", if (t.dark) t.acc else t.ink, if (t.dark) t.accInk else t.card, fam, top != null) { top?.let(actions.onOpen) }
            Box(Modifier.size(52.dp).clip(CircleShape).background(if (t.dark) t.ink else t.card).press(actions.onCompose, "Compose"), contentAlignment = Alignment.Center) { DText("+", 26f, if (t.dark) t.bg else t.ink, family = fam, weight = 500) }
        }
    }
}

@Composable
private fun DeckBtn(label: String, bg: Color, fg: Color, fam: androidx.compose.ui.text.font.FontFamily?, enabled: Boolean, onClick: () -> Unit) {
    Box(Modifier.height(52.dp).clip(RoundedCornerShape(26.dp)).background(bg).press(onClick).padding(horizontal = 22.dp), contentAlignment = Alignment.Center) {
        DText(label, 15f, if (enabled) fg else fg.copy(alpha = .4f), weight = 600, family = fam)
    }
}
