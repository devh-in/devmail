package `in`.devh.mail.feature.inbox.design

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
    val barApps = remember(bar, actions) { val all = shellApps(actions); bar.mapNotNull { k -> all.firstOrNull { it.key == k } } }
    var unreadOnly by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(model.tab) { if (model.tab != InboxTab.INBOX) unreadOnly = false }
    val shown = remember(model.threads, unreadOnly) { if (unreadOnly) model.threads.filter { !it.isRead } else model.threads }
    val today = LocalDate.now()
    val listState = rememberLazyListState()
    LoadMoreEffect(listState, actions.onLoadMore)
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
                    val isToday = threadDate(m) == today
                    val prevToday = i == 0 || threadDate(shown[i - 1]) == today
                    if (!isToday && prevToday) {
                        Box(Modifier.fillMaxWidth().bTop(1.dp, t.line).padding(horizontal = 20.dp, vertical = 8.dp)) {
                            DText(if (threadDate(m) == today.minusDays(1)) "── yesterday ─────────────────" else "── earlier ───────────────────", 12.5f, t.dim, family = mono)
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().bTop(1.dp, t.line)
                            .press({ actions.onOpen(m) }, onLong = { actions.onLongPress(m) })
                            .padding(horizontal = 20.dp, vertical = 9.dp)
                    ) {
                        Box(Modifier.width(20.dp)) { if (!m.isRead) DText("*", 13.5f, t.acc, weight = 800, family = mono, lh = 1.45f) }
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
                item { EmptyOrError(t, model.copy(threads = shown), mono) }
            }
        }
        Column(Modifier.fillMaxWidth().bTop(1.dp, t.ink).navigationBarsPadding().imePadding().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val focus = androidx.compose.ui.platform.LocalFocusManager.current
            Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DText("›", 15f, t.acc, weight = 800, family = mono)
                Box(Modifier.weight(1f)) {
                    if (model.query.isEmpty()) DText("search, or : for commands", 15f, t.ink.copy(alpha = 0.55f), family = mono)
                    BasicTextField(
                        value = model.query, onValueChange = actions.onQuery, singleLine = true,
                        textStyle = TextStyle(color = t.ink, fontFamily = mono, fontSize = 15.sp),
                        cursorBrush = SolidColor(t.acc),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
                        keyboardActions = KeyboardActions(onSearch = {
                            val q = model.query.trim()
                            if (q.startsWith(":")) {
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
                                }
                                actions.onQuery("")
                            }
                            focus.clearFocus()
                        }),
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Search or command" }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShellKey(":c compose", Modifier.weight(1f), t, actions.onCompose)
                Box(Modifier.weight(1f)) {
                    ShellKey(":f folders", Modifier.fillMaxWidth(), t) { folders = true }
                    FolderMenu(folders, { folders = false }, model, actions, listOf("settings" to actions.onSettings))
                }
            }
            // The user's bar (Mail is this screen), then everything else under :more.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val compact = barApps.size > 2
                barApps.forEach { a -> ShellKey(if (compact) a.name else ":${a.short} ${a.name}", Modifier.weight(1f), t, a.go) }
                ShellKey(if (compact) "⋯" else ":more", Modifier.weight(if (compact) 0.6f else 1f), t) { more = true }
            }
        }
    }
    if (more) ShellMoreSheet(t, actions, bar, onDismiss = { more = false })
}

@Composable
private fun ShellChip(label: String, on: Boolean, t: DesignTokens, onClick: () -> Unit) {
    Box(
        Modifier.height(40.dp).then(if (on) Modifier.background(t.ink) else Modifier.border(1.dp, t.line)).press(onClick).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) { DText(label, 13f, if (on) t.bg else t.ink, family = JetBrainsMono) }
}

@Composable
private fun ShellKey(label: String, modifier: Modifier, t: DesignTokens, onClick: () -> Unit) {
    Box(modifier.height(36.dp).border(1.dp, t.line).press(onClick), contentAlignment = Alignment.Center) {
        DText(label, 12.5f, t.ink, family = JetBrainsMono)
    }
}
