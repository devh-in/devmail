@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package `in`.devh.mail.feature.detail

import `in`.devh.mail.core.model.Brand

import androidx.compose.foundation.border
import `in`.devh.mail.ui.design.DesignStyle
import `in`.devh.mail.ui.design.LocalDesignStyle
import `in`.devh.mail.ui.components.AvatarCircle

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.text.TextUtils
import android.webkit.WebSettings
import android.webkit.WebView
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import `in`.devh.mail.ui.theme.cornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Surface
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalConfiguration
import `in`.devh.mail.data.model.EmailAttachmentInfo
import `in`.devh.mail.data.model.Email
import `in`.devh.mail.core.data.settings.EmailTheme

import `in`.devh.mail.util.normalizeEmailBody
import `in`.devh.mail.util.stripUnsafeHtml
import `in`.devh.mail.util.blockRemoteImageSources
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import `in`.devh.mail.ui.theme.MonoTween

import androidx.compose.material3.ModalBottomSheet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class EmailDisplayConfig(
    val isConversationView: Boolean = true,
    val fontScaleMultiplier: Float = 1f,
    val loadRemoteImages: Boolean = false,
    val emailTheme: EmailTheme = EmailTheme.AUTO,
    val showInlineImages: Boolean = true,
    val forceDarkMail: Boolean = true,
    val showInlineAttachments: Boolean = true,
    val isDeveloperMode: Boolean = false,
    val use24HourTime: Boolean = false,
    val currentUserEmail: String = "",
    /** True while the open-screen animation runs: the WebView is created afterwards so the slide stays smooth. */
    val deferHeavy: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EmailDetailScreen(
    viewModel: EmailDetailViewModel,
    onBack: () -> Unit,
    onReply: (to: String, subject: String, body: String, threadId: String, messageId: String) -> Unit = { _, _, _, _, _ -> },
    onForward: (subject: String, body: String, threadId: String, messageId: String) -> Unit = { _, _, _, _ -> },
    onFetchAttachment: suspend (String, String) -> ByteArray? = { _, _ -> null },
    onNavigateToAttachmentViewer: (messageId: String, attachmentId: String, mimeType: String, name: String) -> Unit = { _, _, _, _ -> },
    onSwitchThread: ((accountId: String, threadId: String) -> Unit)? = null
) {
    // Read settings from ViewModel (consolidated — no direct DataStore collection)
    val isConversationView by viewModel.isConversationView.collectAsState()
    val fontScaleMultiplier by viewModel.fontScaleMultiplier.collectAsState()
    val loadRemoteImages by viewModel.loadRemoteImages.collectAsState()
    val emailTheme by viewModel.emailTheme.collectAsState()
    val showInlineImages by viewModel.showInlineImages.collectAsState()
    val forceDarkMail by viewModel.forceDarkMail.collectAsState()
    val showInlineAttachments by viewModel.showInlineAttachments.collectAsState()
    val state by viewModel.state.collectAsState()
    val isStarred by viewModel.isStarred.collectAsState()
    val isDeveloperMode by viewModel.isDeveloperMode.collectAsState()
    val use24HourTime by viewModel.use24HourTime.collectAsState()
    val currentUserEmail by viewModel.currentUserEmail.collectAsState()

    var transitionDone by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(260)
        transitionDone = true
    }
    val designStyle = `in`.devh.mail.ui.design.LocalDesignStyle.current
    val designed = designStyle != `in`.devh.mail.ui.design.DesignStyle.MATERIAL
    val readerModel: ReaderModel? = if (designed) {
        val ok = state as? EmailDetailState.Success
        val latest = ok?.emails?.lastOrNull()
        val me = currentUserEmail
        fun clean(l: String) = l.split(",").map { it.trim() }.filter { it.isNotBlank() && !it.contains(me, ignoreCase = true) }
        val others = latest?.let { l -> (listOf(l.fromEmail) + clean(l.to) + clean(l.cc)).filter { it.isNotBlank() && !it.equals(me, ignoreCase = true) }.distinct().joinToString(", ") }.orEmpty()
        val replyTo = ok?.emails?.lastOrNull { it.fromEmail.isNotBlank() && !it.fromEmail.equals(me, ignoreCase = true) }?.fromEmail ?: latest?.to.orEmpty()
        ReaderModel(
            subject = latest?.subject?.ifBlank { "(no subject)" } ?: "",
            fromName = latest?.let { displayName(it.from) } ?: "",
            fromEmail = latest?.fromEmail.orEmpty(),
            to = latest?.to.orEmpty(),
            dateMillis = latest?.date ?: System.currentTimeMillis(),
            messageCount = ok?.emails?.size ?: 1,
            attachmentCount = ok?.emails?.sumOf { it.attachments.size } ?: 0,
            starred = isStarred, use24 = use24HourTime,
            onBack = onBack, onStar = { viewModel.toggleStar() },
            onArchive = { viewModel.archiveThread(onComplete = { onBack() }) },
            onTrash = { viewModel.trashThread(onComplete = { onBack() }) },
            onUnread = { viewModel.markUnread(onComplete = { onBack() }) },
            onReply = { latest?.let { onReply(replyTo, it.subject, it.body, it.threadId, it.id) } },
            onReplyAll = { latest?.let { onReply(others.ifBlank { replyTo }, it.subject, it.body, it.threadId, it.id) } },
            onForward = { latest?.let { onForward(it.subject, it.body, it.threadId, it.id) } },
            onSnooze = { viewModel.snoozeThread(it, onComplete = { onBack() }) },
        )
    } else null
    val designDark = `in`.devh.mail.ui.design.LocalDesignDark.current
    val dt = if (designed) androidx.compose.runtime.remember(designStyle, designDark) { `in`.devh.mail.ui.design.designTokens(designStyle, designDark) } else null
    val switchDensity = androidx.compose.ui.platform.LocalDensity.current
    val currentSwitch = androidx.compose.runtime.rememberUpdatedState(onSwitchThread)
    Scaffold(
        modifier = Modifier.pointerInput(viewModel) {
            // Swipe sideways to go to the next (left) / previous (right) mail of the list. Watches without consuming,
            // so scrolling and the mail body behave as before.
            val threshold = 110.dp.toPx()
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var dx = 0f; var dy = 0f
                var last: androidx.compose.ui.geometry.Offset? = null
                while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                    val ch = ev.changes.firstOrNull() ?: break
                    val prev = last
                    if (prev != null) { dx += ch.position.x - prev.x; dy += ch.position.y - prev.y }
                    last = ch.position
                    if (!ch.pressed) break
                }
                val sw = currentSwitch.value
                if (sw != null && kotlin.math.abs(dx) > threshold && kotlin.math.abs(dx) > 2.5f * kotlin.math.abs(dy)) {
                    val n = `in`.devh.mail.model.ReaderSequence.neighbour(viewModel.accountId, viewModel.currentThreadId, if (dx < 0) 1 else -1)
                    if (n != null) sw(n.accountId, n.threadId)
                }
            }
        },
        containerColor = if (dt != null) dt.bg else MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(
            top = if (designed) 0.dp else WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
            bottom = 0.dp
        ),
        bottomBar = { if (readerModel != null && dt != null) DesignReaderBottom(designStyle, dt, readerModel) },
        topBar = {
            if (readerModel != null && dt != null) { DesignReaderTop(designStyle, dt, readerModel); return@Scaffold }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onSurface)
                }
                Spacer(Modifier.weight(1f))
                // The four things you do to a thread.
                run {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { viewModel.archiveThread(onComplete = { onBack() }) }, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Rounded.Archive, contentDescription = "Archive", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
                        }
                        IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { viewModel.trashThread(onComplete = { onBack() }) }, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Move to trash", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
                        }
                        IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { viewModel.markUnread(onComplete = { onBack() }) }, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Rounded.MarkEmailUnread, contentDescription = "Mark unread", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
                        }
                        IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { viewModel.toggleStar() }, modifier = Modifier.size(44.dp)) {
                            AnimatedContent(
                                targetState = isStarred,
                                transitionSpec = {
                                    (fadeIn(MonoTween.fadeIn) + scaleIn(MonoTween.fadeIn)) togetherWith
                                            (fadeOut(MonoTween.fadeOut) + scaleOut(MonoTween.fadeOut))
                                },
                                label = "starToggle"
                            ) { starred ->
                                Icon(
                                    imageVector = if (starred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    contentDescription = if (starred) "Unstar" else "Star",
                                    tint = if (starred) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        DetailContent(
            state = state,
            padding = padding,
            config = EmailDisplayConfig(
                deferHeavy = !transitionDone,
                isConversationView = isConversationView,
                fontScaleMultiplier = fontScaleMultiplier,
                loadRemoteImages = loadRemoteImages,
                emailTheme = emailTheme,
                showInlineImages = showInlineImages,
                forceDarkMail = forceDarkMail,
                showInlineAttachments = showInlineAttachments,
                use24HourTime = use24HourTime,
                isDeveloperMode = isDeveloperMode,
                currentUserEmail = currentUserEmail
            ),
            onReply = onReply,
            onForward = onForward,
            onFetchAttachment = onFetchAttachment,
            onNavigateToAttachmentViewer = onNavigateToAttachmentViewer,
            onToggleGroup = { viewModel.expandEmails(it) },
            onRetry = { viewModel.retry() },
            onStarMessage = { id, starred -> viewModel.toggleEmailStar(id, starred) },
            onArchiveMessage = { id -> 
                val threadId = (state as? EmailDetailState.Success)?.emails?.firstOrNull()?.threadId
                if (threadId != null) {
                    viewModel.archiveEmail(id, threadId)
                }
            },
            onDeleteMessage = { id -> 
                val threadId = (state as? EmailDetailState.Success)?.emails?.firstOrNull()?.threadId
                if (threadId != null) {
                    viewModel.trashEmail(id, threadId)
                }
            }
        )
    }

}

@Composable
private fun DetailContent(
    state: EmailDetailState,
    padding: androidx.compose.foundation.layout.PaddingValues,
    config: EmailDisplayConfig,
    onReply: (to: String, subject: String, body: String, threadId: String, messageId: String) -> Unit,
    onForward: (subject: String, body: String, threadId: String, messageId: String) -> Unit,
    onFetchAttachment: suspend (String, String) -> ByteArray?,
    onNavigateToAttachmentViewer: (messageId: String, attachmentId: String, mimeType: String, name: String) -> Unit = { _, _, _, _ -> },
    onToggleGroup: (List<String>) -> Unit = {},
    onRetry: () -> Unit = {},
    onStarMessage: (String, Boolean) -> Unit = { _, _ -> },
    onArchiveMessage: (String) -> Unit = {},
    onDeleteMessage: (String) -> Unit = {}
) {
    when (val s = state) {
        is EmailDetailState.Error -> {
            `in`.devh.mail.ui.components.EmptyStateView(
                illustration = `in`.devh.mail.ui.components.IllustrationType.ERROR_CLOUD,
                title = "Something went wrong",
                subtitle = s.message,
                ctaText = "Retry",
                onCtaClick = onRetry,
                isError = true
            )
        }

        is EmailDetailState.Success -> {
            val emails = s.emails
            val items = s.items
            Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                val k = `in`.devh.mail.ui.design.rememberDK()
                if (s.isRefreshing && k != null) {
                    `in`.devh.mail.ui.design.DText("> refreshing…", 12.5f, k.dim, Modifier.padding(horizontal = 20.dp, vertical = 4.dp), family = k.family)
                } else if (s.isRefreshing) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (s.refreshError != null && k != null) {
                    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        `in`.devh.mail.ui.design.DText("! ${s.refreshError}", 12.5f, k.fg, Modifier.weight(1f), weight = 700, family = k.family, maxLines = 2)
                        `in`.devh.mail.ui.design.ShellAction(k, "retry", onRetry, strong = true)
                    }
                } else if (s.refreshError != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = s.refreshError,
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = onRetry) { Text("Retry") }
                    }
                }
                // Crossfade between the loading placeholder and the actual thread content
                // instead of hard-cutting between them — this removes the "pop" that made
                // opening an email feel like three separate screens stitched together.
                Crossfade(
                    targetState = emails.isEmpty(),
                    label = "emailDetailContent",
                    modifier = Modifier.weight(1f)
                ) { isEmpty ->
                    if (isEmpty && !s.isRefreshing) {
                        // Nothing to show and nothing loading: never spin forever.
                        `in`.devh.mail.ui.components.EmptyStateView(
                            illustration = `in`.devh.mail.ui.components.IllustrationType.ERROR_CLOUD,
                            title = "Couldn't open this email",
                            subtitle = "It may have been moved or deleted.",
                            ctaText = "Retry",
                            onCtaClick = onRetry,
                            isError = true
                        )
                    } else if (isEmpty) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    "Loading…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                                )
                            }
                        }
                    } else {
                        val latestEmail = emails.lastOrNull() ?: return@Crossfade
                        val latestBody = latestEmail.body
                        val myEmail = config.currentUserEmail
                        val replyTarget = emails.lastOrNull {
                            it.fromEmail.isNotBlank() && !it.fromEmail.equals(myEmail, ignoreCase = true)
                        }?.fromEmail ?: latestEmail.to.split(",").map { it.trim() }.filter {
                            it.isNotBlank() && !it.equals(myEmail, ignoreCase = true)
                        }.joinToString(", ").ifEmpty { latestEmail.to }
                        ThreadConversationContent(
                            items = items,
                            emails = emails,
                            modifier = Modifier.fillMaxSize(),
                            config = config,
                            onReply = {
                                onReply(
                                    replyTarget,
                                    latestEmail.subject,
                                    latestBody,
                                    latestEmail.threadId,
                                    latestEmail.id
                                )
                            },
                            onForward = {
                                onForward(
                                    latestEmail.subject,
                                    latestBody,
                                    latestEmail.threadId,
                                    latestEmail.id
                                )
                            },
                            onFetchAttachment = onFetchAttachment,
                            onNavigateToAttachmentViewer = onNavigateToAttachmentViewer,
                            onToggleGroup = onToggleGroup,
                            onStarMessage = onStarMessage,
                            onArchiveMessage = onArchiveMessage,
                            onDeleteMessage = onDeleteMessage
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadConversationContent(
    items: List<ThreadListItem>,
    emails: List<Email>,
    modifier: Modifier = Modifier,
    config: EmailDisplayConfig = EmailDisplayConfig(),
    onReply: () -> Unit = {},
    onForward: () -> Unit = {},
    onFetchAttachment: suspend (String, String) -> ByteArray? = { _, _ -> null },
    onNavigateToAttachmentViewer: (messageId: String, attachmentId: String, mimeType: String, name: String) -> Unit = { _, _, _, _ -> },
    onToggleGroup: (List<String>) -> Unit = {},
    onStarMessage: (String, Boolean) -> Unit = { _, _ -> },
    onArchiveMessage: (String) -> Unit = {},
    onDeleteMessage: (String) -> Unit = {}
) {
    val expandedMap = remember(emails) {
        if (config.isConversationView) {
            mutableStateMapOf<String, Boolean>().apply {
                emails.forEachIndexed { index, email ->
                    put(email.id, index == emails.lastIndex)
                }
            }
        } else {
            mutableStateMapOf<String, Boolean>().apply {
                emails.forEach { put(it.id, true) }
            }
        }
    }
    val subject = emails.firstOrNull()?.subject ?: "(no subject)"
    val styled = LocalDesignStyle.current != DesignStyle.MATERIAL
    // LazyColumn instead of Column+verticalScroll: previously every message in the thread —
    // and therefore every message's WebView — was composed and loaded eagerly the moment the
    // screen opened, even messages that were collapsed or scrolled far off-screen. For long
    // threads this meant paying the WebView-creation + HTML-load cost N times up front, all
    // stacked on top of the state-transition pop. LazyColumn only composes what's near the
    // viewport, so a message's WebView isn't created until it's about to be visible.
    LazyColumn(modifier = modifier.fillMaxSize()) {
        if (!styled) item {
            Text(
                text = subject,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 16.dp)
            )
        }
        if (emails.size > 1 && !styled) {
            item {
                Column {
                    Text(
                        text = "${emails.size} messages in thread",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 0.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }

        itemsIndexed(items, key = { index, item -> 
            when (item) {
                is ThreadListItem.Message -> item.email.id
                is ThreadListItem.CollapsedGroup -> "group_${item.hiddenEmailIds.firstOrNull()}_$index"
            }
        }) { index, item ->
            Surface(
                shape = if (styled) androidx.compose.ui.graphics.RectangleShape else cornerShape(24.dp),
                color = if (styled) androidx.compose.ui.graphics.Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (styled) 0.dp else 12.dp, vertical = if (styled) 0.dp else 6.dp)
            ) {
                when (item) {
                    is ThreadListItem.Message -> {
                        val email = item.email
                        val isExpanded = expandedMap[email.id] ?: item.isExpanded
                        if (config.isConversationView) {
                            ConversationEmailItem(
                                email = email,
                                index = emails.indexOf(email),
                                isExpanded = isExpanded || (styled && emails.size <= 1),
                                hideHeader = styled && emails.size <= 1,
                                onToggleExpand = { expandedMap[email.id] = !isExpanded },
                                config = config,
                                onFetchAttachment = onFetchAttachment,
                                onNavigateToAttachmentViewer = onNavigateToAttachmentViewer,
                                onStar = { onStarMessage(email.id, email.isStarred) },
                                onArchive = { onArchiveMessage(email.id) },
                                onDelete = { onDeleteMessage(email.id) }
                            )
                        } else {
                            MessageBody(
                                email = email,
                                config = config,
                                onFetchAttachment = onFetchAttachment,
                                onNavigateToAttachmentViewer = onNavigateToAttachmentViewer,
                                showSender = true,
                                messageCount = emails.size
                            )
                        }
                    }
                    is ThreadListItem.CollapsedGroup -> {
                        CollapsedGroupItem(
                            count = item.count,
                            onClick = { onToggleGroup(item.hiddenEmailIds) }
                        )
                    }
                }
            }
        }

        if (styled) item { Spacer(Modifier.height(24.dp)) } else item {
            Column {
                Spacer(modifier = Modifier.height(24.dp))
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 40.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = onReply,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Reply,
                            contentDescription = "Reply",
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Reply", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = onForward,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outline
                        )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Forward,
                            contentDescription = "Forward",
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Forward", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversationEmailItem(
    email: Email,
    index: Int,
    isExpanded: Boolean,
    hideHeader: Boolean = false,
    onToggleExpand: () -> Unit,
    config: EmailDisplayConfig,
    onFetchAttachment: suspend (String, String) -> ByteArray?,
    onNavigateToAttachmentViewer: (messageId: String, attachmentId: String, mimeType: String, name: String) -> Unit,
    onStar: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit
) {
    Column {
        if (!hideHeader) Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (index % 2 == 1 && isExpanded)
                        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.25f)
                    else MaterialTheme.colorScheme.background
                )
                .clickable { onToggleExpand() }
                .padding(start = 16.dp, end = 24.dp, top = 12.dp, bottom = 0.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(modifier = Modifier.width(40.dp)) {
                AvatarCircle(
                    photoUrl = `in`.devh.mail.ui.design.DevhProfiles.avatarByEmail(email.fromEmail),
                    displayName = displayName(email.from),
                    size = 36.dp,
                    textStyle = MaterialTheme.typography.titleSmall
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = displayName(email.from),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = formatRelativeDate(email.date, config.use24HourTime),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (isExpanded) "Collapse" else "Expand",
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = email.fromEmail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                ToRow(email = email)
                if (!isExpanded) {
                    val snippetText = remember(email.snippet) {
                        email.snippet
                            .replace(Regex("^\\s*(>|&gt;|\\|).*", RegexOption.MULTILINE), "")
                            .replace(Regex("On\\s.+\\swrote:"), "")
                            .replace(Regex("<blockquote[^>]*>[\\s\\S]*?</blockquote>"), "")
                            .trim()
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = snippetText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (!config.showInlineAttachments && email.attachments.isNotEmpty()) {
            val perEmailAttachments = email.attachments.map { it to displayName(email.from) }
            ThreadAttachmentsSummary(
                attachmentsWithSender = perEmailAttachments,
                onFetchAttachment = onFetchAttachment,
                onNavigateToAttachmentViewer = onNavigateToAttachmentViewer
            )
        }
        AnimatedVisibility(
            visible = isExpanded,
            enter = fadeIn(tween(200)) + expandVertically(androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 400f)),
            exit = fadeOut(tween(150)) + shrinkVertically(androidx.compose.animation.core.spring(dampingRatio = 0.9f, stiffness = 400f))
        ) {
            ConversationEmailBody(email, index, config, onFetchAttachment, onNavigateToAttachmentViewer)
        }
    }
}
@Composable
private fun ConversationEmailBody(
    email: Email, index: Int, config: EmailDisplayConfig,
    onFetchAttachment: suspend (String, String) -> ByteArray?,
    onNavigateToAttachmentViewer: (messageId: String, attachmentId: String, mimeType: String, name: String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().background(
            if (index % 2 == 1) MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.25f)
            else MaterialTheme.colorScheme.background
        )
    ) {
        Box(
            modifier = Modifier.width(2.dp).fillMaxHeight().heightIn(min = 120.dp).padding(start = 28.dp)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
        )
        Column(modifier = Modifier.weight(1f).heightIn(min = 120.dp)) {
            CcBccBlock(email)
            MessageBody(
                email = email,
                config = config,
                onFetchAttachment = onFetchAttachment,
                onNavigateToAttachmentViewer = onNavigateToAttachmentViewer,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun CcBccBlock(email: Email) {
    if (email.cc.isNotBlank() || email.bcc.isNotBlank()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 4.dp)
                .background(
                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.4f),
                    cornerShape(8.dp)
                )
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (email.cc.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "cc:",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(28.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = email.cc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 5,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (email.bcc.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "bcc:",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(28.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = email.bcc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 5,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageBody(
    email: Email,
    config: EmailDisplayConfig,
    onFetchAttachment: suspend (String, String) -> ByteArray?,
    onNavigateToAttachmentViewer: (messageId: String, attachmentId: String, mimeType: String, name: String) -> Unit = { _, _, _, _ -> },
    showSender: Boolean = false,
    messageCount: Int = 0,
    modifier: Modifier = Modifier
) {
    val normalizedBody = normalizeEmailBody(email.body, email.bodyIsHtml)
    val bodyText = normalizedBody.text
    val bodyIsHtml = normalizedBody.isHtml
    val safeBodyText = if (bodyIsHtml) stripUnsafeHtml(bodyText) else bodyText
    Column(modifier = modifier) {
        MessageBodyContent(email, safeBodyText, bodyIsHtml, config, showSender, messageCount, onFetchAttachment, onNavigateToAttachmentViewer)
    }
}

@Composable
private fun MessageBodyContent(
    email: Email,
    safeBodyText: String,
    bodyIsHtml: Boolean,
    config: EmailDisplayConfig,
    showSender: Boolean,
    messageCount: Int,
    onFetchAttachment: suspend (String, String) -> ByteArray?,
    onNavigateToAttachmentViewer: (messageId: String, attachmentId: String, mimeType: String, name: String) -> Unit
) {
    // Text / HTML / HTML + images, like the webmail. Images stay blocked unless asked for.
    var viewMode by remember(email.id) {
        mutableStateOf(if (config.loadRemoteImages) BodyViewMode.HTML_IMAGES else BodyViewMode.HTML)
    }
    val rawBodyText = safeBodyText
    val rawBodyIsHtml = bodyIsHtml
    @Suppress("NAME_SHADOWING")
    val safeBodyText = if (rawBodyIsHtml && viewMode == BodyViewMode.TEXT) {
        remember(rawBodyText) { htmlToReadableText(rawBodyText) }
    } else rawBodyText
    @Suppress("NAME_SHADOWING")
    val bodyIsHtml = rawBodyIsHtml && viewMode != BodyViewMode.TEXT
    // A message that is nothing but quoted text would render as an empty card; show it instead.
    var showQuotedText by remember(email.id) {
        mutableStateOf(
            rawBodyIsHtml && rawBodyText.contains("<blockquote", ignoreCase = true) &&
                rawBodyText.replace(Regex("(?is)<blockquote.*?</blockquote>"), "")
                    .replace(Regex("(?is)<(style|script)[^>]*>.*?</\\1>"), "")
                    .replace(Regex("<[^>]+>"), "").replace("&nbsp;", " ").isBlank()
        )
    }
    val hasQuotedText = remember(safeBodyText) { hasQuotedTextBlock(safeBodyText) }
    val styledReader = LocalDesignStyle.current != DesignStyle.MATERIAL
    if (showSender && !(styledReader && messageCount <= 1)) {
        SenderInfoSection(email, messageCount, config.use24HourTime)
    }
    if (showSender && !config.showInlineAttachments && email.attachments.isNotEmpty()) {
        Spacer(modifier = Modifier.height(8.dp))
        ThreadAttachmentsSummary(
            attachmentsWithSender = email.attachments.map { it to displayName(email.from) },
            onFetchAttachment = onFetchAttachment,
            onNavigateToAttachmentViewer = onNavigateToAttachmentViewer
        )
        Spacer(modifier = Modifier.height(8.dp))
    }
    val showRemoteImages = viewMode == BodyViewMode.HTML_IMAGES
    if (rawBodyIsHtml) BodyViewModeSwitch(viewMode) { viewMode = it }
    val readerTokens = if (styledReader) `in`.devh.mail.ui.design.designTokens(LocalDesignStyle.current, `in`.devh.mail.ui.design.LocalDesignDark.current) else null
    // Original puts the mail on a white card, so its text must be dark; Auto follows the app (light text on a dark app).
    val textColor = if (config.emailTheme == EmailTheme.ORIGINAL) "#111111"
        else String.format("#%06X", 0xFFFFFF and (readerTokens?.ink ?: MaterialTheme.colorScheme.onBackground).toArgb())
    val linkColor = String.format("#%06X", 0xFFFFFF and (readerTokens?.acc ?: MaterialTheme.colorScheme.primary).toArgb())
    // Dark mail for this email only (the Reading setting is the default); only offered in a dark app.
    var darkLocal by remember(email.id) { mutableStateOf<Boolean?>(null) }
    val darkMailOn = darkLocal ?: config.forceDarkMail
    val appIsDark = (readerTokens?.dark ?: (MaterialTheme.colorScheme.background.luminance() < 0.5f))
    if (rawBodyIsHtml && bodyIsHtml && appIsDark && config.emailTheme == EmailTheme.AUTO) {
        val label = if (darkMailOn) "Dark mail: on" else "Dark mail: off"
        if (!DesignTextAction(label, "◐") { darkLocal = !darkMailOn }) {
            `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = { darkLocal = !darkMailOn }, modifier = Modifier.padding(start = 16.dp)) {
                Icon(Icons.Rounded.DarkMode, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium)
            }
        }
    }
    val useOverviewScaling = remember(safeBodyText, bodyIsHtml) {
        bodyIsHtml && looksFixedWidthTemplate(safeBodyText) && !looksMobileFriendly(safeBodyText) && !looksDataTableEmail(
            safeBodyText
        )
    }
    val emailZoomFactor = if (useOverviewScaling) {
        val screenWidthDp = LocalConfiguration.current.screenWidthDp
        ((screenWidthDp - 56).toFloat() / 600f).coerceIn(0.3f, 1.0f)
    } else 1.0f
    var htmlContent by remember(email.id) { mutableStateOf("") }
    LaunchedEffect(
        email.id,
        safeBodyText,
        config.fontScaleMultiplier,
        showQuotedText,
        config.showInlineImages,
        showRemoteImages,
        config.emailTheme,
        useOverviewScaling,
        emailZoomFactor,
        textColor
    ) {
        htmlContent = ""
        htmlContent = withContext(Dispatchers.Default) {
            buildEmailHtml(
                email,
                safeBodyText,
                bodyIsHtml,
                config.fontScaleMultiplier,
                HtmlBuildParams(
                    showQuotedText,
                    config.showInlineImages,
                    false, // the Text/HTML/HTML+images switch decides, seeded from the global setting
                    showRemoteImages,
                    useOverviewScaling,
                    emailZoomFactor,
                    textColor,
                    linkColor
                )
            )
        }
    }
    val verificationCode = remember(email.id, email.subject, safeBodyText) {
        extractVerificationCode(email.subject, safeBodyText, bodyIsHtml)
    }
    if (verificationCode != null) VerificationCodeBanner(verificationCode)
    val callLink = remember(email.id, rawBodyText) { CALL_LINK.find(rawBodyText)?.value }
    if (callLink != null) JoinCallBanner(callLink)
    if (config.deferHeavy) {
        Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
            val dk = `in`.devh.mail.ui.design.rememberDK()
            if (dk != null) `in`.devh.mail.ui.design.DText("loading…", 13f, dk.dim, family = dk.family)
            else androidx.compose.material3.CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
        }
    } else {
        EmailWebViewCard(
            email.id,
            htmlContent,
            config.emailTheme,
            useOverviewScaling,
            allowRemoteImages = showRemoteImages,
            forceDark = darkMailOn,
            invertDark = bodyIsHtml
        )
    }
    if (hasQuotedText) {
        QuotedTextToggle(showQuotedText) { showQuotedText = !showQuotedText }
    }
    if (config.isDeveloperMode) {
        DeveloperCopyButton(email)
    }
    if (config.showInlineAttachments && email.attachments.isNotEmpty()) {
        Spacer(modifier = Modifier.height(16.dp))
        AttachmentsSection(attachments = email.attachments, onFetchAttachment = onFetchAttachment, onNavigateToAttachmentViewer = onNavigateToAttachmentViewer)
    }
}

private fun hasQuotedTextBlock(body: String): Boolean =
    body.contains("<blockquote", ignoreCase = true) ||
            body.contains("gmail_quote", ignoreCase = true) ||
            body.contains("gmail_extra", ignoreCase = true) ||
            body.contains("yahoo_quoted", ignoreCase = true) ||
            body.contains("moz-cite-prefix", ignoreCase = true) ||
            body.contains("appendonsend", ignoreCase = true) ||
            body.contains("divRplyFwdMsg", ignoreCase = true) ||
            (body.contains("On ", ignoreCase = true) && body.contains(" wrote:", ignoreCase = true))

@Composable
private fun SenderInfoSection(email: Email, messageCount: Int, use24HourTime: Boolean) {
    val isMsgUnread = !email.isRead
    var showCcBcc by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
        SenderDetails(email, isMsgUnread, use24HourTime)
        Spacer(modifier = Modifier.height(8.dp))
        ToRow(email) { showCcBcc = !showCcBcc }
        if (showCcBcc && (email.cc.isNotBlank() || email.bcc.isNotBlank())) {
            CcBccDetails(email)
        }
        if (messageCount > 1) {
            Text(
                text = "$messageCount messages in thread",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
private fun SenderDetails(email: Email, isMsgUnread: Boolean, use24HourTime: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val pick = (displayName(email.from).lowercase().hashCode().toLong().let { if (it < 0) -it else it } % 3).toInt()
        val sc = MaterialTheme.colorScheme
        val (avBg, avFg) = when (pick) {
            0 -> sc.primaryContainer to sc.onPrimaryContainer
            1 -> sc.tertiaryContainer to sc.onTertiaryContainer
            else -> sc.secondaryContainer to sc.onSecondaryContainer
        }
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(avBg),
            contentAlignment = Alignment.Center
        ) {
            Text(
                displayName(email.from).firstOrNull()?.uppercase() ?: "?",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = avFg
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = displayName(email.from),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (isMsgUnread) FontWeight.Bold else FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = formatDetailDate(email.date, use24HourTime),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = email.fromEmail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isMsgUnread) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                }
            }
        }
    }
}

@Composable
private fun ToRow(email: Email, onToggleCcBcc: (() -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "to:",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = email.to,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .then(
                    if (onToggleCcBcc != null) {
                        Modifier.clickable {
                            if (email.cc.isNotBlank() || email.bcc.isNotBlank()) onToggleCcBcc()
                        }
                    } else {
                        Modifier
                    }
                )
        )
    }
}

@Composable
private fun CcBccDetails(email: Email) {
    Column {
        if (email.cc.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "cc:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = email.cc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (email.bcc.isNotBlank()) {
            if (email.cc.isNotBlank()) Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "bcc:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = email.bcc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private enum class BodyViewMode(val label: String) { TEXT("Text"), HTML("HTML"), HTML_IMAGES("HTML + images") }

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun BodyViewModeSwitch(selected: BodyViewMode, onSelect: (BodyViewMode) -> Unit) {
    if (DesignBodyModes(BodyViewMode.entries.map { it.label }, BodyViewMode.entries.indexOf(selected)) { onSelect(BodyViewMode.entries[it]) }) return
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        BodyViewMode.entries.forEachIndexed { index, mode ->
            SegmentedButton(
                selected = mode == selected,
                onClick = { onSelect(mode) },
                shape = SegmentedButtonDefaults.itemShape(index, BodyViewMode.entries.size),
                label = { Text(mode.label, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
            )
        }
    }
}

@Composable
private fun QuotedTextToggle(showQuotedText: Boolean, onToggle: () -> Unit) {
    if (DesignTextAction(if (showQuotedText) "Hide quoted text" else "Show quoted text", if (showQuotedText) "-" else "+", onToggle)) return
    `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = onToggle, modifier = Modifier.padding(start = 16.dp)) {
        Icon(
            imageVector = if (showQuotedText) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = null,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = if (showQuotedText) "Hide quoted text" else "Show quoted text",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
        )
    }
}

@Composable
private fun DeveloperCopyButton(email: Email) {
    val context = androidx.compose.ui.platform.LocalContext.current
    if (DesignTextAction("Copy raw ${if (email.bodyIsHtml) "HTML" else "text"}", "#") {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("email_body", email.body))
            android.widget.Toast.makeText(context, "Raw body copied", android.widget.Toast.LENGTH_SHORT).show()
        }) return
    `in`.devh.mail.ui.design.DevmailTextButton(
        shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("email_body", email.body))
            android.widget.Toast.makeText(context, "Raw body copied", android.widget.Toast.LENGTH_SHORT).show()
        },
        modifier = Modifier.padding(start = 16.dp)
    ) {
        Icon(imageVector = Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = "Copy raw ${if (email.bodyIsHtml) "HTML" else "text"}",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
        )
    }
}

@Composable
private fun EmailWebViewCard(
    emailId: String,
    htmlContent: String,
    emailTheme: EmailTheme,
    useOverviewScaling: Boolean,
    allowRemoteImages: Boolean,
    forceDark: Boolean = false,
    invertDark: Boolean = false
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var pendingLink by remember(emailId) { mutableStateOf<Uri?>(null) }
    var renderGeneration by remember(emailId, htmlContent, allowRemoteImages) { mutableStateOf(0) }
    var rendererRetryCount by remember(emailId, htmlContent, allowRemoteImages) { mutableStateOf(0) }
    var isLoaded by remember(emailId, htmlContent, allowRemoteImages, renderGeneration) { mutableStateOf(false) }
    var loadError by remember(emailId, htmlContent, allowRemoteImages, renderGeneration) { mutableStateOf<String?>(null) }
    // onPageFinished can be missed (heavy pages, renderer hiccups). Reveal the content anyway
    // after a few seconds instead of leaving the card invisible with a progress bar forever.
    androidx.compose.runtime.LaunchedEffect(emailId, htmlContent, allowRemoteImages, renderGeneration) {
        kotlinx.coroutines.delay(6_000)
        if (!isLoaded && loadError == null) isLoaded = true
    }
    val alpha by animateFloatAsState(
        targetValue = if (isLoaded) 1f else 0f,
        animationSpec = tween(300),
        label = "WebViewFade"
    )
    var emailContentWebView by remember(emailId, htmlContent, allowRemoteImages, renderGeneration) { mutableStateOf<WebView?>(null) }
    DisposableEffect(emailId, htmlContent, allowRemoteImages, renderGeneration) {
        onDispose { emailContentWebView?.apply { removeAllViews(); destroy() }; emailContentWebView = null }
    }
    // Follow the APP's theme (Shell/Deck/Day dark included), not the phone's: WebView's own darkening only
    // reacts to the system theme, which left a white block under a dark app on a light phone.
    val designStyleNow = LocalDesignStyle.current
    val appBg = if (designStyleNow != DesignStyle.MATERIAL) {
        `in`.devh.mail.ui.design.designTokens(designStyleNow, `in`.devh.mail.ui.design.LocalDesignDark.current).bg
    } else MaterialTheme.colorScheme.background
    val fgForDark = if (designStyleNow != DesignStyle.MATERIAL)
        `in`.devh.mail.ui.design.designTokens(designStyleNow, `in`.devh.mail.ui.design.LocalDesignDark.current).ink
        else MaterialTheme.colorScheme.onBackground
    val appIsDarkNow = appBg.luminance() < 0.5f
    // A mail that paints its own backgrounds (light grey panels, coloured banners) is only readable on its own
    // terms: inverting it or forcing the app's light text onto it gave white-on-light-grey. Show it as designed, on white.
    val remapDark = forceDark && invertDark && emailTheme == EmailTheme.AUTO && appIsDarkNow
    val ownBackground = remember(htmlContent, remapDark) {
        invertDark && !remapDark && Regex("""(?i)(bgcolor\s*=\s*["']?#?(?!fff\b|ffffff\b|white\b)\w+|background(-color)?\s*:\s*(?!\s*(transparent|none|inherit|initial|#fff\b|#ffffff\b|white\b))[^;"'}]*\S)""").containsMatchIn(htmlContent)
    }
    val cardBgColor = if (emailTheme == EmailTheme.ORIGINAL || (ownBackground && emailTheme == EmailTheme.AUTO)) Color.White else Color.Transparent
    val darkMail = invertDark && !remapDark && !ownBackground && emailTheme == EmailTheme.AUTO && appBg.luminance() < 0.5f
    val useDarkening = false
    Column {
        if (htmlContent.isBlank()) {
            Box(
                modifier = Modifier.fillMaxWidth().height(72.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            }
        } else {
            androidx.compose.runtime.key(emailId, htmlContent, allowRemoteImages, renderGeneration, remapDark) {
                val callbackGeneration = renderGeneration
                AndroidView(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                        .clip(cornerShape(16.dp)).background(cardBgColor, cornerShape(16.dp)).padding(12.dp)
                        .alpha(alpha),
                    factory = { context ->
                        WebView(context).apply {
                            emailContentWebView = this
                            configureWebView(this, allowRemoteImages)
                            setOnTouchListener(createTouchHandler())
                            webViewClient = createWebViewClient(
                                allowRemoteImages = allowRemoteImages,
                                onLinkClick = { pendingLink = it },
                                onPageFinished = {
                                    if (callbackGeneration == renderGeneration) {
                                        loadError = null
                                        isLoaded = true
                                    }
                                },
                                onMainFrameError = { message ->
                                    if (callbackGeneration == renderGeneration) {
                                        isLoaded = false
                                        loadError = message
                                    }
                                },
                                onRenderProcessGone = {
                                    if (callbackGeneration == renderGeneration) {
                                        emailContentWebView = null
                                        isLoaded = false
                                        if (rendererRetryCount < 1) {
                                            rendererRetryCount++
                                            renderGeneration++
                                        } else {
                                            loadError = "Email renderer stopped unexpectedly."
                                        }
                                    }
                                }
                            )
                            try {
                                loadDataWithBaseURL(
                                    "file:///android_asset/",
                                    patchEmailHtml(
                                        if (remapDark) forceDarkHtml(htmlContent, appBg.toArgb(), fgForDark.toArgb()) else htmlContent,
                                        darkMail, appBg.toArgb()
                                    ),
                                    "text/html",
                                    "UTF-8",
                                    null
                                )
                            } catch (e: Exception) {
                                android.util.Log.e("EmailWebView", "Failed to load email HTML content", e)
                                if (callbackGeneration == renderGeneration) {
                                    loadError = "Could not render this email."
                                }
                            }
                        }
                    },
                    update = { webView ->
                    webView.settings.loadWithOverviewMode = false
                    webView.settings.useWideViewPort = false
                    webView.isHorizontalScrollBarEnabled = !useOverviewScaling
                    webView.settings.blockNetworkImage = !allowRemoteImages
                    if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                        WebSettingsCompat.setAlgorithmicDarkeningAllowed(webView.settings, useDarkening)
                    }
                    }
                )
            }
            if (!isLoaded && loadError == null) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp))
            }
            loadError?.let { message ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(message, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = {
                        loadError = null
                        isLoaded = false
                        renderGeneration++
                    }) { Text("Retry") }
                }
            }
        }
    }

    pendingLink?.let { uri ->
        LinkPreviewDialog(
            uri = uri,
            onDismiss = { pendingLink = null },
            onOpen = {
                pendingLink = null
                openExternalLink(context, uri)
            }
        )
    }
}

@Composable
private fun LinkPreviewDialog(
    uri: Uri,
    onDismiss: () -> Unit,
    onOpen: () -> Unit
) {
    val supported = isSupportedExternalLink(uri)
    val context = androidx.compose.ui.platform.LocalContext.current
    `in`.devh.mail.ui.design.DevmailAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Open external link?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    linkDestinationLabel(uri),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                SelectionContainer {
                    Text(
                        uri.toString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!supported) {
                    Text(
                        "This link type isn't supported for safety.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        dismissButton = { `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            Row {
                `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Link", uri.toString()))
                    Toast.makeText(context, "Link copied", Toast.LENGTH_SHORT).show()
                }) { Text("Copy") }
                `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = onOpen, enabled = supported) { Text("Open") }
            }
        }
    )
}

internal fun isSupportedExternalLink(uri: Uri): Boolean = when (uri.scheme?.lowercase(Locale.ROOT)) {
    "http", "https" -> !uri.host.isNullOrBlank()
    "mailto", "tel" -> uri.schemeSpecificPart.isNotBlank()
    else -> false
}

internal fun linkDestinationLabel(uri: Uri): String = when (uri.scheme?.lowercase(Locale.ROOT)) {
    "http", "https" -> uri.host?.takeIf { it.isNotBlank() } ?: "Web link"
    "mailto" -> uri.schemeSpecificPart.substringBefore('?').ifBlank { "Email address" }
    "tel" -> uri.schemeSpecificPart.ifBlank { "Phone number" }
    else -> "Unknown destination"
}

private fun openExternalLink(context: Context, uri: Uri) {
    if (!isSupportedExternalLink(uri)) return
    // devh links (calls, chat, docs, events, forms, drive folders) open in the app.
    if (uri.scheme == "https" && uri.host?.endsWith(".${Brand.DOMAIN}") == true) { `in`.devh.mail.ui.design.DevhLinks.open(context, uri.toString()); return }
    try {
        context.startActivity(
            android.content.Intent(android.content.Intent.ACTION_VIEW, uri)
                .apply { addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK) }
        )
    } catch (e: Exception) {
        android.util.Log.w("EmailDetail", "No app could open external link", e)
        Toast.makeText(context, "No app can open this link", Toast.LENGTH_SHORT).show()
    }
}

private val PLAIN_URL = Regex("""(?i)\b((?:https?://|www\.)[^\s<>"']+)""")
private val PLAIN_MAIL = Regex("""(?i)\b([A-Z0-9._%+-]+@[A-Z0-9.-]+\.[A-Z]{2,})\b""")

/** Plain-text mail: turn URLs and addresses (already HTML-escaped) into tappable links. */
private fun linkifyPlainText(escaped: String): String {
    val withUrls = PLAIN_URL.replace(escaped) { m ->
        var url = m.groupValues[1]
        var tail = ""
        while (url.isNotEmpty() && url.last() in ".,;:!?)]}") { tail = url.last() + tail; url = url.dropLast(1) }
        val href = if (url.startsWith("www.", ignoreCase = true)) "https://$url" else url
        "<a href=\"$href\">$url</a>$tail"
    }
    // Addresses outside the links created above.
    return Regex("""(<a [^>]*>.*?</a>)|${PLAIN_MAIL.pattern}""", RegexOption.IGNORE_CASE).replace(withUrls) { m ->
        if (m.groups[1] != null) m.value else "<a href=\"mailto:${m.value}\">${m.value}</a>"
    }
}

private fun patchEmailHtml(htmlContent: String, dark: Boolean = false, bg: Int = 0): String {
    // Dark mail: invert the page and flip the hue back (text light, white panels dark), then re-invert media so
    // photos keep their colours. The page background is pre-inverted so it lands on the app's own background.
    val darkCss = if (!dark) "" else {
        val r = 255 - (bg shr 16 and 0xFF); val g = 255 - (bg shr 8 and 0xFF); val b = 255 - (bg and 0xFF)
        // The filter goes on <body>, not <html>: a filtered root's own background propagates to the canvas and escapes
        // the filter, which showed a light grey box behind white text. <html> keeps the app's real background instead.
        "html { background: rgb(${bg shr 16 and 0xFF},${bg shr 8 and 0xFF},${bg and 0xFF}) !important; } " +
            "body { background: rgb($r,$g,$b) !important; filter: invert(1) hue-rotate(180deg); } " +
            "img, picture, video, canvas, svg image, [style*=\"background-image\"] { filter: invert(1) hue-rotate(180deg); }"
    }
    val overrideStyle = "<style>html, body { height: auto !important; min-height: unset !important; } $darkCss</style>"
    return if (htmlContent.contains("</head>", ignoreCase = true)) {
        val index = htmlContent.indexOf("</head>", ignoreCase = true)
        htmlContent.substring(0, index) + overrideStyle + htmlContent.substring(index)
    } else {
        overrideStyle + htmlContent
    }
}

private fun configureWebView(webView: WebView, allowRemoteImages: Boolean) {
    webView.settings.javaScriptEnabled = false
    webView.settings.domStorageEnabled = false
    webView.settings.layoutAlgorithm = WebSettings.LayoutAlgorithm.NORMAL
    webView.settings.cacheMode = WebSettings.LOAD_CACHE_ELSE_NETWORK
    webView.settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
    webView.settings.loadsImagesAutomatically = true
    webView.settings.blockNetworkImage = !allowRemoteImages
    try {
        WebView::class.java.getMethod("setAllowFileAccess", Boolean::class.java).invoke(webView, false)
    } catch (_: Exception) {
    }
    try {
        WebView::class.java.getMethod("setAllowContentAccess", Boolean::class.java).invoke(webView, false)
    } catch (_: Exception) {
    }
    webView.setBackgroundColor(android.graphics.Color.TRANSPARENT)
    webView.isVerticalScrollBarEnabled = false
    webView.isHorizontalScrollBarEnabled = true
}

private fun createTouchHandler(): android.view.View.OnTouchListener {
    var downX = 0f;
    var downY = 0f
    return android.view.View.OnTouchListener { view, event ->
        when (event.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> {
                downX = event.x; downY = event.y; view.parent?.requestDisallowInterceptTouchEvent(true)
            }

            android.view.MotionEvent.ACTION_MOVE -> {
                view.parent?.requestDisallowInterceptTouchEvent(kotlin.math.abs(event.x - downX) > kotlin.math.abs(event.y - downY))
            }

            android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                view.parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        false
    }
}

private fun createWebViewClient(
    allowRemoteImages: Boolean,
    onLinkClick: (Uri) -> Unit,
    onPageFinished: () -> Unit,
    onMainFrameError: (String) -> Unit,
    onRenderProcessGone: () -> Unit
) = object : android.webkit.WebViewClient() {
    private var mainFrameFailed = false

    override fun shouldInterceptRequest(
        view: android.webkit.WebView?,
        request: android.webkit.WebResourceRequest?
    ): android.webkit.WebResourceResponse? {
        val scheme = request?.url?.scheme?.lowercase()
        if (!allowRemoteImages && (scheme == "http" || scheme == "https")) {
            return android.webkit.WebResourceResponse(
                "text/plain",
                "UTF-8",
                java.io.ByteArrayInputStream(ByteArray(0))
            )
        }
        return super.shouldInterceptRequest(view, request)
    }

    override fun shouldOverrideUrlLoading(
        view: android.webkit.WebView?,
        request: android.webkit.WebResourceRequest?
    ): Boolean {
        request?.url?.let { uri ->
            onLinkClick(uri)
            return true
        }
        return super.shouldOverrideUrlLoading(view, request)
    }

    override fun onPageFinished(view: android.webkit.WebView?, url: String?) {
        super.onPageFinished(view, url)
        if (!mainFrameFailed) onPageFinished()
    }

    override fun onReceivedError(
        view: android.webkit.WebView?,
        request: android.webkit.WebResourceRequest?,
        error: android.webkit.WebResourceError?
    ) {
        if (request?.isForMainFrame == true) {
            mainFrameFailed = true
            onMainFrameError(error?.description?.toString() ?: "Could not render this email.")
        }
    }

    override fun onReceivedHttpError(
        view: android.webkit.WebView?,
        request: android.webkit.WebResourceRequest?,
        errorResponse: android.webkit.WebResourceResponse?
    ) {
        super.onReceivedHttpError(view, request, errorResponse)
        if (request?.isForMainFrame == true) {
            mainFrameFailed = true
            onMainFrameError("Could not render this email (${errorResponse?.statusCode ?: "HTTP error"}).")
        }
    }

    override fun onRenderProcessGone(
        view: android.webkit.WebView?,
        detail: android.webkit.RenderProcessGoneDetail?
    ): Boolean {
        view?.apply {
            stopLoading()
            removeAllViews()
            destroy()
        }
        onRenderProcessGone()
        return true
    }
}

private data class HtmlBuildParams(
    val showQuotedText: Boolean, val showInlineImages: Boolean, val loadRemoteImages: Boolean,
    val showRemoteImages: Boolean, val useOverviewScaling: Boolean, val emailZoomFactor: Float,
    val textColor: String, val linkColor: String
)

private fun buildEmailHtml(
    email: Email, safeBodyText: String, bodyIsHtml: Boolean, fontScaleMultiplier: Float,
    params: HtmlBuildParams
): String {
    val (showQuotedText, showInlineImages, loadRemoteImages, showRemoteImages, useOverviewScaling, emailZoomFactor, textColor, linkColor) = params
    val displayBody = if (bodyIsHtml) fixLightTextOnLightBackground(safeBodyText) else linkifyPlainText(TextUtils.htmlEncode(safeBodyText)).replace("\n", "<br>")
    val bodyWithCidPlaceholders = if (!showInlineImages && email.attachments.isNotEmpty()) {
        var b = displayBody
        for (att in email.attachments) {
            if (att.name.isBlank()) continue
            val cidPattern =
                Regex("""<img[^>]*src\s*=\s*["']cid:${Regex.escape(att.name)}["'][^>]*>""", RegexOption.IGNORE_CASE)
            b =
                b.replace(cidPattern) { """<div style="padding:8px;margin:8px 0;background:#f0f0f0;border-radius:6px;text-align:center;font-family:sans-serif;font-size:13px;color:#666;">📎 <em>${att.name}</em> (inline image — see attachments)</div>""" }
        }
        b
    } else displayBody

    val remoteImagesBlocked = !loadRemoteImages && !showRemoteImages
    val bodyWithBlockedRemoteSources = if (remoteImagesBlocked) blockRemoteImageSources(bodyWithCidPlaceholders) else bodyWithCidPlaceholders
    val imgBlockCss = if (remoteImagesBlocked) """
        img[src^="http://"] { display: none !important; }
        img[src^="https://"] { display: none !important; }
    """.trimIndent() else ""

    val quotedCss = """
        blockquote, .gmail_quote, .gmail_extra, .yahoo_quoted, .moz-cite-prefix, #appendonsend, #divRplyFwdMsg, [name="quoted-content"] { display: none; }
        .show-quotes blockquote, .show-quotes .gmail_quote, .show-quotes .gmail_extra, .show-quotes .yahoo_quoted, .show-quotes .moz-cite-prefix, .show-quotes #appendonsend, .show-quotes #divRplyFwdMsg, .show-quotes [name="quoted-content"] { display: block; padding: 0 !important; margin: 0 !important; background: transparent !important; }
        blockquote { border-left: 3px solid ${linkColor}44; padding: 4px 0 4px 12px !important; margin: 8px 0 !important; background: transparent !important; color: ${textColor}aa; }
    """.trimIndent()

    val fontSize = (15f * fontScaleMultiplier).coerceIn(10f, 28f)
    val responsiveCss = if (useOverviewScaling) {
        """
            html, body { min-width: 0 !important; overflow-x: hidden !important; }
            body { zoom: $emailZoomFactor; font-size: ${fontSize}px; line-height: 1.65; margin: 0; padding: 4px; word-break: break-word; overflow-wrap: break-word; -webkit-font-smoothing: antialiased; }
            body, body * { box-sizing: border-box !important; }
            img { max-width: 100% !important; height: auto !important; }
            $imgBlockCss
            $quotedCss
        """.trimIndent()
    } else {
        """
            html, body { width: 100% !important; min-width: 0 !important; max-width: 100% !important; overflow-x: auto !important; }
            body { font-size: ${fontSize}px; line-height: 1.65; margin: 0; padding: 4px; word-break: break-word; overflow-wrap: break-word; -webkit-font-smoothing: antialiased; }
            body, body * { box-sizing: border-box !important; }
            center, .gwfw, .m-shell, .td { width: 100% !important; min-width: 0 !important; max-width: 100% !important; }
            div, p, span, a, h1, h2, h3, h4, h5, h6 { max-width: 100% !important; min-width: 0 !important; overflow-wrap: break-word; }
            th[scope="col"] { width: auto !important; min-width: max-content !important; white-space: nowrap !important; }
            [width="600"], [width="640"], [width="700"] { width: 100% !important; }
            [style*="width:600px"], [style*="width: 600px"], [style*="min-width:600px"], [style*="min-width: 600px"],
            [style*="width:640px"], [style*="width: 640px"], [style*="min-width:640px"], [style*="min-width: 640px"] { width: 100% !important; min-width: 0 !important; }
            img { max-width: 100% !important; height: auto !important; }
            $imgBlockCss
            $quotedCss
        """.trimIndent()
    }
    // Plain text has no colours of its own, so it must be given the app's (or, on Original, dark) text colour; HTML
    // mails keep theirs (dark-mode inversion handles those).
    val plainCss = if (!bodyIsHtml) "html, body { color: $textColor; } a { color: $linkColor; }" else ""
    return """
    <!DOCTYPE html><html><head><meta name="viewport" content="width=device-width, initial-scale=1.0"><style>$responsiveCss $plainCss</style></head>
    <body class="${if (showQuotedText) "show-quotes" else ""}">${stripBodyInlineStyles(bodyWithBlockedRemoteSources)}<style>$responsiveCss $plainCss</style></body></html>
    """.trimIndent()
}

private fun openAttachment(context: android.content.Context, attachment: EmailAttachmentInfo, bytes: ByteArray?) {
    if (bytes == null) return
    try {
        val attachmentsDir = java.io.File(context.cacheDir, "attachments")
        attachmentsDir.mkdirs()
        val safeName = attachment.name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val file = java.io.File(attachmentsDir, safeName)
        file.writeBytes(bytes)
        val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
            setDataAndType(uri, attachment.mimeType)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(android.content.Intent.createChooser(intent, "Open with..."))
    } catch (e: Exception) {
        android.util.Log.e("EmailDetail", "Failed to open attachment", e)
    }
}


@Composable
private fun AttachmentsSection(
    attachments: List<EmailAttachmentInfo>,
    onFetchAttachment: suspend (String, String) -> ByteArray?,
    onNavigateToAttachmentViewer: (messageId: String, attachmentId: String, mimeType: String, name: String) -> Unit = { _, _, _, _ -> }
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "${attachments.size} Attachment${if (attachments.size > 1) "s" else ""}",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        val (imageAttachments, fileAttachments) = attachments.partition {
            `in`.devh.mail.ui.components.isImageAttachment(it.mimeType, it.name)
        }
        imageAttachments.forEach { attachment ->
            ImageAttachmentCard(
                attachment = attachment,
                onFetchAttachment = onFetchAttachment,
                onNavigateToAttachmentViewer = onNavigateToAttachmentViewer
            )
        }
        if (fileAttachments.isNotEmpty()) {
            BoxWithConstraints {
                val columnWidth = 200.dp
                val availableWidth = maxWidth
                val columns = maxOf(1, (availableWidth / columnWidth).toInt())
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    fileAttachments.chunked(columns).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { attachment ->
                                FileAttachmentCard(
                                    attachment = attachment,
                                    onFetchAttachment = onFetchAttachment,
                                    onNavigateToAttachmentViewer = onNavigateToAttachmentViewer,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(columns - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImageAttachmentCard(
    attachment: EmailAttachmentInfo,
    onFetchAttachment: suspend (String, String) -> ByteArray?,
    onNavigateToAttachmentViewer: (messageId: String, attachmentId: String, mimeType: String, name: String) -> Unit = { _, _, _, _ -> }
) {
    var imageBytes by remember { androidx.compose.runtime.mutableStateOf<ByteArray?>(null) }
    var fetchFailed by remember { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(attachment.id) {
        fetchFailed = false
        imageBytes = try {
            kotlinx.coroutines.withTimeoutOrNull(30_000L) {
                onFetchAttachment(attachment.messageId, attachment.id)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("EmailDetailScreen", "Failed to fetch image attachment ${attachment.id}", e)
            null
        }
        if (imageBytes == null) fetchFailed = true
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable {
                if (imageBytes != null) {
                    onNavigateToAttachmentViewer(attachment.messageId, attachment.id, attachment.mimeType, attachment.name)
                }
            }
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val bytes = imageBytes
            if (bytes != null) {
                val opts = android.graphics.BitmapFactory.Options().apply {
                    inSampleSize = 2
                }
                val bitmap = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                if (bitmap != null) {
                    androidx.compose.foundation.Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = attachment.name,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp),
                        contentScale = androidx.compose.ui.layout.ContentScale.FillWidth
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AttachFile,
                            contentDescription = "Attachment",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            } else if (fetchFailed) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Image,
                        contentDescription = "Image unavailable",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.size(28.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier.fillMaxWidth().height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.material3.CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Image,
                contentDescription = "Attachment Options",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = attachment.name,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = `in`.devh.mail.ui.components.formatFileSize(attachment.size.toLong()),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
            )
        }
    }
}

@Composable
private fun FileAttachmentCard(
    attachment: EmailAttachmentInfo,
    onFetchAttachment: suspend (String, String) -> ByteArray?,
    onNavigateToAttachmentViewer: (messageId: String, attachmentId: String, mimeType: String, name: String) -> Unit = { _, _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var isFetching by remember { androidx.compose.runtime.mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Row(
        modifier = modifier
            .clip(cornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable {
                if (!isFetching) {
                    val category = `in`.devh.mail.ui.components.classifyAttachment(attachment.mimeType, attachment.name)
                    if (`in`.devh.mail.ui.components.isPreviewableInApp(category)) {
                        onNavigateToAttachmentViewer(attachment.messageId, attachment.id, attachment.mimeType, attachment.name)
                    } else {
                        isFetching = true
                        scope.launch {
                            try {
                                val bytes = onFetchAttachment(attachment.messageId, attachment.id)
                                openAttachment(context, attachment, bytes)
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                android.widget.Toast.makeText(context, "Couldn't download attachment", android.widget.Toast.LENGTH_SHORT).show()
                            } finally {
                                isFetching = false
                            }
                        }
                    }
                }
            }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        `in`.devh.mail.ui.components.AttachmentPreviewCard(
            name = attachment.name,
            mimeType = attachment.mimeType,
            size = attachment.size.toLong(),
            isFetching = isFetching,
            mode = `in`.devh.mail.ui.components.PreviewMode.DETAIL,
            onClick = null
        )
    }
}

@Composable
private fun ThreadAttachmentsSummary(
    attachmentsWithSender: List<Pair<EmailAttachmentInfo, String>>,
    onFetchAttachment: suspend (String, String) -> ByteArray?,
    onNavigateToAttachmentViewer: (messageId: String, attachmentId: String, mimeType: String, name: String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val imageAttachments = attachmentsWithSender.filter { `in`.devh.mail.ui.components.isImageAttachment(it.first.mimeType, it.first.name) }
    val fileAttachments = attachmentsWithSender.filter { !`in`.devh.mail.ui.components.isImageAttachment(it.first.mimeType, it.first.name) }
    val totalCount = attachmentsWithSender.size
    val imageCount = imageAttachments.size

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        AttachmentToggleButton(
            totalCount = totalCount,
            imageCount = imageCount,
            expanded = expanded,
            onClick = { expanded = !expanded }
        )

        if (expanded) {
            ExpandedAttachmentList(
                imageAttachments = imageAttachments,
                fileAttachments = fileAttachments,
                onFetchAttachment = onFetchAttachment,
                onNavigateToAttachmentViewer = onNavigateToAttachmentViewer
            )
        }
    }
}

@Composable
private fun AttachmentToggleButton(
    totalCount: Int,
    imageCount: Int,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cornerShape(12.dp))
            .clickable(onClick = onClick)
            .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.5f))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.AttachFile,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = "$totalCount Attachment${if (totalCount != 1) "s" else ""}" +
                    if (imageCount > 0) " ($imageCount image${if (imageCount != 1) "s" else ""})" else "",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = if (expanded) "Collapse" else "Expand",
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
        )
    }
}

@Composable
private fun ExpandedAttachmentList(
    imageAttachments: List<Pair<EmailAttachmentInfo, String>>,
    fileAttachments: List<Pair<EmailAttachmentInfo, String>>,
    onFetchAttachment: suspend (String, String) -> ByteArray?,
    onNavigateToAttachmentViewer: (messageId: String, attachmentId: String, mimeType: String, name: String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        imageAttachments.forEach { (attachment, sender) ->
            Column {
                ImageAttachmentCard(
                    attachment = attachment,
                    onFetchAttachment = onFetchAttachment,
                    onNavigateToAttachmentViewer = onNavigateToAttachmentViewer
                )
                Text(
                    text = "from $sender",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                    modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                )
            }
        }

        if (fileAttachments.isNotEmpty()) {
            FileAttachmentsGrid(
                fileAttachments = fileAttachments,
                onFetchAttachment = onFetchAttachment,
                onNavigateToAttachmentViewer = onNavigateToAttachmentViewer
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun FileAttachmentsGrid(
    fileAttachments: List<Pair<EmailAttachmentInfo, String>>,
    onFetchAttachment: suspend (String, String) -> ByteArray?,
    onNavigateToAttachmentViewer: (messageId: String, attachmentId: String, mimeType: String, name: String) -> Unit,
) {
    BoxWithConstraints {
        val columnWidth = 200.dp
        val columns = maxOf(1, (maxWidth / columnWidth).toInt())
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            fileAttachments.chunked(columns).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItems.forEach { (attachment, sender) ->
                        Column(modifier = Modifier.weight(1f)) {
                            FileAttachmentCard(
                                attachment = attachment,
                                onFetchAttachment = onFetchAttachment,
                                onNavigateToAttachmentViewer = onNavigateToAttachmentViewer,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "from $sender",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                                modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                            )
                        }
                    }
                    repeat(columns - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private val detailDateFormat12 = SimpleDateFormat("MMM d, yyyy  h:mm a", Locale.getDefault())
private val detailDateFormat24 = SimpleDateFormat("MMM d, yyyy  HH:mm", Locale.getDefault())

/**
 * Returns a relative timestamp for recent messages ("2h ago", "Yesterday")
 * and falls back to the full date for older messages.
 */
private fun formatRelativeDate(epochMillis: Long, use24HourTime: Boolean): String {
    if (epochMillis == 0L) return ""
    val now = System.currentTimeMillis()
    val diff = now - epochMillis
    val minutes = diff / 60_000
    val hours = minutes / 60
    val days = hours / 24
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "${minutes}m ago"
        hours < 24 -> "${hours}h ago"
        days == 1L -> "Yesterday"
        days < 7 -> "${days}d ago"
        days < 365 -> {
            val cal = java.util.Calendar.getInstance().apply { timeInMillis = epochMillis }
            val month = cal.getDisplayName(java.util.Calendar.MONTH, java.util.Calendar.SHORT, Locale.getDefault())
            "${cal.get(java.util.Calendar.DAY_OF_MONTH)} $month"
        }

        else -> formatDetailDate(epochMillis, use24HourTime)
    }
}

private fun displayName(from: String): String {
    val nameMatch = Regex("""^"?([^"<]+?)"?\s*<""").find(from)
    return nameMatch?.groupValues?.get(1)?.trim() ?: from.trim()
}

private fun looksFixedWidthTemplate(html: String): Boolean {
    if (html.length < 500) return false
    return FIXED_WIDTH_ATTR.containsMatchIn(html) ||
            FIXED_WIDTH_STYLE.containsMatchIn(html) ||
            html.contains("m-shell", ignoreCase = true) ||
            html.contains("tbl_main", ignoreCase = true)
}

private fun looksDataTableEmail(html: String): Boolean {
    val lower = html.lowercase(Locale.US)
    return lower.contains("<thead") ||
            lower.contains("<th") ||
            lower.contains("scope=\"col\"") ||
            lower.contains("role=\"columnheader\"")
}

// ponytail: emails with "stack" class + column stacking are genuinely responsive — skip zoom
private fun looksMobileFriendly(html: String): Boolean {
    val lower = html.lowercase(Locale.US)
    return lower.contains("stack") && lower.contains("column")
}


// ponytail: strips inline style="" from <body> tags so wrapper CSS isn't overridden
private val BODY_STYLE_RE = Regex("""<body\b([^>]*?)style\s*=\s*"[^"]*"([^>]*?)>""", RegexOption.IGNORE_CASE)
private val BODY_STYLE_RE_SINGLE = Regex("""<body\b([^>]*?)style\s*=\s*'[^']*'([^>]*?)>""", RegexOption.IGNORE_CASE)

private fun stripBodyInlineStyles(html: String): String {
    var result = BODY_STYLE_RE.replace(html) { m ->
        val pre = m.groupValues[1]
        val post = m.groupValues[2]
        "<body$pre$post>"
    }
    result = BODY_STYLE_RE_SINGLE.replace(result) { m ->
        val pre = m.groupValues[1]
        val post = m.groupValues[2]
        "<body$pre$post>"
    }
    return result
}

private val FIXED_WIDTH_ATTR = Regex("""\bwidth\s*=\s*["']?(5[4-9]\d|[6-8]\d\d)["']?""", RegexOption.IGNORE_CASE)
private val FIXED_WIDTH_STYLE = Regex("""(?:width|min-width)\s*:\s*(5[4-9]\d|[6-8]\d\d)px""", RegexOption.IGNORE_CASE)

private fun formatDetailDate(epochMillis: Long, use24HourTime: Boolean): String {
    if (epochMillis == 0L) return ""
    val formatter = if (use24HourTime) detailDateFormat24 else detailDateFormat12
    return formatter.format(Date(epochMillis))
}

@Composable
fun CollapsedGroupItem(count: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "$count older messages",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}


private val CODE_HINT = Regex("""(?i)\b(verification|security|login|log-in|sign-in|one[- ]time|otp|passcode|access|confirmation|auth(entication)?)\b.{0,40}\b(code|pin|otp)\b|\b(code|otp|pin)\b.{0,30}\b(is|:)""")
private val CODE_VALUE = Regex("""(?<![\w.@-])(\d{4,8})(?![\w.@-])""")

/** Finds a short numeric sign-in / verification code in a message, or null when it does not look like one. */
internal fun extractVerificationCode(subject: String, body: String, bodyIsHtml: Boolean): String? {
    val text = if (bodyIsHtml) htmlToReadableText(body.take(60_000)) else body.take(20_000)
    val haystack = (subject + "\n" + text).replace(Regex("[ \\t]+"), " ")
    val hint = CODE_HINT.find(haystack) ?: return null
    // Look right after the hint first (the code is almost always next to its label),
    // then anywhere in the text. Years (e.g. "Outlook 2007") are never a code.
    val after = haystack.substring(hint.range.first).take(300)
    return CODE_VALUE.findAll(after).map { it.groupValues[1] }.firstOrNull { !looksLikeYear(it) }
        ?: CODE_VALUE.findAll(haystack).map { it.groupValues[1] }.firstOrNull { !looksLikeYear(it) }
}

private fun looksLikeYear(value: String): Boolean =
    value.length == 4 && value.toInt() in 1990..2100

@Composable
private fun VerificationCodeBanner(code: String) {
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val k = `in`.devh.mail.ui.design.rememberDK()
    if (k != null) {
        ShellBanner(k, "verification code", code.toCharArray().joinToString(" "), "copy") {
            clipboard.setText(androidx.compose.ui.text.AnnotatedString(code))
            android.widget.Toast.makeText(context, "Code copied", android.widget.Toast.LENGTH_SHORT).show()
        }
        return
    }
    Surface(
        shape = cornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "VERIFICATION CODE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f)
                )
                Text(
                    code.toCharArray().joinToString(" "),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            OutlinedButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = {
                clipboard.setText(androidx.compose.ui.text.AnnotatedString(code))
                android.widget.Toast.makeText(context, "Code copied", android.widget.Toast.LENGTH_SHORT).show()
            }) { Text("Copy") }
        }
    }
}


/** Opens a calls.devh.in link; the app's navigation provides an in-app handler. */
val LocalCallLinkHandler = androidx.compose.runtime.staticCompositionLocalOf<(String) -> Unit> { {} }

private val CALL_LINK = Regex("""https://calls\.devh\.in/c/[A-Za-z0-9-]+""")

@Composable
private fun JoinCallBanner(link: String) {
    val handler = LocalCallLinkHandler.current
    val k = `in`.devh.mail.ui.design.rememberDK()
    if (k != null) { ShellBanner(k, "call invitation", "calls.${Brand.DOMAIN}", "join") { handler(link) }; return }
    Surface(
        shape = cornerShape(20.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Call, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Call invitation", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f))
                Text("calls.${Brand.DOMAIN}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            androidx.compose.material3.Button(onClick = { handler(link) }, shape = cornerShape(16.dp)) { Text("Join") }
        }
    }
}


/** Shell's boxed note above a mail body, with one action. */
@Composable
private fun ShellBanner(k: `in`.devh.mail.ui.design.DK, label: String, value: String, action: String, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp).border(1.dp, k.fg).padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            `in`.devh.mail.ui.design.DText("# $label", 12f, k.dim, family = k.family)
            `in`.devh.mail.ui.design.DText(value, 16f, k.fg, weight = 800, family = k.family, maxLines = 1)
        }
        `in`.devh.mail.ui.design.ShellAction(k, action, onAction, strong = true)
    }
}

private fun cssColorLuminance(v: String): Float? {
    val t = v.trim().lowercase().removeSuffix("!important").trim()
    fun lum(r: Int, g: Int, b: Int) = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
    if (t == "white") return 1f
    if (t == "black") return 0f
    Regex("^#([0-9a-f]{3})$").find(t)?.let { val h = it.groupValues[1]; return lum(h[0].digitToInt(16) * 17, h[1].digitToInt(16) * 17, h[2].digitToInt(16) * 17) }
    Regex("^#([0-9a-f]{6})([0-9a-f]{2})?$").find(t)?.let { val h = it.groupValues[1]; return lum(h.substring(0, 2).toInt(16), h.substring(2, 4).toInt(16), h.substring(4, 6).toInt(16)) }
    Regex("^rgba?\\(\\s*(\\d+)[ ,]+(\\d+)[ ,]+(\\d+)").find(t)?.let { return lum(it.groupValues[1].toInt().coerceAtMost(255), it.groupValues[2].toInt().coerceAtMost(255), it.groupValues[3].toInt().coerceAtMost(255)) }
    return null
}

/**
 * Mails written in a dark editor (or by a client that bakes in light text) carry inline light `color:` values.
 * With no dark background anywhere in the mail those become white-on-white / white-on-light-grey, so drop them
 * and let the reader's own text colour apply.
 */
private fun fixLightTextOnLightBackground(html: String): String {
    if (!html.contains("color", ignoreCase = true)) return html
    val bgRegex = Regex("""(?i)(?:background(?:-color)?\s*:|bgcolor\s*=\s*["']?)\s*([^;"'>}]+)""")
    val hasDarkBg = bgRegex.findAll(html).any { m ->
        val l = cssColorLuminance(m.groupValues[1].trim().split(' ').firstOrNull { cssColorLuminance(it) != null } ?: m.groupValues[1])
        l != null && l < 0.5f
    }
    if (hasDarkBg || html.contains("background-image", ignoreCase = true)) return html
    val textRegex = Regex("""(?i)(?<![-\w])color\s*:\s*([^;"'}]+);?""")
    return html.replace(Regex("""(?i)style\s*=\s*"([^"]*)"""")) { m ->
        val cleaned = textRegex.replace(m.groupValues[1]) { c -> if ((cssColorLuminance(c.groupValues[1]) ?: 0f) > 0.7f) "" else c.value }
        if (cleaned.isBlank()) "" else "style=\"$cleaned\""
    }
}


private fun parseCssRgb(v: String): IntArray? {
    val t = v.trim().lowercase().removeSuffix("!important").trim()
    when (t) { "white" -> return intArrayOf(255, 255, 255); "black" -> return intArrayOf(0, 0, 0)
        "lightgray", "lightgrey" -> return intArrayOf(211, 211, 211); "gainsboro" -> return intArrayOf(220, 220, 220)
        "whitesmoke" -> return intArrayOf(245, 245, 245); "silver" -> return intArrayOf(192, 192, 192)
        "gray", "grey" -> return intArrayOf(128, 128, 128); "darkgray", "darkgrey" -> return intArrayOf(169, 169, 169) }
    Regex("^#([0-9a-f]{3})$").find(t)?.let { val h = it.groupValues[1]; return intArrayOf(h[0].digitToInt(16) * 17, h[1].digitToInt(16) * 17, h[2].digitToInt(16) * 17) }
    Regex("^#([0-9a-f]{6})(?:[0-9a-f]{2})?$").find(t)?.let { val h = it.groupValues[1]; return intArrayOf(h.substring(0, 2).toInt(16), h.substring(2, 4).toInt(16), h.substring(4, 6).toInt(16)) }
    Regex("^rgba?\\(\\s*(\\d+)[ ,]+(\\d+)[ ,]+(\\d+)").find(t)?.let { return intArrayOf(it.groupValues[1].toInt().coerceAtMost(255), it.groupValues[2].toInt().coerceAtMost(255), it.groupValues[3].toInt().coerceAtMost(255)) }
    return null
}

private fun rgbLum(c: IntArray) = (0.2126f * c[0] + 0.7152f * c[1] + 0.0722f * c[2]) / 255f
private fun hex(c: IntArray) = String.format("#%02X%02X%02X", c[0], c[1], c[2])

/**
 * Forced dark for mail: remaps the colours of each element instead of inverting the page.
 * Light backgrounds take the app's dark surface (slightly lifted for panels), dark text turns light,
 * links get a lighter tint, blocks that are already dark keep their colours, and images are only dimmed.
 * The WebView has no JavaScript, so this works on the HTML text (inline styles, <style> blocks, bgcolor/color attributes).
 */
private fun forceDarkHtml(html: String, appBg: Int, appFg: Int): String {
    val surface = intArrayOf(appBg shr 16 and 0xFF, appBg shr 8 and 0xFF, appBg and 0xFF)
    val lifted = IntArray(3) { (surface[it] + (255 - surface[it]) * 0.07f).toInt() }
    val fg = intArrayOf(appFg shr 16 and 0xFF, appFg shr 8 and 0xFF, appFg and 0xFF)
    fun mapBg(v: String): String? {
        val c = parseCssRgb(v) ?: return null
        val l = rgbLum(c)
        return when { l > 0.85f -> hex(surface); l > 0.6f -> hex(lifted); else -> null }
    }
    fun mapText(v: String): String? {
        val c = parseCssRgb(v) ?: return null
        val l = rgbLum(c)
        val mx = maxOf(c[0], c[1], c[2]); val mn = minOf(c[0], c[1], c[2])
        val sat = if (mx == 0) 0f else (mx - mn).toFloat() / mx
        return when {
            sat < 0.3f && l < 0.5f -> hex(fg)                                   // greys and near-black text
            sat >= 0.3f && l < 0.4f -> hex(IntArray(3) { (c[it] + (255 - c[it]) * 0.55f).toInt() }) // dark accents / links: lighten, keep the hue
            else -> null                                                          // light text and mid-tone brand colours stay
        }
    }
    var out = html
    // CSS declarations (inline styles and <style> blocks)
    out = Regex("""(?i)(?<![-\w])(background-color|background|color)(\s*:\s*)([^;"'}<]+)""").replace(out) { m ->
        val prop = m.groupValues[1].lowercase(); val value = m.groupValues[3]
        if (value.contains("url(", ignoreCase = true) || value.contains("gradient", ignoreCase = true)) return@replace m.value
        if (prop == "color") {
            val r = mapText(value.trim().substringBefore(' ').trim()) ?: mapText(value)
            if (r != null) m.groupValues[1] + m.groupValues[2] + r else m.value
        } else {
            val token = value.trim().split(Regex("\\s+(?![^(]*\\))")).firstOrNull { parseCssRgb(it) != null }
            val r = token?.let { mapBg(it) }
            if (r != null) m.groupValues[1] + m.groupValues[2] + value.replace(token, r) else m.value
        }
    }
    // Legacy attributes
    out = Regex("""(?i)(bgcolor\s*=\s*["']?)(#?\w+)(["']?)""").replace(out) { m ->
        val v = m.groupValues[2].let { if (it.matches(Regex("[0-9a-fA-F]{6}"))) "#$it" else it }
        val r = mapBg(v); if (r != null) m.groupValues[1] + r + m.groupValues[3] else m.value
    }
    out = Regex("""(?i)(<font\b[^>]*?\scolor\s*=\s*["']?)(#?\w+)(["']?)""").replace(out) { m ->
        val v = m.groupValues[2].let { if (it.matches(Regex("[0-9a-fA-F]{6}"))) "#$it" else it }
        val r = mapText(v); if (r != null) m.groupValues[1] + r + m.groupValues[3] else m.value
    }
    // :where() keeps the specificity at zero, so the mail's own link colours (A:link { color: #0088FF }, button classes) still win.
    val css = "<style>html { background: ${hex(surface)} !important; color-scheme: dark; } " +
        "body { color: ${hex(fg)}; } :where(a) { color: #8AB4F8; } :where(a:visited) { color: #C58AF9; } " +
        "img { filter: brightness(0.88); } " +
        "blockquote { border-left-color: #666 !important; }</style>"
    val head = out.indexOf("</head>", ignoreCase = true)
    return if (head >= 0) out.substring(0, head) + css + out.substring(head) else css + out
}
