@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package `in`.devh.mail.feature.inbox.components

import `in`.devh.mail.ui.design.bTop
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.devh.mail.core.data.auth.UserProfile
import `in`.devh.mail.ui.components.AvatarCircle
import `in`.devh.mail.ui.theme.cornerShape

internal data class ProfileCardCallbacks(
    val onSignOut: () -> Unit,
    val onShowSwitchAccount: () -> Unit,
    val onCycleAccount: (String) -> Unit,
    val onSettings: () -> Unit,
    val onAddAccount: () -> Unit,
    val onToggleUnified: (Boolean) -> Unit = {},
    val onSwitchAccount: (String) -> Unit = {},
    val onCalls: () -> Unit = {},
    val onChat: () -> Unit = {},
    val onDocs: () -> Unit = {},
    val onCalendar: () -> Unit = {},
    val onForms: () -> Unit = {},
    val onDrive: () -> Unit = {},
    val onProfile: () -> Unit = {},
)

/** Account popup: every account listed in one tap-to-switch list, then the app shortcuts. */
@Composable
internal fun ProfileCard(
    userProfile: UserProfile,
    accounts: List<UserProfile>,
    callbacks: ProfileCardCallbacks,
    unifiedInboxEnabled: Boolean = false,
    inSheet: Boolean = false,
) {
    var confirmSignOut by remember { mutableStateOf(false) }
    if (confirmSignOut) {
        `in`.devh.mail.ui.design.DevmailAlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("Sign out?", fontWeight = FontWeight.Bold) },
            text = { Text("${userProfile.email} will be removed from this device, along with its downloaded mail.") },
            confirmButton = {
                `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = { confirmSignOut = false; callbacks.onSignOut() }) {
                    Text("Sign out", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = { confirmSignOut = false }) { Text("Cancel") } }
        )
    }
    val dk = `in`.devh.mail.ui.design.rememberDK()
    if (dk != null) {
        DesignProfileCard(dk, userProfile, accounts, callbacks, unifiedInboxEnabled, inSheet) { confirmSignOut = true }
        return
    }
    val body: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .then(if (inSheet) Modifier.fillMaxWidth() else Modifier.heightIn(max = 560.dp))
                .verticalScroll(rememberScrollState())
                .padding(vertical = if (inSheet) 0.dp else 12.dp)
                .then(if (inSheet) Modifier.padding(bottom = 16.dp) else Modifier)
        ) {
            Text(
                "Accounts",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 4.dp)
            )
            val ordered = listOf(userProfile) + accounts.filter { it.id != userProfile.id }
            ordered.forEach { account ->
                AccountRow(
                    account = account,
                    isCurrent = account.id == userProfile.id,
                    onClick = { if (account.id != userProfile.id) callbacks.onSwitchAccount(account.id) }
                )
            }
            Spacer(Modifier.height(4.dp))
            MenuRow(Icons.Rounded.AccountCircle, "Profile", callbacks.onProfile)
            MenuRow(Icons.Rounded.Add, "Add account", callbacks.onAddAccount)
            Divider()
            if (accounts.size > 1) {
                UnifiedRow(unifiedInboxEnabled, callbacks.onToggleUnified)
            }
            MenuRow(Icons.AutoMirrored.Rounded.Chat, "Chat", callbacks.onChat)
            MenuRow(Icons.Rounded.Call, "Calls", callbacks.onCalls)
            MenuRow(Icons.Rounded.Description, "Docs", callbacks.onDocs)
            MenuRow(Icons.Rounded.CalendarMonth, "Calendar", callbacks.onCalendar)
            MenuRow(Icons.Rounded.Folder, "Drive", callbacks.onDrive)
            MenuRow(Icons.Rounded.Assignment, "Forms", callbacks.onForms)
            MenuRow(Icons.Rounded.Settings, "Settings", callbacks.onSettings)
            Divider()
            MenuRow(Icons.AutoMirrored.Rounded.Logout, "Sign out", { confirmSignOut = true }, danger = true)
        }
    }
    if (inSheet) { body(); return }
    Surface(
        modifier = Modifier.fillMaxWidth(0.9f),
        shape = cornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 12.dp,
    ) { body() }
}

@Composable
private fun Divider() {
    Box(
        Modifier
            .padding(horizontal = 24.dp, vertical = 8.dp)
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    )
}

@Composable
private fun AccountRow(account: UserProfile, isCurrent: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(cornerShape(18.dp))
            .background(if (isCurrent) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvatarCircle(account.photoUrl, account.displayName.ifBlank { account.email }, 44.dp, MaterialTheme.typography.titleMedium)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = account.displayName.ifBlank { account.email.substringBefore('@') },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = account.email,
                style = MaterialTheme.typography.bodySmall,
                color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (isCurrent) {
            Icon(Icons.Rounded.Check, contentDescription = "Current account", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun UnifiedRow(enabled: Boolean, onToggle: (Boolean) -> Unit) {
    val k = `in`.devh.mail.ui.design.rememberDK()
    if (k != null) {
        `in`.devh.mail.ui.design.ShellToggle(k, "unified inbox: all accounts", enabled, Modifier.padding(horizontal = 20.dp), onToggle)
        return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(cornerShape(16.dp))
            .clickable { onToggle(!enabled) }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Inbox, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("Unified inbox", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text("All accounts combined", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = enabled, onCheckedChange = onToggle)
    }
}

@Composable
private fun MenuRow(icon: ImageVector, label: String, onClick: () -> Unit, danger: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(cornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        )
    }
}


/** The account popup in the active design's voice. */
@Composable
private fun DesignProfileCard(
    k: `in`.devh.mail.ui.design.DK,
    me: UserProfile,
    accounts: List<UserProfile>,
    cb: ProfileCardCallbacks,
    unified: Boolean,
    inSheet: Boolean,
    onSignOut: () -> Unit,
) {
    val t = k.t; val f = k.family
    val ordered = listOf(me) + accounts.filter { it.id != me.id }
    val shell = k.style == `in`.devh.mail.ui.design.DesignStyle.SHELL
    val red = t.ink
    val frame = when {
        inSheet && shell -> Modifier.fillMaxWidth().background(t.bg).bTop(1.dp, t.ink).navigationBarsPadding()
        inSheet -> Modifier.fillMaxWidth().navigationBarsPadding()
        shell -> Modifier.fillMaxWidth(0.92f).background(t.bg).border(1.dp, t.line)
        else -> Modifier.fillMaxWidth(0.92f).clip(k.shape).background(t.line)
    }
    Column(frame.heightIn(max = if (inSheet) 760.dp else 600.dp).verticalScroll(rememberScrollState()).padding(vertical = 14.dp)) {
        if (shell) `in`.devh.mail.ui.design.DText("# accounts", 13f, t.acc, Modifier.padding(horizontal = 18.dp, vertical = 6.dp), weight = 800, family = f)
        else `in`.devh.mail.ui.design.DText("Accounts", 22f, k.onSurface, Modifier.padding(start = 22.dp, end = 22.dp, top = 6.dp, bottom = 8.dp), weight = 700, family = f, ls = -0.03f)
        ordered.forEach { a ->
            val cur = a.id == me.id
            val name = a.displayName.ifBlank { a.email.substringBefore('@') }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = if (shell) 0.dp else 10.dp)
                    .let { if (!shell) it.clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp)).background(if (cur) (t.bg) else Color.Transparent) else it.background(if (cur) t.line.copy(alpha = .5f) else Color.Transparent) }
                    .clickable { if (!cur) cb.onSwitchAccount(a.id) }
                    .padding(horizontal = if (shell) 18.dp else 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (shell) `in`.devh.mail.ui.design.DText(if (cur) ">" else " ", 14f, t.acc, Modifier.width(18.dp), weight = 800, family = f)
                else Box(Modifier.size(42.dp).clip(CircleShape).background(if (cur) t.acc else (t.line)), contentAlignment = Alignment.Center) {
                    `in`.devh.mail.ui.design.DText(name.take(1).uppercase(), 16f, if (cur) t.accInk else k.onSurface, weight = 700, family = f)
                }
                Column(Modifier.weight(1f).padding(start = if (shell) 0.dp else 12.dp)) {
                    `in`.devh.mail.ui.design.DText(if (shell) a.email else name, 15f, k.onSurface, weight = if (cur) 700 else 500, family = f, maxLines = 1)
                    if (!shell) `in`.devh.mail.ui.design.DText(a.email, 12f, k.onSurfaceDim, Modifier.padding(top = 1.dp), family = f, maxLines = 1)
                    else if (a.displayName.isNotBlank()) `in`.devh.mail.ui.design.DText(a.displayName, 12f, k.onSurfaceDim, family = f, maxLines = 1)
                }
                if (cur && !shell) `in`.devh.mail.ui.design.DText("●", 12f, t.acc, family = f)
            }
        }
        Box(Modifier.padding(horizontal = if (shell) 0.dp else 22.dp, vertical = 8.dp).fillMaxWidth().height(1.dp).background(if (shell) t.line else k.onSurfaceDim.copy(alpha = .25f)))
        fun label(s: String) = if (shell) ":$s" else s.replaceFirstChar { it.uppercase() }
        @Composable fun action(text: String, danger: Boolean = false, onClick: () -> Unit) {
            val c = if (danger) red else k.onSurface
            Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = if (shell) 18.dp else 22.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                `in`.devh.mail.ui.design.DText(label(text), if (shell) 14f else 16f, c, Modifier.weight(1f), weight = if (shell) 700 else 600, family = f)
                if (!shell) `in`.devh.mail.ui.design.DText("→", 16f, if (danger) red else k.onSurfaceDim, family = f)
            }
        }
        action("profile", onClick = cb.onProfile)
        action("add account", onClick = cb.onAddAccount)
        if (accounts.size > 1) {
            Row(Modifier.fillMaxWidth().clickable { cb.onToggleUnified(!unified) }.padding(horizontal = if (shell) 18.dp else 22.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                `in`.devh.mail.ui.design.DText(if (shell) ":unified inbox" else "Unified inbox", if (shell) 14f else 16f, k.onSurface, Modifier.weight(1f), weight = if (shell) 700 else 600, family = f)
                if (shell) `in`.devh.mail.ui.design.DText(if (unified) "[x]" else "[ ]", 14f, if (unified) t.acc else k.onSurfaceDim, weight = 800, family = f)
                else Box(Modifier.size(width = 46.dp, height = 28.dp).clip(CircleShape).background(if (unified) t.acc else k.onSurfaceDim.copy(alpha = .3f)).padding(3.dp)) {
                    Box(Modifier.align(if (unified) Alignment.CenterEnd else Alignment.CenterStart).size(22.dp).clip(CircleShape).background(if (unified) t.accInk else k.onSurface))
                }
            }
        }
        action("chat", onClick = cb.onChat)
        action("meet", onClick = cb.onCalls)
        action("docs", onClick = cb.onDocs)
        action("calendar", onClick = cb.onCalendar)
        action("drive", onClick = cb.onDrive)
        action("forms", onClick = cb.onForms)
        action("settings", onClick = cb.onSettings)
        Box(Modifier.padding(horizontal = if (shell) 0.dp else 22.dp, vertical = 8.dp).fillMaxWidth().height(1.dp).background(if (shell) t.line else k.onSurfaceDim.copy(alpha = .25f)))
        action("sign out", danger = true, onClick = onSignOut)
    }
}
