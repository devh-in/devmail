package `in`.devh.mail.feature.inbox.design

import androidx.compose.material.icons.rounded.Search
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
    var meetDismissed by remember { mutableStateOf(false) }
    val meet = model.meeting?.takeIf { meetingIsNear(it) && !meetDismissed }
    val top = if (meet != null) null else queue.firstOrNull()
    val scope = rememberCoroutineScope()
    var searching by remember { mutableStateOf(model.query.isNotEmpty()) }
    if (searching) { DeckSearch(t, model, actions) { searching = false }; return }

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(start = 22.dp, end = 22.dp, top = 8.dp, bottom = 0.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                DText(if (queue.isEmpty()) "All clear" else "${queue.size} to go", 46f, t.onBg, weight = 700, family = fam, ls = -0.04f, lh = 1f)
                DText("${model.unreadCount} unread · ${seen.size} cleared" + (if (model.isRefreshing) " · syncing…" else ""), 15f, t.onBgDim, Modifier.padding(top = 8.dp), family = fam)
            }
            Box(Modifier.padding(end = 10.dp).size(46.dp).clip(CircleShape).border(2.dp, t.onBg, CircleShape).press({ searching = true }, "Search"), contentAlignment = Alignment.Center) {
                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Rounded.Search, null, tint = t.onBg, modifier = Modifier.size(22.dp))
            }
            Box {
                Box(Modifier.size(46.dp).clip(CircleShape).border(2.dp, t.onBg, CircleShape).press({ more = true }, "Folders and account"), contentAlignment = Alignment.Center) { DText((model.accountEmail ?: "x").take(1).uppercase(), 16f, t.onBg, weight = 600, family = fam) }
                FolderMenu(more, { more = false }, model, actions, listOf("Accounts" to actions.onProfile, "Chat" to actions.onChat, "Meet" to actions.onMeet, "Docs" to actions.onDocs, "Calendar" to actions.onCalendar, "Drive" to actions.onDrive, "Forms" to actions.onForms, "Settings" to actions.onSettings, "Refresh" to actions.onRefresh))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(14) { i -> Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(if (i < seen.size) t.onBg else t.onBg.copy(alpha = if (t.dark) .25f else .32f))) }
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            if (meet != null) {
                Box(Modifier.padding(horizontal = 14.dp).fillMaxWidth().fillMaxHeight(0.7f).rotate(-3f).clip(RoundedCornerShape(28.dp)).background(t.card2))
                Column(Modifier.padding(top = 14.dp).fillMaxWidth().fillMaxHeight(0.7f).clip(RoundedCornerShape(28.dp)).background(t.card).padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { DText("devh Calls · ${meet.code}", 13f, t.dim, family = fam); DText(if (meet.live > 0) "live now" else "starting soon", 13f, t.dim, family = fam) }
                    DText(meet.title, 36f, t.ink, weight = 700, family = fam, ls = -0.03f, lh = 1f, maxLines = 2)
                    DText(meetingWhen(meet, model.use24HourTime), 14f, t.dim, family = fam)
                    Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(t.cam), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(84.dp).clip(CircleShape).background(t.bg), contentAlignment = Alignment.Center) { DText(meet.title.take(2).uppercase(), 30f, Color.White, weight = 700, family = fam) }
                    }
                }
            } else if (top == null) {
                DText(if (model.isLoading) "loading…" else model.errorMessage ?: "Nothing left. Go outside.", 18f, t.onBgDim, Modifier.padding(top = 40.dp), family = fam)
            } else {
                if (queue.size > 2) Box(Modifier.padding(horizontal = 18.dp).fillMaxWidth().fillMaxHeight(0.62f).rotate(-4f).clip(RoundedCornerShape(28.dp)).background(t.card3))
                if (queue.size > 1) Box(Modifier.padding(horizontal = 10.dp, vertical = 10.dp).fillMaxWidth().fillMaxHeight(0.62f).rotate(3f).clip(RoundedCornerShape(28.dp)).background(t.card2))
                key(top.accountId + top.threadId) {
                    val off = remember { Animatable(androidx.compose.ui.geometry.Offset.Zero, androidx.compose.animation.core.TwoWayConverter({ androidx.compose.animation.core.AnimationVector2D(it.x, it.y) }, { androidx.compose.ui.geometry.Offset(it.v1, it.v2) })) }
                    Column(
                        Modifier.padding(top = 20.dp).fillMaxWidth().fillMaxHeight(0.62f).offset { IntOffset(off.value.x.roundToInt(), off.value.y.roundToInt()) }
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
                            Box(Modifier.size(40.dp).clip(CircleShape).background(if (t.dark) t.card3 else t.bg), contentAlignment = Alignment.Center) { DText(senderName(top.from).take(1).uppercase(), 16f, Color.White, weight = 700, family = fam) }
                            Column(Modifier.weight(1f)) {
                                DText(senderName(top.from), 15f, t.ink, weight = 600, family = fam, maxLines = 1)
                                DText(hhmm(top.date, model.use24HourTime) + (if (top.messageCount > 1) " · thread of ${top.messageCount}" else ""), 13f, t.dim, family = fam, maxLines = 1)
                            }
                            if (!top.isRead) DText("Unread", 12f, t.tagInk, Modifier.clip(RoundedCornerShape(20.dp)).background(t.tag).padding(horizontal = 10.dp, vertical = 5.dp), weight = 600, family = fam)
                        }
                        DText(top.subject, 30f, t.ink, Modifier.padding(top = 14.dp), weight = 700, family = fam, ls = -0.03f, lh = 1.08f, maxLines = 4)
                        DText(top.snippet.orEmpty(), 16f, t.dim, Modifier.padding(top = 14.dp).weight(1f), family = fam, lh = 1.5f, maxLines = 9)
                    }
                }
            }
        }
        if (meet != null) Row(Modifier.fillMaxWidth().padding(bottom = 14.dp).navigationBarsPadding(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f).height(60.dp).clip(RoundedCornerShape(30.dp)).border(2.dp, t.onBg, RoundedCornerShape(30.dp)).press({ meetDismissed = true }), contentAlignment = Alignment.Center) { DText("← Not now", 16f, t.onBg, weight = 600, family = fam) }
            Box(Modifier.weight(1f).height(60.dp).clip(RoundedCornerShape(30.dp)).background(t.onBg).press({ actions.onJoinMeeting(meet.code) }), contentAlignment = Alignment.Center) { DText("Join →", 16f, t.bg, weight = 700, family = fam) }
        } else Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp).padding(bottom = 14.dp).navigationBarsPadding(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            DeckRound("← Archive", 68, false, t, fam, top != null, Modifier) { top?.let { actions.onArchive(it); seen.add(it.accountId + it.threadId) } }
            DeckRound("↑ Later", 56, false, t, fam, top != null, Modifier.padding(top = 8.dp)) { top?.let { actions.onSnooze(it); seen.add(it.accountId + it.threadId) } }
            DeckRound("Open →", 68, true, t, fam, top != null, Modifier) { top?.let(actions.onOpen) }
        }
    }
}

@Composable
private fun DeckRound(label: String, size: Int, filled: Boolean, t: DesignTokens, fam: androidx.compose.ui.text.font.FontFamily?, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier.size(size.dp).clip(CircleShape).then(if (filled) Modifier.background(t.onBg) else Modifier.border(2.dp, t.onBg, CircleShape)).press(onClick, label.substringAfter(' ').substringBefore(' ')),
            contentAlignment = Alignment.Center
        ) { DText(label.substringAfter("← ").substringAfter("↑ ").substringBefore(" →").take(1).uppercase().let { if (filled) "↩" else if (label.startsWith("←")) "▭" else "◷" }, 24f, if (filled) t.bg else t.onBg, family = fam, weight = 500) }
        DText(label, 13f, t.onBg, family = fam)
    }
}



/** Deck's search: a white pill over the blue, results as the same white cards. */
@Composable
private fun DeckSearch(t: DesignTokens, model: DesignInboxModel, actions: DesignInboxActions, onClose: () -> Unit) {
    val fam = SpaceGrotesk
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 22.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth().height(56.dp).clip(CircleShape).background(t.card).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            DField(model.query, actions.onQuery, "Search mail", t.ink, t.dim, fam, 17f, modifier = Modifier.weight(1f), cursor = t.ink)
            DText("×", 26f, t.dim, Modifier.press({ actions.onQuery(""); onClose() }, "Close search").padding(start = 12.dp), family = fam)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val on = model.attachmentsOnly
            Box(Modifier.clip(CircleShape).border(1.5.dp, t.onBg, CircleShape).background(if (on) t.onBg else Color.Transparent).press(actions.onToggleAttachments).padding(horizontal = 14.dp, vertical = 8.dp)) {
                DText("Has attachment", 13f, if (on) t.bg else t.onBg, weight = 600, family = fam)
            }
        }
        if (model.threads.isEmpty()) DText(if (model.isLoading) "searching…" else if (model.query.isBlank()) "Type to search your mail." else "Nothing matches.", 16f, t.onBgDim, Modifier.padding(top = 20.dp), family = fam)
        androidx.compose.foundation.lazy.LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(model.threads.size) { i ->
                val th = model.threads[i]
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(t.card).press({ actions.onOpen(th) }).padding(16.dp)) {
                    DText(senderName(th.from), 15f, t.ink, weight = if (th.isRead) 500 else 700, family = fam, maxLines = 1)
                    DText(th.subject, 14f, t.ink, Modifier.padding(top = 3.dp), weight = 500, family = fam, maxLines = 1)
                    DText(th.snippet, 13f, t.dim, Modifier.padding(top = 3.dp), family = fam, maxLines = 2)
                }
            }
        }
    }
}
