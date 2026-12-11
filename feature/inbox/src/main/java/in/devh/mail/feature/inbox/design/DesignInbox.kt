package `in`.devh.mail.feature.inbox.design

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.sp
import `in`.devh.mail.data.model.EmailThread
import `in`.devh.mail.model.InboxTab
import `in`.devh.mail.ui.design.*
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** What a design inbox needs, so each design renders the same state. */
internal data class DesignInboxModel(
    val threads: List<EmailThread>,
    val tab: InboxTab,
    val tabTitle: String,
    val unreadCount: Int,
    val accountEmail: String?,
    val query: String,
    val attachmentsOnly: Boolean,
    val isRefreshing: Boolean,
    val use24HourTime: Boolean,
    val unifiedInboxEnabled: Boolean,
    val isLoading: Boolean,
    val errorMessage: String?,
    val lastSyncedMillis: Long?,
    val meeting: `in`.devh.mail.model.MeetingPeek? = null,
    val offline: Boolean = false,
    val outboxCount: Int = 0,
    val outboxBusy: Boolean = false,
    val scheduledCount: Int = 0,
    val downloading: `in`.devh.mail.core.data.repository.BodyBackfillState? = null,
    val downloadError: String? = null,
    val selecting: Boolean = false,
    val selected: Set<String> = emptySet(),
)

internal class DesignInboxActions(
    val onOpen: (EmailThread) -> Unit,
    val onLongPress: (EmailThread) -> Unit,
    val onTab: (InboxTab) -> Unit,
    val onQuery: (String) -> Unit,
    val onToggleAttachments: () -> Unit,
    val onCompose: () -> Unit,
    val onMeet: () -> Unit,
    val onDocs: () -> Unit,
    val onCalendar: () -> Unit = {},
    val onForms: () -> Unit = {},
    val onDrive: () -> Unit = {},
    val onSettings: () -> Unit,
    val onChat: () -> Unit = {},
    val onProfile: () -> Unit,
    val onRefresh: () -> Unit,
    val onLoadMore: () -> Unit,
    val onArchive: (EmailThread) -> Unit,
    val onSnooze: (EmailThread) -> Unit,
    val onMarkRead: (EmailThread) -> Unit,
    val onJoinMeeting: (String) -> Unit = {},
    val onEmptyTrash: () -> Unit = {},
    /** The bottom bar / key row, saved with the theme (synced to the profile). */
    val onNavChange: (List<String>) -> Unit = {},
    val onServerSearch: (String) -> Unit = {},
    /** Search every devh app (search.devh.in). */
    val onSearchAll: (String) -> Unit = {},
    val onRetryOutbox: () -> Unit = {},
    val onDiscardOutbox: () -> Unit = {},
    val onScheduled: () -> Unit = {},
    val onMarkAllRead: () -> Unit = {},
    val onSpamToTrash: () -> Unit = {},
    val onCancelDownload: () -> Unit = {},
    val onStartSelect: (EmailThread) -> Unit = {},
    val onToggleSelect: (EmailThread) -> Unit = {},
    val onSelectAll: (List<EmailThread>) -> Unit = {},
    val onEndSelect: () -> Unit = {},
    /** "archive", "delete", "read", "unread", "star", "unarchive", "restore", "notspam" on the selection. */
    val onBulk: (String) -> Unit = {},
)

// ── shared helpers ────────────────────────────────────────────────────────────────────────────

internal fun senderName(from: String): String {
    val m = Regex("^\\s*\"?([^\"<]+?)\"?\\s*<").find(from)
    val n = m?.groupValues?.get(1)?.trim()
    return if (!n.isNullOrBlank()) n else from.substringBefore('@').trim().ifBlank { from }
}

internal fun threadDate(t: EmailThread): LocalDate = Instant.ofEpochMilli(t.date).atZone(ZoneId.systemDefault()).toLocalDate()

/** The separator a day belongs under: "" for today, then yesterday, this week, this month, month names. */
internal fun dayGroup(d: LocalDate, today: LocalDate): String {
    val month = { d.month.name.lowercase() }
    return when {
        !d.isBefore(today) -> ""
        d == today.minusDays(1) -> "yesterday"
        d.isAfter(today.minusDays(7)) -> "this week"
        d.year == today.year && d.month == today.month -> "this month"
        d.year == today.year -> month()
        else -> "${month()} ${d.year}"
    }
}

internal fun hhmm(millis: Long, use24: Boolean): String {
    val f = if (use24) DateTimeFormatter.ofPattern("HH:mm") else DateTimeFormatter.ofPattern("h:mm")
    return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(f)
}

internal fun dayLabel(millis: Long, use24: Boolean): String {
    val d = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
    val today = LocalDate.now()
    return when {
        d.toLocalDate() == today -> hhmm(millis, use24)
        d.toLocalDate().isAfter(today.minusDays(7)) -> d.format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault()))
        else -> d.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))
    }
}

internal fun initials(email: String?): String = (email ?: "").substringBefore('@').take(2).ifBlank { "x" }

@Composable
internal fun FolderMenu(expanded: Boolean, onDismiss: () -> Unit, model: DesignInboxModel, actions: DesignInboxActions, extraIn: List<Pair<String, () -> Unit>> = emptyList()) {
    val k = rememberDK()
    val extra = if (model.tab == InboxTab.TRASH) extraIn + ("Empty trash" to actions.onEmptyTrash) else extraIn
    val tabs = buildList {
        add(InboxTab.INBOX to "Inbox"); add(InboxTab.STARRED to "Starred"); add(InboxTab.SENT to "Sent")
        add(InboxTab.DRAFTS to "Drafts"); add(InboxTab.SNOOZED to "Snoozed"); add(InboxTab.ARCHIVED to "Archive")
        add(InboxTab.SPAM to "Spam"); add(InboxTab.TRASH to "Trash")
        if (model.unifiedInboxEnabled) add(0, InboxTab.UNIFIED to "Unified")
    }
    if (k == null) {
        DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
            tabs.forEach { (t, label) -> DropdownMenuItem(text = { Text(if (t == model.tab) "$label  ✓" else label) }, onClick = { actions.onTab(t); onDismiss() }) }
            extra.forEach { (label, act) -> DropdownMenuItem(text = { Text(label) }, onClick = { act(); onDismiss() }) }
        }
        return
    }
    val t = k.t; val f = k.family
    val shell = k.style == DesignStyle.SHELL
    DropdownMenu(
        expanded = expanded, onDismissRequest = onDismiss,
        shape = if (shell) androidx.compose.ui.graphics.RectangleShape else RoundedCornerShape(22.dp),
        containerColor = if (shell) t.bg else k.surface,
        tonalElevation = 0.dp, shadowElevation = if (shell) 0.dp else 8.dp,
        border = if (shell) androidx.compose.foundation.BorderStroke(1.dp, t.line) else null,
    ) {
        @Composable fun item(label: String, on: Boolean, accent: Boolean, click: () -> Unit) {
            Row(Modifier.widthIn(min = 190.dp).press(click).padding(horizontal = 18.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                if (shell) DText(if (on) ">" else " ", 14f, t.acc, Modifier.width(18.dp), weight = 800, family = f)
                DText(if (shell && accent) ":${label.lowercase()}" else label, if (shell) 14f else 16f, if (accent && !shell) k.onSurfaceDim else k.onSurface, Modifier.weight(1f), weight = if (on) 700 else 500, family = f)
                if (!shell && on) DText("●", 11f, t.acc, family = f)
            }
        }
        if (shell) DText("# folders", 12f, t.acc, Modifier.padding(horizontal = 18.dp, vertical = 8.dp), weight = 800, family = f)
        tabs.forEach { (tb, label) -> item(label, tb == model.tab, false) { actions.onTab(tb); onDismiss() } }
        Box(Modifier.padding(horizontal = 18.dp, vertical = 6.dp).fillMaxWidth().height(1.dp).background(if (shell) t.line else k.onSurfaceDim.copy(alpha = .25f)))
        extra.forEach { (label, act) -> item(label, false, true) { act(); onDismiss() } }
    }
}

// ── entry point ───────────────────────────────────────────────────────────────────────────────

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun DesignInbox(style: DesignStyle, model: DesignInboxModel, actions: DesignInboxActions, modifier: Modifier = Modifier) {
    val dark = LocalDesignDark.current
    val t = remember(style, dark) { designTokens(style, dark) }
    Box(modifier.fillMaxSize().background(t.bg)) {
        when (style) {
            DesignStyle.SHELL -> ShellInbox(t, model, actions)
            DesignStyle.MATERIAL -> Unit
        }
    }
}

/** Pull to refresh with no built-in indicator; the designs show sync state themselves. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun RefreshBox(model: DesignInboxModel, actions: DesignInboxActions, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val state = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
    PullToRefreshBox(isRefreshing = model.isRefreshing, onRefresh = actions.onRefresh, modifier = modifier, state = state, indicator = {
        `in`.devh.mail.ui.design.DevhRefreshIndicator(state, model.isRefreshing, Modifier.align(androidx.compose.ui.Alignment.TopCenter))
    }) { content() }
}

@Composable
internal fun LoadMoreEffect(state: androidx.compose.foundation.lazy.LazyListState, onLoadMore: () -> Unit) {
    val near by remember { derivedStateOf { val last = state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0; val n = state.layoutInfo.totalItemsCount; n > 0 && last >= n - 5 } }
    LaunchedEffect(near) { if (near) onLoadMore() }
}

@Composable
internal fun EmptyOrError(t: DesignTokens, model: DesignInboxModel, family: FontFamily?, ink: Color = t.ink, dim: Color = t.dim, onSearchAll: ((String) -> Unit)? = null) {
    if (model.threads.isEmpty()) {
        androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            DText(
                when {
                    model.isLoading -> "loading…"
                    model.errorMessage != null -> model.errorMessage
                    model.query.isNotBlank() -> "nothing matches"
                    else -> "nothing here"
                }, 15f, dim, family = family
            )
            if (onSearchAll != null && model.query.isNotBlank() && !model.isLoading) {
                Box(Modifier.padding(top = 12.dp).clickable { onSearchAll(model.query.trim()) }.padding(8.dp)) {
                    DText("search all devh apps →", 15f, t.acc, family = family)
                }
            }
        }
    }
}

/** "10:30 · in 32 min", "live · 4 in the room" for a meeting card. */
internal fun meetingWhen(m: `in`.devh.mail.model.MeetingPeek, use24: Boolean): String {
    if (m.live > 0) return "live · ${m.live} in the room"
    val st = m.startsAtMillis ?: return "scheduled"
    val mins = ((st - System.currentTimeMillis()) / 60000).toInt()
    val rel = when { mins <= 0 -> "starting now"; mins < 60 -> "in $mins min"; mins < 1440 -> "in ${mins / 60} h"; else -> dayLabel(st, use24) }
    return "${hhmm(st, use24)} · $rel"
}

/** True when the meeting is close enough to deserve a card in the stack (live, or within 30 minutes). */
internal fun meetingIsNear(m: `in`.devh.mail.model.MeetingPeek?): Boolean =
    m != null && (m.live > 0 || (m.startsAtMillis ?: Long.MAX_VALUE) - System.currentTimeMillis() < 30 * 60_000)
