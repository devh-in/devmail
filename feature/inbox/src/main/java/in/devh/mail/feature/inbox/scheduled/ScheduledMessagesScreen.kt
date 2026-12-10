@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package `in`.devh.mail.feature.inbox.scheduled

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import `in`.devh.mail.ui.theme.cornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduledMessagesScreen(
    viewModel: ScheduledMessagesViewModel,
    use24HourTime: Boolean = false,
    onBack: () -> Unit,
    onCompose: () -> Unit = {},
    onEdit: (`in`.devh.mail.core.database.local.ScheduledMessageEntity) -> Unit = {}
) {
    val messages by viewModel.messages.collectAsState()

    val dk = `in`.devh.mail.ui.design.rememberDK()
    Scaffold(
        topBar = {
            if (dk != null) `in`.devh.mail.ui.design.DesignHeader(dk, "Scheduled", onBack) else Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp)) {
                IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                Text("Scheduled", style = MaterialTheme.typography.headlineLarge)
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        if (messages.isEmpty() && dk != null) {
            Box(Modifier.fillMaxSize().padding(padding)) {
                `in`.devh.mail.ui.design.DesignMessage(dk, "No scheduled messages", "Schedule emails to send later. They'll appear here until it's time to deliver them.", "Compose a message", onCompose)
            }
        } else if (messages.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Rounded.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "No scheduled messages",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Schedule emails to send later — they'll appear here\nuntil it's time to deliver them.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 32.dp)
                    )
                    Spacer(Modifier.height(24.dp))
                    FilledTonalButton(
                        onClick = onCompose,
                        shape = cornerShape(20.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Compose a message", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    ScheduledMessageItem(
                        message = msg,
                        use24HourTime = use24HourTime,
                        onCancel = { viewModel.cancelSchedule(msg.id) },
                        onEdit = { onEdit(msg) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ScheduledMessageItem(
    message: `in`.devh.mail.core.database.local.ScheduledMessageEntity,
    use24HourTime: Boolean,
    onCancel: () -> Unit,
    onEdit: () -> Unit = {}
) {
    val dateFormat = remember(use24HourTime) {
        SimpleDateFormat(
            if (use24HourTime) "MMM dd, yyyy · HH:mm" else "MMM dd, yyyy · hh:mm a",
            Locale.getDefault()
        )
    }
    var showCancelConfirm by remember { mutableStateOf(false) }

    Surface(
        onClick = onEdit,
        shape = cornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 1.dp,
        border = `in`.devh.mail.ui.design.rememberDK()?.takeIf { it.sharp }?.let { androidx.compose.foundation.BorderStroke(it.outlineW, it.outline) }
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    message.subject.ifEmpty { "(No subject)" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    dateFormat.format(Date(message.scheduledAt)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "To: ${message.to}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (message.cc.isNotBlank()) {
                Text(
                    "Cc: ${message.cc}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            // The typed text only: without the signature and the quoted mail.
            val preview = remember(message.body) {
                val typed = `in`.devh.mail.core.data.repository.splitOutgoingBody(message.body, isReply = message.messageId != null).first
                android.text.Html.fromHtml(typed, android.text.Html.FROM_HTML_MODE_COMPACT).toString()
                    .replace("\uFFFC", "").replace(Regex("\\s+"), " ").trim()
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Text(
                    preview,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                `in`.devh.mail.ui.design.DevmailTextButton(
                    shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = { showCancelConfirm = true },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Cancel")
                }
            }
        }
    }

    if (showCancelConfirm) {
        `in`.devh.mail.ui.design.DevmailAlertDialog(
            onDismissRequest = { showCancelConfirm = false },
            title = { Text("Cancel scheduled email?") },
            text = { Text("This will delete the scheduled message and it won't be sent.") },
            confirmButton = {
                `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = {
                    showCancelConfirm = false
                    onCancel()
                }) { Text("Cancel Schedule", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = { showCancelConfirm = false }) { Text("Keep") }
            }
        )
    }
}