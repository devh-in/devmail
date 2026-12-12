package `in`.devh.mail.feature.calls

import `in`.devh.mail.core.model.Brand

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import org.webrtc.*
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine
import kotlin.random.Random

/** What we've subscribed to for one remote peer: slot -> transceiver mid. */
private class Pulled(var session: String, val mids: MutableMap<String, String> = HashMap())

private const val CF_STUN = "stun:stun.cloudflare.com:3478"
private val SLOTS = listOf("mic", "cam", "screen", "screenaudio")
private const val CAM_MAX_BPS = 1_200_000
private const val SCREEN_MAX_BPS = 2_500_000

data class Media(val mic: Boolean = false, val cam: Boolean = false, val screen: Boolean = false, val screenAudio: Boolean = false)

data class Peer(
    val id: String, val seq: Int, val name: String, val host: Boolean, val media: Media, val hand: Boolean,
    val away: Boolean = false, val netQ: Int = 3, val speaking: Boolean = false,
    val camTrack: VideoTrack? = null, val screenTrack: VideoTrack? = null, val link: String = "connecting"
)

data class ChatMsg(val id: String, val from: String, val name: String, val text: String, val mine: Boolean)
data class Reaction(val key: Int, val peer: String, val emoji: String)

enum class Phase { Connecting, Waiting, In, Left, Kicked, Replaced, Denied, Error }

/** Still in (or getting into) the call. */
val Phase.live get() = this == Phase.Connecting || this == Phase.Waiting || this == Phase.In

/** Someone asking to be let in (hosts see these). */
data class Waiter(val id: String, val name: String, val email: String, val guest: Boolean)

data class CallUiState(
    val phase: Phase = Phase.Connecting,
    val error: String = "",
    val title: String = "",
    val selfId: String = "",
    val selfSeq: Int = 0,
    val isHost: Boolean = false,
    val mode: String = "p2p",
    val peers: List<Peer> = emptyList(),
    val local: Media = Media(),
    val hand: Boolean = false,
    val chat: List<ChatMsg> = emptyList(),
    val unread: Int = 0,
    val reactions: List<Reaction> = emptyList(),
    val notice: String = "",
    val online: Boolean = false,
    val pingMs: Int? = null,
    val route: AudioRoute = AudioRoute.Speaker,
    val startedAt: Long = System.currentTimeMillis(),
    val recordingBy: String? = null,
    val netQ: Int = 3,
    val frontCamera: Boolean = true,
    val connectError: String = "",
    /** Hosts: people asking to be let in. */
    val waiting: List<Waiter> = emptyList(),
    /** Rings that are calling people into this room. */
    val rings: List<RingInfo> = emptyList(),
    /** "Disconnect audio": hear nothing and send nothing, while staying in the call. */
    val deaf: Boolean = false,
    /** Why a call ended by itself ("No answer", "Declined", ...). */
    val endReason: String = "",
    /** At least one other person has been in the call. */
    val hadPeer: Boolean = false,
)

/**
 * Native client for the devh Calls hub: a websocket for signaling plus WebRTC for media.
 * Two people talk directly (p2p); three or more go through the server's SFU, driven by
 * the hub's `sfu` request/response messages. See the server brief for the wire protocol.
 */
class CallClient(
    private val app: Context,
    api: CallsApi,
    val media: LocalMedia,
    val code: String,
    private val asGuest: Boolean = false,
    title: String = "",
    /** The room's id, for ringing people (from join info). */
    var roomId: String = "",
    /** A one-to-one call from a chat: hangs up when the other person leaves, and when nobody answers. */
    val isDirect: Boolean = false,
    /** The chat conversation this call belongs to, if any. */
    val chatConv: String? = null,
    /** Who the call is with (direct calls), for the "Calling…" screen. */
    val peerName: String? = null,
) {
    val api: CallsApi get() = apiRef
    private val apiRef = api
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    /** A one-to-one call keeps the other person's name rather than the room's "A and B". */
    private fun serverTitle(fromServer: String, current: String) =
        if (isDirect && !peerName.isNullOrBlank()) peerName else fromServer.ifBlank { current }

    private val _state = MutableStateFlow(CallUiState(title = title, route = media.route, frontCamera = media.frontCamera))
    val state: StateFlow<CallUiState> = _state
    val egl: EglBase get() = media.egl
    private val s get() = _state.value

    /** Same id across websocket reconnects: that is what lets the server resume our seat. */
    private val clientId = UUID.randomUUID().toString()
    private var ws: WebSocket? = null
    private var closed = false
    private var lastSeen = 0L
    private var retryMs = 1000L
    private var loops: Job? = null
    private var noticeJob: Job? = null
    private var reactionKey = 0

    private var stun: List<String> = emptyList()
    private val direct = ConcurrentHashMap<String, DirectLink>()
    private var sfuLink: SfuLink? = null
    private val sfuInfo = ConcurrentHashMap<String, Pair<String, List<String>>>()
    private val pending = ConcurrentHashMap<Int, CompletableDeferred<JSONObject>>()
    private var reqId = 0
    private var turnReply: CompletableDeferred<List<PeerConnection.IceServer>>? = null
    private val audioTrackOwner = ConcurrentHashMap<String, String>() // remote audio track id -> peer id
    private val speakHold = HashMap<String, Int>()
    private val remoteAudio = java.util.Collections.newSetFromMap(java.util.WeakHashMap<AudioTrack, Boolean>())
    private var waitKey: String? = null
    private var autoEnd: Job? = null
    private val prevStats = HashMap<PeerConnection, Triple<Double, Double, Double>>()
    private var statTick = 0

    private val connectivity = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val netCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) { if (!closed && ws == null) scope.launch { retryMs = 1000; connect() } }
    }
    private fun isOnline() = connectivity.activeNetwork != null

    // ── lifecycle ──────────────────────────────────────────────────────────

    fun start(micOn: Boolean, camOn: Boolean) {
        media.setMicEnabled(true)
        media.onCameraError = { msg -> notice(msg) }
        var cam = false
        if (camOn) cam = media.startCamera()
        _state.update { it.copy(local = Media(mic = micOn, cam = cam), startedAt = System.currentTimeMillis()) }
        runCatching { connectivity.registerDefaultNetworkCallback(netCallback) }
        scope.launch { connect() }
        loops = scope.launch {
            launch { while (true) { delay(5000); send(JSONObject().put("type", "ping").put("t", System.currentTimeMillis())) } }
            launch {
                while (true) {
                    delay(1000)
                    if (ws != null && System.currentTimeMillis() - lastSeen > 12_000) lost(ws!!)
                    runCatching { collectStats() }
                }
            }
        }
    }

    fun leave() { send(JSONObject().put("type", "leave")); end(Phase.Left) }

    private fun end(phase: Phase, error: String = "") {
        if (closed) return
        closed = true
        loops?.cancel()
        runCatching { connectivity.unregisterNetworkCallback(netCallback) }
        _state.update { it.copy(phase = phase, error = error) }
        teardownLinks()
        ws?.close(1000, null); ws = null
        scope.launch { delay(300); scope.cancel() }
    }

    // ── websocket ──────────────────────────────────────────────────────────

    private suspend fun connect() {
        if (closed || ws != null) return
        val url = "wss://calls.${Brand.DOMAIN}/ws/${java.net.URLEncoder.encode(code, "UTF-8")}?as=${if (asGuest) "guest" else "user"}&client=$clientId" + (waitKey?.let { "&key=" + java.net.URLEncoder.encode(it, "UTF-8") } ?: "")
        val req = Request.Builder().url(url).apply { if (asGuest) header("X-Devh-Client", "android") }.build()
        lastSeen = System.currentTimeMillis() // the 12 s dead-socket timer must not fire before the first frame
        val socket = try {
            api.http.newWebSocket(req, listener())
        } catch (e: Exception) { scheduleReconnect(); return }
        ws = socket
    }

    private fun listener() = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            retryMs = 1000; lastSeen = System.currentTimeMillis()
            _state.update { it.copy(online = true, connectError = "") }
            webSocket.send(JSONObject().put("type", "ping").put("t", System.currentTimeMillis()).toString())
        }
        override fun onMessage(webSocket: WebSocket, text: String) {
            lastSeen = System.currentTimeMillis()
            scope.launch { runCatching { onHub(JSONObject(text)) } }
        }
        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            val code = response?.code
            _state.update { it.copy(connectError = if (code != null) "HTTP $code ${response.message}" else (t.message ?: t.javaClass.simpleName)) }
            if (code == 401 || code == 403 || code == 404) end(Phase.Error, "You can't join this call. Sign in again or ask the host to add you.")
            else lost(webSocket)
        }
        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) = lost(webSocket)
    }

    private fun lost(socket: WebSocket) {
        if (ws !== socket || closed) return
        ws = null
        runCatching { socket.cancel() }
        _state.update { it.copy(online = false, pingMs = null) }
        val dead = Exception("disconnected")
        pending.values.forEach { it.completeExceptionally(dead) }
        pending.clear()
        scheduleReconnect()
    }

    private fun scheduleReconnect() {
        if (closed) return
        var wait = (retryMs * (0.8 + Random.nextDouble() * 0.4)).toLong()
        retryMs = (retryMs * 2).coerceAtMost(15_000)
        if (!isOnline()) wait = wait.coerceAtLeast(3000)
        scope.launch { delay(wait); connect() }
    }

    private fun send(o: JSONObject) { ws?.send(o.toString()) }
    private fun signal(to: String, data: JSONObject) = send(JSONObject().put("type", "signal").put("to", to).put("data", data))

    private suspend fun sfu(body: JSONObject): JSONObject {
        val id = ++reqId
        val d = CompletableDeferred<JSONObject>()
        pending[id] = d
        send(body.put("type", "sfu").put("id", id))
        return try { withTimeoutOrNull(20_000) { d.await() } ?: error("sfu timeout") } finally { pending.remove(id) }
    }

    private suspend fun turnServers(): List<PeerConnection.IceServer> {
        turnReply?.let { return it.await() }
        val d = CompletableDeferred<List<PeerConnection.IceServer>>()
        turnReply = d
        send(JSONObject().put("type", "turn"))
        scope.launch { delay(8000); d.complete(emptyList()) }
        return d.await().also { if (it.isEmpty()) turnReply = null }
    }

    private fun stunServers(extra: List<PeerConnection.IceServer> = emptyList(), cloudflareOnly: Boolean = false): List<PeerConnection.IceServer> {
        val urls = if (cloudflareOnly) listOf(CF_STUN) else stun.filter { it.isNotBlank() } + CF_STUN
        return listOf(PeerConnection.IceServer.builder(urls).createIceServer()) + extra
    }

    // ── hub messages ───────────────────────────────────────────────────────

    private fun parsePeer(o: JSONObject): Peer {
        val id = o.getString("id")
        o.optJSONObject("sfu")?.let { sfuInfo[id] = it.optString("session") to it.optJSONArray("tracks").strings() }
        return Peer(
            id = id, seq = o.optInt("seq"), name = o.optString("name").ifBlank { "Guest" }, host = o.optBoolean("host"),
            media = o.optJSONObject("media").toMedia(), hand = o.optBoolean("hand"), away = o.optBoolean("away"),
            netQ = o.optJSONObject("net")?.optInt("q", 3) ?: 3
        )
    }

    private suspend fun onHub(m: JSONObject) {
        when (m.optString("type")) {
            "welcome" -> onWelcome(m)
            "waiting" -> {
                m.optString("key").takeIf { it.isNotBlank() }?.let { waitKey = it }
                if (s.phase != Phase.In) _state.update { it.copy(phase = Phase.Waiting, title = serverTitle(m.optString("title"), it.title)) }
            }
            "denied" -> end(Phase.Denied, "The host didn't let you in")
            "knock" -> m.optJSONObject("waiter")?.let { w ->
                val x = waiterOf(w)
                _state.update { st -> st.copy(waiting = st.waiting.filter { it.id != x.id } + x) }
                notice("${x.name} wants to join")
            }
            "knock-gone" -> { val id = m.optString("id"); _state.update { st -> st.copy(waiting = st.waiting.filter { it.id != id }) } }
            "knocks" -> _state.update { it.copy(waiting = (m.optJSONArray("waiting")?.objects() ?: emptyList()).map(::waiterOf)) }
            "admitted" -> { val by = m.optString("by"); if (by.isNotBlank()) notice("$by let ${m.optString("name", "someone")} in") }
            "rings" -> {
                _state.update { it.copy(rings = (m.optJSONArray("rings")?.objects() ?: emptyList()).map { CallsApi.ringOf(it) }) }
                checkAutoEnd()
            }
            "peer-joined" -> {
                val p = parsePeer(m.getJSONObject("peer"))
                _state.update { st -> st.copy(peers = st.peers.filter { it.id != p.id } + p, hadPeer = true) }
                notice("${p.name} joined")
                checkAutoEnd()
            }
            "peer-left" -> {
                val id = m.optString("peer")
                val name = s.peers.firstOrNull { it.id == id }?.name
                direct.remove(id)?.close()
                sfuLink?.drop(id)
                sfuInfo.remove(id)
                audioTrackOwner.values.removeAll { it == id }
                _state.update { st -> st.copy(peers = st.peers.filter { it.id != id }) }
                name?.let { notice("$it left") }
                checkAutoEnd()
            }
            "peer-status" -> updatePeer(m.optString("peer")) { it.copy(away = m.optBoolean("away")) }
            "peer-update" -> {
                val id = m.optString("peer")
                if (id == s.selfId) {
                    _state.update { it.copy(isHost = m.optBoolean("host")) }
                    notice(if (m.optBoolean("host")) "${m.optString("by", "A host")} made you a host" else "${m.optString("by", "A host")} removed you as host")
                } else updatePeer(id) { it.copy(host = m.optBoolean("host")) }
            }
            "mode" -> { teardownLinks(); sfuInfo.clear(); _state.update { it.copy(mode = m.optString("mode")) }; buildLinks() }
            "signal" -> if (s.mode == "p2p") onSignal(m)
            "sfu" -> pending.remove(m.optInt("id"))?.let {
                if (m.optBoolean("ok")) it.complete(m.optJSONObject("res") ?: JSONObject())
                else it.completeExceptionally(Exception(m.optString("error", "sfu error")))
            }
            "sfu-tracks" -> {
                val id = m.optString("peer")
                sfuInfo[id] = m.optString("session") to m.optJSONArray("tracks").strings()
                sfuLink?.pull(id)
            }
            "turn" -> {
                val list = (m.optJSONArray("ice")?.objects() ?: emptyList()).mapNotNull { o ->
                    val urls = o.opt("urls")
                    val u = if (urls is JSONArray) urls.strings() else listOf(urls?.toString().orEmpty()).filter { it.isNotEmpty() }
                    if (u.isEmpty()) null
                    else PeerConnection.IceServer.builder(u).setUsername(o.optString("username")).setPassword(o.optString("credential")).createIceServer()
                }
                turnReply?.complete(list)
            }
            "media" -> {
                val id = m.optString("peer")
                updatePeer(id) { it.copy(media = m.optJSONObject("media").toMedia()) }
                if (sfuInfo.containsKey(id)) sfuLink?.pull(id)
            }
            "hand" -> {
                val id = m.optString("peer"); val up = m.optBoolean("up")
                if (id == s.selfId) {
                    if (!up && s.hand) {
                        _state.update { it.copy(hand = false) }
                        m.optString("by").takeIf { it.isNotBlank() }?.let { notice("$it lowered your hand") }
                    }
                } else {
                    updatePeer(id) { it.copy(hand = up) }
                    if (up) notice("${s.peers.firstOrNull { it.id == id }?.name ?: "Someone"} raised a hand")
                }
            }
            "chat" -> {
                val c = chatOf(m)
                _state.update { it.copy(chat = (it.chat + c).takeLast(300), unread = if (c.mine) it.unread else it.unread + 1) }
            }
            "react" -> {
                val k = ++reactionKey
                _state.update { it.copy(reactions = it.reactions + Reaction(k, m.optString("peer"), m.optString("emoji"))) }
                scope.launch { delay(3500); _state.update { st -> st.copy(reactions = st.reactions.filter { it.key != k }) } }
            }
            "recording" -> {
                _state.update { it.copy(recordingBy = if (m.optBoolean("on")) m.optString("by").ifBlank { "Someone" } else null) }
                notice(if (m.optBoolean("on")) "${m.optString("by", "Someone")} started recording" else "Recording stopped")
            }
            "net" -> updatePeer(m.optString("peer")) { it.copy(netQ = m.optJSONObject("net")?.optInt("q", 3) ?: it.netQ) }
            "pong" -> if (m.has("t")) {
                val rtt = (System.currentTimeMillis() - m.optLong("t")).toInt().coerceAtLeast(0)
                _state.update { it.copy(pingMs = rtt) }
            }
            "mute-request" -> { if (s.local.mic) setMic(false); notice("${m.optString("by", "A host")} muted you") }
            "kicked" -> end(Phase.Kicked)
            "replaced" -> end(Phase.Replaced)
            "error" -> when (val e = m.optString("error")) {
                "full" -> end(Phase.Error, "This call is full")
                else -> {
                    notice(when (e) {
                        "not_host" -> "Only hosts can do that"
                        "not_allowed" -> "You're not allowed to do that"
                        "already_recording" -> "Someone else is already recording"
                        "cannot_demote_owner" -> "The room owner is always a host"
                        else -> "Something went wrong"
                    })
                }
            }
        }
    }

    private suspend fun onWelcome(m: JSONObject) {
        stun = m.optJSONArray("stun").strings()
        val self = m.optString("self")
        val mode = m.optString("mode", "p2p")
        val resumed = m.optBoolean("resumed") && self == s.selfId && mode == s.mode && s.phase == Phase.In
        val peers = (m.optJSONArray("peers")?.objects() ?: emptyList()).map { parsePeer(it) }
        val you = m.optJSONObject("you")
        val old = s.peers.associateBy { it.id }
        if (resumed) {
            val ids = peers.map { it.id }.toSet()
            old.keys.filter { it !in ids }.forEach { direct.remove(it)?.close(); sfuLink?.drop(it); sfuInfo.remove(it) }
        } else { teardownLinks(); sfuInfo.clear(); peers.forEach { p -> m.optJSONArray("peers")?.objects()?.firstOrNull { it.optString("id") == p.id }?.optJSONObject("sfu")?.let { sfuInfo[p.id] = it.optString("session") to it.optJSONArray("tracks").strings() } } }
        _state.update {
            it.copy(
                phase = Phase.In, title = serverTitle(m.optString("title"), it.title), selfId = self, selfSeq = m.optInt("seq"),
                isHost = you?.optBoolean("host") == true, mode = mode, online = true,
                peers = peers.map { p -> old[p.id]?.takeIf { resumed }?.copy(name = p.name, host = p.host, media = p.media, hand = p.hand, away = p.away) ?: p },
                chat = if (resumed) it.chat else (m.optJSONArray("chat")?.objects() ?: emptyList()).map { c -> chatOf(c, self) },
                recordingBy = m.optString("recording").takeIf { r -> r.isNotBlank() && r != "null" },
                waiting = (m.optJSONArray("waiting")?.objects() ?: emptyList()).map(::waiterOf),
                hadPeer = it.hadPeer || peers.isNotEmpty(),
            )
        }
        checkAutoEnd()
        sendMedia()
        if (s.hand) send(JSONObject().put("type", "hand").put("up", true))
        buildLinks()
        if (resumed) { direct.values.forEach { if (!it.live()) it.escalate() }; sfuLink?.let { if (!it.live()) it.failed() } }
    }

    private suspend fun onSignal(m: JSONObject) {
        val from = m.optString("from")
        val data = m.optJSONObject("data") ?: return
        var link = direct[from]
        val peer = s.peers.firstOrNull { it.id == from }
        if (link == null && peer != null && peer.seq > s.selfSeq && data.optJSONObject("sdp")?.optString("type") == "offer") {
            link = DirectLink(from, offerer = false).also { direct[from] = it }
        }
        link?.onSignal(data)
    }

    private fun waiterOf(o: JSONObject) = Waiter(o.optString("id"), o.optString("name").ifBlank { "Guest" }, o.optString("email"), o.optBoolean("guest"))

    /**
     * One-to-one calls end by themselves, like a phone call: when the other person hangs up,
     * and when everybody rung declined or didn't answer before anyone joined.
     */
    private fun checkAutoEnd() {
        if (!isDirect || closed) return
        val st = s
        val reason = when {
            st.phase != Phase.In -> null
            st.peers.isEmpty() && st.hadPeer -> "Call ended"
            st.peers.isEmpty() && !st.hadPeer && st.rings.isNotEmpty() && st.rings.all { r -> r.to.isNotEmpty() && r.to.all { it.state in DONE_STATES } } ->
                if (st.rings.flatMap { it.to }.any { it.state == "declined" }) "Declined" else "No answer"
            else -> null
        }
        autoEnd?.cancel()
        if (reason == null) return
        autoEnd = scope.launch {
            delay(if (reason == "Call ended") 900 else 2500)
            _state.update { it.copy(endReason = reason) }
            leave()
        }
    }

    private fun updatePeer(id: String, f: (Peer) -> Peer) = _state.update { st -> st.copy(peers = st.peers.map { if (it.id == id) f(it) else it }) }

    private fun chatOf(o: JSONObject, self: String = s.selfId): ChatMsg {
        val from = o.optString("from")
        val name = o.optString("name").ifBlank { s.peers.firstOrNull { it.id == from }?.name.orEmpty() }
        return ChatMsg(o.optString("id").ifBlank { UUID.randomUUID().toString() }, from, name, o.optString("text"), from == self)
    }

    private fun notice(text: String) {
        _state.update { it.copy(notice = text) }
        noticeJob?.cancel()
        noticeJob = scope.launch { delay(3500); _state.update { it.copy(notice = "") } }
    }

    // ── local controls ─────────────────────────────────────────────────────

    private fun sendMedia() = send(
        JSONObject().put("type", "media").put("mic", s.local.mic).put("cam", s.local.cam)
            .put("screen", s.local.screen).put("screenAudio", false)
    )

    private fun syncAllSenders() { direct.values.forEach { it.syncSenders() }; sfuLink?.syncSenders() }

    fun setMic(on: Boolean) { _state.update { it.copy(local = it.local.copy(mic = on)) }; syncAllSenders(); sendMedia() }
    fun toggleMic() = setMic(!s.local.mic)

    fun toggleCam() {
        val on = !s.local.cam
        if (on) {
            if (!media.startCamera()) { notice("Camera isn't available"); return }
        } else media.stopCamera()
        _state.update { it.copy(local = it.local.copy(cam = on)) }
        media.refreshProximity()
        syncAllSenders(); sendMedia()
    }

    fun flipCamera() = media.flipCamera { front -> _state.update { it.copy(frontCamera = front) } }

    fun setRoute(r: AudioRoute) { media.setRoute(r); _state.update { it.copy(route = r) }; media.refreshProximity() }
    fun cycleRoute() { val r = media.cycleRoute(); _state.update { it.copy(route = r) } }

    fun startScreenShare(permission: android.content.Intent) {
        val ok = media.startScreen(permission) { scope.launch { stopScreenShare() } }
        if (!ok) { notice("Couldn't start screen sharing"); return }
        _state.update { it.copy(local = it.local.copy(screen = true)) }
        syncAllSenders(); sendMedia()
    }

    fun stopScreenShare() {
        if (!s.local.screen) return
        media.stopScreen()
        _state.update { it.copy(local = it.local.copy(screen = false)) }
        syncAllSenders(); sendMedia()
    }

    fun toggleHand() {
        val up = !s.hand
        _state.update { it.copy(hand = up) }
        send(JSONObject().put("type", "hand").put("up", up))
    }

    /** The link others can use to join this room. */
    val joinLink: String get() = "https://calls.${Brand.DOMAIN}/c/$code"
    /** Ask the server to start/stop recording (hosts only; the server answers with a "recording" broadcast). */
    fun setRecording(on: Boolean) = send(JSONObject().put("type", "recording").put("on", on))
    fun sendChat(text: String) { text.trim().takeIf { it.isNotEmpty() }?.let { send(JSONObject().put("type", "chat").put("text", it)) } }
    fun readChat() = _state.update { it.copy(unread = 0) }
    fun react(emoji: String) = send(JSONObject().put("type", "react").put("emoji", emoji))
    fun kick(id: String) = send(JSONObject().put("type", "kick").put("peer", id))
    fun muteOther(id: String) = send(JSONObject().put("type", "mute").put("peer", id))
    fun lowerHand(id: String) = send(JSONObject().put("type", "lower").put("peer", id))
    fun setHost(id: String, host: Boolean) = send(JSONObject().put("type", "role").put("peer", id).put("host", host))
    fun admit(id: String) = send(JSONObject().put("type", "admit").put("peer", id))
    fun deny(id: String) = send(JSONObject().put("type", "deny").put("peer", id))

    /** Hear nothing and send nothing; [setDeaf] false brings the mic back as it was. */
    private var micBeforeDeaf = false
    fun setDeaf(on: Boolean) {
        if (on == s.deaf) return
        if (on) { micBeforeDeaf = s.local.mic; if (s.local.mic) setMic(false) } else if (micBeforeDeaf) setMic(true)
        _state.update { it.copy(deaf = on) }
        synchronized(remoteAudio) { remoteAudio.forEach { t -> runCatching { t.setEnabled(!on) } } }
    }

    private fun hearTrack(t: AudioTrack) {
        synchronized(remoteAudio) { remoteAudio += t }
        if (s.deaf) runCatching { t.setEnabled(false) }
    }

    /** Ring people (subs or emails) into this call. */
    suspend fun ring(who: List<String>, video: Boolean = s.local.cam) {
        if (roomId.isEmpty()) roomId = apiRef.joinInfo(code).roomId
        apiRef.ring(roomId, who, video)
    }
    suspend fun cancelRing(id: String) = apiRef.cancelRing(id)

    fun muteAll() { s.peers.filter { it.media.mic }.forEach { muteOther(it.id) } }

    // ── links ──────────────────────────────────────────────────────────────

    private fun buildLinks() {
        if (s.mode == "sfu") {
            if (sfuLink == null) sfuLink = SfuLink().also { l -> scope.launch { l.start(withTurn = false) } }
        } else {
            for (p in s.peers) if (p.seq < s.selfSeq && !direct.containsKey(p.id)) direct[p.id] = DirectLink(p.id, offerer = true)
        }
    }

    private fun teardownLinks() {
        direct.values.forEach { it.close() }; direct.clear()
        sfuLink?.close(); sfuLink = null
        audioTrackOwner.clear()
        _state.update { st -> st.copy(peers = st.peers.map { it.copy(camTrack = null, screenTrack = null, link = "connecting") }) }
    }

    private fun setRemote(peerId: String, cam: VideoTrack? = null, screen: VideoTrack? = null, link: String? = null, clearCam: Boolean = false, clearScreen: Boolean = false) {
        updatePeer(peerId) {
            it.copy(
                camTrack = if (clearCam) null else cam ?: it.camTrack,
                screenTrack = if (clearScreen) null else screen ?: it.screenTrack,
                link = link ?: it.link
            )
        }
    }

    private fun newPc(servers: List<PeerConnection.IceServer>, maxBundle: Boolean, obs: PeerConnection.Observer): PeerConnection {
        val cfg = PeerConnection.RTCConfiguration(servers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            if (maxBundle) bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
        }
        return media.factory.createPeerConnection(cfg, obs)!!
    }

    private fun trackFor(slot: String): MediaStreamTrack? = when (slot) {
        "mic" -> if (s.local.mic) media.audioTrack else null
        "cam" -> if (s.local.cam) media.cameraTrack else null
        "screen" -> if (s.local.screen) media.screenTrack else null
        else -> null
    }

    private fun applySenders(tx: Map<String, RtpTransceiver>) {
        for ((slot, t) in tx) runCatching {
            t.sender.setTrack(trackFor(slot), false)
            if (slot == "cam") capBitrate(t.sender, CAM_MAX_BPS)
            if (slot == "screen") capBitrate(t.sender, SCREEN_MAX_BPS)
        }
    }

    private fun capBitrate(sender: RtpSender, bps: Int) {
        val p = sender.parameters
        if (p.encodings.isEmpty()) return
        if (p.encodings[0].maxBitrateBps != bps) { p.encodings[0].maxBitrateBps = bps; sender.parameters = p }
    }

    // ── direct (p2p) link ──────────────────────────────────────────────────

    private inner class DirectLink(val peer: String, val offerer: Boolean) {
        private val pc: PeerConnection
        private var tx: Map<String, RtpTransceiver> = emptyMap()
        private val queued = mutableListOf<IceCandidate>()
        private var turned = false
        private var dead = false
        private val lock = Mutex()
        private var timer: Job? = null
        val peerConnection get() = pc

        init {
            pc = newPc(stunServers(), false, object : ObserverAdapter() {
                override fun onIceCandidate(c: IceCandidate) {
                    signal(peer, JSONObject().put("candidate", JSONObject().put("candidate", c.sdp).put("sdpMid", c.sdpMid).put("sdpMLineIndex", c.sdpMLineIndex)))
                }
                override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) = onIce(state)
            })
            timer = scope.launch { delay(9000); if (!live()) escalate() }
            if (offerer) {
                fun add(type: MediaStreamTrack.MediaType) = pc.addTransceiver(type, RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.SEND_RECV))
                bind(listOf(add(MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO), add(MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO),
                    add(MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO), add(MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO)))
                scope.launch { offer(false) }
            }
        }

        fun live() = pc.iceConnectionState().let { it == PeerConnection.IceConnectionState.CONNECTED || it == PeerConnection.IceConnectionState.COMPLETED }

        private fun bind(list: List<RtpTransceiver>) {
            tx = SLOTS.zip(list).toMap()
            (list[0].receiver.track() as? AudioTrack)?.let { audioTrackOwner[it.id()] = peer; hearTrack(it) }
            (list.getOrNull(3)?.receiver?.track() as? AudioTrack)?.let { hearTrack(it) }
            setRemote(peer, list[1].receiver.track() as? VideoTrack, list[2].receiver.track() as? VideoTrack, if (live()) "direct" else "connecting")
            syncSenders()
        }

        fun syncSenders() { if (!dead) applySenders(tx) }

        private suspend fun offer(restart: Boolean) = lock.withLock {
            if (dead) return@withLock
            val c = MediaConstraints()
            if (restart) c.mandatory.add(MediaConstraints.KeyValuePair("IceRestart", "true"))
            val sdp = pc.createOfferAwait(c)
            pc.setLocalAwait(stereo(sdp))
            signal(peer, JSONObject().put("sdp", sdpJson(pc.localDescription)))
        }

        suspend fun onSignal(d: JSONObject) {
            if (dead) return
            val sdp = d.optJSONObject("sdp")
            when {
                sdp?.optString("type") == "offer" -> lock.withLock {
                    pc.setRemoteAwait(SessionDescription(SessionDescription.Type.OFFER, sdp.getString("sdp")))
                    if (tx.isEmpty()) {
                        val t = pc.transceivers
                        if (t.size >= 4) {
                            t.forEach { it.setDirection(RtpTransceiver.RtpTransceiverDirection.SEND_RECV) }
                            bind(t.take(4))
                        }
                    }
                    drain()
                    val ans = pc.createAnswerAwait(MediaConstraints())
                    pc.setLocalAwait(stereo(ans))
                    signal(peer, JSONObject().put("sdp", sdpJson(pc.localDescription)))
                }
                sdp?.optString("type") == "answer" -> lock.withLock {
                    pc.setRemoteAwait(SessionDescription(SessionDescription.Type.ANSWER, sdp.getString("sdp")))
                    drain()
                }
                d.has("candidate") -> {
                    val c = d.getJSONObject("candidate")
                    val ic = IceCandidate(c.optString("sdpMid"), c.optInt("sdpMLineIndex"), c.optString("candidate"))
                    if (pc.remoteDescription != null) pc.addIceCandidate(ic) else queued.add(ic)
                }
                d.optBoolean("restart") && offerer -> { useTurn(); offer(true) }
            }
        }

        private fun drain() { queued.forEach { pc.addIceCandidate(it) }; queued.clear() }

        private suspend fun useTurn() {
            if (turned) return
            turned = true
            notice("Connecting through a relay")
            val t = turnServers()
            if (t.isNotEmpty()) pc.setConfiguration(PeerConnection.RTCConfiguration(stunServers(t)).apply { sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN })
        }

        suspend fun escalate() {
            if (dead) return
            useTurn()
            if (offerer) offer(true) else signal(peer, JSONObject().put("restart", true))
        }

        private fun onIce(state: PeerConnection.IceConnectionState) {
            if (dead) return
            when (state) {
                PeerConnection.IceConnectionState.CONNECTED, PeerConnection.IceConnectionState.COMPLETED -> {
                    timer?.cancel(); syncSenders()
                    scope.launch { setRemote(peer, link = if (isRelay(pc)) "relay" else "direct") }
                }
                PeerConnection.IceConnectionState.FAILED -> { setRemote(peer, link = "connecting"); scope.launch { escalate() } }
                PeerConnection.IceConnectionState.DISCONNECTED -> { timer?.cancel(); timer = scope.launch { delay(5000); if (!live()) escalate() } }
                else -> {}
            }
        }

        fun close() { dead = true; timer?.cancel(); runCatching { pc.close() } }
    }

    // ── SFU link ───────────────────────────────────────────────────────────

    private inner class SfuLink {
        @Volatile private var pc: PeerConnection? = null
        private val q = Mutex()
        @Volatile private var ready = false
        @Volatile private var dead = false
        private var turned = false
        private var announced = false
        private var fails = 0
        private var timer: Job? = null
        private var lossTimer: Job? = null
        private var sendTx: Map<String, RtpTransceiver> = emptyMap()
        private val pulled = ConcurrentHashMap<String, Pulled>()
        private val retries = ConcurrentHashMap<String, Int>()
        val peerConnection get() = pc

        fun live() = ready && pc?.iceConnectionState().let { it == PeerConnection.IceConnectionState.CONNECTED || it == PeerConnection.IceConnectionState.COMPLETED }

        suspend fun start(withTurn: Boolean) = q.withLock {
            if (dead) return@withLock
            ready = false; announced = false; pulled.clear(); retries.clear()
            if (withTurn) turned = true
            val servers = stunServers(if (turned) turnServers() else emptyList(), cloudflareOnly = true)
            val p = newPc(servers, true, object : ObserverAdapter() {
                override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) { onIce(state) }
            })
            pc = p
            fun add(type: MediaStreamTrack.MediaType) = p.addTransceiver(type, RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.SEND_ONLY))
            sendTx = SLOTS.zip(listOf(
                add(MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO), add(MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO),
                add(MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO), add(MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO)
            )).toMap()
            applySenders(sendTx)
            timer?.cancel()
            timer = scope.launch { delay(10_000); if (pc === p && !live()) failed() }
            val offer = p.createOfferAwait(MediaConstraints())
            p.setLocalAwait(stereo(offer))
            val tracks = JSONArray(SLOTS.map { JSONObject().put("mid", sendTx[it]!!.mid).put("name", it) })
            val res = sfu(JSONObject().put("op", "push").put("sdp", p.localDescription.description).put("tracks", tracks))
            p.setRemoteAwait(sdpOf(res.getJSONObject("sessionDescription")))
            ready = true
            applySenders(sendTx)
            s.peers.forEach { if (sfuInfo.containsKey(it.id)) pull(it.id) }
        }

        private fun onIce(state: PeerConnection.IceConnectionState) {
            if (dead) return
            lossTimer?.cancel()
            when (state) {
                PeerConnection.IceConnectionState.CONNECTED, PeerConnection.IceConnectionState.COMPLETED -> {
                    timer?.cancel(); fails = 0; applySenders(sendTx)
                    if (!announced) {
                        announced = true
                        scope.launch { runCatching { sfu(JSONObject().put("op", "announce").put("tracks", JSONArray(SLOTS))) } }
                    }
                }
                PeerConnection.IceConnectionState.FAILED -> failed()
                PeerConnection.IceConnectionState.DISCONNECTED -> lossTimer = scope.launch { delay(8000); if (!live()) failed() }
                else -> {}
            }
        }

        private var recovering = false

        /** First failure retries through TURN straight away; later ones back off 2 s, 4 s ... 30 s. */
        fun failed() {
            if (dead || recovering) return
            recovering = true
            scope.launch {
                try {
                    val firstTurn = !turned
                    if (firstTurn) { turned = true; notice("Connecting through a relay") }
                    else { notice("Reconnecting media"); delay(minOf(30_000L, 2000L shl fails.coerceAtMost(4))); fails++ }
                    if (dead) return@launch
                    q.withLock { runCatching { pc?.close() }; runCatching { sfu(JSONObject().put("op", "reset")) } }
                    start(withTurn = true)
                } catch (e: Exception) { /* next failure event retries */ } finally { recovering = false }
            }
        }

        fun syncSenders() { if (!dead && sendTx.isNotEmpty()) applySenders(sendTx) }

        fun pull(peerId: String) { scope.launch { runCatching { doPull(peerId) } } }

        private suspend fun doPull(peerId: String) {
            var again = false
            q.withLock {
                val p = pc ?: return
                if (!ready || dead) return
                val (session, published) = sfuInfo[peerId] ?: return
                var prior = pulled[peerId]
                if (prior != null && prior.session != session) { closeMids(p, prior.mids.values.toList()); clearRemoteSlots(peerId, prior.mids.keys); pulled.remove(peerId); prior = null }
                val m = s.peers.firstOrNull { it.id == peerId }?.media ?: return
                val on = mapOf("mic" to m.mic, "cam" to m.cam, "screen" to m.screen, "screenaudio" to m.screenAudio)
                // switched off -> unsubscribe
                val off = prior?.mids?.filterKeys { on[it] != true }.orEmpty()
                if (off.isNotEmpty()) {
                    closeMids(p, off.values.toList())
                    off.keys.forEach { prior!!.mids.remove(it) }
                    clearRemoteSlots(peerId, off.keys)
                }
                val want = published.filter { on[it] == true && prior?.mids?.containsKey(it) != true }
                if (want.isEmpty()) return
                val res = sfu(JSONObject().put("op", "pull").put("peer", peerId).put("tracks", JSONArray(want)))
                if (res.optBoolean("requiresImmediateRenegotiation") && res.has("sessionDescription")) {
                    p.setRemoteAwait(sdpOf(res.getJSONObject("sessionDescription")))
                    val ans = p.createAnswerAwait(MediaConstraints())
                    p.setLocalAwait(stereo(ans))
                    sfu(JSONObject().put("op", "renegotiate").put("sdp", p.localDescription.description))
                }
                val entry = prior ?: Pulled(session).also { pulled[peerId] = it }
                var failedAny = false
                for (t in res.optJSONArray("tracks")?.objects() ?: emptyList()) {
                    val mid = t.optString("mid")
                    if (mid.isEmpty() || t.has("errorCode")) { failedAny = true; continue }
                    val trx = p.transceivers.firstOrNull { it.mid == mid } ?: continue
                    val slot = t.optString("trackName").substringAfterLast('-')
                    entry.mids[slot] = mid
                    when (val tr = trx.receiver.track()) {
                        is AudioTrack -> { hearTrack(tr); if (slot == "mic") audioTrackOwner[tr.id()] = peerId }
                        is VideoTrack -> if (slot == "cam") setRemote(peerId, cam = tr, link = "sfu") else if (slot == "screen") setRemote(peerId, screen = tr, link = "sfu")
                        else -> {}
                    }
                }
                setRemote(peerId, link = "sfu")
                val n = retries[peerId] ?: 0
                if (failedAny && n < 6) { retries[peerId] = n + 1; again = true } else if (!failedAny) retries.remove(peerId)
            }
            if (again) { delay(1500); doPull(peerId) }
        }

        private fun clearRemoteSlots(peerId: String, slots: Collection<String>) {
            setRemote(peerId, clearCam = "cam" in slots, clearScreen = "screen" in slots)
        }

        private suspend fun closeMids(p: PeerConnection, mids: List<String>) {
            if (mids.isEmpty()) return
            for (t in p.transceivers) if (t.mid != null && t.mid in mids) runCatching { t.stop() }
            val offer = p.createOfferAwait(MediaConstraints())
            p.setLocalAwait(offer)
            val res = sfu(JSONObject().put("op", "close").put("sdp", p.localDescription.description).put("mids", JSONArray(mids)))
            res.optJSONObject("sessionDescription")?.let { p.setRemoteAwait(sdpOf(it)) }
        }

        fun drop(peerId: String) {
            val prior = pulled.remove(peerId) ?: return
            scope.launch { runCatching { q.withLock { pc?.let { if (ready && !dead) closeMids(it, prior.mids.values.toList()) } } } }
        }

        fun close() { dead = true; timer?.cancel(); lossTimer?.cancel(); runCatching { pc?.close() } }
    }

    // ── stats: network quality + active speaker ────────────────────────────

    private suspend fun collectStats() {
        if (s.phase != Phase.In) return
        statTick++
        val pcs = direct.values.map { it.peerConnection } + listOfNotNull(sfuLink?.peerConnection)
        var rtt: Double? = null
        var loss: Double? = null
        var failedIce = false
        val levels = HashMap<String, Double>()
        for (pc in pcs) {
            if (pc.connectionState() == PeerConnection.PeerConnectionState.CLOSED) continue
            if (pc.iceConnectionState() == PeerConnection.IceConnectionState.FAILED) failedIce = true
            val report = pc.getStatsAwait() ?: continue
            var selected: String? = null
            var lost = 0.0; var got = 0.0
            for (st in report.statsMap.values) if (st.type == "transport") (st.members["selectedCandidatePairId"] as? String)?.let { selected = it }
            for (st in report.statsMap.values) {
                val mem = st.members
                when (st.type) {
                    "candidate-pair" -> if (st.id == selected || (selected == null && mem["nominated"] == true && mem["state"] == "succeeded"))
                        (mem["currentRoundTripTime"] as? Number)?.let { rtt = maxOf(rtt ?: 0.0, it.toDouble() * 1000) }
                    "inbound-rtp" -> {
                        lost += (mem["packetsLost"] as? Number)?.toDouble()?.coerceAtLeast(0.0) ?: 0.0
                        got += (mem["packetsReceived"] as? Number)?.toDouble() ?: 0.0
                        if (mem["kind"] == "audio") {
                            val owner = audioTrackOwner[mem["trackIdentifier"] as? String ?: ""]
                            val lvl = (mem["audioLevel"] as? Number)?.toDouble()
                            if (owner != null && lvl != null) levels[owner] = maxOf(levels[owner] ?: 0.0, lvl)
                        }
                    }
                }
            }
            val prev = prevStats[pc]
            prevStats[pc] = Triple(lost, got, 0.0)
            if (prev != null) {
                val dl = lost - prev.first; val dg = got - prev.second
                if (dl + dg > 20) loss = maxOf(loss ?: 0.0, dl / (dl + dg) * 100) else if (dl + dg > 0) loss = maxOf(loss ?: 0.0, 0.0)
            }
        }
        prevStats.keys.retainAll(pcs.toSet())

        // active speaker with a short hold so the tile doesn't flicker
        val speakingNow = HashSet<String>()
        for (p in s.peers) {
            val lvl = levels[p.id] ?: 0.0
            val hold = if (lvl > 0.02 && p.media.mic) 3 else ((speakHold[p.id] ?: 0) - 1).coerceAtLeast(0)
            speakHold[p.id] = hold
            if (hold > 0) speakingNow += p.id
        }
        if (s.peers.any { (it.id in speakingNow) != it.speaking }) {
            _state.update { st -> st.copy(peers = st.peers.map { it.copy(speaking = it.id in speakingNow) }) }
        }

        val ping = s.pingMs?.toDouble()
        val r = rtt ?: ping
        val l = loss ?: 0.0
        val q = if (!s.online || failedIce) 0 else if (r == null || (r < 250 && l < 2)) 3 else if (r < 500 && l < 6) 2 else 1
        if (q != s.netQ) _state.update { it.copy(netQ = q) }
        if (statTick % 4 == 0) send(JSONObject().put("type", "net").put("q", q).put("rtt", r?.toInt() ?: JSONObject.NULL).put("loss", Math.round(l * 10) / 10.0))
    }
}

// ── helpers ────────────────────────────────────────────────────────────────

private fun JSONObject?.toMedia() = Media(
    mic = this?.optBoolean("mic") == true, cam = this?.optBoolean("cam") == true,
    screen = this?.optBoolean("screen") == true, screenAudio = this?.optBoolean("screenAudio") == true
)

private fun JSONArray?.strings(): List<String> = if (this == null) emptyList() else (0 until length()).mapNotNull { optString(it).takeIf { s -> s.isNotEmpty() } }
private fun JSONArray.objects(): List<JSONObject> = (0 until length()).mapNotNull { optJSONObject(it) }

private fun sdpJson(d: SessionDescription) = JSONObject().put("type", d.type.canonicalForm()).put("sdp", d.description)
private fun sdpOf(o: JSONObject) = SessionDescription(SessionDescription.Type.fromCanonicalForm(o.optString("type")), o.optString("sdp"))

/** Opus stereo, like the web client. */
private fun stereo(d: SessionDescription): SessionDescription {
    val pt = Regex("a=rtpmap:(\\d+) opus/48000/2", RegexOption.IGNORE_CASE).find(d.description)?.groupValues?.get(1) ?: return d
    val out = Regex("(a=fmtp:$pt [^\\r\\n]*)").replace(d.description) { m ->
        if (m.value.contains("stereo=1")) m.value else m.value + ";stereo=1;sprop-stereo=1"
    }
    return SessionDescription(d.type, out)
}

private suspend fun isRelay(pc: PeerConnection): Boolean {
    val report = pc.getStatsAwait() ?: return false
    var sel: String? = null
    for (st in report.statsMap.values) if (st.type == "transport") (st.members["selectedCandidatePairId"] as? String)?.let { sel = it }
    val pair = report.statsMap[sel] ?: return false
    val local = report.statsMap[pair.members["localCandidateId"] as? String]
    val remote = report.statsMap[pair.members["remoteCandidateId"] as? String]
    return local?.members?.get("candidateType") == "relay" || remote?.members?.get("candidateType") == "relay"
}

private suspend fun PeerConnection.getStatsAwait(): RTCStatsReport? = suspendCoroutine { k ->
    getStats { k.resume(it) }
}

private open class ObserverAdapter : PeerConnection.Observer {
    override fun onSignalingChange(p0: PeerConnection.SignalingState) {}
    override fun onIceConnectionChange(p0: PeerConnection.IceConnectionState) {}
    override fun onIceConnectionReceivingChange(p0: Boolean) {}
    override fun onIceGatheringChange(p0: PeerConnection.IceGatheringState) {}
    override fun onIceCandidate(p0: IceCandidate) {}
    override fun onIceCandidatesRemoved(p0: Array<out IceCandidate>) {}
    override fun onAddStream(p0: MediaStream) {}
    override fun onRemoveStream(p0: MediaStream) {}
    override fun onDataChannel(p0: DataChannel) {}
    override fun onRenegotiationNeeded() {}
    override fun onAddTrack(p0: RtpReceiver, p1: Array<out MediaStream>) {}
}

private class SdpAwait(private val onOk: (SessionDescription?) -> Unit, private val onErr: (String) -> Unit) : SdpObserver {
    override fun onCreateSuccess(d: SessionDescription) = onOk(d)
    override fun onSetSuccess() = onOk(null)
    override fun onCreateFailure(e: String?) = onErr(e ?: "create failed")
    override fun onSetFailure(e: String?) = onErr(e ?: "set failed")
}

private suspend fun PeerConnection.createOfferAwait(c: MediaConstraints): SessionDescription = suspendCoroutine { k ->
    createOffer(SdpAwait({ k.resume(it!!) }, { k.resumeWithException(Exception(it)) }), c)
}
private suspend fun PeerConnection.createAnswerAwait(c: MediaConstraints): SessionDescription = suspendCoroutine { k ->
    createAnswer(SdpAwait({ k.resume(it!!) }, { k.resumeWithException(Exception(it)) }), c)
}
private suspend fun PeerConnection.setLocalAwait(d: SessionDescription) = suspendCoroutine<Unit> { k ->
    setLocalDescription(SdpAwait({ k.resume(Unit) }, { k.resumeWithException(Exception(it)) }), d)
}
private suspend fun PeerConnection.setRemoteAwait(d: SessionDescription) = suspendCoroutine<Unit> { k ->
    setRemoteDescription(SdpAwait({ k.resume(Unit) }, { k.resumeWithException(Exception(it)) }), d)
}

private val DONE_STATES = setOf("declined", "missed", "cancelled")
