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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Description
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import `in`.devh.mail.ui.design.expressiveClick
import androidx.compose.ui.Modifier
import com.kyant.backdrop.backdrops.layerBackdrop
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.devh.mail.model.InboxTab

/** Top-level destinations. The bar holds the user's pick ([ThemeConfig.nav]); the rest are one tap away under More. */
enum class MainTab(val key: String, val label: String, val on: ImageVector, val off: ImageVector) {
    MAIL("mail", "Mail", Icons.Rounded.Mail, Icons.Outlined.Mail),
    CHAT("chat", "Chat", Icons.AutoMirrored.Rounded.Chat, Icons.AutoMirrored.Outlined.Chat),
    MEET("meet", "Meet", Icons.Rounded.Videocam, Icons.Outlined.Videocam),
    CALENDAR("calendar", "Calendar", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth),
    DRIVE("drive", "Drive", Icons.Rounded.Folder, Icons.Outlined.Folder),
    FORMS("forms", "Forms", Icons.Rounded.Assignment, Icons.Outlined.Assignment),
    DOCS("docs", "Docs", Icons.Rounded.Description, Icons.Outlined.Description);

    companion object {
        fun of(key: String) = entries.firstOrNull { it.key == key }
    }
}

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
    onNavChange: (List<String>) -> Unit,
    drawer: @Composable () -> Unit,
    content: @Composable (MainTab) -> Unit,
) {
    val config = `in`.devh.mail.ui.theme.LocalThemeConfig.current
    val glass = config.glass
    val bar = remember(config.nav) { config.nav.mapNotNull { MainTab.of(it) }.ifEmpty { listOf(MainTab.MAIL) } }
    var moreOpen by remember { mutableStateOf(false) }
    var editOpen by remember { mutableStateOf(false) }
    fun badge(t: MainTab) = when (t) { MainTab.MAIL -> mailUnread; MainTab.CHAT -> chatUnread; else -> 0 }
    val items = bar.map { `in`.devh.mail.ui.design.NavSpec(it.label, it.on, it.off, badge(it)) } +
        `in`.devh.mail.ui.design.NavSpec("More", Icons.Rounded.MoreHoriz, Icons.Rounded.MoreHoriz, action = { moreOpen = true })
    val selected = bar.indexOf(tab)
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val pick: (Int) -> Unit = { i ->
        if (i == bar.size) moreOpen = true
        else {
            if (bar[i] != tab) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.SegmentTick)
            onTab(bar[i])
        }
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
                    val barModifier = Modifier.navigationBarsPadding().padding(bottom = `in`.devh.mail.ui.design.GlassBarGap)
                    if (config.glassStyle == "nova") `in`.devh.mail.ui.design.NovaGlassBar(
                        items = items, selected = selected, onSelect = pick, backdrop = backdrop, modifier = barModifier,
                    ) else `in`.devh.mail.ui.design.GlassNavBar(
                        items = items, selected = selected, onSelect = pick, backdrop = backdrop, modifier = barModifier,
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
                        items.forEachIndexed { i, it -> Item(i == selected, { pick(i) }, it) }
                    }
                }
            }
        }
    }
    if (moreOpen) AppsSheet(
        current = tab, bar = bar,
        onPick = { moreOpen = false; onTab(it) },
        onEdit = { moreOpen = false; editOpen = true },
        onDismiss = { moreOpen = false },
    )
    if (editOpen) BarEditorSheet(bar, onSave = { onNavChange(it); editOpen = false }, onDismiss = { editOpen = false })
}

/** Every destination, as a grid of expressive tiles; the ones not on the bar are only reachable here. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun AppsSheet(current: MainTab, bar: List<MainTab>, onPick: (MainTab) -> Unit, onEdit: () -> Unit, onDismiss: () -> Unit) {
    val c = MaterialTheme.colorScheme
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.surfaceContainerLow) {
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Apps", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            `in`.devh.mail.ui.design.DevmailTextButton(onClick = onEdit, shapes = androidx.compose.material3.ButtonDefaults.shapes()) {
                Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Edit bar")
            }
        }
        val rows = MainTab.entries.filter { it !in bar }.chunked(4)
        Column(Modifier.padding(horizontal = 12.dp).padding(bottom = 24.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { t ->
                        val on = t == current
                        Column(
                            Modifier.weight(1f).expressiveClick(RoundedCornerShape(24.dp)) { onPick(t) }
                                .background(if (on) c.secondaryContainer else c.surfaceContainerHigh).padding(vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(Modifier.size(48.dp).clip(`in`.devh.mail.ui.design.DevhShapes.avatar).background(if (on) c.primary else c.primaryContainer), contentAlignment = Alignment.Center) {
                                Icon(t.on, null, tint = if (on) c.onPrimary else c.onPrimaryContainer)
                            }
                            Text(t.label, style = MaterialTheme.typography.labelLarge, color = if (on) c.onSecondaryContainer else c.onSurface, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** Pick and order the bar: Mail stays first; up to five. Saved to the devh profile with the theme. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun BarEditorSheet(bar: List<MainTab>, onSave: (List<String>) -> Unit, onDismiss: () -> Unit) {
    val c = MaterialTheme.colorScheme
    var order by remember { mutableStateOf(bar + MainTab.entries.filter { it !in bar }) }
    var chosen by remember { mutableStateOf(bar.toSet()) }
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss, containerColor = c.surfaceContainerLow,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Text("Bottom bar", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 24.dp, bottom = 2.dp))
        Text("Mail is always first. Up to five, then More. Synced to your devh profile.", style = MaterialTheme.typography.bodyMedium,
            color = c.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 12.dp))
        Column(Modifier.padding(horizontal = 16.dp)) {
            order.forEachIndexed { i, t ->
                val on = t in chosen
                val locked = t == MainTab.MAIL
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 1.dp)
                        .clip(`in`.devh.mail.ui.design.groupShape(i, order.size))
                        .background(c.surfaceContainer)
                        .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.material3.Checkbox(
                        checked = on, enabled = !locked && (on || chosen.size < 5),
                        onCheckedChange = { chosen = if (it) chosen + t else chosen - t },
                    )
                    Icon(t.on, null, tint = if (on) c.primary else c.onSurfaceVariant, modifier = Modifier.padding(horizontal = 8.dp))
                    Text(t.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    androidx.compose.material3.IconButton(
                        onClick = { order = order.toMutableList().also { l -> java.util.Collections.swap(l, i, i - 1) } },
                        enabled = !locked && i > 1, shapes = androidx.compose.material3.IconButtonDefaults.shapes(),
                    ) { Icon(Icons.Rounded.KeyboardArrowUp, "Move ${t.label} up") }
                    androidx.compose.material3.IconButton(
                        onClick = { order = order.toMutableList().also { l -> java.util.Collections.swap(l, i, i + 1) } },
                        enabled = !locked && i < order.lastIndex, shapes = androidx.compose.material3.IconButtonDefaults.shapes(),
                    ) { Icon(Icons.Rounded.KeyboardArrowDown, "Move ${t.label} down") }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp).navigationBarsPadding(), horizontalArrangement = Arrangement.End) {
            `in`.devh.mail.ui.design.DevmailTextButton(onClick = onDismiss, shapes = androidx.compose.material3.ButtonDefaults.shapes()) { Text("Cancel") }
            Spacer(Modifier.width(8.dp))
            androidx.compose.material3.Button(
                onClick = { onSave(order.filter { it in chosen }.map { it.key }) },
                shapes = androidx.compose.material3.ButtonDefaults.shapes(),
            ) { Text("Save") }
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
    if (spec.action != null) {
        NavigationBarItem(selected = false, onClick = onClick, label = { Text(spec.label) }, icon = { Icon(spec.icon, contentDescription = "More apps") })
        return
    }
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
    val onSearchAll: () -> Unit = {},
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
    Entry(Icons.Rounded.Search, "Search everything", false, 0, actions.onSearchAll)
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
