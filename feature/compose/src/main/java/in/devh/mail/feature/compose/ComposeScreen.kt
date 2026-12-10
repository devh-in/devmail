@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package `in`.devh.mail.feature.compose

import `in`.devh.mail.core.network.provider.SendAsAlias
import `in`.devh.mail.core.data.repository.EmailContact
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.material.icons.rounded.Drafts
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import `in`.devh.mail.ui.theme.cornerShape
import `in`.devh.mail.ui.components.SlideSheet
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.TextButton
import android.webkit.WebView
import android.webkit.WebSettings
import androidx.compose.runtime.DisposableEffect
import android.view.ViewGroup
import android.graphics.Color
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ShortText
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.toArgb
import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import coil.compose.AsyncImage
import `in`.devh.mail.data.model.EmailAttachment
import android.net.Uri
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.launch

private fun resolveAttachmentMimeType(contentResolver: android.content.ContentResolver, uri: Uri, name: String): String {
    var mimeType = contentResolver.getType(uri) ?: "application/octet-stream"
    if (mimeType != "application/octet-stream") return mimeType
    val lower = name.lowercase()
    return when {
        lower.endsWith(".png") -> "image/png"
        lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
        lower.endsWith(".gif") -> "image/gif"
        lower.endsWith(".webp") -> "image/webp"
        else -> mimeType
    }
}

private fun addPickedAttachment(
    contentResolver: android.content.ContentResolver,
    uri: Uri,
    onResult: (name: String, size: Long, mimeType: String) -> Unit
) {
    var name = "attachment"
    var size = 0L
    contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val nameIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
            if (nameIdx != -1) name = cursor.getString(nameIdx)
            if (sizeIdx != -1) size = cursor.getLong(sizeIdx)
        }
    }
    onResult(name, size, resolveAttachmentMimeType(contentResolver, uri, name))
}

@Composable
private fun TemplatesModal(
    templates: List<`in`.devh.mail.core.data.settings.EmailTemplate>,
    onDismiss: () -> Unit,
    onApply: (String, String) -> Unit
) {
    SlideSheet(onDismiss = onDismiss, title = "Templates") {
        if (templates.isEmpty()) {
            `in`.devh.mail.ui.components.EmptyStateView(
                illustration = `in`.devh.mail.ui.components.IllustrationType.SEARCH_EMPTY,
                title = "No templates yet",
                subtitle = "Add them in Settings",
                modifier = Modifier.height(200.dp)
            )
        } else {
            templates.forEach { template ->
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .clickable { onApply(template.subject, template.body); onDismiss() }
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = template.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                        if (template.subject.isNotEmpty()) {
                            Text(text = template.subject, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DraftsModal(
    drafts: List<`in`.devh.mail.data.model.EmailThread>,
    onDismiss: () -> Unit,
    onSelect: (`in`.devh.mail.data.model.EmailThread) -> Unit,
    onQuickSend: (`in`.devh.mail.data.model.EmailThread) -> Unit,
    onDelete: (String) -> Unit
) {
    var showMenuForDraft by remember { mutableStateOf<String?>(null) }
    SlideSheet(onDismiss = onDismiss, title = "Drafts") {
        if (drafts.isEmpty()) {
            `in`.devh.mail.ui.components.EmptyStateView(
                illustration = `in`.devh.mail.ui.components.IllustrationType.INBOX_ZERO,
                title = "No drafts",
                subtitle = "Emails you save will appear here",
                modifier = Modifier.height(200.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(drafts) { draft ->
                    Box {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = { onSelect(draft); onDismiss() },
                                    onLongClick = { showMenuForDraft = draft.threadId }
                                )
                                .padding(horizontal = 24.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = draft.subject.ifBlank { "(No subject)" },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = android.text.format.DateUtils.getRelativeTimeSpanString(draft.date).toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = draft.snippet.ifBlank { "(No body)" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            IconButton(
                                shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { onQuickSend(draft); onDismiss() },
                                modifier = Modifier.size(40.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send",
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                        `in`.devh.mail.ui.design.DevmailMenu(showMenuForDraft == draft.threadId, { showMenuForDraft = null }) {
                            DropdownMenuItem(
                                text = { Text("Edit Draft") },
                                onClick = { showMenuForDraft = null; onSelect(draft); onDismiss() }
                            )
                            DropdownMenuItem(
                                text = { Text("Change Address") },
                                onClick = { showMenuForDraft = null; onSelect(draft); onDismiss() }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete Draft", color = MaterialTheme.colorScheme.error) },
                                onClick = { showMenuForDraft = null; onDelete(draft.threadId) }
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ComposeDialogs(state: ComposeUiState, viewModel: ComposeViewModel, use24HourTime: Boolean, onSchedule: (Long) -> Unit) {
    if (state.showConfirmSendDialog) {
        `in`.devh.mail.ui.design.DevmailAlertDialog(
            onDismissRequest = { viewModel.dismissConfirmSend() },
            title = { Text("Confirm Send") },
            text = { Text("Are you sure you want to send this email?") },
            confirmButton = {
                `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = { viewModel.confirmSend() }) {
                    Text("Send")
                }
            },
            dismissButton = {
                `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = { viewModel.dismissConfirmSend() }) {
                    Text("Cancel")
                }
            }
        )
    }
    if (state.showSchedulePicker) {
        ScheduleSendDialog(
            use24HourTime = use24HourTime,
            onDismiss = { viewModel.dismissSchedulePicker() },
            onSchedule = onSchedule
        )
    }
}

@Composable
private fun TopBarActions(state: ComposeUiState, viewModel: ComposeViewModel) {
    var showTemplates by remember { androidx.compose.runtime.mutableStateOf(false) }
    val templates by viewModel.templatesFlow.collectAsState(initial = emptyList())
    IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { showTemplates = true }) {
        Icon(
            imageVector = Icons.Rounded.Description,
            contentDescription = "Templates",
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        )
    }
    if (showTemplates) {
        TemplatesModal(
            templates = templates,
            onDismiss = { showTemplates = false },
            onApply = { subj, body -> viewModel.applyTemplate(subj, body) }
        )
    }
    IconButton(
        shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { viewModel.showSchedulePicker() },
        enabled = state.to.isNotBlank()
    ) {
        Icon(
            imageVector = Icons.Rounded.Schedule,
            contentDescription = "Schedule",
            tint = if (state.to.isNotBlank())
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            else
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
        )
    }
}

@Composable
private fun SentAnimationOverlay(scheduled: Boolean) {
    val dk = `in`.devh.mail.ui.design.rememberDK()
    if (dk != null) {
        Box(Modifier.fillMaxSize().background(dk.t.bg), contentAlignment = Alignment.Center) {
            `in`.devh.mail.ui.design.DText(if (scheduled) "> scheduled" else "> sent", 20f, dk.t.acc, weight = 800, family = dk.family)
        }
        return
    }
    Box(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background.copy(alpha = 0.85f)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(imageVector = Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(80.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(16.dp))
            Text(text = "Sent!", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ComposeScreen(
    viewModel: ComposeViewModel,
    onBack: () -> Unit,
    onSent: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val suggestions by viewModel.suggestions.collectAsState()
    val use24HourTime by viewModel.use24HourTime.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val canSend = state.to.isNotBlank()
    val showSentAnimation = remember { mutableStateOf(false) }
    var showDrafts by remember { mutableStateOf(false) }
    val drafts by viewModel.drafts.collectAsState()
    val editor = remember { arrayOfNulls<WebView>(1) }
    // The JS bridge can drop or reorder updates, so read what the editor actually holds
    // before sending or saving instead of trusting the last pushed value.
    val withLatestBody: (() -> Unit) -> Unit = { then ->
        val wv = editor[0]
        if (wv == null) then() else wv.evaluateJavascript("document.body.innerHTML") { raw ->
            runCatching { org.json.JSONTokener(raw).nextValue() as? String }.getOrNull()?.let { viewModel.updateBody(it) }
            then()
        }
    }

    val handleBack = {
        if (!state.isSending && !state.isSent && viewModel.isEditingScheduled) {
            viewModel.saveScheduledEdits()?.let { android.widget.Toast.makeText(context, it, android.widget.Toast.LENGTH_SHORT).show() }
        } else if (!state.isSending && !state.isSent) {
            viewModel.saveDraft()
            if (state.to.isNotBlank() || state.subject.isNotBlank() || state.body.isNotBlank()) {
                android.widget.Toast.makeText(context, "Draft saved", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
        onBack()
    }
    BackHandler(onBack = handleBack)
    val contentResolver = context.contentResolver
    var showAttachmentPicker by remember { mutableStateOf(false) }
    val photoVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.let { intentData ->
                val clipData = intentData.clipData
                if (clipData != null) {
                    for (i in 0 until clipData.itemCount) {
                        val uri = clipData.getItemAt(i).uri
                        addPickedAttachment(contentResolver, uri) { name, size, mimeType ->
                            viewModel.addAttachment(EmailAttachment(uri, name, size, mimeType))
                        }
                    }
                } else {
                    intentData.data?.let { uri ->
                        addPickedAttachment(contentResolver, uri) { name, size, mimeType ->
                            viewModel.addAttachment(EmailAttachment(uri, name, size, mimeType))
                        }
                    }
                }
            }
        }
    }
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        uris.forEach { uri -> addPickedAttachment(contentResolver, uri) { name, size, mimeType ->
            viewModel.addAttachment(EmailAttachment(uri, name, size, mimeType))
        } }
    }
    LaunchedEffect(state.isSent) {
        if (state.isSent) {
            showSentAnimation.value = true
            kotlinx.coroutines.delay(1500)
            onSent()
        }
    }
    LaunchedEffect(state.error) {
        state.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.dismissError()
        }
    }
    val scheduleWithBody: (Long) -> Unit = { millis -> withLatestBody { viewModel.scheduleSend(millis) } }
    ComposeDialogs(state, viewModel, use24HourTime, scheduleWithBody)
    if (showDrafts) {
        DraftsModal(
            drafts = drafts,
            onDismiss = { showDrafts = false },
            onSelect = { draft ->
                viewModel.loadDraft(draft)
            },
            onQuickSend = { draft ->
                viewModel.loadDraft(draft)
                viewModel.send()
            },
            onDelete = { draftId -> viewModel.deleteDraft(draftId) }
        )
    }
    if (showAttachmentPicker) {
        AttachmentPickerSheet(
            onDismiss = { showAttachmentPicker = false },
            onSelectImages = {
                showAttachmentPicker = false
                val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "image/*"
                    putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "video/*"))
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                }
                photoVideoLauncher.launch(intent)
            },
            onSelectFiles = {
                showAttachmentPicker = false
                filePickerLauncher.launch(arrayOf("*/*"))
            }
        )
    }
    val designStyle = `in`.devh.mail.ui.design.LocalDesignStyle.current
    val designed = designStyle != `in`.devh.mail.ui.design.DesignStyle.MATERIAL
    val designDark = `in`.devh.mail.ui.design.LocalDesignDark.current
    val dt = remember(designStyle, designDark) { `in`.devh.mail.ui.design.designTokens(designStyle, designDark) }
    var designShowCc by remember { mutableStateOf(false) }
    var dayPick by remember { mutableStateOf<Long?>(null) }
    var designTemplates by remember { mutableStateOf(false) }
    val templatesForDesign by viewModel.templatesFlow.collectAsState(initial = emptyList())
    if (designTemplates) {
        TemplatesModal(templates = templatesForDesign, onDismiss = { designTemplates = false }, onApply = { subj, body -> viewModel.applyTemplate(subj, body) })
    }
    val chrome = ComposeChrome(
        title = when (state.mode) { ComposeMode.NEW -> "New message"; ComposeMode.REPLY -> "Replying to"; ComposeMode.FORWARD -> "Forwarding" },
        to = state.to, onTo = viewModel::updateTo, toEnabled = state.mode != ComposeMode.REPLY,
        cc = state.cc, onCc = viewModel::updateCc, bcc = state.bcc, onBcc = viewModel::updateBcc,
        subject = state.subject, onSubject = viewModel::updateSubject,
        canSend = canSend, sending = state.isSending, use24 = use24HourTime, attachmentCount = state.attachments.size,
        scheduledAt = state.scheduledAt,
        onClose = handleBack, onTemplates = { designTemplates = true }, onSchedulePicker = { viewModel.showSchedulePicker() },
        onSchedule = scheduleWithBody,
        onAttach = { showAttachmentPicker = true }, onDrafts = { showDrafts = true },
        onSend = { withLatestBody { viewModel.send() } },
    )
    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
        containerColor = if (designed) dt.bg else MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(
            top = if (designed) 0.dp else WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
            bottom = 0.dp
        ),
        topBar = {
            if (designed) { DesignComposeTop(designStyle, dt, chrome); return@Scaffold }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = handleBack) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.onSurface)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when (state.mode) {
                        ComposeMode.NEW -> "New message"
                        ComposeMode.REPLY -> "Reply"
                        ComposeMode.FORWARD -> "Forward"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f)
                )
                TopBarActions(state, viewModel)
            }
        },
        bottomBar = {
            if (designed) { DesignComposeBottom(designStyle, dt, chrome, dayPick); return@Scaffold }
            ComposeBottomBar(
                isSending = state.isSending,
                isSent = state.isSent,
                canSend = canSend,
                onAttach = { showAttachmentPicker = true },
                onDraftsClick = { showDrafts = true },
                onSend = { withLatestBody { viewModel.send() } }
            )
        },
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { `in`.devh.mail.ui.design.DevmailSnackbar(it) }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                // Both bottom bars ride above the keyboard (they apply imePadding), so Scaffold's padding
                // already includes the keyboard height; padding for it again squeezed the fields away.
                .verticalScroll(rememberScrollState())
        ) {
            if (designed) {
                FromFieldSection(
                    state = state,
                    onToggleCcBcc = { designShowCc = !designShowCc },
                    onSelectAlias = { viewModel.selectAlias(it) },
                    onSelectAccount = { viewModel.selectAccount(it) },
                    onToggleFromDropdown = { viewModel.toggleFromDropdown() },
                    onDismissFromDropdown = { viewModel.dismissFromDropdown() }
                )
                DesignComposeFields(designStyle, dt, chrome, designShowCc) { designShowCc = !designShowCc }
                SuggestionsDropdown(
                    suggestions = suggestions,
                    onSelectContact = { viewModel.selectSuggestion(it) }
                )
            }
            if (!designed) {
            var showCcBcc by remember { androidx.compose.runtime.mutableStateOf(false) }
            // From field with alias selector
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            FromFieldSection(
                state = state,
                onToggleCcBcc = { showCcBcc = !showCcBcc },
                onSelectAlias = { viewModel.selectAlias(it) },
                onSelectAccount = { viewModel.selectAccount(it) },
                onToggleFromDropdown = { viewModel.toggleFromDropdown() },
                onDismissFromDropdown = { viewModel.dismissFromDropdown() }
            )
            ComposeTextField(
                value = state.to,
                onValueChange = viewModel::updateTo,
                label = "To",
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface
                ),
                enabled = state.mode != ComposeMode.REPLY
            )
            SuggestionsDropdown(
                suggestions = suggestions,
                onSelectContact = { viewModel.selectSuggestion(it) }
            )
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            AnimatedVisibility(visible = showCcBcc) {
                CcBccFields(
                    cc = state.cc,
                    bcc = state.bcc,
                    onCcChange = viewModel::updateCc,
                    onBccChange = viewModel::updateBcc
                )
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            ComposeTextField(
                value = state.subject,
                onValueChange = viewModel::updateSubject,
                label = "Subject",
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface
                )
            )
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            }
            AnimatedVisibility(visible = state.attachments.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.attachments) { attachment ->
                        AttachmentPreview(
                            attachment = attachment,
                            onRemove = { viewModel.removeAttachment(attachment) }
                        )
                    }
                }
            }
            if (state.attachments.isNotEmpty()) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            androidx.compose.runtime.key(state.bodyRevision) {
                ComposeBodyEditor(
                    initialBody = state.body,
                    onBodyChanged = viewModel::updateBody,
                    onWebView = { editor[0] = it }
                )
            }
            val originalBody = state.originalBody
            if (originalBody != null) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                )
                QuotedBodySection(originalBody = originalBody)
            }

            Spacer(Modifier.height(96.dp))
        }
    }
    AnimatedVisibility(
        visible = showSentAnimation.value,
        enter = fadeIn(animationSpec = spring()) + scaleIn(
            initialScale = 0.5f,
            animationSpec = spring(dampingRatio = 0.5f, stiffness = 300f)
        ),
        exit = fadeOut() + scaleOut(),
        modifier = Modifier.fillMaxSize()
    ) {
        SentAnimationOverlay(scheduled = state.scheduledAt != null)
    }
    }
}
@Composable
private fun ComposeTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    textStyle: TextStyle,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    minHeight: Int = 0
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        textStyle = textStyle,
        singleLine = singleLine,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (minHeight > 0) Modifier.height(minHeight.dp)
                else Modifier
            )
            .padding(horizontal = 20.dp, vertical = 14.dp),
        decorationBox = { innerTextField ->
            if (value.isEmpty()) {
                Text(
                    text = label,
                    style = textStyle.copy(
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                        fontWeight = FontWeight.Normal
                    )
                )
            }
            innerTextField()
        }
    )
}
@Composable
private fun FormattingToolbar(
    webView: WebView?,
    formattingState: FormattingState,
    modifier: Modifier = Modifier
) {
    val ds = `in`.devh.mail.ui.design.LocalDesignStyle.current
    val tk = if (ds != `in`.devh.mail.ui.design.DesignStyle.MATERIAL) `in`.devh.mail.ui.design.designTokens(ds, `in`.devh.mail.ui.design.LocalDesignDark.current) else null
    val activeTint = tk?.acc ?: MaterialTheme.colorScheme.primary
    val inactiveTint = tk?.dim ?: MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
    val btnModifier = Modifier.size(36.dp)
    fun tintedConfig(command: String, description: String, isActive: Boolean, value: String = "null") =
        FormatButtonConfig(command, description, isActive, activeTint, inactiveTint, value)
    val configs = listOf(
        tintedConfig("bold", "Bold", formattingState.isBold),
        tintedConfig("italic", "Italic", formattingState.isItalic),
        tintedConfig("underline", "Underline", formattingState.isUnderline),
    )
    val icons: List<@Composable () -> androidx.compose.ui.graphics.vector.ImageVector> = listOf(
        { Icons.Rounded.FormatBold }, { Icons.Rounded.FormatItalic }, { Icons.Rounded.FormatUnderlined }
    )
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        configs.zip(icons).forEach { (cfg, icon) -> FormatButton(webView, btnModifier, cfg, icon) }
        Spacer(modifier = Modifier.width(8.dp))
        FormatButton(webView, btnModifier, tintedConfig("insertUnorderedList", "Bullet list", formattingState.isBullet)) { Icons.AutoMirrored.Rounded.FormatListBulleted }
        FormatButton(webView, btnModifier, tintedConfig("insertOrderedList", "Numbered list", formattingState.isNumber)) { Icons.Rounded.FormatListNumbered }
        FormatButton(webView, btnModifier, tintedConfig("formatBlock", "Quote", formattingState.isQuote, "'<blockquote>'")) { Icons.AutoMirrored.Rounded.ShortText }
        Spacer(modifier = Modifier.weight(1f))
    }
}

private data class FormattingState(
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val isBullet: Boolean = false,
    val isNumber: Boolean = false,
    val isQuote: Boolean = false
)

private data class FormatButtonConfig(
    val command: String,
    val description: String,
    val isActive: Boolean,
    val activeTint: androidx.compose.ui.graphics.Color,
    val inactiveTint: androidx.compose.ui.graphics.Color,
    val value: String = "null"
)

@Composable
private fun FormatButton(
    webView: WebView?,
    modifier: Modifier,
    config: FormatButtonConfig,
    icon: @Composable () -> androidx.compose.ui.graphics.vector.ImageVector
) {
    val jsValue = if (config.command == "formatBlock") config.value else "null"
    IconButton(
        shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { webView?.evaluateJavascript("document.execCommand('${config.command}',false,$jsValue);reportFmt();", null) },
        modifier = modifier
    ) {
        Icon(icon(), config.description, tint = if (config.isActive) config.activeTint else config.inactiveTint, modifier = Modifier.size(20.dp))
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleSendDialog(
    use24HourTime: Boolean,
    onDismiss: () -> Unit,
    onSchedule: (Long) -> Unit
) {
    var step by remember { androidx.compose.runtime.mutableStateOf(0) }
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis() + 3600000)
    val timePickerState = rememberTimePickerState(
        initialHour = (java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) + 1) % 24,
        initialMinute = 0,
        is24Hour = use24HourTime
    )
    if (step == 0) {
        DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = { step = 1 }) { Text("Next") }
            },
            dismissButton = {
                `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = onDismiss) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    } else {
        `in`.devh.mail.ui.design.DevmailAlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Select time") },
            text = {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = {
                    val dateMillis = datePickerState.selectedDateMillis ?: System.currentTimeMillis()
                    val cal = java.util.Calendar.getInstance().apply {
                        timeInMillis = dateMillis
                        set(java.util.Calendar.HOUR_OF_DAY, timePickerState.hour)
                        set(java.util.Calendar.MINUTE, timePickerState.minute)
                        set(java.util.Calendar.SECOND, 0)
                        set(java.util.Calendar.MILLISECOND, 0)
                    }
                    onSchedule(cal.timeInMillis)
                }) { Text("Schedule") }
            },
            dismissButton = {
                `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = onDismiss) { Text("Cancel") }
            }
        )
    }
}


@Composable
private fun SuggestionsDropdown(
    suggestions: List<EmailContact>,
    onSelectContact: (EmailContact) -> Unit
) {
    AnimatedVisibility(
        visible = suggestions.isNotEmpty(),
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(horizontal = 20.dp)
        ) {
            suggestions.forEach { contact ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectContact(contact) }
                        .padding(horizontal = 4.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = contact.name.first().uppercase(),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = contact.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (contact.email != contact.name) {
                            Text(
                                text = contact.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            )
                        }
                    }
                }
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                )
            }
        }
    }
}

@Composable
private fun FromFieldSection(
    state: ComposeUiState,
    onToggleCcBcc: () -> Unit,
    onSelectAlias: (SendAsAlias) -> Unit,
    onSelectAccount: (`in`.devh.mail.core.data.auth.UserProfile) -> Unit,
    onToggleFromDropdown: () -> Unit,
    onDismissFromDropdown: () -> Unit
) {
    val showDropdown = if (state.unifiedMode && state.allAccounts.size > 1) {
        true
    } else {
        state.fromAliases.size > 1
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "From",
            style = MaterialTheme.typography.bodyLarge.copy(
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            )
        )
        Spacer(modifier = Modifier.width(8.dp))
        if (!showDropdown) {
            Text(
                text = state.from,
                style = MaterialTheme.typography.bodyLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.weight(1f)
            )
        } else {
            androidx.compose.foundation.layout.Box(modifier = Modifier.weight(1f)) {
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier
                        .clickable(
                            interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = androidx.compose.material3.ripple()
                        ) { onToggleFromDropdown() }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = state.from,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.ArrowDropDown,
                        contentDescription = "Select sender",
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
                `in`.devh.mail.ui.design.DevmailMenu(state.showFromDropdown, { onDismissFromDropdown() }) {
                if (state.unifiedMode && state.allAccounts.size > 1) {
                    state.allAccounts.forEach { account ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = account.displayName.ifEmpty { account.email },
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = account.email,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            onClick = { onSelectAccount(account) }
                        )
                    }
                } else {
                    state.fromAliases.forEach { alias ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = alias.displayName.ifEmpty { alias.email },
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = alias.email,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            onClick = { onSelectAlias(alias) }
                        )
                    }
                }
            }
        }
        }
        Spacer(Modifier.width(8.dp))
        `in`.devh.mail.ui.design.DevmailTextButton(
            shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = { onToggleCcBcc() },
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
        ) {
            Text(
                text = "Cc/Bcc",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun CcBccFields(
    cc: String,
    bcc: String,
    onCcChange: (String) -> Unit,
    onBccChange: (String) -> Unit
) {
    Column {
        ComposeTextField(
            value = cc,
            onValueChange = onCcChange,
            label = "Cc",
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = MaterialTheme.colorScheme.onSurface
            )
        )
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        ComposeTextField(
            value = bcc,
            onValueChange = onBccChange,
            label = "Bcc",
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = MaterialTheme.colorScheme.onSurface
            )
        )
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
    }
}

@Composable
private fun ComposeBodyEditor(
    initialBody: String,
    onBodyChanged: (String) -> Unit,
    onWebView: (WebView?) -> Unit = {}
) {
    var bodyWebView by remember { mutableStateOf<WebView?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            onWebView(null)
            bodyWebView?.apply { removeAllViews(); destroy() }
            bodyWebView = null
        }
    }
    val edStyle = `in`.devh.mail.ui.design.LocalDesignStyle.current
    val edTokens = if (edStyle != `in`.devh.mail.ui.design.DesignStyle.MATERIAL) `in`.devh.mail.ui.design.designTokens(edStyle, `in`.devh.mail.ui.design.LocalDesignDark.current) else null
    val bodyTextColor = "#%06X".format((edTokens?.ink ?: MaterialTheme.colorScheme.onBackground).toArgb() and 0xFFFFFF)
    val bodyFont = if (edStyle == `in`.devh.mail.ui.design.DesignStyle.SHELL) "'JetBrains Mono',ui-monospace,monospace" else "-apple-system,'Helvetica Neue',Arial,sans-serif"
    var isBold by remember { mutableStateOf(false) }
    var isItalic by remember { mutableStateOf(false) }
    var isUnderline by remember { mutableStateOf(false) }
    var isBullet by remember { mutableStateOf(false) }
    var isNumber by remember { mutableStateOf(false) }
    var isQuote by remember { mutableStateOf(false) }
    FormattingToolbar(
        webView = bodyWebView,
        formattingState = FormattingState(isBold, isItalic, isUnderline, isBullet, isNumber, isQuote),
        modifier = Modifier.padding(horizontal = 12.dp)
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 150.dp)
            .padding(horizontal = 4.dp)
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
                val fmtCallback = { json: String ->
                    mainHandler.post {
                        try {
                            val o = org.json.JSONObject(json)
                            isBold = o.optBoolean("bold")
                            isItalic = o.optBoolean("italic")
                            isUnderline = o.optBoolean("underline")
                            isBullet = o.optBoolean("bullet")
                            isNumber = o.optBoolean("number")
                            isQuote = o.optBoolean("quote")
                        } catch (e: Exception) { android.util.Log.w("ComposeScreen", "Failed to parse format state", e) }
                    }
                }
                object : WebView(ctx) {
                    // Tapping the body with the keyboard closed made the page ask its scrolling parent to bring the caret
                    // into view while the keyboard was still opening, which scrolled To/Cc/Subject away. Ignore that first
                    // request (the scroll position stays put, like when moving from To/Cc to the body).
                    private var focusedAt = 0L
                    override fun onFocusChanged(gainFocus: Boolean, direction: Int, previouslyFocusedRect: android.graphics.Rect?) {
                        if (gainFocus) focusedAt = android.os.SystemClock.uptimeMillis()
                        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect)
                    }
                    override fun requestRectangleOnScreen(rectangle: android.graphics.Rect?, immediate: Boolean): Boolean =
                        if (android.os.SystemClock.uptimeMillis() - focusedAt < 700) false else super.requestRectangleOnScreen(rectangle, immediate)
                }.apply {
                    setBackgroundColor(Color.TRANSPARENT)
                    settings.javaScriptEnabled = true
                    settings.cacheMode = WebSettings.LOAD_NO_CACHE
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    addJavascriptInterface(object {
                        @JavascriptInterface
                        fun onBodyChanged(html: String) { onBodyChanged(stripInlineColors(html)) }
                        @JavascriptInterface
                        fun onFormatStateChanged(json: String) { fmtCallback(json) }
                    }, "Android")
                    val html = buildString {
                        append("""<!DOCTYPE html><html><head><meta name="viewport" content="width=device-width,initial-scale=1.0"><style>
                            body{font-family:$bodyFont;font-size:15px;line-height:1.6;margin:12px 16px;padding:0;color:$bodyTextColor;background:transparent;min-height:280px;word-break:break-word;overflow-wrap:break-word;} ol,ul{margin:4px 0;padding-left:22px;} blockquote{margin:4px 0;padding-left:10px;border-left:2px solid #888;}
                        </style></head><body contenteditable="true">""")
                        if (initialBody.isNotEmpty()) append(initialBody)
                        append("""</body></html>""")
                    }
                    loadDataWithBaseURL(null, html.trimIndent(), "text/html", "UTF-8", null)
                    setWebViewClient(object : android.webkit.WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String) {
                            view.evaluateJavascript("""
                                function reportFmt(){Android.onFormatStateChanged(JSON.stringify({bold:document.queryCommandState('bold'),italic:document.queryCommandState('italic'),underline:document.queryCommandState('underline'),bullet:document.queryCommandState('insertUnorderedList'),number:document.queryCommandState('insertOrderedList'),quote:document.queryCommandState('formatBlock')=='blockquote'}));}
                                document.body.addEventListener('input',function(){Android.onBodyChanged(document.body.innerHTML);reportFmt();});
                                document.body.addEventListener('mouseup',reportFmt);
                                document.body.addEventListener('keyup',reportFmt);
                                setTimeout(reportFmt,200);
                            """.trimIndent(), null)
                            // Only now: reading the body of a page still loading returns "" and would wipe it.
                            onWebView(view)
                        }
                    })
                    bodyWebView = this
                }
            }
        )
    }
}

@Composable
private fun QuotedBodySection(originalBody: String) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val bodyTextColor = "#%06X".format(MaterialTheme.colorScheme.onBackground.toArgb() and 0xFFFFFF)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 200.dp)
            .padding(horizontal = 4.dp)
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    setBackgroundColor(Color.TRANSPARENT)
                    settings.javaScriptEnabled = false
                    // Same darkening the reader uses, so mail with its own dark text stays legible.
                    if (dark && androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.ALGORITHMIC_DARKENING)) {
                        androidx.webkit.WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, true)
                    }
                    settings.cacheMode = WebSettings.LOAD_NO_CACHE
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    val quoted = buildString {
                        append("""<!DOCTYPE html><html><head><meta name="viewport" content="width=device-width,initial-scale=1.0"><style>
                            body{font-family:-apple-system,'Helvetica Neue',Arial,sans-serif;font-size:13px;line-height:1.4;margin:8px 16px;padding:0;color:$bodyTextColor;word-break:break-word;overflow-wrap:break-word;opacity:0.75;}
                            img{max-width:100%;height:auto;}
                            blockquote,.gmail_quote,.gmail_extra,.yahoo_quoted,.moz-cite-prefix,[name="quoted-content"]{display:none!important;}
                        </style></head><body>""")
                        append(originalBody)
                        append("""</body></html>""")
                    }
                    loadDataWithBaseURL(null, quoted.trimIndent(), "text/html", "UTF-8", null)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ComposeBottomBar(
    isSending: Boolean,
    isSent: Boolean,
    canSend: Boolean,
    onAttach: () -> Unit,
    onDraftsClick: () -> Unit,
    onSend: () -> Unit
) {
    val ext = `in`.devh.mail.ui.theme.DevmailTheme.extendedColors
    val onBar = MaterialTheme.colorScheme.onSurface
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 12.dp)
    ) {
        Surface(
            shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
            shadowElevation = 3.dp,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = onDraftsClick, enabled = !isSending && !isSent) {
                    Icon(
                        imageVector = Icons.Rounded.Drafts,
                        contentDescription = "Drafts",
                        tint = onBar.copy(alpha = 0.75f)
                    )
                }
                IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = onAttach, enabled = !isSending && !isSent) {
                    Icon(
                        imageVector = Icons.Rounded.AttachFile,
                        contentDescription = "Attach",
                        tint = onBar.copy(alpha = 0.75f)
                    )
                }
                Spacer(Modifier.weight(1f))
                when {
                    isSending -> LoadingIndicator(
                        modifier = Modifier.size(44.dp),
                        color = MaterialTheme.colorScheme.primary
                    )
                    !isSent -> Button(
                        onClick = onSend,
                        enabled = canSend,
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.highlight,
                            contentColor = ext.onHighlight
                        ),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 24.dp, vertical = 14.dp)
                    ) {
                        Text("Send", fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SlideToSendControl(
    canSend: Boolean,
    onSend: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val thumbSize = 48.dp
    val thumbPadding = 0.dp

    var trackWidthPx by remember { mutableStateOf(0f) }
    val maxOffset by remember(trackWidthPx) {
        derivedStateOf {
            with(density) { (trackWidthPx - thumbSize.toPx() - thumbPadding.toPx() * 2).coerceAtLeast(0f) }
        }
    }

    val thumbOffset = remember { Animatable(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var hasTriggeredHaptic by remember { mutableStateOf(false) }
    var completing by remember { mutableStateOf(false) }

    val progress = if (maxOffset > 0f) (thumbOffset.value / maxOffset).coerceIn(0f, 1f) else 0f
    val sendThreshold = 0.82f
    val morphed = progress >= 0.6f

    val infiniteTransition = rememberInfiniteTransition(label = "slideHint")
    val hintOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hintOffset"
    )

    Box(
        modifier = modifier
            .height(48.dp)
            .onGloballyPositioned { trackWidthPx = it.size.width.toFloat() }
            .clip(cornerShape(24.dp))
            .background(
                if (canSend) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainerHigh
            )
            .border(
                width = 1.dp,
                color = if (canSend)
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                else
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                shape = cornerShape(24.dp)
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(with(density) { (thumbOffset.value + thumbSize.toPx() + thumbPadding.toPx()).toDp() })
                .clip(cornerShape(24.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f + 0.18f * progress))
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = thumbSize + thumbPadding * 2)
                .alpha((1f - progress * 1.6f).coerceIn(0f, 1f)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = if (canSend) "Slide to send" else "Add a recipient",
                style = MaterialTheme.typography.labelMedium,
                color = if (canSend)
                    MaterialTheme.colorScheme.onPrimaryContainer
                else
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                maxLines = 1
            )
        }

        Box(
            modifier = Modifier
                .padding(thumbPadding)
                .offset { IntOffset(x = thumbOffset.value.toInt(), y = 0) }
                .size(thumbSize)
                .scale(if (isDragging) 1.1f else 1f)
                .clip(CircleShape)
                .background(
                    if (canSend) MaterialTheme.colorScheme.tertiaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHighest
                )
                .border(
                    width = if (canSend) 0.dp else 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    shape = CircleShape
                )
                .pointerInput(canSend, maxOffset) {
                    if (!canSend) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { isDragging = true; hasTriggeredHaptic = false },
                        onDragEnd = {
                            isDragging = false
                            val reached = maxOffset > 0f && thumbOffset.value / maxOffset >= sendThreshold
                            scope.launch {
                                if (reached && !completing) {
                                    completing = true
                                    thumbOffset.animateTo(maxOffset, spring(dampingRatio = 0.7f, stiffness = 400f))
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSend()
                                } else {
                                    thumbOffset.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 300f))
                                }
                            }
                        },
                        onDragCancel = {
                            isDragging = false
                            scope.launch { thumbOffset.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 300f)) }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            scope.launch {
                                thumbOffset.snapTo((thumbOffset.value + dragAmount).coerceIn(0f, maxOffset))
                            }
                            if (!hasTriggeredHaptic && maxOffset > 0f && thumbOffset.value / maxOffset >= sendThreshold) {
                                hasTriggeredHaptic = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (morphed) Icons.Rounded.CheckCircle else Icons.AutoMirrored.Rounded.Send,
                contentDescription = null,
                tint = if (canSend) MaterialTheme.colorScheme.onTertiaryContainer
                       else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier
                    .size(20.dp)
                    .offset(x = if (canSend && !isDragging && progress < 0.05f) (hintOffset * 3).dp else 0.dp)
            )
        }
    }
}

@Composable
fun AttachmentPreview(
    attachment: EmailAttachment,
    onRemove: () -> Unit
) {
    `in`.devh.mail.ui.components.AttachmentPreviewCard(
        name = attachment.name,
        mimeType = attachment.mimeType,
        size = attachment.size,
        thumbnailUri = attachment.uri,
        onRemove = onRemove,
        mode = `in`.devh.mail.ui.components.PreviewMode.THUMBNAIL
    )
}

@Composable
private fun AttachmentPickerSheet(
    onDismiss: () -> Unit,
    onSelectImages: () -> Unit,
    onSelectFiles: () -> Unit
) {
    SlideSheet(onDismiss = onDismiss) {
        Spacer(modifier = androidx.compose.ui.Modifier.height(24.dp))

        Row(
            modifier = androidx.compose.ui.Modifier
                .fillMaxWidth()
                .clickable(onClick = onSelectImages)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            androidx.compose.material3.Icon(
                imageVector = androidx.compose.material.icons.Icons.Rounded.Image,
                contentDescription = "Gallery",
                tint = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                modifier = androidx.compose.ui.Modifier.size(24.dp)
            )
            Spacer(modifier = androidx.compose.ui.Modifier.width(16.dp))
            androidx.compose.material3.Text("Photos & Videos", style = androidx.compose.material3.MaterialTheme.typography.bodyLarge)
        }

        Row(
            modifier = androidx.compose.ui.Modifier
                .fillMaxWidth()
                .clickable(onClick = onSelectFiles)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            androidx.compose.material3.Icon(
                imageVector = androidx.compose.material.icons.Icons.Rounded.Folder,
                contentDescription = "Files",
                tint = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                modifier = androidx.compose.ui.Modifier.size(24.dp)
            )
            Spacer(modifier = androidx.compose.ui.Modifier.width(16.dp))
            androidx.compose.material3.Text("Browse Files", style = androidx.compose.material3.MaterialTheme.typography.bodyLarge)
        }
    }
}


/** The editor shows the app's text colour; it must not leak into the mail as inline colours (white-on-white for the reader). */
private fun stripInlineColors(html: String): String {
    if (!html.contains("style", ignoreCase = true)) return html
    val decl = Regex("""(?i)(?<![-\w])(?:color|background-color|background)\s*:\s*[^;"']*;?""")
    return html.replace(Regex("""(?i)style\s*=\s*"([^"]*)"""")) { m ->
        val cleaned = decl.replace(m.groupValues[1], "").trim()
        if (cleaned.isEmpty()) "" else "style=\"$cleaned\""
    }
}
