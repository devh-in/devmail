package `in`.devh.mail.feature.docs

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import `in`.devh.mail.ui.design.*
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

internal enum class DueState { OVERDUE, TODAY, SOON, LATER, NONE }

/** When a task is due, for the reader: label ("Today", "Fri", "12 Dec 15:00") and how close it is. */
internal fun dueOf(t: DocTask, now: ZonedDateTime = ZonedDateTime.now()): Pair<String, DueState> {
    val due = t.due ?: return "" to DueState.NONE
    val here = now.zone
    val (day, time) = runCatching {
        if (due.length == 10) LocalDate.parse(due) to null
        else {
            val at = LocalDateTime.parse(due).atZone(runCatching { ZoneId.of(t.tz ?: "") }.getOrDefault(here)).withZoneSameInstant(here)
            at.toLocalDate() to at
        }
    }.getOrNull() ?: return "" to DueState.NONE
    val diff = ChronoUnit.DAYS.between(now.toLocalDate(), day)
    val label = when {
        diff == 0L -> "Today"
        diff == 1L -> "Tomorrow"
        diff == -1L -> "Yesterday"
        diff in 2..6 -> day.format(DateTimeFormatter.ofPattern("EEE"))
        day.year != now.year -> day.format(DateTimeFormatter.ofPattern("d MMM yyyy"))
        else -> day.format(DateTimeFormatter.ofPattern("d MMM"))
    } + (time?.let { " " + it.format(DateTimeFormatter.ofPattern("HH:mm")) } ?: "")
    val late = if (time != null) time.isBefore(now) else diff < 0
    return label to when { late -> DueState.OVERDUE; diff == 0L -> DueState.TODAY; diff < 7 -> DueState.SOON; else -> DueState.LATER }
}

/** My tasks, grouped like the web: Overdue, Today, Next 7 days, Later, No date, Given to others, Done. */
internal fun LazyListScope.taskList(p: Pal, tasks: List<DocTask>, showDone: Boolean, onOpen: (String) -> Unit, onCheck: (DocTask, Boolean) -> Unit) {
    val now = ZonedDateTime.now()
    val open = tasks.filter { !it.done }
    val mine = open.filter { it.mine }.map { it to dueOf(it, now) }
    fun sorted(l: List<Pair<DocTask, Pair<String, DueState>>>) = l.sortedBy { it.first.due ?: "9999" }
    val groups = listOf(
        "Overdue" to sorted(mine.filter { it.second.second == DueState.OVERDUE }),
        "Today" to sorted(mine.filter { it.second.second == DueState.TODAY }),
        "Next 7 days" to sorted(mine.filter { it.second.second == DueState.SOON }),
        "Later" to sorted(mine.filter { it.second.second == DueState.LATER }),
        "No date" to mine.filter { it.second.second == DueState.NONE },
        "Given to others" to sorted(open.filter { !it.mine }.map { it to dueOf(it, now) }),
        "Done" to if (showDone) tasks.filter { it.done }.map { it to dueOf(it, now) } else emptyList(),
    ).filter { it.second.isNotEmpty() }
    val shell = p.k?.style == DesignStyle.SHELL
    for ((label, rows) in groups) {
        item(key = "h:$label") {
            Txt(p, if (shell) "# ${label.lowercase()} (${rows.size})" else "$label · ${rows.size}", 13f, 600,
                color = if (label == "Overdue") (if (p.k == null) androidx.compose.material3.MaterialTheme.colorScheme.error else p.action) else p.dim,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 4.dp))
        }
        items(rows, key = { "${it.first.doc}:${it.first.idx}:$label" }) { (t, due) ->
            val sub = listOfNotNull(
                due.first.takeIf { it.isNotEmpty() }?.let { if (due.second == DueState.OVERDUE && !t.done) "$it · overdue" else it },
                (t.pageIcon.ifBlank { "" } + " " + t.pageTitle.ifBlank { "Untitled" }).trim(),
                if (!t.mine) t.assigneeName?.let { "for $it" } else if (t.assigned) t.byName?.let { "from $it" } else null,
            ).joinToString(" · ")
            val box = if (t.done) (if (shell) "[x]" else "☑") else (if (shell) "[ ]" else "☐")
            ListRow(p, t.text.ifBlank { "Untitled task" }, sub, box, 0, onClick = { onOpen(t.doc) }) {
                if (t.canCheck) Action(p, if (t.done) "Undo" else "Done", { onCheck(t, !t.done) }, primary = !t.done)
            }
        }
    }
}
