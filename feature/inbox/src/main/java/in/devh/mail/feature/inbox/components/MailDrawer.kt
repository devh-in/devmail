package `in`.devh.mail.feature.inbox.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.devh.mail.core.data.auth.UserProfile
import `in`.devh.mail.model.InboxTab

/** Sidebar: switch between Mail folders and Calls, plus Settings. */
@Composable
internal fun MailDrawerContent(
    account: UserProfile?,
    currentTab: InboxTab,
    onTab: (InboxTab) -> Unit,
    onCalls: () -> Unit,
    onSettings: () -> Unit,
    onAccounts: () -> Unit,
) {
    ModalDrawerSheet(
        drawerContainerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.widthIn(max = 320.dp)
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding()) {
            Surface(
                onClick = onAccounts,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp)
            ) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    `in`.devh.mail.ui.components.AvatarCircle(
                        photoUrl = null,
                        displayName = account?.email ?: "Devmail",
                        size = 44.dp,
                        textStyle = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Devmail", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            account?.email ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Icon(Icons.Rounded.UnfoldMore, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            SectionLabel("Mail")
            val mail = listOf(
                Triple(InboxTab.INBOX, "Inbox", Icons.Rounded.Inbox),
                Triple(InboxTab.STARRED, "Starred", Icons.Rounded.Star),
                Triple(InboxTab.SNOOZED, "Snoozed", Icons.Rounded.Schedule),
                Triple(InboxTab.SENT, "Sent", Icons.AutoMirrored.Rounded.Send),
                Triple(InboxTab.DRAFTS, "Drafts", Icons.Rounded.Drafts),
                Triple(InboxTab.ARCHIVED, "Archive", Icons.Rounded.Archive),
                Triple(InboxTab.SPAM, "Spam", Icons.Rounded.Report),
                Triple(InboxTab.TRASH, "Trash", Icons.Rounded.Delete),
            )
            mail.forEach { (tab, label, icon) -> DrawerRow(icon, label, currentTab == tab) { onTab(tab) } }
            HorizontalDivider(Modifier.padding(horizontal = 28.dp, vertical = 8.dp))
            SectionLabel("Apps")
            DrawerRow(Icons.Rounded.Videocam, "Calls", false, onCalls)
            HorizontalDivider(Modifier.padding(horizontal = 28.dp, vertical = 8.dp))
            DrawerRow(Icons.Rounded.Settings, "Settings", false, onSettings)
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 28.dp, top = 8.dp, bottom = 4.dp)
    )
}

@Composable
private fun DrawerRow(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    NavigationDrawerItem(
        icon = { Icon(icon, null) },
        label = { Text(label) },
        selected = selected,
        onClick = onClick,
        modifier = Modifier.padding(horizontal = 12.dp)
    )
}
