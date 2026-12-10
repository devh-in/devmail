package `in`.devh.mail.feature.calls

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import `in`.devh.mail.ui.design.DText
import `in`.devh.mail.ui.design.press
import `in`.devh.mail.ui.design.rememberDK
import kotlinx.coroutines.delay

/**
 * A slim strip shown above the rest of the app while a call is running and the call screen is not open,
 * so mail stays fully usable during a meeting. Tap it to return to the call.
 */
@Composable
fun InCallBar(onReturn: () -> Unit, modifier: Modifier = Modifier) {
    val client by CallManager.active.collectAsState()
    val c = client ?: return
    val st by c.state.collectAsState()
    if (!st.phase.live) return
    val context = LocalContext.current
    var elapsed by remember { mutableStateOf("0:00") }
    LaunchedEffect(st.startedAt) {
        while (true) {
            val sec = ((System.currentTimeMillis() - st.startedAt) / 1000).coerceAtLeast(0)
            elapsed = if (sec >= 3600) "%d:%02d:%02d".format(sec / 3600, sec % 3600 / 60, sec % 60) else "%d:%02d".format(sec / 60, sec % 60)
            delay(1000)
        }
    }
    val dk = rememberDK()
    val title = st.title.ifBlank { "Call" }
    val red = if (dk != null) dk.t.bg else androidx.compose.material3.MaterialTheme.colorScheme.error
    if (dk != null) {
        val shell = dk.sharp
        val bg = if (shell) dk.t.ink else dk.action
        val fg = if (shell) dk.t.bg else dk.onAction
        Row(
            modifier.fillMaxWidth().background(bg).statusBarsPadding().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            DText(if (shell) "●" else "●", 12f, red, family = dk.family)
            DText(if (shell) "call:${title.lowercase()} $elapsed" else "$title · $elapsed", 13f, fg, Modifier.weight(1f).press(onReturn, "Return to call").padding(vertical = 12.dp, horizontal = 6.dp), weight = 700, family = dk.family, maxLines = 1)
            DText(if (st.local.mic) (if (shell) "[mute]" else "Mute") else (if (shell) "[unmute]" else "Unmute"), 13f, fg, Modifier.press({ c.toggleMic() }, "Toggle microphone").padding(10.dp), weight = 700, family = dk.family)
            DText(if (shell) "[end]" else "End", 13f, if (shell) red else fg, Modifier.press({ CallManager.end(context) }, "End call").padding(10.dp), weight = 800, family = dk.family)
        }
        return
    }
    Row(
        modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primaryContainer).statusBarsPadding().padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text("● ", color = red)
        Text("$title · $elapsed", color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.weight(1f).press(onReturn, "Return to call").padding(vertical = 12.dp))
        Text(if (st.local.mic) "Mute" else "Unmute", color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.press({ c.toggleMic() }).padding(10.dp))
        Text("End", color = MaterialTheme.colorScheme.error, modifier = Modifier.press({ CallManager.end(context) }).padding(10.dp))
    }
}
