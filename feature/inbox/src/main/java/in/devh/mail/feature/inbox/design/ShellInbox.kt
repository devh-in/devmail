package `in`.devh.mail.feature.inbox.design

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.devh.mail.model.InboxTab
import `in`.devh.mail.ui.design.*
import java.time.LocalDate

/** Shell: mail as a terminal session. Every list is a log, every action is a key. */
@Composable
internal fun ShellInbox(t: DesignTokens, model: DesignInboxModel, actions: DesignInboxActions) {
    val mono = JetBrainsMono
    var folders by remember { mutableStateOf(false) }
    var more by remember { mutableStateOf(false) }
    val bar = `in`.devh.mail.ui.theme.LocalThemeConfig.current.nav
    var unreadOnly by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(model.tab) { if (model.tab != InboxTab.INBOX) unreadOnly = false }
    val shown = remember(model.threads, unreadOnly) { if (unreadOnly) model.threads.filter { !it.isRead } else model.threads }
    val today = LocalDate.now()
    val listState = rememberLazyListState()
    LoadMoreEffect(listState, actions.onLoadMore)
    // A keyed list holds on to its first visible row, so mail added above it (new, or back after a search) stays off screen.
    // If the list was at the top, keep it at the top.
    val firstRow = shown.firstOrNull()?.let { it.accountId + it.threadId }
    remember(firstRow) { if (!listState.canScrollBackward) listState.requestScrollToItem(0) }
    val synced = model.lastSyncedMillis?.let { hhmm(it, model.use24HourTime) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            Column {
                val dir = when (model.tab) { InboxTab.INBOX, InboxTab.UNIFIED -> "inbox"; else -> model.tabTitle.lowercase() }
                DText("~/$dir", 22f, t.ink, weight = 800, family = mono)
                DText(
                    "${model.unreadCount} unread" + (if (model.isRefreshing) " · syncing..." else if (synced != null) " · synced $synced" else ""),
                    13f, t.dim, Modifier.padding(top = 4.dp), family = mono
                )
            }
            Box(
                Modifier.size(44.dp).border(1.dp, t.line).press(actions.onProfile, "Switch account"),
                contentAlignment = Alignment.Center
            ) {
                val avatar = `in`.devh.mail.ui.design.ProfileAvatar.remember()
                if (avatar != null) androidx.compose.foundation.Image(avatar, "Profile picture", Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                else DText(initials(model.accountEmail), 14f, t.ink, weight = 800, family = mono)
            }
        }
        Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val allOn = model.tab == InboxTab.INBOX && !unreadOnly && !model.attachmentsOnly
            ShellChip("all", allOn, t) { unreadOnly = false; if (model.attachmentsOnly) actions.onToggleAttachments(); actions.onTab(InboxTab.INBOX) }
            ShellChip("unread ${model.unreadCount}", unreadOnly && model.tab == InboxTab.INBOX, t) { if (model.tab != InboxTab.INBOX) actions.onTab(InboxTab.INBOX); unreadOnly = !unreadOnly }
            ShellChip("starred", model.tab == InboxTab.STARRED, t) { unreadOnly = false; actions.onTab(InboxTab.STARRED) }
            ShellChip("attach", model.attachmentsOnly, t) { actions.onToggleAttachments() }
        }
        ShellNotices(model, actions)
        RefreshBox(model, actions, Modifier.weight(1f)) {
            LazyColumn(Modifier.fillMaxSize(), state = listState) {
                model.meeting?.let { mt ->
                    item(key = "meeting") {
                        Row(Modifier.fillMaxWidth().bTop(1.dp, t.line).padding(horizontal = 20.dp, vertical = 9.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            DText(if (mt.live > 0) "▶" else "◷", 13.5f, t.acc, Modifier.width(14.dp), weight = 800, family = JetBrainsMono)
                            Column(Modifier.weight(1f)) {
                                DText("meet  ${mt.title.lowercase()}", 13.5f, t.ink, weight = 800, family = JetBrainsMono, maxLines = 1)
                                DText(meetingWhen(mt, model.use24HourTime), 13.5f, t.dim, family = JetBrainsMono, maxLines = 1)
                            }
                            DText("join", 13.5f, t.acc, Modifier.press({ actions.onJoinMeeting(mt.code) }).padding(8.dp), weight = 700, family = JetBrainsMono)
                        }
                    }
                }
                itemsIndexed(shown, key = { _, th -> th.accountId + th.threadId }) { i, m ->
                    val group = dayGroup(threadDate(m), today)
                    if (group.isNotEmpty() && (i == 0 || dayGroup(threadDate(shown[i - 1]), today) != group)) {
                        Box(Modifier.fillMaxWidth().bTop(1.dp, t.line).padding(horizontal = 20.dp, vertical = 8.dp)) {
                            DText("── $group " + "─".repeat((26 - group.length).coerceAtLeast(4)), 12.5f, t.dim, family = mono, maxLines = 1)
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().bTop(1.dp, t.line)
                            .press(
                                { if (model.selecting) actions.onToggleSelect(m) else actions.onOpen(m) },
                                onLong = { if (model.selecting) actions.onToggleSelect(m) else actions.onStartSelect(m) },
                            )
                            .padding(horizontal = 20.dp, vertical = 9.dp)
                    ) {
                        Box(Modifier.width(if (model.selecting) 34.dp else 20.dp)) {
                            if (model.selecting) DText(if (m.threadId in model.selected) "[x]" else "[ ]", 13.5f, t.ink, weight = 800, family = mono, lh = 1.45f)
                            else if (!m.isRead) DText("*", 13.5f, t.acc, weight = 800, family = mono, lh = 1.45f)
                        }
                        Column(Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                DText(dayLabel(m.date, model.use24HourTime).lowercase(), 13.5f, t.dim, family = mono, lh = 1.45f)
                                DText(senderName(m.from).lowercase(), 13.5f, t.dim, Modifier.weight(1f), family = mono, lh = 1.45f, maxLines = 1)
                                if (m.messageCount > 1) DText("+${m.messageCount - 1}", 13.5f, t.acc, family = mono, lh = 1.45f)
                            }
                            DText(m.subject, 13.5f, t.ink, weight = if (m.isRead) 400 else 800, family = mono, lh = 1.45f, maxLines = 1)
                            DText(m.snippet.replace('\n', ' '), 13.5f, t.dim, family = mono, lh = 1.45f, maxLines = 1)
                        }
                    }
                }
                item { EmptyOrError(t, model.copy(threads = shown), mono, onSearchAll = actions.onSearchAll) }
            }
        }
        Column(Modifier.fillMaxWidth().bTop(1.dp, t.ink).navigationBarsPadding().imePadding().padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)) {
            val focus = androidx.compose.ui.platform.LocalFocusManager.current
            if (model.selecting) ShellSelection(model, actions, shown) else Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DText("›", 15f, t.acc, weight = 800, family = mono)
                Box(Modifier.weight(1f)) {
                    if (model.query.isEmpty()) DText("search or :command", 15f, t.ink.copy(alpha = 0.55f), family = mono, maxLines = 1)
                    BasicTextField(
                        value = model.query, onValueChange = actions.onQuery, singleLine = true,
                        textStyle = TextStyle(color = t.ink, fontFamily = mono, fontSize = 15.sp),
                        cursorBrush = SolidColor(t.acc),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
                        keyboardActions = KeyboardActions(onSearch = {
                            val q = model.query.trim()
                            val find = Regex("""^:(find|search)\b\s*(.*)$""", RegexOption.IGNORE_CASE).find(q)
                            if (find != null) {
                                actions.onSearchAll(find.groupValues[2])
                                actions.onQuery("")
                            } else if (q.startsWith(":")) {
                                when (q.drop(1).lowercase()) {
                                    "c", "compose", "w" -> actions.onCompose()
                                    "m", "meet" -> actions.onMeet()
                                    "t", "chat", "talk" -> actions.onChat()
                                    "d", "docs" -> actions.onDocs()
                                    "k", "cal", "calendar" -> actions.onCalendar()
                                    "v", "drive" -> actions.onDrive()
                                    "o", "forms" -> actions.onForms()
                                    "f", "folders" -> folders = true
                                    "more", "apps" -> more = true
                                    "s", "settings", "set" -> actions.onSettings()
                                    "r", "refresh", "sync" -> actions.onRefresh()
                                    "u", "unread" -> unreadOnly = true
                                    "a", "all" -> unreadOnly = false
                                    "sch", "scheduled" -> actions.onScheduled()
                                    "read", "readall" -> actions.onMarkAllRead()
                                }
                                actions.onQuery("")
                            } else if (q.isNotEmpty()) actions.onServerSearch(q)
                            focus.clearFocus()
                        }),
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Search or command" }
                    )
                }
                ShellKey(":c", Modifier.width(44.dp).semantics { contentDescription = "Compose" }, t, onClick = actions.onCompose)
                Box {
                    ShellKey(":f", Modifier.width(44.dp).semantics { contentDescription = "Folders" }, t) { folders = true }
                    FolderMenu(folders, { folders = false }, model, actions, buildList {
                        add((if (model.scheduledCount > 0) "scheduled (${model.scheduledCount})" else "scheduled") to actions.onScheduled)
                        if (model.unreadCount > 0 && (model.tab == InboxTab.INBOX || model.tab == InboxTab.UNIFIED)) add("mark all read" to actions.onMarkAllRead)
                        if (model.tab == InboxTab.SPAM && model.threads.isNotEmpty()) add("move spam to trash" to actions.onSpamToTrash)
                        add("settings" to actions.onSettings)
                    })
                }
            }
        }
    }
    if (more) ShellMoreSheet(t, shellApps { key ->
        when (key) {
            "chat" -> actions.onChat()
            "meet" -> actions.onMeet()
            "calendar" -> actions.onCalendar()
            "drive" -> actions.onDrive()
            "forms" -> actions.onForms()
            "docs" -> actions.onDocs()
        }
    }, bar, actions.onNavChange, onDismiss = { more = false })
}

/** What the reader should not miss above the list: no network, unsent mail, a download in progress. */
@Composable
private fun ShellNotices(model: DesignInboxModel, actions: DesignInboxActions) {
    val k = rememberDK() ?: return
    @Composable
    fun notice(text: String, trailing: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {}) {
        Row(Modifier.fillMaxWidth().bTop(1.dp, k.t.line).padding(start = 20.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            DText(text, 12.5f, k.fg, Modifier.weight(1f).padding(vertical = 8.dp), weight = 700, family = k.family, lh = 1.4f)
            trailing()
        }
    }
    if (model.outboxCount > 0) notice("! ${model.outboxCount} message${if (model.outboxCount == 1) "" else "s"} not sent yet") {
        ShellAction(k, if (model.outboxBusy) "sending…" else "retry", actions.onRetryOutbox, strong = true, enabled = !model.outboxBusy)
        ShellAction(k, "discard", actions.onDiscardOutbox)
    }
    if (model.offline) notice("! offline. showing mail saved on this phone")
    if (model.downloadError != null) notice("! ${model.downloadError}")
    else model.downloading?.let { d ->
        notice("> downloading ${d.folder?.lowercase() ?: "mail"} ${d.completed}/${d.total}") { ShellAction(k, "cancel", actions.onCancelDownload) }
    }
}

/** The command line's place while mails are being picked. */
@Composable
private fun ShellSelection(model: DesignInboxModel, actions: DesignInboxActions, shown: List<`in`.devh.mail.data.model.EmailThread>) {
    val k = rememberDK() ?: return
    androidx.activity.compose.BackHandler(onBack = actions.onEndSelect)
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DText("${model.selected.size} selected", 13.5f, k.fg, Modifier.weight(1f), weight = 800, family = k.family)
            ShellAction(k, "all", { actions.onSelectAll(shown) })
            // snooze, delete forever and the rest of the single-mail menu
            shown.singleOrNull { it.threadId in model.selected }?.let { one ->
                if (model.selected.size == 1) ShellAction(k, "more", { actions.onEndSelect(); actions.onLongPress(one) })
            }
            ShellAction(k, "done", actions.onEndSelect, strong = true)
        }
        val any = model.selected.isNotEmpty()
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            buildList {
                when (model.tab) {
                    InboxTab.TRASH -> add("restore")
                    InboxTab.ARCHIVED -> add("unarchive")
                    InboxTab.SPAM -> add("notspam")
                    else -> add("archive")
                }
                add("delete"); add("read"); add("unread"); add("star")
            }.forEach { what -> ShellAction(k, if (what == "notspam") "not spam" else what, { actions.onBulk(what) }, strong = true, enabled = any) }
        }
    }
}

@Composable
private fun ShellChip(label: String, on: Boolean, t: DesignTokens, onClick: () -> Unit) {
    Box(
        Modifier.height(40.dp).then(if (on) Modifier.background(t.ink) else Modifier.border(1.dp, t.line)).press(onClick).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) { DText(label, 13f, if (on) t.bg else t.ink, family = JetBrainsMono) }
}

@Composable
internal fun ShellKey(label: String, modifier: Modifier, t: DesignTokens, selected: Boolean = false, onClick: () -> Unit) {
    Box(modifier.height(36.dp).then(if (selected) Modifier.background(t.ink) else Modifier.border(1.dp, t.line)).press(onClick), contentAlignment = Alignment.Center) {
        DText(label, 12.5f, if (selected) t.bg else t.ink, family = JetBrainsMono)
    }
}
