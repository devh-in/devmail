package com.shrivatsav.monomail.push

import com.shrivatsav.monomail.BuildConfig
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
 * Talks to the Devmail push relay (see /backend). The relay only ever learns
 * "this FCM token wants a wake-up when mail arrives for this address".
 */
@Singleton
class PushBackendClient @Inject constructor() {
    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    val isConfigured: Boolean
        get() = BuildConfig.PUSH_BACKEND_URL.isNotBlank() && BuildConfig.PUSH_REGISTER_KEY.isNotBlank()

    suspend fun registerDevice(email: String, fcmToken: String, installationId: String): Result<Unit> =
        post("/register", JSONObject().apply {
            put("email", email)
            put("fcmToken", fcmToken)
            put("installationId", installationId)
        })

    suspend fun unregisterDevice(email: String, installationId: String): Result<Unit> =
        post("/unregister", JSONObject().apply {
            put("email", email)
            put("installationId", installationId)
        })

    private suspend fun post(path: String, json: JSONObject): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext Result.failure(IllegalStateException("Push relay is not configured"))
        try {
            val request = Request.Builder()
                .url(BuildConfig.PUSH_BACKEND_URL.trimEnd('/') + path)
                .addHeader("X-Register-Key", BuildConfig.PUSH_REGISTER_KEY)
                .post(json.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            okHttpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) Result.success(Unit)
                else Result.failure(Exception("Push relay returned ${response.code}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
