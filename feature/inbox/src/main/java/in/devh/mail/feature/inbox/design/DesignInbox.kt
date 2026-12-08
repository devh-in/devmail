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

/** What a design inbox needs, so each of the four designs renders the same state. */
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
)

internal class DesignInboxActions(
    val onOpen: (EmailThread) -> Unit,
    val onLongPress: (EmailThread) -> Unit,
    val onTab: (InboxTab) -> Unit,
    val onQuery: (String) -> Unit,
    val onToggleAttachments: () -> Unit,
    val onCompose: () -> Unit,
    val onMeet: () -> Unit,
    val onSettings: () -> Unit,
    val onProfile: () -> Unit,
    val onRefresh: () -> Unit,
    val onLoadMore: () -> Unit,
    val onArchive: (EmailThread) -> Unit,
    val onSnooze: (EmailThread) -> Unit,
    val onMarkRead: (EmailThread) -> Unit,
)

// ── shared helpers ────────────────────────────────────────────────────────────────────────────

internal val tnum = "tnum"

internal fun senderName(from: String): String {
    val m = Regex("^\\s*\"?([^\"<]+?)\"?\\s*<").find(from)
    val n = m?.groupValues?.get(1)?.trim()
    return if (!n.isNullOrBlank()) n else from.substringBefore('@').trim().ifBlank { from }
}

internal fun threadDate(t: EmailThread): LocalDate = Instant.ofEpochMilli(t.date).atZone(ZoneId.systemDefault()).toLocalDate()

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
internal fun DText(
    text: String, size: Float, color: Color, modifier: Modifier = Modifier,
    weight: Int = 400, family: FontFamily? = null, ls: Float = 0f, lh: Float = 0f,
    maxLines: Int = Int.MAX_VALUE, tabular: Boolean = false, align: androidx.compose.ui.text.style.TextAlign? = null,
) {
    Text(
        text, modifier = modifier, color = color, maxLines = maxLines,
        overflow = if (maxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis,
        textAlign = align,
        style = TextStyle(
            fontFamily = family, fontWeight = FontWeight(weight), fontSize = size.sp,
            letterSpacing = (ls * size).sp,
            lineHeight = if (lh > 0f) (lh * size).sp else TextUnit.Unspecified,
            fontFeatureSettings = if (tabular) tnum else null,
            platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
        )
    )
}

internal fun Modifier.press(onClick: () -> Unit, label: String? = null, onLong: (() -> Unit)? = null): Modifier =
    this.combinedClickable(onClick = onClick, onLongClick = onLong).let { if (label != null) it.semantics { contentDescription = label } else it }

private fun Modifier.borderTop(w: Dp, c: Color) = this.drawLine(c, w, top = true)
private fun Modifier.borderBottom(w: Dp, c: Color) = this.drawLine(c, w, top = false)
private fun Modifier.borderLeft(w: Dp, c: Color) = this.drawVLine(c, w, left = true)
private fun Modifier.borderRight(w: Dp, c: Color) = this.drawVLine(c, w, left = false)

private fun Modifier.drawLine(c: Color, w: Dp, top: Boolean) = this.then(Modifier.drawBehind {
    val h = w.toPx()
    drawRect(c, androidx.compose.ui.geometry.Offset(0f, if (top) 0f else size.height - h), androidx.compose.ui.geometry.Size(size.width, h))
})

private fun Modifier.drawVLine(c: Color, w: Dp, left: Boolean) = this.then(Modifier.drawBehind {
    val wd = w.toPx()
    drawRect(c, androidx.compose.ui.geometry.Offset(if (left) 0f else size.width - wd, 0f), androidx.compose.ui.geometry.Size(wd, size.height))
})

internal fun Modifier.bTop(w: Dp, c: Color) = borderTop(w, c)
internal fun Modifier.bBottom(w: Dp, c: Color) = borderBottom(w, c)
internal fun Modifier.bLeft(w: Dp, c: Color) = borderLeft(w, c)
internal fun Modifier.bRight(w: Dp, c: Color) = borderRight(w, c)

@Composable
internal fun FolderMenu(expanded: Boolean, onDismiss: () -> Unit, model: DesignInboxModel, actions: DesignInboxActions, extra: List<Pair<String, () -> Unit>> = emptyList()) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        val tabs = buildList {
            add(InboxTab.INBOX to "Inbox"); add(InboxTab.STARRED to "Starred"); add(InboxTab.SENT to "Sent")
            add(InboxTab.DRAFTS to "Drafts"); add(InboxTab.SNOOZED to "Snoozed"); add(InboxTab.ARCHIVED to "Archive")
            add(InboxTab.SPAM to "Spam"); add(InboxTab.TRASH to "Trash")
            if (model.unifiedInboxEnabled) add(0, InboxTab.UNIFIED to "Unified")
        }
        tabs.forEach { (t, label) ->
            DropdownMenuItem(text = { Text(if (t == model.tab) "$label  ✓" else label) }, onClick = { actions.onTab(t); onDismiss() })
        }
        extra.forEach { (label, act) -> DropdownMenuItem(text = { Text(label) }, onClick = { act(); onDismiss() }) }
    }
}

// ── entry point ───────────────────────────────────────────────────────────────────────────────

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun DesignInbox(style: DesignStyle, model: DesignInboxModel, actions: DesignInboxActions, modifier: Modifier = Modifier) {
    val dark = LocalDesignDark.current
    val t = remember(style, dark) { designTokens(style, dark) }
    Box(modifier.fillMaxSize().background(if (style == DesignStyle.DECK) t.bg else t.bg)) {
        when (style) {
            DesignStyle.SHELL -> ShellInbox(t, model, actions)
            DesignStyle.DECK -> DeckInbox(t, model, actions)
            DesignStyle.DAY -> DayInbox(t, model, actions)
            DesignStyle.SLAB -> SlabInbox(t, model, actions)
            DesignStyle.MATERIAL -> Unit
        }
    }
}

/** Pull to refresh with no built-in indicator; the designs show sync state themselves. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun RefreshBox(model: DesignInboxModel, actions: DesignInboxActions, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    PullToRefreshBox(isRefreshing = model.isRefreshing, onRefresh = actions.onRefresh, modifier = modifier, indicator = {}) { content() }
}

@Composable
internal fun LoadMoreEffect(state: androidx.compose.foundation.lazy.LazyListState, onLoadMore: () -> Unit) {
    val near by remember { derivedStateOf { val last = state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0; val n = state.layoutInfo.totalItemsCount; n > 0 && last >= n - 5 } }
    LaunchedEffect(near) { if (near) onLoadMore() }
}

@Composable
internal fun EmptyOrError(t: DesignTokens, model: DesignInboxModel, family: FontFamily?, ink: Color = t.ink, dim: Color = t.dim) {
    if (model.threads.isEmpty()) {
        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
            DText(
                when {
                    model.isLoading -> "loading…"
                    model.errorMessage != null -> model.errorMessage
                    model.query.isNotBlank() -> "nothing matches"
                    else -> "nothing here"
                }, 15f, dim, family = family
            )
        }
    }
}
