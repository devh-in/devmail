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

internal fun sameDay(a: Long, b: Long): Boolean {
    val x = Calendar.getInstance().apply { timeInMillis = a }; val y = Calendar.getInstance().apply { timeInMillis = b }
    return x.get(Calendar.YEAR) == y.get(Calendar.YEAR) && x.get(Calendar.DAY_OF_YEAR) == y.get(Calendar.DAY_OF_YEAR)
}

/** The page a message links to, in the design's colours; tap opens it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DLinkCard(p: Pal, l: LinkPreview, fg: Color, sub: Color, onLong: () -> Unit) {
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
internal fun CallCard(p: Pal, m: Msg, me: String, inCall: Boolean, onJoin: (CallBody) -> Unit, onCall: (Boolean) -> Unit) {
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
internal fun DesignedMessageMenu(p: Pal, m: Msg, me: String, onDismiss: () -> Unit, onReact: (String) -> Unit, onReply: () -> Unit, onCopy: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit, onKeep: () -> Unit = {}, onForward: () -> Unit = {}, onPin: (() -> Unit)? = null, pinned: Boolean = false, seenBy: String? = null) {
    Dialog(p, "Message", onDismiss) {
        seenBy?.let { Txt(p, it, 12f, dim = true, modifier = Modifier.padding(bottom = 6.dp)) }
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
internal fun DFileBody(p: Pal, f: ChatFile, fg: Color, sub: Color, onLong: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val shell = p.shell()
    var viewing by remember { mutableStateOf(false) }
    if (viewing) ImageViewer(f) { viewing = false }
    val open: () -> Unit = { if (f.image) viewing = true else (f.download ?: f.url)?.let { openLink(context, if (f.video || f.audio) f.url ?: it else it) } }
    Column(Modifier.padding(bottom = 4.dp)) {
        if (f.expired || f.url == null) DText("✕ " + f.name, 13.5f, sub, family = p.family, maxLines = 1)
        else if (f.audio) VoicePlayer(f.url, fg, bars = shell)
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
