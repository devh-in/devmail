package `in`.devh.mail.feature.inbox.components

import `in`.devh.mail.feature.inbox.*
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import `in`.devh.mail.ui.theme.DevmailTheme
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
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.graphics.shapes.toPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import `in`.devh.mail.ui.design.jiggle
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
    modifier: Modifier = Modifier,
    onStar: (() -> Unit)? = null,
    attachments: List<String> = emptyList(),
) {
    val isUnread = !thread.isRead
    val senderInitial = displayName(thread.from).firstOrNull()?.uppercase() ?: "?"
    val verticalPad = if (compactMode) 10.dp else 16.dp
    val hapticFeedback = LocalHapticFeedback.current
    val avatarClickAction = if (selection.isBulkMode) selection.onSelectToggle else onClick
    val interactionSource = remember { MutableInteractionSource() }
    val rowColor by animateColorAsState(
        targetValue = when {
            selection.isSelected -> MaterialTheme.colorScheme.secondaryContainer
            isUnread -> MaterialTheme.colorScheme.surfaceContainerHighest
            else -> MaterialTheme.colorScheme.surfaceContainer
        },
        animationSpec = tween(180),
        label = "rowColor"
    )
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier
            .fillMaxWidth()
            .jiggle(interactionSource, 0.97f)
            .background(rowColor)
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
            .padding(start = 20.dp, end = 20.dp, top = verticalPad, bottom = verticalPad),
        verticalAlignment = Alignment.Top
    ) {
        SenderAvatar(
            senderInitial = senderInitial,
            seed = thread.fromEmail.ifBlank { thread.from },
            photoUrl = `in`.devh.mail.ui.design.DevhProfiles.avatarByEmail(thread.fromEmail),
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
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            EmailItemSenderInfo(thread = thread, isUnread = isUnread, use24HourTime = use24HourTime)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    EmailItemSubject(thread = thread, isUnread = isUnread)
                    if (showSnippet) EmailItemSnippet(thread = thread, compactMode = compactMode)
                }
                StarButton(thread.isStarred, onStar)
            }
            if (attachments.isNotEmpty()) AttachmentChips(attachments)
        }
    }
}

@Composable
private fun EmailItemSenderInfo(thread: EmailThread, isUnread: Boolean, use24HourTime: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Name and count take all the spare width, so the time always sits at the row's end.
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = displayName(thread.from),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isUnread) 1f else 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (thread.messageCount > 1) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${thread.messageCount}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50))
                        .padding(horizontal = 7.dp, vertical = 1.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        // The unread dot leads the time, so every row's time ends at the same edge.
        if (isUnread) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = formatTimestamp(thread.date, use24HourTime),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Normal,
            color = if (isUnread) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EmailItemSubject(thread: EmailThread, isUnread: Boolean) {
    Text(
        text = thread.subject.ifBlank { "(no subject)" },
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isUnread) 1f else 0.86f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun EmailItemSnippet(thread: EmailThread, compactMode: Boolean) {
    Text(
        text = thread.snippet,
        style = MaterialTheme.typography.bodySmall,
        color = DevmailTheme.extendedColors.onSurfaceMuted,
        maxLines = if (compactMode) 1 else 2,
        overflow = TextOverflow.Ellipsis
    )
}

/** The trailing star: outline at rest, filled while starred. Tapping toggles it without opening the mail. */
@Composable
private fun StarButton(starred: Boolean, onStar: (() -> Unit)?) {
    val c = MaterialTheme.colorScheme
    if (onStar == null) {
        if (starred) Icon(Icons.Rounded.Star, "Starred", Modifier.padding(start = 8.dp).size(20.dp), tint = c.primary)
        return
    }
    androidx.compose.material3.IconButton(onClick = onStar, modifier = Modifier.size(40.dp)) {
        Icon(
            if (starred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
            contentDescription = if (starred) "Unstar" else "Star",
            tint = if (starred) c.primary else c.onSurfaceVariant,
        )
    }
}

/** Up to two attachment names as outlined chips under the row, then "+N". */
@Composable
private fun AttachmentChips(names: List<String>) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        names.take(2).forEach { n ->
            val ext = n.substringAfterLast('.', "").lowercase()
            val icon = when (ext) {
                "png", "jpg", "jpeg", "gif", "webp", "heic" -> Icons.Rounded.Image
                "pdf" -> Icons.Rounded.PictureAsPdf
                else -> Icons.Rounded.AttachFile
            }
            Row(
                Modifier.widthIn(max = 150.dp).border(1.dp, c.outlineVariant, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, null, Modifier.size(16.dp), tint = c.onSurfaceVariant)
                Spacer(Modifier.width(6.dp))
                Text(n, style = MaterialTheme.typography.labelMedium, color = c.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (names.size > 2) Text("+${names.size - 2}", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
    }
}

/** Rounded-square (squircle) avatar: tinted initial, or an ink check while selecting. */
@Composable
private fun SenderAvatar(
    senderInitial: String,
    seed: String = senderInitial,
    photoUrl: String? = null,
    isSelected: Boolean = false,
    isBulkMode: Boolean = false,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val pick = (seed.lowercase().hashCode().toLong().let { if (it < 0) -it else it } % 3).toInt()
    val (avatarBg, avatarFg) = when (pick) {
        0 -> scheme.primaryContainer to scheme.onPrimaryContainer
        1 -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        else -> scheme.secondaryContainer to scheme.onSecondaryContainer
    }
    val ink = DevmailTheme.extendedColors
    // Shape morph: circle at rest, scalloped cookie while selected.
    val selected = isBulkMode && isSelected
    val morphProgress by animateFloatAsState(
        if (selected) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "avatarMorph"
    )
    val shape = remember { avatarMorphShape() }
    shape.progress = morphProgress
    val bg by animateColorAsState(if (selected) scheme.primary else avatarBg, label = "avatarBg")
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(shape)
            .background(bg)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(visible = !isBulkMode, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
            Text(
                text = senderInitial,
                style = MaterialTheme.typography.titleMedium,
                color = avatarFg
            )
        }
        // The sender's devh profile picture over the initial; on 404 the initial stays.
        if (photoUrl != null && !isBulkMode) coil.compose.AsyncImage(
            model = photoUrl, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            onError = { `in`.devh.mail.ui.design.DevhProfiles.miss(photoUrl) },
            modifier = Modifier.matchParentSize()
        )
        AnimatedVisibility(visible = isBulkMode, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
            if (isSelected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected",
                    tint = scheme.onPrimary,
                    modifier = Modifier.size(26.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = "Not selected",
                    tint = avatarFg.copy(alpha = 0.7f),
                    modifier = Modifier.size(26.dp)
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

/** A Shape that morphs from a circle to a 9-sided cookie as [progress] goes 0 to 1. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
private class AvatarMorphShape(private val morph: androidx.graphics.shapes.Morph) : androidx.compose.ui.graphics.Shape {
    var progress by mutableFloatStateOf(0f)
    override fun createOutline(size: androidx.compose.ui.geometry.Size, layoutDirection: androidx.compose.ui.unit.LayoutDirection, density: androidx.compose.ui.unit.Density): androidx.compose.ui.graphics.Outline {
        val m = android.graphics.Matrix().apply { setScale(size.width, size.height) }
        val android = morph.toPath(progress.coerceIn(0f, 1f)).also { it.transform(m) }
        return androidx.compose.ui.graphics.Outline.Generic(android.asComposePath())
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
private fun avatarMorphShape(): AvatarMorphShape =
    AvatarMorphShape(androidx.graphics.shapes.Morph(androidx.compose.material3.MaterialShapes.Circle, androidx.compose.material3.MaterialShapes.Cookie9Sided))
