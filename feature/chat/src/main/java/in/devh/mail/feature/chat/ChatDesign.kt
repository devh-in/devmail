package `in`.devh.mail.feature.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import `in`.devh.mail.ui.design.*
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

// Chat in the Shell, Deck and Day designs. Everything reads colours, type and shapes from the same Pal the Docs screens use.

private fun Pal.shell() = k?.style == DesignStyle.SHELL
private fun Pal.field() = if (k == null) fg.copy(alpha = .08f) else line
private fun time(ms: Long) = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(ms))
private fun initials(name: String): String {
    val w = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when { w.isEmpty() -> "?"; w.size == 1 -> w[0].take(2); else -> "${w[0][0]}${w[1][0]}" }.uppercase()
}

@Composable
internal fun DAvatar(p: Pal, c: Conv, me: String, online: Set<String>, size: Int = 46) {
    val shell = p.shell()
    Box {
        val shape = if (shell) androidx.compose.ui.graphics.RectangleShape else CircleShape
        Box(
            Modifier.size(size.dp).clip(shape).then(if (shell) Modifier.border(1.dp, p.line) else Modifier.background(p.tag)),
            contentAlignment = Alignment.Center
        ) {
            if (c.kind == "dm") {
                DText(initials(c.title(me)), (size * .34f), if (shell) p.action else p.onTag, weight = 700, family = p.family)
                // The person's devh picture over the initials; on 404 the initials stay.
                DevhProfiles.avatarBySub(c.other(me)?.sub)?.let { url ->
                    coil.compose.AsyncImage(url, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop, onError = { DevhProfiles.miss(url) })
                }
            }
            else Icon(if (c.kind == "thread") Icons.Rounded.Description else Icons.Rounded.Group, null, Modifier.size((size * .46f).dp), tint = if (shell) p.action else p.onTag)
        }
        if (c.other(me)?.sub in online) Box(Modifier.align(Alignment.BottomEnd).size(13.dp).clip(shape).background(p.bg).padding(2.dp).clip(shape).background(p.fg))
    }
}

@Composable
private fun SectionLabel(p: Pal, t: String) {
    if (p.shell()) DText("# ${t.lowercase()}", 12.5f, p.dim, Modifier.padding(start = 20.dp, top = 14.dp, bottom = 4.dp), weight = 700, family = p.family)
    else Txt(p, t, 13f, 700, dim = true, modifier = Modifier.padding(start = 24.dp, top = 14.dp, bottom = 4.dp))
}

@Composable
private fun ChatRow(p: Pal, onClick: () -> Unit, lead: @Composable () -> Unit, content: @Composable ColumnScope.() -> Unit, trailing: @Composable RowScope.() -> Unit = {}) {
    val shell = p.shell()
    val mod = if (shell) Modifier.fillMaxWidth().bTop(1.dp, p.line).press(onClick).padding(horizontal = 20.dp, vertical = 10.dp)
    else Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp).clip(p.card).background(p.surface).press(onClick).padding(14.dp, 10.dp)
    Row(mod, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        lead(); Column(Modifier.weight(1f), content = content); trailing()
    }
}

@Composable
internal fun DesignedConvList(
    p: Pal, convs: List<Conv>?, online: Set<String>, connected: Boolean, error: String?, me: String,
    onBack: () -> Unit, onOpen: (String) -> Unit, onCall: (String, Boolean) -> Unit, onMeet: () -> Unit, onNew: () -> Unit,
    search: suspend (String) -> List<SearchHit>, onHit: (SearchHit) -> Unit,
) {
    val shell = p.shell()
    var tab by remember { mutableIntStateOf(0) }
    var q by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(p.bg).navigationBarsPadding()) {
        Header(p, "Chat", onBack) {
            if (!connected) Txt(p, "connecting…", 12f, dim = true, modifier = Modifier.padding(end = 8.dp))
            Action(p, "Meet", onMeet)
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 8.dp).then(if (shell) Modifier.bBottom(1.dp, p.line) else Modifier.height(50.dp).background(p.surface, p.pill).padding(horizontal = 18.dp)),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (shell) DText("/", 15f, p.action, weight = 800, family = p.family)
            DField(q, { q = it }, if (shell) "search chats" else "Search", p.fg, p.dim.copy(alpha = if (shell) .55f else 1f), p.family, 15f, modifier = Modifier.weight(1f), cursor = if (shell) p.action else p.fg)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(p, "chats", tab == 0) { tab = 0 }; Chip(p, "calls", tab == 1) { tab = 1 }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
        Column(Modifier.fillMaxSize()) {
        val list = convs
        if (list == null) {
            Txt(p, error ?: "loading…", 14f, dim = true, modifier = Modifier.padding(20.dp))
        } else {
            val shown = list.filter { q.isBlank() || it.title(me).contains(q, true) || it.members.any { m -> m.email.contains(q, true) } }
            val hits = if (tab == 0) rememberMessageSearch(q, search) else emptyList()
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(top = 6.dp, bottom = if (shell) 88.dp else 12.dp)) {
                if (tab == 0) {
                    if (shown.isEmpty() && hits.isNullOrEmpty()) item { Txt(p, if (q.isBlank()) "No conversations yet. Start one." else if (hits == null) "searching…" else "Nothing matches.", 14f, dim = true, modifier = Modifier.padding(20.dp)) }
                    if (!hits.isNullOrEmpty()) {
                        item { SectionLabel(p, "Messages") }
                        items(hits, key = { "m" + it.msg.id }) { h ->
                            val m = h.msg
                            ChatRow(p, { onHit(h) }, { DAvatar(p, Conv(m.conv, "dm", m.senderName, "", listOf(ChatMember(m.sender, "", m.senderName, "", 0)), null, 0, 0, 0, false, null, null), "", emptySet(), 42) }, {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Txt(p, (if (m.sender == me) "You" else m.senderName) + if (h.convKind != "dm" && h.convName.isNotBlank()) " · ${h.convName}" else "", if (shell) 14f else 15f, 600, maxLines = 1, modifier = Modifier.weight(1f))
                                    Txt(p, whenShort(m.created), 12f, dim = true)
                                }
                                androidx.compose.material3.Text(highlight((if (m.kind == "file") "📎 " else "") + h.snippet, q, p.action.copy(alpha = .22f)), color = p.dim, fontSize = 13.sp, fontFamily = p.family,
                                    maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            })
                        }
                        if (shown.isNotEmpty()) item { SectionLabel(p, "Conversations") }
                    }
                    items(shown, key = { it.id }) { c ->
                        val unread = c.unread > 0
                        val missed = c.last?.kind == "call" && c.last.body.contains("\"missed\"") && c.last.sender != me
                        ChatRow(p, { onOpen(c.id) }, { DAvatar(p, c, me, online) }, {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Txt(p, c.title(me), if (shell) 14f else 16f, if (unread) 800 else 600, maxLines = 1, modifier = Modifier.weight(1f))
                                if (shell && c.other(me)?.sub in online) DText("● online", 11f, p.fg, Modifier.padding(horizontal = 8.dp), weight = 800, family = p.family)
                                Txt(p, whenShort(c.last?.created ?: c.lastAt), 12f, color = if (unread) p.action else p.dim)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Txt(p, (if (c.muted) "muted · " else "") + previewOf(c, me), 13f, color = if (missed) (if (p.k == null) androidx.compose.material3.MaterialTheme.colorScheme.error else p.action) else if (unread) p.fg else p.dim, maxLines = 1, modifier = Modifier.weight(1f))
                                if (unread) Box(Modifier.padding(start = 8.dp).clip(p.pill).background(p.action).padding(horizontal = 7.dp, vertical = 1.dp)) { DText("${c.unread}", 11f, p.onAction, weight = 700, family = p.family) }
                            }
                        })
                    }
                } else {
                    val recent = shown.filter { it.last?.kind == "call" }
                    val rest = shown.filter { it.last?.kind != "call" && it.kind != "thread" }
                    item { ChatRow(p, onMeet, { Box(Modifier.size(46.dp).clip(if (shell) androidx.compose.ui.graphics.RectangleShape else CircleShape).then(if (shell) Modifier.border(1.dp, p.line) else Modifier.background(p.tag)), Alignment.Center) { Icon(Icons.Rounded.Groups, null, tint = if (shell) p.action else p.onTag) } }, {
                        Txt(p, "Meetings", if (shell) 14f else 16f, 600); Txt(p, "Rooms, scheduled meetings and links", 13f, dim = true, maxLines = 1)
                    }) }
                    if (recent.isNotEmpty()) item { SectionLabel(p, "Recent") }
                    items(recent, key = { "r" + it.id }) { c -> CallListRow(p, c, me, online, { onOpen(c.id) }, { v -> onCall(c.id, v) }) }
                    if (rest.isNotEmpty()) item { SectionLabel(p, "Call someone") }
                    items(rest, key = { "c" + it.id }) { c -> CallListRow(p, c, me, online, { onOpen(c.id) }, { v -> onCall(c.id, v) }) }
                }
            }
        }
        }
        if (shell) ShellFab(p.k!!, if (tab == 0) "new chat" else "new call", onNew, Modifier.align(Alignment.BottomEnd))
        }
        if (!shell) Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), horizontalArrangement = Arrangement.End) {
            Action(p, if (tab == 0) "New chat" else "New call", onNew, primary = true, modifier = Modifier.height(54.dp).widthIn(min = 120.dp))
        }
    }
}

@Composable
private fun CallListRow(p: Pal, c: Conv, me: String, online: Set<String>, onOpen: () -> Unit, onCall: (Boolean) -> Unit) {
    val l = c.last
    ChatRow(p, onOpen, { DAvatar(p, c, me, online, 42) }, {
        Txt(p, c.title(me), if (p.shell()) 14f else 16f, 600, maxLines = 1)
        if (l?.kind == "call") {
            val missed = l.body.contains("\"missed\"") && l.sender != me
            Txt(p, (if (l.sender == me) "↗ " else if (missed) "↙ missed " else "↙ ") + previewOf(c, me).removePrefix("📞 ") + " · " + whenShort(l.created), 12.5f, dim = !missed, color = if (missed) (if (p.k == null) androidx.compose.material3.MaterialTheme.colorScheme.error else p.action) else null, maxLines = 1)
        } else Txt(p, if (c.kind == "dm") c.other(me)?.email.orEmpty() else "${c.members.size} people", 12.5f, dim = true, maxLines = 1)
    }, {
        Action(p, "Call", { onCall(false) }); Action(p, "Video", { onCall(true) })
    })
}

// ── conversation ───────────────────────────────────────────────────────────────

@Composable
internal fun DesignedConversation(
    p: Pal, c: Conv?, title: String, sub: String, subLive: Boolean, msgs: List<Msg>?, hasMore: Boolean, me: String, online: Set<String>, readUpTo: Long,
    inThisCall: Boolean, liveCall: CallBody?, listState: LazyListState,
    text: String, onText: (String) -> Unit, replyTo: Msg?, editing: Msg?, onClearCompose: () -> Unit, err: String?, sending: Boolean, onSend: () -> Unit,
    onBack: () -> Unit, onCall: (Boolean) -> Unit, onLong: (Msg) -> Unit, onReact: (Msg, String) -> Unit, onJoin: (CallBody) -> Unit,
    onAttach: () -> Unit = {}, onInfo: () -> Unit = {}, onReply: (Msg) -> Unit = {},
    onImages: (List<android.net.Uri>) -> Unit = {}, uploads: List<ChatStore.Upload> = emptyList(),
    highlighted: Long? = null, onQuote: (Long) -> Unit = {},
    firstNew: Long? = null, away: Boolean = false, onLatest: () -> Unit = {}, onPinned: (Long) -> Unit = {}, onUnpin: () -> Unit = {},
    recordingSince: Long? = null, onRecord: () -> Unit = {}, onRecordCancel: () -> Unit = {}, onRecordSend: () -> Unit = {},
) {
    val shell = p.shell()
    Column(Modifier.fillMaxSize().background(p.bg).navigationBarsPadding().imePadding()) {
        // header
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = if (shell) 20.dp else 12.dp, end = if (shell) 12.dp else 16.dp).height(60.dp), verticalAlignment = Alignment.CenterVertically) {
            if (shell) `in`.devh.mail.ui.design.ShellBack(p.fg, p.line, onBack)
            else Box(Modifier.size(40.dp).press(onBack, "Back"), Alignment.Center) { DText("←", 22f, p.fg, family = p.family) }
            if (c != null) { DAvatar(p, c, me, online, 38); Spacer(Modifier.width(10.dp)) }
            Column(Modifier.weight(1f).then(if (c != null) Modifier.press(onInfo, "Conversation info") else Modifier)) {
                Txt(p, if (shell) "~/" + title.lowercase().replace(' ', '-') else title, if (shell) 16f else 17f, 800, maxLines = 1)
                if (sub.isNotBlank()) Txt(p, if (shell && sub == "Online") "● online" else sub, 12f, if (subLive) 800 else 400, color = if (subLive) p.action else p.dim, maxLines = 1)
            }
            if (c?.kind != "thread") {
                Action(p, "Call", { onCall(false) }, enabled = !inThisCall); Action(p, "Video", { onCall(true) }, enabled = !inThisCall)
            }
        }
        if (shell) Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
        if (liveCall != null && !inThisCall) Row(Modifier.fillMaxWidth().background(p.action).press({ onCall(liveCall.video) }).padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            DText(if (liveCall.state == "ringing" && liveCall.bySub != me) "${liveCall.byName.substringBefore(' ')} is calling" else "Call in progress", 14f, p.onAction, Modifier.weight(1f), weight = 700, family = p.family)
            DText("[ join ]", 14f, p.onAction, weight = 800, family = p.family)
        }
        c?.pinned?.let { pinned -> PinnedBar(p, pinned, { onPinned(pinned.id) }, onUnpin) }
        // messages
        if (msgs == null) Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) { Txt(p, "loading…", 14f, dim = true) }
        else {
            val rev = remember(msgs) { msgs.asReversed() }
            Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(Modifier.fillMaxSize(), state = listState, reverseLayout = true, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) {
                items(rev.size, key = { rev[it].id }) { i ->
                    val m = rev[i]; val prev = rev.getOrNull(i + 1)
                    val newDay = prev == null || !sameDay(prev.created, m.created)
                    val grouped = prev != null && !newDay && prev.sender == m.sender && prev.kind == "text" && m.created - prev.created < 5 * 60_000
                    val mark = if (m.id == highlighted) Modifier.background(p.fg.copy(alpha = .14f)) else Modifier
                    Column(Modifier.animateItem().then(mark).then(if (m.kind == "text" || m.kind == "file") Modifier.swipeToReply { onReply(m) } else Modifier)) {
                        if (newDay) DayLabel(p, m.created)
                        if (m.id == firstNew) NewMessagesLine(p)
                        when (m.kind) {
                            "call" -> CallCard(p, m, me, inThisCall, onJoin, onCall)
                            "text", "file" -> MessageBubble(p, m, m.sender == me, c?.kind != "dm" && !grouped && m.sender != me,
                                m.id <= readUpTo, me, { onLong(m) }, { e -> onReact(m, e) }, onQuote)
                            else -> if (m.body.endsWith(PINNED_NOTE)) NewMessagesLine(p, m.body) else Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), Alignment.Center) { Txt(p, m.body, 12f, dim = true) }
                        }
                    }
                }
                if (hasMore) item { Box(Modifier.fillMaxWidth().padding(12.dp), Alignment.Center) { Txt(p, "loading older…", 12f, dim = true) } }
            }
            if (away) JumpToLatest(p, onLatest, Modifier.align(Alignment.BottomEnd))
            }
        }
        // compose bar
        (replyTo ?: editing)?.let { m ->
            Row(Modifier.fillMaxWidth().then(if (shell) Modifier.bTop(1.dp, p.line) else Modifier.background(p.surface)).padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Txt(p, if (editing != null) "Editing" else "Replying to ${m.senderName}", 12f, 700, color = p.action)
                    Txt(p, m.body, 12.5f, dim = true, maxLines = 1)
                }
                Action(p, "Cancel", onClearCompose)
            }
        }
        uploads.forEach { u -> Txt(p, "sending ${u.name} ${(u.progress * 100).toInt()}%", 12.5f, dim = true, maxLines = 1, modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)) }
        err?.let { Txt(p, it, 12.5f, color = if (p.k == null) androidx.compose.material3.MaterialTheme.colorScheme.error else p.action, modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)) }
        MentionList(c, me, text, onText)
        val canSend = text.isNotBlank() && !sending
        // With nothing typed, the send button records a voice message.
        val mic = text.isBlank() && editing == null && !sending
        if (recordingSince != null) RecordingBar(p, recordingSince, onRecordCancel, onRecordSend)
        else if (shell) Row(Modifier.fillMaxWidth().bTop(1.dp, p.k!!.t.ink).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.weight(1f).heightIn(min = 44.dp).border(1.dp, p.line).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DText(">", 15f, p.action, weight = 800, family = p.family)
                val field = rememberSyncedState(text, onText)
                androidx.compose.foundation.text.BasicTextField(
                    field, Modifier.weight(1f).padding(vertical = 10.dp).receiveImages(onImages),
                    textStyle = androidx.compose.ui.text.TextStyle(color = p.fg, fontFamily = p.family, fontSize = 14.5.sp),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(p.action),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    lineLimits = androidx.compose.foundation.text.input.TextFieldLineLimits.MultiLine(maxHeightInLines = 6),
                    decorator = { inner -> Box { if (text.isEmpty()) DText("message", 14.5f, p.dim.copy(alpha = .55f), family = p.family); inner() } },
                )
            }
            if (editing == null) Box(Modifier.size(44.dp).border(1.dp, p.line).press(onAttach, "Attach"), Alignment.Center) { Icon(Icons.Rounded.AttachFile, null, Modifier.size(18.dp), tint = p.fg) }
            if (mic) Box(Modifier.size(44.dp).border(1.dp, p.line).press(onRecord, "Record voice message"), Alignment.Center) { Icon(Icons.Rounded.Mic, "Record voice message", Modifier.size(20.dp), tint = p.fg) }
            else Box(Modifier.height(44.dp).then(if (canSend) Modifier.background(p.action).press(onSend, "Send") else Modifier.border(1.dp, p.line)).padding(horizontal = 14.dp), Alignment.Center) {
                DText(if (editing != null) "save" else "send", 13f, if (canSend) p.onAction else p.dim, weight = 700, family = p.family)
            }
        } else Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.weight(1f).heightIn(min = 50.dp).clip(p.pill).background(p.surface).padding(start = 18.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                DField(text, onText, "Message", p.fg, p.dim, p.family, 15.5f, modifier = Modifier.weight(1f))
                if (editing == null) Box(Modifier.size(42.dp).clip(CircleShape).press(onAttach, "Attach"), Alignment.Center) { Icon(Icons.Rounded.AttachFile, "Attach", tint = p.dim) }
            }
            if (mic) Box(Modifier.size(50.dp).clip(CircleShape).background(p.action).press(onRecord, "Record voice message"), Alignment.Center) { Icon(Icons.Rounded.Mic, "Record voice message", tint = p.onAction) }
            else Box(Modifier.size(50.dp).clip(CircleShape).background(p.action.copy(alpha = if (canSend) 1f else .4f)).then(if (canSend) Modifier.press(onSend, "Send") else Modifier), Alignment.Center) {
                Icon(if (editing != null) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.Send, "Send", tint = p.onAction)
            }
        }
    }
}

internal fun sameDay(a: Long, b: Long): Boolean {
    val x = Calendar.getInstance().apply { timeInMillis = a }; val y = Calendar.getInstance().apply { timeInMillis = b }
    return x.get(Calendar.YEAR) == y.get(Calendar.YEAR) && x.get(Calendar.DAY_OF_YEAR) == y.get(Calendar.DAY_OF_YEAR)
}

@Composable
private fun DayLabel(p: Pal, ms: Long) {
    val now = System.currentTimeMillis()
    val label = when { sameDay(ms, now) -> "Today"; sameDay(ms, now - 86_400_000L) -> "Yesterday"; else -> DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(ms)) }
    Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), Alignment.Center) {
        if (p.shell()) DText("── ${label.lowercase()} ──", 12f, p.dim, family = p.family)
        else Box(Modifier.clip(p.pill).background(p.surface).padding(horizontal = 12.dp, vertical = 4.dp)) { Txt(p, label, 12f, 600, dim = true) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(p: Pal, m: Msg, mine: Boolean, showName: Boolean, seen: Boolean, me: String, onLong: () -> Unit, onReact: (String) -> Unit, onQuote: (Long) -> Unit) {
    val shell = p.shell()
    val fg = if (!shell && mine) p.onAction else p.fg
    val sub = if (!shell && mine) p.onAction.copy(alpha = .7f) else p.dim
    Column(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
        if (showName) Txt(p, m.senderName, 12f, 700, color = p.action, modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp))
        Column(
            Modifier.widthIn(max = 300.dp)
                .then(if (shell) Modifier.border(1.dp, if (mine) p.action else p.line) else Modifier.clip(p.card).background(if (mine) p.action else p.surface))
                .combinedClickable(onClick = {}, onLongClick = onLong, onDoubleClick = { onReact("❤️") })
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            if (m.forwarded && !m.deleted) DText("↪ forwarded", 11f, sub, family = p.family)
            m.replyTo?.let { r ->
                Column(Modifier.padding(bottom = 6.dp).then(if (shell) Modifier.bLeft(2.dp, p.action) else Modifier.clip(p.card).background(fg.copy(alpha = .10f))).combinedClickable(onLongClick = onLong) { onQuote(r.id) }.padding(horizontal = 8.dp, vertical = 4.dp)) {
                    DText(r.senderName, 11.5f, if (!shell && mine) p.onAction else p.action, weight = 700, family = p.family)
                    DText(if (r.deleted) "Message deleted" else r.body, 12.5f, sub, family = p.family, maxLines = 2)
                }
            }
            if (m.deleted) DText("Message deleted", 14f, sub, family = p.family)
            else {
                m.file?.let { DFileBody(p, it, fg, sub, onLong) }
                if (m.body.isNotBlank() || m.file == null) MessageText(m.body, androidx.compose.ui.text.TextStyle(fontFamily = p.family, fontSize = if (shell) 14.sp else 15.5.sp, lineHeight = 1.35.em), fg, if (!shell && mine) fg else p.action)
            }
            if (!m.deleted) m.preview?.let { DLinkCard(p, it, fg, sub, onLong) }
            Row(Modifier.align(Alignment.End).padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                if (m.edited && !m.deleted) DText("edited · ", 11f, sub, family = p.family)
                DText(time(m.created), 11f, sub, family = p.family)
                if (mine && !m.deleted) DText(if (seen) " ✓✓" else " ✓", 12f, if (seen) fg else sub, weight = 800, family = p.family)
            }
        }
        if (m.reactions.isNotEmpty()) Row(Modifier.padding(top = 3.dp, start = 4.dp, end = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            m.reactions.forEach { r ->
                val mine2 = me in r.subs
                val mod = if (shell) Modifier.border(1.dp, if (mine2) p.action else p.line) else Modifier.clip(p.pill).background(if (mine2) p.action.copy(alpha = .25f) else p.surface)
                Box(mod.press({ onReact(r.emoji) }).padding(horizontal = 8.dp, vertical = 2.dp)) { DText("${r.emoji} ${r.subs.size}", 12.5f, p.fg, family = p.family) }
            }
        }
    }
}

/** The page a message links to, in the design's colours; tap opens it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DLinkCard(p: Pal, l: LinkPreview, fg: Color, sub: Color, onLong: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val shell = p.shell()
    Column(
        Modifier.padding(top = 6.dp).widthIn(max = 276.dp)
            .then(if (shell) Modifier.bLeft(2.dp, p.action) else Modifier.clip(p.card).background(fg.copy(alpha = .10f)))
            .combinedClickable(onClick = { openLink(context, l.url) }, onLongClick = onLong)
    ) {
        if (l.image != null) coil.compose.AsyncImage(
            model = l.image, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().heightIn(max = 140.dp).aspectRatio(1.91f)
        )
        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            if (l.site.isNotBlank()) DText(if (shell) l.site.lowercase() else l.site, 11.5f, sub, family = p.family, maxLines = 1)
            if (l.title.isNotBlank()) DText(l.title, 13.5f, fg, weight = 700, family = p.family, maxLines = 2)
            if (l.description.isNotBlank()) DText(l.description, 12.5f, sub, family = p.family, maxLines = 3)
        }
    }
}

@Composable
private fun CallCard(p: Pal, m: Msg, me: String, inCall: Boolean, onJoin: (CallBody) -> Unit, onCall: (Boolean) -> Unit) {
    val cb = m.call() ?: return
    val shell = p.shell()
    val mine = cb.bySub == me
    val missed = cb.state == "missed" && !mine
    val on = cb.state == "live" || cb.state == "ringing"
    val accent = when { missed -> if (p.k == null) androidx.compose.material3.MaterialTheme.colorScheme.error else p.action; on -> p.action; else -> p.action }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Row(
            Modifier.widthIn(min = 230.dp, max = 320.dp).then(if (shell) Modifier.border(1.dp, if (missed) accent else p.line) else Modifier.clip(p.card).background(p.surface)).padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(38.dp).clip(if (shell) androidx.compose.ui.graphics.RectangleShape else CircleShape).background(accent), Alignment.Center) {
                Icon(when { missed -> Icons.Rounded.CallMissed; cb.video -> Icons.Rounded.Videocam; else -> Icons.Rounded.Call }, null, Modifier.size(20.dp), tint = p.onAction)
            }
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Txt(p, callText(cb, mine), 14f, 700)
                Txt(p, time(m.created) + if (!cb.direct && !mine) " · ${cb.byName}" else "", 12f, dim = true)
            }
            when {
                on && !inCall -> Action(p, if (cb.state == "ringing" && !mine) "Answer" else "Join", { onJoin(cb) }, primary = true)
                !on -> Action(p, if (mine) "Call again" else "Call back", { onCall(cb.video) })
            }
        }
    }
}

/** Long-press menu for a message. */
@Composable
internal fun DesignedMessageMenu(p: Pal, m: Msg, me: String, onDismiss: () -> Unit, onReact: (String) -> Unit, onReply: () -> Unit, onCopy: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit, onKeep: () -> Unit = {}, onForward: () -> Unit = {}, onPin: (() -> Unit)? = null, pinned: Boolean = false) {
    Dialog(p, "Message", onDismiss) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("👍", "❤️", "😂", "😮", "😢", "🙏").forEach { e -> Box(Modifier.size(44.dp).press({ onReact(e) }), Alignment.Center) { DText(e, 24f, p.fg) } }
        }
        Spacer(Modifier.height(6.dp))
        Action(p, "Reply", onReply, modifier = Modifier.fillMaxWidth()); Spacer(Modifier.height(6.dp))
        Action(p, "Copy", onCopy, modifier = Modifier.fillMaxWidth())
        if (!m.deleted && m.file?.expired != true) { Spacer(Modifier.height(6.dp)); Action(p, "Forward", onForward, modifier = Modifier.fillMaxWidth()) }
        if (onPin != null && !m.deleted) { Spacer(Modifier.height(6.dp)); Action(p, if (pinned) "Unpin" else "Pin", onPin, modifier = Modifier.fillMaxWidth()) }
        val f = m.file
        if (f != null && !m.deleted && !f.kept && !f.expired) { Spacer(Modifier.height(6.dp)); Action(p, "Keep (don't delete after 7 days)", onKeep, modifier = Modifier.fillMaxWidth()) }
        if (m.sender == me && !m.deleted) {
            if (m.kind == "text") { Spacer(Modifier.height(6.dp)); Action(p, "Edit", onEdit, modifier = Modifier.fillMaxWidth()) }
            Spacer(Modifier.height(6.dp)); Action(p, "Delete", onDelete, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** New chat / new group picker. */
@Composable
internal fun DesignedNewChat(
    p: Pal, q: String, onQ: (String) -> Unit, people: List<Person>, group: Boolean, onGroup: () -> Unit, picked: List<Person>, onPick: (Person) -> Unit,
    name: String, onName: (String) -> Unit, busy: Boolean, error: String?, onDirect: (Person) -> Unit, onCreate: () -> Unit, onDismiss: () -> Unit,
) {
    Dialog(p, if (group) "New group" else "New chat", onDismiss) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(p, "One person", !group) { if (group) onGroup() }; Chip(p, "Group", group) { if (!group) onGroup() }
        }
        if (group) Box(Modifier.fillMaxWidth().padding(top = 8.dp).clip(p.card).background(p.field()).padding(horizontal = 14.dp)) { DField(name, onName, "Group name", p.fg, p.dim, p.family, 15f) }
        Box(Modifier.fillMaxWidth().padding(top = 8.dp).clip(p.card).background(p.field()).padding(horizontal = 14.dp)) { DField(q, onQ, "Name or email", p.fg, p.dim, p.family, 15f) }
        error?.let { Txt(p, it, 12.5f, color = if (p.k == null) androidx.compose.material3.MaterialTheme.colorScheme.error else p.action, modifier = Modifier.padding(top = 6.dp)) }
        Column(Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState()).padding(top = 6.dp)) {
            val email = q.trim()
            if (email.contains("@") && people.none { it.email.equals(email, true) }) Column(Modifier.fillMaxWidth().press({ if (!busy) onDirect(Person(email, email, email)) }).padding(vertical = 8.dp)) {
                Txt(p, email, 14.5f, 600, maxLines = 1); Txt(p, "Anyone with a devh account", 12f, dim = true)
            }
            people.forEach { who ->
                val on = picked.any { it.sub == who.sub }
                Row(Modifier.fillMaxWidth().press({ if (!busy) onDirect(who) }).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Txt(p, who.name, 14.5f, 600, maxLines = 1); Txt(p, who.email, 12f, dim = true, maxLines = 1) }
                    if (group) Txt(p, if (on) (if (p.shell()) "[x]" else "✓") else (if (p.shell()) "[ ]" else "○"), 14f, color = if (on) p.action else p.dim)
                }
            }
        }
        if (group) Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
            Action(p, "Create group", onCreate, primary = true, enabled = !busy && name.isNotBlank() && picked.isNotEmpty())
        }
    }
}

/** A file in a designed bubble: pictures show; anything else is a card that opens it. Then whether it will be deleted. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DFileBody(p: Pal, f: ChatFile, fg: Color, sub: Color, onLong: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val shell = p.shell()
    var viewing by remember { mutableStateOf(false) }
    if (viewing) ImageViewer(f) { viewing = false }
    val open: () -> Unit = { if (f.image) viewing = true else (f.download ?: f.url)?.let { openLink(context, if (f.video || f.audio) f.url ?: it else it) } }
    Column(Modifier.padding(bottom = 4.dp)) {
        if (f.expired || f.url == null) DText("✕ " + f.name, 13.5f, sub, family = p.family, maxLines = 1)
        else if (f.audio) VoicePlayer(f.url, fg)
        else if (f.image) coil.compose.AsyncImage(
            model = f.url, contentDescription = f.name, contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            modifier = Modifier.widthIn(min = 160.dp, max = 276.dp).heightIn(min = 80.dp, max = 320.dp).then(if (shell) Modifier.border(1.dp, p.line) else Modifier.clip(p.card))
                .combinedClickable(onClick = open, onLongClick = onLong)
        ) else Row(
            Modifier.then(if (shell) Modifier.border(1.dp, p.line) else Modifier.clip(p.card).background(fg.copy(alpha = .08f)))
                .combinedClickable(onClick = open, onLongClick = onLong).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(when { f.video -> Icons.Rounded.Movie; f.audio -> Icons.Rounded.AudioFile; else -> Icons.Rounded.InsertDriveFile }, null, Modifier.size(28.dp), tint = fg)
            Column(Modifier.padding(start = 10.dp).widthIn(max = 200.dp)) {
                DText(f.name, 14f, fg, weight = 700, family = p.family, maxLines = 2)
                DText("${fileSize(f.size)} · ${if (f.video || f.audio) "play" else "open"}", 11.5f, sub, family = p.family)
            }
        }
        DText(
            when {
                f.expired -> "expired: files are deleted after 7 days unless kept"
                f.kept -> "kept" + (f.keptName?.let { " by $it" } ?: "")
                else -> "deletes ${deletesIn(f.expires)} · long-press to keep"
            }.let { if (shell) it else it.replaceFirstChar { c -> c.uppercase() } },
            11f, sub, family = p.family, modifier = Modifier.padding(top = 4.dp),
        )
    }
}
