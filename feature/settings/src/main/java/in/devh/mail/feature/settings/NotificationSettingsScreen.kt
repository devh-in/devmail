package `in`.devh.mail.feature.settings

import `in`.devh.mail.core.model.Brand

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import `in`.devh.mail.core.data.auth.AuthManager
import `in`.devh.mail.core.data.settings.*
import `in`.devh.mail.core.data.worker.NotificationActionReceiver
import `in`.devh.mail.core.data.worker.NotificationChannelManager
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NotificationSettingsScreen(
    authManager: AuthManager,
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val settings by viewModel.settings.collectAsState()
    val accounts by authManager.accountsFlow.collectAsState(initial = emptyList())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    ScrollableSettingsScaffold(title = "Notifications", onBack = onBack) {
        val powerManager = context.getSystemService(android.content.Context.POWER_SERVICE) as? android.os.PowerManager
        var batteryExempt by remember { mutableStateOf(powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true) }
        var linksOff by remember { mutableStateOf(devhLinksOff(context)) }
        val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner) {
            val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                    batteryExempt = powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
                    linksOff = devhLinksOff(context)
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
        if (!batteryExempt) {
            GroupLabel(text = "Reliable delivery", modifier = Modifier.padding(horizontal = 16.dp))
            SettingsCard {
                InfoRow(
                    icon = Icons.Rounded.BatteryAlert,
                    title = "Allow background activity",
                    value = "Recommended",
                    onClick = { `in`.devh.mail.core.data.util.BatteryOptimization.requestExemptionIfNeeded(context) }
                )
            }
            Spacer(Modifier.height(16.dp))
        }

        if (linksOff > 0) {
            GroupLabel(text = "devh links", modifier = Modifier.padding(horizontal = 16.dp))
            SettingsCard {
                InfoRow(
                    icon = Icons.Rounded.Link,
                    title = "Open devh links in this app",
                    value = "Turn on",
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS, android.net.Uri.parse("package:${context.packageName}"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                )
            }
            Text(
                "Docs, chat, calendar, Drive, forms and call links open in the browser until \"Open supported links\" is on and the devh links are checked.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
            Spacer(Modifier.height(8.dp))
        }

        if (accounts.isNotEmpty()) {
            GroupLabel(text = "Accounts", modifier = Modifier.padding(horizontal = 16.dp))
            SettingsCard {
                accounts.forEachIndexed { index, account ->
                    val isEnabled = !settings.disabledNotificationAccounts.contains(account.id)
                    SettingsToggleRow(
                        icon = Icons.Rounded.AccountCircle,
                        title = account.email,
                        subtitle = "Enable notifications",
                        checked = isEnabled,
                        onCheckedChange = { checked ->
                            val newSet = settings.disabledNotificationAccounts.toMutableSet()
                            if (checked) newSet.remove(account.id) else newSet.add(account.id)
                            viewModel.setDisabledNotificationAccounts(newSet)
                        }
                    )
                    
                    if (isEnabled) {
                        val profile by viewModel.notificationProfileFlow(account.id)
                            .collectAsState(initial = NotificationProfile.defaults())
                        CardDivider()
                        BottomSheetPickerRow(
                            icon = Icons.Rounded.NotificationsActive,
                            title = "Alert style",
                            currentValue = profile.importance.displayName(),
                            options = NotificationImportance.entries.map { it.displayName() },
                            onSelected = { idx ->
                                viewModel.setNotificationProfile(
                                    account.id, profile.copy(importance = NotificationImportance.entries[idx])
                                )
                            }
                        )
                        CardDivider()
                        BottomSheetPickerRow(
                            icon = Icons.Rounded.VolumeUp,
                            title = "Sound",
                            currentValue = profile.sound.displayName(),
                            options = NotificationSound.entries.map { it.displayName() },
                            onSelected = { idx ->
                                viewModel.setNotificationProfile(
                                    account.id, profile.copy(sound = NotificationSound.entries[idx])
                                )
                            }
                        )
                        CardDivider()
                        SettingsToggleRow(
                            icon = Icons.Rounded.Vibration,
                            title = "Vibrate",
                            subtitle = "Vibrate when a notification arrives",
                            checked = profile.vibrate,
                            onCheckedChange = { checked ->
                                viewModel.setNotificationProfile(account.id, profile.copy(vibrate = checked))
                            }
                        )
                        CardDivider()
                        BottomSheetPickerRow(
                            icon = Icons.Rounded.Lock,
                            title = "Lock screen preview",
                            currentValue = profile.preview.displayName(),
                            options = NotificationPreview.entries.map { it.displayName() },
                            onSelected = { idx ->
                                viewModel.setNotificationProfile(
                                    account.id, profile.copy(preview = NotificationPreview.entries[idx])
                                )
                            }
                        )
                        CardDivider()
                        SettingsToggleRow(
                            icon = Icons.Rounded.Badge,
                            title = "App icon badge",
                            subtitle = "Show the app icon badge with a count",
                            checked = profile.badge,
                            onCheckedChange = { checked ->
                                viewModel.setNotificationProfile(account.id, profile.copy(badge = checked))
                            }
                        )
                        CardDivider()
                        InfoRow(
                            icon = Icons.Rounded.Tune,
                            title = "System channel settings",
                            value = "",
                            onClick = {
                                val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    putExtra(Settings.EXTRA_CHANNEL_ID, NotificationChannelManager.channelIdFor(account.id, profile))
                                }
                                try {
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                }
                            }
                        )
                    }

                    if (index < accounts.lastIndex) {
                        CardDivider()
                    }
                }
            }
        }

        GroupLabel(text = "Quick Actions", modifier = Modifier.padding(horizontal = 16.dp))
        SettingsCard {
            val quickActions = settings.notificationQuickActions
            val rows = listOf(
                Triple(Icons.Rounded.Reply, "Reply", "reply"),
                Triple(Icons.Rounded.Archive, "Archive", "archive"),
                Triple(Icons.Rounded.Delete, "Trash", "delete"),
                Triple(Icons.Rounded.Snooze, "Snooze", "snooze")
            )
            rows.forEachIndexed { index, (icon, title, id) ->
                SettingsToggleRow(
                    icon = icon,
                    title = title,
                    subtitle = "Show on new-email notification",
                    checked = id in quickActions,
                    onCheckedChange = { checked ->
                        val newSet = quickActions.toMutableSet()
                        if (checked) newSet.add(id) else newSet.remove(id)
                        viewModel.setNotificationQuickActions(newSet)
                    }
                )
                if (index < rows.lastIndex) {
                    CardDivider()
                }
            }
            Text(
                text = "Android shows up to 3 actions on a notification — turn off the ones you don't use.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** How many devh hosts Android won't open in this app (App Links not verified nor chosen by the person). 0 before Android 12. */
internal fun devhLinksOff(context: android.content.Context): Int {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return 0
    val dvm = context.getSystemService(android.content.pm.verify.domain.DomainVerificationManager::class.java) ?: return 0
    val state = runCatching { dvm.getDomainVerificationUserState(context.packageName) }.getOrNull() ?: return 0
    if (!state.isLinkHandlingAllowed) return state.hostToStateMap.size.coerceAtLeast(1)
    return state.hostToStateMap.count { (host, st) ->
        host.endsWith(".${Brand.DOMAIN}") && st == android.content.pm.verify.domain.DomainVerificationUserState.DOMAIN_STATE_NONE
    }
}
