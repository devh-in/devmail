package `in`.devh.mail.push

import `in`.devh.mail.core.model.Brand

import androidx.core.graphics.drawable.IconCompat
import coil.imageLoader
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import `in`.devh.mail.MainActivity
import `in`.devh.mail.core.data.util.canPostNotifications
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Calls ringing on this phone, like a phone call: a full-screen incoming call (or a heads-up
 * one while the phone is in use) that rings until it's answered, declined, picked up on
 * another device, or given up on. Also missed calls and chat messages.
 */
object IncomingCalls {
    private const val TAG = "IncomingCalls"
    const val RING_CHANNEL = "devh_ring_v1"
    private const val MISSED_CHANNEL = "devh_push_calls"
    private const val CHAT_CHANNEL = "devh_push_chat"

    const val ACTION_ANSWER = "in.devh.mail.calls.ANSWER"
    const val ACTION_CALL_CHAT = "in.devh.mail.calls.CALL_CHAT"
    const val ACTION_OPEN_CHAT = "in.devh.mail.chat.OPEN"
    const val EXTRA_CODE = "code"
    const val EXTRA_RING = "ring"
    const val EXTRA_VIDEO = "video"
    const val EXTRA_ACCOUNT = "account"
    const val EXTRA_TITLE = "title"
    const val EXTRA_FROM = "from"
    const val EXTRA_TAG = "tag"
    const val EXTRA_CONV = "conv"
    const val EXTRA_DIRECT = "direct"
    const val EXTRA_EXPIRES = "expires"

    /** Tags of rings that stopped (answered elsewhere, cancelled, missed): the ringing screen closes. */
    val stopped = MutableStateFlow<String?>(null)

    private fun nm(context: Context) = context.getSystemService(NotificationManager::class.java)

    private fun ensureChannels(context: Context) {
        val nm = nm(context) ?: return
        if (nm.getNotificationChannel(RING_CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(RING_CHANNEL, "Incoming calls", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Rings when someone calls you on devh"
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                )
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 800, 600, 800, 600)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            })
        }
        if (nm.getNotificationChannel(MISSED_CHANNEL) == null)
            nm.createNotificationChannel(NotificationChannel(MISSED_CHANNEL, "Calls", NotificationManager.IMPORTANCE_HIGH))
        if (nm.getNotificationChannel(CHAT_CHANNEL) == null)
            nm.createNotificationChannel(NotificationChannel(CHAT_CHANNEL, "Chat messages", NotificationManager.IMPORTANCE_HIGH).apply { description = "New messages in devh Chat" })
    }

    fun answerIntent(context: Context, data: Map<String, String>, tag: String): Intent =
        Intent(context, MainActivity::class.java).setAction(ACTION_ANSWER)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_CODE, data["code"]).putExtra(EXTRA_RING, data["ring"])
            .putExtra(EXTRA_VIDEO, flag(data["video"])).putExtra(EXTRA_ACCOUNT, data["account"])
            .putExtra(EXTRA_TITLE, data["roomTitle"] ?: data["fromName"]).putExtra(EXTRA_TAG, tag)

    /** Decline goes through the push action (a background call with the account's token). */
    fun declineIntent(context: Context, data: Map<String, String>, tag: String): PendingIntent? {
        val action = runCatching { JSONArray(data["actions"].orEmpty()) }.getOrNull()?.let { a ->
            (0 until a.length()).mapNotNull { a.optJSONObject(it) }.firstOrNull { it.optString("id") == "decline" || it.has("url") }
        } ?: data["ring"]?.let { JSONObject().put("id", "decline").put("url", "https://calls.${Brand.DOMAIN}/api/rings/$it/answer").put("method", "POST").put("body", JSONObject().put("accept", false)) }
        return action?.let { PushActionReceiver.callIntent(context, tag, data["account"], it) }
    }

    /** A `call.ring` push: ring until it's answered or stops. */
    fun ring(context: Context, data: Map<String, String>) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val tag = PushNotifications.tagFor(data)
        val from = data["fromName"]?.takeIf { it.isNotBlank() } ?: data["title"] ?: "Someone"
        val video = flag(data["video"])
        val direct = flag(data["direct"])
        val roomTitle = data["roomTitle"].orEmpty()
        val expires = data["expires"]?.toLongOrNull() ?: (System.currentTimeMillis() + 45_000)
        val left = (expires - System.currentTimeMillis()).coerceAtLeast(5_000)

        val full = Intent(context, IncomingCallActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
            .putExtra(EXTRA_TAG, tag).putExtra(EXTRA_FROM, from).putExtra(EXTRA_VIDEO, video).putExtra(EXTRA_DIRECT, direct)
            .putExtra(EXTRA_TITLE, roomTitle).putExtra(EXTRA_EXPIRES, expires)
            .putExtra("data", HashMap(data))
        val fullPi = PendingIntent.getActivity(context, tag.hashCode(), full, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val answerPi = PendingIntent.getActivity(context, "$tag/answer".hashCode(), answerIntent(context, data, tag), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val declinePi = declineIntent(context, data, tag) ?: fullPi

        val caller = Person.Builder().setName(from).setImportant(true).build()
        val text = when {
            direct -> if (video) "Incoming video call" else "Incoming voice call"
            else -> "${if (video) "Video" else "Voice"} call · ${roomTitle.ifBlank { "devh" }}"
        }
        val n = NotificationCompat.Builder(context, RING_CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_phone_call)
            .setContentTitle(from).setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true).setAutoCancel(false)
            .setFullScreenIntent(fullPi, true)
            .setContentIntent(fullPi)
            .setTimeoutAfter(left)
            .setStyle(NotificationCompat.CallStyle.forIncomingCall(caller, declinePi, answerPi).setIsVideo(video))
            .addPerson(caller)
            .build()
        n.flags = n.flags or Notification.FLAG_INSISTENT
        try { nm(context)?.notify(tag, PushNotifications.NOTIFICATION_ID, n) } catch (e: SecurityException) { Log.w(TAG, "can't ring", e) }
    }

    /** The ring stopped: quiet the phone and close the ringing screen. */
    fun stop(context: Context, tag: String) {
        PushNotifications.dismiss(context, tag)
        stopped.value = tag
    }

    /** `call.missed`: who called, with Call back (for chat calls) and Message. */
    fun missed(context: Context, data: Map<String, String>) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val tag = PushNotifications.tagFor(data)
        val conv = data["conv"]?.takeIf { it.isNotBlank() }
        val video = flag(data["video"])
        val b = NotificationCompat.Builder(context, MISSED_CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_missed_call)
            .setContentTitle(data["title"] ?: "Missed call")
            .setContentText(data["body"].orEmpty())
            .setCategory(NotificationCompat.CATEGORY_MISSED_CALL)
            .setAutoCancel(true)
        data["ts"]?.toLongOrNull()?.let { b.setWhen(if (it < 100_000_000_000L) it * 1000 else it).setShowWhen(true) }
        if (conv != null) {
            b.setContentIntent(activity(context, "$tag/open", chatIntent(context, conv, data["account"])))
            b.addAction(0, "Call back", activity(context, "$tag/back", Intent(context, MainActivity::class.java).setAction(ACTION_CALL_CHAT)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(EXTRA_CONV, conv).putExtra(EXTRA_VIDEO, video).putExtra(EXTRA_ACCOUNT, data["account"]).putExtra(EXTRA_TAG, tag)))
            b.addAction(0, "Message", activity(context, "$tag/msg", chatIntent(context, conv, data["account"])))
        } else data["url"]?.let { url ->
            b.setContentIntent(activity(context, "$tag/open", Intent(Intent.ACTION_VIEW, Uri.parse(url), context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)))
        }
        try { nm(context)?.notify(tag, PushNotifications.NOTIFICATION_ID, b.build()) } catch (_: SecurityException) {}
    }

    fun chatIntent(context: Context, conv: String, account: String?): Intent =
        Intent(context, MainActivity::class.java).setAction(ACTION_OPEN_CHAT)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_CONV, conv).putExtra(EXTRA_ACCOUNT, account)

    private fun activity(context: Context, key: String, i: Intent) =
        PendingIntent.getActivity(context, key.hashCode(), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    /** `chat.message`: the conversation's recent messages, with an inline reply. */
    fun chat(context: Context, data: Map<String, String>) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val conv = data["conv"]?.takeIf { it.isNotBlank() } ?: return PushNotifications.show(context, data)
        val tag = PushNotifications.tagFor(data)
        val nm = nm(context) ?: return
        val title = data["title"] ?: "New message"
        val body = data["body"].orEmpty()
        // keep adding to the conversation's notification while it is unread
        val prior = nm.activeNotifications.firstOrNull { it.tag == tag }?.notification?.let { NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(it) }
        val sender = title.substringBefore(" in ")
        // Android shows an inline reply under this person, so it needs the picture too.
        val me = Person.Builder().setName("You").setIcon(picture(context, conv) { it.optString("email").equals(data["account"], ignoreCase = true) }).build()
        val style = (prior ?: NotificationCompat.MessagingStyle(me)).also { s ->
            if (title.contains(" in ")) { s.conversationTitle = title.substringAfter(" in "); s.isGroupConversation = true }
            s.addMessage(body, System.currentTimeMillis(), Person.Builder().setName(sender).setIcon(picture(context, conv) { it.optString("name").ifBlank { it.optString("email") } == sender }).build())
        }
        val reply = RemoteInput.Builder(PushActionReceiver.KEY_REPLY).setLabel("Reply").build()
        val replyPi = PushActionReceiver.replyIntent(context, tag, data["account"], conv)
        val b = NotificationCompat.Builder(context, CHAT_CHANNEL)
            .setSmallIcon(`in`.devh.mail.core.data.R.drawable.ic_notification_mail)
            .setStyle(style)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setContentIntent(activity(context, "$tag/open", chatIntent(context, conv, data["account"])))
            .addAction(NotificationCompat.Action.Builder(0, "Reply", replyPi).addRemoteInput(reply).setAllowGeneratedReplies(true).build())
        try { nm.notify(tag, PushNotifications.NOTIFICATION_ID, b.build()) } catch (_: SecurityException) {}
    }

    /**
     * A member's devh picture as a round icon, or null to leave Android's initial. The push names
     * people only, so their id comes from the conversation list the app last saved.
     */
    private fun picture(context: Context, conv: String, isThem: (org.json.JSONObject) -> Boolean): IconCompat? = runCatching {
        val id = java.io.File(context.cacheDir, "lists").walkTopDown().filter { it.isFile }
            .mapNotNull { f -> runCatching { org.json.JSONArray(f.readText()) }.getOrNull() }
            .firstNotNullOfOrNull { memberSub(it, conv, isThem) } ?: return null
        val url = `in`.devh.mail.ui.design.DevhProfiles.avatarBySub(id) ?: return null
        val request = coil.request.ImageRequest.Builder(context).data(url).size(128).allowHardware(false)
            .transformations(coil.transform.CircleCropTransformation()).build()
        val result = runBlocking { withTimeoutOrNull(4_000) { context.imageLoader.execute(request) } }
        val bitmap = (result?.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap ?: return null
        IconCompat.createWithBitmap(bitmap)
    }.getOrNull()

    private fun memberSub(convs: org.json.JSONArray, conv: String, isThem: (org.json.JSONObject) -> Boolean): String? {
        for (i in 0 until convs.length()) {
            val c = convs.optJSONObject(i)?.takeIf { it.optString("id") == conv } ?: continue
            val members = c.optJSONArray("members") ?: continue
            for (j in 0 until members.length()) {
                val m = members.optJSONObject(j) ?: continue
                if (isThem(m)) return m.optString("sub").ifBlank { null }
            }
        }
        return null
    }
}

/** Push booleans arrive as "1"/"0". */
internal fun flag(v: String?) = v == "1" || v == "true"
