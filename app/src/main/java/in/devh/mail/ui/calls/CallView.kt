package `in`.devh.mail.ui.calls

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import org.webrtc.EglBase
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack

@Composable
private fun VideoSurface(track: VideoTrack?, egl: EglBase, mirror: Boolean, modifier: Modifier = Modifier, fit: Boolean = false) {
    val renderer = remember { mutableStateOf<SurfaceViewRenderer?>(null) }
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            SurfaceViewRenderer(ctx).apply {
                init(egl.eglBaseContext, null)
                setScalingType(if (fit) RendererCommon.ScalingType.SCALE_ASPECT_FIT else RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                setEnableHardwareScaler(true)
                setMirror(mirror)
                renderer.value = this
            }
        },
        update = { it.setMirror(mirror) }
    )
    val r = renderer.value
    DisposableEffect(track, r) {
        if (track != null && r != null) runCatching { track.addSink(r) }
        onDispose { if (track != null && r != null) runCatching { track.removeSink(r) } }
    }
    DisposableEffect(r) { onDispose { runCatching { r?.release() } } }
}

private data class Tile(
    val id: String, val name: String, val track: VideoTrack?, val camOn: Boolean,
    val micOn: Boolean, val hand: Boolean, val self: Boolean, val screen: Boolean = false, val host: Boolean = false
)

private fun tilesOf(st: CallUiState): List<Tile> {
    val out = mutableListOf<Tile>()
    st.peers.forEach { p ->
        if (p.media.screen && p.screenTrack != null) out += Tile(p.id + ":screen", "${p.name}'s screen", p.screenTrack, true, true, false, false, true)
    }
    out += Tile(st.selfId.ifEmpty { "self" }, "You", st.localCam, st.local.cam, st.local.mic, st.hand, true, host = st.isHost)
    st.peers.sortedBy { it.seq }.forEach { p ->
        out += Tile(p.id, p.name, p.camTrack, p.media.cam && p.camTrack != null, p.media.mic, p.hand, false, host = p.host)
    }
    return out
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallView(client: CallClient, onClose: () -> Unit) {
    val st by client.state.collectAsState()
    var showChat by remember { mutableStateOf(false) }
    var showPeople by remember { mutableStateOf(false) }
    var elapsed by remember { mutableStateOf("0:00") }
    LaunchedEffect(st.startedAt) {
        while (true) {
            val sec = ((System.currentTimeMillis() - st.startedAt) / 1000).coerceAtLeast(0)
            elapsed = if (sec >= 3600) "%d:%02d:%02d".format(sec / 3600, sec % 3600 / 60, sec % 60) else "%d:%02d".format(sec / 60, sec % 60)
            delay(1000)
        }
    }

    if (st.phase != Phase.In && st.phase != Phase.Connecting) {
        Box(Modifier.fillMaxSize().background(Color(0xFF0B0F0F)), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                Icon(Icons.Rounded.CallEnd, null, tint = Color.White, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(16.dp))
                Text(
                    when (st.phase) {
                        Phase.Left -> "You left the call"
                        Phase.Kicked -> "You were removed from the call"
                        Phase.Replaced -> "You joined from another device"
                        Phase.Ended -> "The call ended"
                        else -> st.error.ifBlank { "Something went wrong" }
                    },
                    color = Color.White, style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(20.dp))
                Button(onClick = onClose) { Text("Back to rooms") }
            }
        }
        return
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF0B0F0F))) {
        val tiles = tilesOf(st)
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(st.title.ifBlank { "Call" }, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        when {
                            st.phase == Phase.Connecting -> "Connecting…"
                            !st.online -> "Reconnecting…"
                            else -> "$elapsed · ${st.peers.size + 1} in call"
                        },
                        color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall
                    )
                }
                if (st.recordingBy != null) {
                    Icon(Icons.Rounded.FiberManualRecord, "Recording", tint = Color(0xFFFF5252), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
                IconButton(onClick = { showPeople = true }) { Icon(Icons.Rounded.Group, "People", tint = Color.White) }
            }

            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp)) {
                TileGrid(tiles, client)
                if (st.notice.isNotEmpty()) {
                    Surface(
                        shape = CircleShape, color = Color.Black.copy(alpha = 0.7f),
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp)
                    ) { Text(st.notice, color = Color.White, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
                }
            }

            ControlBar(st, client, onChat = { showChat = true; client.readChat() }, onLeave = { client.leave() })
        }
    }

    if (showChat) ChatSheet(st, client) { showChat = false }
    if (showPeople) PeopleSheet(st, client) { showPeople = false }
}

@Composable
private fun TileGrid(tiles: List<Tile>, client: CallClient) {
    val n = tiles.size
    val cols = when { n <= 1 -> 1; n <= 4 -> 2; else -> 3 }
    val rows = (n + cols - 1) / cols
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (r in 0 until rows) {
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (c in 0 until cols) {
                    val t = tiles.getOrNull(r * cols + c)
                    if (t == null) Spacer(Modifier.weight(1f)) else TileView(t, client, Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

@Composable
private fun TileView(t: Tile, client: CallClient, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(20.dp)).background(Color(0xFF1B2222))) {
        if (t.camOn && t.track != null) {
            VideoSurface(t.track, client.egl, mirror = t.self, modifier = Modifier.fillMaxSize(), fit = t.screen)
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                `in`.devh.mail.ui.components.AvatarCircle(
                    photoUrl = null, displayName = t.name, size = 72.dp,
                    textStyle = MaterialTheme.typography.headlineSmall
                )
            }
        }
        Row(
            Modifier.align(Alignment.BottomStart).padding(8.dp)
                .clip(CircleShape).background(Color.Black.copy(alpha = 0.55f))
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!t.micOn && !t.screen) { Icon(Icons.Rounded.MicOff, null, tint = Color(0xFFFF8A80), modifier = Modifier.size(14.dp)); Spacer(Modifier.width(4.dp)) }
            Text(t.name, color = Color.White, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (t.host) { Spacer(Modifier.width(4.dp)); Icon(Icons.Rounded.Shield, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(12.dp)) }
        }
        if (t.hand) {
            Surface(shape = CircleShape, color = Color(0xFFFFC107), modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                Icon(Icons.Rounded.PanTool, "Hand raised", tint = Color.Black, modifier = Modifier.padding(6.dp).size(16.dp))
            }
        }
    }
}

@Composable
private fun CtlButton(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, active: Boolean = true, danger: Boolean = false, badge: Int = 0, onClick: () -> Unit) {
    val bg = when {
        danger -> Color(0xFFE53935)
        active -> Color.White.copy(alpha = 0.14f)
        else -> Color.White
    }
    val fg = if (!danger && !active) Color.Black else Color.White
    BadgedBox(badge = { if (badge > 0) Badge { Text(if (badge > 9) "9+" else "$badge") } }) {
        FilledIconButton(
            onClick = onClick,
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = bg, contentColor = fg),
            modifier = Modifier.size(52.dp)
        ) { Icon(icon, desc) }
    }
}

@Composable
private fun ControlBar(st: CallUiState, client: CallClient, onChat: () -> Unit, onLeave: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically
    ) {
        CtlButton(if (st.local.mic) Icons.Rounded.Mic else Icons.Rounded.MicOff, "Microphone", st.local.mic) { client.toggleMic() }
        CtlButton(if (st.local.cam) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff, "Camera", st.local.cam) { client.toggleCam() }
        if (st.local.cam) CtlButton(Icons.Rounded.FlipCameraAndroid, "Flip camera") { client.flipCamera() }
        CtlButton(if (st.speaker) Icons.AutoMirrored.Rounded.VolumeUp else Icons.Rounded.Phone, "Speaker", true) { client.toggleSpeaker() }
        CtlButton(Icons.Rounded.PanTool, "Raise hand", !st.hand) { client.toggleHand() }
        CtlButton(Icons.Rounded.Chat, "Chat", true, badge = st.unread) { onChat() }
        CtlButton(Icons.Rounded.CallEnd, "Leave", danger = true) { onLeave() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatSheet(st: CallUiState, client: CallClient, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    val list = rememberLazyListState()
    LaunchedEffect(st.chat.size) { if (st.chat.isNotEmpty()) list.animateScrollToItem(st.chat.lastIndex) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().heightIn(min = 320.dp, max = 560.dp).padding(horizontal = 16.dp)) {
            Text("Chat", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            LazyColumn(Modifier.weight(1f), state = list, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (st.chat.isEmpty()) item { Text("No messages yet", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(st.chat, key = { it.id }) { m ->
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (m.mine) Alignment.End else Alignment.Start) {
                        if (!m.mine && m.name.isNotBlank()) Text(m.name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (m.mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                        ) { Text(m.text, Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(text, { text = it }, Modifier.weight(1f), placeholder = { Text("Message") }, singleLine = true, shape = CircleShape)
                IconButton(onClick = { client.sendChat(text); text = "" }, enabled = text.isNotBlank()) { Icon(Icons.AutoMirrored.Rounded.Send, "Send") }
            }
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PeopleSheet(st: CallUiState, client: CallClient, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            Text("People (${st.peers.size + 1})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            PersonRow("You", st.local.mic, st.hand, st.isHost, null, null)
            st.peers.sortedBy { it.seq }.forEach { p ->
                PersonRow(
                    p.name, p.media.mic, p.hand, p.host,
                    if (st.isHost && p.media.mic) ({ client.muteOther(p.id) }) else null,
                    if (st.isHost) ({ client.kick(p.id) }) else null
                )
            }
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

@Composable
private fun PersonRow(name: String, mic: Boolean, hand: Boolean, host: Boolean, onMute: (() -> Unit)?, onKick: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        `in`.devh.mail.ui.components.AvatarCircle(photoUrl = null, displayName = name, size = 40.dp, textStyle = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            if (host) Text("Host", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        if (hand) Icon(Icons.Rounded.PanTool, "Hand raised", tint = Color(0xFFFFA000), modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        if (onMute != null) IconButton(onClick = onMute) { Icon(Icons.Rounded.Mic, "Mute") }
        else Icon(if (mic) Icons.Rounded.Mic else Icons.Rounded.MicOff, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        if (onKick != null) IconButton(onClick = onKick) { Icon(Icons.Rounded.PersonRemove, "Remove", tint = MaterialTheme.colorScheme.error) }
    }
}
