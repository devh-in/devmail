package `in`.devh.mail.feature.settings

import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import `in`.devh.mail.core.data.settings.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InboxSettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val settings by viewModel.settings.collectAsState()
    val material = `in`.devh.mail.ui.design.DesignStyle.from(settings.designStyle) == `in`.devh.mail.ui.design.DesignStyle.MATERIAL

    ScrollableSettingsScaffold(title = "Inbox & navigation", onBack = onBack) {
        SettingsCard {
            BottomSheetPickerRow(
                icon = Icons.Rounded.Sync,
                title = "Sync frequency",
                currentValue = settings.syncFrequency.displayName(),
                options = `in`.devh.mail.core.data.settings.SyncFrequency.entries.map { it.displayName() },
                onSelected = { idx -> viewModel.setSyncFrequency(`in`.devh.mail.core.data.settings.SyncFrequency.entries[idx]) }
            )
            CardDivider()
            SettingsToggleRow(
                icon = Icons.Rounded.Forum,
                title = if (settings.organizeByThread) "Conversation View" else "Message Chain",
                subtitle = if (settings.organizeByThread) "Collapsible grouped threads in detail view" else "All messages expanded as a chain",
                checked = settings.organizeByThread,
                onCheckedChange = { viewModel.setOrganizeByThread(it) }
            )
            CardDivider()
            BottomSheetPickerRow(
                icon = Icons.Rounded.FolderSpecial,
                title = "Smart grouping",
                currentValue = if (!settings.smartGroupingEnabled) "Off" else if (settings.smartGroupingRecentOnly) "Last 24 hours" else "Always",
                options = listOf("Off: no sender folders", "Last 24 hours: group frequent senders from today", "Always: group frequent senders"),
                onSelected = { idx ->
                    viewModel.setSmartGroupingEnabled(idx != 0)
                    if (idx != 0) viewModel.setSmartGroupingRecentOnly(idx == 1)
                }
            )
            if (material) {
            CardDivider()
            BottomSheetPickerRow(
                icon = Icons.Rounded.SwipeLeft,
                title = "Swipe Left",
                currentValue = settings.swipeLeftAction.displayName(),
                options = SwipeAction.entries.map { it.displayName() },
                onSelected = { idx -> viewModel.setSwipeLeftAction(SwipeAction.entries[idx]) }
            )
            CardDivider()
            BottomSheetPickerRow(
                icon = Icons.Rounded.SwipeRight,
                title = "Swipe Right",
                currentValue = settings.swipeRightAction.displayName(),
                options = SwipeAction.entries.map { it.displayName() },
                onSelected = { idx -> viewModel.setSwipeRightAction(SwipeAction.entries[idx]) }
            )
            }
        }
        if (material) {
        Spacer(Modifier.height(16.dp))
        SettingsCard {
            SwipeThresholdRow(
                threshold = settings.swipeThreshold,
                onThresholdChanged = { viewModel.setSwipeThreshold(it) }
            )
        }
        }
    }
}
