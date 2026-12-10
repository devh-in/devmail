package `in`.devh.mail.feature.inbox.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DrawerState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.kyant.backdrop.backdrops.layerBackdrop
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.devh.mail.model.InboxTab

/** The three top-level destinations on the bottom bar. */
enum class MainTab { MAIL, CHAT, MEET }

/**
 * Material main frame: a modal drawer (folders and apps) around the current destination, with one
 * persistent navigation bar for Mail, Chat and Meet. [barsHidden] drops the bar while a conversation
 * or a meeting lobby fills the screen.
 */
@Composable
internal fun MainFrame(
    tab: MainTab,
    onTab: (MainTab) -> Unit,
    drawerState: DrawerState,
    barsHidden: Boolean,
    mailUnread: Int,
    chatUnread: Int,
    drawer: @Composable () -> Unit,
    content: @Composable (MainTab) -> Unit,
) {
    val glass = `in`.devh.mail.ui.theme.LocalThemeConfig.current.glass
    val items = listOf(
        `in`.devh.mail.ui.design.NavSpec("Mail", Icons.Rounded.Mail, Icons.Outlined.Mail, mailUnread),
        `in`.devh.mail.ui.design.NavSpec("Chat", Icons.AutoMirrored.Rounded.Chat, Icons.AutoMirrored.Outlined.Chat, chatUnread),
        `in`.devh.mail.ui.design.NavSpec("Meet", Icons.Rounded.Videocam, Icons.Outlined.Videocam, 0),
    )
    val tabs = MainTab.entries
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val pick: (Int) -> Unit = { i ->
        if (tabs[i] != tab) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.SegmentTick)
        onTab(tabs[i])
    }
    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen || tab == MainTab.MAIL,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(horizontal = 12.dp)) { drawer() }
            }
        },
    ) {
        val pages: @Composable () -> Unit = { TabPages(tab, content) }
        if (glass) {
            // The page runs under the floating pill, which refracts it; lists and FABs pad by LocalBarInset.
            val backdrop = com.kyant.backdrop.backdrops.rememberLayerBackdrop()
            val navInset = androidx.compose.foundation.layout.WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val inset = if (barsHidden) 0.dp else `in`.devh.mail.ui.design.GlassBarHeight + `in`.devh.mail.ui.design.GlassBarGap * 2 + navInset
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                    androidx.compose.runtime.CompositionLocalProvider(`in`.devh.mail.ui.design.LocalBarInset provides inset) { pages() }
                }
                AnimatedVisibility(
                    !barsHidden,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    enter = slideInVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) { it * 2 } + fadeIn(),
                    exit = slideOutVertically(MaterialTheme.motionScheme.fastSpatialSpec()) { it * 2 } + fadeOut(),
                ) {
                    `in`.devh.mail.ui.design.GlassNavBar(
                        items = items, selected = tab.ordinal, onSelect = pick, backdrop = backdrop,
                        modifier = Modifier.navigationBarsPadding().padding(bottom = `in`.devh.mail.ui.design.GlassBarGap),
                    )
                }
            }
        } else {
            Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                Box(Modifier.weight(1f)) { pages() }
                AnimatedVisibility(
                    !barsHidden,
                    enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()),
                    exit = shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()),
                ) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                        items.forEachIndexed { i, it -> Item(i == tab.ordinal, { pick(i) }, it) }
                    }
                }
            }
        }
    }
}

/** Switching tabs: the new page fades through from a slightly smaller scale, on the expressive springs. */
@Composable
private fun TabPages(tab: MainTab, content: @Composable (MainTab) -> Unit) {
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val fast = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    androidx.compose.animation.AnimatedContent(
        targetState = tab,
        transitionSpec = {
            (fadeIn(effects) + scaleIn(spatial, initialScale = 0.96f)) togetherWith fadeOut(fast)
        },
        label = "main-tab",
    ) { t -> content(t) }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Item(selected: Boolean, onClick: () -> Unit, spec: `in`.devh.mail.ui.design.NavSpec) {
    // The selected icon pops: squashed, then overshoots back on the expressive spring.
    val bounce = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(1f) }
    androidx.compose.runtime.LaunchedEffect(selected) {
        if (selected) { bounce.snapTo(0.7f); bounce.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.38f, stiffness = androidx.compose.animation.core.Spring.StiffnessMedium)) }
    }
    NavigationBarItem(
        selected = selected, onClick = onClick,
        label = { Text(spec.label, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium) },
        icon = {
            BadgedBox(badge = {
                if (spec.badge > 0) Badge(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError) {
                    Text(if (spec.badge > 99) "99+" else "${spec.badge}")
                }
            }) {
                Icon(
                    if (selected) spec.selectedIcon else spec.icon,
                    contentDescription = if (spec.badge > 0) "${spec.label}, ${spec.badge} unread" else spec.label,
                    modifier = Modifier.graphicsLayer { scaleX = bounce.value; scaleY = bounce.value },
                )
            }
        },
    )
}

/** What the drawer can do, wired by the inbox. */
internal class DrawerActions(
    val onFolder: (InboxTab) -> Unit,
    val onScheduled: () -> Unit,
    val onCalendar: () -> Unit,
    val onDrive: () -> Unit,
    val onForms: () -> Unit,
    val onDocs: () -> Unit,
    val onSettings: () -> Unit,
    val onAppearance: () -> Unit,
)

@Composable
internal fun MailDrawer(
    current: InboxTab?,
    unifiedInboxEnabled: Boolean,
    unread: Int,
    scheduledCount: Int,
    account: String?,
    actions: DrawerActions,
) {
    Text("devmail", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 2.dp))
    account?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 16.dp, bottom = 12.dp)) }
    val folders = buildList {
        if (unifiedInboxEnabled) add(InboxTab.UNIFIED)
        add(InboxTab.INBOX); add(InboxTab.STARRED); add(InboxTab.SNOOZED); add(InboxTab.SENT); add(InboxTab.DRAFTS)
    }
    folders.forEach { t -> Folder(t, current == t, if (t == InboxTab.INBOX || t == InboxTab.UNIFIED) unread else 0, unifiedInboxEnabled) { actions.onFolder(t) } }
    Entry(Icons.Rounded.ScheduleSend, "Scheduled", false, scheduledCount, actions.onScheduled)
    listOf(InboxTab.ARCHIVED, InboxTab.SPAM, InboxTab.TRASH).forEach { t -> Folder(t, current == t, 0, unifiedInboxEnabled) { actions.onFolder(t) } }
    HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
    Text("Apps", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp))
    Entry(Icons.Rounded.CalendarMonth, "Calendar", false, 0, actions.onCalendar)
    Entry(Icons.Rounded.Folder, "Drive", false, 0, actions.onDrive)
    Entry(Icons.Rounded.Assignment, "Forms", false, 0, actions.onForms)
    Entry(Icons.Rounded.Description, "Docs", false, 0, actions.onDocs)
    HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
    Entry(Icons.Rounded.Palette, "Appearance", false, 0, actions.onAppearance)
    Entry(Icons.Rounded.Settings, "Settings", false, 0, actions.onSettings)
}

@Composable
private fun Folder(t: InboxTab, selected: Boolean, count: Int, unified: Boolean, onClick: () -> Unit) {
    val (icon, label) = when (t) {
        InboxTab.UNIFIED -> Icons.Rounded.AllInbox to "All inboxes"
        InboxTab.INBOX -> Icons.Rounded.Inbox to "Inbox"
        InboxTab.STARRED -> Icons.Rounded.Star to "Starred"
        InboxTab.SNOOZED -> Icons.Rounded.Schedule to "Snoozed"
        InboxTab.SENT -> Icons.AutoMirrored.Rounded.Send to "Sent"
        InboxTab.DRAFTS -> Icons.Rounded.Drafts to "Drafts"
        InboxTab.ARCHIVED -> Icons.Rounded.Archive to "Archive"
        InboxTab.SPAM -> Icons.Rounded.Report to "Spam"
        InboxTab.TRASH -> Icons.Rounded.Delete to "Trash"
    }
    Entry(icon, label, selected, count, onClick)
}

@Composable
private fun Entry(icon: ImageVector, label: String, selected: Boolean, count: Int, onClick: () -> Unit) {
    NavigationDrawerItem(
        label = { Text(label) },
        icon = { Icon(icon, null) },
        badge = { if (count > 0) Text("$count", style = MaterialTheme.typography.labelLarge) },
        selected = selected,
        onClick = onClick,
        colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    )
}
