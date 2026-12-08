package `in`.devh.mail.feature.inbox.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import `in`.devh.mail.core.data.settings.DockTabId
import `in`.devh.mail.model.InboxTab
import `in`.devh.mail.ui.theme.DevmailTheme

/** The single primary action of the mail screen: compose, or a cleanup action in Spam and Trash. */
internal enum class DockAction(val icon: ImageVector, val label: String, val destructive: Boolean) {
    COMPOSE(Icons.Rounded.Edit, "Compose", false),
    MOVE_SPAM_TO_TRASH(Icons.Rounded.Delete, "Clear spam", true),
    EMPTY_TRASH(Icons.Rounded.DeleteForever, "Empty trash", true),
}

/**
 * Standard Material 3 navigation: a navigation bar with the three app destinations and one
 * extended FAB for the primary action. The FAB collapses to an icon while the list scrolls down.
 * The world only tints it: the active destination is printed in the orange ink.
 */
@Composable
internal fun MailNavigation(
    action: DockAction,
    onAction: () -> Unit,
    onMail: () -> Unit,
    onMeet: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = DevmailTheme.extendedColors
    val expanded = NavigationBarState.navLabelVisibility > 0.5f
    Box(modifier.fillMaxWidth()) {
        ExtendedFloatingActionButton(
            onClick = onAction,
            expanded = expanded,
            icon = { Icon(action.icon, contentDescription = null) },
            text = { Text(action.label) },
            containerColor = if (action.destructive) MaterialTheme.colorScheme.errorContainer else ext.highlight,
            contentColor = if (action.destructive) MaterialTheme.colorScheme.onErrorContainer else ext.onHighlight,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 96.dp)
                .windowInsetsPadding(WindowInsets.navigationBars)
        )
        NavigationBar(
            modifier = Modifier.align(Alignment.BottomCenter),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ) {
            val colors = NavigationBarItemDefaults.colors(
                indicatorColor = ext.highlight,
                selectedIconColor = ext.onHighlight,
                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            NavigationBarItem(selected = true, onClick = onMail, icon = { Icon(Icons.Rounded.Mail, null) }, label = { Text("Mail") }, colors = colors)
            NavigationBarItem(selected = false, onClick = onMeet, icon = { Icon(Icons.Rounded.Videocam, null) }, label = { Text("Meet") }, colors = colors)
            NavigationBarItem(selected = false, onClick = onSettings, icon = { Icon(Icons.Rounded.Settings, null) }, label = { Text("Settings") }, colors = colors)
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
