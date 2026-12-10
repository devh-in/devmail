@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package `in`.devh.mail.feature.inbox.components

import `in`.devh.mail.feature.inbox.*

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import `in`.devh.mail.ui.theme.cornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import `in`.devh.mail.ui.theme.DevmailTheme
import `in`.devh.mail.core.data.auth.UserProfile
import `in`.devh.mail.core.data.settings.SwipeAction

data class SearchBarActions(
    val onMarkAllRead: () -> Unit,
    val onScheduledClick: () -> Unit = {},
    val scheduledCount: Int = 0,
    val onUndo: () -> Unit,
    val onOpenProfile: () -> Unit,
    val onOpenDrawer: () -> Unit = {},
    val showMarkAllRead: Boolean = true
)

data class BulkSelectionState(
    val isBulkMode: Boolean = false,
    val selectedCount: Int = 0,
    val totalCount: Int = 0,
    val onSelectAll: () -> Unit = {},
    val onDeselectAll: () -> Unit = {},
    val onDone: () -> Unit = {}
)

data class SearchDisplayState(
    val isRefreshing: Boolean = false,
    val unifiedInboxEnabled: Boolean = false,
    val accounts: List<UserProfile> = emptyList(),
    val userProfile: UserProfile? = null,
    val placeholder: String? = null,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun InboxSearchBar(
    userProfile: UserProfile?,
    accounts: List<UserProfile>,
    query: String,
    onQueryChange: (String) -> Unit,
    onServerSearch: (String) -> Unit,
    actions: SearchBarActions,
    isRefreshing: Boolean,
    bulkSelection: BulkSelectionState = BulkSelectionState(),
    unifiedInboxEnabled: Boolean = false,
    onFocusChange: ((Boolean) -> Unit)? = null,
    placeholder: String? = null,
    title: String = "Inbox",
    subtitle: String = "",
) {
    val display = SearchDisplayState(isRefreshing, unifiedInboxEnabled, accounts, userProfile, placeholder)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        AnimatedContent(
            targetState = bulkSelection.isBulkMode,
            transitionSpec = { (fadeIn(tween(180)) + slideInVertically { -it / 3 }) togetherWith fadeOut(tween(120)) },
            label = "headerMode"
        ) { bulk ->
            if (bulk) BulkSelectionHeader(bulkSelection) else TitleRow(title, subtitle, actions, display)
        }
        if (!bulkSelection.isBulkMode) {
            SearchPill(query, onQueryChange, onServerSearch, display, onFocusChange)
        }
    }
}

/** Large editorial title with the account line under it, and the profile avatar on the right. */
@Composable
private fun TitleRow(title: String, subtitle: String, actions: SearchBarActions, display: SearchDisplayState) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            AnimatedContent(
                targetState = title,
                transitionSpec = { (fadeIn(tween(220)) + slideInVertically { it / 4 }) togetherWith (fadeOut(tween(120))) },
                label = "titleSwap"
            ) { t ->
                `in`.devh.mail.ui.components.OverprintText(t, style = MaterialTheme.typography.displaySmall)
            }
            if (subtitle.isNotBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = DevmailTheme.extendedColors.onSurfaceMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (actions.scheduledCount > 0) {
            BadgedBox(badge = {
                Badge(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError) {
                    Text(if (actions.scheduledCount > 99) "99+" else actions.scheduledCount.toString(), style = MaterialTheme.typography.labelSmall)
                }
            }) {
                IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = actions.onScheduledClick) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = "Scheduled", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (display.unifiedInboxEnabled && display.accounts.size > 1) {
            StackedAccountAvatars(accounts = display.accounts, onClick = actions.onOpenProfile)
        } else {
            AvatarButton(userProfile = display.userProfile, onClick = actions.onOpenProfile)
        }
    }
}

/** Contextual header while selecting threads: ink panel with the count and quick select toggles. */
@Composable
private fun BulkSelectionHeader(bulk: BulkSelectionState) {
    val ext = DevmailTheme.extendedColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(ext.ink)
            .padding(start = 20.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AnimatedContent(
            targetState = bulk.selectedCount,
            label = "selectedCount",
            modifier = Modifier.weight(1f),
            transitionSpec = { (fadeIn(tween(160)) + scaleIn(tween(160), initialScale = 0.9f)) togetherWith fadeOut(tween(100)) }
        ) { count ->
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$count", style = MaterialTheme.typography.headlineMedium, color = ext.onInk)
                Spacer(Modifier.width(8.dp))
                Text("selected", style = MaterialTheme.typography.titleMedium, color = ext.onInk.copy(alpha = 0.8f), modifier = Modifier.padding(bottom = 4.dp))
            }
        }
        `in`.devh.mail.ui.design.DevmailTextButton(
            shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = if (bulk.selectedCount < bulk.totalCount) bulk.onSelectAll else bulk.onDeselectAll,
            colors = ButtonDefaults.textButtonColors(contentColor = ext.onInk)
        ) { Text(if (bulk.selectedCount < bulk.totalCount) "Select all" else "Clear") }
        IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = bulk.onDone) { Icon(Icons.Rounded.Close, contentDescription = "Done", tint = ext.onInk) }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SearchPill(
    query: String,
    onQueryChange: (String) -> Unit,
    onServerSearch: (String) -> Unit,
    display: SearchDisplayState,
    onFocusChange: ((Boolean) -> Unit)?,
) {
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(
        if (focused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        tween(200), label = "searchBorder"
    )
    val hint = when {
        display.isRefreshing -> "Syncing\u2026"
        display.placeholder != null -> display.placeholder
        display.unifiedInboxEnabled -> "Search all accounts"
        else -> "Search mail"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(if (focused) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(26.dp))
            .padding(start = 18.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(hint, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f), maxLines = 1)
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onServerSearch(query) }),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Search mail" }
                    .onFocusChanged { focused = it.isFocused; onFocusChange?.invoke(it.isFocused) }
            )
        }
        if (display.isRefreshing) {
            LoadingIndicator(modifier = Modifier.size(32.dp), color = MaterialTheme.colorScheme.primary)
        }
        AnimatedVisibility(visible = query.isNotEmpty(), enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
            IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { onQueryChange(""); focusManager.clearFocus() }, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun StackedAccountAvatars(
    accounts: List<UserProfile>,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val maxVisible = 3
    val visible = accounts.take(maxVisible)
    val overflow = accounts.size - maxVisible

    Box(
        modifier = modifier
            .size(30.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        visible.forEachIndexed { index, account ->
            val offsetX = index * 10
            val size = 22
            Box(
                modifier = Modifier
                    .offset(x = offsetX.dp)
                    .size(size.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
            ) {
                if (!account.photoUrl.isNullOrEmpty()) {
                    AsyncImage(
                        model = account.photoUrl,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize().clip(CircleShape)
                    )
                } else {
                    val initial = account.displayName.firstOrNull()?.uppercase() ?: "?"
                    Box(
                        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.onSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            initial,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.background,
                            fontSize = MaterialTheme.typography.labelSmall.fontSize * 0.7f
                        )
                    }
                }
            }
        }
        if (overflow > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = (-2).dp, y = 2.dp)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurface),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "+$overflow",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = MaterialTheme.typography.labelSmall.fontSize * 0.6f,
                    color = MaterialTheme.colorScheme.background
                )
            }
        }
    }
}

@Composable
private fun AvatarButton(
    userProfile: UserProfile?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val ext = DevmailTheme.extendedColors
    IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = onClick, modifier = modifier.size(52.dp).semantics { contentDescription = "Profile and accounts" }) {
        if (!userProfile?.photoUrl.isNullOrEmpty()) {
            AsyncImage(model = userProfile?.photoUrl, contentDescription = "Profile",
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)))
        } else {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(ext.ink),
                contentAlignment = Alignment.Center) {
                Text(userProfile?.displayName?.firstOrNull()?.uppercase() ?: "?",
                    style = MaterialTheme.typography.titleMedium,
                    color = ext.onInk)
            }
        }
    }
}
