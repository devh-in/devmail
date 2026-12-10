package `in`.devh.mail.feature.inbox.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DrawerState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.devh.mail.model.InboxTab

/** The three top-level destinations on the bottom bar. */
enum class MainTab { MAIL, CHAT, MEET }

/**
 * Material main frame: a modal drawer (folders and apps) around the current destination, with one
 * persistent navigation bar for Mail, Chat and Meet. [barsHidden] drops the bar while a conversation
 * or a meeting lobby fills the screen.
 */
@Composable
internal fun MainFrame(
    tab: MainTab,
    onTab: (MainTab) -> Unit,
    drawerState: DrawerState,
    barsHidden: Boolean,
    mailUnread: Int,
    chatUnread: Int,
    drawer: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen || tab == MainTab.MAIL,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(horizontal = 12.dp)) { drawer() }
            }
        },
    ) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Box(Modifier.weight(1f)) { content() }
            AnimatedVisibility(!barsHidden, enter = expandVertically(), exit = shrinkVertically()) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    Item(tab == MainTab.MAIL, { onTab(MainTab.MAIL) }, Icons.Rounded.Mail, Icons.Outlined.Mail, "Mail", mailUnread)
                    Item(tab == MainTab.CHAT, { onTab(MainTab.CHAT) }, Icons.AutoMirrored.Rounded.Chat, Icons.AutoMirrored.Outlined.Chat, "Chat", chatUnread)
                    Item(tab == MainTab.MEET, { onTab(MainTab.MEET) }, Icons.Rounded.Videocam, Icons.Outlined.Videocam, "Meet", 0)
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Item(selected: Boolean, onClick: () -> Unit, on: ImageVector, off: ImageVector, label: String, count: Int) {
    NavigationBarItem(
        selected = selected, onClick = onClick, label = { Text(label) },
        icon = {
            BadgedBox(badge = {
                if (count > 0) Badge(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError) {
                    Text(if (count > 99) "99+" else "$count")
                }
            }) { Icon(if (selected) on else off, contentDescription = if (count > 0) "$label, $count unread" else label) }
        },
    )
}

/** What the drawer can do, wired by the inbox. */
internal class DrawerActions(
    val onFolder: (InboxTab) -> Unit,
    val onScheduled: () -> Unit,
    val onCalendar: () -> Unit,
    val onDrive: () -> Unit,
    val onForms: () -> Unit,
    val onDocs: () -> Unit,
    val onSettings: () -> Unit,
    val onAppearance: () -> Unit,
)

@Composable
internal fun MailDrawer(
    current: InboxTab?,
    unifiedInboxEnabled: Boolean,
    unread: Int,
    scheduledCount: Int,
    account: String?,
    actions: DrawerActions,
) {
    Text("devmail", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 2.dp))
    account?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 16.dp, bottom = 12.dp)) }
    val folders = buildList {
        if (unifiedInboxEnabled) add(InboxTab.UNIFIED)
        add(InboxTab.INBOX); add(InboxTab.STARRED); add(InboxTab.SNOOZED); add(InboxTab.SENT); add(InboxTab.DRAFTS)
    }
    folders.forEach { t -> Folder(t, current == t, if (t == InboxTab.INBOX || t == InboxTab.UNIFIED) unread else 0, unifiedInboxEnabled) { actions.onFolder(t) } }
    Entry(Icons.Rounded.ScheduleSend, "Scheduled", false, scheduledCount, actions.onScheduled)
    listOf(InboxTab.ARCHIVED, InboxTab.SPAM, InboxTab.TRASH).forEach { t -> Folder(t, current == t, 0, unifiedInboxEnabled) { actions.onFolder(t) } }
    HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
    Text("Apps", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp))
    Entry(Icons.Rounded.CalendarMonth, "Calendar", false, 0, actions.onCalendar)
    Entry(Icons.Rounded.Folder, "Drive", false, 0, actions.onDrive)
    Entry(Icons.Rounded.Assignment, "Forms", false, 0, actions.onForms)
    Entry(Icons.Rounded.Description, "Docs", false, 0, actions.onDocs)
    HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
    Entry(Icons.Rounded.Palette, "Appearance", false, 0, actions.onAppearance)
    Entry(Icons.Rounded.Settings, "Settings", false, 0, actions.onSettings)
}

@Composable
private fun Folder(t: InboxTab, selected: Boolean, count: Int, unified: Boolean, onClick: () -> Unit) {
    val (icon, label) = when (t) {
        InboxTab.UNIFIED -> Icons.Rounded.AllInbox to "All inboxes"
        InboxTab.INBOX -> Icons.Rounded.Inbox to "Inbox"
        InboxTab.STARRED -> Icons.Rounded.Star to "Starred"
        InboxTab.SNOOZED -> Icons.Rounded.Schedule to "Snoozed"
        InboxTab.SENT -> Icons.AutoMirrored.Rounded.Send to "Sent"
        InboxTab.DRAFTS -> Icons.Rounded.Drafts to "Drafts"
        InboxTab.ARCHIVED -> Icons.Rounded.Archive to "Archive"
        InboxTab.SPAM -> Icons.Rounded.Report to "Spam"
        InboxTab.TRASH -> Icons.Rounded.Delete to "Trash"
    }
    Entry(icon, label, selected, count, onClick)
}

@Composable
private fun Entry(icon: ImageVector, label: String, selected: Boolean, count: Int, onClick: () -> Unit) {
    NavigationDrawerItem(
        label = { Text(label) },
        icon = { Icon(icon, null) },
        badge = { if (count > 0) Text("$count", style = MaterialTheme.typography.labelLarge) },
        selected = selected,
        onClick = onClick,
        colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    )
}
