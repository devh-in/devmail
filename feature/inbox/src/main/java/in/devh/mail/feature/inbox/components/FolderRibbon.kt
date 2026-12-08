package `in`.devh.mail.feature.inbox.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.devh.mail.core.data.settings.DockTabId
import `in`.devh.mail.model.InboxTab
import `in`.devh.mail.ui.theme.DevmailTheme

private val ribbonFolders = listOf(
    DockTabId.INBOX, DockTabId.STARRED, DockTabId.SENT, DockTabId.DRAFTS,
    DockTabId.ARCHIVED, DockTabId.SNOOZED, DockTabId.SPAM, DockTabId.TRASH,
)

/** Folder switcher: a horizontally scrolling ribbon under the header. The active folder is ink-filled. */
@Composable
internal fun FolderRibbon(
    currentTab: InboxTab,
    unifiedInboxEnabled: Boolean,
    unreadCount: Int,
    onTab: (InboxTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state: LazyListState = rememberLazyListState()
    val activeIndex = ribbonFolders.indexOfFirst {
        it.toInboxTab() == currentTab || (it == DockTabId.INBOX && currentTab == InboxTab.UNIFIED)
    }
    LaunchedEffect(activeIndex) { if (activeIndex >= 0) state.animateScrollToItem((activeIndex - 1).coerceAtLeast(0)) }
    LazyRow(
        state = state,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(ribbonFolders, key = { it.name }) { tab ->
            val selected = ribbonFolders.indexOf(tab) == activeIndex
            val ext = DevmailTheme.extendedColors
            val bg by animateColorAsState(if (selected) ext.ink else androidx.compose.ui.graphics.Color.Transparent, label = "ribbonBg")
            val fg by animateColorAsState(if (selected) ext.onInk else MaterialTheme.colorScheme.onSurfaceVariant, label = "ribbonFg")
            val label = tab.label(unifiedInboxEnabled)
            Surface(
                onClick = { onTab(tab.toInboxTab()) },
                shape = RoundedCornerShape(50),
                color = bg,
                border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.height(38.dp).semantics { contentDescription = "$label folder" }
            ) {
                Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(tab.icon(unifiedInboxEnabled), null, tint = fg, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(label, color = fg, style = MaterialTheme.typography.labelLarge, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
                    if (tab == DockTabId.INBOX && unreadCount > 0) {
                        Spacer(Modifier.width(8.dp))
                        Surface(shape = RoundedCornerShape(50), color = ext.highlight) {
                            Text(
                                if (unreadCount > 99) "99+" else unreadCount.toString(),
                                color = ext.onHighlight,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
