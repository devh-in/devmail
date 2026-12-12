package `in`.devh.mail.push

import `in`.devh.mail.core.model.Brand

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import android.util.Log
import android.widget.Toast
import `in`.devh.mail.core.data.auth.AccountManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/**
 * Buttons on devh push notifications: copy a sign-in code, or make the action's background
 * call with the account's devh token. Calls go only to https devh.in hosts.
 */
@AndroidEntryPoint
class PushActionReceiver : BroadcastReceiver() {

    @Inject lateinit var accountManager: AccountManager
    @Inject lateinit var pushManager: PushNotificationManagerImpl

    override fun onReceive(context: Context, intent: Intent) {
        val tag = intent.getStringExtra(EXTRA_TAG) ?: return
        when (intent.action) {
            ACTION_COPY -> {
                val code = intent.getStringExtra(EXTRA_OTP) ?: return
                copyCode(context, code)
                PushNotifications.dismiss(context, tag)
            }
            ACTION_REPLY -> {
                val text = androidx.core.app.RemoteInput.getResultsFromIntent(intent)?.getCharSequence(KEY_REPLY)?.toString()?.trim()
                val conv = intent.getStringExtra(EXTRA_CONV)
                if (text.isNullOrEmpty() || conv == null) return
                val pending = goAsync()
                val appContext = context.applicationContext
                val call = Intent(intent).putExtra(EXTRA_URL, "https://chat.${Brand.DOMAIN}/api/convs/$conv/messages").putExtra(EXTRA_METHOD, "POST")
                    .putExtra(EXTRA_BODY, JSONObject().put("body", text).toString())
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try {
                        val ok = call(call)
                        PushNotifications.dismiss(appContext, tag)
                        if (!ok) withContext(Dispatchers.Main) { Toast.makeText(appContext, "Couldn't send your reply", Toast.LENGTH_SHORT).show() }
                    } finally { pending.finish() }
                }
            }
            ACTION_CALL -> {
                val pending = goAsync()
                val appContext = context.applicationContext
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try {
                        val ok = call(intent)
                        if (ok) PushNotifications.dismiss(appContext, tag)
                        else withContext(Dispatchers.Main) {
                            Toast.makeText(appContext, "Couldn't do that, try in the app", Toast.LENGTH_SHORT).show()
                        }
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }

    private fun copyCode(context: Context, code: String) {
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
        val clip = ClipData.newPlainText("Sign-in code", code)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clip.description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
        }
        clipboard.setPrimaryClip(clip)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(context, "Code copied", Toast.LENGTH_SHORT).show()
        }
    }

    private suspend fun call(intent: Intent): Boolean {
        val url = intent.getStringExtra(EXTRA_URL) ?: return false
        if (!isDevhUrl(url)) {
            Log.w(TAG, "Refusing action to a non-devh host")
            return false
        }
        val method = (intent.getStringExtra(EXTRA_METHOD) ?: "POST").uppercase()
        val email = intent.getStringExtra(EXTRA_ACCOUNT)
        val account = accountManager.getAccounts().firstOrNull { email != null && it.email.equals(email, ignoreCase = true) }
        val token = account?.let { pushManager.devhAccessToken(it) } ?: run {
            Log.w(TAG, "No devh token for push action")
            return false
        }
        val body = intent.getStringExtra(EXTRA_BODY)
        val headers = intent.getStringExtra(EXTRA_HEADERS)?.let { runCatching { JSONObject(it) }.getOrNull() }
        return try {
            val contentType = headers?.optString("Content-Type")?.takeIf { it.isNotBlank() } ?: "application/json; charset=utf-8"
            val requestBody = when {
                method == "GET" || method == "HEAD" -> null
                else -> (body ?: "").toRequestBody(contentType.toMediaType())
            }
            val request = Request.Builder()
                .url(url)
                .method(method, requestBody)
                .apply {
                    headers?.let { h ->
                        h.keys().forEach { key ->
                            if (!key.equals("Authorization", ignoreCase = true)) header(key, h.optString(key))
                        }
                    }
                    header("Authorization", "Bearer $token")
                }
                .build()
            client.newCall(request).execute().use { it.isSuccessful }.also {
                if (!it) Log.w(TAG, "Push action call failed")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Push action call failed", e)
            false
        }
    }

    companion object {
        private const val TAG = "PushAction"
        private const val ACTION_COPY = "in.devh.mail.push.COPY_CODE"
        private const val ACTION_CALL = "in.devh.mail.push.CALL"
        private const val ACTION_REPLY = "in.devh.mail.push.REPLY"
        private const val EXTRA_CONV = "conv"
        const val KEY_REPLY = "reply"
        private const val EXTRA_TAG = "tag"
        private const val EXTRA_OTP = "otp"
        private const val EXTRA_ACCOUNT = "account"
        private const val EXTRA_METHOD = "method"
        private const val EXTRA_URL = "url"
        private const val EXTRA_BODY = "body"
        private const val EXTRA_HEADERS = "headers"

        private val client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()

        fun isDevhUrl(url: String): Boolean {
            val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
            val host = uri.host?.lowercase() ?: return false
            return uri.scheme == "https" && (host == "${Brand.DOMAIN}" || host.endsWith(".${Brand.DOMAIN}"))
        }

        fun copyIntent(context: Context, tag: String, otp: String): PendingIntent {
            val intent = Intent(context, PushActionReceiver::class.java)
                .setAction(ACTION_COPY)
                .putExtra(EXTRA_TAG, tag)
                .putExtra(EXTRA_OTP, otp)
            return PendingIntent.getBroadcast(context, "$tag/copy".hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }

        /** Inline reply to a chat conversation. Mutable: the reply text is filled in by the system. */
        fun replyIntent(context: Context, tag: String, account: String?, conv: String): PendingIntent {
            val intent = Intent(context, PushActionReceiver::class.java).setAction(ACTION_REPLY)
                .putExtra(EXTRA_TAG, tag).putExtra(EXTRA_ACCOUNT, account).putExtra(EXTRA_CONV, conv)
            return PendingIntent.getBroadcast(context, "$tag/reply".hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
        }

        /** A background-call action; null when its url isn't an https devh.in address. */
        fun callIntent(context: Context, tag: String, account: String?, action: JSONObject): PendingIntent? {
            val url = action.optString("url").takeIf { isDevhUrl(it) } ?: return null
            val body = action.opt("body")?.takeIf { it != JSONObject.NULL }?.toString()
            val intent = Intent(context, PushActionReceiver::class.java)
                .setAction(ACTION_CALL)
                .putExtra(EXTRA_TAG, tag)
                .putExtra(EXTRA_ACCOUNT, account)
                .putExtra(EXTRA_METHOD, action.optString("method").ifBlank { "POST" })
                .putExtra(EXTRA_URL, url)
                .putExtra(EXTRA_BODY, body)
                .putExtra(EXTRA_HEADERS, action.optJSONObject("headers")?.toString())
            return PendingIntent.getBroadcast(context, "$tag/${action.optString("id")}".hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
    }
}
