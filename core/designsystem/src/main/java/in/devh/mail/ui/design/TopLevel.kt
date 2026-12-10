package `in`.devh.mail.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import `in`.devh.mail.ui.components.AvatarCircle

/**
 * What a top-level destination (Mail, Chat, Meet) needs from the main scaffold around it:
 * the menu button opens the drawer, the avatar opens the account card, and [setBarsHidden]
 * hides the bottom bar while a conversation, room or lobby fills the screen.
 */
@Stable
class TopLevelChrome(
    val onMenu: () -> Unit,
    val onAvatar: () -> Unit,
    val name: String?,
    val email: String?,
    val photoUrl: String?,
    val setBarsHidden: (Boolean) -> Unit,
)

/**
 * How much of the bottom edge a floating bar covers (the liquid-glass pill draws over the page,
 * so lists and FABs pad by this). Zero when the bar sits below the content.
 */
val LocalBarInset = androidx.compose.runtime.compositionLocalOf { 0.dp }

/** Set by the main scaffold (Material only). Null when a screen was pushed on its own, with a back arrow. */
val LocalTopLevel = staticCompositionLocalOf<TopLevelChrome?> { null }

/** The signed-in account's avatar, initial on the matching on-container colour. */
@Composable
fun TopAvatar(chrome: TopLevelChrome, size: Int = 32) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).clickable(onClickLabel = "Accounts", onClick = chrome.onAvatar),
        contentAlignment = Alignment.Center,
    ) {
        AvatarCircle(
            photoUrl = chrome.photoUrl,
            displayName = chrome.name?.ifBlank { null } ?: chrome.email ?: "?",
            size = size.dp,
            textStyle = MaterialTheme.typography.titleSmall,
        )
    }
}

/**
 * The search field on top of Mail and Chat: a full-width pill with the menu (or back) button on
 * the left and the account avatar on the right, on surfaceContainerHigh.
 */
@Composable
fun TopSearchBar(
    placeholder: String,
    query: String,
    onQuery: (String) -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onSearch: (String) -> Unit = {},
    onFocus: (Boolean) -> Unit = {},
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val chrome = LocalTopLevel.current
    val c = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)
            .height(56.dp).clip(RoundedCornerShape(28.dp)).background(c.surfaceContainerHigh).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            onBack != null -> IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = c.onSurfaceVariant) }
            chrome != null -> IconButton(chrome.onMenu) { Icon(Icons.Rounded.Menu, "Open menu", tint = c.onSurfaceVariant) }
            else -> Spacer(Modifier.width(16.dp))
        }
        Box(Modifier.weight(1f).padding(horizontal = 4.dp), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant, maxLines = 1)
            BasicTextField(
                query, onQuery,
                Modifier.fillMaxWidth().onFocusChanged { onFocus(it.isFocused) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.onSurface),
                cursorBrush = SolidColor(c.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch(query) }),
            )
        }
        if (query.isNotEmpty()) IconButton({ onQuery("") }) { Icon(Icons.Rounded.Close, "Clear search", tint = c.onSurfaceVariant) }
        trailing()
        if (chrome != null) TopAvatar(chrome)
    }
}

/** A titled top bar for top-level pages without search (Meet): menu, title, avatar. */
@Composable
fun TopLevelHeader(title: String, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    val chrome = LocalTopLevel.current
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp).height(56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            onBack != null -> IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = c.onSurface) }
            chrome != null -> IconButton(chrome.onMenu) { Icon(Icons.Rounded.Menu, "Open menu", tint = c.onSurface) }
        }
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium, color = c.onSurface,
            modifier = Modifier.weight(1f).padding(start = 8.dp))
        actions()
        if (chrome != null) TopAvatar(chrome)
    }
}
