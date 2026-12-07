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
 * Receives the backend's "new mail" push and runs an expedited sync, which posts our own
 * notification. (A push with a notification payload is shown by the system while the app is
 * in the background; MailDeepLinks handles its tap.)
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
        val email = message.data["email"] ?: message.data["account"]
        Log.i(TAG, "Push received for ${email ?: "unknown account"}")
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
