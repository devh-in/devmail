package `in`.devh.mail.feature.calls

import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.CancellationException
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import `in`.devh.mail.ui.design.DText
import `in`.devh.mail.ui.design.DesignButton
import `in`.devh.mail.ui.design.DesignRow
import `in`.devh.mail.ui.design.ShellAction
import `in`.devh.mail.ui.design.ShellInput
import `in`.devh.mail.ui.design.bTop
import `in`.devh.mail.ui.design.rememberDK
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import `in`.devh.mail.ui.components.AvatarCircle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val RED: Color @androidx.compose.runtime.Composable get() = if (`in`.devh.mail.ui.design.isShell) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error

internal fun ringStateText(state: String) = when (state) {
    "ringing" -> "Ringing…"
    "accepted" -> "Joining…"
    "joined" -> "Joined"
    "declined" -> "Declined"
    "missed" -> "No answer"
    "cancelled" -> "Stopped"
    else -> state
}

private fun has(context: Context, p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED

// ── the app-wide call layer ─────────────────────────────────────────────────

/**
 * Lives at the root of the app, above every screen: the full call screen, the floating
 * mini-window while you use the rest of the app, the "Call ended" screen, and the joining of
 * calls asked for elsewhere (answering a ring, calling from a chat).
 */
@Composable
fun CallOverlay(onOpenChat: (conv: String) -> Unit = {}) {
    val active by CallManager.active.collectAsState()
    val expanded by CallManager.expanded.collectAsState()
    val inPip by CallManager.inPip.collectAsState()
    val ended by CallManager.ended.collectAsState()
    val context = LocalContext.current
    CallStarter()
    val c = active
    if (c != null) {
        if (inPip || expanded) {
            val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
            val focus = androidx.compose.ui.platform.LocalFocusManager.current
            LaunchedEffect(c) { focus.clearFocus(force = true); keyboard?.hide() }
            BackHandler(enabled = !inPip) { CallManager.expanded.value = false }
            CallScreen(c, inPip, onMinimize = { CallManager.expanded.value = false }) { CallManager.end(context) }
        } else MiniCallWindow(c)
        return
    }
    val e = ended
    if (e != null && e.show) EndedScreen(e, onOpenChat)
}

/** Joins calls asked for through [CallManager.request], after asking for the microphone (and camera). */
@Composable
private fun CallStarter() {
    val context = LocalContext.current
    val req by CallManager.requests.collectAsState()
    var error by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<JoinRequest?>(null) }
    var joining by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()

    fun go(r: JoinRequest) {
        joining?.cancel()
        joining = scope.launch {
            try {
                withTimeout(30_000) {
                    val session = CallManager.sessions?.of(r.account)
                    if (session == null) { error = "Sign in to devh to join calls"; return@withTimeout }
                    val api = CallsApi(session)
                    var code = r.code
                    var title = r.title
                    if (r.chatConv != null) code = ChatCalls.place(session, r.chatConv, r.video)
                    r.ring?.let { runCatching { api.answerRing(it, true) } }
                    val info = api.joinInfo(code)
                    ensureActive() // cancelled while a request was in flight
                    if (title.isBlank()) title = info.title
                    val media = LocalMedia(context.applicationContext)
                    val client = CallClient(
                        context.applicationContext, api, media, info.code, title = title, roomId = info.roomId,
                        isDirect = info.kind == "direct", chatConv = info.chat ?: r.chatConv, peerName = info.peerName,
                    )
                    CallManager.begin(context.applicationContext, client, micOn = has(context, Manifest.permission.RECORD_AUDIO), camOn = r.video && has(context, Manifest.permission.CAMERA))
                }
            } catch (e: TimeoutCancellationException) {
                error = "The call didn't connect. Check your connection and try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Couldn't join the call"
            }
            joining = null
        }
    }

    val perms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ ->
        pending?.let { go(it) }; pending = null
    }
    LaunchedEffect(req) {
        if (req == null) return@LaunchedEffect
        // claim it atomically: with two app windows open, only one may place the call
        val r = CallManager.requests.getAndUpdate { null } ?: return@LaunchedEffect
        val need = buildList {
            if (!has(context, Manifest.permission.RECORD_AUDIO)) add(Manifest.permission.RECORD_AUDIO)
            if (r.video && !has(context, Manifest.permission.CAMERA)) add(Manifest.permission.CAMERA)
            if (android.os.Build.VERSION.SDK_INT >= 31 && !has(context, Manifest.permission.BLUETOOTH_CONNECT)) add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (need.isEmpty()) go(r) else { pending = r; perms.launch(need.toTypedArray()) }
    }
    joining?.let { job ->
        `in`.devh.mail.ui.design.DevmailAlertDialog(
            onDismissRequest = {}, title = { Text("Joining call…") }, text = { val k = rememberDK(); if (k != null) DText("connecting…", 13f, k.dim, family = k.family) else LinearProgressIndicator(Modifier.fillMaxWidth()) },
            confirmButton = { `in`.devh.mail.ui.design.DevmailTextButton({ job.cancel(); joining = null }) { Text("Cancel") } }
        )
    }
    error?.let {
        `in`.devh.mail.ui.design.DevmailAlertDialog(
            onDismissRequest = { error = null }, title = { Text("Couldn't join") }, text = { Text(it) },
            confirmButton = { `in`.devh.mail.ui.design.DevmailTextButton({ error = null }) { Text("OK") } }
        )
    }
}

/** The call, small and draggable, over whatever you are doing. Tap to go back to it. */
@Composable
private fun MiniCallWindow(c: CallClient) {
    val st by c.state.collectAsState()
    if (!st.phase.live) return
    val context = LocalContext.current
    val density = LocalDensity.current
    val conf = LocalConfiguration.current
    val w = 132.dp; val h = 188.dp
    val maxX = with(density) { (conf.screenWidthDp.dp - w - 12.dp).toPx() }
    val maxY = with(density) { (conf.screenHeightDp.dp - h - 24.dp).toPx() }
    var off by remember { mutableStateOf(Offset2(maxX, with(density) { 96.dp.toPx() })) }
    var elapsed by remember { mutableStateOf("0:00") }
    LaunchedEffect(st.startedAt) {
        while (true) {
            val sec = ((System.currentTimeMillis() - st.startedAt) / 1000).coerceAtLeast(0)
            elapsed = if (sec >= 3600) "%d:%02d:%02d".format(sec / 3600, sec % 3600 / 60, sec % 60) else "%d:%02d".format(sec / 60, sec % 60)
            delay(1000)
        }
    }
    val main = st.peers.firstOrNull { it.media.screen && it.screenTrack != null }?.let { it.screenTrack to it.name }
        ?: st.peers.firstOrNull { it.media.cam && it.camTrack != null }?.let { it.camTrack to it.name }
    val label = st.peers.firstOrNull()?.name ?: c.peerName ?: st.title.ifBlank { "Call" }
    Box(Modifier.fillMaxSize()) {
        Surface(
            shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest, contentColor = MaterialTheme.colorScheme.onSurface, shadowElevation = 12.dp,
            modifier = Modifier
                .offset { IntOffset(off.x.roundToInt(), off.y.roundToInt()) }
                .size(w, h)
                .pointerInput(Unit) {
                    detectDragGestures(onDragEnd = {
                        // snap to the nearer side
                        off = Offset2(if (off.x < maxX / 2) with(density) { 12.dp.toPx() } else maxX, off.y)
                    }) { change, d ->
                        change.consume()
                        off = Offset2((off.x + d.x).coerceIn(0f, maxX), (off.y + d.y).coerceIn(0f, maxY))
                    }
                }
                .clickable { CallManager.expanded.value = true }
        ) {
            Box {
                if (main?.first != null) VideoSurface(main.first, c.egl, mirror = false, modifier = Modifier.fillMaxSize())
                else if (st.local.cam && c.media.cameraTrack != null && st.peers.isEmpty()) VideoSurface(c.media.cameraTrack, c.egl, mirror = st.frontCamera, modifier = Modifier.fillMaxSize())
                else Column(Modifier.fillMaxSize().padding(top = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    AvatarCircle(photoUrl = null, displayName = label, size = 56.dp, textStyle = MaterialTheme.typography.titleLarge)
                }
                Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 8.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                    Text(
                        when {
                            st.phase == Phase.Waiting -> "Waiting…"
                            c.isDirect && st.peers.isEmpty() && !st.hadPeer -> "Calling…"
                            else -> elapsed
                        }, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f)
                    )
                    Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SmallRound(if (st.local.mic) Icons.Rounded.Mic else Icons.Rounded.MicOff, if (st.local.mic) "Mute" else "Unmute", if (st.local.mic) Color.White.copy(alpha = 0.18f) else Color.White, if (st.local.mic) Color.White else Color.Black) { c.toggleMic() }
                        SmallRound(Icons.Rounded.CallEnd, "Hang up", RED, MaterialTheme.colorScheme.onError) { CallManager.end(context) }
                    }
                }
                if (st.waiting.isNotEmpty() && st.isHost) Badge(Modifier.align(Alignment.TopEnd).padding(6.dp)) { Text("${st.waiting.size}") }
            }
        }
    }
}

private data class Offset2(val x: Float, val y: Float)

@Composable
private fun SmallRound(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, bg: Color, fg: Color, onClick: () -> Unit) {
    Box(Modifier.size(34.dp).clip(CircleShape).background(bg).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, desc, tint = fg, modifier = Modifier.size(18.dp))
    }
}

/** "Call ended": who, how long, and the way back to the chat. Goes away by itself after a moment. */
@Composable
private fun EndedScreen(e: CallEnded, onOpenChat: (String) -> Unit) {
    LaunchedEffect(e) { delay(if (e.direct) 2200 else 4000); if (CallManager.ended.value == e) CallManager.ended.value = null }
    BackHandler { CallManager.ended.value = null }
    `in`.devh.mail.ui.theme.DevmailDarkTheme {
        val k = rememberDK()
        if (k != null) {
            Column(Modifier.fillMaxSize().background(k.t.bg).padding(32.dp), verticalArrangement = Arrangement.Center) {
                DText("$ ${e.title}", 18f, k.fg, weight = 800, family = k.family)
                DText("# " + e.message.lowercase() + if (e.seconds > 0) " · ${fmtLength(e.seconds)}" else "", 13f, k.dim, Modifier.padding(top = 8.dp), family = k.family, lh = 1.5f)
                Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    e.chatConv?.let { conv -> DesignButton(k, "open chat", { CallManager.ended.value = null; onOpenChat(conv) }, primary = false) }
                    DesignButton(k, "done", { CallManager.ended.value = null })
                }
            }
            return@DevmailDarkTheme
        }
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainerLowest) {
            Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                AvatarCircle(photoUrl = null, displayName = e.title, size = 96.dp, textStyle = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(18.dp))
                Text(e.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                Text(
                    e.message + if (e.seconds > 0) " · ${fmtLength(e.seconds)}" else "",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(28.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    e.chatConv?.let { conv -> FilledTonalButton({ CallManager.ended.value = null; onOpenChat(conv) }) { Icon(Icons.Rounded.Chat, null); Spacer(Modifier.width(8.dp)); Text("Open chat") } }
                    Button({ CallManager.ended.value = null }) { Text("Done") }
                }
            }
        }
    }
}

internal fun fmtLength(s: Long) = when {
    s < 60 -> "$s s"
    s < 3600 -> "${s / 60}:%02d".format(s % 60)
    else -> "%d:%02d:%02d".format(s / 3600, s % 3600 / 60, s % 60)
}

// ── pieces of the call screen ───────────────────────────────────────────────

/** Waiting for a host to let you in. */
@Composable
internal fun WaitingScreen(st: CallUiState, client: CallClient) {
    val k = rememberDK()
    if (k != null) {
        Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center) {
            DText("$ ${st.title.ifBlank { "meeting" }}", 18f, k.fg, weight = 800, family = k.family)
            DText("# asking to join… a host will let you in soon", 13f, k.dim, Modifier.padding(top = 8.dp), family = k.family, lh = 1.5f)
            DesignButton(k, "cancel", { client.leave() }, Modifier.padding(top = 24.dp), primary = false)
        }
        return
    }
    val pulse = rememberInfiniteTransition(label = "wait").animateFloat(1f, 1.08f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "p")
    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.scale(pulse.value)) { Icon(Icons.Rounded.MeetingRoom, null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary) }
        Spacer(Modifier.height(20.dp))
        Text(st.title.ifBlank { "Meeting" }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text("Asking to join… A host will let you in soon.", color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(28.dp))
        OutlinedButton({ client.leave() }) { Text("Cancel") }
    }
}

/** A direct call nobody has picked up yet: who you're calling and how it's going. */
@Composable
internal fun CallingScreen(st: CallUiState, client: CallClient, modifier: Modifier = Modifier) {
    // only rings you placed: when you answered theirs, the ring lists you, not them
    val mine = st.rings.filter { client.peerName == null || it.byName != client.peerName }
    val answered = st.rings.size > mine.size
    val callee = mine.flatMap { it.to }.firstOrNull()
    val name = client.peerName ?: callee?.name ?: st.title
    val status = when {
        st.endReason.isNotBlank() -> st.endReason
        answered -> "Connecting…"
        callee == null -> "Calling…"
        else -> ringStateText(callee.state)
    }
    val pulse = rememberInfiniteTransition(label = "ring").animateFloat(1f, 1.12f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "p")
    Column(modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.scale(if (callee?.state == "ringing") pulse.value else 1f)) {
            AvatarCircle(photoUrl = null, displayName = name, size = 112.dp, textStyle = MaterialTheme.typography.displaySmall)
        }
        Spacer(Modifier.height(20.dp))
        Text(name, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(6.dp))
        Text(status, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleMedium)
    }
}

/** Group calls: who is being rung right now, with a way to stop. */
@Composable
internal fun RingingStrip(st: CallUiState, client: CallClient, modifier: Modifier = Modifier) {
    val ringing = st.rings.filter { r -> r.to.any { it.state == "ringing" } }
    if (ringing.isEmpty()) return
    val scope = rememberCoroutineScope()
    val names = ringing.flatMap { r -> r.to.filter { it.state == "ringing" }.map { it.name } }.distinct()
    val k = rememberDK()
    if (k != null) {
        Row(modifier.background(k.t.bg).border(1.dp, k.t.line).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            DText("> ringing ${names.take(3).joinToString(", ")}${if (names.size > 3) " +${names.size - 3}" else ""}", 12.5f, k.fg, Modifier.weight(1f, fill = false), family = k.family, maxLines = 1)
            ShellAction(k, "stop", { scope.launch { ringing.forEach { runCatching { client.cancelRing(it.id) } } } }, strong = true)
        }
        return
    }
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer, modifier = modifier) {
        Row(Modifier.padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.RingVolume, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
            Spacer(Modifier.width(8.dp))
            Text("Ringing ${names.take(3).joinToString(", ")}${if (names.size > 3) " +${names.size - 3}" else ""}", color = MaterialTheme.colorScheme.onSecondaryContainer, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            `in`.devh.mail.ui.design.DevmailTextButton({ scope.launch { ringing.forEach { runCatching { client.cancelRing(it.id) } } } }) { Text("Stop") }
        }
    }
}

/** Hosts: someone is asking to join. */
@Composable
internal fun KnockBanner(st: CallUiState, client: CallClient, onMore: () -> Unit, modifier: Modifier = Modifier) {
    if (!st.isHost || st.waiting.isEmpty()) return
    val w = st.waiting.first()
    val k = rememberDK()
    if (k != null) {
        Row(modifier.fillMaxWidth().background(k.t.bg).border(1.dp, k.fg).padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                DText(if (st.waiting.size == 1) "> ${w.name} wants to join" else "> ${st.waiting.size} people want to join", 13f, k.fg, weight = 800, family = k.family, maxLines = 1)
                DText(if (w.guest) "guest" else w.email.ifBlank { "outside your organization" }, 12f, k.dim, family = k.family, maxLines = 1)
            }
            if (st.waiting.size > 1) ShellAction(k, "see all", onMore, strong = true)
            else {
                ShellAction(k, "deny", { client.deny(w.id) })
                ShellAction(k, "admit", { client.admit(w.id) }, strong = true)
            }
        }
        return
    }
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest, shadowElevation = 6.dp, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            AvatarCircle(photoUrl = null, displayName = w.name, size = 34.dp, textStyle = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(if (st.waiting.size == 1) "${w.name} wants to join" else "${st.waiting.size} people want to join", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (w.guest) "Guest" else w.email.ifBlank { "Outside your organization" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            if (st.waiting.size > 1) `in`.devh.mail.ui.design.DevmailTextButton(onMore) { Text("See all") }
            else {
                `in`.devh.mail.ui.design.DevmailTextButton({ client.deny(w.id) }) { Text("Deny") }
                Button({ client.admit(w.id) }, contentPadding = PaddingValues(horizontal = 14.dp)) { Text("Admit") }
            }
        }
    }
}

/** The top of the people sheet: add people, who's waiting, who's being rung. */
@Composable
internal fun PeopleExtras(st: CallUiState, client: CallClient, onAdd: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val k = rememberDK()
    if (k != null) {
        @Composable
        fun person(name: String, meta: String, actions: @Composable RowScope.() -> Unit) {
            Row(Modifier.fillMaxWidth().bTop(1.dp, k.t.line).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    DText(name, 13.5f, k.fg, family = k.family, maxLines = 1)
                    DText(meta, 12f, k.dim, family = k.family, maxLines = 1)
                }
                actions()
            }
        }
        Column(Modifier.fillMaxWidth()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                DesignButton(k, "add people", onAdd)
                DesignButton(k, "share link", { shareCallLink(context, client.joinLink, st.title) }, primary = false)
            }
            if (st.isHost && st.waiting.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DText("# waiting to join (${st.waiting.size})", 12.5f, k.dim, Modifier.weight(1f), weight = 700, family = k.family)
                    if (st.waiting.size > 1) ShellAction(k, "admit all", { st.waiting.forEach { client.admit(it.id) } }, strong = true)
                }
                st.waiting.forEach { w ->
                    person(w.name, if (w.guest) "guest" else w.email) {
                        ShellAction(k, "deny", { client.deny(w.id) })
                        ShellAction(k, "admit", { client.admit(w.id) }, strong = true)
                    }
                }
            }
            val rung = st.rings.flatMap { r -> r.to.filter { it.state != "joined" }.map { r to it } }
            if (rung.isNotEmpty()) {
                DText("# called", 12.5f, k.dim, Modifier.padding(top = 10.dp, bottom = 4.dp), weight = 700, family = k.family)
                rung.forEach { (r, p) ->
                    person(p.name, ringStateText(p.state).lowercase()) {
                        if (p.state == "ringing") ShellAction(k, "stop", { scope.launch { runCatching { client.cancelRing(r.id) } } }, strong = true)
                        else if (p.state in setOf("declined", "missed", "cancelled")) ShellAction(k, "ring again", { scope.launch { runCatching { client.ring(listOf(p.sub)) } } }, strong = true)
                    }
                }
            }
            Box(Modifier.padding(top = 10.dp, bottom = 4.dp).fillMaxWidth().height(1.dp).background(k.t.line))
        }
        return
    }
    Column(Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
            Button(onAdd) { Icon(Icons.Rounded.PersonAdd, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Add people") }
            OutlinedButton({ shareCallLink(context, client.joinLink, st.title) }) { Icon(Icons.Rounded.Share, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Share link") }
        }
        if (st.isHost && st.waiting.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp)) {
                Text("Waiting to join (${st.waiting.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (st.waiting.size > 1) `in`.devh.mail.ui.design.DevmailTextButton({ st.waiting.forEach { client.admit(it.id) } }) { Text("Admit all") }
            }
            st.waiting.forEach { w ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    AvatarCircle(photoUrl = null, displayName = w.name, size = 36.dp, textStyle = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(w.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (w.guest) "Guest" else w.email, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    `in`.devh.mail.ui.design.DevmailTextButton({ client.deny(w.id) }) { Text("Deny") }
                    FilledTonalButton({ client.admit(w.id) }) { Text("Admit") }
                }
            }
        }
        val rung = st.rings.flatMap { r -> r.to.filter { it.state != "joined" }.map { r to it } }
        if (rung.isNotEmpty()) {
            Text("Called", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
            rung.forEach { (r, p) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    AvatarCircle(photoUrl = null, displayName = p.name, size = 36.dp, textStyle = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(ringStateText(p.state), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (p.state == "ringing") `in`.devh.mail.ui.design.DevmailTextButton({ scope.launch { runCatching { client.cancelRing(r.id) } } }) { Text("Stop") }
                    else if (p.state in setOf("declined", "missed", "cancelled")) `in`.devh.mail.ui.design.DevmailTextButton({ scope.launch { runCatching { client.ring(listOf(p.sub)) } } }) { Text("Ring again") }
                }
            }
        }
        HorizontalDivider(Modifier.padding(top = 10.dp, bottom = 4.dp))
    }
}

internal fun shareCallLink(context: Context, link: String, title: String) {
    context.startActivity(
        Intent.createChooser(
            Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, title.ifBlank { "devh call" })
                .putExtra(Intent.EXTRA_TEXT, "Join ${if (title.isBlank()) "my call" else "\"$title\""} on devh: $link"),
            "Invite to the call"
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}

/** Search people across devh and ring them into the call. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddPeopleSheet(st: CallUiState, client: CallClient, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var q by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<OrgMember>>(emptyList()) }
    var busy by remember { mutableStateOf<String?>(null) }
    var msg by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(q) {
        delay(250)
        results = runCatching { client.api.people(q.trim()) }.getOrDefault(emptyList())
    }
    val inCall = st.peers.map { it.name }.toSet()
    val ringing = st.rings.flatMap { r -> r.to.filter { it.state == "ringing" }.map { it.sub } }.toSet()
    fun ring(who: String, label: String) {
        busy = who
        scope.launch {
            runCatching { client.ring(listOf(who)) }
                .fold({ msg = "Ringing $label" }, { msg = if ((it as? CallsApiException)?.status == 403) "Only hosts can call people who aren't in this room" else it.message ?: "Couldn't ring $label" })
            busy = null
        }
    }
    `in`.devh.mail.ui.design.DevmailSheet(onDismissRequest = onDismiss, fullHeight = true) {
        val k = rememberDK()
        if (k != null) {
            Column(Modifier.fillMaxWidth().imePadding().heightIn(min = 360.dp, max = 600.dp)) {
                DText("# add people", 15f, k.fg, weight = 800, family = k.family)
                ShellInput(k, "name or email", q, { q = it })
                msg?.let { DText("> $it", 12.5f, k.fg, Modifier.padding(top = 6.dp), weight = 700, family = k.family) }
                LazyColumn(Modifier.weight(1f).padding(top = 8.dp)) {
                    val email = q.trim()
                    if (email.contains("@") && results.none { it.email.equals(email, true) }) item {
                        DesignRow(k, "call $email", { if (busy == null) ring(email, email) }, detail = if (busy == email) "ringing…" else "they get a ring if they use devh")
                    }
                    items(results, key = { it.sub }) { p ->
                        val state = when {
                            busy == p.sub -> "ringing…"
                            p.name in inCall -> "in call"
                            p.sub in ringing -> "ringing…"
                            else -> null
                        }
                        Row(Modifier.fillMaxWidth().bTop(1.dp, k.t.line).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                DText(p.name, 13.5f, k.fg, family = k.family, maxLines = 1)
                                DText(p.email, 12f, k.dim, family = k.family, maxLines = 1)
                            }
                            if (state != null) DText(state, 12.5f, k.dim, family = k.family)
                            else ShellAction(k, "ring", { ring(p.sub, p.name) }, strong = true, enabled = busy == null)
                        }
                    }
                    if (results.isEmpty() && !email.contains("@")) item { DText(if (q.isBlank()) "# type a name or an email address" else "# nobody found", 12.5f, k.dim, Modifier.padding(vertical = 12.dp), family = k.family) }
                }
            }
            return@DevmailSheet
        }
        Column(Modifier.fillMaxWidth().imePadding().padding(horizontal = 16.dp).heightIn(min = 360.dp, max = 600.dp)) {
            Text("Add people", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Name or email") }, leadingIcon = { Icon(Icons.Rounded.Search, null) }, shape = RoundedCornerShape(16.dp))
            msg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp)) }
            LazyColumn(Modifier.weight(1f).padding(top = 8.dp)) {
                val email = q.trim()
                if (email.contains("@") && results.none { it.email.equals(email, true) }) item {
                    ListItem(
                        headlineContent = { Text("Call $email") },
                        supportingContent = { Text("They'll get a ring if they use devh") },
                        leadingContent = { Icon(Icons.Rounded.AlternateEmail, null) },
                        trailingContent = { if (busy == email) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) },
                        modifier = Modifier.clickable(enabled = busy == null) { ring(email, email) }
                    )
                }
                items(results, key = { it.sub }) { p ->
                    val here = p.name in inCall
                    ListItem(
                        headlineContent = { Text(p.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text(p.email, maxLines = 1) },
                        leadingContent = { AvatarCircle(photoUrl = null, displayName = p.name, size = 40.dp, textStyle = MaterialTheme.typography.titleSmall) },
                        trailingContent = {
                            when {
                                busy == p.sub -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                here -> Text("In call", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                p.sub in ringing -> Text("Ringing…", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                else -> FilledTonalButton({ ring(p.sub, p.name) }, enabled = busy == null) { Icon(Icons.Rounded.Call, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("Ring") }
                            }
                        }
                    )
                }
                if (results.isEmpty() && !email.contains("@")) item { Text(if (q.isBlank()) "Type a name or an email address" else "Nobody found", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(12.dp)) }
            }
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

/** Where sound goes, and "Disconnect audio" (hear nothing, send nothing, stay in the call). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AudioSheet(st: CallUiState, client: CallClient, onDismiss: () -> Unit) {
    val routes = remember { client.media.availableRoutes() }
    `in`.devh.mail.ui.design.DevmailSheet(onDismissRequest = onDismiss) {
        val k = rememberDK()
        if (k != null) {
            DText("# audio", 15f, k.fg, Modifier.padding(vertical = 8.dp), weight = 800, family = k.family)
            routes.forEach { r ->
                DesignRow(k, when (r) { AudioRoute.Speaker -> "speaker"; AudioRoute.Earpiece -> "phone"; AudioRoute.Bluetooth -> "bluetooth" },
                    { client.setRoute(r); if (st.deaf) client.setDeaf(false); onDismiss() }, selected = st.route == r && !st.deaf)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(k.t.line))
            DesignRow(k, if (st.deaf) "reconnect audio" else "disconnect audio", { client.setDeaf(!st.deaf); onDismiss() },
                detail = if (st.deaf) "hear the call and use your mic again" else "hear and send nothing. you stay in the call.", destructive = !st.deaf)
            return@DevmailSheet
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            Text("Audio", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 6.dp))
            routes.forEach { r ->
                ListItem(
                    headlineContent = { Text(when (r) { AudioRoute.Speaker -> "Speaker"; AudioRoute.Earpiece -> "Phone"; AudioRoute.Bluetooth -> "Bluetooth" }) },
                    leadingContent = { Icon(when (r) { AudioRoute.Speaker -> Icons.AutoMirrored.Rounded.VolumeUp; AudioRoute.Earpiece -> Icons.Rounded.Phone; AudioRoute.Bluetooth -> Icons.Rounded.Bluetooth }, null) },
                    trailingContent = { if (st.route == r && !st.deaf) Icon(Icons.Rounded.Check, "Selected", tint = MaterialTheme.colorScheme.primary) },
                    modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable { client.setRoute(r); if (st.deaf) client.setDeaf(false); onDismiss() }
                )
            }
            HorizontalDivider(Modifier.padding(vertical = 6.dp))
            ListItem(
                headlineContent = { Text(if (st.deaf) "Reconnect audio" else "Disconnect audio", color = if (st.deaf) MaterialTheme.colorScheme.primary else RED) },
                supportingContent = { Text(if (st.deaf) "Hear the call and use your mic again" else "Hear nothing and send nothing. You stay in the call.") },
                leadingContent = { Icon(if (st.deaf) Icons.Rounded.Headset else Icons.Rounded.HeadsetOff, null, tint = if (st.deaf) MaterialTheme.colorScheme.primary else RED) },
                modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable { client.setDeaf(!st.deaf); onDismiss() }
            )
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}
