package com.shrivatsav.monomail.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shrivatsav.monomail.core.network.provider.imap.ImapAccountConfig
import com.shrivatsav.monomail.core.data.auth.AuthManager
import com.shrivatsav.monomail.core.data.auth.UserProfile
import com.shrivatsav.monomail.ui.theme.MonoOpacity
import com.shrivatsav.monomail.ui.theme.cornerShape

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AccountsSettingsScreen(
    authManager: AuthManager,
    onBack: () -> Unit
) {
    val accounts by authManager.accountsFlow.collectAsState(initial = emptyList())
    val reauthInfo by authManager.reauthNeeded.collectAsState()
    var selectedImapAccount by remember { mutableStateOf<UserProfile?>(null) }

    ScrollableSettingsScaffold(title = "Accounts", onBack = onBack) {
        if (accounts.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                Text("No accounts found", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            SettingsCard {
                accounts.forEachIndexed { index, account ->
                    val isReauthNeeded = reauthInfo?.email == account.email
                    val statusText = if (isReauthNeeded) "Sign in required" else "Connected"
                    val statusColor = if (isReauthNeeded) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedImapAccount = account }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Storage,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = account.email,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = account.provider.replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = " • ",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = statusColor
                                )
                            }
                        }
                    }
                    if (index < accounts.size - 1) {
                        CardDivider()
                    }
                }
            }
        }
    }

    selectedImapAccount?.let { selected ->
        val current = accounts.firstOrNull { it.id == selected.id } ?: selected
        ImapAccountDetailDialog(
            account = current,
            authManager = authManager,
            onDismiss = { selectedImapAccount = null }
        )
    }
}

@Composable
private fun ImapAccountDetailDialog(
    account: UserProfile,
    authManager: AuthManager,
    onDismiss: () -> Unit
) {
    val reauthInfo by authManager.reauthNeeded.collectAsState()
    AlertDialog(
        onDismissRequest = onDismiss,
        text = {
            AccountDetailContent(account, reauthInfo?.email == account.email, ImapAccountConfig.devh(account.email))
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

/** Identity: initials avatar, name/email, connection status. */
@Composable
private fun AccountIdentityHeader(account: UserProfile, isReauthNeeded: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initialsOf(account),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = account.displayName.ifBlank { account.email },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .then(
                            if (isReauthNeeded) {
                                Modifier.border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            } else {
                                Modifier.background(MaterialTheme.colorScheme.onSurface)
                            }
                        )
                )
                Text(
                    text = if (isReauthNeeded) "Sign in required" else "Connected",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = MonoOpacity.secondary)
                )
                Text(
                    text = "· ${account.provider.replaceFirstChar { it.uppercase() }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = MonoOpacity.secondary)
                )
            }
        }
    }
}

private fun initialsOf(account: UserProfile): String {
    val name = account.displayName.trim()
    if (name.isNotEmpty()) {
        val parts = name.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (parts.size >= 2) return (parts[0].take(1) + parts[1].take(1)).uppercase()
        return name.take(1).uppercase()
    }
    return account.email.take(1).uppercase()
}

/** Read-only view: identity + IMAP/SMTP section cards. */
@Composable
private fun AccountDetailContent(
    account: UserProfile,
    isReauthNeeded: Boolean,
    config: ImapAccountConfig
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        AccountIdentityHeader(account, isReauthNeeded)

        ConfigSectionCard(title = "IMAP", icon = Icons.Rounded.MoveToInbox) {
            ConfigRow("Host", config.imapHost, mono = true)
            ConfigRow("Port", config.imapPort.toString(), mono = true)
            ConfigRow("Security", "TLS")
            if (config.username.isNotBlank() && config.username != account.email) {
                ConfigRow("Server user", config.username, mono = true)
            }
        }

        ConfigSectionCard(title = "SMTP", icon = Icons.Rounded.Send) {
            ConfigRow("Host", config.smtpHost.ifBlank { "Uses IMAP host" }, mono = true)
            ConfigRow("Port", if (config.smtpPort > 0) config.smtpPort.toString() else "Auto", mono = true)
            ConfigRow("Security", "TLS")
        }
    }
}

/** Grouped card matching the settings screens' visual language. */
@Composable
private fun ConfigSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = cornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(vertical = 8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            content()
        }
    }
}

/** Label left, value right — technical values in monospace. */
@Composable
private fun ConfigRow(label: String, value: String, mono: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = MonoOpacity.secondary),
            modifier = Modifier.weight(0.45f)
        )
        Text(
            text = value,
            style = if (mono) {
                MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
            } else {
                MaterialTheme.typography.bodyMedium
            },
            fontWeight = if (mono) FontWeight.Normal else FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.55f)
        )
    }
}
