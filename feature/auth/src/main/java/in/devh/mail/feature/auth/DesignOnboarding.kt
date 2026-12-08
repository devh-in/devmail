package `in`.devh.mail.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import `in`.devh.mail.ui.design.*
import kotlinx.coroutines.launch

private class Page(val tag: String, val title: String, val body: String, val shell: List<String>)

private val designPages = listOf(
    Page("01", "Mail, the moment it lands.", "Push notifications with reply, archive and mark-read built in. No polling, no waiting.", listOf("push   on", "reply  from the shade", "poll   never")),
    Page("02", "Read it, then be done.", "Clear type, a calm list and swipes that get out of your way. Your inbox, edited.", listOf("a   archive", "s   snooze", "r   reply")),
    Page("03", "Yours alone.", "Devmail talks only to its own mail server. Your password is encrypted on this device and never leaves it.", listOf("server  mail.devh.in", "tls     required", "keys    android keystore")),
)

@Composable
internal fun DesignOnboarding(style: DesignStyle, onFinish: () -> Unit) {
    val dark = LocalDesignDark.current
    val t = remember(style, dark) { designTokens(style, dark) }
    val pager = rememberPagerState(pageCount = { designPages.size })
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == designPages.lastIndex
    val next: () -> Unit = { if (last) onFinish() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }
    val fg = if (style == DesignStyle.DECK) t.onBg else t.ink
    val dim = if (style == DesignStyle.DECK) t.onBgDim else t.dim
    val f = when (style) { DesignStyle.SHELL -> JetBrainsMono; DesignStyle.DECK -> SpaceGrotesk; DesignStyle.DAY -> InstrumentSans; else -> FamiljenGrotesk }

    Column(Modifier.fillMaxSize().background(t.bg).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(52.dp), verticalAlignment = Alignment.CenterVertically) {
            DText(if (style == DesignStyle.SHELL) "devmail_" else "Devmail", if (style == DesignStyle.SLAB) 20f else 16f, fg, weight = 700, family = f)
            Spacer(Modifier.weight(1f))
            if (!last) DText(if (style == DesignStyle.SHELL) "skip ›" else "Skip", 14f, dim, Modifier.press(onFinish).padding(10.dp), family = f)
        }
        HorizontalPager(pager, Modifier.weight(1f)) { i ->
            val p = designPages[i]
            when (style) {
                DesignStyle.SHELL -> Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalArrangement = Arrangement.Center) {
                    DText("devmail 3.0 · tty${i + 1}", 13f, dim, family = f)
                    DText(p.title, 30f, fg, Modifier.padding(top = 18.dp), weight = 800, family = f, ls = -0.03f, lh = 1.15f)
                    DText(p.body, 14f, dim, Modifier.padding(top = 14.dp), family = f, lh = 1.6f)
                    Column(Modifier.padding(top = 26.dp).fillMaxWidth().background(t.line.copy(alpha = .35f)).padding(14.dp)) { p.shell.forEach { DText("$ $it", 13f, t.acc, family = f, lh = 1.8f) } }
                }
                DesignStyle.DECK -> Column(Modifier.fillMaxSize().padding(horizontal = 22.dp), verticalArrangement = Arrangement.Center) {
                    Box(Modifier.fillMaxWidth().weight(1f).padding(vertical = 20.dp)) {
                        Box(Modifier.padding(horizontal = 18.dp).fillMaxSize().clip(RoundedCornerShape(28.dp)).background(t.card3))
                        Box(Modifier.padding(horizontal = 10.dp, vertical = 12.dp).fillMaxSize().clip(RoundedCornerShape(28.dp)).background(t.card2))
                        Box(Modifier.padding(top = 24.dp).fillMaxSize().clip(RoundedCornerShape(28.dp)).background(t.card).padding(26.dp)) {
                            DText(p.tag, 96f, t.bg.copy(alpha = if (dark) .9f else 1f), weight = 700, family = f, ls = -0.05f, lh = 1f)
                        }
                    }
                    DText(p.title, 36f, t.onBg, weight = 700, family = f, ls = -0.03f, lh = 1.05f)
                    DText(p.body, 16f, t.onBgDim, Modifier.padding(top = 12.dp, bottom = 12.dp), family = f, lh = 1.5f)
                }
                DesignStyle.DAY -> Column(Modifier.fillMaxSize().padding(horizontal = 24.dp), verticalArrangement = Arrangement.Center) {
                    Row(Modifier.padding(bottom = 28.dp), verticalAlignment = Alignment.CenterVertically) {
                        DText(listOf("08", "13", "21")[i], 64f, t.acc, weight = 700, family = f, ls = -0.04f, lh = 1f, tabular = true)
                        DText(":00", 24f, t.dim, Modifier.padding(start = 4.dp, top = 24.dp), family = f, tabular = true)
                    }
                    DText(p.title, 34f, t.ink, weight = 700, family = f, ls = -0.03f, lh = 1.08f)
                    DText(p.body, 16f, t.dim, Modifier.padding(top = 12.dp), family = f, lh = 1.5f)
                }
                DesignStyle.SLAB -> Column(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxWidth().weight(1f).background(if (i % 2 == 0) t.acc else t.ink).bTop(3.dp, t.ink).bBottom(3.dp, t.ink).padding(16.dp), contentAlignment = Alignment.BottomStart) {
                        DText(p.tag, 140f, if (i % 2 == 0) Color.Black else t.bg, weight = 700, family = f, ls = -0.08f, lh = 0.8f)
                    }
                    DText(p.title, 34f, t.ink, Modifier.padding(16.dp, 16.dp, 16.dp, 8.dp), weight = 700, family = f, ls = -0.05f, lh = 1f)
                    DText(p.body, 14f, t.ink, Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp), family = PlexMono, lh = 1.5f)
                }
                else -> Unit
            }
        }
        // controls
        when (style) {
            DesignStyle.SLAB -> Row(Modifier.fillMaxWidth().height(72.dp).bTop(3.dp, t.ink)) {
                Row(Modifier.weight(1f).fillMaxHeight().padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    designPages.indices.forEach { i -> Box(Modifier.size(if (i == pager.currentPage) 16.dp else 10.dp).background(if (i == pager.currentPage) t.ink else t.dim)) }
                }
                Box(Modifier.width(180.dp).fillMaxHeight().background(t.acc).bLeft(3.dp, t.ink).press(next), contentAlignment = Alignment.Center) { DText(if (last) "Start →" else "Next →", 20f, Color.Black, weight = 700, family = f) }
            }
            else -> Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    designPages.indices.forEach { i ->
                        val on = i == pager.currentPage
                        if (style == DesignStyle.SHELL) DText(if (on) "[•]" else "[ ]", 13f, if (on) t.acc else dim, family = f)
                        else Box(Modifier.height(6.dp).width(if (on) 22.dp else 6.dp).clip(CircleShape).background(if (on) (if (style == DesignStyle.DECK) t.onBg else t.acc) else dim.copy(alpha = .5f)))
                    }
                }
                when (style) {
                    DesignStyle.SHELL -> Box(Modifier.height(52.dp).background(t.acc).press(next).padding(horizontal = 20.dp), contentAlignment = Alignment.Center) { DText(if (last) "⏎ start" else "⏎ next", 14f, t.accInk, weight = 800, family = f) }
                    DesignStyle.DECK -> Box(Modifier.height(60.dp).clip(RoundedCornerShape(30.dp)).background(t.onBg).press(next).padding(horizontal = 28.dp), contentAlignment = Alignment.Center) { DText(if (last) "Get started →" else "Next →", 16f, t.bg, weight = 700, family = f) }
                    else -> Box(Modifier.height(56.dp).clip(RoundedCornerShape(28.dp)).background(t.ink).press(next).padding(horizontal = 28.dp), contentAlignment = Alignment.Center) { DText(if (last) "Get started" else "Continue", 16f, t.bg, weight = 600, family = f) }
                }
            }
        }
    }
}
