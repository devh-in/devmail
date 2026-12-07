package `in`.devh.mail.push

import `in`.devh.mail.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sends this device's FCM token to the devh push backend, which sends the notifications.
 * Endpoints come from secrets.properties: PUSH_BACKEND_URL (register, required) and
 * PUSH_UNREGISTER_URL (optional). Requests carry the account's devh access token when there is one.
 */
@Singleton
class PushBackendClient @Inject constructor() {
    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    val isConfigured: Boolean
        get() = BuildConfig.PUSH_BACKEND_URL.isNotBlank()

    suspend fun registerDevice(email: String, fcmToken: String, deviceId: String, accessToken: String?): Result<Unit> =
        post(BuildConfig.PUSH_BACKEND_URL, accessToken, JSONObject().apply {
            put("email", email)
            put("fcmToken", fcmToken)
            put("deviceId", deviceId)
            put("platform", PLATFORM)
        })

    suspend fun unregisterDevice(email: String, deviceId: String, accessToken: String?): Result<Unit> {
        val url = BuildConfig.PUSH_UNREGISTER_URL
        if (url.isBlank()) return Result.success(Unit)
        return post(url, accessToken, JSONObject().apply {
            put("email", email)
            put("deviceId", deviceId)
            put("platform", PLATFORM)
        })
    }

    private suspend fun post(url: String, accessToken: String?, json: JSONObject): Result<Unit> = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext Result.failure(IllegalStateException("Push backend is not configured"))
        try {
            val request = Request.Builder()
                .url(url)
                .apply { if (!accessToken.isNullOrBlank()) addHeader("Authorization", "Bearer $accessToken") }
                .post(json.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            okHttpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) Result.success(Unit)
                else Result.failure(Exception("Push backend returned ${response.code}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private companion object {
        const val PLATFORM = "android"
    }
}
