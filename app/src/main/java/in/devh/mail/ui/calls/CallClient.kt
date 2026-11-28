package `in`.devh.mail.ui.calls

import android.content.Context
import android.media.AudioManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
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

private const val STUN = "stun:stun.cloudflare.com:3478"
private val TRACKS = listOf("mic", "cam", "screen", "screenaudio")

data class Media(val mic: Boolean = false, val cam: Boolean = false, val screen: Boolean = false, val screenAudio: Boolean = false)

data class Peer(
    val id: String,
    val seq: Int,
    val name: String,
    val host: Boolean,
    val media: Media,
    val hand: Boolean,
    val camTrack: VideoTrack? = null,
    val screenTrack: VideoTrack? = null,
    val link: String = "connecting"
)

data class ChatMsg(val id: String, val from: String, val name: String, val text: String, val mine: Boolean)

enum class Phase { Connecting, In, Left, Kicked, Replaced, Ended, Error }

data class CallUiState(
    val phase: Phase = Phase.Connecting,
    val error: String = "",
    val title: String = "",
    val selfId: String = "",
    val selfSeq: Int = 0,
    val selfName: String = "",
    val isHost: Boolean = false,
    val mode: String = "p2p",
    val peers: List<Peer> = emptyList(),
    val local: Media = Media(),
    val localCam: VideoTrack? = null,
    val hand: Boolean = false,
    val chat: List<ChatMsg> = emptyList(),
    val unread: Int = 0,
    val notice: String = "",
    val online: Boolean = false,
    val speaker: Boolean = true,
    val frontCamera: Boolean = true,
    val startedAt: Long = System.currentTimeMillis(),
    val recordingBy: String? = null,
)

/**
 * Native client for the calls.devh.in hub: a WebSocket for signaling and WebRTC for media.
 * Small rooms use direct peer-to-peer links; the server switches big rooms to its SFU,
 * which this client drives through the hub's `sfu` request/response messages.
 */
class CallClient(private val appContext: Context, private val code: String) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _state = MutableStateFlow(CallUiState())
    val state: StateFlow<CallUiState> = _state

    val egl: EglBase = EglBase.create()
    private val clientId = UUID.randomUUID().toString()
    private var ws: WebSocket? = null
    private var factory: PeerConnectionFactory? = null
    private var audioSource: AudioSource? = null
    private var audioTrack: AudioTrack? = null
    private var videoSource: VideoSource? = null
    private var videoTrack: VideoTrack? = null
    private var capturer: CameraVideoCapturer? = null
    private var textureHelper: SurfaceTextureHelper? = null

    private var stun: List<String> = emptyList()
    private val direct = ConcurrentHashMap<String, DirectLink>()
    private var sfuLink: SfuLink? = null
    private val sfuInfo = ConcurrentHashMap<String, Pair<String, List<String>>>()
    private val pending = ConcurrentHashMap<Int, CompletableDeferred<JSONObject>>()
    private var reqId = 0
    private var turnWait: CompletableDeferred<List<PeerConnection.IceServer>>? = null
    private var retry = 1000L
    private var closed = false
    private var beat: Job? = null
    private var noticeJob: Job? = null
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val s get() = _state.value

    // ── lifecycle ──────────────────────────────────────────────────────────

    fun start(micOn: Boolean, camOn: Boolean) {
        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(appContext).createInitializationOptions()
        )
        factory = PeerConnectionFactory.builder()
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(egl.eglBaseContext, true, true))
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(egl.eglBaseContext))
            .createPeerConnectionFactory()
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        audioManager.isSpeakerphoneOn = true
        audioSource = factory!!.createAudioSource(MediaConstraints())
        audioTrack = factory!!.createAudioTrack("mic", audioSource).also { it.setEnabled(micOn) }
        _state.update { it.copy(local = it.local.copy(mic = micOn), startedAt = System.currentTimeMillis()) }
        if (camOn) setCamera(true)
        connect()
        beat = scope.launch {
            while (true) {
                delay(5000)
                send(JSONObject().put("type", "ping").put("t", System.nanoTime() / 1_000_000.0))
            }
        }
    }

    fun leave() {
        send(JSONObject().put("type", "leave"))
        end(Phase.Left)
    }

    private fun end(phase: Phase, error: String = "") {
        if (closed) return
        closed = true
        beat?.cancel()
        _state.update { it.copy(phase = phase, error = error) }
        teardownLinks()
        ws?.close(1000, null)
        ws = null
        runCatching { capturer?.stopCapture() }
        capturer?.dispose(); capturer = null
        videoTrack?.dispose(); videoSource?.dispose()
        audioTrack?.dispose(); audioSource?.dispose()
        textureHelper?.dispose()
        factory?.dispose()
        egl.release()
        audioManager.mode = AudioManager.MODE_NORMAL
        audioManager.isSpeakerphoneOn = false
        scope.launch { delay(200); scope.coroutineContext[Job]?.cancel() }
    }

    fun release() { if (!closed) leave() }

    // ── websocket ──────────────────────────────────────────────────────────

    private fun connect() {
        if (closed) return
        val url = "wss://calls.devh.in/ws/${java.net.URLEncoder.encode(code, "UTF-8")}?as=user&client=$clientId"
        val req = Request.Builder().url(url).header("Origin", CALLS_BASE).apply {
            if (CallsApi.sub.isNotEmpty()) header("X-Devh-Sub", CallsApi.sub)
        }.build()
        ws = CallsApi.http.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                retry = 1000
                _state.update { it.copy(online = true) }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                scope.launch { runCatching { onHub(JSONObject(text)) } }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (response?.code == 401 || response?.code == 403 || response?.code == 404) {
                    end(Phase.Error, "You can't join this call. Sign in again or ask the host to add you.")
                } else lost(webSocket)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) = lost(webSocket)
        })
    }

    private fun lost(socket: WebSocket) {
        if (ws !== socket || closed) return
        ws = null
        _state.update { it.copy(online = false) }
        pending.values.forEach { it.completeExceptionally(Exception("disconnected")) }
        pending.clear()
        val wait = retry
        retry = (retry * 2).coerceAtMost(15_000)
        scope.launch { delay(wait); connect() }
    }

    private fun send(o: JSONObject) { ws?.send(o.toString()) }
    private fun signal(to: String, data: JSONObject) = send(JSONObject().put("type", "signal").put("to", to).put("data", data))

    private suspend fun sfuRequest(body: JSONObject): JSONObject {
        val id = ++reqId
        val d = CompletableDeferred<JSONObject>()
        pending[id] = d
        send(body.put("type", "sfu").put("id", id))
        return withTimeoutOrNull(20_000) { d.await() }.also { pending.remove(id) } ?: error("sfu timeout")
    }

    private suspend fun turnServers(): List<PeerConnection.IceServer> {
        val existing = turnWait
        if (existing != null) return existing.await()
        val d = CompletableDeferred<List<PeerConnection.IceServer>>()
        turnWait = d
        send(JSONObject().put("type", "turn"))
        scope.launch { delay(8000); d.complete(emptyList()) }
        return d.await()
    }

    private fun iceServers(extra: List<PeerConnection.IceServer> = emptyList()): List<PeerConnection.IceServer> =
        listOf(PeerConnection.IceServer.builder(stun.filter { it.isNotBlank() } + STUN).createIceServer()) + extra

    // ── hub messages ───────────────────────────────────────────────────────

    private fun parsePeer(o: JSONObject): Peer {
        o.optJSONObject("sfu")?.let { sfuInfo[o.getString("id")] = it.optString("session") to it.strings("tracks") }
        return Peer(
            id = o.getString("id"),
            seq = o.optInt("seq"),
            name = o.optString("name").ifBlank { "Guest" },
            host = o.optBoolean("host"),
            media = o.optJSONObject("media").toMedia(),
            hand = o.optBoolean("hand")
        )
    }

    private suspend fun onHub(m: JSONObject) {
        when (m.optString("type")) {
            "welcome" -> {
                stun = m.optJSONArray("stun").strings()
                val resumed = m.optBoolean("resumed") && m.optString("self") == s.selfId && s.phase == Phase.In
                val peers = (m.optJSONArray("peers")?.objects() ?: emptyList()).map { parsePeer(it) }
                val you = m.optJSONObject("you")
                val chatList = (m.optJSONArray("chat")?.objects() ?: emptyList()).map { chatOf(it, m.optString("self")) }
                if (!resumed) { teardownLinks(); sfuInfo.clear() }
                val old = s.peers.associateBy { it.id }
                _state.update {
                    it.copy(
                        phase = Phase.In, title = m.optString("title"), selfId = m.optString("self"),
                        selfSeq = m.optInt("seq"), selfName = you?.optString("name").orEmpty(),
                        isHost = you?.optBoolean("host") == true, mode = m.optString("mode", "p2p"),
                        peers = peers.map { p -> old[p.id]?.copy(name = p.name, host = p.host, media = p.media, hand = p.hand) ?: p },
                        chat = if (resumed) it.chat else chatList,
                        recordingBy = m.optString("recording").ifBlank { null },
                        online = true
                    )
                }
                sendMedia()
                if (s.hand) send(JSONObject().put("type", "hand").put("up", true))
                buildLinks()
            }
            "peer-joined" -> {
                val p = parsePeer(m.getJSONObject("peer"))
                _state.update { st -> st.copy(peers = st.peers.filter { it.id != p.id } + p) }
                notice("${p.name} joined")
            }
            "peer-left" -> {
                val id = m.optString("peer")
                val name = s.peers.firstOrNull { it.id == id }?.name
                direct.remove(id)?.close()
                sfuInfo.remove(id)
                _state.update { st -> st.copy(peers = st.peers.filter { it.id != id }) }
                name?.let { notice("$it left") }
            }
            "signal" -> if (s.mode == "p2p") {
                val from = m.optString("from")
                val data = m.optJSONObject("data") ?: return
                var link = direct[from]
                val peer = s.peers.firstOrNull { it.id == from }
                if (link == null && peer != null && peer.seq > s.selfSeq && data.optJSONObject("sdp")?.optString("type") == "offer") {
                    link = DirectLink(from, false).also { direct[from] = it }
                }
                link?.onSignal(data)
            }
            "mode" -> { teardownLinks(); sfuInfo.clear(); _state.update { it.copy(mode = m.optString("mode")) }; buildLinks() }
            "sfu-tracks" -> {
                sfuInfo[m.optString("peer")] = m.optString("session") to m.optJSONArray("tracks").strings()
                sfuLink?.pull(m.optString("peer"))
            }
            "sfu" -> pending.remove(m.optInt("id"))?.let {
                if (m.optBoolean("ok")) it.complete(m.optJSONObject("res") ?: JSONObject())
                else it.completeExceptionally(Exception(m.optString("error", "sfu error")))
            }
            "turn" -> {
                val list = (m.optJSONArray("ice")?.objects() ?: emptyList()).mapNotNull { o ->
                    val urls = o.opt("urls")
                    val u = if (urls is JSONArray) urls.strings() else listOf(urls?.toString().orEmpty())
                    if (u.isEmpty()) null else
                        PeerConnection.IceServer.builder(u).setUsername(o.optString("username")).setPassword(o.optString("credential")).createIceServer()
                }
                turnWait?.complete(list)
            }
            "media" -> {
                val id = m.optString("peer")
                _state.update { st -> st.copy(peers = st.peers.map { if (it.id == id) it.copy(media = m.optJSONObject("media").toMedia()) else it }) }
                if (sfuInfo.containsKey(id)) sfuLink?.pull(id)
            }
            "hand" -> {
                val id = m.optString("peer")
                val up = m.optBoolean("up")
                if (id == s.selfId) { if (!up && s.hand) { _state.update { it.copy(hand = false) }; notice("Your hand was lowered") } }
                else _state.update { st -> st.copy(peers = st.peers.map { if (it.id == id) it.copy(hand = up) else it }) }
            }
            "chat" -> {
                val c = chatOf(m, s.selfId)
                _state.update { it.copy(chat = (it.chat + c).takeLast(300), unread = if (c.mine) it.unread else it.unread + 1) }
            }
            "peer-update" -> {
                val id = m.optString("peer")
                if (id == s.selfId) {
                    _state.update { it.copy(isHost = m.optBoolean("host")) }
                    notice(if (m.optBoolean("host")) "You're now a host" else "You're no longer a host")
                } else _state.update { st -> st.copy(peers = st.peers.map { if (it.id == id) it.copy(host = m.optBoolean("host")) else it }) }
            }
            "mute-request" -> { if (s.local.mic) setMic(false); notice("${m.optString("by", "A host")} muted you") }
            "recording" -> {
                _state.update { it.copy(recordingBy = if (m.optBoolean("on")) m.optString("by") else null) }
                notice(if (m.optBoolean("on")) "${m.optString("by")} started recording" else "Recording stopped")
            }
            "kicked" -> end(Phase.Kicked)
            "replaced" -> end(Phase.Replaced)
            "error" -> if (m.optString("error") == "full") end(Phase.Error, "This call is full") else
                notice(when (m.optString("error")) {
                    "not_host" -> "Only hosts can do that"
                    "not_allowed" -> "Guests can't do that"
                    else -> "Something went wrong"
                })
        }
    }

    private fun chatOf(o: JSONObject, self: String): ChatMsg {
        val from = o.optString("from")
        val name = o.optString("name").ifBlank { _state.value.peers.firstOrNull { it.id == from }?.name ?: "" }
        return ChatMsg(o.optString("id", UUID.randomUUID().toString()), from, name, o.optString("text"), from == self)
    }

    private fun notice(text: String) {
        _state.update { it.copy(notice = text) }
        noticeJob?.cancel()
        noticeJob = scope.launch { delay(3500); _state.update { it.copy(notice = "") } }
    }

    // ── local controls ─────────────────────────────────────────────────────

    private fun sendMedia() = send(
        JSONObject().put("type", "media").put("mic", s.local.mic).put("cam", s.local.cam)
            .put("screen", false).put("screenAudio", false).put("hand", s.hand)
    )

    fun setMic(on: Boolean) {
        audioTrack?.setEnabled(on)
        _state.update { it.copy(local = it.local.copy(mic = on)) }
        sendMedia()
    }

    fun toggleMic() = setMic(!s.local.mic)

    fun toggleCam() = setCamera(!s.local.cam)

    private fun setCamera(on: Boolean) {
        val f = factory ?: return
        if (on) {
            if (videoTrack == null) {
                val enumerator = Camera2Enumerator(appContext)
                val name = enumerator.deviceNames.firstOrNull { enumerator.isFrontFacing(it) == s.frontCamera }
                    ?: enumerator.deviceNames.firstOrNull()
                if (name == null) { notice("No camera found"); return }
                textureHelper = SurfaceTextureHelper.create("cam", egl.eglBaseContext)
                videoSource = f.createVideoSource(false)
                capturer = enumerator.createCapturer(name, null) as CameraVideoCapturer
                capturer!!.initialize(textureHelper, appContext, videoSource!!.capturerObserver)
                videoTrack = f.createVideoTrack("cam", videoSource)
            }
            runCatching { capturer?.startCapture(1280, 720, 30) }
            videoTrack?.setEnabled(true)
        } else {
            runCatching { capturer?.stopCapture() }
            videoTrack?.setEnabled(false)
        }
        _state.update { it.copy(local = it.local.copy(cam = on), localCam = videoTrack) }
        sendMedia()
        direct.values.forEach { it.syncSenders() }
        sfuLink?.syncSenders()
    }

    fun flipCamera() {
        capturer?.switchCamera(object : CameraVideoCapturer.CameraSwitchHandler {
            override fun onCameraSwitchDone(isFront: Boolean) { _state.update { it.copy(frontCamera = isFront) } }
            override fun onCameraSwitchError(error: String?) { notice("Couldn't switch camera") }
        })
    }

    fun toggleSpeaker() {
        val on = !s.speaker
        audioManager.isSpeakerphoneOn = on
        _state.update { it.copy(speaker = on) }
    }

    fun toggleHand() {
        val up = !s.hand
        _state.update { it.copy(hand = up) }
        send(JSONObject().put("type", "hand").put("up", up))
    }

    fun sendChat(text: String) { text.trim().takeIf { it.isNotEmpty() }?.let { send(JSONObject().put("type", "chat").put("text", it)) } }
    fun readChat() = _state.update { it.copy(unread = 0) }
    fun react(emoji: String) = send(JSONObject().put("type", "react").put("emoji", emoji))
    fun muteOther(id: String) = send(JSONObject().put("type", "mute").put("peer", id))
    fun kick(id: String) = send(JSONObject().put("type", "kick").put("peer", id))

    // ── links ──────────────────────────────────────────────────────────────

    private fun buildLinks() {
        if (s.mode == "sfu") {
            if (sfuLink == null) sfuLink = SfuLink().also { l -> scope.launch { l.start() } }
        } else {
            for (p in s.peers) if (p.seq < s.selfSeq && !direct.containsKey(p.id)) direct[p.id] = DirectLink(p.id, true)
        }
    }

    private fun teardownLinks() {
        direct.values.forEach { it.close() }
        direct.clear()
        sfuLink?.close()
        sfuLink = null
        _state.update { st -> st.copy(peers = st.peers.map { it.copy(camTrack = null, screenTrack = null, link = "connecting") }) }
    }

    private fun setRemote(peerId: String, cam: VideoTrack?, screen: VideoTrack?, link: String) {
        _state.update { st ->
            st.copy(peers = st.peers.map {
                if (it.id == peerId) it.copy(camTrack = cam ?: it.camTrack, screenTrack = screen ?: it.screenTrack, link = link) else it
            })
        }
    }

    private fun newPc(servers: List<PeerConnection.IceServer>, maxBundle: Boolean, obs: PeerConnection.Observer): PeerConnection {
        val cfg = PeerConnection.RTCConfiguration(servers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            if (maxBundle) bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
        }
        return factory!!.createPeerConnection(cfg, obs)!!
    }

    private fun tracksFor(name: String): MediaStreamTrack? = when (name) {
        "mic" -> audioTrack
        "cam" -> videoTrack?.takeIf { s.local.cam }
        else -> null
    }

    /** Direct peer-to-peer link: 4 sendrecv transceivers (mic, cam, screen, screen audio). */
    private inner class DirectLink(val peer: String, val offerer: Boolean) {
        private var pc: PeerConnection
        private var tx: List<RtpTransceiver> = emptyList()
        private val queued = mutableListOf<IceCandidate>()
        private var turned = false
        private var dead = false
        private val lock = Mutex()
        private var timer: Job? = null

        init {
            pc = newPc(iceServers(), false, object : ObserverAdapter() {
                override fun onIceCandidate(c: IceCandidate) {
                    signal(peer, JSONObject().put("candidate", JSONObject()
                        .put("candidate", c.sdp).put("sdpMid", c.sdpMid).put("sdpMLineIndex", c.sdpMLineIndex)))
                }
                override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) = onIce(state)
            })
            timer = scope.launch { delay(9000); if (!live()) escalate() }
            if (offerer) {
                val init = { RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.SEND_RECV) }
                tx = listOf(
                    pc.addTransceiver(MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO, init()),
                    pc.addTransceiver(MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO, init()),
                    pc.addTransceiver(MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO, init()),
                    pc.addTransceiver(MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO, init()),
                )
                bind()
                scope.launch { offer(false) }
            }
        }

        fun live() = pc.iceConnectionState().let { it == PeerConnection.IceConnectionState.CONNECTED || it == PeerConnection.IceConnectionState.COMPLETED }

        private fun bind() {
            val cam = tx.getOrNull(1)?.receiver?.track() as? VideoTrack
            val screen = tx.getOrNull(2)?.receiver?.track() as? VideoTrack
            setRemote(peer, cam, screen, if (live()) "direct" else "connecting")
            syncSenders()
        }

        fun syncSenders() {
            if (dead || tx.size < 4) return
            runCatching {
                tx[0].sender.setTrack(tracksFor("mic"), false)
                tx[1].sender.setTrack(tracksFor("cam"), false)
            }
        }

        private suspend fun offer(restart: Boolean) = lock.withLock {
            if (dead) return@withLock
            val c = MediaConstraints()
            if (restart) c.mandatory.add(MediaConstraints.KeyValuePair("IceRestart", "true"))
            val sdp = pc.createOfferAwait(c)
            pc.setLocalAwait(sdp)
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
                            tx = t.take(4)
                            bind()
                        }
                    }
                    drain()
                    val ans = pc.createAnswerAwait(MediaConstraints())
                    pc.setLocalAwait(ans)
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
            val t = turnServers()
            if (t.isNotEmpty()) pc.setConfiguration(PeerConnection.RTCConfiguration(iceServers(t)).apply {
                sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            })
        }

        private suspend fun escalate() {
            if (dead) return
            useTurn()
            if (offerer) offer(true) else signal(peer, JSONObject().put("restart", true))
        }

        private fun onIce(state: PeerConnection.IceConnectionState) {
            if (dead) return
            when (state) {
                PeerConnection.IceConnectionState.CONNECTED, PeerConnection.IceConnectionState.COMPLETED -> {
                    timer?.cancel()
                    syncSenders()
                    setRemote(peer, null, null, "direct")
                }
                PeerConnection.IceConnectionState.FAILED -> { setRemote(peer, null, null, "connecting"); scope.launch { escalate() } }
                PeerConnection.IceConnectionState.DISCONNECTED -> {
                    timer?.cancel()
                    timer = scope.launch { delay(5000); if (!live()) escalate() }
                }
                else -> {}
            }
        }

        fun close() {
            dead = true
            timer?.cancel()
            runCatching { pc.close() }
        }
    }

    /** Media through the server's SFU: one send connection plus pulled remote tracks. */
    private inner class SfuLink {
        private var pc: PeerConnection? = null
        private val q = Mutex()
        private var ready = false
        private var dead = false
        private var turned = false
        private var announced = false
        private var sendTx: Map<String, RtpTransceiver> = emptyMap()
        private val pulled = ConcurrentHashMap<String, Triple<String, MutableList<String>, MutableList<String>>>()

        suspend fun start() = q.withLock {
            if (dead) return@withLock
            ready = false; announced = false; pulled.clear()
            val servers = if (turned) iceServers(turnServers()) else iceServers()
            val p = newPc(servers, true, object : ObserverAdapter() {
                override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) {
                    if (dead) return
                    when (state) {
                        PeerConnection.IceConnectionState.CONNECTED, PeerConnection.IceConnectionState.COMPLETED -> {
                            syncSenders()
                            if (!announced) {
                                announced = true
                                scope.launch {
                                    runCatching { sfuRequest(JSONObject().put("op", "announce").put("tracks", JSONArray(TRACKS))) }
                                }
                            }
                        }
                        PeerConnection.IceConnectionState.FAILED -> scope.launch { recover() }
                        else -> {}
                    }
                }
            })
            pc = p
            val init = { RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.SEND_ONLY) }
            sendTx = mapOf(
                "mic" to (audioTrack?.let { p.addTransceiver(it, init()) } ?: p.addTransceiver(MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO, init())),
                "cam" to p.addTransceiver(MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO, init()),
                "screen" to p.addTransceiver(MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO, init()),
                "screenaudio" to p.addTransceiver(MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO, init()),
            )
            val offer = p.createOfferAwait(MediaConstraints())
            p.setLocalAwait(offer)
            val tracks = JSONArray(TRACKS.map { JSONObject().put("mid", sendTx[it]!!.mid).put("name", it) })
            val res = sfuRequest(JSONObject().put("op", "push").put("sdp", p.localDescription.description).put("tracks", tracks))
            p.setRemoteAwait(sdpOf(res.getJSONObject("sessionDescription")))
            ready = true
            syncSenders()
            s.peers.forEach { if (sfuInfo.containsKey(it.id)) scope.launch { pull(it.id) } }
        }

        private suspend fun recover() {
            if (dead) return
            if (!turned) turned = true
            notice("Reconnecting media")
            delay(1500)
            q.withLock { runCatching { pc?.close() }; runCatching { sfuRequest(JSONObject().put("op", "reset")) } }
            start()
        }

        fun syncSenders() {
            if (dead || sendTx.isEmpty()) return
            runCatching { sendTx["mic"]?.sender?.setTrack(tracksFor("mic"), false) }
            runCatching { sendTx["cam"]?.sender?.setTrack(tracksFor("cam"), false) }
        }

        fun pull(peerId: String) { scope.launch { runCatching { doPull(peerId) }.onFailure { delay(1500); runCatching { doPull(peerId) } } } }

        private suspend fun doPull(peerId: String) = q.withLock {
            val p = pc ?: return@withLock
            if (!ready || dead) return@withLock
            val (session, tracks) = sfuInfo[peerId] ?: return@withLock
            if (tracks.isEmpty()) return@withLock
            var prior = pulled[peerId]
            if (prior != null && prior.first != session) { pulled.remove(peerId); prior = null }
            val media = s.peers.firstOrNull { it.id == peerId }?.media ?: return@withLock
            val flags = mapOf("mic" to media.mic, "cam" to media.cam, "screen" to media.screen, "screenaudio" to media.screenAudio)
            val want = tracks.filter { flags[it] == true && prior?.third?.contains(it) != true }
            if (want.isEmpty()) return@withLock
            val res = sfuRequest(JSONObject().put("op", "pull").put("peer", peerId).put("tracks", JSONArray(want)))
            if (res.optBoolean("requiresImmediateRenegotiation") && res.has("sessionDescription")) {
                p.setRemoteAwait(sdpOf(res.getJSONObject("sessionDescription")))
                val ans = p.createAnswerAwait(MediaConstraints())
                p.setLocalAwait(ans)
                sfuRequest(JSONObject().put("op", "renegotiate").put("sdp", p.localDescription.description))
            }
            val mids = prior?.second ?: mutableListOf()
            val names = prior?.third ?: mutableListOf()
            var cam: VideoTrack? = null
            var screen: VideoTrack? = null
            for (t in res.optJSONArray("tracks")?.objects() ?: emptyList()) {
                val mid = t.optString("mid")
                if (mid.isEmpty() || t.has("errorCode")) continue
                val trx = p.transceivers.firstOrNull { it.mid == mid } ?: continue
                mids.add(mid)
                val name = t.optString("trackName").substringAfterLast('-')
                names.add(name)
                val tr = trx.receiver.track()
                if (name == "cam") cam = tr as? VideoTrack
                if (name == "screen") screen = tr as? VideoTrack
            }
            pulled[peerId] = Triple(session, mids, names)
            setRemote(peerId, cam, screen, "sfu")
        }

        fun close() { dead = true; runCatching { pc?.close() } }
    }
}

// ── helpers ────────────────────────────────────────────────────────────────

private fun JSONObject?.toMedia() = Media(
    mic = this?.optBoolean("mic") == true, cam = this?.optBoolean("cam") == true,
    screen = this?.optBoolean("screen") == true, screenAudio = this?.optBoolean("screenAudio") == true
)

private fun JSONArray?.strings(): List<String> = if (this == null) emptyList() else (0 until length()).mapNotNull { optString(it).takeIf { s -> s.isNotEmpty() } }
private fun JSONObject.strings(key: String): List<String> = optJSONArray(key).strings()
private fun JSONArray.objects(): List<JSONObject> = (0 until length()).mapNotNull { optJSONObject(it) }

private fun sdpJson(d: SessionDescription) = JSONObject().put("type", d.type.canonicalForm()).put("sdp", d.description)
private fun sdpOf(o: JSONObject) = SessionDescription(SessionDescription.Type.fromCanonicalForm(o.optString("type")), o.optString("sdp"))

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
