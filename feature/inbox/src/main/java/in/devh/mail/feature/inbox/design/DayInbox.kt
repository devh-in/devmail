package `in`.devh.mail.feature.inbox.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import `in`.devh.mail.ui.design.*
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.TextStyle as DayStyle
import java.util.Locale

/** Day: mail on a clock. Threads sit on a timeline by the hour they arrived. */
@Composable
internal fun DayInbox(t: DesignTokens, model: DesignInboxModel, actions: DesignInboxActions) {
    val f = InstrumentSans
    val today = LocalDate.now()
    var selected by remember { mutableStateOf(today) }
    var more by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(model.query.isNotEmpty()) }
    val listState = rememberLazyListState()
    LoadMoreEffect(listState, actions.onLoadMore)
    val shown = if (model.query.isNotEmpty()) model.threads else model.threads.filter { threadDate(it) == selected }
    val now = LocalTime.now()

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(top = 2.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                DText(selected.dayOfWeek.getDisplayName(DayStyle.FULL, Locale.getDefault()) + (if (model.isRefreshing) " · syncing…" else ""), 14f, t.dim, family = f)
                DText("${selected.dayOfMonth} ${selected.month.getDisplayName(DayStyle.FULL, Locale.getDefault())}", 36f, t.ink, weight = 700, family = f, ls = -0.03f, lh = 1.05f, tabular = true)
            }
            Box {
                Row(Modifier.height(40.dp).clip(RoundedCornerShape(20.dp)).border(1.dp, t.line, RoundedCornerShape(20.dp)).press({ more = true }, "Folders").padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) { DText("${model.tabTitle} ▾", 14f, t.ink, family = f) }
                FolderMenu(more, { more = false }, model, actions, listOf("Chat" to actions.onChat, "Meet" to actions.onMeet, "Docs" to actions.onDocs, "Calendar" to actions.onCalendar, "Drive" to actions.onDrive, "Forms" to actions.onForms, "Settings" to actions.onSettings, "Account" to actions.onProfile))
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val start = today.minusDays(today.dayOfWeek.value.toLong() - 1)
            (0..6).forEach { i ->
                val d = start.plusDays(i.toLong())
                val on = selected == d
                Column(
                    Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(14.dp)).background(if (on) t.ink else androidx.compose.ui.graphics.Color.Transparent).press({ selected = d }),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
                ) {
                    val c = if (on) t.bg else if (d.isAfter(today)) t.dim else t.ink
                    DText(d.dayOfWeek.getDisplayName(DayStyle.SHORT, Locale.getDefault()), 12f, c, family = f)
                    DText("${d.dayOfMonth}", 16f, c, weight = 700, family = f, tabular = true)
                }
            }
        }
        if (searching) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).height(48.dp).clip(RoundedCornerShape(24.dp)).background(t.soft).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                DField(model.query, actions.onQuery, "Search, or jump to a day", t.ink, t.dim, f, 15f, modifier = Modifier.weight(1f), cursor = t.acc)
                DText("×", 22f, t.dim, Modifier.press({ actions.onQuery(""); searching = false }, "Close search"), family = f)
            }
        }
        RefreshBox(model, actions, Modifier.weight(1f)) {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.padding(start = 62.dp).fillMaxHeight().width(1.dp).background(t.line))
                LazyColumn(Modifier.fillMaxSize().padding(end = 20.dp), state = listState, contentPadding = PaddingValues(top = 8.dp, bottom = 12.dp)) {
                    val rows = shown
                    model.meeting?.takeIf { selected == today && model.query.isEmpty() }?.let { mt ->
                        item(key = "meeting") {
                            val st = mt.startsAtMillis ?: System.currentTimeMillis()
                            val z = Instant.ofEpochMilli(st).atZone(ZoneId.systemDefault())
                            Row(Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
                                DText("%02d".format(z.hour), 20f, t.dim, Modifier.width(62.dp).padding(end = 14.dp), weight = 700, family = f, tabular = true, align = androidx.compose.ui.text.style.TextAlign.End)
                                Row(Modifier.weight(1f).padding(start = 12.dp).clip(RoundedCornerShape(16.dp)).background(t.ev).padding(12.dp, 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Column(Modifier.weight(1f)) {
                                        DText(meetingWhen(mt, model.use24HourTime) + if (mt.durationMin > 0) " · ${mt.durationMin} min" else "", 13f, t.evInk.copy(alpha = .85f), family = f, tabular = true, maxLines = 1)
                                        DText(mt.title, 16f, t.evInk, weight = 700, family = f, maxLines = 1)
                                    }
                                    Box(Modifier.height(40.dp).clip(RoundedCornerShape(20.dp)).background(t.evInk).press({ actions.onJoinMeeting(mt.code) }).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) { DText("Join", 14f, t.ev, weight = 700, family = f) }
                                }
                            }
                        }
                    }
                    val nowIdx = if (selected == today && model.query.isEmpty()) rows.indexOfFirst { Instant.ofEpochMilli(it.date).atZone(ZoneId.systemDefault()).toLocalTime().isBefore(now) }.let { if (it < 0) rows.size else it } else -1
                    rows.forEachIndexed { i, m ->
                        if (i == nowIdx) item(key = "now") { NowMarker(t, now, f) }
                        item(key = m.accountId + m.threadId) {
                            val z = Instant.ofEpochMilli(m.date).atZone(ZoneId.systemDefault())
                            val prev = rows.getOrNull(i - 1)
                            val firstOfHour = prev == null || Instant.ofEpochMilli(prev.date).atZone(ZoneId.systemDefault()).hour != z.hour || threadDate(prev) != threadDate(m)
                            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp).press({ actions.onOpen(m) }, onLong = { actions.onLongPress(m) })) {
                                DText(if (firstOfHour) "%02d".format(z.hour) else "", 20f, t.dim, Modifier.width(62.dp).padding(end = 14.dp), weight = 700, family = f, lh = 1.1f, tabular = true, align = androidx.compose.ui.text.style.TextAlign.End)
                                Box(Modifier.weight(1f).padding(start = 20.dp)) {
                                    Box(Modifier.offset(x = (-24).dp, y = 6.dp).size(9.dp).clip(CircleShape).background(t.bg).border(2.dp, if (m.isRead) t.dim else t.acc, CircleShape))
                                    Column {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            DText(hhmm(m.date, model.use24HourTime), 13f, t.dim, family = f, tabular = true)
                                            DText(senderName(m.from), 13f, t.dim, Modifier.weight(1f), family = f, maxLines = 1)
                                        }
                                        DText(m.subject, 16f, t.ink, weight = if (m.isRead) 400 else 700, family = f, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                    if (nowIdx == rows.size && rows.isNotEmpty()) item(key = "now-end") { NowMarker(t, now, f) }
                    item { EmptyOrError(t, model, f) }
                }
            }
        }
        Row(Modifier.fillMaxWidth().bTop(1.dp, t.line).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(26.dp)).background(t.soft).press({ searching = !searching }, "Search").padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) { DText("Search, or jump to a day", 15f, t.dim, family = f) }
            Box(Modifier.size(52.dp).clip(CircleShape).background(t.ink).press(actions.onCompose, "Compose"), contentAlignment = Alignment.Center) { DText("+", 26f, t.bg, family = f, weight = 500) }
        }
    }
}

@Composable
private fun NowMarker(t: DesignTokens, now: LocalTime, f: androidx.compose.ui.text.font.FontFamily) {
    Box(Modifier.fillMaxWidth().height(26.dp).padding(bottom = 0.dp)) {
        DText("%02d:%02d".format(now.hour, now.minute), 12.5f, t.acc, Modifier.padding(start = 6.dp, top = 4.dp), weight = 700, family = f, tabular = true)
        Box(Modifier.offset(x = 57.dp, y = 8.dp).size(11.dp).clip(CircleShape).background(t.acc))
        Box(Modifier.padding(start = 68.dp, top = 13.dp).fillMaxWidth().height(2.dp).background(t.acc))
    }
}
