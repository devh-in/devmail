package `in`.devh.mail.feature.calls

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Links opened from outside (mail, browser, App Links) waiting to be joined. */
object CallDeepLinks {
    val pending = MutableStateFlow<String?>(null)
    fun isCallLink(url: String?) = url != null && Regex("""^https://calls\.devh\.in/[cj]/[A-Za-z0-9-]+""").containsMatchIn(url)
}

/** How a call ended, for the short "Call ended" screen. */
data class CallEnded(val title: String, val message: String, val direct: Boolean, val chatConv: String?, val seconds: Long, val show: Boolean)

/**
 * A call to join without the lobby: answering a ring, or calling from a chat.
 * [account] is the mail address of the account to use (null: the active one).
 */
data class JoinRequest(
    val code: String, val title: String = "", val video: Boolean = false, val account: String? = null,
    /** Answer this ring when joining. */
    val ring: String? = null,
    /** Place a call in this chat conversation (the server makes the room and rings people). */
    val chatConv: String? = null,
)

/** Finds the devh session of the account with this mail address (null: the active account). */
fun interface DevhSessions { suspend fun of(email: String?): DevhSession? }

/** The one call in progress (if any) plus picture-in-picture state, shared by UI and service. */
object CallManager {
    private val _active = MutableStateFlow<CallClient?>(null)
    val active: StateFlow<CallClient?> = _active
    val inPip = MutableStateFlow(false)
    /** The call fills the screen (true) or floats in a small window over the app (false). */
    val expanded = MutableStateFlow(false)
    val ended = MutableStateFlow<CallEnded?>(null)
    /** Calls waiting to be joined by the app's call host (asks for permissions first). */
    val requests = MutableStateFlow<JoinRequest?>(null)
    /** Set by the app: how to get a devh session for an account. */
    @Volatile var sessions: DevhSessions? = null

    fun begin(context: Context, client: CallClient, micOn: Boolean, camOn: Boolean) {
        _active.value?.let { end(context) }
        ended.value = null
        _active.value = client
        expanded.value = true
        client.start(micOn, camOn)
        CallService.start(context, camOn)
    }

    fun end(context: Context) {
        val c = _active.value ?: return
        _active.value = null
        val st = c.state.value
        if (st.phase == Phase.In || st.phase == Phase.Connecting || st.phase == Phase.Waiting) c.leave()
        val after = c.state.value
        ended.value = CallEnded(
            title = after.title.ifBlank { c.peerName ?: "Call" },
            message = after.endReason.ifBlank {
                when (after.phase) {
                    Phase.Kicked -> "You were removed from the call"
                    Phase.Replaced -> "You joined from another device"
                    Phase.Denied, Phase.Error -> after.error.ifBlank { "Something went wrong" }
                    else -> if (c.isDirect) "Call ended" else "You left the call"
                }
            },
            direct = c.isDirect, chatConv = c.chatConv,
            seconds = if (after.hadPeer) (System.currentTimeMillis() - after.startedAt) / 1000 else 0,
            show = expanded.value || after.phase == Phase.Denied || after.phase == Phase.Error || after.phase == Phase.Kicked,
        )
        c.media.release()
        CallService.stop(context)
        inPip.value = false
        expanded.value = false
    }

    /** Ask the app to join (or place) a call without the lobby. */
    fun request(r: JoinRequest) { requests.value = r }

    val isInCall get() = _active.value != null
}

/** Foreground service for the duration of a call: keeps mic/camera alive in the background. */
class CallService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var watcher: Job? = null
    private var watched: CallClient? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val withCamera = intent?.getBooleanExtra(EXTRA_CAMERA, false) == true
        val projection = intent?.getBooleanExtra(EXTRA_PROJECTION, false) == true
        ensureChannel()
        // always go foreground first: Android kills the app if a service started with
        // startForegroundService() stops before calling startForeground()
        goForeground(notification(CallManager.active.value, ""), withCamera, projection)
        when (intent?.action) {
            ACTION_HANGUP -> { CallManager.end(this); stopSelf(); return START_NOT_STICKY }
            ACTION_MUTE -> CallManager.active.value?.toggleMic()
            // only if no newer start arrived meanwhile
            ACTION_STOP -> { stopSelf(startId); return START_NOT_STICKY }
        }
        if (projection) projectionReady = true
        val client = CallManager.active.value
        if (client == null) { stopSelf(startId); return START_NOT_STICKY }
        if (client !== watched) {
            // a new call reusing a still-running service: follow that one
            watched = client
            watcher?.cancel()
            watcher = scope.launch {
                client.state.collect { st ->
                    getSystemService(NotificationManager::class.java).notify(NOTIF_ID, notification(client, st.title, st.local.mic, st.peers.size + 1))
                    if (!st.phase.live && CallManager.active.value === client) CallManager.end(this@CallService)
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun goForeground(n: Notification, camera: Boolean, projection: Boolean) {
        if (Build.VERSION.SDK_INT >= 29) {
            var type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            if (camera) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
            if (projection) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            runCatching { startForeground(NOTIF_ID, n, type) }.onFailure {
                // camera permission missing at start: fall back to microphone only
                startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            }
        } else startForeground(NOTIF_ID, n)
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Ongoing calls", NotificationManager.IMPORTANCE_LOW))
    }

    private fun notification(client: CallClient?, title: String, micOn: Boolean = true, people: Int = 1): Notification {
        fun pi(action: String, code: Int) = PendingIntent.getService(
            this, code, Intent(this, CallService::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val open = packageManager.getLaunchIntentForPackage(packageName)?.let {
            PendingIntent.getActivity(this, 0, it.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT), PendingIntent.FLAG_IMMUTABLE)
        }
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_call)
            .setContentTitle(title.ifBlank { "Call in progress" })
            .setContentText(if (client == null) "Connecting…" else "$people in call")
            .setOngoing(true).setOnlyAlertOnce(true).setCategory(NotificationCompat.CATEGORY_CALL)
            .setContentIntent(open)
            .addAction(0, if (micOn) "Mute" else "Unmute", pi(ACTION_MUTE, 1))
            .addAction(0, "Hang up", pi(ACTION_HANGUP, 2))
            .build()
    }

    override fun onDestroy() { running = false; projectionReady = false; watcher?.cancel(); scope.cancel(); super.onDestroy() }

    companion object {
        private const val CHANNEL = "devh_calls"
        private const val NOTIF_ID = 4107
        const val ACTION_HANGUP = "in.devh.mail.calls.HANGUP"
        const val ACTION_MUTE = "in.devh.mail.calls.MUTE"
        const val ACTION_STOP = "in.devh.mail.calls.STOP"
        /** True once the service runs with the mediaProjection type; screen capture may only start after that. */
        @Volatile var projectionReady = false
        const val EXTRA_CAMERA = "camera"
        const val EXTRA_PROJECTION = "projection"

        @Volatile private var running = false

        fun start(context: Context, camera: Boolean, projection: Boolean = false) {
            val i = Intent(context, CallService::class.java).putExtra(EXTRA_CAMERA, camera).putExtra(EXTRA_PROJECTION, projection)
            running = true
            androidx.core.content.ContextCompat.startForegroundService(context, i)
        }

        /** Stops through the service itself, so a start still in flight finishes going foreground first. */
        fun stop(context: Context) {
            if (!running) return
            running = false
            runCatching { context.startService(Intent(context, CallService::class.java).setAction(ACTION_STOP)) }
                .onFailure { context.stopService(Intent(context, CallService::class.java)) }
        }
    }
}
