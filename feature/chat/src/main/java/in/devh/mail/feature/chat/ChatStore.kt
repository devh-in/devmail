package `in`.devh.mail.feature.chat

import `in`.devh.mail.core.model.Brand

import `in`.devh.mail.feature.calls.DevhSession
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject

/** App-wide chat state that other parts (push) look at. */
object ChatState {
    /** The conversation on screen right now: its pushes aren't shown. */
    val openConv = MutableStateFlow<String?>(null)
    /** The app is visible. The socket closes without it, so the server counts us away and pushes. */
    @Volatile var foreground = false
    /** Set by the app: tell about a message that arrived while another screen was open. */
    var notify: ((conv: Conv, msg: Msg, account: String?) -> Unit)? = null
    /** A conversation to open (from a notification or a link). */
    val pendingOpen = MutableStateFlow<String?>(null)
    /** Unread conversations, for badges. */
    val unread = MutableStateFlow(0)
    /** Something shared from another app ("Share to devh Chat"), waiting for a conversation to be picked. */
    val pendingShare = MutableStateFlow<ChatShare?>(null)
}

/** A file shared into the app, already copied to the cache (the sharing app's permission doesn't last). */
data class SharedFile(val path: String, val name: String, val mime: String, val size: Long)
data class ChatShare(val text: String, val files: List<SharedFile>, val forwarded: Boolean = false)

/** chat.devh.in conversation links: https://chat.devh.in/c/{id}. */
object ChatLinks {
    private val CONV = Regex("""^https://chat\.devh\.in/c/([0-9a-fA-F-]{36})""")
    fun convOf(url: String?): String? = url?.let { CONV.find(it)?.groupValues?.get(1) }
}

data class Typing(val name: String, val until: Long)

/**
 * One account's chat: conversations, loaded messages, who's typing and online, kept live
 * over devh Chat's websocket while anything is watching.
 */
class ChatStore private constructor(val api: ChatApi) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _convs = MutableStateFlow<List<Conv>?>(null)
    val convs: StateFlow<List<Conv>?> = _convs
    private val _messages = MutableStateFlow<Map<String, List<Msg>>>(emptyMap())
    val messages: StateFlow<Map<String, List<Msg>>> = _messages
    private val _more = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val more: StateFlow<Map<String, Boolean>> = _more
    private val _typing = MutableStateFlow<Map<String, Map<String, Typing>>>(emptyMap())
    val typing: StateFlow<Map<String, Map<String, Typing>>> = _typing
    private val _online = MutableStateFlow<Set<String>>(emptySet())
    val online: StateFlow<Set<String>> = _online
    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected
    val error = MutableStateFlow<String?>(null)

    var me: String = api.session.cachedUser?.sub.orEmpty(); private set
    private var ws: WebSocket? = null
    private var users = 0
    private var retry = 1000L
    private var lastTyping = 0L

    // ── lifecycle ──

    /** Something on screen wants live chat. Pair with [release]. */
    @Synchronized fun acquire() {
        users++
        if (users == 1) { connect(); scope.launch { refresh() } }
    }

    @Synchronized fun release() {
        users--
        if (users <= 0) { users = 0; ws?.close(1000, null); ws = null; offline() }
    }

    suspend fun refresh() {
        if (_convs.value == null) api.session.cached { api.convs() }?.let { if (_convs.value == null) setConvs(it) }
        if (me.isEmpty()) me = runCatching { api.session.me().sub }.getOrDefault("")
        runCatching { api.convs() }.fold({ setConvs(it); error.value = null }, { error.value = it.message })
    }

    private fun setConvs(list: List<Conv>) {
        val sorted = list.filter { it.kind != "thread" || it.unread > 0 || it.last != null }.sortedByDescending { it.last?.created ?: it.lastAt }
        _convs.value = sorted
        ChatState.unread.value = sorted.count { it.unread > 0 && !it.muted }
    }

    @Synchronized private fun foreground(on: Boolean) {
        if (users <= 0) return
        if (on) { connect(); scope.launch { refresh() } }
        else { ws?.close(1000, null); ws = null; offline() }
    }

    private fun connect() {
        if (ws != null || !ChatState.foreground) return
        scope.launch {
            val token = runCatching { api.session.accessToken() }.getOrNull() ?: run { later(); return@launch }
            val req = Request.Builder().url("wss://chat.${Brand.DOMAIN}/ws").header("Authorization", "Bearer $token").build()
            // Gone to the background or released while the token was fetched.
            synchronized(this@ChatStore) {
            if (ws != null || users <= 0 || !ChatState.foreground) return@launch
            ws = api.http.newWebSocket(req, object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    retry = 1000; _connected.value = true
                    // Catch up on what arrived while we were away.
                    scope.launch { refresh(); ChatState.openConv.value?.let { if (_messages.value.containsKey(it)) load(it) } }
                }
                override fun onMessage(webSocket: WebSocket, text: String) { runCatching { onEvent(JSONObject(text)) } }
                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { dropped(webSocket) }
                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { dropped(webSocket) }
            })
            }
        }
    }

    private fun dropped(s: WebSocket) {
        if (ws !== s) return
        ws = null; offline()
        later()
    }

    private fun offline() { _connected.value = false; _online.value = emptySet() }

    private fun later() {
        if (users <= 0) return
        scope.launch { delay(retry); retry = (retry * 2).coerceAtMost(20_000); if (users > 0) connect() }
    }

    // ── events ──

    private fun onEvent(e: JSONObject) {
        when (e.optString("type")) {
            "hello" -> _online.value = e.optJSONArray("online")?.let { a -> (0 until a.length()).map { a.optString(it) }.toSet() } ?: emptySet()
            "presence" -> _online.update { if (e.optBoolean("online")) it + e.optString("sub") else it - e.optString("sub") }
            "message" -> {
                val m = ChatApi.msgOf(e.getJSONObject("message"))
                // Your own message can arrive here before the send call returns: don't show it twice.
                if (m.sender == me) inFlight?.let { k -> _pending.update { l -> l.filterNot { it.key == k && it.conv == m.conv && it.body == m.body } } }
                upsert(m)
                clearTyping(m.conv, m.sender)
                val list = _convs.value ?: return
                val c = list.firstOrNull { it.id == m.conv }
                if (c == null) { scope.launch { refresh(); _convs.value?.firstOrNull { it.id == m.conv }?.let { announce(it, m) } }; return }
                val mine = m.sender == me
                val open = ChatState.openConv.value == m.conv
                announce(c, m)
                setConvs(list.map { if (it.id == m.conv) it.copy(last = m.toLast(), lastAt = m.created, unread = if (mine || open) it.unread else it.unread + if (m.countsUnread()) 1 else 0) else it })
            }
            "message.update" -> {
                val m = ChatApi.msgOf(e.getJSONObject("message"))
                upsert(m)
                _convs.value?.let { list -> setConvs(list.map { if (it.id == m.conv && it.last?.id == m.id) it.copy(last = m.toLast()) else it }) }
            }
            "conv" -> {
                val c = ChatApi.convOf(e.getJSONObject("conv"))
                setConvs((_convs.value ?: emptyList()).filter { it.id != c.id } + c)
            }
            "conv.remove" -> setConvs((_convs.value ?: emptyList()).filter { it.id != e.optString("id") })
            "read" -> {
                val conv = e.optString("conv"); val sub = e.optString("sub"); val id = e.optLong("id")
                _convs.value?.let { list ->
                    setConvs(list.map { c ->
                        if (c.id != conv) c
                        else c.copy(
                            members = c.members.map { if (it.sub == sub) it.copy(lastRead = maxOf(it.lastRead, id)) else it },
                            unread = if (sub == me) 0 else c.unread, lastRead = if (sub == me) maxOf(c.lastRead, id) else c.lastRead,
                        )
                    })
                }
            }
            "typing" -> {
                val conv = e.optString("conv"); val sub = e.optString("sub")
                _typing.update { t -> t + (conv to ((t[conv] ?: emptyMap()) + (sub to Typing(e.optString("name"), System.currentTimeMillis() + 4000)))) }
                scope.launch { delay(4200); _typing.update { t -> t + (conv to (t[conv] ?: emptyMap()).filterValues { it.until > System.currentTimeMillis() }) } }
            }
        }
    }

    /** Calls ring by push; muted conversations and the one on screen stay quiet. */
    private fun announce(c: Conv, m: Msg) {
        if (m.sender != me && ChatState.openConv.value != m.conv && !c.muted && (m.kind == "text" || m.kind == "file")) ChatState.notify?.invoke(c, m, api.session.cachedUser?.email)
    }

    private fun clearTyping(conv: String, sub: String) = _typing.update { t -> t + (conv to ((t[conv] ?: emptyMap()) - sub)) }

    private fun Msg.toLast() = LastMsg(id, sender, senderName, when {
        deleted -> ""
        kind == "file" -> "📎 " + body.ifBlank { file?.name ?: "File" }.take(160)
        else -> body.take(160)
    }, created, deleted, kind)
    private fun Msg.countsUnread() = kind == "text" || kind == "file" || (kind == "call" && call()?.state == "missed")

    private fun upsert(m: Msg) = _messages.update { all ->
        val cur = all[m.conv] ?: return@update all
        val next = if (cur.any { it.id == m.id }) cur.map { if (it.id == m.id) m else it } else (cur + m).sortedBy { it.id }
        all + (m.conv to next)
    }

    // ── actions ──

    /** Chats showing messages from disk: the next answer replaces them (merging could leave a gap). */
    private val stale = java.util.Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap<String, Boolean>())

    suspend fun load(conv: String) {
        if (_messages.value[conv] == null) api.session.cached { api.messages(conv) }?.let { (list, more) ->
            if (_messages.value[conv] == null) {
                stale += conv
                _messages.update { it + (conv to list.sortedBy { m -> m.id }) }
                _more.update { it + (conv to more) }
            }
        }
        runCatching { api.messages(conv) }.onSuccess { (list, more) ->
            // Keep older pages already loaded.
            val had = if (stale.remove(conv)) emptyList() else _messages.value[conv].orEmpty()
            val oldest = list.minOfOrNull { it.id } ?: Long.MAX_VALUE
            val older = if (had.any { it.id >= oldest }) had.filter { it.id < oldest } else emptyList()
            _messages.update { it + (conv to (older + list).sortedBy { m -> m.id }) }
            if (older.isEmpty()) _more.update { it + (conv to more) }
        }.onFailure { error.value = it.message }
    }

    suspend fun loadOlder(conv: String) {
        val first = _messages.value[conv]?.firstOrNull()?.id ?: return
        if (_more.value[conv] != true) return
        runCatching { api.messages(conv, before = first) }.onSuccess { (list, more) ->
            _messages.update { all -> all + (conv to (list + (all[conv] ?: emptyList())).distinctBy { it.id }.sortedBy { it.id }) }
            _more.update { it + (conv to more) }
        }
    }

    /** Loads older messages until [mid] is loaded (or there are no more); true when it is. */
    suspend fun loadUntil(conv: String, mid: Long): Boolean {
        repeat(40) {
            val list = _messages.value[conv] ?: return false
            if (list.any { it.id == mid }) return true
            if (_more.value[conv] != true || (list.firstOrNull()?.id ?: 0) < mid) return false
            loadOlder(conv)
        }
        return _messages.value[conv]?.any { it.id == mid } == true
    }

    suspend fun send(conv: String, text: String, replyTo: Long?, forwarded: Boolean = false) {
        val m = api.send(conv, text, replyTo, forwarded)
        upsert(m)
        _convs.value?.let { list -> setConvs(list.map { if (it.id == conv) it.copy(last = m.toLast(), lastAt = m.created) else it }) }
    }

    /** A message on its way: shown at once, kept with a retry if it couldn't go. */
    data class Pending(val key: Long, val conv: String, val body: String, val replyTo: Long?, val failed: Boolean, val created: Long)
    private val _pending = MutableStateFlow<List<Pending>>(emptyList())
    val pending: StateFlow<List<Pending>> = _pending
    private val sendOrder = Mutex()
    private var inFlight: Long? = null

    // shortcut: kept in memory, so an unsent message is lost if the app is killed; store it when that matters.
    fun queue(conv: String, body: String, replyTo: Long?) {
        val p = Pending(System.nanoTime(), conv, body, replyTo, false, System.currentTimeMillis())
        _pending.update { it + p }
        deliver(p)
    }

    fun retry(key: Long) {
        val p = _pending.value.firstOrNull { it.key == key && it.failed } ?: return
        _pending.update { l -> l.map { if (it.key == key) it.copy(failed = false) else it } }
        deliver(p)
    }

    fun discard(key: Long) = _pending.update { l -> l.filter { it.key != key } }

    // One at a time, so messages arrive in the order they were typed.
    private fun deliver(p: Pending) = scope.launch {
        sendOrder.withLock {
            inFlight = p.key
            runCatching { send(p.conv, p.body, p.replyTo) }.fold(
                { discard(p.key) },
                { _pending.update { l -> l.map { if (it.key == p.key) it.copy(failed = true) else it } } },
            )
            inFlight = null
        }
    }

    /** Files being sent, with progress 0..1. */
    data class Upload(val key: Long, val conv: String, val name: String, val progress: Float)
    private val _uploads = MutableStateFlow<List<Upload>>(emptyList())
    val uploads: StateFlow<List<Upload>> = _uploads

    /** Sends a file (to the sender's devh Drive); it deletes itself after 7 days unless kept. */
    suspend fun sendFile(conv: String, name: String, size: Long, mime: String, caption: String, replyTo: Long?, forwarded: Boolean = false, open: () -> java.io.InputStream) {
        val key = System.nanoTime()
        _uploads.update { it + Upload(key, conv, name, 0f) }
        try {
            val m = api.sendFile(conv, name, size, mime, caption, replyTo, open, { p ->
                _uploads.update { l -> l.map { if (it.key == key) it.copy(progress = p) else it } }
            }, forwarded)
            upsert(m)
            _convs.value?.let { list -> setConvs(list.map { if (it.id == conv) it.copy(last = m.toLast(), lastAt = m.created) else it }) }
        } finally {
            _uploads.update { l -> l.filter { it.key != key } }
        }
    }

    suspend fun keep(mid: Long) { upsert(api.keep(mid)) }

    suspend fun pin(conv: String, mid: Long?) = upsertConv(api.pin(conv, mid))

    fun markRead(conv: String) {
        val last = _messages.value[conv]?.lastOrNull()?.id ?: return
        val c = _convs.value?.firstOrNull { it.id == conv }
        if (c != null && c.lastRead >= last && c.unread == 0) return
        _convs.value?.let { list -> setConvs(list.map { if (it.id == conv) it.copy(unread = 0, lastRead = last) else it }) }
        scope.launch { runCatching { api.read(conv, last) } }
    }

    fun typing(conv: String) {
        val now = System.currentTimeMillis()
        if (now - lastTyping < 2500) return
        lastTyping = now
        ws?.send(JSONObject().put("type", "typing").put("conv", conv).toString())
    }

    fun upsertConv(c: Conv) = setConvs((_convs.value ?: emptyList()).filter { it.id != c.id } + c)

    companion object {
        private val stores = HashMap<String, ChatStore>()
        /** The main activity started or stopped. */
        @Synchronized fun setForeground(on: Boolean) { ChatState.foreground = on; stores.values.forEach { it.foreground(on) } }
        @Synchronized fun of(session: DevhSession): ChatStore = stores.getOrPut(session.accountKey) { ChatStore(ChatApi(session)) }
    }
}

/** What a conversation is called from where I stand: the other person in a DM. */
fun Conv.title(me: String): String = when {
    kind == "dm" -> members.firstOrNull { it.sub != me }?.name ?: name.ifBlank { "Direct message" }
    else -> name.ifBlank { members.filter { it.sub != me }.joinToString(", ") { it.name.substringBefore(' ') }.ifBlank { "Group" } }
}

fun Conv.other(me: String): ChatMember? = if (kind == "dm") members.firstOrNull { it.sub != me } else null

fun callText(c: CallBody, mine: Boolean): String {
    val kind = if (c.video) "video call" else "voice call"
    val Kind = if (c.video) "Video call" else "Voice call"
    return when (c.state) {
        "ringing" -> if (mine) "Calling… ($kind)" else "Incoming $kind"
        "live" -> if (c.direct) "$Kind in progress" else "${c.byName.substringBefore(' ')} started a $kind"
        "ended" -> Kind + if (c.seconds > 0) " · ${len(c.seconds)}" else ""
        "missed" -> if (mine) "$Kind · no answer" else "Missed $kind"
        "declined" -> if (mine) "$Kind · declined" else "You declined a $kind"
        else -> Kind
    }
}

fun len(s: Long) = when {
    s < 60 -> "$s s"
    s < 3600 -> "${(s + 30) / 60} min"
    else -> "${s / 3600} h ${s % 3600 / 60} min"
}

/** The conversation list's one-line preview. */
fun previewOf(c: Conv, me: String): String {
    val l = c.last ?: return if (c.kind == "dm") "Say hi" else c.topic
    if (l.deleted) return "Message deleted"
    if (l.kind == "call") {
        // the preview may be cut short: pick the fields out of the JSON text
        fun f(k: String) = Regex("\"$k\"\\s*:\\s*\"?([^\",}]*)").find(l.body)?.groupValues?.get(1).orEmpty()
        val cb = CallBody(f("state"), f("video") == "true", f("direct") == "true", f("code"), null, f("sub"), f("name"), f("seconds").toLongOrNull() ?: 0)
        return "📞 " + callText(cb, cb.bySub == me || l.sender == me)
    }
    val who = when { l.sender == me -> "You: "; c.kind != "dm" -> "${l.senderName.substringBefore(' ')}: "; else -> "" }
    return who + l.body.replace('\n', ' ')
}
