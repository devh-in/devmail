package `in`.devh.mail.feature.calls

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
    val ds = `in`.devh.mail.ui.design.LocalDesignStyle.current
    val dd = `in`.devh.mail.ui.design.LocalDesignDark.current
    val light = ds != `in`.devh.mail.ui.design.DesignStyle.MATERIAL && !dd
    `in`.devh.mail.ui.theme.DevmailTheme(themeMode = if (light) "LIGHT" else "DARK", designStyle = ds) { MeetHostContent(accountKey, credentials, startLink, onBack) }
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
        authError = null; user = null
        runCatching { session.me() }.fold({ user = it }, { authError = (it as? DevhAuthException)?.message ?: it.message ?: "Couldn't sign in" })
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

    // An active call always owns the screen.
    activeCall?.let { c ->
        BackHandler { onBack() } // minimise: the call keeps running, the in-call bar brings you back
        `in`.devh.mail.ui.theme.DevmailTheme(themeMode = "DARK", designStyle = `in`.devh.mail.ui.design.LocalDesignStyle.current) { CallScreen(c, inPip, onMinimize = onBack) { CallManager.end(context); route = Route.Home } }
        return
    }

    BackHandler(enabled = route != Route.Home) { route = if (route is Route.Lobby && (route as Route.Lobby).guestPin == null) Route.Home else Route.Home }

    when (val r = route) {
        is Route.Lobby -> LobbyScreen(api, r, onBack = { route = Route.Home })
        is Route.Room -> RoomDetailScreen(api, r.id, onBack = { route = Route.Home }, onJoin = { code, title -> route = Route.Lobby(code, title) })
        Route.Home -> if (`in`.devh.mail.ui.design.LocalDesignStyle.current != `in`.devh.mail.ui.design.DesignStyle.MATERIAL && (user == null || authError != null)) {
            val k = `in`.devh.mail.ui.design.rememberDK()!!
            `in`.devh.mail.ui.design.DesignPage(k, "Meet", onBack) {
                if (authError != null) `in`.devh.mail.ui.design.DesignMessage(k, "Couldn't sign in to devh", authError + "\nIf you changed your mail password, remove and re-add the account.", "Try again", { reload++ })
                else `in`.devh.mail.ui.design.DesignLoading(k, "Connecting")
            }
        } else if (`in`.devh.mail.ui.design.LocalDesignStyle.current != `in`.devh.mail.ui.design.DesignStyle.MATERIAL) {
            DesignMeetHomeHost(api, reload, user, session, onBack, onRoom = { route = Route.Room(it.id) }, onJoin = { code, title -> route = Route.Lobby(code, title) }, onSignOut = { scope.launch { session.signOut(); user = null; authError = "Signed out of devh Meet." } }, onOrg = { session.setActiveOrg(it); reload++ })
        } else Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                    Spacer(Modifier.width(4.dp))
                    `in`.devh.mail.ui.components.OverprintText("Meet", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
                    val u = user
                    if (u != null && u.orgs.size > 1) OrgPicker(u, session.activeOrg ?: u.orgs.first().id) { session.setActiveOrg(it); reload++ }
                    if (u != null) IconButton(onClick = { scope.launch { session.signOut(); user = null; authError = "Signed out of devh Meet."; } }) {
                        Icon(Icons.Rounded.Logout, "Sign out of devh Meet")
                    }
                }
            },
            snackbarHost = { toast?.let { Snackbar(Modifier.padding(12.dp), action = { TextButton({ toast = null }) { Text("OK") } }) { Text(it) } } }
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
                        Button(onClick = { reload++ }) { Text("Try again") }
                    }
                    user == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    else -> MeetHome(
                        api, reload,
                        onOpenRoom = { route = Route.Room(it.id) },
                        onJoin = { code, title -> route = Route.Lobby(code, title) },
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
    TextButton(onClick = { open = true }) { Text(active) }
    `in`.devh.mail.ui.design.DevmailMenu(open, { open = false }) {
        user.orgs.forEach { o -> DropdownMenuItem({ Text(o.id + if (o.owner) " (owner)" else "") }, onClick = { open = false; onPick(o.id) }) }
    }
}

@Composable
private fun MeetHome(api: CallsApi, reloadKey: Int, onOpenRoom: (RoomSummary) -> Unit, onJoin: (String, String) -> Unit, onError: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var rooms by remember { mutableStateOf<List<RoomSummary>?>(null) }
    var code by remember { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(reloadKey) {
        while (true) {
            runCatching { api.rooms() }.fold({ rooms = it; loadError = null }, { loadError = it.message })
            kotlinx.coroutines.delay(15_000)
        }
    }

    val ink = `in`.devh.mail.ui.theme.DevmailTheme.extendedColors
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Surface(shape = RoundedCornerShape(20.dp), color = ink.ink, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    Text("Start or join a call", style = MaterialTheme.typography.headlineSmall, color = ink.onInk)
                    Spacer(Modifier.height(4.dp))
                    Text("Instant rooms for your team, no install needed.", style = MaterialTheme.typography.bodyMedium, color = ink.onInk.copy(alpha = 0.66f))
                    Spacer(Modifier.height(18.dp))
                    Button(
                        onClick = {
                            creating = true
                            scope.launch {
                                runCatching { api.createRoom("Meeting", access = "invited") }
                                    .onSuccess { onJoin(it.code, it.title); rooms = listOf(it) + (rooms ?: emptyList()) }
                                    .onFailure { onError(it.message ?: "Couldn't create the meeting") }
                                creating = false
                            }
                        },
                        enabled = !creating, shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ink.highlight, contentColor = ink.onHighlight),
                        modifier = Modifier.fillMaxWidth().height(56.dp)
                    ) { Icon(Icons.Rounded.VideoCall, null); Spacer(Modifier.width(8.dp)); Text("New meeting", fontWeight = FontWeight.SemiBold) }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextField(
                            code, { code = it }, Modifier.weight(1f), singleLine = true, placeholder = { Text("Meeting code or link") },
                            shape = RoundedCornerShape(50),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = ink.onInk.copy(alpha = 0.10f), unfocusedContainerColor = ink.onInk.copy(alpha = 0.10f),
                                focusedTextColor = ink.onInk, unfocusedTextColor = ink.onInk,
                                focusedPlaceholderColor = ink.onInk.copy(alpha = 0.5f), unfocusedPlaceholderColor = ink.onInk.copy(alpha = 0.5f),
                                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, cursorColor = ink.highlight
                            )
                        )
                        Spacer(Modifier.width(10.dp))
                        FilledTonalButton(
                            enabled = code.isNotBlank(), shape = RoundedCornerShape(50),
                            modifier = Modifier.height(56.dp),
                            onClick = {
                                val m = CALL_LINK.find(code)
                                val c = m?.groupValues?.get(2) ?: code.trim().lowercase().replace(" ", "")
                                onJoin(c, "")
                            }
                        ) { Text("Join") }
                    }
                }
            }
            loadError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp)) }
            Spacer(Modifier.height(8.dp))
            Text("Your rooms", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
        }
        val list = rooms
        when {
            list == null -> item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            list.isEmpty() -> item { Text("No rooms yet. Start a new meeting or enter a code above.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            else -> items(list, key = { it.id }) { r ->
                Surface(onClick = { onOpenRoom(r) }, shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLowest, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(r.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${r.code}${if (r.members > 0) " · ${r.members} members" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            r.next?.let { Text("Next: ${fmtWhen(it.startsAt)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary) }
                        }
                        if (r.live > 0) {
                            Surface(shape = CircleShape, color = ink.highlight, contentColor = ink.onHighlight) {
                                Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(7.dp).background(MaterialTheme.colorScheme.tertiary, CircleShape)); Spacer(Modifier.width(6.dp))
                                    Text("${r.live} live", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                        }
                        FilledTonalButton(onClick = { onJoin(r.code, r.title) }, shape = RoundedCornerShape(50)) { Text("Join") }
                    }
                }
            }
        }
    }
}

// ── lobby ───────────────────────────────────────────────────────────────────

@Composable
private fun LobbyScreen(api: CallsApi, route: Route.Lobby, onBack: () -> Unit) {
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
        if (g[Manifest.permission.CAMERA] == false) camDenied = true else startPreview()
    }
    LaunchedEffect(Unit) {
        val need = buildList {
            if (!has(Manifest.permission.RECORD_AUDIO)) add(Manifest.permission.RECORD_AUDIO)
            if (!has(Manifest.permission.CAMERA)) add(Manifest.permission.CAMERA)
            if (android.os.Build.VERSION.SDK_INT >= 31 && !has(Manifest.permission.BLUETOOTH_CONNECT)) add(Manifest.permission.BLUETOOTH_CONNECT)
            if (android.os.Build.VERSION.SDK_INT >= 33 && !has(Manifest.permission.POST_NOTIFICATIONS)) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (need.isEmpty()) startPreview() else perms.launch(need.toTypedArray())
    }

    val ds = `in`.devh.mail.ui.design.LocalDesignStyle.current
    val dd = `in`.devh.mail.ui.design.LocalDesignDark.current
    val dtk = remember(ds, dd) { `in`.devh.mail.ui.design.designTokens(ds, dd) }
    val lobbyBg = when (ds) {
        `in`.devh.mail.ui.design.DesignStyle.DAY -> dtk.ev
        `in`.devh.mail.ui.design.DesignStyle.MATERIAL -> MaterialTheme.colorScheme.surfaceContainerLowest
        else -> dtk.bg
    }
    val dk = `in`.devh.mail.ui.design.rememberDK()
    val doJoin = {
        joining = true
        val client = CallClient(context.applicationContext, api, media, route.code, asGuest = route.guestPin != null, title = info?.title ?: route.title)
        handedOver = true
        CallManager.begin(context.applicationContext, client, micOn = mic && has(Manifest.permission.RECORD_AUDIO), camOn = cam)
    }
    if (dk != null) {
        val kk = dk
        Column(Modifier.fillMaxSize().background(kk.t.bg).navigationBarsPadding()) {
            `in`.devh.mail.ui.design.DesignHeader(kk, info?.title ?: route.title.ifBlank { "Meeting" }, onBack)
            Box(Modifier.weight(1f).fillMaxWidth().padding(16.dp).dSurface(kk).clip(kk.shape), contentAlignment = Alignment.Center) {
                if (cam && camTrack != null) VideoSurface(camTrack, media.egl, mirror = media.frontCamera, modifier = Modifier.fillMaxSize(), diag = media)
                else `in`.devh.mail.ui.design.DText((info?.you ?: "You").trim().take(1).uppercase().ifBlank { "Y" }, 96f, kk.onSurfaceDim.copy(alpha = .6f), weight = 700, family = kk.family)
                camMsg?.let { `in`.devh.mail.ui.design.DText(it, 13f, Color(0xFFD92D20), Modifier.align(Alignment.TopCenter).padding(12.dp), family = kk.family) }
                if (camDenied) `in`.devh.mail.ui.design.DText("Camera access is off. You can still join with audio.", 13f, kk.onSurfaceDim, Modifier.align(Alignment.BottomCenter).padding(16.dp), family = kk.family)
            }
            error?.let { `in`.devh.mail.ui.design.DText(it, 14f, Color(0xFFD92D20).let { c -> if (kk.style == `in`.devh.mail.ui.design.DesignStyle.DECK && !kk.t.dark) Color.White else c }, Modifier.padding(horizontal = 24.dp, vertical = 4.dp), family = kk.family) }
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
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = if (ds == `in`.devh.mail.ui.design.DesignStyle.DAY) dtk.evInk else MaterialTheme.colorScheme.onSurface) }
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
            onClick = {
                joining = true
                val client = CallClient(context.applicationContext, api, media, route.code, asGuest = route.guestPin != null, title = info?.title ?: route.title)
                handedOver = true
                CallManager.begin(context.applicationContext, client, micOn = mic && has(Manifest.permission.RECORD_AUDIO), camOn = cam)
            },
            enabled = info != null && !joining && error == null,
            shape = if (ds == `in`.devh.mail.ui.design.DesignStyle.SHELL) RoundedCornerShape(0.dp) else RoundedCornerShape(50),
            colors = when (ds) {
                `in`.devh.mail.ui.design.DesignStyle.MATERIAL -> ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary, contentColor = MaterialTheme.colorScheme.onTertiary)
                `in`.devh.mail.ui.design.DesignStyle.DAY -> ButtonDefaults.buttonColors(containerColor = dtk.evInk, contentColor = dtk.ev)
                `in`.devh.mail.ui.design.DesignStyle.DECK -> ButtonDefaults.buttonColors(containerColor = dtk.onBg, contentColor = dtk.bg)
                else -> ButtonDefaults.buttonColors(containerColor = dtk.acc, contentColor = dtk.accInk)
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(60.dp)
        ) { Text("Join now", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun LobbyButton(icon: androidx.compose.ui.graphics.vector.ImageVector, on: Boolean, onClick: () -> Unit) {
    FilledIconButton(
        onClick = onClick, modifier = Modifier.size(56.dp),
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = if (on) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f) else MaterialTheme.colorScheme.onSurface, contentColor = if (on) MaterialTheme.colorScheme.onSurface else Color.Black)
    ) { Icon(icon, null) }
}




/** Design versions of the Meet home: same data and actions as [MeetHome], different skin. */
@Composable
private fun DesignMeetHomeHost(
    api: CallsApi, reload: Int, user: DevhUser?, session: DevhSession, onBack: () -> Unit,
    onRoom: (RoomSummary) -> Unit, onJoin: (String, String) -> Unit, onSignOut: () -> Unit, onOrg: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var rooms by remember { mutableStateOf<List<RoomSummary>?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    LaunchedEffect(reload) {
        while (true) {
            runCatching { api.rooms() }.fold({ rooms = it; loadError = null }, { loadError = it.message })
            kotlinx.coroutines.delay(15_000)
        }
    }
    DesignMeetHome(
        `in`.devh.mail.ui.design.LocalDesignStyle.current,
        MeetHomeModel(
            rooms = rooms, loadError = loadError, creating = creating,
            onNew = {
                creating = true
                scope.launch {
                    runCatching { api.createRoom("Meeting", access = "invited") }
                        .onSuccess { onJoin(it.code, it.title); rooms = listOf(it) + (rooms ?: emptyList()) }
                        .onFailure { loadError = it.message ?: "Couldn't create the meeting" }
                    creating = false
                }
            },
            onJoinCode = { raw -> val m = CALL_LINK.find(raw); onJoin(m?.groupValues?.get(2) ?: raw.trim().lowercase().replace(" ", ""), "") },
            onOpenRoom = onRoom, onJoinRoom = { onJoin(it.code, it.title) }, onBack = onBack,
            org = { if (user != null && user.orgs.size > 1) OrgPicker(user, session.activeOrg ?: user.orgs.first().id, onOrg) },
            onSignOut = onSignOut,
        )
    )
}
