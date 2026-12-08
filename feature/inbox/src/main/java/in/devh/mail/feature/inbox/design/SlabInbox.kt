package `in`.devh.mail.feature.inbox.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.devh.mail.model.InboxTab
import `in`.devh.mail.ui.design.*

/** Slab: raw and loud. Unread is a solid block, every action is a box you hit. */
@Composable
internal fun SlabInbox(t: DesignTokens, model: DesignInboxModel, actions: DesignInboxActions) {
    val fam = FamiljenGrotesk
    var more by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(model.query.isNotEmpty()) }
    val listState = rememberLazyListState()
    LoadMoreEffect(listState, actions.onLoadMore)
    val black = Color.Black

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).bBottom(3.dp, t.ink)) {
            DText(
                when (model.tab) { InboxTab.UNIFIED -> "Unified"; else -> model.tabTitle },
                62f, t.ink, Modifier.weight(1f).padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 8.dp),
                weight = 700, family = fam, ls = -0.06f, lh = 1f, maxLines = 1
            )
            Column(
                Modifier.width(96.dp).fillMaxHeight().background(t.acc).bLeft(3.dp, t.ink).press(actions.onRefresh, "Refresh"),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
            ) {
                DText("${model.unreadCount}", 38f, black, weight = 700, family = fam, lh = 1f)
                DText("unread", 11f, black, family = PlexMono)
            }
        }
        Row(Modifier.fillMaxWidth().bBottom(3.dp, t.ink)) {
            SlabTab("All", model.tab == InboxTab.INBOX, t, Modifier.weight(1f), first = true) { actions.onTab(InboxTab.INBOX) }
            SlabTab("Starred", model.tab == InboxTab.STARRED, t, Modifier.weight(1f)) { actions.onTab(InboxTab.STARRED) }
            SlabTab("Sent", model.tab == InboxTab.SENT, t, Modifier.weight(1f)) { actions.onTab(InboxTab.SENT) }
            Box(Modifier.weight(1f)) {
                val moreOn = model.tab !in listOf(InboxTab.INBOX, InboxTab.STARRED, InboxTab.SENT)
                SlabTab("More", moreOn, t, Modifier.fillMaxWidth()) { more = true }
                FolderMenu(more, { more = false }, model, actions, listOf("Settings" to actions.onSettings))
            }
        }
        if (searching) {
            Row(Modifier.fillMaxWidth().bBottom(2.dp, t.ink).padding(horizontal = 16.dp).height(52.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    if (model.query.isEmpty()) DText("Search mail", 18f, t.dim, family = fam, weight = 500)
                    BasicTextField(
                        value = model.query, onValueChange = actions.onQuery, singleLine = true,
                        textStyle = TextStyle(color = t.ink, fontFamily = fam, fontSize = 18.sp),
                        cursorBrush = SolidColor(t.ink), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Box(Modifier.size(44.dp).press({ actions.onQuery(""); searching = false }, "Close search"), contentAlignment = Alignment.Center) { DText("×", 26f, t.ink, weight = 700, family = fam) }
            }
        }
        RefreshBox(model, actions, Modifier.weight(1f)) {
            LazyColumn(Modifier.fillMaxSize(), state = listState) {
                model.meeting?.let { mt ->
                    item(key = "meeting") {
                        Row(Modifier.fillMaxWidth().background(t.acc).bBottom(2.dp, t.ink).height(IntrinsicSize.Min)) {
                            Column(Modifier.weight(1f).padding(start = 16.dp, top = 10.dp, bottom = 12.dp)) {
                                DText(mt.title, 21f, Color.Black, weight = 700, family = fam, ls = -0.02f, maxLines = 1)
                                DText(meetingWhen(mt, model.use24HourTime), 12f, Color.Black, family = PlexMono, maxLines = 1)
                            }
                            Box(Modifier.width(88.dp).fillMaxHeight().background(Color.Black).press({ actions.onJoinMeeting(mt.code) }), contentAlignment = Alignment.Center) { DText("Join →", 15f, t.acc, weight = 700, family = fam) }
                        }
                    }
                }
                items(model.threads, key = { it.accountId + it.threadId }) { m ->
                    val on = !m.isRead
                    val bg = if (on) t.ink else t.bg
                    val fg = if (on) t.bg else t.ink
                    Column(
                        Modifier.fillMaxWidth().background(bg).bBottom(2.dp, t.ink)
                            .press({ actions.onOpen(m) }, onLong = { actions.onLongPress(m) })
                            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                            DText(senderName(m.from), 21f, fg, Modifier.weight(1f), weight = 700, family = fam, ls = -0.02f, maxLines = 1)
                            DText(dayLabel(m.date, model.use24HourTime), 12f, fg, family = PlexMono)
                        }
                        DText(m.subject, 15f, fg, Modifier.padding(top = 2.dp), family = fam, maxLines = 1)
                    }
                }
                item { EmptyOrError(t, model, fam) }
            }
        }
        Row(Modifier.fillMaxWidth().bTop(3.dp, t.ink).background(t.bg).navigationBarsPadding().height(IntrinsicSize.Min)) {
            Box(Modifier.weight(1f).height(64.dp).press({ searching = !searching }), contentAlignment = Alignment.Center) { DText("Search", 16f, t.ink, weight = 700, family = fam) }
            Box(Modifier.weight(1.4f).height(64.dp).background(t.acc).bLeft(3.dp, t.ink).bRight(3.dp, t.ink).press(actions.onCompose), contentAlignment = Alignment.Center) { DText("Write +", 16f, black, weight = 700, family = fam) }
            Box(Modifier.weight(1f).height(64.dp).press(actions.onMeet), contentAlignment = Alignment.Center) { DText("Meet", 16f, t.ink, weight = 700, family = fam) }
        }
    }
}

@Composable
private fun SlabTab(label: String, on: Boolean, t: DesignTokens, modifier: Modifier, first: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier.height(44.dp).then(if (on) Modifier.background(t.ink) else Modifier).let { if (first) it else it.bLeft(2.dp, t.ink) }.press(onClick),
        contentAlignment = Alignment.Center
    ) { DText(label, 14f, if (on) t.bg else t.ink, weight = if (on) 700 else 600, family = FamiljenGrotesk) }
}
