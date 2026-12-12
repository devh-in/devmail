package `in`.devh.mail.feature.auth

import `in`.devh.mail.core.model.Brand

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
    Page("03", "Yours alone.", "Devmail talks only to its own mail server. Your password is encrypted on this device and never leaves it.", listOf("server  mail.${Brand.DOMAIN}", "tls     required", "keys    android keystore")),
)

@Composable
internal fun DesignOnboarding(style: DesignStyle, onFinish: () -> Unit) {
    val dark = LocalDesignDark.current
    val t = remember(style, dark) { designTokens(style, dark) }
    val pager = rememberPagerState(pageCount = { designPages.size })
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == designPages.lastIndex
    val next: () -> Unit = { if (last) onFinish() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }
    val fg = t.ink
    val dim = t.dim
    val f = JetBrainsMono

    Column(Modifier.fillMaxSize().background(t.bg).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(52.dp), verticalAlignment = Alignment.CenterVertically) {
            DText(if (style == DesignStyle.SHELL) "devmail_" else "Devmail", if (false) 20f else 16f, fg, weight = 700, family = f)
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
                    Column(Modifier.padding(top = 26.dp).fillMaxWidth().background(t.line.copy(alpha = .35f)).padding(14.dp)) { p.shell.forEach { DText("$ $it", 13f, t.ink, family = f, lh = 1.8f) } }
                }
                else -> Unit
            }
        }
        // controls
        when (style) {
            else -> Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    designPages.indices.forEach { i ->
                        val on = i == pager.currentPage
                        if (style == DesignStyle.SHELL) DText(if (on) "[•]" else "[ ]", 13f, if (on) t.acc else dim, family = f)
                        else Box(Modifier.height(6.dp).width(if (on) 22.dp else 6.dp).clip(CircleShape).background(if (on) t.acc else dim.copy(alpha = .5f)))
                    }
                }
                when (style) {
                    DesignStyle.SHELL -> Box(Modifier.height(52.dp).background(t.acc).press(next).padding(horizontal = 20.dp), contentAlignment = Alignment.Center) { DText(if (last) "⏎ start" else "⏎ next", 14f, t.accInk, weight = 800, family = f) }
                    else -> Box(Modifier.height(56.dp).clip(RoundedCornerShape(28.dp)).background(t.ink).press(next).padding(horizontal = 28.dp), contentAlignment = Alignment.Center) { DText(if (last) "Get started" else "Continue", 16f, t.bg, weight = 600, family = f) }
                }
            }
        }
    }
}
