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

@Composable
internal fun DesignMeetHome(style: DesignStyle, m: MeetHomeModel) {
    val dark = LocalDesignDark.current
    val t = remember(style, dark) { designTokens(style, dark) }
    var code by remember { mutableStateOf("") }
    val fg = if (style == DesignStyle.DECK) t.onBg else t.ink
    val dim = if (style == DesignStyle.DECK) t.onBgDim else t.dim
    val f = when (style) { DesignStyle.SHELL -> JetBrainsMono; DesignStyle.DECK -> SpaceGrotesk; DesignStyle.DAY -> InstrumentSans; else -> FamiljenGrotesk }
    val mono = if (style == DesignStyle.SLAB) PlexMono else f
    val live = m.rooms?.firstOrNull { it.live > 0 } ?: m.rooms?.firstOrNull { it.next != null }
    Column(Modifier.fillMaxSize().background(t.bg).statusBarsPadding().navigationBarsPadding()) {
        // header
        when (style) {
            DesignStyle.SHELL -> Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                DText("‹ q", 14f, t.ink, Modifier.press(m.onBack, "Back").padding(end = 14.dp, top = 12.dp, bottom = 12.dp), family = f)
                DText("~/meet", 22f, t.ink, Modifier.weight(1f), weight = 800, family = f)
                m.org(); DText("sign out", 12.5f, t.dim, Modifier.press(m.onSignOut, "Sign out of devh Meet").padding(8.dp), family = f)
            }
            DesignStyle.DECK -> Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 14.dp), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    DText("Now", 46f, t.onBg, weight = 700, family = f, ls = -0.04f, lh = 1f)
                    DText(if (live?.live ?: 0 > 0) "A meeting jumped to the top of the pile" else "Nothing live. Start one.", 15f, t.onBgDim, Modifier.padding(top = 8.dp), family = f)
                }
                Box(Modifier.size(46.dp).clip(CircleShape).border(2.dp, t.onBg, CircleShape).press(m.onBack, "Back"), contentAlignment = Alignment.Center) { DText("←", 20f, t.onBg, family = f) }
            }
            DesignStyle.DAY -> Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).press(m.onBack, "Back"), contentAlignment = Alignment.CenterStart) { DText("←", 22f, t.ink, family = f) }
                Spacer(Modifier.weight(1f)); m.org(); DText("Sign out", 13f, t.dim, Modifier.press(m.onSignOut, "Sign out of devh Meet").padding(8.dp), family = f)
            }
            DesignStyle.SLAB -> Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).bBottom(3.dp, t.ink)) {
                Box(Modifier.width(64.dp).fillMaxHeight().bRight(2.dp, t.ink).press(m.onBack, "Back"), contentAlignment = Alignment.Center) { DText("←", 22f, t.ink, weight = 700, family = f) }
                DText("Meet", 52f, t.ink, Modifier.weight(1f).padding(start = 14.dp, top = 2.dp, bottom = 6.dp), weight = 700, family = f, ls = -0.06f, lh = 1f)
                Box(Modifier.width(96.dp).fillMaxHeight().bLeft(3.dp, t.ink).press(m.onSignOut, "Sign out of devh Meet"), contentAlignment = Alignment.Center) { DText("Sign out", 13f, t.ink, weight = 700, family = f) }
            }
            else -> Unit
        }
        if (style == DesignStyle.DAY) {
            DText("Meet", 36f, t.ink, Modifier.padding(horizontal = 20.dp), weight = 700, family = f, ls = -0.03f)
            if (live != null) Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(t.ev).padding(12.dp, 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    DText(live.next?.let { hm(it.startsAt) } ?: "${live.live} in the room", 13f, t.evInk.copy(alpha = .85f), family = f, tabular = true)
                    DText("${live.title} · ${live.code}", 16f, t.evInk, weight = 700, family = f, maxLines = 1)
                }
                Box(Modifier.height(40.dp).clip(RoundedCornerShape(20.dp)).background(t.evInk).press({ m.onJoinRoom(live) }).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) { DText("Join", 14f, t.ev, weight = 700, family = f) }
            }
        }
        if (style == DesignStyle.DECK && live != null) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 22.dp, vertical = 18.dp)) {
                Box(Modifier.matchParentSize().padding(horizontal = 14.dp).padding(bottom = 30.dp).clip(RoundedCornerShape(28.dp)).background(t.card2))
                Column(Modifier.matchParentSize().padding(top = 14.dp).clip(RoundedCornerShape(28.dp)).background(t.card).padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        DText("devh Calls · ${live.code}", 13f, t.dim, family = f); DText(if (live.live > 0) "live now" else live.next?.let { hm(it.startsAt) } ?: "", 13f, t.dim, family = f)
                    }
                    DText(live.title, 36f, t.ink, weight = 700, family = f, ls = -0.03f, lh = 1f, maxLines = 2)
                    DText(if (live.live > 0) "${live.live} in the room" else "${live.members} members", 14f, t.dim, family = f)
                    Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(t.cam), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(84.dp).clip(CircleShape).background(t.bg), contentAlignment = Alignment.Center) { DText(live.title.take(2).uppercase(), 30f, Color.White, weight = 700, family = f) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f).height(60.dp).clip(RoundedCornerShape(30.dp)).border(2.dp, t.onBg, RoundedCornerShape(30.dp)).press({ m.onOpenRoom(live) }), contentAlignment = Alignment.Center) { DText("Room →", 16f, t.onBg, weight = 600, family = f) }
                Box(Modifier.weight(1f).height(60.dp).clip(RoundedCornerShape(30.dp)).background(t.onBg).press({ m.onJoinRoom(live) }), contentAlignment = Alignment.Center) { DText("Join →", 16f, t.bg, weight = 700, family = f) }
            }
        }
        val others = m.rooms.orEmpty().filter { !(style == DesignStyle.DECK && it == live) }
        LazyColumn(Modifier.weight(if (style == DesignStyle.DECK && live != null) 0.0001f else 1f, fill = style != DesignStyle.DECK || live == null).fillMaxWidth(), contentPadding = PaddingValues(top = 10.dp, bottom = 10.dp)) {
            if (m.rooms == null) item { DText("loading…", 14f, dim, Modifier.padding(20.dp), family = f) }
            if (m.loadError != null) item { DText(m.loadError, 13f, if (style == DesignStyle.SLAB) t.ink else t.acc, Modifier.padding(horizontal = 20.dp, vertical = 6.dp), family = f) }
            if (m.rooms?.isEmpty() == true) item { DText("No rooms yet. Start a meeting or enter a code.", 14f, dim, Modifier.padding(20.dp), family = f) }
            items(others, key = { it.id }) { r ->
                when (style) {
                    DesignStyle.SHELL -> Row(Modifier.fillMaxWidth().bTop(1.dp, t.line).press({ m.onOpenRoom(r) }).padding(horizontal = 20.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DText(if (r.live > 0) "*" else " ", 13.5f, t.acc, Modifier.width(14.dp), weight = 800, family = f)
                        Column(Modifier.weight(1f)) {
                            DText(r.title, 13.5f, t.ink, weight = if (r.live > 0) 800 else 400, family = f, maxLines = 1)
                            DText("${r.code} · ${r.members} members" + (r.next?.let { " · next ${hm(it.startsAt)}" } ?: ""), 13f, t.dim, family = f, maxLines = 1)
                        }
                        DText("join", 13f, t.acc, Modifier.press({ m.onJoinRoom(r) }).padding(8.dp), family = f)
                    }
                    DesignStyle.SLAB -> Row(Modifier.fillMaxWidth().background(if (r.live > 0) t.ink else t.bg).bBottom(2.dp, t.ink).press({ m.onOpenRoom(r) }).padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                            DText(r.title, 21f, if (r.live > 0) t.bg else t.ink, weight = 700, family = f, ls = -0.02f, maxLines = 1)
                            DText("${r.code} · ${r.members} members" + (r.next?.let { " · ${hm(it.startsAt)}" } ?: ""), 12f, if (r.live > 0) t.bg else t.ink, family = mono, maxLines = 1)
                        }
                        Box(Modifier.width(80.dp).fillMaxHeight().background(t.acc).bLeft(2.dp, t.ink).press({ m.onJoinRoom(r) }), contentAlignment = Alignment.Center) { DText("Join", 15f, Color.Black, weight = 700, family = f) }
                    }
                    else -> Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 5.dp).clip(RoundedCornerShape(if (style == DesignStyle.DECK) 22.dp else 18.dp)).background(if (style == DesignStyle.DECK) t.card else t.soft).press({ m.onOpenRoom(r) }).padding(16.dp, 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f)) {
                            DText(r.title, 16f, t.ink, weight = 600, family = f, maxLines = 1)
                            DText("${r.code} · ${r.members} members" + (r.next?.let { " · ${hm(it.startsAt)}" } ?: ""), 13f, t.dim, family = f, maxLines = 1)
                        }
                        if (r.live > 0) DText("${r.live} live", 12f, if (style == DesignStyle.DECK) t.tagInk else t.evInk, Modifier.clip(RoundedCornerShape(12.dp)).background(if (style == DesignStyle.DECK) t.tag else t.ev).padding(horizontal = 10.dp, vertical = 4.dp), weight = 600, family = f)
                        Box(Modifier.height(38.dp).clip(RoundedCornerShape(19.dp)).background(if (style == DesignStyle.DECK) t.bg else t.ink).press({ m.onJoinRoom(r) }).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) { DText("Join", 14f, if (style == DesignStyle.DECK) Color.White else t.bg, weight = 600, family = f) }
                    }
                }
            }
        }
        // new meeting + code
        when (style) {
            DesignStyle.SHELL -> Column(Modifier.fillMaxWidth().bTop(1.dp, t.ink).padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.height(44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DText("›", 15f, t.acc, weight = 800, family = f)
                    DField(code, { code = it }, "meeting code or link", t.ink, t.dim.copy(alpha = .55f), f, 15f, modifier = Modifier.weight(1f), cursor = t.acc)
                    if (code.isNotBlank()) DText("⏎ join", 13f, t.acc, Modifier.press({ m.onJoinCode(code) }).padding(8.dp), weight = 700, family = f)
                }
                Box(Modifier.fillMaxWidth().height(48.dp).background(t.acc).press({ if (!m.creating) m.onNew() }), contentAlignment = Alignment.Center) { DText(if (m.creating) ":creating…" else ":new meeting", 13.5f, t.accInk, weight = 700, family = f) }
            }
            DesignStyle.SLAB -> Column(Modifier.fillMaxWidth().bTop(3.dp, t.ink)) {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    DField(code, { code = it }, "Meeting code or link", t.ink, t.dim, f, 18f, 600, Modifier.weight(1f).padding(16.dp, 18.dp))
                    Box(Modifier.width(96.dp).fillMaxHeight().bLeft(3.dp, t.ink).press({ if (code.isNotBlank()) m.onJoinCode(code) }), contentAlignment = Alignment.Center) { DText("Join", 15f, t.ink, weight = 700, family = f) }
                }
                Box(Modifier.fillMaxWidth().height(84.dp).bTop(3.dp, t.ink).background(t.acc).press({ if (!m.creating) m.onNew() }).padding(start = 16.dp, bottom = 12.dp), contentAlignment = Alignment.BottomStart) { DText(if (m.creating) "Creating…" else "New meeting →", 32f, Color.Black, weight = 700, family = f, ls = -0.04f) }
            }
            else -> Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                val pill = if (style == DesignStyle.DECK) t.card else t.soft
                Row(Modifier.weight(1f).height(54.dp).clip(RoundedCornerShape(27.dp)).background(pill).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    DField(code, { code = it }, "Meeting code or link", t.ink, t.dim, f, 15f, modifier = Modifier.weight(1f))
                    if (code.isNotBlank()) DText("Join", 14f, if (style == DesignStyle.DECK) t.bg else t.acc, Modifier.press({ m.onJoinCode(code) }).padding(start = 8.dp), weight = 700, family = f)
                }
                Box(Modifier.height(54.dp).clip(RoundedCornerShape(27.dp)).background(if (style == DesignStyle.DECK) t.onBg else t.acc).press({ if (!m.creating) m.onNew() }).padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
                    DText(if (m.creating) "…" else "New", 15f, if (style == DesignStyle.DECK) t.bg else t.accInk, weight = 700, family = f)
                }
            }
        }
    }
}
