package `in`.devh.mail.feature.calls

import android.app.Activity
import android.content.Context
import android.media.projection.MediaProjectionManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import `in`.devh.mail.ui.components.AvatarCircle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.webrtc.EglBase
import org.webrtc.VideoTrack

private val REACTIONS = listOf("👍", "👏", "😂", "❤️", "🎉", "🔥", "😮", "🤔", "🙏", "💯")

@Composable
internal fun VideoSurface(track: VideoTrack?, egl: EglBase, mirror: Boolean, modifier: Modifier = Modifier, fit: Boolean = false, diag: LocalMedia? = null) {
    var view by remember { mutableStateOf<TextureVideoView?>(null) }
    var frame by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    Box(modifier, contentAlignment = Alignment.Center) {
        val f = frame
        AndroidView(
            modifier = if (fit && f != null && f.second > 0) Modifier.aspectRatio(f.first.toFloat() / f.second) else Modifier.fillMaxSize(),
            factory = { ctx ->
                TextureVideoView(ctx).apply {
                    start(egl.eglBaseContext)
                    onFrameSize = { w, h -> frame = w to h }
                    view = this
                }
            },
            // the sink is attached here, on the view itself, not from an effect keyed on remembered state
            update = { it.setMirror(mirror); it.setFill(!fit); it.bind(track) },
            onRelease = { it.release() }
        )
        if (diag != null) CameraDiag(diag, view, Modifier.align(Alignment.TopStart).padding(8.dp))
    }
}

/** Names the stage where video stops: capture, delivery to the view, or drawing. Empty when all are moving. */
@Composable
internal fun CameraDiag(media: LocalMedia, view: TextureVideoView?, modifier: Modifier = Modifier) {
    var text by remember { mutableStateOf("") }
    LaunchedEffect(media, view) {
        var lastCap = -1L; var lastIn = -1L; var lastShown = -1L
        while (true) {
            kotlinx.coroutines.delay(1000)
            val cap = media.framesCaptured
            val vin = view?.framesIn ?: 0L
            val shown = view?.framesShown ?: 0L
            val next = when {
                media.capturerStarted == false -> "Camera failed to start (${media.cameraApi})"
                cap == 0L -> "Waiting for camera frames (${media.cameraApi})"
                cap == lastCap -> "Camera frozen ($cap frames)"
                view == null -> ""
                vin == lastIn -> "Camera OK, no frames reach the view ($vin)"
                view?.surfaceReady != true -> "Frames reach the view, no surface"
                shown == lastShown -> "Frames reach the view, none drawn ($shown)"
                else -> ""
            }
            if (next != text && next.isNotEmpty()) android.util.Log.w("DevhCam", "$next api=${media.cameraApi} cap=$cap in=$vin shown=$shown surface=${view?.surfaceReady}")
            text = next
            lastCap = cap; lastIn = vin; lastShown = shown
        }
    }
    if (text.isNotEmpty()) Text(text, color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.labelSmall, modifier = modifier)
}

private data class Tile(
    val id: String, val name: String, val track: VideoTrack?, val camOn: Boolean, val micOn: Boolean, val hand: Boolean,
    val self: Boolean, val screen: Boolean = false, val host: Boolean = false, val speaking: Boolean = false,
    val away: Boolean = false, val netQ: Int = 3, val link: String = "direct"
)

private fun tilesOf(st: CallUiState, media: LocalMedia): List<Tile> {
    val me = Tile(
        st.selfId.ifEmpty { "self" }, "You", media.cameraTrack, st.local.cam, st.local.mic, st.hand, true,
        host = st.isHost, netQ = st.netQ
    )
    return listOf(me) + st.peers.sortedBy { it.seq }.map { p ->
        Tile(p.id, p.name, p.camTrack, p.media.cam && p.camTrack != null, p.media.mic, p.hand, false,
            host = p.host, speaking = p.speaking, away = p.away, netQ = p.netQ, link = p.link)
    }
}

private fun screensOf(st: CallUiState, media: LocalMedia): List<Tile> {
    val out = mutableListOf<Tile>()
    if (st.local.screen && media.screenTrack != null) out += Tile("self:screen", "Your screen", media.screenTrack, true, true, false, true, screen = true)
    st.peers.forEach { p -> if (p.media.screen && p.screenTrack != null) out += Tile(p.id + ":screen", "${p.name}'s screen", p.screenTrack, true, true, false, false, screen = true) }
    return out
}

@OptIn(ExperimentalMaterial3Api::class)
/** Calls always use the dark scheme (dynamic colour, falling back to the brand scheme), whatever the app theme. */
@Composable
fun CallScreen(client: CallClient, inPip: Boolean, onClose: () -> Unit) =
    `in`.devh.mail.ui.theme.DevmailTheme(themeMode = "DARK") { CallScreenContent(client, inPip, onClose) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CallScreenContent(client: CallClient, inPip: Boolean, onClose: () -> Unit) {
    val st by client.state.collectAsState()
    val context = LocalContext()
    val scope = rememberCoroutineScope()
    var sheet by remember { mutableStateOf<String?>(null) }
    var elapsed by remember { mutableStateOf("0:00") }
    LaunchedEffect(st.startedAt) {
        while (true) {
            val sec = ((System.currentTimeMillis() - st.startedAt) / 1000).coerceAtLeast(0)
            elapsed = if (sec >= 3600) "%d:%02d:%02d".format(sec / 3600, sec % 3600 / 60, sec % 60) else "%d:%02d".format(sec / 60, sec % 60)
            delay(1000)
        }
    }

    if (st.phase != Phase.In && st.phase != Phase.Connecting) {
        val dk = `in`.devh.mail.ui.design.rememberDK()
        if (dk != null) {
            Box(Modifier.fillMaxSize().background(dk.t.bg)) {
                `in`.devh.mail.ui.design.DesignMessage(dk, when (st.phase) {
                    Phase.Left -> "You left the call"
                    Phase.Kicked -> "You were removed from the call"
                    Phase.Replaced -> "You joined from another device"
                    else -> st.error.ifBlank { "Something went wrong" }
                }, null, "Done", onClose)
            }
            return
        }
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLowest), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                Icon(Icons.Rounded.CallEnd, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(16.dp))
                Text(
                    when (st.phase) {
                        Phase.Left -> "You left the call"
                        Phase.Kicked -> "You were removed from the call"
                        Phase.Replaced -> "You joined from another device"
                        else -> st.error.ifBlank { "Something went wrong" }
                    }, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(20.dp))
                Button(onClick = onClose) { Text("Done") }
            }
        }
        return
    }

    val projection = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK && r.data != null) {
            CallService.projectionReady = false
            CallService.start(context, camera = st.local.cam, projection = true)
            // capture may only begin once the service is foreground with the mediaProjection type
            val data = r.data!!
            scope.launch {
                var waited = 0
                while (!CallService.projectionReady && waited < 30) { delay(100); waited++ }
                if (CallService.projectionReady) client.startScreenShare(data)
            }
        }
    }

    val camPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) client.toggleCam() }
    val toggleCam = {
        if (androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED) client.toggleCam()
        else camPerm.launch(android.Manifest.permission.CAMERA)
    }
    val tiles = remember(st.peers, st.local, st.hand, st.isHost, st.netQ, st.selfId) { tilesOf(st, client.media) }
    val screens = screensOf(st, client.media)

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLowest)) {
        if (inPip) {
            val main = screens.firstOrNull() ?: tiles.firstOrNull { !it.self && it.camOn } ?: tiles.getOrNull(1) ?: tiles.first()
            TileView(main, client, Modifier.fillMaxSize(), compact = true)
            return@Box
        }
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            TopBar(st, elapsed, onPeople = { sheet = "people" }, onFlip = { client.flipCamera() })
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp)) {
                Stage(tiles, screens, st, client)
                if (st.notice.isNotEmpty()) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.72f), modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp)) {
                        Text(st.notice, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                    }
                }
                if (!st.online) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)) {
                        Text(if (st.connectError.isNotBlank()) "Reconnecting… (${st.connectError})" else "Reconnecting…", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
                    }
                }
                st.reactions.forEach { r -> key(r.key) { FloatingReaction(r.emoji, st.peers.firstOrNull { it.id == r.peer }?.name ?: if (r.peer == st.selfId) "You" else "", Modifier.align(Alignment.BottomCenter)) } }
            }
            Controls(
                st, client, toggleCam,
                onChat = { sheet = "chat"; client.readChat() },
                onMore = { sheet = "more" },
                onLeave = { client.leave() }
            )
        }
    }

    when (sheet) {
        "chat" -> ChatSheet(st, client) { sheet = null }
        "people" -> PeopleSheet(st, client) { sheet = null }
        "more" -> MoreSheet(st, client, onShare = {
            sheet = null
            if (st.local.screen) client.stopScreenShare()
            else {
                val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                projection.launch(mpm.createScreenCaptureIntent())
            }
        }) { sheet = null }
    }
}

@Composable
private fun LocalContext(): Context = androidx.compose.ui.platform.LocalContext.current

@Composable
private fun TopBar(st: CallUiState, elapsed: String, onPeople: () -> Unit, onFlip: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(st.title.ifBlank { "Call" }, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (st.phase == Phase.Connecting) "Connecting…" else "$elapsed · ${st.peers.size + 1} in call",
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.width(8.dp))
                NetBars(st.netQ)
            }
        }
        if (st.recordingBy != null) {
            Icon(Icons.Rounded.FiberManualRecord, "Recording", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        if (st.local.cam) IconButton(onClick = onFlip) { Icon(Icons.Rounded.FlipCameraAndroid, "Flip camera", tint = MaterialTheme.colorScheme.onSurface) }
        IconButton(onClick = onPeople) { Icon(Icons.Rounded.Group, "People", tint = MaterialTheme.colorScheme.onSurface) }
    }
}

@Composable
private fun NetBars(q: Int) {
    val color = when (q) { 3 -> MaterialTheme.colorScheme.primary; 2 -> MaterialTheme.colorScheme.tertiary; else -> MaterialTheme.colorScheme.error }
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom, modifier = Modifier.semantics { contentDescription = "Connection quality $q of 3" }) {
        for (i in 1..3) Box(Modifier.width(3.dp).height((4 + i * 3).dp).background(if (q >= i) color else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f), RoundedCornerShape(1.dp)))
    }
}

@Composable
private fun Stage(tiles: List<Tile>, screens: List<Tile>, st: CallUiState, client: CallClient) {
    if (screens.isNotEmpty()) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            TileView(screens.first(), client, Modifier.weight(1f).fillMaxWidth())
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.height(110.dp)) {
                items(tiles, key = { it.id }) { TileView(it, client, Modifier.width(150.dp).fillMaxHeight(), compact = true) }
            }
        }
        return
    }
    val n = tiles.size
    when {
        n == 1 -> TileView(tiles[0], client, Modifier.fillMaxSize())
        n == 2 -> Box(Modifier.fillMaxSize()) {
            TileView(tiles[1], client, Modifier.fillMaxSize())
            TileView(tiles[0], client, Modifier.align(Alignment.BottomEnd).padding(10.dp).size(width = 104.dp, height = 148.dp), compact = true)
        }
        n <= 4 -> Grid(tiles, 2, client)
        else -> {
            // paged 2x3 grid; the most recent speaker is pulled to the front
            val speaker = tiles.firstOrNull { it.speaking }
            val ordered = if (speaker != null) listOf(speaker) + tiles.filter { it.id != speaker.id } else tiles
            val pages = ordered.chunked(6)
            val pager = rememberPagerState(pageCount = { pages.size })
            Column(Modifier.fillMaxSize()) {
                HorizontalPager(pager, Modifier.weight(1f)) { Grid(pages[it], 2, client, rows = 3) }
                if (pages.size > 1) Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.Center) {
                    repeat(pages.size) { i -> Box(Modifier.padding(3.dp).size(7.dp).background(if (i == pager.currentPage) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f), CircleShape)) }
                }
            }
        }
    }
}

@Composable
private fun Grid(tiles: List<Tile>, cols: Int, client: CallClient, rows: Int = (tiles.size + cols - 1) / cols) {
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
private fun TileView(t: Tile, client: CallClient, modifier: Modifier, compact: Boolean = false) {
    Box(
        modifier.clip(RoundedCornerShape(if (compact) 12.dp else 18.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .then(if (t.speaking) Modifier.border(3.dp, MaterialTheme.colorScheme.tertiary, RoundedCornerShape(if (compact) 12.dp else 18.dp)) else Modifier)
            .then(if (t.away) Modifier.alpha(0.5f) else Modifier)
    ) {
        if (t.camOn && t.track != null) {
            VideoSurface(t.track, client.egl, mirror = t.self && !t.screen && client.state.value.frontCamera, modifier = Modifier.fillMaxSize(), fit = t.screen,
                diag = if (t.self && !t.screen) client.media else null)
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                AvatarCircle(photoUrl = null, displayName = t.name, size = if (compact) 44.dp else 76.dp, textStyle = MaterialTheme.typography.titleLarge)
            }
        }
        Row(
            Modifier.align(Alignment.BottomStart).padding(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f)).padding(horizontal = 9.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!t.micOn && !t.screen) { Icon(Icons.Rounded.MicOff, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(13.dp)); Spacer(Modifier.width(4.dp)) }
            Text(t.name, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (t.away) { Spacer(Modifier.width(4.dp)); Text("· away", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall) }
        }
        if (!compact && !t.self && t.netQ < 3) Box(Modifier.align(Alignment.TopStart).padding(8.dp)) { NetBars(t.netQ) }
        if (t.hand) Surface(shape = CircleShape, color = MaterialTheme.colorScheme.tertiary, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)) {
            Icon(Icons.Rounded.PanTool, "Hand raised", tint = MaterialTheme.colorScheme.onTertiary, modifier = Modifier.padding(5.dp).size(if (compact) 12.dp else 16.dp))
        }
    }
}

@Composable
private fun FloatingReaction(emoji: String, name: String, modifier: Modifier) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, tween(3200)) }
    Column(
        modifier.padding(bottom = 24.dp).graphicsLayer { translationY = -a.value * 420f; alpha = 1f - a.value * a.value },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(emoji, fontSize = 40.sp)
        if (name.isNotEmpty()) Text(name, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun CtlButton(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, on: Boolean = true, danger: Boolean = false, badge: Int = 0, onClick: () -> Unit) {
    val dk = `in`.devh.mail.ui.design.rememberDK()
    if (dk != null) {
        BadgedBox(badge = { if (badge > 0) Badge { Text(if (badge > 9) "9+" else "$badge") } }) {
            `in`.devh.mail.ui.design.DesignIconButton(dk, onClick, on = on, danger = danger, size = 52, label = desc) { c -> Icon(icon, desc, tint = c) }
        }
        return
    }
    val bg = when { danger -> MaterialTheme.colorScheme.error; on -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f); else -> MaterialTheme.colorScheme.onSurface }
    val fg = if (danger) MaterialTheme.colorScheme.onError else if (!on) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface
    BadgedBox(badge = { if (badge > 0) Badge { Text(if (badge > 9) "9+" else "$badge") } }) {
        FilledIconButton(onClick = onClick, colors = IconButtonDefaults.filledIconButtonColors(containerColor = bg, contentColor = fg), modifier = Modifier.size(52.dp)) {
            Icon(icon, desc)
        }
    }
}

@Composable
private fun Controls(st: CallUiState, client: CallClient, onCam: () -> Unit, onChat: () -> Unit, onMore: () -> Unit, onLeave: () -> Unit) {
    val routeIcon = when (st.route) {
        AudioRoute.Speaker -> Icons.AutoMirrored.Rounded.VolumeUp
        AudioRoute.Earpiece -> Icons.Rounded.Phone
        AudioRoute.Bluetooth -> Icons.Rounded.Bluetooth
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        CtlButton(if (st.local.mic) Icons.Rounded.Mic else Icons.Rounded.MicOff, "Microphone", st.local.mic) { client.toggleMic() }
        CtlButton(if (st.local.cam) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff, "Camera", st.local.cam) { onCam() }
        CtlButton(routeIcon, "Audio output ${st.route}") { client.cycleRoute() }
        CtlButton(Icons.Rounded.Chat, "Chat", badge = st.unread) { onChat() }
        CtlButton(Icons.Rounded.MoreVert, "More", on = !st.hand && !st.local.screen) { onMore() }
        CtlButton(Icons.Rounded.CallEnd, "Leave", danger = true) { onLeave() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MoreSheet(st: CallUiState, client: CallClient, onShare: () -> Unit, onDismiss: () -> Unit) {
    `in`.devh.mail.ui.design.DevmailSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(REACTIONS) { e -> TextButton(onClick = { client.react(e); onDismiss() }) { Text(e, fontSize = 26.sp) } }
            }
            ListItem(
                headlineContent = { Text(if (st.hand) "Lower hand" else "Raise hand") },
                leadingContent = { Icon(Icons.Rounded.PanTool, null) },
                modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickableNoRipple { client.toggleHand(); onDismiss() }
            )
            ListItem(
                headlineContent = { Text(if (st.local.screen) "Stop sharing screen" else "Share screen") },
                leadingContent = { Icon(if (st.local.screen) Icons.Rounded.StopScreenShare else Icons.Rounded.ScreenShare, null) },
                modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickableNoRipple { onShare() }
            )
            if (st.local.cam) ListItem(
                headlineContent = { Text("Flip camera") }, leadingContent = { Icon(Icons.Rounded.FlipCameraAndroid, null) },
                modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickableNoRipple { client.flipCamera(); onDismiss() }
            )
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

private fun Modifier.clickableNoRipple(onClick: () -> Unit) = this.clickable(onClick = onClick)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatSheet(st: CallUiState, client: CallClient, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    val list = rememberLazyListState()
    LaunchedEffect(st.chat.size) { if (st.chat.isNotEmpty()) list.animateScrollToItem(st.chat.lastIndex); client.readChat() }
    `in`.devh.mail.ui.design.DevmailSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().heightIn(min = 320.dp, max = 560.dp).padding(horizontal = 16.dp)) {
            Text("In-call chat", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            LazyColumn(Modifier.weight(1f), state = list, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (st.chat.isEmpty()) item { Text("No messages yet", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(st.chat, key = { it.id }) { m ->
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (m.mine) Alignment.End else Alignment.Start) {
                        if (!m.mine && m.name.isNotBlank()) Text(m.name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Surface(shape = RoundedCornerShape(16.dp), color = if (m.mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh) {
                            Text(m.text, Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                        }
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
    `in`.devh.mail.ui.design.DevmailSheet(onDismissRequest = onDismiss) {
        LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(max = 560.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("People (${st.peers.size + 1})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    if (st.isHost && st.peers.any { it.media.mic }) TextButton(onClick = { client.muteAll() }) { Text("Mute all") }
                }
            }
            item { PersonRow("You", st.local.mic, st.hand, st.isHost, onMute = null, onKick = null, onRole = null, onLower = null) }
            items(st.peers.sortedBy { it.seq }, key = { it.id }) { p ->
                PersonRow(
                    p.name, p.media.mic, p.hand, p.host,
                    onMute = if (st.isHost && p.media.mic) ({ client.muteOther(p.id) }) else null,
                    onKick = if (st.isHost) ({ client.kick(p.id) }) else null,
                    onRole = if (st.isHost) ({ client.setHost(p.id, !p.host) }) else null,
                    onLower = if (st.isHost && p.hand) ({ client.lowerHand(p.id) }) else null
                )
            }
            item { Spacer(Modifier.navigationBarsPadding()) }
        }
    }
}

@Composable
private fun PersonRow(name: String, mic: Boolean, hand: Boolean, isHost: Boolean, onMute: (() -> Unit)?, onKick: (() -> Unit)?, onRole: (() -> Unit)?, onLower: (() -> Unit)?) {
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        AvatarCircle(photoUrl = null, displayName = name, size = 40.dp, textStyle = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            if (isHost) Text("Host", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        if (hand) Icon(Icons.Rounded.PanTool, "Hand raised", tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Icon(if (mic) Icons.Rounded.Mic else Icons.Rounded.MicOff, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        if (onKick != null || onRole != null) Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "Actions") }
            DropdownMenu(menu, { menu = false }) {
                onMute?.let { DropdownMenuItem({ Text("Mute") }, onClick = { it(); menu = false }) }
                onLower?.let { DropdownMenuItem({ Text("Lower hand") }, onClick = { it(); menu = false }) }
                onRole?.let { DropdownMenuItem({ Text(if (isHost) "Remove as host" else "Make host") }, onClick = { it(); menu = false }) }
                onKick?.let { DropdownMenuItem({ Text("Remove from call", color = MaterialTheme.colorScheme.error) }, onClick = { it(); menu = false }) }
            }
        }
    }
}
