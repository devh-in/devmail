package `in`.devh.mail.feature.calls

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import `in`.devh.mail.ui.design.*

internal class MeetHomeModel(
    val rooms: List<RoomSummary>?, val loadError: String?, val creating: Boolean,
    val onNew: () -> Unit, val onJoinCode: (String) -> Unit,
    val onOpenRoom: (RoomSummary) -> Unit, val onJoinRoom: (RoomSummary) -> Unit,
    val onBack: () -> Unit, val org: @Composable () -> Unit, val onSignOut: () -> Unit,
)

private fun hm(iso: String) = fmtWhen(iso)

/** Meet home in Shell: rooms as a log, a code prompt and `:new meeting`. Black and white only. */
@Composable
internal fun DesignMeetHome(style: DesignStyle, m: MeetHomeModel) {
    val dark = LocalDesignDark.current
    val t = remember(dark) { designTokens(DesignStyle.SHELL, dark) }
    var code by remember { mutableStateOf("") }
    val f = JetBrainsMono
    Column(Modifier.fillMaxSize().background(t.bg).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            DText("‹ q", 14f, t.ink, Modifier.press(m.onBack, "Back").padding(end = 14.dp, top = 12.dp, bottom = 12.dp), family = f)
            DText("~/meet", 22f, t.ink, Modifier.weight(1f), weight = 800, family = f)
            m.org(); DText("sign out", 12.5f, t.dim, Modifier.press(m.onSignOut, "Sign out of devh Meet").padding(8.dp), family = f)
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(top = 10.dp, bottom = 10.dp)) {
            if (m.rooms == null) item { DText("loading…", 14f, t.dim, Modifier.padding(20.dp), family = f) }
            if (m.loadError != null) item { DText("! " + m.loadError, 13f, t.ink, Modifier.padding(horizontal = 20.dp, vertical = 6.dp), weight = 700, family = f) }
            if (m.rooms?.isEmpty() == true) item { DText("# no rooms yet. start a meeting or enter a code.", 14f, t.dim, Modifier.padding(20.dp), family = f) }
            items(m.rooms.orEmpty(), key = { it.id }) { r ->
                Row(Modifier.fillMaxWidth().bTop(1.dp, t.line).press({ m.onOpenRoom(r) }).padding(horizontal = 20.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DText(if (r.live > 0) "*" else " ", 13.5f, t.ink, Modifier.width(14.dp), weight = 800, family = f)
                    Column(Modifier.weight(1f)) {
                        DText(r.title, 13.5f, t.ink, weight = if (r.live > 0) 800 else 400, family = f, maxLines = 1)
                        DText("${r.code} · ${r.members} members" + (if (r.live > 0) " · ${r.live} live" else "") + (r.next?.let { " · next ${hm(it.startsAt)}" } ?: ""), 13f, t.dim, family = f, maxLines = 1)
                    }
                    DText("[join]", 13f, t.ink, Modifier.press({ m.onJoinRoom(r) }).padding(8.dp), weight = 700, family = f)
                }
            }
        }
        Column(Modifier.fillMaxWidth().bTop(1.dp, t.ink).padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.height(44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DText("›", 15f, t.ink, weight = 800, family = f)
                DField(code, { code = it }, "meeting code or link", t.ink, t.dim, f, 15f, modifier = Modifier.weight(1f), cursor = t.ink)
                if (code.isNotBlank()) DText("[⏎ join]", 13f, t.ink, Modifier.press({ m.onJoinCode(code) }).padding(8.dp), weight = 700, family = f)
            }
            Box(Modifier.fillMaxWidth().height(48.dp).background(t.acc).press({ if (!m.creating) m.onNew() }), contentAlignment = Alignment.Center) { DText(if (m.creating) ":creating…" else ":new meeting", 13.5f, t.accInk, weight = 700, family = f) }
        }
    }
}
