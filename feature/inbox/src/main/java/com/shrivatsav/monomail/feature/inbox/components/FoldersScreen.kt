package com.shrivatsav.monomail.feature.inbox.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.shrivatsav.monomail.core.data.auth.UserProfile
import com.shrivatsav.monomail.core.data.settings.AppSettings
import com.shrivatsav.monomail.core.data.settings.DockTabId
import com.shrivatsav.monomail.model.InboxTab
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
            DockTabId.entries.filter { it != DockTabId.UNIFIED && it.label(unifiedInboxEnabled).contains(query, ignoreCase = true) }.forEach { folder ->
                ListItem(headlineContent = { Text(folder.label(unifiedInboxEnabled)) },
                    leadingContent = { Icon(folder.icon(unifiedInboxEnabled), contentDescription = null) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable { onFolderClick(folder.toInboxTab()) })
            }
        }
    }
}
