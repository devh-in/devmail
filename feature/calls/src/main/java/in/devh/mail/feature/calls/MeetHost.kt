@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package `in`.devh.mail.feature.calls

import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MoreVert
import `in`.devh.mail.ui.design.dSurface
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import `in`.devh.mail.ui.design.expressiveClick
import `in`.devh.mail.ui.design.reveal
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val CALL_LINK = Regex("""calls\.devh\.in/([cj])/([A-Za-z0-9-]+)(?:#([A-Za-z0-9-]+))?""")

internal sealed interface Route {
    data object Home : Route
    data class Room(val id: String) : Route
    data class Lobby(val code: String, val title: String, val guestPin: String? = null) : Route
}

internal fun fmtWhen(iso: String): String = runCatching {
    OffsetDateTime.parse(iso).atZoneSameInstant(java.time.ZoneId.systemDefault())
        .format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT))
}.getOrDefault(iso)

/**
 * The Meet tab: devh sign-in (silent, with the mail password), rooms, scheduling, lobby and the call.
 * [accountKey] scopes the stored tokens to one mail account.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeetHost(accountKey: String, credentials: DevhCredentials, startLink: String?, onBack: () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { MeetHostContent(accountKey, credentials, startLink, onBack) }
}

/** Polls rooms for the meeting to show on the inbox. Null when signed out, offline or nothing is scheduled. */
@Composable
fun rememberMeetingPeek(accountKey: String?, credentials: DevhCredentials?): State<`in`.devh.mail.model.MeetingPeek?> {
    val context = LocalContext.current
    val out = remember { mutableStateOf<`in`.devh.mail.model.MeetingPeek?>(null) }
    LaunchedEffect(accountKey) {
        if (accountKey == null || credentials == null) { out.value = null; return@LaunchedEffect }
        val api = CallsApi(DevhSession.of(context.applicationContext, accountKey, credentials))
        while (true) {
            out.value = runCatching {
                val rooms = api.rooms()
                val now = System.currentTimeMillis()
                fun start(r: RoomSummary) = r.next?.startsAt?.let { runCatching { OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() }
                val pick = rooms.firstOrNull { it.live > 0 }
                    ?: rooms.mapNotNull { r -> start(r)?.takeIf { it > now - 15 * 60_000 }?.let { r to it } }.minByOrNull { it.second }?.first
                pick?.let { `in`.devh.mail.model.MeetingPeek(it.next?.title?.ifBlank { null } ?: it.title, it.code, start(it), it.next?.durationMin ?: 0, it.live, it.members) }
            }.getOrNull()
            kotlinx.coroutines.delay(60_000)
        }
    }
    return out
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MeetHostContent(accountKey: String, credentials: DevhCredentials, startLink: String?, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val session = remember(accountKey) { DevhSession.of(context, accountKey, credentials) }
    val api = remember(session) { CallsApi(session) }
    var user by remember { mutableStateOf<DevhUser?>(null) }
    var authError by remember { mutableStateOf<String?>(null) }
    var route by remember { mutableStateOf<Route>(Route.Home) }
    var reload by remember { mutableIntStateOf(0) }
    var toast by remember { mutableStateOf<String?>(null) }

    val activeCall by CallManager.active.collectAsState()
    val inPip by CallManager.inPip.collectAsState()

    LaunchedEffect(session, reload) {
        authError = null; user = session.cachedUser
        // Offline with a saved sign-in: stay on what we have rather than showing a sign-in error.
        runCatching { session.me() }.fold({ user = it }, { if (user == null || it is DevhAuthException) authError = (it as? DevhAuthException)?.message ?: it.message ?: "Couldn't sign in" })
    }

    // Join links opened from mail or the browser.
    LaunchedEffect(user, startLink) {
        if (user == null || startLink == null || activeCall != null) return@LaunchedEffect
        val m = CALL_LINK.find(startLink) ?: return@LaunchedEffect
        val kind = m.groupValues[1]; val code = m.groupValues[2]; val pin = m.groupValues[3].takeIf { it.isNotEmpty() }
        CallDeepLinks.pending.value = null
        if (kind == "j" && pin != null) {
            runCatching { api.guestEnter(code, pin) }.fold({ route = Route.Lobby(code, it.title, guestPin = pin) }, { toast = it.message })
        } else route = Route.Lobby(code, "")
    }

    // The call itself is drawn by CallOverlay at the app's root, over every screen.
    var before by remember { mutableStateOf<Route>(Route.Home) }
    LaunchedEffect(route) { if (route !is Route.Lobby) before = route }
    var newMeeting by remember { mutableStateOf(false) }
    if (newMeeting) NewMeetingSheet(api, onDismiss = { newMeeting = false }, onStart = { code, title -> newMeeting = false; route = Route.Lobby(code, title) }, onOpenRoom = { id -> newMeeting = false; route = Route.Room(id) })

    val topLevel = `in`.devh.mail.ui.design.LocalTopLevel.current
    LaunchedEffect(route is Route.Home) { topLevel?.setBarsHidden(route !is Route.Home) }
    DisposableEffect(topLevel) { onDispose { topLevel?.setBarsHidden(false) } }
    when (val r = route) {
        is Route.Lobby -> `in`.devh.mail.ui.design.PredictiveBackPage(onBack = { route = Route.Home }) { LobbyScreen(api, r, onBack = { route = before }, onJoined = { route = before }) }
        is Route.Room -> `in`.devh.mail.ui.design.PredictiveBackPage(onBack = { route = Route.Home }) { RoomDetailScreen(api, r.id, onBack = { route = Route.Home }, onJoin = { code, title -> route = Route.Lobby(code, title) }) }
        Route.Home -> if (`in`.devh.mail.ui.design.LocalDesignStyle.current != `in`.devh.mail.ui.design.DesignStyle.MATERIAL && (user == null || authError != null)) {
            val k = `in`.devh.mail.ui.design.rememberDK()!!
            `in`.devh.mail.ui.design.DesignPage(k, "Meet", onBack) {
                if (authError != null) `in`.devh.mail.ui.design.DesignMessage(k, "Couldn't sign in to devh", authError + "\nIf you changed your mail password, remove and re-add the account.", "Try again", { reload++ })
                else `in`.devh.mail.ui.design.DesignLoading(k, "Connecting")
            }
        } else if (`in`.devh.mail.ui.design.LocalDesignStyle.current != `in`.devh.mail.ui.design.DesignStyle.MATERIAL) {
            DesignMeetHomeHost(api, reload, user, session, onBack, onRoom = { route = Route.Room(it.id) }, onJoin = { code, title -> route = Route.Lobby(code, title) }, onNew = { newMeeting = true }, onSignOut = { scope.launch { session.signOut(); user = null; authError = "Signed out of devh Meet." } }, onOrg = { session.setActiveOrg(it); reload++ })
        } else Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0.dp),
            topBar = {
                val topLevel = `in`.devh.mail.ui.design.LocalTopLevel.current
                `in`.devh.mail.ui.design.TopLevelHeader("Meet", onBack = if (topLevel == null) onBack else null) {
                    val u = user
                    if (u != null && u.orgs.size > 1) OrgPicker(u, session.activeOrg ?: u.orgs.first().id) { session.setActiveOrg(it); reload++ }
                    if (u != null) {
                        var more by remember { mutableStateOf(false) }
                        Box {
                            IconButton({ more = true }) { Icon(Icons.Rounded.MoreVert, "More") }
                            `in`.devh.mail.ui.design.DevmailMenu(more, { more = false }) {
                                DropdownMenuItem({ Text("Sign out of devh Meet") }, leadingIcon = { Icon(Icons.Rounded.Logout, null) },
                                    onClick = { more = false; scope.launch { session.signOut(); user = null; authError = "Signed out of devh Meet." } })
                            }
                        }
                    }
                }
            },
            snackbarHost = { toast?.let { Snackbar(Modifier.padding(12.dp), action = { `in`.devh.mail.ui.design.DevmailTextButton({ toast = null }) { Text("OK") } }) { Text(it) } } }
        ) { pad ->
            Box(Modifier.fillMaxSize().padding(pad)) {
                when {
                    authError != null -> Column(Modifier.align(Alignment.Center).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.LockPerson, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(12.dp))
                        Text("Couldn't sign in to devh", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Text(authError!!, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                        Text("If you changed your mail password, remove and re-add the account.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(16.dp))
                        Button(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = { reload++ }) { Text("Try again") }
                    }
                    user == null -> `in`.devh.mail.ui.design.DevhLoading(Modifier.align(Alignment.Center))
                    else -> MeetHome(
                        api, reload,
                        onOpenRoom = { route = Route.Room(it.id) },
                        onJoin = { code, title -> route = Route.Lobby(code, title) },
                        onNew = { newMeeting = true },
                        onError = { toast = it }
                    )
                }
            }
        }
    }
}

@Composable
private fun OrgPicker(user: DevhUser, active: String, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = { open = true }) { Text(active) }
    `in`.devh.mail.ui.design.DevmailMenu(open, { open = false }) {
        user.orgs.forEach { o -> DropdownMenuItem({ Text(o.id + if (o.owner) " (owner)" else "") }, onClick = { open = false; onPick(o.id) }) }
    }
}

@Composable
private fun MeetHome(api: CallsApi, reloadKey: Int, onOpenRoom: (RoomSummary) -> Unit, onJoin: (String, String) -> Unit, onNew: () -> Unit, onError: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var rooms by remember { mutableStateOf<List<RoomSummary>?>(null) }
    var code by remember { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(reloadKey) {
        if (rooms == null) api.session.cached { api.rooms() }?.let { rooms = it }
        while (true) {
            runCatching { api.rooms() }.fold({ rooms = it; loadError = null }, { loadError = it.message })
            kotlinx.coroutines.delay(15_000)
        }
    }

    var joinOpen by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    fun startOf(r: RoomSummary) = r.next?.startsAt?.let { runCatching { OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp + `in`.devh.mail.ui.design.LocalBarInset.current), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilledTonalButton(onClick = onNew, enabled = !creating, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).height(56.dp)) {
                    Icon(Icons.Rounded.VideoCall, null); Spacer(Modifier.width(8.dp)); Text("New meeting", maxLines = 1)
                }
                OutlinedButton(onClick = { joinOpen = true }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).height(56.dp)) {
                    Icon(Icons.Rounded.Keyboard, null); Spacer(Modifier.width(8.dp)); Text("Join a meeting", maxLines = 1)
                }
            }
            loadError?.let { Text(it, color = c.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 8.dp)) }
        }
        val list = rooms
        when {
            list == null -> item { `in`.devh.mail.ui.design.DevhLoading(Modifier.fillMaxWidth().padding(24.dp)) }
            else -> {
                val scheduled = list.filter { startOf(it) != null }.sortedBy { startOf(it) }
                if (scheduled.isNotEmpty()) {
                    item { MeetSection("Scheduled") }
                    itemsIndexed(scheduled, key = { _, r -> "s" + r.id }) { i, r ->
                        MeetCard(i, scheduled.size, onClick = { onOpenRoom(r) }, icon = Icons.Rounded.Event,
                            title = r.next?.title?.ifBlank { null } ?: r.title,
                            sub = fmtWhen(r.next!!.startsAt) + (r.next.durationMin.takeIf { it > 0 }?.let { " · $it min" } ?: "") + " · " + r.title,
                            live = r.live, onJoin = { onJoin(r.code, r.title) })
                    }
                }
                item { MeetSection("Your rooms") }
                if (list.isEmpty()) item {
                    Text("No rooms yet. Start a new meeting, or join one with a code.", color = c.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(8.dp))
                }
                itemsIndexed(list, key = { _, r -> "r" + r.id }) { i, r ->
                    MeetCard(i, list.size, onClick = { onOpenRoom(r) }, icon = Icons.Rounded.Groups, title = r.title,
                        sub = r.code + when (r.members) { 0 -> ""; 1 -> " · 1 member"; else -> " · ${r.members} members" },
                        live = r.live, onJoin = { onJoin(r.code, r.title) })
                }
            }
        }
    }
    if (joinOpen) {
        var code by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { joinOpen = false },
            icon = { Icon(Icons.Rounded.Keyboard, null) },
            title = { Text("Join a meeting") },
            text = {
                OutlinedTextField(code, { code = it }, singleLine = true, label = { Text("Meeting code or link") }, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                Button(enabled = code.isNotBlank(), onClick = {
                    joinOpen = false
                    val m = CALL_LINK.find(code)
                    onJoin(m?.groupValues?.get(2) ?: code.trim().lowercase().replace(" ", ""), "")
                }) { Text("Join") }
            },
            dismissButton = { `in`.devh.mail.ui.design.DevmailTextButton({ joinOpen = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun MeetSection(t: String) = Text(t, style = MaterialTheme.typography.titleSmallEmphasized, color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(start = 8.dp, top = 16.dp, bottom = 8.dp))

/** One card of a grouped list: big corners on the group's outer ends, small ones between. */
@Composable
private fun MeetCard(index: Int, count: Int, onClick: () -> Unit, icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, live: Int, onJoin: () -> Unit) {
    val shape = `in`.devh.mail.ui.design.groupShape(index, count)
    val c = MaterialTheme.colorScheme
    Surface(
        shape = shape, color = c.surfaceContainer, contentColor = c.onSurface,
        modifier = Modifier.fillMaxWidth().reveal(index, title).then(Modifier.expressiveClick(shape, onClick = onClick)),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(`in`.devh.mail.ui.design.DevhShapes.avatar).background(c.secondaryContainer), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = c.onSecondaryContainer)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(sub, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (live > 0) {
                Surface(shape = CircleShape, color = c.errorContainer, contentColor = c.onErrorContainer, modifier = Modifier.padding(start = 8.dp)) {
                    Text("$live live", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                }
            }
            Spacer(Modifier.width(8.dp))
            FilledTonalButton(onClick = onJoin, shapes = ButtonDefaults.shapes(), contentPadding = PaddingValues(horizontal = 16.dp)) { Text("Join") }
        }
    }
}

// ── lobby ───────────────────────────────────────────────────────────────────

@Composable
private fun LobbyScreen(api: CallsApi, route: Route.Lobby, onBack: () -> Unit, onJoined: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var info by remember { mutableStateOf<JoinInfo?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var mic by remember { mutableStateOf(true) }
    var cam by remember { mutableStateOf(false) }
    var joining by remember { mutableStateOf(false) }
    var handedOver by remember { mutableStateOf(false) }
    val media = remember { LocalMedia(context.applicationContext) }
    var camTrack by remember { mutableStateOf<org.webrtc.VideoTrack?>(null) }
    var routeNow by remember { mutableStateOf(media.route) }
    var camDenied by remember { mutableStateOf(false) }

    DisposableEffect(Unit) { onDispose { if (!handedOver) media.release() } }
    var camMsg by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { media.onCameraError = { camMsg = it } }

    LaunchedEffect(route.code) {
        runCatching { if (route.guestPin != null) api.guestInfo(route.code) else api.joinInfo(route.code) }
            .fold({ info = it }, { error = it.message ?: "Couldn't load this meeting" })
    }

    fun has(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED
    fun startPreview() { if (has(Manifest.permission.CAMERA) && media.startCamera()) { camTrack = media.cameraTrack; cam = true } }

    val perms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { g ->
        if (g[Manifest.permission.RECORD_AUDIO] == false) mic = false
        if (g[Manifest.permission.CAMERA] == false) camDenied = true else if (g[Manifest.permission.CAMERA] == true) startPreview()
    }
    LaunchedEffect(Unit) {
        val need = buildList {
            // The camera stays off until you turn it on: only ask for it then.
            if (!has(Manifest.permission.RECORD_AUDIO)) add(Manifest.permission.RECORD_AUDIO)
            if (android.os.Build.VERSION.SDK_INT >= 31 && !has(Manifest.permission.BLUETOOTH_CONNECT)) add(Manifest.permission.BLUETOOTH_CONNECT)
            if (android.os.Build.VERSION.SDK_INT >= 33 && !has(Manifest.permission.POST_NOTIFICATIONS)) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (need.isNotEmpty()) perms.launch(need.toTypedArray())
    }

    val ds = `in`.devh.mail.ui.design.LocalDesignStyle.current
    val dd = `in`.devh.mail.ui.design.LocalDesignDark.current
    val lobbyBg = MaterialTheme.colorScheme.background
    val dk = `in`.devh.mail.ui.design.rememberDK()
    val doJoin = {
        joining = true
        val i = info
        val client = CallClient(context.applicationContext, api, media, route.code, asGuest = route.guestPin != null, title = i?.title ?: route.title,
            roomId = i?.roomId.orEmpty(), isDirect = i?.kind == "direct", chatConv = i?.chat, peerName = i?.peerName)
        handedOver = true
        CallManager.begin(context.applicationContext, client, micOn = mic && has(Manifest.permission.RECORD_AUDIO), camOn = cam)
        onJoined()
    }
    if (dk != null) {
        val kk = dk
        Column(Modifier.fillMaxSize().background(kk.t.bg).navigationBarsPadding()) {
            `in`.devh.mail.ui.design.DesignHeader(kk, info?.title ?: route.title.ifBlank { "Meeting" }, onBack)
            Box(Modifier.weight(1f).fillMaxWidth().padding(16.dp).dSurface(kk).clip(kk.shape), contentAlignment = Alignment.Center) {
                if (cam && camTrack != null) VideoSurface(camTrack, media.egl, mirror = media.frontCamera, modifier = Modifier.fillMaxSize(), diag = media)
                else `in`.devh.mail.ui.design.DText((info?.you ?: "You").trim().take(1).uppercase().ifBlank { "Y" }, 96f, kk.onSurfaceDim.copy(alpha = .6f), weight = 700, family = kk.family)
                camMsg?.let { `in`.devh.mail.ui.design.DText(it, 13f, kk.fg, Modifier.align(Alignment.TopCenter).padding(12.dp), family = kk.family) }
                if (camDenied) `in`.devh.mail.ui.design.DText("Camera access is off. You can still join with audio.", 13f, kk.onSurfaceDim, Modifier.align(Alignment.BottomCenter).padding(16.dp), family = kk.family)
            }
            error?.let { `in`.devh.mail.ui.design.DText(it, 14f, kk.fg, Modifier.padding(horizontal = 24.dp, vertical = 4.dp), family = kk.family) }
            info?.let {
                `in`.devh.mail.ui.design.DText(
                    if (it.live > 0) "${it.live} ${if (it.live == 1) "person is" else "people are"} in the call" else "Nobody else is here yet",
                    14f, kk.dim, Modifier.padding(horizontal = 24.dp, vertical = 4.dp), family = kk.family
                )
            }
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                `in`.devh.mail.ui.design.DesignIconButton(kk, { mic = !mic }, on = mic, label = "Microphone") { c -> Icon(if (mic) Icons.Rounded.Mic else Icons.Rounded.MicOff, null, tint = c) }
                `in`.devh.mail.ui.design.DesignIconButton(kk, {
                    if (cam) { media.stopCamera(); cam = false }
                    else if (has(Manifest.permission.CAMERA)) startPreview()
                    else perms.launch(arrayOf(Manifest.permission.CAMERA))
                }, on = cam, label = "Camera") { c -> Icon(if (cam) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff, null, tint = c) }
                `in`.devh.mail.ui.design.DesignIconButton(kk, { routeNow = media.cycleRoute() }, label = "Audio output") { c -> Icon(when (routeNow) { AudioRoute.Speaker -> Icons.AutoMirrored.Rounded.VolumeUp; AudioRoute.Earpiece -> Icons.Rounded.Phone; AudioRoute.Bluetooth -> Icons.Rounded.Bluetooth }, null, tint = c) }
            }
            `in`.devh.mail.ui.design.DesignButton(kk, "Join now", doJoin, Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(60.dp), enabled = info != null && !joining && error == null)
            Spacer(Modifier.height(16.dp))
        }
        return
    }
    Column(Modifier.fillMaxSize().background(lobbyBg).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = MaterialTheme.colorScheme.onSurface) }
            Text(info?.title ?: route.title.ifBlank { "Meeting" }, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(16.dp).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
            if (cam && camTrack != null) VideoSurface(camTrack, media.egl, mirror = media.frontCamera, modifier = Modifier.fillMaxSize(), diag = media)
            else `in`.devh.mail.ui.components.AvatarCircle(photoUrl = null, displayName = info?.you ?: "You", size = 96.dp, textStyle = MaterialTheme.typography.headlineMedium)
            camMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.align(Alignment.TopCenter).padding(12.dp), style = MaterialTheme.typography.bodySmall) }
            if (camDenied) Text("Camera access is off. You can still join with audio.", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f), modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp), style = MaterialTheme.typography.bodySmall)
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 24.dp), style = MaterialTheme.typography.bodyMedium) }
        info?.let {
            Text(
                if (it.live > 0) "${it.live} ${if (it.live == 1) "person is" else "people are"} in the call" else "Nobody else is here yet",
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f), modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
            )
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            LobbyButton(if (mic) Icons.Rounded.Mic else Icons.Rounded.MicOff, mic) { mic = !mic }
            LobbyButton(if (cam) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff, cam) {
                if (cam) { media.stopCamera(); cam = false }
                else if (has(Manifest.permission.CAMERA)) startPreview()
                else perms.launch(arrayOf(Manifest.permission.CAMERA))
            }
            LobbyButton(when (routeNow) { AudioRoute.Speaker -> Icons.AutoMirrored.Rounded.VolumeUp; AudioRoute.Earpiece -> Icons.Rounded.Phone; AudioRoute.Bluetooth -> Icons.Rounded.Bluetooth }, true) { routeNow = media.cycleRoute() }
        }
        Button(
            onClick = doJoin,
            enabled = info != null && !joining && error == null,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(60.dp)
        ) { Text("Join now", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun LobbyButton(icon: androidx.compose.ui.graphics.vector.ImageVector, on: Boolean, onClick: () -> Unit) {
    FilledIconButton(
        shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = onClick, modifier = Modifier.size(56.dp),
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = if (on) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer, contentColor = if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer)
    ) { Icon(icon, null) }
}




/** Design versions of the Meet home: same data and actions as [MeetHome], different skin. */
@Composable
private fun DesignMeetHomeHost(
    api: CallsApi, reload: Int, user: DevhUser?, session: DevhSession, onBack: () -> Unit,
    onRoom: (RoomSummary) -> Unit, onJoin: (String, String) -> Unit, onNew: () -> Unit, onSignOut: () -> Unit, onOrg: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var rooms by remember { mutableStateOf<List<RoomSummary>?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    LaunchedEffect(reload) {
        if (rooms == null) api.session.cached { api.rooms() }?.let { rooms = it }
        while (true) {
            runCatching { api.rooms() }.fold({ rooms = it; loadError = null }, { loadError = it.message })
            kotlinx.coroutines.delay(15_000)
        }
    }
    DesignMeetHome(
        `in`.devh.mail.ui.design.LocalDesignStyle.current,
        MeetHomeModel(
            rooms = rooms, loadError = loadError, creating = creating,
            onNew = onNew,
            onJoinCode = { raw -> val m = CALL_LINK.find(raw); onJoin(m?.groupValues?.get(2) ?: raw.trim().lowercase().replace(" ", ""), "") },
            onOpenRoom = onRoom, onJoinRoom = { onJoin(it.code, it.title) }, onBack = onBack,
            org = { if (user != null && user.orgs.size > 1) OrgPicker(user, session.activeOrg ?: user.orgs.first().id, onOrg) },
            onSignOut = onSignOut,
        )
    )
}
