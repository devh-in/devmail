package `in`.devh.mail.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.app.NotificationCompat
import `in`.devh.mail.MainActivity
import `in`.devh.mail.core.data.push.MailDeepLinks
import `in`.devh.mail.core.data.util.canPostNotifications
import `in`.devh.mail.feature.calls.CallDeepLinks
import org.json.JSONArray
import org.json.JSONObject

/**
 * Builds the notifications the devh push backend sends as data-only FCM messages.
 * Every value is a string. Common keys: type, category, account, id (same id replaces),
 * title, body, url, ts; mail adds messageId etc., mail.otp adds otp; actions is a JSON array
 * as a string; dismiss="1" cancels the notification with that id.
 */
object PushNotifications {
    private const val TAG = "PushNotifications"
    const val NOTIFICATION_ID = 0x504E // all push notifications share this id; the tag tells them apart
    private const val OTP_TIMEOUT_MS = 10 * 60 * 1000L

    /** One channel per category, so each can be muted on its own in system settings. */
    private val channels = linkedMapOf(
        "otp" to Triple("devh_push_otp", "Sign-in codes", NotificationManager.IMPORTANCE_HIGH),
        "mail" to Triple("devh_push_mail", "Mail alerts", NotificationManager.IMPORTANCE_DEFAULT),
        "calls" to Triple("devh_push_calls", "Calls", NotificationManager.IMPORTANCE_HIGH),
        "calendar" to Triple("devh_push_calendar", "Calendar", NotificationManager.IMPORTANCE_DEFAULT),
        "forms" to Triple("devh_push_forms", "Forms", NotificationManager.IMPORTANCE_DEFAULT),
        "drive" to Triple("devh_push_drive", "Drive", NotificationManager.IMPORTANCE_DEFAULT),
        "security" to Triple("devh_push_security", "Security", NotificationManager.IMPORTANCE_HIGH),
        "other" to Triple("devh_push_other", "Other devh alerts", NotificationManager.IMPORTANCE_DEFAULT)
    )

    fun tagFor(data: Map<String, String>): String =
        data["id"]?.takeIf { it.isNotBlank() } ?: "${data["type"]}:${data["account"]}:${data["ts"] ?: System.currentTimeMillis()}"

    fun dismiss(context: Context, tag: String) {
        context.getSystemService(NotificationManager::class.java)?.cancel(tag, NOTIFICATION_ID)
    }

    fun show(context: Context, data: Map<String, String>) {
        val title = data["title"]?.takeIf { it.isNotBlank() } ?: return
        if (!canPostNotifications(context)) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val type = data["type"].orEmpty()
        val isOtp = type == "mail.otp"
        val channelKey = if (isOtp) "otp" else data["category"]?.takeIf { it in channels } ?: "other"
        val channelId = ensureChannel(nm, channelKey)
        val tag = tagFor(data)
        val body = data["body"].orEmpty()

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(`in`.devh.mail.core.data.R.drawable.ic_notification_mail)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setCategory(categoryFor(channelKey))
        data["ts"]?.toLongOrNull()?.let { builder.setWhen(if (it < 100_000_000_000L) it * 1000 else it).setShowWhen(true) }
        data["account"]?.let { builder.setSubText(it) }
        contentIntent(context, data, tag)?.let { builder.setContentIntent(it) }

        var actionCount = 0
        if (isOtp) {
            data["otp"]?.takeIf { it.isNotBlank() }?.let { otp ->
                builder.addAction(0, "Copy code", PushActionReceiver.copyIntent(context, tag, otp))
                actionCount++
            }
            builder.setTimeoutAfter(OTP_TIMEOUT_MS)
        }
        parseActions(data["actions"]).forEach { action ->
            if (actionCount >= 3) return@forEach
            val label = action.optString("label").takeIf { it.isNotBlank() } ?: return@forEach
            val pending = when {
                action.has("open") -> linkIntent(context, action.optString("open"), "$tag/${action.optString("id")}")
                action.has("url") -> PushActionReceiver.callIntent(context, tag, data["account"], action)
                else -> null
            } ?: return@forEach
            builder.addAction(0, label, pending)
            actionCount++
        }

        try {
            nm.notify(tag, NOTIFICATION_ID, builder.build())
        } catch (e: SecurityException) {
            Log.w(TAG, "Notification permission missing", e)
        }
    }

    private fun categoryFor(channelKey: String) = when (channelKey) {
        "calls" -> NotificationCompat.CATEGORY_CALL
        "calendar" -> NotificationCompat.CATEGORY_EVENT
        "mail", "otp" -> NotificationCompat.CATEGORY_EMAIL
        "security" -> NotificationCompat.CATEGORY_ERROR
        else -> NotificationCompat.CATEGORY_MESSAGE
    }

    private fun ensureChannel(nm: NotificationManager, key: String): String {
        val (id, name, importance) = channels.getValue(key)
        if (nm.getNotificationChannel(id) == null) nm.createNotificationChannel(NotificationChannel(id, name, importance))
        return id
    }

    /** Mail opens the message in the app; anything else opens its url. */
    private fun contentIntent(context: Context, data: Map<String, String>, tag: String): PendingIntent? {
        val account = data["account"]
        if (data["category"] == "mail" && !account.isNullOrBlank()) {
            val intent = MailDeepLinks.openMessageIntent(context, account, data["messageId"]?.takeIf { it.isNotBlank() })
            return PendingIntent.getActivity(context, tag.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
        return linkIntent(context, data["url"], tag)
            ?: context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
                PendingIntent.getActivity(context, tag.hashCode(), it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            }
    }

    /**
     * devh links the app has a screen for (calls, chat, docs, events, forms, Drive, profile) open
     * in the app itself: the intent is addressed to this package, so it never depends on App Links
     * being verified. Other https links open in their app or the browser.
     */
    private fun linkIntent(context: Context, url: String?, key: String): PendingIntent? {
        val uri = url?.takeIf { it.startsWith("https://") }?.let(Uri::parse) ?: return null
        val inApp = Intent(Intent.ACTION_VIEW, uri).setPackage(context.packageName)
        val intent = if (opensInApp(url) || context.packageManager.queryIntentActivities(inApp, 0).isNotEmpty()) {
            Intent(Intent.ACTION_VIEW, uri, context, MainActivity::class.java)
        } else {
            Intent(Intent.ACTION_VIEW, uri)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(context, key.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /** Links [MainActivity] routes to a screen (see its handleCallLink). */
    fun opensInApp(url: String): Boolean =
        CallDeepLinks.isCallLink(url) ||
            `in`.devh.mail.feature.calendar.CalDeepLinks.targetOf(url) != null ||
            `in`.devh.mail.feature.forms.FormsDeepLinks.targetOf(url) != null ||
            `in`.devh.mail.feature.drive.DriveDeepLinks.targetOf(url) != null ||
            `in`.devh.mail.feature.chat.ChatLinks.convOf(url) != null ||
            `in`.devh.mail.feature.docs.DocsDeepLinks.isDocsLink(url) ||
            `in`.devh.mail.feature.profile.ProfileDeepLinks.isProfileLink(url)

    private fun parseActions(raw: String?): List<JSONObject> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { array.optJSONObject(it) }
        }.getOrElse {
            Log.w(TAG, "Bad actions payload", it)
            emptyList()
        }
    }
}
