package `in`.devh.mail.feature.inbox.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.devh.mail.ui.design.*
import java.time.LocalDate
import java.time.format.TextStyle as DayStyle
import java.util.Locale

/** Day: mail laid out as a timeline of the day it arrived, under a week strip. */
@Composable
internal fun DayInbox(t: DesignTokens, model: DesignInboxModel, actions: DesignInboxActions) {
    val fam = InstrumentSans
    val today = LocalDate.now()
    var selected by remember { mutableStateOf<LocalDate?>(null) }
    var more by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(model.query.isNotEmpty()) }
    val listState = rememberLazyListState()
    LoadMoreEffect(listState, actions.onLoadMore)
    val shown = model.threads.filter { selected == null || threadDate(it) == selected }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 16.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                DText(today.dayOfWeek.getDisplayName(DayStyle.FULL, Locale.getDefault()), 34f, t.ink, family = fam, weight = 600, ls = -0.03f)
                DText("${today.month.getDisplayName(DayStyle.FULL, Locale.getDefault())} ${today.dayOfMonth} · ${model.unreadCount} unread", 14f, t.dim, family = fam)
            }
            Box {
                Box(Modifier.size(42.dp).clip(CircleShape).background(t.card).press({ more = true }, "Folders"), contentAlignment = Alignment.Center) { DText("≡", 20f, t.ink, family = fam) }
                FolderMenu(more, { more = false }, model, actions, listOf("Settings" to actions.onSettings, "Meet" to actions.onMeet))
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            val start = today.minusDays(today.dayOfWeek.value.toLong() - 1)
            (0..6).forEach { i ->
                val d = start.plusDays(i.toLong())
                val on = selected == d || (selected == null && d == today)
                Column(
                    Modifier.width(44.dp).clip(RoundedCornerShape(22.dp)).background(if (on) t.acc else t.card).press({ selected = if (selected == d) null else d })
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    DText(d.dayOfWeek.getDisplayName(DayStyle.NARROW, Locale.getDefault()), 11f, if (on) t.accInk else t.dim, family = fam)
                    DText("${d.dayOfMonth}", 17f, if (on) t.accInk else t.ink, Modifier.padding(top = 2.dp), family = fam, weight = 600)
                }
            }
        }
        if (searching) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(48.dp).clip(RoundedCornerShape(24.dp)).background(t.card).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    if (model.query.isEmpty()) DText("Search mail", 16f, t.dim, family = fam)
                    BasicTextField(model.query, actions.onQuery, singleLine = true, textStyle = TextStyle(color = t.ink, fontFamily = fam, fontSize = 16.sp), cursorBrush = SolidColor(t.ink), modifier = Modifier.fillMaxWidth())
                }
                DText("×", 22f, t.dim, Modifier.press({ actions.onQuery(""); searching = false }, "Close search"), family = fam)
            }
        }
        RefreshBox(model, actions, Modifier.weight(1f)) {
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 18.dp), state = listState) {
                itemsIndexed(shown, key = { _, m -> m.accountId + m.threadId }) { i, m ->
                    val prev = shown.getOrNull(i - 1)
                    val newDay = prev == null || threadDate(prev) != threadDate(m)
                    if (newDay) {
                        val d = threadDate(m)
                        DText(if (d == today) "Today" else if (d == today.minusDays(1)) "Yesterday" else d.format(java.time.format.DateTimeFormatter.ofPattern("EEE d MMM")), 13f, t.dim, Modifier.padding(top = 14.dp, bottom = 6.dp), family = fam, weight = 600)
                    }
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).press({ actions.onOpen(m) }, onLong = { actions.onLongPress(m) }), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        DText(hhmm(m.date, model.use24HourTime), 12f, t.dim, Modifier.width(40.dp).padding(top = 14.dp), family = fam, tabular = true)
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(if (m.isRead) t.card else t.card2).padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (!m.isRead) Box(Modifier.padding(end = 8.dp).size(8.dp).clip(CircleShape).background(t.acc))
                                DText(senderName(m.from), 15f, t.ink, Modifier.weight(1f), family = fam, weight = if (m.isRead) 500 else 700, maxLines = 1)
                            }
                            DText(m.subject, 14f, t.ink, Modifier.padding(top = 2.dp), family = fam, maxLines = 1)
                            if (!m.snippet.isNullOrBlank()) DText(m.snippet.orEmpty(), 13f, t.dim, Modifier.padding(top = 2.dp), family = fam, maxLines = 1)
                        }
                    }
                }
                item { EmptyOrError(t, model, fam) }
                item { Spacer(Modifier.height(90.dp)) }
            }
        }
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).height(54.dp).clip(RoundedCornerShape(27.dp)).background(t.card).press({ searching = !searching }, "Search").padding(horizontal = 20.dp), contentAlignment = Alignment.CenterStart) { DText("Search mail", 16f, t.dim, family = fam) }
            Box(Modifier.size(54.dp).clip(CircleShape).background(t.acc).press(actions.onCompose, "Compose"), contentAlignment = Alignment.Center) { DText("+", 28f, t.accInk, family = fam, weight = 500) }
        }
    }
}
