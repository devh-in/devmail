package `in`.devh.mail.push

import android.os.Build
import `in`.devh.mail.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Talks to the devh push backend (push.devh.in), which sends the notifications.
 *  - POST /v1/devices (Bearer devh token): register this device's FCM token for an account.
 *  - POST /v1/devices/unregister (no auth): drop the token for one account, or all without email.
 * Registrations not refreshed for 60 days are dropped, so the app re-registers on every start.
 */
@Singleton
class PushBackendClient @Inject constructor() {
    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val baseUrl: String get() = BuildConfig.PUSH_BACKEND_URL.trimEnd('/')

    val isConfigured: Boolean
        get() = baseUrl.isNotBlank()

    suspend fun registerDevice(email: String, fcmToken: String, deviceId: String, accessToken: String): Result<Unit> =
        post("$baseUrl/v1/devices", accessToken, JSONObject().apply {
            put("fcmToken", fcmToken)
            put("deviceId", deviceId)
            put("platform", PLATFORM)
            put("email", email)
            put("app", BuildConfig.APPLICATION_ID)
            put("appVersion", BuildConfig.VERSION_NAME)
            put("model", "${Build.MANUFACTURER} ${Build.MODEL}".trim())
            put("locale", Locale.getDefault().toLanguageTag())
        })

    /** No auth needed; [email] null drops every account on this phone. */
    suspend fun unregisterDevice(fcmToken: String, email: String?): Result<Unit> =
        post("$baseUrl/v1/devices/unregister", null, JSONObject().apply {
            put("fcmToken", fcmToken)
            if (email != null) put("email", email)
        })

    private suspend fun post(url: String, accessToken: String?, json: JSONObject): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext Result.failure(IllegalStateException("Push backend is not configured"))
        try {
            val request = Request.Builder()
                .url(url)
                .apply { if (!accessToken.isNullOrBlank()) addHeader("Authorization", "Bearer $accessToken") }
                .post(json.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            okHttpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) Result.success(Unit)
                else Result.failure(Exception("Push backend returned ${response.code}: ${errorCode(response.body?.string())}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** The backend answers errors as {"error":"code"}. */
    private fun errorCode(body: String?): String =
        body?.let { runCatching { JSONObject(it).optString("error") }.getOrNull() }?.takeIf { it.isNotEmpty() } ?: "unknown"

    private companion object {
        const val PLATFORM = "android"
    }
}
