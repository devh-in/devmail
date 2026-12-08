package `in`.devh.mail.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import `in`.devh.mail.ui.design.*
import java.time.LocalTime

internal class SignInModel(
    val username: String, val password: String, val busy: Boolean, val error: String?, val canSubmit: Boolean,
    val onUsername: (String) -> Unit, val onPassword: (String) -> Unit, val onSubmit: () -> Unit, val onBack: (() -> Unit)?,
)

private fun emailKb(next: Boolean) = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Email, imeAction = ImeAction.Next)
private val pwKb = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Password, imeAction = ImeAction.Done)

@Composable
internal fun DesignSignIn(style: DesignStyle, m: SignInModel) {
    val dark = LocalDesignDark.current
    val t = remember(style, dark) { designTokens(style, dark) }
    Box(Modifier.fillMaxSize().background(t.bg)) {
        when (style) {
            DesignStyle.SHELL -> ShellSignIn(t, m)
            DesignStyle.DECK -> DeckSignIn(t, m)
            DesignStyle.DAY -> DaySignIn(t, m)
            DesignStyle.SLAB -> SlabSignIn(t, m)
            DesignStyle.MATERIAL -> Unit
        }
    }
}

@Composable
private fun ShellSignIn(t: DesignTokens, m: SignInModel) {
    val f = JetBrainsMono
    val focus = LocalFocusManager.current
    Column(Modifier.fillMaxSize().imePadding().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(top = 24.dp, bottom = 30.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Column {
            if (m.onBack != null) DText("‹ back", 14f, t.ink, Modifier.press(m.onBack).padding(bottom = 24.dp), family = f)
            DText("devmail 3.0 · tty1", 13f, t.dim, family = f)
            Row(Modifier.padding(top = 18.dp)) { DText("devmail", 54f, t.ink, weight = 800, family = f, ls = -0.05f, lh = 1f); DText("_", 54f, t.acc, weight = 800, family = f, lh = 1f) }
            DText("sign in to your mailbox", 14f, t.dim, Modifier.padding(top = 12.dp), family = f)
        }
        Column(Modifier.padding(vertical = 28.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DText("login as", 13f, t.dim, family = f)
                Row(Modifier.fillMaxWidth().height(48.dp).bBottom(1.dp, t.ink), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DText("›", 16f, t.acc, weight = 800, family = f)
                    DField(m.username, m.onUsername, "Email address", t.ink, t.dim.copy(alpha = .55f), f, 16f, enabled = !m.busy, keyboard = emailKb(true), actions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }), cursor = t.acc)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DText("password", 13f, t.dim, family = f)
                Row(Modifier.fillMaxWidth().height(48.dp).bBottom(1.dp, t.ink), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DText("›", 16f, t.acc, weight = 800, family = f)
                    DField(m.password, m.onPassword, "Password", t.ink, t.dim.copy(alpha = .55f), f, 16f, enabled = !m.busy, password = true, keyboard = pwKb, actions = KeyboardActions(onDone = { if (m.canSubmit) m.onSubmit() }), cursor = t.acc)
                }
            }
            Column(Modifier.fillMaxWidth().dashed(t.line).padding(horizontal = 12.dp, vertical = 10.dp)) {
                listOf("imap  mail.devh.in:993  tls", "smtp  mail.devh.in:465  tls", "keys  android keystore").forEach { DText(it, 12.5f, t.dim, family = f, lh = 1.8f) }
            }
            if (m.error != null) DText("! ${m.error}", 12.5f, t.acc, family = f, lh = 1.5f)
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.fillMaxWidth().height(56.dp).background(if (m.canSubmit) t.acc else t.line).press({ if (m.canSubmit) m.onSubmit() }).padding(horizontal = 18.dp), contentAlignment = Alignment.CenterStart) {
                DText(if (m.busy) "… checking imap + smtp" else "⏎ sign in", 16f, if (m.canSubmit) t.accInk else t.dim, weight = 800, family = f)
            }
            DText("checks imap and smtp before saving", 12.5f, t.dim, family = f)
        }
    }
}

private fun Modifier.dashed(c: Color): Modifier = this.drawBehind {
    val e = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f, 5f))
    drawRect(c, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx(), pathEffect = e))
}

@Composable
private fun SlabSignIn(t: DesignTokens, m: SignInModel) {
    val f = FamiljenGrotesk
    val mono = PlexMono
    val focus = LocalFocusManager.current
    Column(Modifier.fillMaxSize().imePadding().statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            if (m.onBack != null) DText("← Back", 14f, t.ink, Modifier.press(m.onBack).padding(16.dp), weight = 700, family = f)
            Column(Modifier.padding(horizontal = 12.dp).padding(top = if (m.onBack == null) 28.dp else 0.dp)) {
                DText("Dev", 120f, t.ink, weight = 700, family = f, ls = -0.08f, lh = 0.8f, maxLines = 1)
                DText("mail", 120f, t.ink, weight = 700, family = f, ls = -0.08f, lh = 0.8f, maxLines = 1)
            }
            Box(Modifier.padding(top = 20.dp).fillMaxWidth().bTop(3.dp, t.ink).bBottom(3.dp, t.ink).background(t.ink).padding(horizontal = 16.dp, vertical = 10.dp)) {
                DText("mail.devh.in · imap 993 · smtp 465 · tls", 12.5f, t.bg, family = mono)
            }
            if (m.error != null) Box(Modifier.fillMaxWidth().background(t.acc).padding(16.dp)) { DText(m.error, 14f, Color.Black, weight = 600, family = f) }
        }
        Column(Modifier.fillMaxWidth().bTop(3.dp, t.ink)) {
            DText("Email address", 12.5f, t.ink, Modifier.padding(start = 16.dp, top = 8.dp), family = mono)
            DField(m.username, m.onUsername, "", t.ink, t.dim, f, 22f, 600, Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp).padding(top = 14.dp), enabled = !m.busy, keyboard = emailKb(true), actions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }))
            Column(Modifier.fillMaxWidth().bTop(2.dp, t.ink)) {
                DText("Password", 12.5f, t.ink, Modifier.padding(start = 16.dp, top = 8.dp), family = mono)
                DField(m.password, m.onPassword, "", t.ink, t.dim, f, 22f, 400, Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp).padding(top = 14.dp), enabled = !m.busy, password = true, keyboard = pwKb, actions = KeyboardActions(onDone = { if (m.canSubmit) m.onSubmit() }))
            }
            Box(Modifier.fillMaxWidth().height(104.dp).bTop(3.dp, t.ink).background(if (m.canSubmit || m.busy) t.acc else t.line).press({ if (m.canSubmit) m.onSubmit() }).padding(start = 16.dp, bottom = 18.dp), contentAlignment = Alignment.BottomStart) {
                DText(if (m.busy) "Checking…" else "Sign in →", 38f, Color.Black, weight = 700, family = f, ls = -0.05f)
            }
        }
    }
}

@Composable
private fun DeckSignIn(t: DesignTokens, m: SignInModel) {
    val f = SpaceGrotesk
    val focus = LocalFocusManager.current
    Column(Modifier.fillMaxSize().imePadding().statusBarsPadding().padding(top = 12.dp)) {
        Column(Modifier.weight(1f).padding(horizontal = 22.dp).verticalScroll(rememberScrollState())) {
            if (m.onBack != null) Box(Modifier.size(44.dp).clip(CircleShape).press(m.onBack, "Back"), contentAlignment = Alignment.Center) { DText("←", 22f, t.onBg, family = f) }
            DText("Devmail", 46f, t.onBg, Modifier.padding(top = 28.dp), weight = 700, family = f, ls = -0.04f, lh = 1f)
            DText("Sign in and the pile starts at the top.", 15f, t.onBgDim, Modifier.padding(top = 8.dp), family = f)
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(t.card).navigationBarsPadding().padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(t.card2.copy(alpha = if (t.dark) .5f else .45f)).padding(horizontal = 16.dp, vertical = 10.dp)) {
                DText("Email address", 12f, t.dim, family = f)
                DField(m.username, m.onUsername, "you@yourdomain", t.ink, t.dim, f, 17f, 500, Modifier.padding(top = 2.dp).heightIn(min = 28.dp), enabled = !m.busy, keyboard = emailKb(true), actions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }))
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(t.card2.copy(alpha = if (t.dark) .5f else .45f)).padding(horizontal = 16.dp, vertical = 10.dp)) {
                DText("Password", 12f, t.dim, family = f)
                DField(m.password, m.onPassword, "••••••••", t.ink, t.dim, f, 17f, 500, Modifier.padding(top = 2.dp).heightIn(min = 28.dp), enabled = !m.busy, password = true, keyboard = pwKb, actions = KeyboardActions(onDone = { if (m.canSubmit) m.onSubmit() }))
            }
            if (m.error != null) Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(t.tag).padding(12.dp)) { DText(m.error, 13.5f, t.tagInk, weight = 600, family = f) }
            DText("mail.devh.in · imap 993 · smtp 465 · tls", 12f, t.dim, family = f)
            Box(Modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(30.dp)).background(if (m.canSubmit || m.busy) t.bg else t.line).press({ if (m.canSubmit) m.onSubmit() }), contentAlignment = Alignment.Center) {
                DText(if (m.busy) "Connecting…" else "Sign in →", 17f, if (m.canSubmit || m.busy) Color.White else t.dim, weight = 600, family = f)
            }
        }
    }
}

@Composable
private fun DaySignIn(t: DesignTokens, m: SignInModel) {
    val f = InstrumentSans
    val focus = LocalFocusManager.current
    val hour = remember { LocalTime.now().hour }
    val greet = when { hour < 5 -> "Late night"; hour < 12 -> "Good morning"; hour < 18 -> "Good afternoon"; else -> "Good evening" }
    Column(Modifier.fillMaxSize().imePadding().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(top = 16.dp, bottom = 26.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Column {
            if (m.onBack != null) Box(Modifier.size(44.dp).press(m.onBack, "Back"), contentAlignment = Alignment.CenterStart) { DText("←", 22f, t.ink, family = f) }
            DText("Devmail", 14f, t.dim, Modifier.padding(top = 32.dp), family = f)
            DText(greet, 44f, t.ink, weight = 700, family = f, ls = -0.03f, lh = 1.05f)
            DText("Sign in to see what landed today.", 16f, t.dim, Modifier.padding(top = 10.dp), family = f)
        }
        Column(Modifier.padding(vertical = 26.dp)) {
            DText("Email address", 13f, t.dim, family = f)
            DField(m.username, m.onUsername, "you@yourdomain", t.ink, t.dim, f, 18f, 500, Modifier.padding(top = 6.dp).heightIn(min = 36.dp), enabled = !m.busy, keyboard = emailKb(true), actions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }), cursor = t.acc)
            Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(1.dp).background(t.line))
            DText("Password", 13f, t.dim, Modifier.padding(top = 22.dp), family = f)
            DField(m.password, m.onPassword, "••••••••", t.ink, t.dim, f, 18f, 500, Modifier.padding(top = 6.dp).heightIn(min = 36.dp), enabled = !m.busy, password = true, keyboard = pwKb, actions = KeyboardActions(onDone = { if (m.canSubmit) m.onSubmit() }), cursor = t.acc)
            Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(1.dp).background(t.line))
            if (m.error != null) DText(m.error, 14f, t.acc, Modifier.padding(top = 16.dp), family = f, weight = 600)
            DText("mail.devh.in · imap 993 · smtp 465 · tls", 12.5f, t.dim, Modifier.padding(top = 18.dp), family = f, tabular = true)
        }
        Box(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(28.dp)).background(if (m.canSubmit || m.busy) t.ink else t.soft).press({ if (m.canSubmit) m.onSubmit() }), contentAlignment = Alignment.Center) {
            DText(if (m.busy) "Connecting…" else "Sign in", 16f, if (m.canSubmit || m.busy) t.bg else t.dim, weight = 600, family = f)
        }
    }
}
