package `in`.devh.mail.feature.inbox.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import `in`.devh.mail.core.data.settings.DockTabId
import `in`.devh.mail.model.InboxTab

/** The single primary action of the mail screen: compose, or a cleanup action in Spam and Trash. */
internal enum class DockAction(val icon: ImageVector, val label: String, val destructive: Boolean) {
    COMPOSE(Icons.Rounded.Edit, "Compose", false),
    MOVE_SPAM_TO_TRASH(Icons.Rounded.Delete, "Clear spam", true),
    EMPTY_TRASH(Icons.Rounded.DeleteForever, "Empty trash", true),
}

/**
 * Material 3 Expressive navigation: a short navigation bar with the three app destinations and
 * one primary action. Compose opens a FAB menu (new message, new meeting); in Spam and Trash the
 * action is a plain extended FAB for the cleanup.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MailNavigation(
    action: DockAction,
    onAction: () -> Unit,
    onMail: () -> Unit,
    onMeet: () -> Unit,
    onSettings: () -> Unit,
    onChat: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    var menuOpen by remember { mutableStateOf(false) }
    Box(modifier.fillMaxWidth()) {
        if (action == DockAction.COMPOSE) {
            FloatingActionButtonMenu(
                expanded = menuOpen,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 80.dp)
                    .windowInsetsPadding(WindowInsets.navigationBars),
                button = {
                    ToggleFloatingActionButton(checked = menuOpen, onCheckedChange = { menuOpen = it }) {
                        val icon = if (checkedProgress > 0.5f) Icons.Rounded.Close else Icons.Rounded.Edit
                        Icon(icon, contentDescription = if (menuOpen) "Close menu" else "Compose")
                    }
                }
            ) {
                FloatingActionButtonMenuItem(
                    onClick = { menuOpen = false; onAction() },
                    text = { Text("New message") },
                    icon = { Icon(Icons.Rounded.Edit, null) },
                )
                FloatingActionButtonMenuItem(
                    onClick = { menuOpen = false; onMeet() },
                    text = { Text("New meeting") },
                    icon = { Icon(Icons.Rounded.Videocam, null) },
                )
            }
        } else {
            ExtendedFloatingActionButton(
                onClick = onAction,
                expanded = NavigationBarState.navLabelVisibility > 0.5f,
                icon = { Icon(action.icon, contentDescription = null) },
                text = { Text(action.label) },
                containerColor = scheme.errorContainer,
                contentColor = scheme.onErrorContainer,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 96.dp)
                    .windowInsetsPadding(WindowInsets.navigationBars)
            )
        }
        ShortNavigationBar(modifier = Modifier.align(Alignment.BottomCenter)) {
            ShortNavigationBarItem(selected = true, onClick = onMail, icon = { Icon(Icons.Rounded.Mail, null) }, label = { Text("Mail") })
            ShortNavigationBarItem(selected = false, onClick = onChat, icon = { Icon(Icons.Rounded.Chat, null) }, label = { Text("Chat") })
            ShortNavigationBarItem(selected = false, onClick = onMeet, icon = { Icon(Icons.Rounded.Videocam, null) }, label = { Text("Meet") })
            ShortNavigationBarItem(selected = false, onClick = onSettings, icon = { Icon(Icons.Rounded.Settings, null) }, label = { Text("Settings") })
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
