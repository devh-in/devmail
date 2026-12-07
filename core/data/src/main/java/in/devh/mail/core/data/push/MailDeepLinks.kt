package `in`.devh.mail.core.data.push

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Where a notification tap should land: an account, and a thread ([EXTRA_THREAD_ID], the app's
 * own id) or a message ([EXTRA_MESSAGE_ID], its Message-ID, as devh push sends it).
 */
object MailDeepLinks {
    const val EXTRA_ACCOUNT_ID = "devmail.accountId"
    const val EXTRA_THREAD_ID = "devmail.threadId"
    const val EXTRA_EMAIL = "devmail.email"
    const val EXTRA_MESSAGE_ID = "devmail.messageId"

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
            email = first(listOf(EXTRA_EMAIL)),
            threadId = first(listOf(EXTRA_THREAD_ID)),
            messageId = first(listOf(EXTRA_MESSAGE_ID))
        )
        return target.takeIf { it.accountId != null || it.email != null }
    }

    fun openIntent(context: Context, accountId: String, threadId: String?): Intent =
        (context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent()).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra(EXTRA_ACCOUNT_ID, accountId)
            if (threadId != null) putExtra(EXTRA_THREAD_ID, threadId)
        }

    /** Open a message named by a push: account address and Message-ID. */
    fun openMessageIntent(context: Context, email: String, messageId: String?): Intent =
        (context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent()).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra(EXTRA_EMAIL, email)
            if (messageId != null) putExtra(EXTRA_MESSAGE_ID, messageId)
        }
}
