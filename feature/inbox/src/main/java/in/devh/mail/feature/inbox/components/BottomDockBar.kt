package `in`.devh.mail.feature.inbox.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.devh.mail.core.data.settings.DockTabId
import `in`.devh.mail.model.InboxTab
import `in`.devh.mail.ui.theme.DevmailTheme

/** The one contextual action the dock offers next to its destinations. */
internal enum class DockAction(val icon: ImageVector, val label: String, val destructive: Boolean) {
    COMPOSE(Icons.Rounded.Edit, "Compose", false),
    MOVE_SPAM_TO_TRASH(Icons.Rounded.Delete, "Clear spam", true),
    EMPTY_TRASH(Icons.Rounded.DeleteForever, "Empty trash", true),
}

/**
 * Floating "ink" dock: Mail / Meet / Settings destinations in a dark capsule, and a separate
 * contextual action button (compose, or a cleanup action in Spam and Trash) in the thumb zone.
 * While the list scrolls down the labels collapse so the dock gets out of the way.
 */
@Composable
internal fun AtelierDock(
    action: DockAction,
    onAction: () -> Unit,
    onMail: () -> Unit,
    onMeet: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ink = DevmailTheme.extendedColors.ink
    val onInk = DevmailTheme.extendedColors.onInk
    val expanded = NavigationBarState.navLabelVisibility > 0.5f
    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(64.dp)
                .shadow(14.dp, RoundedCornerShape(32.dp), ambientColor = Color(0x33000000), spotColor = Color(0x55000000))
                .clip(RoundedCornerShape(32.dp))
                .background(ink)
                .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(32.dp))
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DockDestination(Icons.Rounded.Mail, "Mail", selected = true, showLabel = expanded, onClick = onMail, modifier = Modifier.weight(if (expanded) 1.35f else 1f))
            DockDestination(Icons.Rounded.Videocam, "Meet", selected = false, showLabel = false, onClick = onMeet, modifier = Modifier.weight(1f))
            DockDestination(Icons.Rounded.Tune, "Settings", selected = false, showLabel = false, onClick = onSettings, modifier = Modifier.weight(1f))
        }
        ActionButton(action = action, expanded = expanded, onClick = onAction)
    }
}

@Composable
private fun DockDestination(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    showLabel: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val highlight = DevmailTheme.extendedColors.highlight
    val onHighlight = DevmailTheme.extendedColors.onHighlight
    val onInk = DevmailTheme.extendedColors.onInk
    val haptics = LocalHapticFeedback.current
    val bg by animateColorAsState(if (selected) highlight else Color.Transparent, label = "dockBg")
    val fg by animateColorAsState(if (selected) onHighlight else onInk.copy(alpha = 0.72f), label = "dockFg")
    Row(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(26.dp))
            .background(bg)
            .clickable(role = Role.Tab) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .semantics { contentDescription = label; this.selected = selected },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(24.dp))
        if (selected && showLabel) {
            Spacer(Modifier.width(8.dp))
            Text(label, color = fg, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun ActionButton(action: DockAction, expanded: Boolean, onClick: () -> Unit) {
    val ext = DevmailTheme.extendedColors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.92f else 1f,
        spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "actionScale"
    )
    val container = if (action.destructive) MaterialTheme.colorScheme.errorContainer else ext.highlight
    val content = if (action.destructive) MaterialTheme.colorScheme.onErrorContainer else ext.onHighlight
    AnimatedContent(
        targetState = action,
        transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.8f)) togetherWith (fadeOut() + scaleOut(targetScale = 0.8f)) },
        label = "dockAction"
    ) { a ->
        val withLabel = a.destructive && expanded
        Row(
            modifier = Modifier
                .graphicsLayer(scaleX = scale, scaleY = scale)
                .height(64.dp)
                .then(if (withLabel) Modifier.widthIn(min = 64.dp) else Modifier.width(64.dp))
                .shadow(14.dp, CircleShape, ambientColor = Color(0x33000000), spotColor = Color(0x55000000))
                .clip(if (withLabel) RoundedCornerShape(32.dp) else CircleShape)
                .background(container)
                .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = a.label }
                .padding(horizontal = if (withLabel) 20.dp else 0.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(a.icon, contentDescription = null, tint = content, modifier = Modifier.size(26.dp))
            if (withLabel) {
                Spacer(Modifier.width(8.dp))
                Text(a.label, color = content, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}

internal fun DockTabId.toInboxTab(): InboxTab = when (this) {
    DockTabId.UNIFIED -> InboxTab.UNIFIED
    DockTabId.INBOX -> InboxTab.INBOX
    DockTabId.SENT -> InboxTab.SENT
    DockTabId.ARCHIVED -> InboxTab.ARCHIVED
    DockTabId.SNOOZED -> InboxTab.SNOOZED
    DockTabId.STARRED -> InboxTab.STARRED
    DockTabId.TRASH -> InboxTab.TRASH
    DockTabId.SPAM -> InboxTab.SPAM
    DockTabId.DRAFTS -> InboxTab.DRAFTS
}

internal fun DockTabId.icon(unifiedInboxEnabled: Boolean): ImageVector = when (this) {
    DockTabId.UNIFIED -> Icons.Rounded.Inbox
    DockTabId.INBOX -> if (unifiedInboxEnabled) Icons.Rounded.Home else Icons.Rounded.Inbox
    DockTabId.SENT -> Icons.AutoMirrored.Rounded.Send
    DockTabId.ARCHIVED -> Icons.Rounded.Archive
    DockTabId.SNOOZED -> Icons.Rounded.Schedule
    DockTabId.STARRED -> Icons.Rounded.Star
    DockTabId.TRASH -> Icons.Rounded.Delete
    DockTabId.SPAM -> Icons.Rounded.Report
    DockTabId.DRAFTS -> Icons.Rounded.Drafts
}

internal fun DockTabId.label(unifiedInboxEnabled: Boolean): String = when (this) {
    DockTabId.UNIFIED -> "Unified"
    DockTabId.INBOX -> if (unifiedInboxEnabled) "All Mail" else "Inbox"
    DockTabId.SENT -> "Sent"
    DockTabId.ARCHIVED -> "Archived"
    DockTabId.SNOOZED -> "Snoozed"
    DockTabId.STARRED -> "Starred"
    DockTabId.TRASH -> "Trash"
    DockTabId.SPAM -> "Spam"
    DockTabId.DRAFTS -> "Drafts"
}
