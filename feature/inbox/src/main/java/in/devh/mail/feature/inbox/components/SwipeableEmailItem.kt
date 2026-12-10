package `in`.devh.mail.feature.inbox.components

import `in`.devh.mail.feature.inbox.*

import `in`.devh.mail.model.InboxTab

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import `in`.devh.mail.data.model.EmailThread
import `in`.devh.mail.ui.theme.cornerShape
import `in`.devh.mail.ui.theme.DevmailTheme
import kotlinx.coroutines.launch

data class SwipeCallbacks(
    val onThreadToDeleteChange: (EmailThread?) -> Unit,
    val onEmailClick: () -> Unit,
    val onLongClick: () -> Unit,
    val isNested: Boolean = false
)

enum class GroupPosition { SOLO, TOP, MIDDLE, BOTTOM }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SwipeableEmailItem(
    modifier: Modifier = Modifier,
    thread: EmailThread,
    tabForSwipe: InboxTab,
    appSettings: `in`.devh.mail.core.data.settings.AppSettings,
    viewModel: InboxViewModel,
    callbacks: SwipeCallbacks,
    selection: SelectionState = SelectionState(),
    unreadPosition: UnreadPosition = UnreadPosition.SOLO,
    groupPosition: GroupPosition = GroupPosition.SOLO
) {
    var optIsRead by remember(thread.isRead) { mutableStateOf(thread.isRead) }
    var optIsStarred by remember(thread.isStarred) { mutableStateOf(thread.isStarred) }

    val displayThread by remember(thread, optIsRead, optIsStarred) {
        derivedStateOf { thread.copy(isRead = optIsRead, isStarred = optIsStarred) }
    }

    val dismissState = rememberSwipeToDismissBoxState(
        positionalThreshold = { totalDistance -> totalDistance * appSettings.swipeThreshold }
    )
    val scope = rememberCoroutineScope()

    LaunchedEffect(dismissState.currentValue) {
        if (dismissState.currentValue == SwipeToDismissBoxValue.Settled) return@LaunchedEffect
        val action = resolveSwipeAction(dismissState, appSettings) ?: return@LaunchedEffect
        when (action) {
            `in`.devh.mail.core.data.settings.SwipeAction.ARCHIVE -> {
                if (tabForSwipe == InboxTab.ARCHIVED) viewModel.unarchiveThread(thread.threadId, thread.accountId)
                else if (tabForSwipe == InboxTab.SPAM) viewModel.deleteThread(thread.threadId, thread.accountId)
                else viewModel.archiveThread(thread.threadId, thread.accountId)
            }
            `in`.devh.mail.core.data.settings.SwipeAction.STAR -> {
                optIsStarred = !optIsStarred
                viewModel.toggleStar(thread.threadId, thread.accountId)
            }
            `in`.devh.mail.core.data.settings.SwipeAction.DELETE -> {
                callbacks.onThreadToDeleteChange(thread)
            }
            `in`.devh.mail.core.data.settings.SwipeAction.READ_UNREAD -> {
                val wasRead = optIsRead
                optIsRead = !wasRead
                if (wasRead) viewModel.markThreadAsUnread(thread.threadId, thread.accountId)
                else viewModel.markThreadAsRead(thread.threadId, thread.accountId)
            }
        }
        scope.launch { dismissState.snapTo(SwipeToDismissBoxValue.Settled) }
    }
    val attachments by androidx.compose.runtime.produceState(emptyList<String>(), thread.accountId, thread.latestMessageId) { value = viewModel.attachmentNames(thread) }
    val onStar = { optIsStarred = !optIsStarred; viewModel.toggleStar(thread.threadId, thread.accountId) }
    // Expressive segmented list: each run of threads is one group of cards, big corners at its
    // ends and small ones between, and a selected card rounds off completely.
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 1.dp)
            .clip(`in`.devh.mail.ui.design.groupShape(
                first = groupPosition == GroupPosition.SOLO || groupPosition == GroupPosition.TOP,
                last = groupPosition == GroupPosition.SOLO || groupPosition == GroupPosition.BOTTOM,
                selected = selection.isSelected,
            ))
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        if (selection.isBulkMode) {
            EmailItem(
                thread = displayThread,
                onClick = callbacks.onEmailClick,
                onLongClick = callbacks.onLongClick,
                showSnippet = appSettings.showSnippet,
                use24HourTime = appSettings.use24HourTime,
                compactMode = appSettings.compactList,
                selection = SelectionState(
                    isSelected = selection.isSelected,
                    isBulkMode = true,
                    onSelectToggle = selection.onSelectToggle,
                    onRangeSelect = selection.onRangeSelect,
                    onAvatarLongClick = selection.onAvatarLongClick
                ),
                unreadPosition = unreadPosition,
                attachments = attachments,
            )
        } else {
            SwipeToDismissBox(
                state = dismissState,
                enableDismissFromEndToStart = true,
                enableDismissFromStartToEnd = true,
                backgroundContent = {
                    SwipeBackground(dismissState, appSettings, tabForSwipe, optIsStarred, optIsRead)
                }
            ) {
                Box(modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainer)) {
                    EmailItem(
                        thread = displayThread,
                        onClick = callbacks.onEmailClick,
                        onLongClick = callbacks.onLongClick,
                        showSnippet = appSettings.showSnippet,
                        use24HourTime = appSettings.use24HourTime,
                        compactMode = appSettings.compactList,
                        selection = SelectionState(
                            isSelected = selection.isSelected,
                            isBulkMode = false,
                            onSelectToggle = selection.onSelectToggle,
                            onRangeSelect = selection.onRangeSelect,
                            onAvatarLongClick = selection.onAvatarLongClick
                        ),
                        unreadPosition = unreadPosition,
                        onStar = onStar,
                        attachments = attachments,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
private fun resolveSwipeAction(
    state: SwipeToDismissBoxState,
    appSettings: `in`.devh.mail.core.data.settings.AppSettings
): `in`.devh.mail.core.data.settings.SwipeAction? {
    return when (state.currentValue) {
        SwipeToDismissBoxValue.StartToEnd -> appSettings.swipeRightAction
        SwipeToDismissBoxValue.EndToStart -> appSettings.swipeLeftAction
        else -> null
    }
}
@Composable
private fun cardShape(position: GroupPosition): RoundedCornerShape {
    val r = cornerShape(16.dp)
    return when (position) {
        GroupPosition.SOLO   -> r
        GroupPosition.TOP    -> RoundedCornerShape(r.topStart, r.topEnd, CornerSize(0.dp), CornerSize(0.dp))
        GroupPosition.MIDDLE -> RoundedCornerShape(CornerSize(0.dp), CornerSize(0.dp), CornerSize(0.dp), CornerSize(0.dp))
        GroupPosition.BOTTOM -> RoundedCornerShape(CornerSize(0.dp), CornerSize(0.dp), r.bottomEnd, r.bottomStart)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeBackground(
    dismissState: SwipeToDismissBoxState,
    appSettings: `in`.devh.mail.core.data.settings.AppSettings,
    tabForSwipe: InboxTab,
    optIsStarred: Boolean,
    optIsRead: Boolean
) {
    val isStartToEnd = dismissState.targetValue == SwipeToDismissBoxValue.StartToEnd ||
            (dismissState.targetValue == SwipeToDismissBoxValue.Settled &&
                    dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd)
    val action = when {
        dismissState.targetValue == SwipeToDismissBoxValue.StartToEnd -> appSettings.swipeRightAction
        dismissState.targetValue == SwipeToDismissBoxValue.EndToStart -> appSettings.swipeLeftAction
        dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd -> appSettings.swipeRightAction
        dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart -> appSettings.swipeLeftAction
        else -> null
    }
    val visuals = swipeActionVisuals(action, tabForSwipe, optIsStarred, optIsRead)
    val progress = dismissState.progress

    val bgColor by animateColorAsState(
        targetValue = when (action) {
            `in`.devh.mail.core.data.settings.SwipeAction.ARCHIVE -> DevmailTheme.extendedColors.highlight
            `in`.devh.mail.core.data.settings.SwipeAction.STAR -> MaterialTheme.colorScheme.tertiaryContainer
            `in`.devh.mail.core.data.settings.SwipeAction.DELETE -> MaterialTheme.colorScheme.errorContainer
            `in`.devh.mail.core.data.settings.SwipeAction.READ_UNREAD -> MaterialTheme.colorScheme.secondaryContainer
            else -> Color.Transparent
        },
        animationSpec = tween(150),
        label = "swipeBg"
    )
    val iconScale = (0.6f + progress * 1.2f).coerceIn(0.6f, 1.15f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .padding(horizontal = 28.dp),
        contentAlignment = if (isStartToEnd) Alignment.CenterStart else Alignment.CenterEnd
    ) {
        if (visuals != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.graphicsLayer(scaleX = iconScale, scaleY = iconScale)) {
                Icon(
                    imageVector = visuals.icon,
                    contentDescription = visuals.label,
                    tint = visuals.tint,
                    modifier = Modifier.size(26.dp)
                )
                Text(visuals.label, style = MaterialTheme.typography.labelSmall, color = visuals.tint)
            }
        }
    }
}

private data class SwipeVisuals(val icon: androidx.compose.ui.graphics.vector.ImageVector, val label: String, val tint: Color)

@Composable
private fun swipeActionVisuals(
    action: `in`.devh.mail.core.data.settings.SwipeAction?,
    tabForSwipe: InboxTab,
    optIsStarred: Boolean,
    optIsRead: Boolean
): SwipeVisuals? = when (action) {
    `in`.devh.mail.core.data.settings.SwipeAction.ARCHIVE -> SwipeVisuals(
        icon = when (tabForSwipe) { InboxTab.ARCHIVED -> Icons.Rounded.Inbox; InboxTab.SPAM -> Icons.Rounded.Restore; else -> Icons.Rounded.Archive },
        label = when (tabForSwipe) { InboxTab.ARCHIVED -> "Inbox"; InboxTab.SPAM -> "Restore"; else -> "Archive" },
        tint = DevmailTheme.extendedColors.onHighlight
    )
    `in`.devh.mail.core.data.settings.SwipeAction.STAR -> SwipeVisuals(
        icon = if (optIsStarred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
        label = if (optIsStarred) "Unstar" else "Star",
        tint = MaterialTheme.colorScheme.onTertiaryContainer
    )
    `in`.devh.mail.core.data.settings.SwipeAction.DELETE -> SwipeVisuals(
        icon = Icons.Rounded.Delete,
        label = "Delete",
        tint = MaterialTheme.colorScheme.onErrorContainer
    )
    `in`.devh.mail.core.data.settings.SwipeAction.READ_UNREAD -> SwipeVisuals(
        icon = if (optIsRead) Icons.Rounded.MarkEmailRead else Icons.Rounded.MarkEmailUnread,
        label = if (optIsRead) "Mark Unread" else "Mark Read",
        tint = MaterialTheme.colorScheme.onSecondaryContainer
    )
    else -> null
}
