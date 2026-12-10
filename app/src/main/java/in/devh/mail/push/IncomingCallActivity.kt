package `in`.devh.mail.push

import android.app.KeyguardManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.devh.mail.ui.components.AvatarCircle
import `in`.devh.mail.theme.toConfig
import kotlinx.coroutines.delay

/** The incoming call, full screen (also over the lock screen): Decline, or Answer. */
@dagger.hilt.android.AndroidEntryPoint
class IncomingCallActivity : ComponentActivity() {
    @javax.inject.Inject lateinit var themeStore: `in`.devh.mail.core.data.settings.ThemeStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true) }
        @Suppress("DEPRECATION")
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val tag = intent.getStringExtra(IncomingCalls.EXTRA_TAG).orEmpty()
        @Suppress("UNCHECKED_CAST", "DEPRECATION")
        val data = (intent.getSerializableExtra("data") as? HashMap<String, String>).orEmpty()
        val from = intent.getStringExtra(IncomingCalls.EXTRA_FROM) ?: "Someone"
        val video = intent.getBooleanExtra(IncomingCalls.EXTRA_VIDEO, false)
        val direct = intent.getBooleanExtra(IncomingCalls.EXTRA_DIRECT, true)
        val title = intent.getStringExtra(IncomingCalls.EXTRA_TITLE).orEmpty()
        val expires = intent.getLongExtra(IncomingCalls.EXTRA_EXPIRES, System.currentTimeMillis() + 45_000)
        setContent {
            val theme = themeStore.active.collectAsState().value ?: `in`.devh.mail.core.data.settings.ThemePrefs()
            `in`.devh.mail.ui.theme.DevmailTheme(theme.toConfig().copy(mode = "DARK")) {
                val stopped by IncomingCalls.stopped.collectAsState()
                LaunchedEffect(stopped) { if (stopped == tag) finish() }
                LaunchedEffect(Unit) { delay((expires - System.currentTimeMillis()).coerceAtLeast(1000)); finish() }
                IncomingCallUi(from, if (direct) null else title, video,
                    onDecline = {
                        runCatching { IncomingCalls.declineIntent(this, data, tag)?.send() }
                        PushNotifications.dismiss(this, tag); finish()
                    },
                    onAnswer = { voiceOnly ->
                        PushNotifications.dismiss(this, tag)
                        val go = IncomingCalls.answerIntent(this, data, tag).putExtra(IncomingCalls.EXTRA_VIDEO, video && !voiceOnly)
                        val km = getSystemService(KeyguardManager::class.java)
                        if (Build.VERSION.SDK_INT >= 26 && km?.isKeyguardLocked == true) {
                            km.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
                                override fun onDismissSucceeded() { startActivity(go); finish() }
                            })
                        } else { startActivity(go); finish() }
                    })
            }
        }
    }
}

@Composable
private fun IncomingCallUi(from: String, group: String?, video: Boolean, onDecline: () -> Unit, onAnswer: (voiceOnly: Boolean) -> Unit) {
    val c = MaterialTheme.colorScheme
    val shell = `in`.devh.mail.ui.design.isShell
    val pulse = rememberInfiniteTransition(label = "ring").animateFloat(1f, if (shell) 1f else 1.1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "p")
    val bg = if (shell) Modifier.background(c.background) else Modifier.background(Brush.verticalGradient(listOf(c.surfaceContainerLowest, c.primaryContainer)))
    Box(Modifier.fillMaxSize().then(bg)) {
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(48.dp))
            Text(if (video) "devh video call" else "devh voice call", color = c.onSurfaceVariant, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(28.dp))
            Box(Modifier.scale(pulse.value)) { AvatarCircle(photoUrl = null, displayName = from, size = 128.dp, textStyle = MaterialTheme.typography.displayMedium) }
            Spacer(Modifier.height(24.dp))
            Text(from, color = c.onSurface, style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
            group?.takeIf { it.isNotBlank() }?.let { Text(it, color = c.onSurfaceVariant, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp)) }
            Text("Calling…", color = c.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
                Round(Icons.Rounded.CallEnd, "Decline", c.error, c.onError, onDecline)
                if (video) Round(Icons.Rounded.Call, "Voice only", c.secondaryContainer, c.onSecondaryContainer) { onAnswer(true) }
                Round(if (video) Icons.Rounded.Videocam else Icons.Rounded.Call, "Answer", c.primary, c.onPrimary) { onAnswer(false) }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Round(icon: ImageVector, label: String, bg: Color, fg: Color, onClick: () -> Unit) {
    val shell = `in`.devh.mail.ui.design.isShell
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(72.dp).clip(if (shell) androidx.compose.ui.graphics.RectangleShape else `in`.devh.mail.ui.design.DevhShapes.group).background(bg).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
            Icon(icon, label, tint = fg, modifier = Modifier.size(32.dp))
        }
        Text(label, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
    }
}
