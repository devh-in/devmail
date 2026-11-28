package `in`.devh.mail.feature.inbox.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import `in`.devh.mail.core.data.auth.UserProfile
import `in`.devh.mail.core.data.settings.AppSettings
import `in`.devh.mail.core.data.settings.DockTabId
import `in`.devh.mail.model.InboxTab
import dev.chrisbanes.haze.hazeSource

@Composable
internal fun FoldersScreen(
    unifiedInboxEnabled: Boolean, appSettings: AppSettings, userProfile: UserProfile?,
    accounts: List<UserProfile>, currentTab: InboxTab,
    onOpenProfile: () -> Unit, onFolderClick: (InboxTab) -> Unit
) {
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    var query by remember { mutableStateOf("") }
    Scaffold(topBar = {
        Column(Modifier.statusBarsPadding()) {
            InboxSearchBar(userProfile = userProfile, accounts = accounts, query = query,
                onQueryChange = { query = it }, onServerSearch = { focusManager.clearFocus() }, placeholder = "Search folders",
                actions = SearchBarActions(onMarkAllRead = {}, onUndo = {}, onOpenProfile = onOpenProfile),
                isRefreshing = false, unifiedInboxEnabled = unifiedInboxEnabled)
        }
    }, bottomBar = {
        BottomDockBar(currentTab, appSettings.dockConfig, unifiedInboxEnabled, appSettings,
            onTabClick = onFolderClick, onOpenFolders = {}, foldersSelected = true,
            modifier = Modifier.navigationBarsPadding().padding(bottom = 8.dp))
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())
            .nestedScroll(NavigationBarState.navScrollConnection)
            .hazeSource(NavigationBarState.backdrop)
            .verticalScroll(rememberScrollState()).padding(bottom = padding.calculateBottomPadding())) {
            androidx.compose.material3.Text(
                "Folders",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
            )
            DockTabId.entries.filter { it != DockTabId.UNIFIED && it.label(unifiedInboxEnabled).contains(query, ignoreCase = true) }.forEach { folder ->
                val selected = folder.toInboxTab() == currentTab
                ListItem(
                    headlineContent = {
                        Text(
                            folder.label(unifiedInboxEnabled),
                            fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Normal
                        )
                    },
                    leadingContent = { Icon(folder.icon(unifiedInboxEnabled), contentDescription = null) },
                    colors = ListItemDefaults.colors(
                        containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent,
                        headlineColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        leadingIconColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                        .fillMaxWidth()
                        .heightIn(min = 60.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                        .clickable { onFolderClick(folder.toInboxTab()) }
                )
            }
        }
    }
}
