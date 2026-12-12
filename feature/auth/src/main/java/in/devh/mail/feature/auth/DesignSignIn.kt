package `in`.devh.mail.feature.auth

import `in`.devh.mail.core.model.Brand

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
                listOf("imap  mail.${Brand.DOMAIN}:993  tls", "smtp  mail.${Brand.DOMAIN}:465  tls", "keys  android keystore").forEach { DText(it, 12.5f, t.dim, family = f, lh = 1.8f) }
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






