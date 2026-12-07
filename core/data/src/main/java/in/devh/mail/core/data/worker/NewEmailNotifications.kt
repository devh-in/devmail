package `in`.devh.mail.core.data.worker

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import androidx.core.text.HtmlCompat
import `in`.devh.mail.core.data.auth.UserProfile
import `in`.devh.mail.core.data.settings.NotificationPreview
import `in`.devh.mail.core.data.settings.NotificationProfile
import `in`.devh.mail.core.data.util.canPostNotifications

private const val TAG = "NewEmailNotification"


/**
 * Posts the new-email notification for [thread] on [accountId]'s channel,
 * including only the quick actions the user enabled in settings.
 * Used by [EmailSyncWorker] and the Settings "test notification" button.
 */
fun showNewEmailNotification(
    context: Context,
    account: UserProfile,
    thread: `in`.devh.mail.data.model.EmailThread,
    notificationId: Int,
    quickActions: Set<String>,
    profile: NotificationProfile
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
        != PackageManager.PERMISSION_GRANTED
    ) {
        Log.e(TAG, "POST_NOTIFICATIONS permission not granted! Aborting notification display.")
        return
    }
    NotificationChannelManager.ensureNewEmailChannel(context, account, profile)

    // A tap opens this thread; the request code keeps each thread's PendingIntent distinct.
    val openPendingIntent = PendingIntent.getActivity(
        context, notificationId, `in`.devh.mail.core.data.push.MailDeepLinks.openIntent(context, account.id, thread.threadId),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val replyPendingIntent = NotificationActionReceiver.createReplyPendingIntent(
        context = context,
        params = NotificationActionReceiver.ReplyParams(
            accountId = account.id,
            threadId = thread.threadId,
            messageId = thread.latestMessageId,
            subject = thread.subject,
            fromEmail = thread.fromEmail,
            fromName = thread.from,
            notificationId = notificationId
        )
    )
    val replyRemoteInput = RemoteInput.Builder(NotificationActionReceiver.KEY_TEXT_REPLY)
        .setLabel("Reply")
        .build()
    val replyAction = NotificationCompat.Action.Builder(
        android.R.drawable.ic_menu_send, "Reply", replyPendingIntent
    ).addRemoteInput(replyRemoteInput).build()

    val archivePendingIntent = NotificationActionReceiver.createArchivePendingIntent(
        context = context,
        accountId = account.id,
        threadId = thread.threadId,
        notificationId = notificationId
    )
    val archiveAction = NotificationCompat.Action.Builder(
        android.R.drawable.ic_menu_edit, "Archive", archivePendingIntent
    ).build()

    val deletePendingIntent = NotificationActionReceiver.createDeletePendingIntent(
        context = context,
        accountId = account.id,
        threadId = thread.threadId,
        notificationId = notificationId
    )
    val deleteAction = NotificationCompat.Action.Builder(
        android.R.drawable.ic_menu_delete, "Trash", deletePendingIntent
    ).build()

    val markReadPendingIntent = NotificationActionReceiver.createMarkReadPendingIntent(
        context = context,
        accountId = account.id,
        threadId = thread.threadId,
        notificationId = notificationId
    )
    val markReadAction = NotificationCompat.Action.Builder(
        android.R.drawable.ic_menu_view, "Mark read", markReadPendingIntent
    ).build()

    val snoozePendingIntent = NotificationActionReceiver.createSnoozePendingIntent(
        context = context,
        accountId = account.id,
        threadId = thread.threadId,
        notificationId = notificationId
    )
    val snoozeAction = NotificationCompat.Action.Builder(
        android.R.drawable.ic_menu_recent_history, "Snooze", snoozePendingIntent
    ).build()

    val actions = listOf(
        "reply" to replyAction,
        "read" to markReadAction,
        "archive" to archiveAction,
        "delete" to deleteAction,
        "snooze" to snoozeAction
    ).filter { it.first == "read" || it.first in quickActions }.map { it.second }

    val cleanSnippet = thread.snippet.replace(Regex("\\bOn\\s+[A-Z][a-z]{2},.*?wrote:.*"), "").trim()
    val channelId = NotificationChannelManager.channelIdFor(account.id, profile)
    val builder = NotificationCompat.Builder(context, channelId)
        .setSmallIcon(`in`.devh.mail.core.data.R.drawable.ic_notification_mail)
        .setContentTitle(thread.from)
        .setContentText(thread.subject)
        .setStyle(
            NotificationCompat.BigTextStyle()
                .setBigContentTitle(thread.from)
                .bigText(HtmlCompat.fromHtml("<b>" + thread.subject + "</b><br>" + cleanSnippet, HtmlCompat.FROM_HTML_MODE_LEGACY))
        )
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .setContentIntent(openPendingIntent)
        .setAutoCancel(true)
        .setGroup(groupKeyFor(account.id))
        .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
        .setWhen(thread.date)
        .setShowWhen(true)
        .setCategory(NotificationCompat.CATEGORY_EMAIL)
        .setVisibility(
            when (profile.preview) {
                NotificationPreview.FULL -> NotificationCompat.VISIBILITY_PUBLIC
                NotificationPreview.PRIVATE -> NotificationCompat.VISIBILITY_PRIVATE
                NotificationPreview.NONE -> NotificationCompat.VISIBILITY_SECRET
            }
        )
        .apply {
            if (!profile.badge) setBadgeIconType(NotificationCompat.BADGE_ICON_NONE)
        }
    actions.forEach(builder::addAction)

    @SuppressLint("MissingPermission")
    if (canPostNotifications(context)) {
        NotificationManagerCompat.from(context).notify(account.id, notificationId, builder.build())
        val summaryPendingIntent = PendingIntent.getActivity(
            context, summaryIdFor(account.id), `in`.devh.mail.core.data.push.MailDeepLinks.openIntent(context, account.id, null),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        postGroupSummary(context, account, profile, channelId, summaryPendingIntent)
        Log.i(TAG, "Notification successfully sent to NotificationManagerCompat (id: $notificationId)")
    }
}

internal fun groupKeyFor(accountId: String) = "devmail_group_$accountId"

/** Stable per-thread notification id, distinct from the group summary id. */
fun notificationIdFor(accountId: String, threadId: String): Int =
    (accountId + "|" + threadId).hashCode().let { if (it == summaryIdFor(accountId)) it + 1 else it }

internal fun summaryIdFor(accountId: String): Int = accountId.hashCode()

@SuppressLint("MissingPermission")
private fun postGroupSummary(
    context: Context,
    account: UserProfile,
    profile: NotificationProfile,
    channelId: String,
    openPendingIntent: PendingIntent
) {
    if (!canPostNotifications(context)) return
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
    val summaryId = summaryIdFor(account.id)
    val count = nm.activeNotifications.count {
        it.tag == account.id && it.id != summaryId && it.notification.group == groupKeyFor(account.id)
    }
    if (count == 0) return
    val summary = NotificationCompat.Builder(context, channelId)
        .setSmallIcon(`in`.devh.mail.core.data.R.drawable.ic_notification_mail)
        .setContentTitle("Devmail")
        .setContentText(if (count == 1) "1 new message" else "$count new messages")
        .setSubText(account.email)
        .setStyle(NotificationCompat.InboxStyle().setSummaryText(account.email))
        .setGroup(groupKeyFor(account.id))
        .setGroupSummary(true)
        .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
        .setContentIntent(openPendingIntent)
        .setAutoCancel(true)
        .setCategory(NotificationCompat.CATEGORY_EMAIL)
        .apply { if (!profile.badge) setBadgeIconType(NotificationCompat.BADGE_ICON_NONE) }
        .build()
    NotificationManagerCompat.from(context).notify(account.id, summaryId, summary)
}

