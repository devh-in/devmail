package `in`.devh.mail.push

import android.util.Log
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import `in`.devh.mail.core.data.auth.AccountManager
import `in`.devh.mail.core.data.push.PushNotificationManager
import `in`.devh.mail.core.data.worker.EmailSyncWorker
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Receives the devh push backend's data-only messages (see [PushNotifications] for the keys).
 * New mail runs an expedited sync, which posts our own notification; sign-in codes and the
 * other categories are shown straight from the message.
 */
@AndroidEntryPoint
class FcmMessagingService : FirebaseMessagingService() {

    @Inject lateinit var pushNotificationManager: PushNotificationManager
    @Inject lateinit var accountManager: AccountManager

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        CoroutineScope(Dispatchers.IO).launch { pushNotificationManager.onTokenRefresh(token) }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        val type = data["type"].orEmpty()
        Log.i(TAG, "Push received: ${type.ifEmpty { "untyped" }}")

        // dismiss="1": cancel the notification with this id, show nothing.
        if (data["dismiss"] == "1") {
            data["id"]?.takeIf { it.isNotBlank() }?.let { IncomingCalls.stop(applicationContext, it) }
            return
        }

        when {
            // A sign-in code: show it now with a Copy button; it expires after 10 minutes.
            type == "mail.otp" -> PushNotifications.show(applicationContext, data)
            // Someone is calling: ring like a phone call.
            type == "call.ring" -> IncomingCalls.ring(applicationContext, data)
            type == "call.missed" -> IncomingCalls.missed(applicationContext, data)
            // Chat: skip it while that conversation is open on screen.
            type == "chat.message" -> if (!`in`.devh.mail.feature.chat.ChatState.foreground || `in`.devh.mail.feature.chat.ChatState.openConv.value != data["conv"]) IncomingCalls.chat(applicationContext, data)
            // New mail or a reply: sync, and the sync posts our own mail notification
            // (with reply, archive and the rest), so it isn't shown twice.
            type.startsWith("mail.") || (type.isEmpty() && data["category"].let { it == null || it == "mail" }) -> syncAccounts(data["account"] ?: data["email"])
            // Calls, calendar, forms, drive, security: show what the backend sent.
            else -> PushNotifications.show(applicationContext, data)
        }
    }

    private fun syncAccounts(email: String?) {
        CoroutineScope(Dispatchers.IO).launch {
            val accounts = accountManager.getAccounts()
            // Match the mailbox the push named; if it is missing, sync every account.
            val targets = accounts.filter { email == null || it.email.equals(email, ignoreCase = true) }
                .ifEmpty { accounts }
            targets.forEach { enqueueSync(it.id) }
        }
    }

    private fun enqueueSync(accountId: String) {
        val request = OneTimeWorkRequestBuilder<EmailSyncWorker>()
            .setInputData(Data.Builder().putString(EmailSyncWorker.KEY_ACCOUNT_ID, accountId).build())
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(applicationContext)
            .enqueueUniqueWork("push_sync_$accountId", ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    private companion object {
        const val TAG = "FcmService"
    }
}
