package `in`.devh.mail.feature.settings

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import `in`.devh.mail.core.data.settings.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ComposeSettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val settings by viewModel.settings.collectAsState()

    ScrollableSettingsScaffold(title = "Compose", onBack = onBack) {
        SettingsCard {
            SettingsToggleRow(
                icon = Icons.Rounded.CheckCircle,
                title = "Confirm Before Sending",
                subtitle = "Show confirmation before send",
                checked = settings.confirmBeforeSending,
                onCheckedChange = { viewModel.setConfirmBeforeSending(it) }
            )
            CardDivider()
            SettingsToggleRow(
                icon = Icons.Rounded.EditNote,
                title = "Sent by Devmail signature",
                subtitle = "Append signature to outgoing emails",
                checked = settings.addSignature,
                onCheckedChange = { viewModel.setAddSignature(it) }
            )
            CardDivider()
            val windows = UndoSendWindow.entries
            BottomSheetPickerRow(
                icon = Icons.Rounded.HistoryToggleOff,
                title = "Undo send",
                currentValue = if (!settings.undoSendEnabled) "Off" else settings.undoSendWindow.displayName(),
                options = listOf("Off") + windows.map { it.displayName() },
                onSelected = { idx ->
                    viewModel.setUndoSendEnabled(idx != 0)
                    if (idx != 0) viewModel.setUndoSendWindow(windows[idx - 1])
                }
            )
        }
        TemplatesCard(viewModel = viewModel)
    }
}
