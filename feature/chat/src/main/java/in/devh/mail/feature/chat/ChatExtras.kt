@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package `in`.devh.mail.feature.chat

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private const val COLLAPSED_LINES = 12

/** A message body: Markdown marks, tappable links, and "Read more" past a dozen lines. */
@Composable
internal fun MessageText(body: String, style: TextStyle, color: Color, accent: Color) {
    val context = LocalContext.current
    val text = remember(body, color, accent) {
        buildAnnotatedString {
            parseMessage(body).forEach { s ->
                val span = SpanStyle(
                    fontWeight = if (s.bold || s.mention) FontWeight.Bold else null,
                    fontStyle = if (s.italic) FontStyle.Italic else null,
                    fontFamily = if (s.code) FontFamily.Monospace else null,
                    background = if (s.code) color.copy(alpha = .12f) else Color.Unspecified,
                    textDecoration = if (s.strike) TextDecoration.LineThrough else if (s.link != null) TextDecoration.Underline else null,
                    color = if (s.mention) accent else Color.Unspecified,
                )
                if (s.link != null) withLink(LinkAnnotation.Clickable(s.link) { openLink(context, s.link) }) { withStyle(span) { append(s.text) } }
                else withStyle(span) { append(s.text) }
            }
        }
    }
    var open by rememberSaveable(body) { mutableStateOf(false) }
    var long by remember(body) { mutableStateOf(false) }
    Text(text, style = style, color = color, maxLines = if (open) Int.MAX_VALUE else COLLAPSED_LINES, overflow = TextOverflow.Ellipsis,
        onTextLayout = { if (!open) long = it.hasVisualOverflow })
    if (long) Text(if (open) "Show less" else "Read more", Modifier.clickable { open = !open }.padding(vertical = 4.dp),
        style = style, color = accent, fontWeight = FontWeight.Bold)
}

/** Drag a message right to reply to it. */
@Composable
internal fun Modifier.swipeToReply(onReply: () -> Unit): Modifier {
    var x by remember { mutableFloatStateOf(0f) }
    val reply by rememberUpdatedState(onReply)
    return this.offset { IntOffset(x.roundToInt(), 0) }.pointerInput(Unit) {
        val max = 72.dp.toPx()
        detectHorizontalDragGestures(
            onDragEnd = { if (x > max * .75f) reply(); x = 0f },
            onDragCancel = { x = 0f },
        ) { change, dx -> change.consume(); x = (x + dx).coerceIn(0f, max) }
    }
}

/** A picture full screen: pinch to zoom, download through the browser. */
@Composable
internal fun ImageViewer(file: ChatFile, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var scale by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            coil.compose.AsyncImage(
                file.url, file.name,
                Modifier.fillMaxSize().pointerInput(Unit) {
                    detectTransformGestures { _, move, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 6f)
                        pan = if (scale == 1f) Offset.Zero else pan + move
                    }
                }.graphicsLayer { scaleX = scale; scaleY = scale; translationX = pan.x; translationY = pan.y },
                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            )
            Row(Modifier.fillMaxWidth().statusBarsPadding().background(Color.Black.copy(alpha = .4f)), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onDismiss) { Icon(Icons.Rounded.Close, "Close", tint = Color.White) }
                Text(file.name, Modifier.weight(1f), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                (file.download ?: file.url)?.let { url ->
                    // Plain browser view: opening it as a devh link would route back into the app.
                    IconButton({ runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }) {
                        Icon(Icons.Rounded.Download, "Download", tint = Color.White)
                    }
                }
            }
        }
    }
}

/** Members to @mention, above the message field. */
@Composable
internal fun MentionList(c: Conv?, me: String, text: String, onPick: (String) -> Unit) {
    if (c == null || c.kind == "dm") return
    val q = mentionQuery(text)?.lowercase() ?: return
    val people = c.members.filter { it.sub != me && (it.sub.startsWith(q) || it.name.lowercase().contains(q) || it.email.startsWith(q)) }.take(5).map { it.sub to it.name }
    val all = if ("everyone".startsWith(q)) listOf("everyone" to "Notify the whole group") else emptyList()
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer)) {
        (people + all).forEach { (key, label) ->
            Row(Modifier.fillMaxWidth().clickable { onPick(applyMention(text, key)) }.padding(horizontal = 20.dp, vertical = 10.dp)) {
                Text("@$key", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                Text(label, Modifier.padding(start = 10.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

/** The whole conversation as a text file, handed to the share sheet. */
private suspend fun export(context: Context, store: ChatStore, c: Conv, title: String) {
    val all = ArrayList<Msg>()
    var before: Long? = null
    do {
        val (page, more) = store.api.messages(c.id, before = before, limit = 100)
        all.addAll(0, page.sortedBy { it.id })
        before = page.minOfOrNull { it.id }
    } while (more && before != null)
    val at = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    val file = withContext(Dispatchers.IO) {
        val dir = java.io.File(context.cacheDir, "attachments").apply { mkdirs() }
        java.io.File(dir, "chat-${title.replace(Regex("[^A-Za-z0-9._-]+"), "_").take(40)}.txt").apply {
            writeText(all.joinToString("\n") { m ->
                val what = when {
                    m.deleted -> "(deleted)"
                    m.kind == "call" -> m.call()?.let { callText(it, it.bySub == store.me) } ?: "(call)"
                    else -> listOfNotNull(m.file?.let { "[file: ${it.name}]" }, m.body.takeIf { it.isNotBlank() }).joinToString(" ")
                }
                "[${at.format(Date(m.created))}] ${m.senderName}: $what"
            })
        }
    }
    val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, "Export chat"))
}

/**
 * Tap the conversation's name: export it, and for groups the members and what your role allows
 * (owners set roles and delete; owners and admins rename and remove; anyone adds or leaves).
 */
@Composable
internal fun ConvInfoSheet(store: ChatStore, c: Conv, title: String, onDismiss: () -> Unit, onGone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val me = store.me
    val group = c.kind == "group"
    val owner = c.role == "owner"
    val manager = owner || c.role == "admin"
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var picked by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<String?>(null) }
    var name by remember(c.name) { mutableStateOf(c.name) }
    var add by remember { mutableStateOf("") }
    var found by remember { mutableStateOf(emptyList<Person>()) }
    LaunchedEffect(add) {
        found = if (add.trim().length < 2) emptyList() else { kotlinx.coroutines.delay(300); runCatching { store.api.people(add.trim()) }.getOrDefault(emptyList()) }
    }
    fun act(block: suspend () -> Unit) {
        if (busy) return
        busy = true; error = null
        scope.launch {
            try { block() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { error = e.message ?: "That didn't work" }
            busy = false
        }
    }
    `in`.devh.mail.ui.design.DevmailSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding()) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }
            TextButton({ act { export(context, store, c, title) } }) { Text("Export chat") }
            if (!group) return@Column
            if (manager) Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(name, { name = it }, Modifier.weight(1f), singleLine = true, label = { Text("Group name") })
                TextButton({ act { store.upsertConv(store.api.rename(c.id, name.trim())) } }, enabled = name.isNotBlank() && name.trim() != c.name) { Text("Rename") }
            }
            Text("${c.members.size} members", Modifier.padding(top = 12.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall)
            c.members.forEach { m ->
                val canRemove = m.sub != me && manager && m.role != "owner"
                val canRole = m.sub != me && owner
                Row(Modifier.fillMaxWidth().clickable(enabled = canRemove || canRole) { picked = if (picked == m.sub) null else m.sub }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (m.sub == me) "You" else m.name, maxLines = 1)
                        Text("@${m.sub}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                    if (m.role != "member") Text(m.role, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                if (picked == m.sub) Row(Modifier.fillMaxWidth()) {
                    if (canRole) listOf("owner", "admin", "member").filter { it != m.role }.forEach { r ->
                        TextButton({ picked = null; act { store.upsertConv(store.api.setRole(c.id, m.sub, r)) } }) { Text("Make $r") }
                    }
                    if (canRemove) TextButton({ picked = null; act { store.api.leave(c.id, m.sub); store.upsertConv(store.api.conv(c.id)) } }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                }
            }
            OutlinedTextField(add, { add = it }, Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true, label = { Text("Add people") })
            found.filter { p -> c.members.none { it.sub == p.sub } }.take(5).forEach { p ->
                TextButton({ act { store.upsertConv(store.api.addMembers(c.id, listOf(p.sub))); add = "" } }) { Text("+ ${p.name}  ${p.email}", maxLines = 1) }
            }
            // Leaving and deleting take a second tap.
            TextButton({ if (confirm != "leave") confirm = "leave" else act { store.api.leave(c.id, me); onGone() } }) {
                Text(if (confirm == "leave") "Tap again to leave" else "Leave group", color = MaterialTheme.colorScheme.error)
            }
            if (owner) TextButton({ if (confirm != "delete") confirm = "delete" else act { store.api.deleteConv(c.id); onGone() } }) {
                Text(if (confirm == "delete") "Tap again to delete for everyone" else "Delete group", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
