@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package `in`.devh.mail.feature.calls

import `in`.devh.mail.core.model.Brand

import `in`.devh.mail.ui.design.press
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import `in`.devh.mail.ui.components.AvatarCircle
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RoomDetailScreen(api: CallsApi, roomId: String, onBack: () -> Unit, onJoin: (code: String, title: String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var room by remember { mutableStateOf<RoomDetail?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var dialog by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var chatLog by remember { mutableStateOf<Pair<String, List<Triple<String, String, String>>>?>(null) }

    fun <T> run(block: suspend () -> T, ok: (T) -> Unit = {}) {
        scope.launch { runCatching { block() }.fold({ error = null; ok(it) }, { error = it.message }) }
    }
    LaunchedEffect(roomId) {
        api.session.cached { api.room(roomId) }?.let { room = it }
        run({ api.room(roomId) }) { room = it }
    }

    val r = room
    val isHost = r?.summary?.role == "owner" || r?.summary?.role == "host"

    Scaffold(
        topBar = {
            val dk = `in`.devh.mail.ui.design.rememberDK()
            if (dk != null) `in`.devh.mail.ui.design.DesignHeader(dk, r?.summary?.title ?: "Room", onBack) {
                if (r != null) `in`.devh.mail.ui.design.DText("Share", 14f, dk.fg, androidx.compose.ui.Modifier.press({
                    context.startActivity(Intent.createChooser(
                        Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_SUBJECT, r.summary.title)
                            .putExtra(Intent.EXTRA_TEXT, "Join \"${r.summary.title}\" on devh Meet: ${r.url}"), "Share meeting link"))
                }).padding(10.dp), weight = 700, family = dk.family)
                if (r?.summary?.role == "owner") `in`.devh.mail.ui.design.DText("Delete", 14f, if (`in`.devh.mail.ui.design.isShell) androidx.compose.material3.MaterialTheme.colorScheme.onSurface else androidx.compose.material3.MaterialTheme.colorScheme.error, androidx.compose.ui.Modifier.press({ confirmDelete = true }).padding(10.dp), weight = 700, family = dk.family)
            } else TopAppBar(
                title = { Text(r?.summary?.title ?: "Room", maxLines = 1) },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
                actions = {
                    if (r != null) IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = {
                        context.startActivity(Intent.createChooser(
                            Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_SUBJECT, r.summary.title)
                                .putExtra(Intent.EXTRA_TEXT, "Join \"${r.summary.title}\" on devh Meet: ${r.url}"), "Share meeting link"))
                    }) { Icon(Icons.Rounded.Share, "Share link") }
                    if (r?.summary?.role == "owner") IconButton({ confirmDelete = true }) { Icon(Icons.Rounded.Delete, "Delete room") }
                }
            )
        }
    ) { pad ->
        if (r == null) {
            Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.Center) { if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error) else CircularProgressIndicator() }
            return@Scaffold
        }
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                val dkc = `in`.devh.mail.ui.design.rememberDK()
                Surface(shape = if (dkc != null) dkc.shape else RoundedCornerShape(24.dp), color = if (dkc != null) (if (dkc.sharp) androidx.compose.ui.graphics.Color.Transparent else dkc.surface) else MaterialTheme.colorScheme.surfaceContainer, border = dkc?.takeIf { it.sharp }?.let { androidx.compose.foundation.BorderStroke(1.dp, it.outline) }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp)) {
                        if (r.summary.description.isNotBlank()) { Text(r.summary.description, style = MaterialTheme.typography.bodyMedium); Spacer(Modifier.height(8.dp)) }
                        Text("Meeting ID  ${r.summary.code}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(r.url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(if (r.summary.access == "org") "Everyone in the organization can join" else "Only people you add can join", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        if (dkc != null) `in`.devh.mail.ui.design.DesignButton(dkc, if (r.summary.live > 0) "Join (${r.summary.live} in call)" else "Start meeting", { onJoin(r.summary.code, r.summary.title) }, Modifier.fillMaxWidth())
                        else Button(onClick = { onJoin(r.summary.code, r.summary.title) }, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Videocam, null); Spacer(Modifier.width(8.dp))
                            Text(if (r.summary.live > 0) "Join (${r.summary.live} in call)" else "Start meeting")
                        }
                    }
                }
            }
            error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }

            // ── schedule ──
            item { SectionHeader("Schedule") { if (isHost) SectionAction("schedule", Icons.Rounded.Add) { dialog = "schedule" } } }
            val upcoming = r.meetings.filter { !it.cancelled }
            if (upcoming.isEmpty()) item { Muted("No scheduled meetings") }
            items(upcoming, key = { it.id }) { m ->
                val dk = `in`.devh.mail.ui.design.rememberDK()
                if (dk != null) DRow(dk, m.title.ifBlank { r.summary.title }, "${fmtWhen(m.startsAt)} · ${m.durationMin} min" + if (m.notes.isNotBlank()) "\n${m.notes}" else "", "◷", null) {
                    if (isHost) DAct(dk, "cancel") { run({ api.cancelMeeting(roomId, m.id, notify = true, whenText = fmtWhen(m.startsAt)) }) { room = it } }
                } else ListItem(
                    headlineContent = { Text(m.title.ifBlank { r.summary.title }) },
                    supportingContent = { Text("${fmtWhen(m.startsAt)} · ${m.durationMin} min" + if (m.notes.isNotBlank()) "\n${m.notes}" else "") },
                    leadingContent = { Icon(Icons.Rounded.Event, null) },
                    trailingContent = { if (isHost) IconButton({ run({ api.cancelMeeting(roomId, m.id, notify = true, whenText = fmtWhen(m.startsAt)) }) { room = it } }) { Icon(Icons.Rounded.EventBusy, "Cancel meeting") } }
                )
            }

            // ── people ──
            item { SectionHeader("People (${r.members.size})") { if (isHost) SectionAction("add", Icons.Rounded.PersonAdd) { dialog = "add" } } }
            items(r.members, key = { it.id }) { mem -> MemberRow(mem, isHost, roomId, api, r.url, onUpdate = { room = it }, onError = { error = it }) }

            // ── history ──
            item { SectionHeader("Recent calls") {} }
            if (r.calls.isEmpty()) item { Muted("No calls yet") }
            items(r.calls, key = { it.id }) { c ->
                val dk = `in`.devh.mail.ui.design.rememberDK()
                if (dk != null) DRow(dk, fmtWhen(c.started), "${c.participants.joinToString(", ").ifBlank { "—" }} · peak ${c.peak}", "↺", Modifier.clickable { run({ api.callChat(roomId, c.id) }) { chatLog = fmtWhen(c.started) to it } }) {}
                else ListItem(
                    headlineContent = { Text(fmtWhen(c.started)) },
                    supportingContent = { Text("${c.participants.joinToString(", ").ifBlank { "—" }} · peak ${c.peak}") },
                    leadingContent = { Icon(Icons.Rounded.History, null) },
                    modifier = Modifier.clickable { run({ api.callChat(roomId, c.id) }) { chatLog = fmtWhen(c.started) to it } }
                )
            }
        }
    }

    when (dialog) {
        "add" -> AddMemberDialog(api, r?.members?.mapNotNull { it.sub }?.toSet() ?: emptySet(), onDismiss = { dialog = null }) { f -> run({ f(roomId) }) { room = it; dialog = null } }
        "schedule" -> ScheduleDialog(r?.summary?.title.orEmpty(), onDismiss = { dialog = null }) { title, start, dur, notes, notify ->
            run({ api.createMeeting(roomId, title, start.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME), dur, notes, fmtWhen(start.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)), notify) }) { room = it; dialog = null }
        }
    }
    if (confirmDelete) `in`.devh.mail.ui.design.DevmailAlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete this room?") }, text = { Text("The meeting ID stops working and history is lost.") },
        confirmButton = { `in`.devh.mail.ui.design.DevmailTextButton({ confirmDelete = false; run({ api.deleteRoom(roomId) }) { onBack() } }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { `in`.devh.mail.ui.design.DevmailTextButton({ confirmDelete = false }) { Text("Cancel") } }
    )
    chatLog?.let { (whenText, msgs) ->
        `in`.devh.mail.ui.design.DevmailAlertDialog(
            onDismissRequest = { chatLog = null }, title = { Text("Chat · $whenText") },
            text = { if (msgs.isEmpty()) Text("No messages") else Column { msgs.takeLast(40).forEach { Text("${it.first}: ${it.second}", style = MaterialTheme.typography.bodySmall) } } },
            confirmButton = { `in`.devh.mail.ui.design.DevmailTextButton({ chatLog = null }) { Text("Close") } }
        )
    }
}

@Composable
private fun SectionHeader(text: String, trailing: @Composable () -> Unit) {
    val dk = `in`.devh.mail.ui.design.rememberDK()
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (dk != null) `in`.devh.mail.ui.design.DText(if (dk.style == `in`.devh.mail.ui.design.DesignStyle.SHELL) "# ${text.lowercase()}" else text, if (dk.style == `in`.devh.mail.ui.design.DesignStyle.SHELL) 13f else 18f, if (dk.style == `in`.devh.mail.ui.design.DesignStyle.SHELL) dk.t.acc else dk.fg, Modifier.weight(1f), weight = 800, family = dk.family)
        else Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        trailing()
    }
}


@Composable
private fun MemberMenu(open: Boolean, dismiss: () -> Unit, m: Member, roomId: String, api: CallsApi, url: String, context: android.content.Context, act: (suspend () -> RoomDetail) -> Unit) {
    `in`.devh.mail.ui.design.DevmailMenu(open, dismiss) {
                        DropdownMenuItem({ Text(if (m.role == "host") "Make member" else "Make host") }, onClick = { dismiss(); act { api.setMemberRole(roomId, m.id, if (m.role == "host") "member" else "host") } })
                        if (m.kind == "external") {
                            DropdownMenuItem({ Text("Resend invite") }, onClick = { dismiss(); act { api.inviteMember(roomId, m.id) } })
                            DropdownMenuItem({ Text("New guest code") }, onClick = { dismiss(); act { api.newMemberCode(roomId, m.id) } })
                            m.code?.let { c -> DropdownMenuItem({ Text("Share guest link") }, onClick = {
                                dismiss()
                                val link = "https://calls.${Brand.DOMAIN}/j/${url.substringAfterLast('/')}#$c"
                                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link), "Share guest link"))
                            }) }
                        }
                        DropdownMenuItem({ Text("Remove", color = MaterialTheme.colorScheme.error) }, onClick = { dismiss(); act { api.removeMember(roomId, m.id) } })
                    }
}

@Composable
private fun SectionAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    val dk = `in`.devh.mail.ui.design.rememberDK()
    if (dk == null) `in`.devh.mail.ui.design.DevmailTextButton(onClick) { Icon(icon, null); Text(label.replaceFirstChar { it.uppercase() }) }
    else DAct(dk, if (dk.sharp) ":$label" else "+ ${label.replaceFirstChar { it.uppercase() }}", onClick)
}

@Composable
private fun DAct(dk: `in`.devh.mail.ui.design.DK, label: String, onClick: () -> Unit) {
    `in`.devh.mail.ui.design.DText(label, 13f, dk.t.acc.takeIf { dk.sharp } ?: dk.fg, Modifier.clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 12.dp), weight = 700, family = dk.family)
}

/** One list row in the active design: glyph or initial, title, sub line, trailing actions, hairline under it. */
@Composable
private fun DRow(dk: `in`.devh.mail.ui.design.DK, title: String, sub: String, lead: String, modifier: Modifier?, avatar: Boolean = false, trailing: @Composable RowScope.() -> Unit) {
    val t = dk.t
    Column((modifier ?: Modifier).fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (dk.sharp) `in`.devh.mail.ui.design.DText(if (avatar) ">" else lead, 14f, t.acc, Modifier.width(14.dp), weight = 800, family = dk.family)
            else Box(Modifier.size(38.dp).background(if (avatar) dk.action else t.line, androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
                `in`.devh.mail.ui.design.DText(lead, 15f, if (avatar) dk.onAction else dk.fg, weight = 700, family = dk.family)
            }
            Column(Modifier.weight(1f)) {
                `in`.devh.mail.ui.design.DText(title, 15f, dk.fg, weight = 700, family = dk.family, maxLines = 1)
                `in`.devh.mail.ui.design.DText(sub, 13f, dk.dim, family = dk.family)
            }
            trailing()
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(t.line))
    }
}

@Composable private fun Muted(text: String) = Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)

@Composable
private fun MemberRow(m: Member, isHost: Boolean, roomId: String, api: CallsApi, url: String, onUpdate: (RoomDetail) -> Unit, onError: (String?) -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    fun act(block: suspend () -> RoomDetail) { scope.launch { runCatching { block() }.fold({ onUpdate(it) }, { onError(it.message) }) } }
    val dk = `in`.devh.mail.ui.design.rememberDK()
    if (dk != null) {
        DRow(dk, m.name.ifBlank { m.email }, m.email + if (m.kind == "external") " · guest" else "", m.name.ifBlank { m.email }.take(1).uppercase(), null, avatar = true) {
            if (m.role == "host") `in`.devh.mail.ui.design.DText(if (dk.sharp) "host" else "Host", 12f, dk.t.acc, weight = 700, family = dk.family)
            if (isHost) Box {
                DAct(dk, if (dk.sharp) "[:]" else "⋯") { menu = true }
                MemberMenu(menu, { menu = false }, m, roomId, api, url, context) { block -> act(block) }
            }
        }
        return
    }
    ListItem(
        headlineContent = { Text(m.name.ifBlank { m.email }) },
        supportingContent = { Text(m.email + if (m.kind == "external") " · guest" else "") },
        leadingContent = { AvatarCircle(photoUrl = null, displayName = m.name.ifBlank { m.email }, size = 40.dp, textStyle = MaterialTheme.typography.titleSmall) },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (m.role == "host") Text("Host", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                if (isHost) Box {
                    IconButton({ menu = true }) { Icon(Icons.Rounded.MoreVert, "Actions") }
                    MemberMenu(menu, { menu = false }, m, roomId, api, url, context) { block -> act(block) }
                }
            }
        }
    )
}

@Composable
private fun AddMemberDialog(api: CallsApi, existing: Set<String>, onDismiss: () -> Unit, onAdd: (suspend (String) -> RoomDetail) -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    var people by remember { mutableStateOf<List<OrgMember>?>(null) }
    var query by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    // Anyone on devh, by name or email (not only your organization).
    LaunchedEffect(query) {
        if (people != null) kotlinx.coroutines.delay(250)
        people = runCatching { api.people(query.trim()) }.recoverCatching { api.orgMembers() }.getOrDefault(emptyList())
    }
    val k = `in`.devh.mail.ui.design.rememberDK()
    if (k != null) {
        `in`.devh.mail.ui.design.DevmailAlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("# add people") },
            text = {
                Column {
                    Row {
                        `in`.devh.mail.ui.design.DesignChip(k, "on devh", tab == 0, { tab = 0 })
                        `in`.devh.mail.ui.design.DesignChip(k, "guest", tab == 1, { tab = 1 })
                    }
                    if (tab == 0) {
                        `in`.devh.mail.ui.design.ShellInput(k, "name or email", query, { query = it })
                        val shown = people.orEmpty().filter { it.sub !in existing }
                        LazyColumn(Modifier.heightIn(max = 280.dp)) {
                            if (people == null) item { `in`.devh.mail.ui.design.DText("searching…", 12.5f, k.dim, Modifier.padding(vertical = 12.dp), family = k.family) }
                            if (people != null && shown.isEmpty()) item {
                                if (query.contains("@")) `in`.devh.mail.ui.design.DesignRow(k, "invite ${query.trim()}", { onAdd { id -> api.addExternalMember(id, query.trim().substringBefore("@"), query.trim()) } }, detail = "by email, with a personal link")
                                else `in`.devh.mail.ui.design.DText("# nobody found. type an email to invite someone new.", 12.5f, k.dim, Modifier.padding(vertical = 12.dp), family = k.family, lh = 1.4f)
                            }
                            items(shown, key = { it.sub }) { p ->
                                `in`.devh.mail.ui.design.DesignRow(k, p.name, { onAdd { id -> api.addInternalMember(id, p.sub, invite = true) } }, detail = p.email)
                            }
                        }
                    } else {
                        `in`.devh.mail.ui.design.ShellInput(k, "name", name, { name = it })
                        `in`.devh.mail.ui.design.ShellInput(k, "email", email, { email = it }, keyboard = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Email))
                        `in`.devh.mail.ui.design.DText("# they get an email with a personal link", 12.5f, k.dim, Modifier.padding(top = 8.dp), family = k.family)
                    }
                }
            },
            confirmButton = { if (tab == 1) `in`.devh.mail.ui.design.ShellAction(k, "invite", { onAdd { id -> api.addExternalMember(id, name.ifBlank { email.substringBefore("@") }, email.trim()) } }, strong = true, enabled = email.contains("@")) },
            dismissButton = { `in`.devh.mail.ui.design.ShellAction(k, "close", onDismiss) }
        )
        return
    }
    `in`.devh.mail.ui.design.DevmailAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add people") },
        text = {
            Column {
                TabRow(tab) { Tab(tab == 0, { tab = 0 }, text = { Text("On devh") }); Tab(tab == 1, { tab = 1 }, text = { Text("Guest") }) }
                Spacer(Modifier.height(8.dp))
                if (tab == 0) {
                    OutlinedTextField(query, { query = it }, label = { Text("Name or email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    val shown = people.orEmpty().filter { it.sub !in existing }
                    LazyColumn(Modifier.heightIn(max = 280.dp)) {
                        if (people == null) item { CircularProgressIndicator(Modifier.padding(16.dp)) }
                        if (people != null && shown.isEmpty()) item {
                            if (query.contains("@")) ListItem(headlineContent = { Text("Invite ${query.trim()}") }, supportingContent = { Text("By email, with a personal link") },
                                modifier = Modifier.clickable { onAdd { id -> api.addExternalMember(id, query.trim().substringBefore("@"), query.trim()) } })
                            else Text("Nobody found. Type an email address to invite someone new.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(8.dp))
                        }
                        items(shown, key = { it.sub }) { p ->
                            ListItem(headlineContent = { Text(p.name) }, supportingContent = { Text(p.email) },
                                modifier = Modifier.clickable { onAdd { id -> api.addInternalMember(id, p.sub, invite = true) } })
                        }
                    }
                } else {
                    OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(email, { email = it }, label = { Text("Email") }, singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                    Text("They get an email with a personal link.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                }
            }
        },
        confirmButton = { if (tab == 1) `in`.devh.mail.ui.design.DevmailTextButton(enabled = email.contains("@"), onClick = { onAdd { id -> api.addExternalMember(id, name.ifBlank { email.substringBefore("@") }, email.trim()) } }) { Text("Invite") } },
        dismissButton = { `in`.devh.mail.ui.design.DevmailTextButton(onDismiss) { Text("Close") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleDialog(roomTitle: String, onDismiss: () -> Unit, onSave: (String, ZonedDateTime, Int, String, Boolean) -> Unit) {
    var title by remember { mutableStateOf(roomTitle) }
    var notes by remember { mutableStateOf("") }
    var notify by remember { mutableStateOf(true) }
    var duration by remember { mutableStateOf("30") }
    var date by remember { mutableStateOf(LocalDate.now()) }
    var time by remember { mutableStateOf(LocalTime.now().plusHours(1).withMinute(0).withSecond(0).withNano(0)) }
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }

    val k = `in`.devh.mail.ui.design.rememberDK()
    if (k != null) `in`.devh.mail.ui.design.DevmailAlertDialog(
        onDismissRequest = onDismiss, title = { Text("# schedule meeting") },
        text = {
            Column {
                `in`.devh.mail.ui.design.ShellInput(k, "title", title, { title = it })
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    `in`.devh.mail.ui.design.DesignButton(k, date.format(DateTimeFormatter.ofPattern("d MMM")), { pickDate = true }, Modifier.weight(1f), primary = false)
                    `in`.devh.mail.ui.design.DesignButton(k, time.format(DateTimeFormatter.ofPattern("HH:mm")), { pickTime = true }, Modifier.weight(1f), primary = false)
                }
                `in`.devh.mail.ui.design.ShellInput(k, "minutes", duration, { duration = it.filter(Char::isDigit).take(3) }, keyboard = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number))
                `in`.devh.mail.ui.design.ShellInput(k, "notes (optional)", notes, { notes = it }, single = false)
                `in`.devh.mail.ui.design.ShellToggle(k, "email an invite to members", notify) { notify = it }
            }
        },
        confirmButton = {
            `in`.devh.mail.ui.design.ShellAction(k, "schedule", { onSave(title.trim(), ZonedDateTime.of(date, time, ZoneId.systemDefault()), duration.toInt(), notes.trim(), notify) }, strong = true, enabled = (duration.toIntOrNull() ?: 0) > 0)
        },
        dismissButton = { `in`.devh.mail.ui.design.ShellAction(k, "cancel", onDismiss) }
    )
    else `in`.devh.mail.ui.design.DevmailAlertDialog(
        onDismissRequest = onDismiss, title = { Text("Schedule meeting") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ pickDate = true }, Modifier.weight(1f)) { Text(date.format(DateTimeFormatter.ofPattern("d MMM yyyy"))) }
                    OutlinedButton({ pickTime = true }, Modifier.weight(1f)) { Text(time.format(DateTimeFormatter.ofPattern("HH:mm"))) }
                }
                OutlinedTextField(duration, { duration = it.filter(Char::isDigit).take(3) }, label = { Text("Duration (minutes)") }, singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(notes, { notes = it }, label = { Text("Notes (optional)") }, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) { Text("Email an invite to members", Modifier.weight(1f)); Switch(notify, { notify = it }) }
            }
        },
        confirmButton = {
            `in`.devh.mail.ui.design.DevmailTextButton(enabled = (duration.toIntOrNull() ?: 0) > 0, onClick = {
                onSave(title.trim(), ZonedDateTime.of(date, time, ZoneId.systemDefault()), duration.toInt(), notes.trim(), notify)
            }) { Text("Schedule") }
        },
        dismissButton = { `in`.devh.mail.ui.design.DevmailTextButton(onDismiss) { Text("Cancel") } }
    )
    if (pickDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = { `in`.devh.mail.ui.design.DevmailTextButton({ state.selectedDateMillis?.let { date = java.time.Instant.ofEpochMilli(it).atZone(ZoneId.of("UTC")).toLocalDate() }; pickDate = false }) { Text("OK") } },
            dismissButton = { `in`.devh.mail.ui.design.DevmailTextButton({ pickDate = false }) { Text("Cancel") } }
        ) { DatePicker(state) }
    }
    if (pickTime) {
        val state = rememberTimePickerState(time.hour, time.minute, true)
        `in`.devh.mail.ui.design.DevmailAlertDialog(
            onDismissRequest = { pickTime = false },
            confirmButton = { `in`.devh.mail.ui.design.DevmailTextButton({ time = LocalTime.of(state.hour, state.minute); pickTime = false }) { Text("OK") } },
            dismissButton = { `in`.devh.mail.ui.design.DevmailTextButton({ pickTime = false }) { Text("Cancel") } },
            text = { TimePicker(state) }
        )
    }
}

