package `in`.devh.mail.feature.calls

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import `in`.devh.mail.ui.design.DText
import `in`.devh.mail.ui.design.DesignButton
import `in`.devh.mail.ui.design.DesignRow
import `in`.devh.mail.ui.design.ShellAction
import `in`.devh.mail.ui.design.ShellInput
import `in`.devh.mail.ui.design.press
import `in`.devh.mail.ui.design.rememberDK
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * "New meeting": start one now (through the lobby, so nothing starts without asking),
 * make a link to share for later, or make a room and schedule it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NewMeetingSheet(api: CallsApi, onDismiss: () -> Unit, onStart: (code: String, title: String) -> Unit, onOpenRoom: (id: String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var made by remember { mutableStateOf<RoomSummary?>(null) }

    fun create(then: (RoomSummary) -> Unit) {
        busy = true; error = null
        scope.launch {
            runCatching { api.createRoom(title.trim().ifBlank { "Meeting" }, access = "invited") }
                .fold({ then(it) }, { error = it.message ?: "Couldn't create the meeting" })
            busy = false
        }
    }

    `in`.devh.mail.ui.design.DevmailSheet(onDismissRequest = onDismiss) {
        val k = rememberDK()
        if (k != null) {
            val m = made
            Column(Modifier.fillMaxWidth().imePadding()) {
                if (m != null) {
                    val link = "$CALLS_BASE/c/${m.code}"
                    DText("# your meeting link", 15f, k.fg, weight = 800, family = k.family)
                    DText("Share it with the people you want to meet. It doesn't expire.", 12.5f, k.dim, Modifier.padding(top = 6.dp), family = k.family, lh = 1.4f)
                    DText(link, 13.5f, k.fg, Modifier.fillMaxWidth().padding(top = 12.dp).border(1.dp, k.t.line).press({ copy(context, link) }, "Copy link").padding(12.dp), family = k.family)
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DesignButton(k, "share", { shareCallLink(context, link, m.title) })
                        DesignButton(k, "invite", { onOpenRoom(m.id) }, primary = false)
                    }
                    ShellAction(k, "join now", { onStart(m.code, m.title) }, strong = true)
                } else {
                    DText("# new meeting", 15f, k.fg, weight = 800, family = k.family)
                    ShellInput(k, "title (optional)", title, { title = it })
                    DesignRow(k, "start now", { if (!busy) create { onStart(it.code, it.title) } }, detail = "check mic and camera, then go in")
                    DesignRow(k, "meet later", { if (!busy) create { made = it } }, detail = "get a link to share")
                    DesignRow(k, "schedule", { if (!busy) create { onOpenRoom(it.id) } }, detail = "pick a time, invite by email")
                    if (busy) DText("creating…", 12.5f, k.dim, family = k.family)
                    error?.let { DText("! $it", 13.5f, k.fg, weight = 800, family = k.family) }
                }
            }
            return@DevmailSheet
        }
        Column(Modifier.fillMaxWidth().imePadding().padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            val m = made
            if (m != null) {
                val link = "$CALLS_BASE/c/${m.code}"
                Text("Here's your meeting link", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text("Share it with the people you want to meet. Save it to use later; it doesn't expire.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(link, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        IconButton({ copy(context, link) }) { Icon(Icons.Rounded.ContentCopy, "Copy link") }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button({ shareCallLink(context, link, m.title) }) { Icon(Icons.Rounded.Share, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Share") }
                    OutlinedButton({ onOpenRoom(m.id) }) { Text("Invite people") }
                    `in`.devh.mail.ui.design.DevmailTextButton({ onStart(m.code, m.title) }) { Text("Join now") }
                }
                return@Column
            }
            Text("New meeting", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Title (optional)") }, shape = RoundedCornerShape(14.dp))
            Spacer(Modifier.height(6.dp))
            Option(Icons.Rounded.VideoCall, "Start an instant meeting", "Check your mic and camera first, then go in", !busy) { create { onStart(it.code, it.title) } }
            Option(Icons.Rounded.Link, "Create a meeting for later", "Get a link to share", !busy) { create { made = it } }
            Option(Icons.Rounded.Event, "Schedule a meeting", "Pick a time and invite people by email", !busy) { create { onOpenRoom(it.id) } }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

@Composable
private fun Option(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, enabled: Boolean, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) }, supportingContent = { Text(sub) },
        leadingContent = { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) },
        modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable(enabled = enabled, onClick = onClick)
    )
}

internal fun copy(context: Context, text: String) {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("devh", text))
    android.widget.Toast.makeText(context, "Copied", android.widget.Toast.LENGTH_SHORT).show()
}
