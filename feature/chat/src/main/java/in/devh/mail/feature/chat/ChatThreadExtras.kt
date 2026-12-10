@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package `in`.devh.mail.feature.chat

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import `in`.devh.mail.ui.design.Action
import `in`.devh.mail.ui.design.DText
import `in`.devh.mail.ui.design.Pal
import `in`.devh.mail.ui.design.Txt
import `in`.devh.mail.ui.design.press
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

private fun clock(ms: Long) = "%d:%02d".format(ms / 60_000, ms / 1000 % 60)

// ── jump to latest, new messages ──

/** How the server's "X pinned a message" line ends. */
internal const val PINNED_NOTE = " pinned a message"

/** Shown while the list is scrolled up: back to the newest message. */
@Composable
internal fun JumpToLatest(p: Pal, onClick: () -> Unit, modifier: Modifier = Modifier) {
    if (p.k != null) Box(modifier.padding(12.dp).size(44.dp).background(p.bg).border(1.dp, p.fg).press(onClick, "Latest message"), Alignment.Center) {
        Icon(Icons.Rounded.KeyboardArrowDown, "Latest message", tint = p.fg)
    } else SmallFloatingActionButton(onClick, modifier.padding(12.dp)) { Icon(Icons.Rounded.KeyboardArrowDown, "Latest message") }
}

/** A line across the conversation: above the first unread message, and where something was pinned. */
@Composable
internal fun NewMessagesLine(p: Pal, text: String? = null) = Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), Alignment.Center) {
    val label = text ?: if (p.k != null) "new messages" else "New messages"
    DText(if (p.k != null) "── $label ──" else label, 12f, p.action, weight = 700, family = p.family)
}

// ── voice messages ──

/** Records one voice message to the cache. [startedAt] is non-null while recording. */
internal class VoiceRecorder(private val context: Context) {
    var startedAt by mutableStateOf<Long?>(null); private set
    private var recorder: MediaRecorder? = null
    private var file: File? = null

    fun start(): Boolean {
        if (recorder != null) return true
        val out = File(context.cacheDir, "voice-${System.currentTimeMillis()}.m4a")
        @Suppress("DEPRECATION")
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()
        return runCatching {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(64_000)
            r.setAudioSamplingRate(44_100)
            r.setOutputFile(out.path)
            r.prepare()
            r.start()
            recorder = r; file = out; startedAt = SystemClock.elapsedRealtime()
        }.onFailure { r.release(); out.delete() }.isSuccess
    }

    /** The recording, or null when it was too short to keep. */
    fun stop(): File? {
        val r = recorder ?: return null
        val ok = runCatching { r.stop() }.isSuccess // throws when nothing was captured
        r.release()
        val out = file
        recorder = null; file = null; startedAt = null
        if (!ok) out?.delete()
        return out.takeIf { ok }
    }

    fun cancel() { stop()?.delete() }
}

/** A recorder and the call that starts it, asking for the microphone first when needed. */
@Composable
internal fun rememberVoiceRecorder(onError: (String) -> Unit): Pair<VoiceRecorder, () -> Unit> {
    val context = LocalContext.current
    val recorder = remember { VoiceRecorder(context.applicationContext) }
    DisposableEffect(recorder) { onDispose { recorder.cancel() } }
    fun begin() { if (!recorder.start()) onError("Couldn't start recording") }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) begin() else onError("Allow the microphone to record voice messages") }
    return recorder to {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) begin()
        else ask.launch(Manifest.permission.RECORD_AUDIO)
    }
}

/** Takes the compose row's place while recording. */
@Composable
internal fun RecordingBar(p: Pal, startedAt: Long, onCancel: () -> Unit, onSend: () -> Unit) {
    var now by remember { mutableStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(startedAt) { while (true) { now = SystemClock.elapsedRealtime(); delay(500) } }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt(p, "● recording ${clock((now - startedAt).coerceAtLeast(0))}", 14f, 700, color = p.action, modifier = Modifier.weight(1f))
        Action(p, "Cancel", onCancel)
        Spacer(Modifier.width(8.dp))
        Action(p, "Send", onSend, primary = true)
    }
}

/** Plays an audio file in its bubble. */
@Composable
internal fun VoicePlayer(url: String, fg: Color, bars: Boolean = false) {
    var player by remember(url) { mutableStateOf<MediaPlayer?>(null) }
    var ready by remember(url) { mutableStateOf(false) }
    var playing by remember(url) { mutableStateOf(false) }
    var failed by remember(url) { mutableStateOf(false) }
    var position by remember(url) { mutableStateOf(0) }
    DisposableEffect(url) { onDispose { player?.release(); player = null } }
    LaunchedEffect(playing) { while (playing) { position = player?.currentPosition ?: 0; delay(200) } }
    fun toggle() {
        val current = player
        if (current == null) {
            failed = false
            val mp = MediaPlayer()
            player = mp; playing = true
            mp.setOnPreparedListener { ready = true; if (playing) it.start() }
            mp.setOnCompletionListener { playing = false; position = 0 }
            mp.setOnErrorListener { it, _, _ -> it.release(); player = null; ready = false; playing = false; failed = true; true }
            runCatching { mp.setDataSource(url); mp.prepareAsync() }.onFailure { mp.release(); player = null; playing = false; failed = true }
        } else {
            playing = !playing
            if (ready) if (playing) current.start() else current.pause()
        }
    }
    val duration = player?.takeIf { ready }?.duration?.coerceAtLeast(1) ?: 0
    Row(Modifier.width(220.dp).press(::toggle, if (playing) "Pause" else "Play").padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) "Pause" else "Play", Modifier.size(30.dp), tint = fg)
        val played = if (duration > 0) position.toFloat() / duration else 0f
        if (bars) Row(Modifier.weight(1f).padding(horizontal = 8.dp).height(24.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            // Heights are decoration from the link, not the sound itself.
            val heights = remember(url) { val r = kotlin.random.Random(url.hashCode()); List(24) { r.nextInt(5, 23) } }
            heights.forEachIndexed { i, h -> Box(Modifier.width(3.dp).height(h.dp).background(if (i < played * heights.size) fg else fg.copy(alpha = .35f))) }
        } else LinearProgressIndicator(progress = { played }, modifier = Modifier.weight(1f).padding(horizontal = 8.dp), color = fg, trackColor = fg.copy(alpha = .2f))
        DText(if (failed) "retry" else if (duration > 0) clock((if (position > 0) position else duration).toLong()) else if (playing) "…" else "voice", 11.5f, fg)
    }
}

// ── pinned ──

/** The conversation's pinned message, under the header: tap to go to it. */
@Composable
internal fun PinnedBar(p: Pal, pinned: ReplyRef, onOpen: () -> Unit, onUnpin: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(if (p.k != null) p.bg else p.surface).press(onOpen, "Pinned message").padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Txt(p, "Pinned · ${pinned.senderName}", 12f, 700, color = p.action, maxLines = 1)
            Txt(p, if (pinned.deleted) "Message deleted" else pinned.body, 12.5f, dim = true, maxLines = 1)
        }
        Box(Modifier.size(40.dp).press(onUnpin, "Unpin"), Alignment.Center) { Icon(Icons.Rounded.Close, "Unpin", Modifier.size(18.dp), tint = p.dim) }
    }
    if (p.k != null) Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
}

// ── forward ──

/** A message as something to share into another conversation; a file is downloaded first. */
internal suspend fun forwardOf(context: Context, m: Msg): ChatShare = withContext(Dispatchers.IO) {
    val f = m.file ?: return@withContext ChatShare(m.body, emptyList(), forwarded = true)
    val url = f.download ?: f.url ?: error("The file is gone")
    val out = File(context.cacheDir, "forward-${m.id}-${System.currentTimeMillis()}")
    // A plain client: the link carries its own access, so the chat token stays out of it.
    okhttp3.OkHttpClient().newCall(okhttp3.Request.Builder().url(url).build()).execute().use { r ->
        if (!r.isSuccessful) error("Couldn't download ${f.name}")
        out.outputStream().use { r.body!!.byteStream().copyTo(it) }
    }
    ChatShare(m.body, listOf(SharedFile(out.path, f.name, f.mime, out.length())), forwarded = true)
}
