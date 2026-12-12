@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package `in`.devh.mail.feature.chat

import `in`.devh.mail.core.model.Brand

import androidx.compose.foundation.border
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import `in`.devh.mail.ui.design.expressiveClick
import `in`.devh.mail.ui.design.reveal
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.devh.mail.feature.calls.CallManager
import `in`.devh.mail.feature.calls.DevhSession
import `in`.devh.mail.feature.calls.JoinRequest
import `in`.devh.mail.ui.components.AvatarCircle
import `in`.devh.mail.ui.design.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

private val QUICK = listOf("👍", "❤️", "😂", "😮", "😢", "🙏")

private sealed interface ChatRoute {
    data object List : ChatRoute
    data class Open(val id: String, val focus: Long? = null) : ChatRoute
}

/**
 * devh Chat in the app: conversations with calls mixed in, one-to-one and group calls,
 * and a Calls tab. [startConv] opens a conversation straight away (from a notification).
 */
@Composable
fun ChatHost(session: DevhSession, account: String, startConv: String?, onBack: () -> Unit, onMeet: () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { ChatHostContent(session, account, startConv, onBack, onMeet) }
}

/** Conversations with something unread, for the Chat badge on the main navigation bar. Keeps the chat connection open. */
@Composable
fun rememberChatUnread(session: DevhSession?): Int {
    if (session == null) return 0
    val store = remember(session) { ChatStore.of(session) }
    DisposableEffect(store) { store.acquire(); onDispose { store.release() } }
    val convs by store.convs.collectAsState()
    return convs?.count { it.unread > 0 && !it.muted } ?: 0
}

@Composable
private fun ChatHostContent(session: DevhSession, account: String, startConv: String?, onBack: () -> Unit, onMeet: () -> Unit) {
    val store = remember(session) { ChatStore.of(session) }
    DisposableEffect(store) { store.acquire(); onDispose { store.release() } }
    var route by remember { mutableStateOf<ChatRoute>(ChatRoute.List) }
    val pending by ChatState.pendingOpen.collectAsState()
    LaunchedEffect(startConv) { startConv?.let { route = ChatRoute.Open(it) } }
    LaunchedEffect(pending) { pending?.let { route = ChatRoute.Open(it); ChatState.pendingOpen.value = null } }
    val call = { conv: String, video: Boolean -> CallManager.request(JoinRequest(code = "", video = video, account = account, chatConv = conv)) }
    val share by ChatState.pendingShare.collectAsState()
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf<Pair<String, String>?>(null) }
    val sh = share
    if (sh != null) {
        BackHandler { ChatState.pendingShare.value = null }
        SharePicker(store, sh, onCancel = { ChatState.pendingShare.value = null; sh.files.forEach { java.io.File(it.path).delete() } }, onPick = { conv ->
            ChatState.pendingShare.value = null
            draft = null
            // A forwarded message goes at once; text shared from another app waits in the box.
            if (sh.files.isEmpty() && sh.forwarded) scope.launch {
                runCatching { store.send(conv, sh.text, null, forwarded = true) }.onFailure { store.error.value = it.message ?: "Couldn't forward" }
            }
            else if (sh.files.isEmpty()) draft = conv to sh.text
            else sh.files.forEachIndexed { i, f ->
                scope.launch {
                    runCatching { store.sendFile(conv, f.name, f.size, f.mime, if (i == 0) sh.text else "", null, sh.forwarded) { java.io.File(f.path).inputStream() } }
                        .onFailure { store.error.value = "${f.name}: ${it.message ?: "couldn't send"}" }
                    java.io.File(f.path).delete()
                }
            }
            route = ChatRoute.Open(conv)
        })
        return
    }
    LaunchedEffect(route, draft) { val d = draft; val r = route; if (d != null && r is ChatRoute.Open && r.id == d.first) draft = null }
    val topLevel = `in`.devh.mail.ui.design.LocalTopLevel.current
    LaunchedEffect(route is ChatRoute.Open) { topLevel?.setBarsHidden(route is ChatRoute.Open) }
    DisposableEffect(topLevel) { onDispose { topLevel?.setBarsHidden(false) } }
    when (val r = route) {
        ChatRoute.List -> ConvList(store, onBack, onOpen = { route = ChatRoute.Open(it) }, onOpenAt = { c, m -> route = ChatRoute.Open(c, m) }, onCall = call, onMeet = onMeet)
        is ChatRoute.Open -> {
            `in`.devh.mail.ui.design.PredictiveBackPage(onBack = { route = ChatRoute.List }) {
                ConversationScreen(store, r.id, account, r.focus, draft = draft?.takeIf { it.first == r.id }?.second, onBack = { route = ChatRoute.List; draft = null }, onCall = { v -> call(r.id, v) })
            }
        }
    }
}

// ── list ────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ConvList(store: ChatStore, onBack: () -> Unit, onOpen: (String) -> Unit, onOpenAt: (String, Long) -> Unit, onCall: (String, Boolean) -> Unit, onMeet: () -> Unit) {
    val convs by store.convs.collectAsState()
    val online by store.online.collectAsState()
    val connected by store.connected.collectAsState()
    val error by store.error.collectAsState()
    var tab by remember { mutableIntStateOf(0) }
    var newChat by remember { mutableStateOf(false) }
    var q by remember { mutableStateOf("") }
    val me = store.me
    val pal = rememberPal()
    if (pal.k != null) {
        DesignedConvList(pal, convs, online, connected, error, me, onBack, onOpen, onCall, onMeet, onNew = { newChat = true },
            search = { store.api.search(it) }, onHit = { onOpenAt(it.msg.conv, it.msg.id) })
        if (newChat) NewChatSheet(store, onDismiss = { newChat = false }, onOpen = { newChat = false; onOpen(it) })
        return
    }
    val topLevel = `in`.devh.mail.ui.design.LocalTopLevel.current
    var filter by rememberSaveable { mutableStateOf(ChatFilter.HOME) }
    var more by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize()) {
            `in`.devh.mail.ui.design.TopSearchBar("Search in chat", q, { q = it }, onBack = if (topLevel == null) onBack else null)
            if (!connected) Text("Connecting…", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp))
            val list = convs
            error?.let { if (list == null) Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp)) }
            if (list == null) { `in`.devh.mail.ui.design.DevhLoading(Modifier.fillMaxWidth().padding(32.dp)); return@Column }
            val shown = list.filter { q.isBlank() || it.title(me).contains(q, true) || it.members.any { m -> m.email.contains(q, true) } }
            Text(filter.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 24.dp, top = 8.dp, bottom = 4.dp))
            if (filter == ChatFilter.CALLS) {
                // Calls: recent calls first, then everyone you can call.
                val recent = shown.filter { it.last?.kind == "call" }
                val rest = shown.filter { it.last?.kind != "call" && it.kind != "thread" }
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 112.dp + `in`.devh.mail.ui.design.LocalBarInset.current)) {
                    if (recent.isNotEmpty()) item { Header("Recent") }
                    itemsIndexed(recent, key = { _, it -> "r" + it.id }) { i, c -> CallRow(c, me, online, onOpen = { onOpen(c.id) }, onCall = { v -> onCall(c.id, v) }, index = i, count = recent.size) }
                    if (rest.isNotEmpty()) item { Header("Call someone") }
                    itemsIndexed(rest, key = { _, it -> "c" + it.id }) { i, c -> CallRow(c, me, online, onOpen = { onOpen(c.id) }, onCall = { v -> onCall(c.id, v) }, index = i, count = rest.size) }
                }
            } else {
                val inFilter = shown.filter { filter.accepts(it) }
                val hits = rememberMessageSearch(q) { store.api.search(it) }
                if (inFilter.isEmpty() && hits.isNullOrEmpty()) Text(
                    when { q.isNotBlank() && hits == null && q.trim().length >= 2 -> "Searching…"; q.isNotBlank() -> "Nothing matches"; else -> filter.empty },
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp))
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 112.dp + `in`.devh.mail.ui.design.LocalBarInset.current)) {
                    if (!hits.isNullOrEmpty() && inFilter.isNotEmpty()) item { Header("Conversations") }
                    itemsIndexed(inFilter, key = { _, it -> it.id }) { i, c -> ConvRow(c, me, online, onClick = { onOpen(c.id) }, index = i, count = inFilter.size, modifier = Modifier.animateItem()) }
                    if (!hits.isNullOrEmpty()) {
                        item { Header("Messages") }
                        items(hits, key = { "m" + it.msg.id }) { h -> HitRow(h, q, me, onClick = { onOpenAt(h.msg.conv, h.msg.id) }) }
                    }
                }
            }
        }
        // Material 3 Expressive floating toolbar: what to show, and the new-chat FAB beside it.
        HorizontalFloatingToolbar(
            expanded = true,
            floatingActionButton = {
                FloatingToolbarDefaults.VibrantFloatingActionButton(onClick = { newChat = true }, containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
                    Icon(if (filter == ChatFilter.CALLS) Icons.Rounded.AddIcCall else Icons.Rounded.Edit, if (filter == ChatFilter.CALLS) "New call" else "New chat")
                }
            },
            colors = FloatingToolbarDefaults.standardFloatingToolbarColors(),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp + `in`.devh.mail.ui.design.LocalBarInset.current).then(if (topLevel == null) Modifier.navigationBarsPadding() else Modifier),
        ) {
            val tc = IconButtonDefaults.iconToggleButtonColors(
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            listOf(ChatFilter.HOME, ChatFilter.DIRECT, ChatFilter.GROUPS).forEach { f ->
                IconToggleButton(filter == f, { filter = f }, colors = tc) { Icon(f.icon, f.title) }
            }
            Box {
                IconToggleButton(filter == ChatFilter.CALLS || filter == ChatFilter.DOCS, { more = true }, colors = tc) { Icon(Icons.Rounded.MoreHoriz, "More") }
                `in`.devh.mail.ui.design.DevmailMenu(more, { more = false }) {
                    DropdownMenuItem({ Text("Calls") }, leadingIcon = { Icon(Icons.Rounded.Call, null) }, onClick = { more = false; filter = ChatFilter.CALLS })
                    DropdownMenuItem({ Text("Doc threads") }, leadingIcon = { Icon(Icons.Rounded.Description, null) }, onClick = { more = false; filter = ChatFilter.DOCS })
                    DropdownMenuItem({ Text("Meetings") }, leadingIcon = { Icon(Icons.Rounded.Groups, null) }, onClick = { more = false; onMeet() })
                }
            }
        }
    }
    if (newChat) NewChatSheet(store, onDismiss = { newChat = false }, onOpen = { newChat = false; onOpen(it) })
}

/** What the chat list shows, picked on the floating toolbar. */
private enum class ChatFilter(val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val empty: String) {
    HOME("Home", Icons.Rounded.Home, "No conversations yet. Start one with the pencil button."),
    DIRECT("Direct messages", Icons.Rounded.Person, "No direct messages yet."),
    GROUPS("Groups", Icons.Rounded.Groups, "No groups yet."),
    DOCS("Doc threads", Icons.Rounded.Description, "No doc threads."),
    CALLS("Calls", Icons.Rounded.Call, "");
    fun accepts(c: Conv) = when (this) { HOME, CALLS -> true; DIRECT -> c.kind == "dm"; GROUPS -> c.kind != "dm" && c.kind != "thread"; DOCS -> c.kind == "thread" }
}

@Composable private fun Header(t: String) = Text(t, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 4.dp))

@Composable
private fun Avatar(c: Conv, me: String, online: Set<String>, size: Int = 48) {
    Box {
        if (c.kind == "dm") AvatarCircle(photoUrl = `in`.devh.mail.ui.design.DevhProfiles.avatarBySub(c.other(me)?.sub), displayName = c.title(me), size = size.dp, textStyle = MaterialTheme.typography.titleMedium)
        else Box(Modifier.size(size.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
            Icon(if (c.kind == "thread") Icons.Rounded.Description else Icons.Rounded.Group, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        if (c.other(me)?.sub in online) Box(Modifier.align(Alignment.BottomEnd).size(13.dp).clip(CircleShape).background(MaterialTheme.colorScheme.background).padding(2.dp).clip(CircleShape).background(`in`.devh.mail.ui.theme.DevmailTheme.extendedColors.positive))
    }
}

@Composable
private fun ConvRow(c: Conv, me: String, online: Set<String>, onClick: () -> Unit, index: Int = -1, count: Int = 0, modifier: Modifier = Modifier) {
    val unread = c.unread > 0
    Row(modifier.then(groupCard(index, count, unread, c.id, onClick)).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(c, me, online)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(c.title(me), style = MaterialTheme.typography.titleMedium, fontWeight = if (unread) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(whenShort(c.last?.created ?: c.lastAt), style = MaterialTheme.typography.labelMedium, fontWeight = if (unread) FontWeight.Bold else FontWeight.Normal,
                    color = if (unread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val missed = c.last?.kind == "call" && c.last.body.contains("\"missed\"")
                if (c.muted) Icon(Icons.Rounded.NotificationsOff, "Muted", Modifier.size(14.dp).padding(end = 2.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(previewOf(c, me), style = MaterialTheme.typography.bodyMedium, color = if (missed && c.last?.sender != me) MaterialTheme.colorScheme.error else if (unread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (unread) Box(Modifier.padding(start = 12.dp).size(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).semantics { contentDescription = "${c.unread} unread" })
            }
        }
    }
}

/** Searches messages as [q] changes (from 2 characters, after a pause); null while searching. */
@Composable
internal fun rememberMessageSearch(q: String, search: suspend (String) -> List<SearchHit>): List<SearchHit>? {
    var hits by remember { mutableStateOf<List<SearchHit>?>(emptyList()) }
    LaunchedEffect(q) {
        val t = q.trim()
        if (t.length < 2) { hits = emptyList(); return@LaunchedEffect }
        hits = null
        delay(300)
        hits = runCatching { search(t) }.getOrDefault(emptyList())
    }
    return hits
}

/** [text] with the words of [q] in bold and [mark]ed. */
internal fun highlight(text: String, q: String, mark: Color): AnnotatedString {
    val words = q.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
    return androidx.compose.ui.text.buildAnnotatedString {
        append(text)
        if (words.isEmpty()) return@buildAnnotatedString
        val re = Regex(words.joinToString("|") { Regex.escape(it) }, RegexOption.IGNORE_CASE)
        re.findAll(text).forEach { r ->
            addStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold, background = mark), r.range.first, r.range.last + 1)
        }
    }
}

@Composable
private fun HitRow(h: SearchHit, q: String, me: String, onClick: () -> Unit) {
    val m = h.msg
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.Top) {
        AvatarCircle(photoUrl = `in`.devh.mail.ui.design.DevhProfiles.avatarBySub(m.sender), displayName = m.senderName, size = 40.dp, textStyle = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text((if (m.sender == me) "You" else m.senderName) + if (h.convKind != "dm" && h.convName.isNotBlank()) " · ${h.convName}" else if (m.sender == me && h.convName.isNotBlank()) " → ${h.convName}" else "",
                    style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(whenShort(m.created), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(highlight((if (m.kind == "file") "📎 " else "") + h.snippet, q, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun CallRow(c: Conv, me: String, online: Set<String>, onOpen: () -> Unit, onCall: (Boolean) -> Unit, index: Int = -1, count: Int = 0) {
    Row(groupCard(index, count, false, c.id, onOpen).padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(c, me, online, 44)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(c.title(me), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val l = c.last
            if (l?.kind == "call") {
                val missed = l.body.contains("\"missed\"") && l.sender != me
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (l.sender == me) Icons.Rounded.CallMade else if (missed) Icons.Rounded.CallMissed else Icons.Rounded.CallReceived, null, Modifier.size(14.dp), tint = if (missed) MaterialTheme.colorScheme.error else `in`.devh.mail.ui.theme.DevmailTheme.extendedColors.positive)
                    Spacer(Modifier.width(4.dp))
                    Text(previewOf(c, me).removePrefix("📞 ") + " · " + whenShort(l.created), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            } else Text(if (c.kind == "dm") c.other(me)?.email.orEmpty() else "${c.members.size} people", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        IconButton({ onCall(false) }) { Icon(Icons.Rounded.Call, "Voice call", tint = MaterialTheme.colorScheme.primary) }
        IconButton({ onCall(true) }) { Icon(Icons.Rounded.Videocam, "Video call", tint = MaterialTheme.colorScheme.primary) }
    }
}

internal fun whenShort(ms: Long): String {
    if (ms <= 0) return ""
    val now = Calendar.getInstance(); val t = Calendar.getInstance().apply { timeInMillis = ms }
    val sameDay = now.get(Calendar.YEAR) == t.get(Calendar.YEAR) && now.get(Calendar.DAY_OF_YEAR) == t.get(Calendar.DAY_OF_YEAR)
    return when {
        sameDay -> DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(ms))
        System.currentTimeMillis() - ms < 6 * 86_400_000L -> java.text.SimpleDateFormat("EEE", java.util.Locale.getDefault()).format(Date(ms))
        else -> DateFormat.getDateInstance(DateFormat.SHORT).format(Date(ms))
    }
}

// ── new chat ────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewChatSheet(store: ChatStore, onDismiss: () -> Unit, onOpen: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var q by remember { mutableStateOf("") }
    var people by remember { mutableStateOf<List<Person>>(emptyList()) }
    var group by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<List<Person>>(emptyList()) }
    var name by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(q) { delay(200); people = runCatching { store.api.people(q.trim()) }.getOrDefault(emptyList()).filter { it.sub != store.me } }
    fun open(block: suspend () -> Conv) {
        busy = true; error = null
        scope.launch {
            runCatching { block() }.fold({ store.upsertConv(it); onOpen(it.id) }, { error = it.message })
            busy = false
        }
    }
    val pal = rememberPal()
    if (pal.k != null) {
        DesignedNewChat(
            pal, q, { q = it }, people, group, { group = !group; picked = emptyList() }, picked, { p -> picked = if (picked.any { it.sub == p.sub }) picked.filter { it.sub != p.sub } else picked + p },
            name, { name = it }, busy, error,
            onDirect = { p -> if (group) picked = if (picked.any { it.sub == p.sub }) picked.filter { it.sub != p.sub } else picked + p else open { store.api.dm(p.sub.ifBlank { p.email }) } },
            onCreate = { open { store.api.createGroup(name.trim(), picked.map { it.email.ifBlank { it.sub } }) } }, onDismiss = onDismiss
        )
        return
    }
    `in`.devh.mail.ui.design.DevmailSheet(onDismissRequest = onDismiss, fullHeight = true) {
        Column(Modifier.fillMaxWidth().imePadding().padding(horizontal = 16.dp).heightIn(min = 400.dp, max = 640.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (group) "New group" else "New chat", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                `in`.devh.mail.ui.design.DevmailTextButton({ group = !group; picked = emptyList() }) { Text(if (group) "One person" else "New group") }
            }
            if (group) {
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Group name") }, shape = RoundedCornerShape(14.dp))
                if (picked.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    items(picked, key = { it.sub }) { p -> InputChip(true, { picked = picked - p }, label = { Text(p.name.substringBefore(' ')) }, trailingIcon = { Icon(Icons.Rounded.Close, null, Modifier.size(16.dp)) }) }
                }
                Spacer(Modifier.height(6.dp))
            }
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Name or email") }, leadingIcon = { Icon(Icons.Rounded.Search, null) }, shape = RoundedCornerShape(14.dp))
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 6.dp)) }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 6.dp))
            LazyColumn(Modifier.weight(1f).padding(top = 6.dp)) {
                val email = q.trim()
                if (email.contains("@") && people.none { it.email.equals(email, true) }) item {
                    ListItem(headlineContent = { Text(email) }, supportingContent = { Text("Anyone with a devh account") }, leadingContent = { Icon(Icons.Rounded.AlternateEmail, null) },
                        modifier = Modifier.clickable(enabled = !busy) { if (group) picked = picked + Person(email, email, email) else open { store.api.dm(email) } })
                }
                items(people, key = { it.sub }) { p ->
                    val on = picked.any { it.sub == p.sub }
                    ListItem(
                        headlineContent = { Text(p.name) }, supportingContent = { Text(p.email) },
                        leadingContent = { AvatarCircle(photoUrl = `in`.devh.mail.ui.design.DevhProfiles.avatarBySub(p.sub), displayName = p.name, size = 40.dp, textStyle = MaterialTheme.typography.titleSmall) },
                        trailingContent = { if (group) Checkbox(on, null) },
                        modifier = Modifier.clickable(enabled = !busy) { if (group) picked = if (on) picked.filter { it.sub != p.sub } else picked + p else open { store.api.dm(p.sub) } }
                    )
                }
            }
            if (group) Button({ open { store.api.createGroup(name.trim(), picked.map { it.email.ifBlank { it.sub } }) } },
                enabled = !busy && name.isNotBlank() && picked.isNotEmpty(), modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) { Text("Create group") }
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

// ── conversation ────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun ConversationScreen(store: ChatStore, convId: String, account: String, focus: Long?, draft: String? = null, onBack: () -> Unit, onCall: (Boolean) -> Unit) {
    val convs by store.convs.collectAsState()
    val all by store.messages.collectAsState()
    val more by store.more.collectAsState()
    val typing by store.typing.collectAsState()
    val online by store.online.collectAsState()
    val active by CallManager.active.collectAsState()
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val me = store.me
    var conv by remember(convId) { mutableStateOf(convs?.firstOrNull { it.id == convId }) }
    LaunchedEffect(convs) { convs?.firstOrNull { it.id == convId }?.let { conv = it } }
    LaunchedEffect(convId) {
        if (conv == null) runCatching { store.api.conv(convId) }.onSuccess { conv = it; store.upsertConv(it) }
        store.load(convId)
    }
    DisposableEffect(convId) { ChatState.openConv.value = convId; onDispose { if (ChatState.openConv.value == convId) ChatState.openConv.value = null } }
    val msgs = all[convId]
    LaunchedEffect(msgs?.lastOrNull()?.id) { store.markRead(convId) }

    var text by remember(convId) { mutableStateOf(draft.orEmpty()) }
    var replyTo by remember { mutableStateOf<Msg?>(null) }
    var editing by remember { mutableStateOf<Msg?>(null) }
    var menuFor by remember { mutableStateOf<Msg?>(null) }
    var sending by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val uploads by store.uploads.collectAsState()
    fun attach(uris: List<android.net.Uri>) {
        if (uris.isEmpty()) return
        val caption = if (editing == null) text.trim() else ""
        if (caption.isNotEmpty()) text = ""
        val rt = replyTo?.id; replyTo = null; err = null
        uris.forEachIndexed { i, uri ->
            val (name, size) = fileMeta(context, uri)
            if (size > 100L * 1024 * 1024) { err = "$name is over 100 MB"; return@forEachIndexed }
            if (size <= 0) { err = "Couldn't read $name"; return@forEachIndexed }
            val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
            scope.launch {
                runCatching {
                    store.sendFile(convId, name, size, mime, if (i == 0) caption else "", if (i == 0) rt else null) {
                        context.contentResolver.openInputStream(uri) ?: throw java.io.FileNotFoundException(name)
                    }
                }.onFailure { err = "$name: ${it.message ?: "couldn't send"}" }
            }
        }
    }
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetMultipleContents()) { attach(it) }
    val list = rememberLazyListState()
    // From search: load back to the message and scroll to it (once).
    var focusDone by remember(convId, focus) { mutableStateOf(focus == null) }
    LaunchedEffect(focus, msgs != null) {
        if (focus == null || msgs == null || focusDone) return@LaunchedEffect
        if (store.loadUntil(convId, focus)) {
            val i = store.messages.value[convId]?.asReversed()?.indexOfFirst { it.id == focus } ?: -1
            if (i >= 0) { delay(50); list.scrollToItem(i, -300) }
        }
        focusDone = true
    }
    LaunchedEffect(msgs?.size) { if (focusDone && !msgs.isNullOrEmpty() && list.firstVisibleItemIndex <= 2) list.animateScrollToItem(0) }
    // Tapping a reply's quote: load back to the quoted message, scroll to it and mark it for a moment.
    var highlighted by remember(convId) { mutableStateOf<Long?>(null) }
    fun jumpTo(id: Long) {
        scope.launch {
            if (!store.loadUntil(convId, id)) return@launch
            val i = store.messages.value[convId]?.asReversed()?.indexOfFirst { it.id == id } ?: -1
            if (i < 0) return@launch
            delay(50); highlighted = id; list.animateScrollToItem(i, -300)
            delay(1500); if (highlighted == id) highlighted = null
        }
    }
    // What was unread when the conversation opened (read before it is marked read).
    val readAtOpen = remember(convId) { store.convs.value?.firstOrNull { it.id == convId }?.takeIf { it.unread > 0 }?.lastRead }
    val firstNew = readAtOpen?.let { r -> msgs?.firstOrNull { it.id > r && it.sender != me }?.id }
    val away by remember { derivedStateOf { list.firstVisibleItemIndex > 3 } }
    fun latest() { scope.launch { list.animateScrollToItem(0) } }
    val (recorder, record) = rememberVoiceRecorder { err = it }
    fun sendVoice() {
        val f = recorder.stop() ?: run { err = "Too short to send"; return }
        val rt = replyTo?.id; replyTo = null; err = null
        scope.launch {
            runCatching { store.sendFile(convId, "Voice message.m4a", f.length(), "audio/mp4", "", rt) { f.inputStream() } }
                .onFailure { err = it.message ?: "Couldn't send" }
            f.delete()
        }
    }
    fun forward(m: Msg) {
        scope.launch { runCatching { forwardOf(context, m) }.fold({ ChatState.pendingShare.value = it }, { err = it.message ?: "Couldn't forward" }) }
    }
    fun pin(mid: Long?) { scope.launch { runCatching { store.pin(convId, mid) }.onFailure { err = it.message } } }
    // older messages when the top is reached (the list is reversed)
    val atTop by remember { derivedStateOf { val info = list.layoutInfo; info.totalItemsCount > 0 && (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 2 } }
    LaunchedEffect(atTop) { if (atTop && more[convId] == true) store.loadOlder(convId) }

    val c = conv
    val title = c?.title(me) ?: "Chat"
    val who = (typing[convId] ?: emptyMap()).filterKeys { it != me }.values.filter { it.until > System.currentTimeMillis() }
    val connected by store.connected.collectAsState()
    val pendingSends by store.pending.collectAsState()
    val sub = when {
        !connected -> "connecting…"
        who.isNotEmpty() -> if (c?.kind == "dm") "typing…" else "${who.joinToString(", ") { it.name.substringBefore(' ') }} typing…"
        c?.kind == "dm" -> if (c.other(me)?.sub in online) "Online" else c.other(me)?.email.orEmpty()
        c != null -> c.members.joinToString(", ") { if (it.sub == me) "You" else it.name.substringBefore(' ') }
        else -> ""
    }
    val liveCall = msgs?.lastOrNull { it.kind == "call" }?.call()?.takeIf { it.state == "live" || it.state == "ringing" }
    val inThisCall = active?.chatConv == convId

    val pal = rememberPal()
    if (info) c?.let { ConvInfoSheet(store, it, title, onDismiss = { info = false }, onGone = { info = false; onBack() }) }
    if (pal.k != null) {
        val others = c?.members?.filter { it.sub != me }.orEmpty()
        val readUp = others.minOfOrNull { it.lastRead } ?: 0
        val queued = pendingSends.filter { it.conv == convId }
        // A message just sent is at the bottom: go there.
        val newest = queued.maxOfOrNull { it.key }
        LaunchedEffect(newest) { if (newest != null) list.scrollToItem(0) }
        fun send() {
            val t = text.trim(); if (t.isEmpty()) return
            err = null
            val ed = editing
            if (ed == null) { store.queue(convId, t, replyTo?.id); text = ""; replyTo = null; return }
            sending = true
            scope.launch {
                runCatching { store.api.edit(ed.id, t) }.fold({ text = ""; editing = null }, { err = it.message ?: "Couldn't save" })
                sending = false
            }
        }
        ShellConversation(
            pal, c, title, sub, connected && (who.isNotEmpty() || sub == "Online"), msgs, more[convId] == true, me, readUp, inThisCall, liveCall, list,
            text, { text = it; if (it.isNotBlank()) store.typing(convId) }, replyTo, editing, { replyTo = null; if (editing != null) { editing = null; text = "" } }, err, sending, ::send,
            onBack, onCall, onLong = { menuFor = it }, onReact = { m, e -> scope.launch { runCatching { store.api.react(m.id, e) } } },
            onJoin = { cb -> joinCall(cb, account, convId, me) },
            onAttach = { if (editing == null) pick.launch("*/*") },
            onImages = { if (editing == null) attach(it) }, uploads = uploads.filter { it.conv == convId },
            onInfo = { info = true }, onReply = { replyTo = it; editing = null }, highlighted = highlighted, onQuote = ::jumpTo,
            firstNew = firstNew, away = away, onLatest = ::latest, onPinned = ::jumpTo, onUnpin = { pin(null) },
            recordingSince = recorder.startedAt, onRecord = record, onRecordCancel = recorder::cancel, onRecordSend = ::sendVoice,
            typers = who.map { it.name.substringBefore(' ') }, pending = queued, onRetry = store::retry, onDiscard = { store.discard(it) },
        )
        menuFor?.let { m ->
            DesignedMessageMenu(pal, m, me, { menuFor = null },
                onReact = { e -> scope.launch { runCatching { store.api.react(m.id, e) } }; menuFor = null },
                onReply = { replyTo = m; editing = null; menuFor = null },
                onForward = { forward(m); menuFor = null },
                onPin = if (c?.canPin == true) ({ pin(m.id.takeIf { it != c.pinned?.id }); menuFor = null }) else null,
                pinned = c?.pinned?.id == m.id,
                seenBy = if (m.sender != me || c?.kind == "dm") null else others.filter { it.lastRead >= m.id }.let { read ->
                    if (read.isEmpty()) "seen by no one yet" else "seen by " + read.joinToString(", ") { it.name.substringBefore(' ') }
                },
                onCopy = { clipboard.setText(AnnotatedString(m.body)); menuFor = null },
                onEdit = { editing = m; replyTo = null; text = m.body; menuFor = null },
                onDelete = { scope.launch { runCatching { store.api.delete(m.id) } }; menuFor = null },
                onKeep = { scope.launch { runCatching { store.keep(m.id) }.onFailure { err = it.message } }; menuFor = null })
        }
        return
    }
    Scaffold(
        topBar = {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                if (c != null) Avatar(c, me, online, 40)
                Column(Modifier.weight(1f).clickable(enabled = c != null) { info = true }.padding(start = 10.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.labelSmall, color = if (connected && (who.isNotEmpty() || sub == "Online")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (c?.kind != "thread") {
                    IconButton({ onCall(false) }, enabled = !inThisCall) { Icon(Icons.Rounded.Call, "Voice call") }
                    IconButton({ onCall(true) }, enabled = !inThisCall) { Icon(Icons.Rounded.Videocam, "Video call") }
                }
            }
        },
        bottomBar = {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding()) {
                if (liveCall != null && !inThisCall) Surface(color = MaterialTheme.colorScheme.tertiaryContainer, contentColor = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.fillMaxWidth().clickable { onCall(liveCall.video) }) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (liveCall.video) Icons.Rounded.Videocam else Icons.Rounded.Call, null)
                        Spacer(Modifier.width(10.dp))
                        Text(if (liveCall.state == "ringing" && liveCall.bySub != me) "${liveCall.byName.substringBefore(' ')} is calling" else "Call in progress", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        Text("Join", fontWeight = FontWeight.Bold)
                    }
                }
                (replyTo ?: editing)?.let { m ->
                    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (editing != null) Icons.Rounded.Edit else Icons.AutoMirrored.Rounded.Reply, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text(if (editing != null) "Editing" else "Replying to ${m.senderName}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(m.body, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton({ replyTo = null; if (editing != null) { editing = null; text = "" } }) { Icon(Icons.Rounded.Close, "Cancel") }
                    }
                }
                uploads.filter { it.conv == convId }.forEach { u ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AttachFile, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(u.name, Modifier.weight(1f).padding(horizontal = 8.dp), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        LinearProgressIndicator(progress = { u.progress }, modifier = Modifier.width(96.dp))
                    }
                }
                err?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp)) }
                MentionList(c, me, text) { text = it }
                Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.Bottom) {
                    IconButton({ pick.launch("*/*") }, enabled = editing == null, modifier = Modifier.padding(bottom = 4.dp)) {
                        Icon(Icons.Rounded.AttachFile, "Attach files")
                    }
                    val field = rememberSyncedState(text) { text = it; if (it.isNotBlank()) store.typing(convId) }
                    OutlinedTextField(field, Modifier.weight(1f).receiveImages { if (editing == null) attach(it) }, placeholder = { Text("Message") },
                        lineLimits = androidx.compose.foundation.text.input.TextFieldLineLimits.MultiLine(maxHeightInLines = 6), shape = RoundedCornerShape(24.dp))
                    Spacer(Modifier.width(6.dp))
                    FilledIconButton(
                        shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = {
                            val t = text.trim(); if (t.isEmpty()) return@FilledIconButton
                            sending = true; err = null
                            val ed = editing; val rt = replyTo
                            scope.launch {
                                runCatching { if (ed != null) store.api.edit(ed.id, t) else store.send(convId, t, rt?.id) }
                                    .fold({ text = ""; replyTo = null; editing = null }, { err = it.message ?: "Couldn't send" })
                                sending = false
                            }
                        },
                        enabled = text.isNotBlank() && !sending, modifier = Modifier.size(52.dp)
                    ) { Icon(if (editing != null) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.Send, "Send") }
                }
            }
        }
    ) { pad ->
        if (msgs == null) { Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.Center) { CircularProgressIndicator() }; return@Scaffold }
        val rev = remember(msgs) { msgs.asReversed() }
        val readUpTo = c?.members?.filter { it.sub != me }?.maxOfOrNull { it.lastRead } ?: 0
        Column(Modifier.fillMaxSize().padding(pad)) {
        c?.pinned?.let { pinned -> PinnedBar(pal, pinned, { jumpTo(pinned.id) }, { pin(null) }) }
        Box(Modifier.weight(1f).fillMaxWidth()) {
        LazyColumn(Modifier.fillMaxSize(), state = list, reverseLayout = true, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)) {
            items(rev.size, key = { rev[it].id }) { i ->
                val m = rev[i]
                val prev = rev.getOrNull(i + 1)
                val newDay = prev == null || !sameDay(prev.created, m.created)
                val grouped = prev != null && !newDay && prev.sender == m.sender && prev.kind == "text" && m.created - prev.created < 5 * 60_000
                val mark = if (m.id == highlighted) Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = .16f)) else Modifier
                Column(Modifier.animateItem().then(mark).then(if (m.kind == "text" || m.kind == "file") Modifier.swipeToReply { replyTo = m; editing = null } else Modifier)) {
                    if (newDay) DayChip(m.created)
                    if (m.id == firstNew) NewMessagesLine(pal)
                    if (m.kind == "call") CallEntry(m, me, inCall = inThisCall, onJoin = { cb -> joinCall(cb, account, convId, me) }, onCallBack = { onCall(it) })
                    else if (m.kind == "text" || m.kind == "file") Bubble(m, mine = m.sender == me, showName = c?.kind != "dm" && !grouped && m.sender != me, seen = m.id <= readUpTo,
                        onLong = { menuFor = m }, onReact = { e -> scope.launch { runCatching { store.api.react(m.id, e) } } }, me = me, onQuote = ::jumpTo)
                    else if (m.body.endsWith(PINNED_NOTE)) NewMessagesLine(pal, m.body)
                    else SystemLine(m)
                }
            }
            if (more[convId] == true) item { Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp) } }
        }
        if (away) JumpToLatest(pal, ::latest, Modifier.align(Alignment.BottomEnd))
        }
        }
    }

    menuFor?.let { m ->
        `in`.devh.mail.ui.design.DevmailSheet(onDismissRequest = { menuFor = null }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 20.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    QUICK.forEach { e -> `in`.devh.mail.ui.design.DevmailTextButton({ scope.launch { runCatching { store.api.react(m.id, e) } }; menuFor = null }) { Text(e, style = MaterialTheme.typography.headlineSmall) } }
                }
                ListItem(headlineContent = { Text("Reply") }, leadingContent = { Icon(Icons.AutoMirrored.Rounded.Reply, null) }, modifier = Modifier.clickable { replyTo = m; editing = null; menuFor = null })
                if (!m.deleted && m.file?.expired != true) ListItem(headlineContent = { Text("Forward") }, leadingContent = { Icon(Icons.AutoMirrored.Rounded.Forward, null) }, modifier = Modifier.clickable { forward(m); menuFor = null })
                if (c?.canPin == true && !m.deleted) {
                    val isPinned = c.pinned?.id == m.id
                    ListItem(headlineContent = { Text(if (isPinned) "Unpin" else "Pin") }, leadingContent = { Icon(Icons.Rounded.PushPin, null) }, modifier = Modifier.clickable { pin(m.id.takeIf { !isPinned }); menuFor = null })
                }
                val f = m.file
                if (f != null && !m.deleted && !f.kept && !f.expired) {
                    ListItem(headlineContent = { Text("Keep") }, supportingContent = { Text("Stop it from being deleted after 7 days") }, leadingContent = { Icon(Icons.Rounded.PushPin, null) },
                        modifier = Modifier.clickable { scope.launch { runCatching { store.keep(m.id) }.onFailure { err = it.message } }; menuFor = null })
                }
                if (f != null && !m.deleted && !f.expired && f.url != null) {
                    ListItem(headlineContent = { Text("Open") }, leadingContent = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null) }, modifier = Modifier.clickable { openUrl(context, f.download ?: f.url); menuFor = null })
                }
                if (m.body.isNotBlank()) ListItem(headlineContent = { Text("Copy") }, leadingContent = { Icon(Icons.Rounded.ContentCopy, null) }, modifier = Modifier.clickable { clipboard.setText(AnnotatedString(m.body)); menuFor = null })
                if (m.sender == me && !m.deleted && m.kind == "text") {
                    ListItem(headlineContent = { Text("Edit") }, leadingContent = { Icon(Icons.Rounded.Edit, null) }, modifier = Modifier.clickable { editing = m; replyTo = null; text = m.body; menuFor = null })
                }
                if (m.sender == me && !m.deleted) {
                    ListItem(headlineContent = { Text("Delete", color = MaterialTheme.colorScheme.error) }, leadingContent = { Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error) },
                        modifier = Modifier.clickable { scope.launch { runCatching { store.api.delete(m.id) } }; menuFor = null })
                }
                Spacer(Modifier.navigationBarsPadding())
            }
        }
    }
}

/** Join the call a message is about: answer its ring if it's ringing for me. */
private fun joinCall(cb: CallBody, account: String, conv: String, me: String) {
    CallManager.request(JoinRequest(code = cb.code, video = cb.video, account = account, ring = cb.ring.takeIf { cb.state == "ringing" && cb.bySub != me }))
}

@Composable
private fun DayChip(ms: Long) {
    val now = System.currentTimeMillis()
    val label = when {
        sameDay(ms, now) -> "Today"
        sameDay(ms, now - 86_400_000L) -> "Yesterday"
        else -> DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(ms))
    }
    Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) { Text(label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) }
    }
}

@Composable
private fun SystemLine(m: Msg) {
    Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
        Text(m.body, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Bubble(m: Msg, mine: Boolean, showName: Boolean, seen: Boolean, me: String, onLong: () -> Unit, onReact: (String) -> Unit, onQuote: (Long) -> Unit) {
    val bg = if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
    val fg = if (mine) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    Column(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
        if (showName) Text(m.senderName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 12.dp, top = 6.dp, bottom = 2.dp))
        Surface(
            shape = RoundedCornerShape(18.dp), color = bg, contentColor = fg,
            modifier = Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(18.dp)).combinedClickable(onClick = {}, onLongClick = onLong, onDoubleClick = { onReact("❤️") })
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (m.forwarded && !m.deleted) Text("↪ Forwarded", style = MaterialTheme.typography.labelSmall, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, color = fg.copy(alpha = 0.6f))
                m.replyTo?.let { r ->
                    Column(Modifier.padding(bottom = 6.dp).clip(RoundedCornerShape(10.dp)).background(fg.copy(alpha = 0.08f)).combinedClickable(onLongClick = onLong) { onQuote(r.id) }.padding(horizontal = 8.dp, vertical = 4.dp)) {
                        Text(r.senderName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(if (r.deleted) "Message deleted" else r.body, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (m.deleted) Text("Message deleted", style = MaterialTheme.typography.bodyMedium, color = fg.copy(alpha = 0.6f))
                else {
                    m.file?.let { FileBody(it, fg, onLong) }
                    if (m.body.isNotBlank()) MessageText(m.body, MaterialTheme.typography.bodyLarge, fg, if (mine) fg else MaterialTheme.colorScheme.primary)
                    m.preview?.let { LinkCard(it, fg, onLong) }
                }
                Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                    if (m.edited && !m.deleted) Text("edited · ", style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.6f))
                    Text(DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(m.created)), style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.6f))
                    if (mine && !m.deleted) { Spacer(Modifier.width(4.dp)); Icon(if (seen) Icons.Rounded.DoneAll else Icons.Rounded.Done, if (seen) "Seen" else "Sent", Modifier.size(16.dp), tint = fg.copy(alpha = if (seen) 1f else .55f)) }
                }
            }
        }
        if (m.reactions.isNotEmpty()) Row(Modifier.padding(top = 2.dp, start = 6.dp, end = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            m.reactions.forEach { r ->
                val minee = me in r.subs
                Surface(shape = CircleShape, color = if (minee) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.clip(CircleShape).clickable { onReact(r.emoji) }) {
                    Text("${r.emoji} ${r.subs.size}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                }
            }
        }
    }
}

/** A call in the conversation: how it went, and Join (while on) or Call back. */
@Composable
private fun CallEntry(m: Msg, me: String, inCall: Boolean, onJoin: (CallBody) -> Unit, onCallBack: (Boolean) -> Unit) {
    val cb = m.call() ?: return SystemLine(m.copy(body = "Call"))
    val mine = cb.bySub == me
    val missed = cb.state == "missed" && !mine
    val on = cb.state == "live" || cb.state == "ringing"
    val k = `in`.devh.mail.ui.design.rememberDK()
    if (k != null) {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
            Row(Modifier.widthIn(min = 220.dp, max = 300.dp).border(1.dp, if (missed || on) k.fg else k.t.line).padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    `in`.devh.mail.ui.design.DText((if (missed) "! " else if (on) "> " else "# ") + callText(cb, mine).lowercase(), 13.5f, k.fg, weight = if (missed || on) 800 else 400, family = k.family)
                    `in`.devh.mail.ui.design.DText(DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(m.created)) + if (!cb.direct && !mine) " · ${cb.byName}" else "", 12f, k.dim, family = k.family, maxLines = 1)
                }
                when {
                    on && !inCall -> `in`.devh.mail.ui.design.ShellAction(k, if (cb.state == "ringing" && !mine) "answer" else "join", { onJoin(cb) }, strong = true)
                    !on -> `in`.devh.mail.ui.design.ShellAction(k, if (mine) "call again" else "call back", { onCallBack(cb.video) }, strong = true)
                }
            }
        }
        return
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Surface(shape = RoundedCornerShape(18.dp), color = if (missed) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHighest, modifier = Modifier.widthIn(min = 220.dp, max = 300.dp)) {
            Row(Modifier.padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(38.dp).clip(CircleShape).background(if (missed) MaterialTheme.colorScheme.error else if (on) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                    Icon(when { missed -> Icons.Rounded.CallMissed; cb.video -> Icons.Rounded.Videocam; else -> Icons.Rounded.Call }, null, tint = if (missed) MaterialTheme.colorScheme.onError else if (on) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
                }
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Text(callText(cb, mine), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(m.created)) + if (!cb.direct && !mine) " · ${cb.byName}" else "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                when {
                    on && !inCall -> Button({ onJoin(cb) }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary, contentColor = MaterialTheme.colorScheme.onTertiary), contentPadding = PaddingValues(horizontal = 14.dp)) { Text(if (cb.state == "ringing" && !mine) "Answer" else "Join") }
                    !on -> `in`.devh.mail.ui.design.DevmailTextButton({ onCallBack(cb.video) }) { Text(if (mine) "Call again" else "Call back") }
                }
            }
        }
    }
}

private fun fileMeta(context: android.content.Context, uri: android.net.Uri): Pair<String, Long> {
    var name = uri.lastPathSegment?.substringAfterLast('/') ?: "file"
    var size = -1L
    runCatching {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME, android.provider.OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                c.getString(0)?.let { name = it }
                if (!c.isNull(1)) size = c.getLong(1)
            }
        }
    }
    if (size < 0) size = runCatching { context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } }.getOrNull() ?: -1L
    return name to size
}

private fun openUrl(context: android.content.Context, url: String) {
    // devh links (another chat, a call, a doc, an event…) open in the app; the rest in the browser.
    if (url.startsWith("https://") && ".${Brand.DOMAIN}/" in url && "/api/" !in url) `in`.devh.mail.ui.design.DevhLinks.open(context, url)
    else runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

internal fun fileSize(n: Long): String = when {
    n < 1024 -> "$n B"
    n < 1 shl 20 -> "${n / 1024} KB"
    n < 1 shl 30 -> "%.1f MB".format(n / 1048576.0)
    else -> "%.1f GB".format(n / 1073741824.0)
}

internal fun deletesIn(expires: Long): String {
    val ms = expires - System.currentTimeMillis()
    val d = Math.round(ms / 86_400_000.0)
    return when {
        d > 1 -> "in $d days"
        ms > 3_600_000 -> "in ${ms / 3_600_000} h"
        else -> "soon"
    }
}

/** The page a message links to: picture, site, title and description; tap opens it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LinkCard(p: LinkPreview, fg: Color, onLong: () -> Unit) {
    val context = LocalContext.current
    Column(
        Modifier.padding(top = 6.dp).widthIn(max = 276.dp).clip(RoundedCornerShape(12.dp)).background(fg.copy(alpha = 0.08f))
            .combinedClickable(onClick = { openUrl(context, p.url) }, onLongClick = onLong)
    ) {
        if (p.image != null) {
            coil.compose.AsyncImage(
                model = p.image, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().heightIn(max = 140.dp).aspectRatio(1.91f)
            )
        }
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            if (p.site.isNotBlank()) Text(p.site, style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (p.title.isNotBlank()) Text(p.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (p.description.isNotBlank()) Text(p.description, style = MaterialTheme.typography.bodySmall, color = fg.copy(alpha = 0.75f), maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

internal fun openLink(context: android.content.Context, url: String) = openUrl(context, url)

/** A file in a bubble: pictures show; anything else is a card that opens it. Then whether it will be deleted. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileBody(f: ChatFile, fg: Color, onLong: () -> Unit) {
    val context = LocalContext.current
    var viewing by remember { mutableStateOf(false) }
    if (viewing) ImageViewer(f) { viewing = false }
    val open: () -> Unit = { if (f.image) viewing = true else (f.download ?: f.url)?.let { openUrl(context, if (f.video || f.audio) f.url ?: it else it) } }
    Column(Modifier.padding(bottom = 4.dp)) {
        if (f.expired || f.url == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.InsertDriveFile, null, Modifier.size(22.dp), tint = fg.copy(alpha = 0.5f))
                Text(f.name, Modifier.padding(start = 8.dp), style = MaterialTheme.typography.bodyMedium, color = fg.copy(alpha = 0.5f),
                    textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        } else if (f.image) {
            coil.compose.AsyncImage(
                model = f.url, contentDescription = f.name, contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                modifier = Modifier.widthIn(min = 160.dp, max = 276.dp).heightIn(min = 80.dp, max = 320.dp).clip(RoundedCornerShape(12.dp))
                    .combinedClickable(onClick = { open() }, onLongClick = onLong)
            )
        } else if (f.audio) {
            VoicePlayer(f.url, fg)
        } else {
            Row(
                Modifier.clip(RoundedCornerShape(12.dp)).background(fg.copy(alpha = 0.08f)).combinedClickable(onClick = { open() }, onLongClick = onLong).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(when { f.video -> Icons.Rounded.Movie; f.audio -> Icons.Rounded.AudioFile; else -> Icons.Rounded.InsertDriveFile }, null, Modifier.size(30.dp))
                Column(Modifier.padding(start = 10.dp).widthIn(max = 200.dp)) {
                    Text(f.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("${fileSize(f.size)} · ${if (f.video || f.audio) "Play" else "Open"}", style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.7f))
                }
            }
        }
        Text(
            when {
                f.expired -> "Expired: files are deleted after 7 days unless kept"
                f.kept -> "Kept" + (f.keptName?.let { " by $it" } ?: "")
                else -> "Deletes ${deletesIn(f.expires)} · long-press to keep"
            },
            style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.6f), modifier = Modifier.padding(top = 4.dp)
        )
    }
}

/** "Share to devh Chat": pick the conversation the shared text or files go to. */
@Composable
private fun SharePicker(store: ChatStore, share: ChatShare, onCancel: () -> Unit, onPick: (String) -> Unit) {
    val convs by store.convs.collectAsState()
    val online by store.online.collectAsState()
    var q by remember { mutableStateOf("") }
    val me = store.me
    val list = (convs ?: emptyList()).filter { q.isBlank() || it.title(me).contains(q.trim(), ignoreCase = true) }.sortedByDescending { it.lastAt }
    val k = `in`.devh.mail.ui.design.rememberDK()
    if (k != null) {
        Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
            `in`.devh.mail.ui.design.ShellHeader(k, "~/chat/send", onCancel)
            val what = when {
                share.files.size == 1 -> share.files[0].name
                share.files.size > 1 -> "${share.files.size} files"
                else -> share.text.replace(Regex("\\s+"), " ")
            }
            `in`.devh.mail.ui.design.DText("> $what", 12.5f, k.dim, Modifier.padding(horizontal = 20.dp), family = k.family, maxLines = 1)
            Box(Modifier.padding(horizontal = 20.dp)) { `in`.devh.mail.ui.design.ShellInput(k, "search conversations", q, { q = it }) }
            if (convs == null) `in`.devh.mail.ui.design.DesignLoading(k)
            else LazyColumn(Modifier.fillMaxSize().padding(top = 8.dp)) {
                items(list, key = { it.id }) { c -> ConvRow(c, me, online, onClick = { onPick(c.id) }) }
                if (list.isEmpty()) item { `in`.devh.mail.ui.design.ShellComment(k, "no conversations") }
            }
        }
        return
    }
    Scaffold(
        topBar = {
            Column(Modifier.statusBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onCancel) { Icon(Icons.Rounded.Close, "Cancel") }
                    Column(Modifier.weight(1f)) {
                        Text("Send to…", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        val what = when {
                            share.files.size == 1 -> share.files[0].name
                            share.files.size > 1 -> "${share.files.size} files"
                            else -> share.text.replace(Regex("\\s+"), " ")
                        }
                        Text(what, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), singleLine = true,
                    placeholder = { Text("Search conversations") }, leadingIcon = { Icon(Icons.Rounded.Search, null) }, shape = RoundedCornerShape(14.dp))
            }
        }
    ) { pad ->
        if (convs == null) Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        else LazyColumn(Modifier.fillMaxSize().padding(pad)) {
            items(list, key = { it.id }) { c -> ConvRow(c, me, online, onClick = { onPick(c.id) }) }
            if (list.isEmpty()) item { Text("No conversations", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

/**
 * A list row as a card in an expressive segmented group: large corners at the group's ends, small
 * between, squash and haptic on press, staggered entrance. [index] -1 draws a plain full-width row
 * (pickers, sheets).
 */
@Composable
private fun groupCard(index: Int, count: Int, emphasised: Boolean, key: Any, onClick: () -> Unit): Modifier {
    if (index < 0 || `in`.devh.mail.ui.design.isShell) return Modifier.fillMaxWidth().clickable(onClick = onClick)
    val shape = `in`.devh.mail.ui.design.groupShape(index, count)
    return Modifier.fillMaxWidth()
        .padding(horizontal = 10.dp, vertical = 1.dp)
        .reveal(index, key)
        .expressiveClick(shape, onClick = onClick)
        .background(if (emphasised) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainer)
}
