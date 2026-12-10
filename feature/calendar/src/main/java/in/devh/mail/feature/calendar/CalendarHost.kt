package `in`.devh.mail.feature.calendar

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.text.format.DateFormat as AndroidDateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.devh.mail.feature.calls.DevhSession
import `in`.devh.mail.ui.design.DField
import `in`.devh.mail.ui.design.DK
import `in`.devh.mail.ui.design.DText
import `in`.devh.mail.ui.design.DesignButton
import `in`.devh.mail.ui.design.DesignChip
import `in`.devh.mail.ui.design.DesignRow
import `in`.devh.mail.ui.design.ShellAction
import `in`.devh.mail.ui.design.ShellHeader
import `in`.devh.mail.ui.design.bBottom
import `in`.devh.mail.ui.design.press
import `in`.devh.mail.ui.design.rememberDK
import kotlinx.coroutines.launch
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields
import java.util.Locale

/** Event colours by stored id, drawn from the theme's roles (so they follow the seed / wallpaper; ink in Shell). */
private val COLORS = listOf("" to "Default", "blue" to "Blue", "purple" to "Purple", "orange" to "Orange", "red" to "Red", "gray" to "Gray")
@Composable
private fun colorOf(id: String): Color {
    val c = MaterialTheme.colorScheme
    if (`in`.devh.mail.ui.design.isShell) return c.onSurface
    return when (id) {
        "blue" -> c.secondary
        "purple" -> c.tertiary
        "orange" -> c.onSecondaryContainer
        "red" -> c.error
        "gray" -> c.outline
        else -> c.primary
    }
}
private val REPEATS = listOf(null to "Doesn't repeat", "daily" to "Every day", "weekly" to "Every week", "monthly" to "Every month", "yearly" to "Every year")

private val zone: ZoneId get() = ZoneId.systemDefault()
private fun Instant.local(): LocalDateTime = LocalDateTime.ofInstant(this, zone)
private fun LocalDate.startInstant(): Instant = atStartOfDay(zone).toInstant()

/** Does the occurrence touch this local day? */
private fun Occ.onDay(d: LocalDate): Boolean = start < d.plusDays(1).startInstant() && end > d.startInstant()

private val dayFmt: DateTimeFormatter get() = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())
private fun timeText(context: android.content.Context, t: Instant): String =
    DateTimeFormatter.ofPattern(if (AndroidDateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a", Locale.getDefault()).format(t.local())

/** "Thu 10 Dec, 3:00 PM – 4:00 PM", "Thu 10 Dec" (all day), or a range over days. */
private fun whenText(context: android.content.Context, start: Instant, end: Instant, allDay: Boolean, withZone: Boolean = false): String {
    val a = start.local(); val b = end.local()
    if (allDay) {
        val last = b.toLocalDate().minusDays(1)
        return if (last <= a.toLocalDate()) dayFmt.format(a) else "${dayFmt.format(a)} – ${dayFmt.format(last)}"
    }
    val z = if (withZone) " " + zone.getDisplayName(TextStyle.SHORT, Locale.getDefault()) else ""
    return if (a.toLocalDate() == b.toLocalDate()) "${dayFmt.format(a)}, ${timeText(context, start)} – ${timeText(context, end)}$z"
    else "${dayFmt.format(a)}, ${timeText(context, start)} – ${dayFmt.format(b)}, ${timeText(context, end)}$z"
}

private fun repeatText(o: Occ): String? {
    val f = o.freq ?: return null
    val unit = when (f) { "daily" -> "day"; "weekly" -> "week"; "monthly" -> "month"; else -> "year" }
    val base = if (o.every <= 1) "Every $unit" else "Every ${o.every} ${unit}s"
    return base + (o.until?.let { " until " + DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(it.local()) } ?: "")
}

private sealed interface CalRoute {
    data object Month : CalRoute
    data class Edit(val existing: Occ?, val day: LocalDate) : CalRoute
}

/**
 * devh Calendar in the app: a month with the selected day's events, event details with replies
 * (going / maybe / no), and creating or changing events with guests and repeats.
 * [onOpenLink] opens an event's link (a devh Calls link joins the call in the app).
 */
@Composable
fun CalendarHost(session: DevhSession, startEvent: String? = null, onBack: () -> Unit, onOpenLink: (String) -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { CalendarContent(session, startEvent, onBack, onOpenLink) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalendarContent(session: DevhSession, startEvent: String?, onBack: () -> Unit, onOpenLink: (String) -> Unit) {
    val api = remember(session) { CalApi(session) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var route by remember { mutableStateOf<CalRoute>(CalRoute.Month) }
    var month by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    var selected by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    val ym = YearMonth.parse(month)
    val sel = LocalDate.parse(selected)
    var events by remember { mutableStateOf<List<Occ>?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var open by remember { mutableStateOf<Occ?>(null) }
    val snack = remember { SnackbarHostState() }
    var settings by remember { mutableStateOf(false) }
    // From a notification: show that event, on its day.
    LaunchedEffect(startEvent) {
        val id = startEvent ?: return@LaunchedEffect
        runCatching { api.event(id) }.onSuccess { e ->
            val d = e.start.local().toLocalDate()
            month = YearMonth.from(d).toString(); selected = d.toString(); open = e
        }.onFailure { snack.showSnackbar(it.message ?: "Couldn't open that event") }
    }

    val firstDow = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    val gridStart = ym.atDay(1).let { d -> d.minusDays(((d.dayOfWeek.value - firstDow.value + 7) % 7).toLong()) }
    var shownMonth by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(month, reload) {
        err = null
        // A newly shown month starts from disk; a reload after a change must not flash the old events.
        if (shownMonth != month) {
            api.session.cached { api.events(gridStart.startInstant(), gridStart.plusDays(42).startInstant()) }?.let { events = it }
            shownMonth = month
        }
        runCatching { api.events(gridStart.startInstant(), gridStart.plusDays(42).startInstant()) }
            .fold({ events = it }, { err = it.message ?: "Couldn't load the calendar" })
    }

    when (val r = route) {
        is CalRoute.Edit -> {
            `in`.devh.mail.ui.design.PredictiveBackPage(onBack = { route = CalRoute.Month }) {
                Editor(api, r.existing, r.day, onClose = { route = CalRoute.Month }, onSaved = { msg ->
                    route = CalRoute.Month; reload++; scope.launch { snack.showSnackbar(msg) }
                })
            }
            return
        }
        CalRoute.Month -> Unit
    }

    val sk = `in`.devh.mail.ui.design.rememberDK()
    if (sk != null) ShellMonth(
        sk, ym, gridStart, sel, events, err, snack, onBack,
        onToday = { month = YearMonth.now().toString(); selected = LocalDate.now().toString() },
        onMonth = { month = it.toString() },
        onReminders = { settings = true },
        onPick = { d -> selected = d.toString(); if (YearMonth.from(d) != ym) month = YearMonth.from(d).toString() },
        onOpen = { open = it }, onNew = { route = CalRoute.Edit(null, sel) }, onRetry = { reload++ },
    )
    else Scaffold(
        snackbarHost = { SnackbarHost(snack) { `in`.devh.mail.ui.design.DevmailSnackbar(it) } },
        topBar = {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                Column(Modifier.weight(1f)) {
                    Text(ym.month.getDisplayName(TextStyle.FULL, Locale.getDefault()) + if (ym.year != Year.now().value) " ${ym.year}" else "",
                        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                }
                TextButton({ month = YearMonth.now().toString(); selected = LocalDate.now().toString() }) { Text("Today") }
                IconButton({ month = ym.minusMonths(1).toString() }) { Icon(Icons.Rounded.ChevronLeft, "Previous month") }
                IconButton({ month = ym.plusMonths(1).toString() }) { Icon(Icons.Rounded.ChevronRight, "Next month") }
                IconButton({ settings = true }) { Icon(Icons.Rounded.NotificationsActive, "Reminders") }
            }
        },
        floatingActionButton = {
            MediumFloatingActionButton({ route = CalRoute.Edit(null, sel) }) { Icon(Icons.Rounded.Add, "New event", Modifier.size(FloatingActionButtonDefaults.MediumIconSize)) }
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            MonthGrid(ym, gridStart, sel, events.orEmpty()) { d ->
                selected = d.toString()
                if (YearMonth.from(d) != ym) month = YearMonth.from(d).toString()
            }
            HorizontalDivider(Modifier.padding(top = 4.dp))
            val day = events?.filter { it.onDay(sel) }?.sortedWith(compareBy({ !it.allDay }, { it.start }))
            Text(
                when (sel) { LocalDate.now() -> "Today"; LocalDate.now().plusDays(1) -> "Tomorrow"; else -> DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault()).format(sel) },
                style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp)
            )
            when {
                err != null -> Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(err!!, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                    TextButton({ reload++ }) { Text("Try again") }
                }
                day == null -> `in`.devh.mail.ui.design.DevhLoading(Modifier.fillMaxWidth().padding(24.dp))
                day.isEmpty() -> Text("Nothing planned", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 96.dp)) {
                    items(day, key = { it.id + it.start }) { e -> EventRow(e) { open = e } }
                }
            }
        }
    }

    if (settings) ReminderSheet(api, onDismiss = { settings = false }, onSaved = { msg -> settings = false; scope.launch { snack.showSnackbar(msg) } })

    open?.let { e ->
        Details(api, e, onDismiss = { open = null }, onOpenLink = onOpenLink,
            onEdit = { open = null; route = CalRoute.Edit(e, e.start.local().toLocalDate()) },
            onChanged = { msg -> open = null; reload++; scope.launch { snack.showSnackbar(msg) } })
    }
}

/** Calendar in Shell: the month as `cal` prints it, the day as a log, `:new event` at the bottom. */
@Composable
private fun ShellMonth(
    k: `in`.devh.mail.ui.design.DK, ym: YearMonth, gridStart: LocalDate, sel: LocalDate, events: List<Occ>?, err: String?, snack: SnackbarHostState,
    onBack: () -> Unit, onToday: () -> Unit, onMonth: (YearMonth) -> Unit, onReminders: () -> Unit, onPick: (LocalDate) -> Unit,
    onOpen: (Occ) -> Unit, onNew: () -> Unit, onRetry: () -> Unit,
) {
    val context = LocalContext.current
    val f = k.family
    val today = LocalDate.now()
    Box(Modifier.fillMaxSize().background(k.t.bg)) {
        Column(Modifier.fillMaxSize()) {
            `in`.devh.mail.ui.design.ShellHeader(k, "~/cal", onBack) {
                `in`.devh.mail.ui.design.ShellAction(k, "today", onToday, strong = ym == YearMonth.now() && sel == today)
                `in`.devh.mail.ui.design.ShellAction(k, "remind", onReminders)
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    `in`.devh.mail.ui.design.ShellAction(k, "‹", { onMonth(ym.minusMonths(1)) })
                    `in`.devh.mail.ui.design.DText(ym.month.getDisplayName(TextStyle.FULL, Locale.getDefault()) + " " + ym.year, 14f, k.fg, Modifier.weight(1f), weight = 800, family = f, align = TextAlign.Center)
                    `in`.devh.mail.ui.design.ShellAction(k, "›", { onMonth(ym.plusMonths(1)) })
                }
                Row(Modifier.fillMaxWidth()) {
                    (0 until 7).forEach { i ->
                        `in`.devh.mail.ui.design.DText(gridStart.plusDays(i.toLong()).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(2), 12.5f, k.dim, Modifier.weight(1f), family = f, align = TextAlign.Center)
                    }
                }
                val weeks = ((ChronoUnit.DAYS.between(gridStart, ym.atEndOfMonth()) / 7) + 1).toInt()
                (0 until weeks).forEach { w ->
                    Row(Modifier.fillMaxWidth()) {
                        (0 until 7).forEach { i ->
                            val d = gridStart.plusDays((w * 7 + i).toLong())
                            val inMonth = YearMonth.from(d) == ym
                            val busy = events?.any { it.onDay(d) } == true
                            val isSel = d == sel
                            Column(
                                Modifier.weight(1f).height(48.dp).background(if (isSel) k.action else androidx.compose.ui.graphics.Color.Transparent)
                                    .clickable { onPick(d) }.padding(top = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                val label = d.dayOfMonth.toString().padStart(2, ' ')
                                `in`.devh.mail.ui.design.DText(if (d == today && !isSel) "[$label]" else label, 13.5f,
                                    when { isSel -> k.onAction; inMonth -> k.fg; else -> k.dim.copy(alpha = .5f) },
                                    weight = if (d == today || isSel || busy) 800 else 400, family = f)
                                `in`.devh.mail.ui.design.DText(if (busy) "·" else " ", 12f, if (isSel) k.onAction else k.fg, weight = 800, family = f)
                            }
                        }
                    }
                }
            }
            Box(Modifier.fillMaxWidth().padding(top = 16.dp).height(1.dp).background(k.t.line))
            val dayName = when (sel) { today -> "today"; today.plusDays(1) -> "tomorrow"; else -> DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()).format(sel).lowercase() }
            `in`.devh.mail.ui.design.ShellComment(k, dayName)
            val day = events?.filter { it.onDay(sel) }?.sortedWith(compareBy({ !it.allDay }, { it.start }))
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = 88.dp)) {
                when {
                    err != null -> item { `in`.devh.mail.ui.design.ShellError(k, err, onRetry) }
                    day == null -> item { `in`.devh.mail.ui.design.DText("loading…", 13.5f, k.dim, Modifier.padding(20.dp), family = f) }
                    day.isEmpty() -> item { `in`.devh.mail.ui.design.DText("nothing planned", 13.5f, k.dim, Modifier.padding(horizontal = 20.dp), family = f) }
                    else -> items(day, key = { it.id + it.start }) { e ->
                        val t = if (e.allDay) "all day" else "${timeText(context, e.start)}-${timeText(context, e.end)}"
                        val meta = listOfNotNull(t, e.location.takeIf { it.isNotBlank() }?.let { "@$it" }, if (e.repeats) "repeats" else null,
                            if (e.myStatus == "needs") "! reply" else null, if (e.myStatus == "no") "declined" else null).joinToString("  ")
                        `in`.devh.mail.ui.design.ShellLine(k, if (e.myStatus == "needs") "?" else if (e.myStatus == "no") "x" else "*", e.title, meta, { onOpen(e) }, bold = e.myStatus == "needs")
                    }
                }
            }
        }
        `in`.devh.mail.ui.design.ShellFab(k, "new event", onNew, Modifier.align(Alignment.BottomEnd).navigationBarsPadding())
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).padding(bottom = 64.dp)) { `in`.devh.mail.ui.design.DevmailSnackbar(it) }
    }
}

@Composable
private fun MonthGrid(ym: YearMonth, gridStart: LocalDate, sel: LocalDate, events: List<Occ>, onPick: (LocalDate) -> Unit) {
    val today = LocalDate.now()
    Column(Modifier.padding(horizontal = 8.dp)) {
        Row(Modifier.fillMaxWidth()) {
            (0 until 7).forEach { i ->
                Text(gridStart.plusDays(i.toLong()).dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()), Modifier.weight(1f),
                    textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        // Only as many weeks as the month needs.
        val weeks = ((ChronoUnit.DAYS.between(gridStart, ym.atEndOfMonth()) / 7) + 1).toInt()
        (0 until weeks).forEach { w ->
            Row(Modifier.fillMaxWidth()) {
                (0 until 7).forEach { i ->
                    val d = gridStart.plusDays((w * 7 + i).toLong())
                    val inMonth = YearMonth.from(d) == ym
                    val dots = events.filter { it.onDay(d) }.take(3)
                    val isSel = d == sel
                    Column(
                        Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(12.dp))
                            .background(if (isSel) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                            .clickable { onPick(d) }.padding(top = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier.size(24.dp).clip(CircleShape).background(if (d == today) MaterialTheme.colorScheme.primary else Color.Transparent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                d.dayOfMonth.toString(), fontSize = 13.sp,
                                fontWeight = if (d == today || isSel) FontWeight.Bold else FontWeight.Normal,
                                color = when {
                                    d == today -> MaterialTheme.colorScheme.onPrimary
                                    isSel -> MaterialTheme.colorScheme.onPrimaryContainer
                                    inMonth -> MaterialTheme.colorScheme.onSurface
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .5f)
                                }
                            )
                        }
                        Row(Modifier.padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            dots.forEach { Box(Modifier.size(5.dp).clip(CircleShape).background(colorOf(it.color).copy(alpha = if (inMonth) 1f else .4f))) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EventRow(e: Occ, onClick: () -> Unit) {
    val context = LocalContext.current
    val declined = e.myStatus == "no"
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer).clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(4.dp).height(40.dp).clip(RoundedCornerShape(2.dp)).background(colorOf(e.color)))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(e.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textDecoration = if (declined) androidx.compose.ui.text.style.TextDecoration.LineThrough else null)
            val t = if (e.allDay) "All day" else "${timeText(context, e.start)} – ${timeText(context, e.end)}"
            Text(listOfNotNull(t, e.location.takeIf { it.isNotBlank() }).joinToString(" · "), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        when {
            e.myStatus == "needs" -> Badge(containerColor = MaterialTheme.colorScheme.tertiary) { Text("Reply", Modifier.padding(horizontal = 4.dp)) }
            e.repeats -> Icon(Icons.Rounded.Repeat, "Repeats", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Details(api: CalApi, e: Occ, onDismiss: () -> Unit, onOpenLink: (String) -> Unit, onEdit: () -> Unit, onChanged: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    var status by remember(e.id) { mutableStateOf(e.myStatus) }
    var deleting by remember { mutableStateOf(false) }
    val k = rememberDK()
    fun rsvp(answer: String) {
        busy = true; err = null
        scope.launch {
            runCatching { api.rsvp(e.id, answer) }.fold({ status = answer }, { err = it.message })
            busy = false
        }
    }
    `in`.devh.mail.ui.design.DevmailSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = if (k == null) 20.dp else 0.dp).padding(bottom = 24.dp)) {
            if (k != null) {
                DText(e.title, 18f, k.fg, Modifier.padding(top = 14.dp, bottom = 4.dp), weight = 800, family = k.family)
                DText(whenText(context, e.start, e.end, e.allDay), 13.5f, k.dim, family = k.family)
                repeatText(e)?.let { DText(it, 13f, k.dim, family = k.family) }
                if (e.editable) Row {
                    ShellAction(k, "edit", onEdit, strong = true)
                    ShellAction(k, "delete", { deleting = true })
                }
            } else Row(verticalAlignment = Alignment.Top) {
                Box(Modifier.padding(top = 8.dp).size(14.dp).clip(RoundedCornerShape(4.dp)).background(colorOf(e.color)))
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(e.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    Text(whenText(context, e.start, e.end, e.allDay), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    repeatText(e)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                if (e.editable) {
                    IconButton(onEdit) { Icon(Icons.Rounded.Edit, "Edit") }
                    IconButton({ deleting = true }) { Icon(Icons.Rounded.Delete, "Delete") }
                }
            }
            Spacer(Modifier.height(12.dp))
            if (e.url.isNotBlank()) {
                val call = e.url.contains("calls.devh.in")
                if (call && k != null) DesignButton(k, "join call", { onOpenLink(e.url); onDismiss() }, Modifier.fillMaxWidth())
                else if (call) Button({ onOpenLink(e.url); onDismiss() }, Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Videocam, null); Spacer(Modifier.width(8.dp)); Text("Join call")
                } else Info(Icons.Rounded.Link, e.url, Modifier.clickable { onOpenLink(e.url) }, link = true)
            }
            if (e.location.isNotBlank()) Info(Icons.Rounded.Place, e.location, mark = "@")
            if (!e.mine) Info(Icons.Rounded.Person, "Organized by " + e.ownerName.ifBlank { e.ownerEmail })
            if (e.description.isNotBlank()) Info(Icons.Rounded.Notes, e.description)
            if (e.guests.isNotEmpty()) {
                val tally = "${e.guests.size} guest${if (e.guests.size == 1) "" else "s"}" + " · " +
                    listOf("yes" to "going", "maybe" to "maybe", "no" to "no", "needs" to "awaiting").mapNotNull { (s, l) -> e.guests.count { it.status == s }.takeIf { it > 0 }?.let { "$it $l" } }.joinToString(", ")
                if (k != null) DText("# $tally", 12.5f, k.dim, Modifier.padding(top = 12.dp, bottom = 4.dp), weight = 700, family = k.family)
                else Text(tally, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
                e.guests.forEach { g ->
                    if (k != null) DText("${when (g.status) { "yes" -> "[y]"; "no" -> "[n]"; "maybe" -> "[?]"; else -> "[ ]" }} ${g.name.ifBlank { g.email }}", 13.5f, k.fg, Modifier.padding(vertical = 4.dp), family = k.family, maxLines = 1)
                    else Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        val (icon, tint) = when (g.status) {
                            "yes" -> Icons.Rounded.CheckCircle to `in`.devh.mail.ui.theme.DevmailTheme.extendedColors.positive
                            "no" -> Icons.Rounded.Cancel to MaterialTheme.colorScheme.error
                            "maybe" -> Icons.Rounded.Help to `in`.devh.mail.ui.theme.DevmailTheme.extendedColors.caution
                            else -> Icons.Rounded.Schedule to MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Icon(icon, g.status, Modifier.size(18.dp), tint = tint)
                        Column(Modifier.padding(start = 10.dp)) {
                            Text(g.name.ifBlank { g.email }, style = MaterialTheme.typography.bodyMedium)
                            if (g.name.isNotBlank()) Text(g.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if (!e.mine && status != null) {
                if (k != null) DText("# going?", 12.5f, k.dim, Modifier.padding(top = 16.dp, bottom = 4.dp), weight = 700, family = k.family)
                else Text("Going?", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("yes" to "Yes", "maybe" to "Maybe", "no" to "No").forEach { (answer, l) ->
                        if (k != null) DesignChip(k, l.lowercase(), status == answer, { if (!busy) rsvp(answer) })
                        else FilterChip(selected = status == answer, enabled = !busy, label = { Text(l) }, onClick = { rsvp(answer) })
                    }
                }
            }
            if (e.source != null && e.mine) Text("Managed by devh ${e.source}: change it there.", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
            err?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }
            Spacer(Modifier.navigationBarsPadding())
        }
    }

    if (deleting) {
        var notify by remember { mutableStateOf(e.guests.isNotEmpty()) }
        `in`.devh.mail.ui.design.DevmailAlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(if (e.repeats) "Delete repeating event" else "Delete event?") },
            text = {
                Column {
                    Text(if (e.repeats) "Delete only this time, or every time?" else "\"${e.title}\" will be removed.")
                    if (e.guests.isNotEmpty()) Toggle(k, "Email the guests", notify, Modifier.padding(top = 8.dp)) { notify = it }
                }
            },
            confirmButton = {
                Row {
                    if (e.repeats) TextButton({
                        deleting = false
                        scope.launch { runCatching { api.delete(e.id, e.start, notify, whenText(context, e.start, e.end, e.allDay, true)) }.fold({ onChanged("Deleted that time") }, { err = it.message }) }
                    }) { Text("This one") }
                    TextButton({
                        deleting = false
                        scope.launch { runCatching { api.delete(e.id, null, notify, whenText(context, e.first, e.first.plusMillis(e.end.toEpochMilli() - e.start.toEpochMilli()), e.allDay, true)) }.fold({ onChanged("Deleted") }, { err = it.message }) }
                    }) { Text(if (e.repeats) "Every time" else "Delete", color = MaterialTheme.colorScheme.error) }
                }
            },
            dismissButton = { TextButton({ deleting = false }) { Text("Cancel") } },
        )
    }
}

/** An on/off line: `[x] label` in Shell, a switch row on Material. */
@Composable
private fun Toggle(k: DK?, label: String, on: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    if (k != null) DText("${if (on) "[x]" else "[ ]"} $label", 14f, k.fg, modifier.fillMaxWidth().press({ onChange(!on) }).padding(vertical = 12.dp), family = k.family)
    else Row(modifier.fillMaxWidth().clickable { onChange(!on) }, verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f)); Switch(on, onChange)
    }
}

/** A Shell form field: a dim `# label` over a ruled line. */
@Composable
private fun ShellInput(k: DK, label: String, value: String, onChange: (String) -> Unit, single: Boolean = true, keyboard: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default, onDone: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        DText("# $label", 12.5f, k.dim, family = k.family, weight = 700)
        DField(value, onChange, "", k.fg, k.dim, k.family, 14f, modifier = Modifier.fillMaxWidth().bBottom(1.dp, k.t.line).semantics { contentDescription = label },
            lines = if (single) 1 else 5, keyboard = keyboard, actions = androidx.compose.foundation.text.KeyboardActions(onDone = onDone?.let { f -> { f() } }))
    }
}

@Composable
private fun Info(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, modifier: Modifier = Modifier, link: Boolean = false, mark: String = "#") {
    val k = rememberDK()
    if (k != null) {
        DText("$mark $text", 13.5f, k.fg, modifier.fillMaxWidth().padding(vertical = 6.dp), weight = if (link) 800 else 400, family = k.family, lh = 1.4f)
        return
    }
    Row(modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
        Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyMedium,
            color = if (link) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
    }
}

// ── editor ──────────────────────────────────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Editor(api: CalApi, existing: Occ?, day: LocalDate, onClose: () -> Unit, onSaved: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // A repeat is edited as a whole, from its first time.
    val len = existing?.let { Duration.between(it.start, it.end) }
    val s0 = existing?.first?.local() ?: run {
        val now = LocalDateTime.now()
        val hour = if (day == now.toLocalDate()) (now.hour + 1).coerceAtMost(23) else 9
        day.atTime(hour, 0)
    }
    val e0 = existing?.let { (it.first + len!!).local() } ?: s0.plusHours(1)
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var allDay by remember { mutableStateOf(existing?.allDay ?: false) }
    var sDate by remember { mutableStateOf(s0.toLocalDate()) }
    var sTime by remember { mutableStateOf(s0.toLocalTime()) }
    var eDate by remember { mutableStateOf(if (existing?.allDay == true) e0.toLocalDate().minusDays(1) else e0.toLocalDate()) }
    var eTime by remember { mutableStateOf(e0.toLocalTime()) }
    var freq by remember { mutableStateOf(existing?.freq) }
    var location by remember { mutableStateOf(existing?.location.orEmpty()) }
    var url by remember { mutableStateOf(existing?.url.orEmpty()) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var color by remember { mutableStateOf(existing?.color.orEmpty()) }
    val guests = remember { mutableStateListOf<Pair<String, String>>().apply { existing?.guests?.forEach { add(it.email to it.name) } } }
    var guest by remember { mutableStateOf("") }
    var notify by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    var repeatMenu by remember { mutableStateOf(false) }
    var members by remember { mutableStateOf<List<OrgPerson>>(emptyList()) }
    LaunchedEffect(Unit) { runCatching { api.members() }.onSuccess { members = it } }

    fun addGuest(email: String, name: String = "") {
        val e = email.trim().lowercase()
        if (e.isEmpty()) return
        if (!Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$").matches(e)) { err = "That isn't an email address"; return }
        if (guests.none { it.first == e }) guests.add(e to name.ifBlank { members.firstOrNull { it.email.equals(e, true) }?.name.orEmpty() })
        guest = ""; err = null
    }
    fun pickDate(d: LocalDate, set: (LocalDate) -> Unit) =
        DatePickerDialog(context, { _, y, m, dd -> set(LocalDate.of(y, m + 1, dd)) }, d.year, d.monthValue - 1, d.dayOfMonth).show()
    fun pickTime(t: LocalTime, set: (LocalTime) -> Unit) =
        TimePickerDialog(context, { _, h, m -> set(LocalTime.of(h, m)) }, t.hour, t.minute, AndroidDateFormat.is24HourFormat(context)).show()

    fun save() {
        if (guest.isNotBlank()) addGuest(guest)
        val start = if (allDay) sDate.startInstant() else sDate.atTime(sTime).atZone(zone).toInstant()
        val end = if (allDay) eDate.plusDays(1).startInstant() else eDate.atTime(eTime).atZone(zone).toInstant()
        if (title.isBlank()) { err = "Give the event a title"; return }
        if (end <= start) { err = "The end has to be after the start"; return }
        saving = true; err = null
        val input = EventInput(
            title.trim(), description, location, url.trim(), start, end, allDay, zone.id, freq, existing?.every ?: 1,
            existing?.until.takeIf { freq != null }, color, guests.toList(),
            notify && (guests.isNotEmpty() || existing?.guests?.isNotEmpty() == true), whenText(context, start, end, allDay, true),
        )
        scope.launch {
            runCatching { api.save(existing?.id, input) }.fold(
                { (_, n) -> onSaved(if (n > 0) "Saved. Invitations sent to $n ${if (n == 1) "person" else "people"}." else "Saved") },
                { err = it.message ?: "Couldn't save" })
            saving = false
        }
    }

    val k = rememberDK()
    Scaffold(
        topBar = {
            if (k != null) ShellHeader(k, if (existing == null) "~/cal/new" else "~/cal/edit", onClose) {
                ShellAction(k, if (saving) "saving…" else "save", ::save, strong = true, enabled = !saving)
            }
            else Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClose) { Icon(Icons.Rounded.Close, "Cancel") }
                Text(if (existing == null) "New event" else "Edit event", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Button(::save, enabled = !saving, modifier = Modifier.padding(end = 8.dp)) { Text(if (saving) "Saving…" else "Save") }
            }
        }
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
            if (k != null) ShellInput(k, "title", title, { title = it })
            else OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), placeholder = { Text("Title") }, singleLine = true,
                textStyle = MaterialTheme.typography.titleLarge, shape = RoundedCornerShape(14.dp))
            err?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp)) }
            if (k != null) Toggle(k, "all day", allDay, Modifier.padding(top = 8.dp)) { allDay = it }
            else Row(Modifier.fillMaxWidth().padding(top = 12.dp).clickable { allDay = !allDay }, verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Schedule, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("All day", Modifier.weight(1f).padding(start = 12.dp))
                Switch(allDay, { allDay = it })
            }
            val fmt = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.getDefault())
            @Composable fun WhenRow(label: String, d: LocalDate, t: LocalTime, setD: (LocalDate) -> Unit, setT: (LocalTime) -> Unit) {
                Row(Modifier.fillMaxWidth().padding(start = if (k == null) 36.dp else 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, Modifier.width(64.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton({ pickDate(d, setD) }, Modifier.weight(1f)) { Text(fmt.format(d), Modifier.fillMaxWidth()) }
                    if (!allDay) TextButton({ pickTime(t, setT) }) {
                        Text(DateTimeFormatter.ofPattern(if (AndroidDateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a", Locale.getDefault()).format(t))
                    }
                }
            }
            WhenRow("Starts", sDate, sTime, { d ->
                // Keep the length when the start moves.
                val shift = ChronoUnit.DAYS.between(sDate, d); sDate = d; eDate = eDate.plusDays(shift)
            }, { t ->
                val mins = ChronoUnit.MINUTES.between(sDate.atTime(sTime), eDate.atTime(eTime))
                sTime = t; val ne = sDate.atTime(t).plusMinutes(mins); eDate = ne.toLocalDate(); eTime = ne.toLocalTime()
            })
            WhenRow("Ends", eDate, eTime, { eDate = it }, { eTime = it })
            Box(Modifier.padding(start = if (k == null) 36.dp else 0.dp)) {
                val repeat = REPEATS.first { it.first == freq }.second
                if (k != null) ShellAction(k, "repeat: ${repeat.lowercase()}", { repeatMenu = true })
                else TextButton({ repeatMenu = true }) {
                    Icon(Icons.Rounded.Repeat, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                    Text(repeat)
                }
                `in`.devh.mail.ui.design.DevmailMenu(repeatMenu, { repeatMenu = false }) {
                    REPEATS.forEach { (value, l) -> `in`.devh.mail.ui.design.DevmailMenuItem(l) { freq = value; repeatMenu = false } }
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            if (k != null) {
                ShellInput(k, "location", location, { location = it })
                ShellInput(k, "link (a devh Calls link joins in the app)", url, { url = it })
                ShellInput(k, "description", description, { description = it }, single = false)
            } else {
                Field(Icons.Rounded.Place, location, { location = it }, "Location")
                Field(Icons.Rounded.Link, url, { url = it }, "Link (a devh Calls link joins in the app)")
                Field(Icons.Rounded.Notes, description, { description = it }, "Description", single = false)
            }
            // Shell is black and white, so event colours would be six identical dots: the saved one is kept.
            if (k == null) Row(Modifier.fillMaxWidth().padding(start = 36.dp, top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                COLORS.forEach { (id, _) ->
                    Box(
                        Modifier.size(28.dp).clip(CircleShape).background(colorOf(id))
                            .then(if (color == id) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                            .clickable { color = id }
                    )
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            val email = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Email, imeAction = androidx.compose.ui.text.input.ImeAction.Done)
            if (k != null) ShellInput(k, "add guests by email", guest, { guest = it }, keyboard = email, onDone = { addGuest(guest) })
            else Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Group, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(guest, { guest = it }, Modifier.weight(1f).padding(start = 12.dp), placeholder = { Text("Add guests by email") }, singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = email,
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { addGuest(guest) }),
                    trailingIcon = { if (guest.isNotBlank()) IconButton({ addGuest(guest) }) { Icon(Icons.Rounded.Add, "Add") } })
            }
            val q = guest.trim().lowercase()
            if (q.isNotEmpty()) members.filter { m -> guests.none { it.first.equals(m.email, true) } && (m.email.lowercase().contains(q) || m.name.lowercase().contains(q)) }.take(5).forEach { m ->
                if (k != null) DesignRow(k, "+ ${m.name}", { addGuest(m.email, m.name) }, detail = m.email)
                else ListItem(headlineContent = { Text(m.name) }, supportingContent = { Text(m.email) }, modifier = Modifier.padding(start = 24.dp).clickable { addGuest(m.email, m.name) })
            }
            FlowRow(Modifier.padding(start = if (k == null) 36.dp else 0.dp, top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                guests.forEach { g ->
                    if (k != null) DText("[${g.second.ifBlank { g.first }} ×]", 13.5f, k.fg, Modifier.press({ guests.remove(g) }, "Remove ${g.first}").padding(vertical = 8.dp), family = k.family)
                    else InputChip(selected = false, onClick = { guests.remove(g) }, label = { Text(g.second.ifBlank { g.first }) },
                        trailingIcon = { Icon(Icons.Rounded.Close, "Remove", Modifier.size(16.dp)) })
                }
            }
            if (guests.isNotEmpty() || existing?.guests?.isNotEmpty() == true) {
                if (k != null) Toggle(k, "Email invitations from my mailbox", notify) { notify = it }
                else Row(Modifier.padding(start = 24.dp).clickable { notify = !notify }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(notify, { notify = it }); Text("Email invitations from my mailbox")
                }
            }
            Spacer(Modifier.height(80.dp))
        }
    }
}

@Composable
private fun Field(icon: androidx.compose.ui.graphics.vector.ImageVector, value: String, onChange: (String) -> Unit, hint: String, single: Boolean = true) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = if (single) Alignment.CenterVertically else Alignment.Top) {
        Icon(icon, null, Modifier.padding(top = if (single) 0.dp else 16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(value, onChange, Modifier.weight(1f).padding(start = 12.dp), placeholder = { Text(hint) }, singleLine = single,
            minLines = if (single) 1 else 3, shape = RoundedCornerShape(14.dp))
    }
}

private val LEAD_OPTIONS = listOf(0 to "None", 5 to "5 minutes before", 10 to "10 minutes before", 15 to "15 minutes before",
    30 to "30 minutes before", 60 to "1 hour before", 120 to "2 hours before", 1440 to "1 day before")

/** How long before events the phone is notified (sent by the server, so every device gets it). */
@Composable
private fun ReminderSheet(api: CalApi, onDismiss: () -> Unit, onSaved: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var lead by remember { mutableStateOf<Int?>(null) }
    var allDay by remember { mutableStateOf<Int?>(540) }
    var err by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { runCatching { api.reminders() }.fold({ lead = it.first; allDay = it.second }, { err = it.message }) }
    val k = rememberDK()
    fun save() {
        val l = lead ?: return
        scope.launch { runCatching { api.setReminders(l, allDay) }.fold({ onSaved("Reminders saved") }, { err = it.message ?: "Couldn't save" }) }
    }
    `in`.devh.mail.ui.design.DevmailSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = if (k == null) 20.dp else 0.dp).padding(bottom = 24.dp)) {
            Text("Reminders", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text("Sent as notifications to all your devices.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Events", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
            if (lead == null && err == null) CircularProgressIndicator(Modifier.padding(8.dp))
            LEAD_OPTIONS.forEach { (m, label) ->
                if (k != null) DesignRow(k, label, { lead = m }, selected = lead == m)
                else Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { lead = m }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(lead == m, { lead = m }); Text(label)
                }
            }
            Text("All-day events", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
            Toggle(k, "Remind me on the day", allDay != null) { allDay = if (it) 540 else null }
            allDay?.let { at ->
                TextButton({
                    TimePickerDialog(context, { _, h, m -> allDay = h * 60 + m }, at / 60, at % 60, AndroidDateFormat.is24HourFormat(context)).show()
                }) {
                    Text("At " + DateTimeFormatter.ofPattern(if (AndroidDateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a", Locale.getDefault()).format(LocalTime.of(at / 60, at % 60)))
                }
            }
            err?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }
            if (k != null) DesignButton(k, "save", ::save, Modifier.fillMaxWidth().padding(top = 16.dp), enabled = lead != null)
            else Button(::save, enabled = lead != null, modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) { Text("Save") }
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}
