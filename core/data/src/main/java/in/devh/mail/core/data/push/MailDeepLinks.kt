package `in`.devh.mail.core.data.push

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Where a notification tap should land. Our own notifications carry [EXTRA_ACCOUNT_ID] and
 * [EXTRA_THREAD_ID]; a notification shown by the system from an FCM push carries the push's
 * data keys as extras instead (an address and a thread id or Message-ID).
 */
object MailDeepLinks {
    const val EXTRA_ACCOUNT_ID = "devmail.accountId"
    const val EXTRA_THREAD_ID = "devmail.threadId"

    private val EMAIL_KEYS = listOf("email", "account")
    private val THREAD_KEYS = listOf("threadId", "thread_id")
    private val MESSAGE_ID_KEYS = listOf("messageId", "message_id")

    data class Target(
        val accountId: String? = null,
        val email: String? = null,
        val threadId: String? = null,
        val messageId: String? = null
    )

    val pending = MutableStateFlow<Target?>(null)

    fun fromIntent(intent: Intent?): Target? {
        val extras = intent?.extras ?: return null
        fun first(keys: List<String>) = keys.firstNotNullOfOrNull { key ->
            extras.getString(key)?.takeIf { it.isNotBlank() }
        }
        val target = Target(
            accountId = first(listOf(EXTRA_ACCOUNT_ID)),
            email = first(EMAIL_KEYS),
            threadId = first(listOf(EXTRA_THREAD_ID) + THREAD_KEYS),
            messageId = first(MESSAGE_ID_KEYS)
        )
        return target.takeIf { it.accountId != null || it.email != null }
    }

    fun openIntent(context: Context, accountId: String, threadId: String?): Intent =
        (context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent()).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra(EXTRA_ACCOUNT_ID, accountId)
            if (threadId != null) putExtra(EXTRA_THREAD_ID, threadId)
        }
}
