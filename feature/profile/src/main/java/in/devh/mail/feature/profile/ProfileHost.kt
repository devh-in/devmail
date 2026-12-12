@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package `in`.devh.mail.feature.profile

import `in`.devh.mail.core.model.Brand

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import `in`.devh.mail.feature.calls.DevhSession
import `in`.devh.mail.ui.components.AvatarCircle
import `in`.devh.mail.ui.design.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.time.Instant

private const val WEB = "https://profile.${Brand.DOMAIN}"

/** Everything the screen shows and does, shared by the Material and Shell renderings. */
private class ProfileModel(
    val email: String,
    val me: Me?,
    val devices: List<Device>?,
    val loadError: String?,
    val devicesError: String?,
    val refreshing: Boolean,
    val name: String,
    val nameError: String?,
    val saving: Boolean,
    val savedNote: String?,
    val upload: Float?,
    val avatarError: String?,
    val revoking: String?,
)

private class ProfileActions(
    val onBack: () -> Unit,
    val onRefresh: () -> Unit,
    val onName: (String) -> Unit,
    val onSave: () -> Unit,
    val onPick: () -> Unit,
    val onRemovePicture: () -> Unit,
    val onRevoke: (Device) -> Unit,
    val onWeb: () -> Unit,
)

/**
 * The account's devh profile: picture, name (used by Mail, Chat and every devh app), email and
 * the browsers and app installs signed in to it, with revoke. Revoking this device calls
 * [onSignedOut] so the app signs the account out.
 */
@Composable
fun ProfileHost(session: DevhSession, accountEmail: String, accountName: String, onBack: () -> Unit, onSignedOut: () -> Unit) {
    val context = LocalContext.current
    val api = remember(session, accountEmail) { ProfileStore.backend(context, session, accountEmail) }
    val scope = rememberCoroutineScope()
    val cached = DevhProfiles.get(accountEmail)
    var me by remember { mutableStateOf(cached?.let { Me(it.sub, accountEmail, it.name, it.avatar) }) }
    var devices by remember { mutableStateOf<List<Device>?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var devicesError by remember { mutableStateOf<String?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(cached?.name ?: accountName) }
    var nameError by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var savedNote by remember { mutableStateOf<String?>(null) }
    var upload by remember { mutableStateOf<Float?>(null) }
    var avatarError by remember { mutableStateOf<String?>(null) }
    var revoking by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<Device?>(null) }
    var reload by remember { mutableIntStateOf(0) }

    fun gotMe(m: Me, setName: Boolean) {
        val nameUntouched = me == null || name == me?.name
        me = m
        if (setName || nameUntouched) name = m.name
        scope.launch { runCatching { ProfileStore.save(context, accountEmail, m) } }
    }

    LaunchedEffect(reload) {
        refreshing = true
        launch {
            runCatching { api.me() }.onSuccess { loadError = null; gotMe(it, false) }.onFailure { loadError = it.message ?: "Couldn't load your profile" }
        }
        runCatching { api.devices() }.onSuccess { devicesError = null; devices = it }.onFailure { devicesError = it.message ?: "Couldn't load your devices" }
        refreshing = false
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            avatarError = null
            upload = 0f
            runCatching {
                val (bytes, mime) = withContext(Dispatchers.IO) { readPicture(context, uri) } ?: throw ProfileApiException(415, "bad_image")
                api.uploadAvatar(bytes, mime) { p -> upload = p }
            }.onSuccess { gotMe(it, false) }.onFailure { avatarError = it.message ?: "Couldn't upload that picture" }
            upload = null
        }
    }

    val model = ProfileModel(accountEmail, me, devices, loadError, devicesError, refreshing, name, nameError, saving, savedNote, upload, avatarError, revoking)
    val focus = LocalFocusManager.current
    val actions = ProfileActions(
        onBack = onBack,
        onRefresh = { reload++ },
        onName = { name = it; nameError = null; savedNote = null },
        onSave = {
            val n = name.trim()
            when {
                n.isEmpty() -> nameError = "Enter a name"
                n.length > 64 -> nameError = "64 characters at most"
                else -> scope.launch {
                    saving = true; nameError = null
                    runCatching { api.setName(n) }
                        .onSuccess { gotMe(it, true); savedNote = "Saved. Mail, Chat and every devh app now show this name."; focus.clearFocus() }
                        .onFailure { nameError = it.message ?: "Couldn't save your name" }
                    saving = false
                }
            }
        },
        onPick = { if (upload == null) picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onRemovePicture = {
            scope.launch {
                avatarError = null; upload = 0f
                runCatching { api.deleteAvatar() }.onSuccess { gotMe(it, false) }.onFailure { avatarError = it.message ?: "Couldn't remove the picture" }
                upload = null
            }
        },
        onRevoke = { confirm = it },
        onWeb = { DevhLinks.openInBrowser(context, WEB) },
    )

    confirm?.let { d ->
        ConfirmRevoke(d, onDismiss = { confirm = null }) {
            confirm = null
            scope.launch {
                revoking = d.id; devicesError = null
                runCatching { api.revoke(d.id) }
                    .onSuccess {
                        if (d.current) onSignedOut()
                        else devices = devices?.filter { it.id != d.id }
                    }
                    .onFailure { devicesError = it.message ?: "Couldn't sign that device out" }
                revoking = null
            }
        }
    }

    if (LocalDesignStyle.current == DesignStyle.SHELL) ShellProfile(model, actions) else MaterialProfile(model, actions)
}

/** The picked image, scaled to at most 1024 px and sent as JPEG (the server crops and resizes it again). */
private fun readPicture(context: Context, uri: Uri): Pair<ByteArray, String>? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0) return null
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= 1024 && bounds.outHeight / (sample * 2) >= 1024) sample *= 2
    val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) } ?: return null
    val scale = minOf(1f, 1024f / maxOf(bmp.width, bmp.height))
    val out = if (scale < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true) else bmp
    val bytes = ByteArrayOutputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 90, it); it.toByteArray() }
    return bytes to "image/jpeg"
}

private fun ago(t: Instant?): String =
    if (t == null) "never" else DateUtils.getRelativeTimeSpanString(t.toEpochMilli(), System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()

private fun Device.title() = label.ifBlank { if (kind == "browser") "Browser" else "App" }

@Composable
private fun ConfirmRevoke(d: Device, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val title = "Sign out ${d.title()}?"
    val body = when {
        d.current -> "This is the device you're using. This account will be signed out of the app here."
        d.kind == "browser" -> "That browser will be signed out of every devh app."
        else -> "That app install will be signed out."
    }
    if (LocalDesignStyle.current == DesignStyle.SHELL) {
        val c = shellColors()
        Dialog(onDismissRequest = onDismiss) {
            Column(Modifier.fillMaxWidth().background(c.bg).border(1.dp, c.ink).padding(20.dp)) {
                DText("$ revoke ${d.id}", 14f, c.ink, weight = 800, family = JetBrainsMono)
                DText(title, 14f, c.ink, Modifier.padding(top = 12.dp), weight = 700, family = JetBrainsMono)
                DText(body, 13f, c.dim, Modifier.padding(top = 6.dp), family = JetBrainsMono)
                Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.End) {
                    ShellAction(c, "[cancel]", onDismiss)
                    ShellAction(c, "[revoke]", onConfirm, strong = true)
                }
            }
        }
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(title) },
            text = { Text(body) },
            confirmButton = { `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = onConfirm) { Text("Sign out", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = onDismiss) { Text("Cancel") } },
        )
    }
}

// ── Material ─────────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MaterialProfile(m: ProfileModel, a: ProfileActions) {
    val scheme = MaterialTheme.colorScheme
    Scaffold(
        containerColor = scheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Profile") },
                navigationIcon = { IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = a.onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
            )
        }
    ) { pad ->
        PullToRefreshBox(isRefreshing = m.refreshing, onRefresh = a.onRefresh, modifier = Modifier.padding(pad).fillMaxSize()) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
                item {
                    Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(112.dp).clip(CircleShape).clickable(enabled = m.upload == null, onClick = a.onPick)) {
                            AvatarCircle(m.me?.avatar, m.name.ifBlank { m.email }, 112.dp, MaterialTheme.typography.displaySmall)
                            Box(Modifier.align(Alignment.BottomEnd).size(34.dp).clip(CircleShape).background(scheme.primary), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.PhotoCamera, "Change picture", Modifier.size(18.dp), tint = scheme.onPrimary)
                            }
                        }
                        val up = m.upload
                        if (up != null) {
                            LinearProgressIndicator(progress = { up }, modifier = Modifier.padding(top = 14.dp).width(160.dp))
                            Text(if (up >= 1f) "Processing…" else "Uploading ${(up * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                        } else Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = a.onPick) { Text(if (m.me?.avatar != null) "Change picture" else "Add picture") }
                            if (m.me?.avatar != null) `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = a.onRemovePicture) { Text("Remove") }
                        }
                        m.avatarError?.let { Text(it, color = scheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 24.dp)) }
                    }
                }
                m.loadError?.let { err ->
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = scheme.errorContainer, contentColor = scheme.onErrorContainer),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                        ) {
                            Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(err, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = a.onRefresh) { Text("Retry") }
                            }
                        }
                    }
                }
                item {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                        OutlinedTextField(
                            value = m.name, onValueChange = a.onName, label = { Text("Name") }, singleLine = true,
                            isError = m.nameError != null, enabled = !m.saving,
                            supportingText = { Text(m.nameError ?: m.savedNote ?: "Shown in Mail, Chat, Calls and every devh app") },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { a.onSave() }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        val changed = m.me != null && m.name.trim() != m.me.name
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            Button(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = a.onSave, enabled = changed && !m.saving) { Text(if (m.saving) "Saving…" else "Save") }
                        }
                    }
                }
                item {
                    ListItem(
                        headlineContent = { Text("Email") },
                        supportingContent = { Text(m.me?.email?.ifBlank { null } ?: m.email) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                }
                item {
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                    Text("Signed-in devices", style = MaterialTheme.typography.titleSmall, color = scheme.primary, modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp))
                }
                m.devicesError?.let { item { Text(it, color = scheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) } }
                val list = m.devices
                if (list == null && m.devicesError == null) item { Text("Loading…", color = scheme.onSurfaceVariant, modifier = Modifier.padding(16.dp)) }
                if (list != null && list.isEmpty()) item { Text("No devices", color = scheme.onSurfaceVariant, modifier = Modifier.padding(16.dp)) }
                items(list.orEmpty(), key = { it.id }) { d ->
                    ListItem(
                        leadingContent = { Icon(if (d.kind == "browser") Icons.Rounded.Language else Icons.Rounded.PhoneAndroid, null, tint = scheme.onSurfaceVariant) },
                        headlineContent = { Text(d.title(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = {
                            Text(listOf(d.client, if (d.current) "active now" else "last seen " + ago(d.lastSeen)).filter { it.isNotBlank() }.joinToString(" · "), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        },
                        trailingContent = {
                            Column(horizontalAlignment = Alignment.End) {
                                if (d.current) Text("This device", style = MaterialTheme.typography.labelMedium, color = scheme.primary)
                                if (m.revoking == d.id) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                else `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = { a.onRevoke(d) }, enabled = m.revoking == null) { Text("Revoke", color = scheme.error) }
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                }
                item {
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                    ListItem(
                        leadingContent = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = scheme.onSurfaceVariant) },
                        headlineContent = { Text("Open profile on the web") },
                        supportingContent = { Text("profile.${Brand.DOMAIN}") },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable(onClick = a.onWeb),
                    )
                }
            }
        }
    }
}

// ── Shell: a terminal session, black and white only ──────────────────────────────────────────

private class ShellColors(val bg: Color, val ink: Color, val dim: Color, val line: Color)

@Composable
private fun shellColors(): ShellColors =
    if (LocalDesignDark.current) ShellColors(Color.Black, Color.White, Color(0xFF9A9A9A), Color(0xFF333333))
    else ShellColors(Color.White, Color.Black, Color(0xFF5E5E5E), Color(0xFFDDDDDD))

@Composable
private fun ShellAction(c: ShellColors, label: String, onClick: () -> Unit, strong: Boolean = false, enabled: Boolean = true) {
    DText(label, 14f, if (enabled) c.ink else c.dim, Modifier.clickable(enabled = enabled, onClick = onClick).padding(horizontal = 6.dp, vertical = 8.dp), weight = if (strong) 800 else 600, family = JetBrainsMono)
}

@Composable
private fun ShellSection(c: ShellColors, title: String) {
    DText("# $title", 12.5f, c.dim, Modifier.fillMaxWidth().bTop(1.dp, c.line).padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 6.dp), weight = 700, family = JetBrainsMono)
}

private fun bar(p: Float): String {
    val n = (p.coerceIn(0f, 1f) * 20).toInt()
    return "[" + "#".repeat(n) + ".".repeat(20 - n) + "] ${(p * 100).toInt()}%"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShellProfile(m: ProfileModel, a: ProfileActions) {
    val c = shellColors()
    val f = JetBrainsMono
    val state = rememberPullToRefreshState()
    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 20.dp, top = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            ShellAction(c, "<", a.onBack, strong = true)
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                DText("~/profile", 22f, c.ink, weight = 800, family = f)
                DText(m.email + if (m.refreshing) " · loading..." else "", 13f, c.dim, Modifier.padding(top = 4.dp), family = f, maxLines = 1)
            }
        }
        PullToRefreshBox(
            isRefreshing = m.refreshing, onRefresh = a.onRefresh, state = state, modifier = Modifier.weight(1f).fillMaxWidth(),
            indicator = { `in`.devh.mail.ui.design.DevhRefreshIndicator(state, m.refreshing, Modifier.align(Alignment.TopCenter)) },
        ) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
                m.loadError?.let { err ->
                    item {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp).border(1.dp, c.ink).padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            DText("! $err", 13f, c.ink, Modifier.weight(1f), weight = 700, family = f)
                            ShellAction(c, "[retry]", a.onRefresh)
                        }
                    }
                }
                item {
                    ShellSection(c, "picture")
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(72.dp).border(1.dp, c.ink).clickable(enabled = m.upload == null, onClick = a.onPick), contentAlignment = Alignment.Center) {
                            var shown by remember(m.me?.avatar) { mutableStateOf(false) }
                            if (!shown) DText(m.name.ifBlank { m.email }.take(1).uppercase(), 28f, c.ink, weight = 800, family = f)
                            m.me?.avatar?.let { url ->
                                coil.compose.AsyncImage(
                                    model = url, contentDescription = "Profile picture", contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                    // Shell is black and white: the picture too.
                                    colorFilter = androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(0f) }),
                                    onSuccess = { shown = true }, onError = { shown = false },
                                    modifier = Modifier.fillMaxSize().clip(RectangleShape)
                                )
                            }
                        }
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            val up = m.upload
                            if (up != null) DText(if (up >= 1f) "processing..." else bar(up), 13f, c.ink, family = f)
                            else Row {
                                ShellAction(c, if (m.me?.avatar != null) "[change]" else "[add]", a.onPick, strong = true)
                                if (m.me?.avatar != null) ShellAction(c, "[remove]", a.onRemovePicture)
                            }
                            m.avatarError?.let { DText("! $it", 12.5f, c.ink, Modifier.padding(top = 4.dp), weight = 700, family = f) }
                        }
                    }
                }
                item {
                    ShellSection(c, "name")
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                        DText(">", 15f, c.ink, Modifier.padding(end = 8.dp), weight = 800, family = f)
                        DField(
                            m.name, a.onName, "your name", c.ink, c.dim, f, 15f, modifier = Modifier.weight(1f).bBottom(1.dp, c.line), enabled = !m.saving,
                            keyboard = KeyboardOptions(imeAction = ImeAction.Done), actions = KeyboardActions(onDone = { a.onSave() }), cursor = c.ink,
                        )
                        val changed = m.me != null && m.name.trim() != m.me.name
                        ShellAction(c, if (m.saving) "saving..." else ":save", a.onSave, strong = true, enabled = changed && !m.saving)
                    }
                    DText(m.nameError?.let { "! $it" } ?: m.savedNote ?: "shown in mail, chat, calls and every devh app", 12.5f, if (m.nameError != null) c.ink else c.dim,
                        Modifier.padding(horizontal = 20.dp, vertical = 6.dp), weight = if (m.nameError != null) 700 else 400, family = f)
                }
                item {
                    ShellSection(c, "email")
                    DText(m.me?.email?.ifBlank { null } ?: m.email, 14f, c.ink, Modifier.padding(horizontal = 20.dp, vertical = 6.dp), family = f)
                }
                item { ShellSection(c, "signed-in devices") }
                m.devicesError?.let { item { DText("! $it", 13f, c.ink, Modifier.padding(horizontal = 20.dp, vertical = 6.dp), weight = 700, family = f) } }
                val list = m.devices
                if (list == null && m.devicesError == null) item { DText("loading...", 13f, c.dim, Modifier.padding(horizontal = 20.dp, vertical = 6.dp), family = f) }
                if (list != null && list.isEmpty()) item { DText("(none)", 13f, c.dim, Modifier.padding(horizontal = 20.dp, vertical = 6.dp), family = f) }
                items(list.orEmpty(), key = { it.id }) { d ->
                    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 14.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.Top) {
                        DText(if (d.kind == "browser") "web" else "app", 13f, c.dim, Modifier.width(40.dp).padding(top = 2.dp), weight = 700, family = f)
                        Column(Modifier.weight(1f)) {
                            DText(d.title() + if (d.current) "  *this device*" else "", 14f, c.ink, weight = 700, family = f, maxLines = 1)
                            DText(listOf(d.client, if (d.current) "active now" else "seen " + ago(d.lastSeen)).filter { it.isNotBlank() }.joinToString(" · "), 12.5f, c.dim, Modifier.padding(top = 2.dp), family = f, maxLines = 2)
                        }
                        if (m.revoking == d.id) DText("...", 14f, c.ink, Modifier.padding(8.dp), family = f)
                        else ShellAction(c, "[revoke]", { a.onRevoke(d) }, enabled = m.revoking == null)
                    }
                }
                item {
                    ShellSection(c, "web")
                    DText("open profile.${Brand.DOMAIN} ->", 14f, c.ink, Modifier.fillMaxWidth().clickable(onClick = a.onWeb).padding(horizontal = 20.dp, vertical = 10.dp), weight = 700, family = f)
                }
            }
        }
    }
}
