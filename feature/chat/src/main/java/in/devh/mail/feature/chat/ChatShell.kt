package `in`.devh.mail.feature.chat

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import `in`.devh.mail.ui.design.*
import java.text.DateFormat
import java.util.Date

// The conversation screen in the Shell design: square blocks, yours solid, theirs outlined.

private fun time(ms: Long) = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(ms))

/** A wash of the text colour: panels and the other person's blocks. */
private val Pal.wash get() = fg.copy(alpha = .045f)

/** Colours for what sits inside your solid block, so quotes, links and files stay readable on it. */
private fun Pal.inverted() = Pal(k, fg, bg, bg.copy(alpha = .68f), fg, bg.copy(alpha = .28f), bg, fg, family, mono, sharp, card, pill, tag, onTag)

@Composable
internal fun ShellConversation(
    p: Pal, c: Conv?, title: String, sub: String, subLive: Boolean, msgs: List<Msg>?, hasMore: Boolean, me: String, readUpTo: Long,
    inThisCall: Boolean, liveCall: CallBody?, listState: LazyListState,
    text: String, onText: (String) -> Unit, replyTo: Msg?, editing: Msg?, onClearCompose: () -> Unit, err: String?, sending: Boolean, onSend: () -> Unit,
    onBack: () -> Unit, onCall: (Boolean) -> Unit, onLong: (Msg) -> Unit, onReact: (Msg, String) -> Unit, onJoin: (CallBody) -> Unit,
    onAttach: () -> Unit, onInfo: () -> Unit, onReply: (Msg) -> Unit,
    onImages: (List<android.net.Uri>) -> Unit, uploads: List<ChatStore.Upload>,
    highlighted: Long?, onQuote: (Long) -> Unit,
    firstNew: Long?, away: Boolean, onLatest: () -> Unit, onPinned: (Long) -> Unit, onUnpin: () -> Unit,
    recordingSince: Long?, onRecord: () -> Unit, onRecordCancel: () -> Unit, onRecordSend: () -> Unit,
    typers: List<String>, pending: List<ChatStore.Pending>, onRetry: (Long) -> Unit, onDiscard: (Long) -> Unit,
) {
    // What was newest when you scrolled up, to count what has arrived below since.
    var leftAt by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(away) { leftAt = if (away) msgs?.lastOrNull()?.id else null }
    val below = leftAt?.let { id -> msgs?.count { it.id > id && it.sender != me } } ?: 0
    val unread = firstNew?.let { f -> msgs?.count { it.id >= f && it.sender != me && (it.kind == "text" || it.kind == "file") } } ?: 0

    Column(Modifier.fillMaxSize().background(p.bg).navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 6.dp).height(60.dp), verticalAlignment = Alignment.CenterVertically) {
            ShellBack(p.fg, p.line, onBack)
            Column(Modifier.weight(1f).then(if (c != null) Modifier.press(onInfo, "Conversation info") else Modifier)) {
                Txt(p, title, 16f, 800, maxLines = 1)
                if (sub.isNotBlank()) Txt(p, when (sub) { "Online" -> "■ online"; "connecting…" -> "□ connecting…"; else -> sub }, 11f, if (subLive) 700 else 400, color = if (subLive) p.fg else p.dim, maxLines = 1)
            }
            if (c?.kind != "thread") {
                HeaderKey(p, Icons.Rounded.Call, "Voice call", !inThisCall) { onCall(false) }
                HeaderKey(p, Icons.Rounded.Videocam, "Video call", !inThisCall) { onCall(true) }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
        if (liveCall != null && !inThisCall) Row(Modifier.fillMaxWidth().background(p.fg).press({ onCall(liveCall.video) }, "Join the call").padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Blink { DText("■ ", 12f, p.bg, family = p.family) }
            DText(if (liveCall.state == "ringing" && liveCall.bySub != me) "${liveCall.byName.substringBefore(' ')} is calling" else "call in progress", 13f, p.bg, Modifier.weight(1f), weight = 700, family = p.family, maxLines = 1)
            DText("[ join ]", 13f, p.bg, weight = 800, family = p.family)
        }
        c?.pinned?.let { pinned ->
            Row(Modifier.fillMaxWidth().background(p.wash).press({ onPinned(pinned.id) }, "Pinned message").padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp).height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(3.dp).fillMaxHeight().background(p.fg))
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Txt(p, "Pinned · ${pinned.senderName}", 11f, 800, maxLines = 1)
                    Txt(p, pinned.body, 12f, dim = true, maxLines = 1)
                }
                Box(Modifier.size(40.dp).press(onUnpin, "Unpin"), Alignment.Center) { Icon(Icons.Rounded.Close, "Unpin", Modifier.size(16.dp), tint = p.dim) }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
        }

        // Below the newest message: what's still on its way, and who's writing.
        val tail: @Composable () -> Unit = {
            pending.forEach { PendingBlock(p, it, { onRetry(it.key) }, { onDiscard(it.key) }) }
            if (typers.isNotEmpty()) TypingRow(p, if (c?.kind == "dm") "" else typers.joinToString(", "))
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (msgs == null) Box(Modifier.fillMaxSize(), Alignment.Center) { Txt(p, "loading…", 13f, dim = true) }
            else if (msgs.isEmpty()) Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.Bottom) {
                if (pending.isEmpty()) Txt(p, "# no messages yet. say hi.", 13f, dim = true, modifier = Modifier.padding(bottom = 8.dp))
                tail()
            } else {
                val rev = remember(msgs) { msgs.asReversed() }
                LazyColumn(Modifier.fillMaxSize(), state = listState, reverseLayout = true, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) {
                    items(rev.size, key = { rev[it].id }) { i ->
                        val m = rev[i]; val prev = rev.getOrNull(i + 1)
                        val newDay = prev == null || !sameDay(prev.created, m.created)
                        val grouped = prev != null && !newDay && prev.sender == m.sender && (prev.kind == "text" || prev.kind == "file") && m.created - prev.created < 5 * 60_000
                        val speech = m.kind == "text" || m.kind == "file"
                        Column(Modifier.animateItem()) {
                        Column(Modifier.then(if (m.id == highlighted) Modifier.background(p.fg.copy(alpha = .14f)) else Modifier).then(if (speech) Modifier.swipeToReply { onReply(m) } else Modifier)) {
                            if (newDay) Rule(p, dayName(m.created), p.dim)
                            if (m.id == firstNew) Rule(p, if (unread == 1) "1 new message" else "$unread new messages", p.fg)
                            when {
                                m.kind == "call" -> CallCard(p, m, me, inThisCall, onJoin, onCall)
                                speech -> Block(p, m, m.sender == me, c?.kind != "dm" && !grouped && m.sender != me, grouped, m.id <= readUpTo, me, { onLong(m) }, { e -> onReact(m, e) }, onQuote)
                                m.body.endsWith(PINNED_NOTE) -> Rule(p, m.body, p.fg)
                                else -> Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), Alignment.Center) { Txt(p, "# ${m.body}", 11f, dim = true) }
                            }
                        }
                        if (i == 0) tail()
                        }
                    }
                    if (hasMore) item { Box(Modifier.fillMaxWidth().padding(12.dp), Alignment.Center) { Txt(p, "loading older…", 11f, dim = true) } }
                }
            }
            if (away) Row(
                Modifier.align(Alignment.BottomEnd).padding(12.dp).height(44.dp).background(p.bg).border(1.dp, p.fg).press(onLatest, if (below > 0) "$below new, go to latest" else "Latest message").padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (below > 0) DText("$below new", 12f, p.fg, Modifier.padding(end = 6.dp), weight = 800, family = p.family)
                Icon(Icons.Rounded.KeyboardArrowDown, null, Modifier.size(22.dp), tint = p.fg)
            }
        }

        Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
        (replyTo ?: editing)?.let { m ->
            Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 8.dp).height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(3.dp).fillMaxHeight().background(p.fg))
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Txt(p, if (editing != null) "editing" else "replying to ${if (m.sender == me) "yourself" else m.senderName}", 11f, 800)
                    Txt(p, m.body.ifBlank { m.file?.name.orEmpty() }, 12f, dim = true, maxLines = 1)
                }
                Box(Modifier.size(40.dp).press(onClearCompose, "Cancel"), Alignment.Center) { Icon(Icons.Rounded.Close, "Cancel", Modifier.size(16.dp), tint = p.dim) }
            }
        }
        uploads.forEach { u ->
            Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 8.dp)) {
                Row {
                    Txt(p, "↑ ${u.name}", 11f, dim = true, maxLines = 1, modifier = Modifier.weight(1f))
                    Txt(p, "${(u.progress * 100).toInt()}%", 11f, 700)
                }
                Box(Modifier.fillMaxWidth().padding(top = 4.dp).height(2.dp).background(p.line)) { Box(Modifier.fillMaxWidth(u.progress.coerceIn(0f, 1f)).fillMaxHeight().background(p.fg)) }
            }
        }
        err?.let { Txt(p, "! $it", 12f, 700, modifier = Modifier.padding(horizontal = 14.dp).padding(top = 8.dp)) }
        MentionList(c, me, text, onText)

        if (recordingSince != null) RecordingBar(p, recordingSince, onRecordCancel, onRecordSend)
        else Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.weight(1f).heightIn(min = 46.dp).border(1.dp, if (text.isBlank()) p.line else p.dim).padding(start = 12.dp), verticalAlignment = Alignment.Bottom) {
                val field = rememberSyncedState(text, onText)
                BasicTextField(
                    field, Modifier.weight(1f).padding(vertical = 13.dp).receiveImages(onImages),
                    textStyle = TextStyle(color = p.fg, fontFamily = p.family, fontSize = 14.sp),
                    cursorBrush = SolidColor(p.fg),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 6),
                    decorator = { inner -> Box { if (text.isEmpty()) DText("message", 14f, p.dim.copy(alpha = .65f), family = p.family); inner() } },
                )
                if (editing == null) Box(Modifier.size(44.dp).press(onAttach, "Attach"), Alignment.Center) { Icon(Icons.Rounded.AttachFile, "Attach", Modifier.size(19.dp), tint = p.dim) }
                else Spacer(Modifier.width(12.dp))
            }
            // One key: a microphone until there's something to send.
            val mic = text.isBlank() && editing == null
            val ready = mic || (text.isNotBlank() && !sending)
            Box(
                Modifier.size(46.dp).then(if (ready) Modifier.background(p.fg).press(if (mic) onRecord else onSend, if (mic) "Record voice message" else "Send") else Modifier.border(1.dp, p.line)),
                Alignment.Center,
            ) {
                Icon(
                    when { mic -> Icons.Rounded.Mic; editing != null -> Icons.Rounded.Check; else -> Icons.AutoMirrored.Rounded.Send },
                    null, Modifier.size(20.dp), tint = if (ready) p.bg else p.dim,
                )
            }
        }
    }
}

private fun dayName(ms: Long): String {
    val now = System.currentTimeMillis()
    return when { sameDay(ms, now) -> "today"; sameDay(ms, now - 86_400_000L) -> "yesterday"; else -> DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(ms)).lowercase() }
}

@Composable
private fun HeaderKey(p: Pal, icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, on: Boolean, onClick: () -> Unit) =
    Box(Modifier.size(44.dp).then(if (on) Modifier.press(onClick, label) else Modifier), Alignment.Center) { Icon(icon, label, Modifier.size(20.dp), tint = if (on) p.fg else p.line) }

@Composable
private fun Rule(p: Pal, label: String, color: androidx.compose.ui.graphics.Color) =
    Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), Alignment.Center) { DText("── $label ──", 11f, color, family = p.family, weight = 700) }

@Composable
private fun Blink(content: @Composable () -> Unit) {
    val a by rememberInfiniteTransition(label = "blink").animateFloat(1f, .15f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "blink")
    Box(Modifier.alpha(a)) { content() }
}

/** Three squares lighting in turn, where the next message will appear. */
@Composable
private fun TypingRow(p: Pal, who: String) {
    val t by rememberInfiniteTransition(label = "typing").animateFloat(0f, 3f, infiniteRepeatable(tween(900, easing = androidx.compose.animation.core.LinearEasing)), label = "typing")
    Column(Modifier.padding(top = 8.dp)) {
        if (who.isNotEmpty()) Txt(p, who, 11f, 700, dim = true, modifier = Modifier.padding(bottom = 2.dp), maxLines = 1)
        Row(Modifier.border(1.dp, p.line).background(p.wash).padding(horizontal = 12.dp, vertical = 11.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(3) { i -> Box(Modifier.size(6.dp).background(if (t.toInt() == i) p.fg else p.line)) }
        }
    }
}

/** A message you've sent that the server hasn't confirmed. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PendingBlock(p: Pal, m: ChatStore.Pending, onRetry: () -> Unit, onDiscard: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalAlignment = Alignment.End) {
        Column(
            Modifier.widthIn(max = 296.dp).then(if (m.failed) Modifier.border(1.dp, p.fg).combinedClickable(onClick = onRetry) else Modifier.background(p.fg.copy(alpha = .55f)))
                .padding(horizontal = 11.dp, vertical = 8.dp)
        ) {
            val ink = if (m.failed) p.fg else p.bg
            DText(m.body, 14f, ink, family = p.family, lh = 1.4f)
            Row(Modifier.align(Alignment.End).padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!m.failed) { DText("sending ", 10f, ink, family = p.family); Icon(Icons.Rounded.Schedule, "Sending", Modifier.size(12.dp), tint = ink) }
                else DText(time(m.created), 10f, p.dim, family = p.family)
            }
        }
        if (m.failed) Row(verticalAlignment = Alignment.CenterVertically) {
            Txt(p, "! not sent", 11f, 800)
            Box(Modifier.press(onRetry, "Retry").padding(horizontal = 8.dp, vertical = 8.dp)) { Txt(p, "[retry]", 11f, 800) }
            Box(Modifier.press(onDiscard, "Discard").padding(vertical = 8.dp)) { Txt(p, "[discard]", 11f, dim = true) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Block(p: Pal, m: Msg, mine: Boolean, showName: Boolean, grouped: Boolean, seen: Boolean, me: String, onLong: () -> Unit, onReact: (String) -> Unit, onQuote: (Long) -> Unit) {
    val on = if (mine) p.inverted() else p
    Column(Modifier.fillMaxWidth().padding(top = if (grouped) 2.dp else 8.dp), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
        if (showName) Txt(p, m.senderName, 11f, 700, dim = true, modifier = Modifier.padding(bottom = 2.dp), maxLines = 1)
        Column(
            Modifier.widthIn(max = 296.dp)
                .then(if (m.deleted) Modifier.border(1.dp, p.line) else if (mine) Modifier.background(p.fg) else Modifier.background(p.wash).border(1.dp, p.line))
                .combinedClickable(onClick = {}, onLongClick = onLong, onDoubleClick = { onReact("❤️") })
                .padding(horizontal = 11.dp, vertical = 8.dp)
        ) {
            val ink = if (m.deleted) p else on
            if (m.forwarded && !m.deleted) DText("↪ forwarded", 10.5f, ink.dim, Modifier.padding(bottom = 3.dp), family = p.family)
            m.replyTo?.takeIf { !m.deleted }?.let { r ->
                Row(Modifier.padding(bottom = 6.dp).height(IntrinsicSize.Min).combinedClickable(onLongClick = onLong) { onQuote(r.id) }) {
                    Box(Modifier.width(3.dp).fillMaxHeight().background(ink.fg))
                    Column(Modifier.padding(start = 8.dp)) {
                        DText(r.senderName, 11f, ink.fg, weight = 800, family = p.family, maxLines = 1)
                        DText(if (r.deleted) "message deleted" else r.body, 12f, ink.dim, family = p.family, maxLines = 2)
                    }
                }
            }
            if (m.deleted) DText("✕ message deleted", 12.5f, p.dim, family = p.family)
            else {
                m.file?.let { DFileBody(ink, it, ink.fg, ink.dim, onLong) }
                if (m.body.isNotBlank() || m.file == null) MessageText(m.body, TextStyle(fontFamily = p.family, fontSize = 14.sp, lineHeight = 1.4.em), ink.fg, ink.fg)
                m.preview?.let { DLinkCard(ink, it, ink.fg, ink.dim, onLong) }
            }
            Row(Modifier.align(Alignment.End).padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                if (m.edited && !m.deleted) DText("edited · ", 10f, ink.dim, family = p.family)
                DText(time(m.created), 10f, ink.dim, family = p.family)
                // One tick: sent. Two: everyone has read it.
                if (mine && !m.deleted) Icon(if (seen) Icons.Rounded.DoneAll else Icons.Rounded.Done, if (seen) "Seen" else "Sent", Modifier.padding(start = 4.dp).size(14.dp), tint = if (seen) ink.fg else ink.dim)
            }
        }
        if (m.reactions.isNotEmpty()) Row(Modifier.padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            m.reactions.forEach { r ->
                val yours = me in r.subs
                Box((if (yours) Modifier.background(p.fg) else Modifier.border(1.dp, p.line)).press({ onReact(r.emoji) }, "${r.emoji} ${r.names.joinToString(", ")}").padding(horizontal = 8.dp, vertical = 3.dp)) {
                    DText("${r.emoji} ${r.subs.size}", 12f, if (yours) p.bg else p.fg, family = p.family, weight = 700)
                }
            }
        }
    }
}
