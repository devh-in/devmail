package `in`.devh.mail.feature.inbox.components

import `in`.devh.mail.feature.inbox.*
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import `in`.devh.mail.ui.theme.cornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.devh.mail.data.model.EmailThread
import `in`.devh.mail.ui.theme.MonoOpacity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
private val displayNameRegex = Regex("""^"?([^"<]+?)"?\s*<""")

/** Where this unread item sits in a consecutive run of unread items. */
enum class UnreadPosition { SOLO, TOP, MIDDLE, BOTTOM }

data class SelectionState(
    val isSelected: Boolean = false,
    val isBulkMode: Boolean = false,
    val onSelectToggle: () -> Unit = {},
    val onRangeSelect: () -> Unit = {},
    val onAvatarLongClick: () -> Unit = {}
)

@Composable
fun EmailItem(
    thread: EmailThread,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    showSnippet: Boolean = true,
    use24HourTime: Boolean = false,
    compactMode: Boolean = false,
    selection: SelectionState = SelectionState(),
    unreadPosition: UnreadPosition = UnreadPosition.SOLO,
    modifier: Modifier = Modifier
) {
    val isUnread = !thread.isRead
    val senderInitial = thread.from.firstOrNull()?.uppercase() ?: "?"
    val unreadShape: androidx.compose.ui.graphics.Shape? = null
    val verticalPad = if (compactMode) 8.dp else 13.dp
    val hapticFeedback = LocalHapticFeedback.current
    val avatarClickAction = if (selection.isBulkMode) selection.onSelectToggle else onClick
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val rowScale by animateFloatAsState(
        targetValue = if (isPressed) 0.985f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "rowScale"
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
            .then(
                if (unreadShape != null)
                    Modifier
                        .clip(unreadShape)
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = MonoOpacity.subtle))
                else Modifier
            )
            .scale(rowScale)
            .then(
                if (selection.isBulkMode) {
                    Modifier.combinedClickable(
                        interactionSource = interactionSource,
                        onClick = selection.onRangeSelect,
                        onLongClick = selection.onSelectToggle
                    )
                } else {
                    Modifier.combinedClickable(
                        interactionSource = interactionSource,
                        onClick = onClick,
                        onLongClick = onLongClick
                    )
                }
            )
            .padding(horizontal = 12.dp, vertical = verticalPad),
        verticalAlignment = Alignment.Top
    ) {
        Box {
            SenderAvatar(
                senderInitial = senderInitial,
                seed = thread.fromEmail.ifBlank { thread.from },
                isSelected = selection.isSelected,
                isBulkMode = selection.isBulkMode,
                onClick = avatarClickAction,
                onLongClick = {
                    if (!selection.isBulkMode) {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                        selection.onAvatarLongClick()
                    }
                },
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            EmailItemSenderInfo(thread = thread, isUnread = isUnread, use24HourTime = use24HourTime)
            EmailItemSubject(thread = thread, isUnread = isUnread)
            if (showSnippet) {
                EmailItemSnippet(thread = thread, compactMode = compactMode)
            }
        }
    }
}


@Composable
private fun EmailItemSenderInfo(thread: EmailThread, isUnread: Boolean, use24HourTime: Boolean) {
    val senderWeight = if (isUnread) FontWeight.Bold else FontWeight.Medium
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f, fill = false)
        ) {
            Text(
                text = displayName(thread.from),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = senderWeight,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (thread.messageCount > 1) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${thread.messageCount}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = MonoOpacity.secondary),
                    modifier = Modifier
                        .background(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = cornerShape(4.dp)
                        )
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (thread.isStarred) {
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = "Starred",
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = formatTimestamp(thread.date, use24HourTime),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Medium,
            color = if (isUnread) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface.copy(alpha = MonoOpacity.tertiary)
        )
        if (isUnread) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
            )
        }
    }
}

@Composable
private fun EmailItemSubject(thread: EmailThread, isUnread: Boolean) {
    Text(
        text = thread.subject,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Normal,
        color = MaterialTheme.colorScheme.onSurface.copy(
            alpha = if (isUnread) 1f else MonoOpacity.secondary
        ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun EmailItemSnippet(thread: EmailThread, compactMode: Boolean) {
    Text(
        text = thread.snippet,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = MonoOpacity.secondary),
        maxLines = if (compactMode) 1 else 2,
        overflow = TextOverflow.Ellipsis
    )
}
@Composable
private fun SenderAvatar(
    senderInitial: String,
    seed: String = senderInitial,
    isSelected: Boolean = false,
    isBulkMode: Boolean = false,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val hue = (seed.lowercase().hashCode().toLong().let { if (it < 0) -it else it } % 360).toFloat()
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val avatarBg = Color.hsl(hue, 0.42f, if (dark) 0.26f else 0.86f)
    val avatarFg = Color.hsl(hue, 0.55f, if (dark) 0.86f else 0.26f)
    val avatarModifier = modifier
        .size(44.dp)
        .clip(CircleShape)
    Box(
        modifier = avatarModifier
            .background(avatarBg)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(
            visible = !isBulkMode,
            enter = scaleIn() + fadeIn(),
            exit = scaleOut() + fadeOut()
        ) {
            Text(
                text = senderInitial,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = avatarFg
            )
        }
        AnimatedVisibility(
            visible = isBulkMode,
            enter = scaleIn() + fadeIn(),
            exit = scaleOut() + fadeOut()
        ) {
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(3.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = "Not selected",
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }
}
private fun displayName(from: String): String {
    val nameMatch = displayNameRegex.find(from)
    return nameMatch?.groupValues?.get(1)?.trim() ?: from.trim()
}
private val time12Formatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
private val time24Formatter = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
private val dayFormatter = DateTimeFormatter.ofPattern("EEE", Locale.getDefault())
private val dateFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
private val fullDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

private fun formatTimestamp(epochMillis: Long, use24HourTime: Boolean): String {
    val timeFormatter = if (use24HourTime) time24Formatter else time12Formatter
    if (epochMillis == 0L) return ""
    val zdt = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
    val date = zdt.toLocalDate()
    val today = LocalDate.now(ZoneId.systemDefault())
    return when {
        date == today ->
            timeFormatter.format(zdt)
        date.isAfter(today.minusDays(7)) ->
            dayFormatter.format(zdt)
        date.year == today.year ->
            dateFormatter.format(zdt)
        else ->
            fullDateFormatter.format(zdt)
    }
}
