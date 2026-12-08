package `in`.devh.mail.feature.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReadingSettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val settings by viewModel.settings.collectAsState()

    ScrollableSettingsScaffold(title = "Reading & privacy", onBack = onBack) {
        SettingsCard {
            val inline = listOf("Images and attachments" to (true to true), "Images only" to (true to false), "Attachments only" to (false to true), "Neither" to (false to false))
            BottomSheetPickerRow(
                icon = Icons.Rounded.Image,
                title = "Inline content",
                currentValue = inline.first { it.second == (settings.showInlineImages to settings.showInlineAttachments) }.first,
                options = inline.map { it.first },
                onSelected = { idx ->
                    viewModel.setShowInlineImages(inline[idx].second.first)
                    viewModel.setShowInlineAttachments(inline[idx].second.second)
                }
            )
            CardDivider()
            SettingsToggleRow(
                icon = Icons.Rounded.DarkMode,
                title = "Dark Mode for Emails",
                subtitle = "In a dark app, light email backgrounds become dark and dark text becomes light. Images are only dimmed. You can also switch it per email while reading",
                checked = settings.forceDarkMail,
                onCheckedChange = { viewModel.setForceDarkMail(it) }
            )
            CardDivider()
            SettingsToggleRow(
                icon = Icons.Rounded.ImageNotSupported,
                title = "Load Remote Images",
                subtitle = "When off, external images in emails are blocked until you tap to load them",
                checked = settings.loadRemoteImages,
                onCheckedChange = { viewModel.setLoadRemoteImages(it) }
            )
        }
    }
}
