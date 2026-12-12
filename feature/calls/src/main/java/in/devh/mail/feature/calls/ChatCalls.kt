package `in`.devh.mail.feature.calls

import `in`.devh.mail.core.model.Brand

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

const val CHAT_BASE = "https://chat.${Brand.DOMAIN}"

/** Calls that belong to a chat conversation: devh Chat makes the room and rings everyone. */
object ChatCalls {
    private val http by lazy { OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build() }

    /** Rings the conversation's people (or joins the call already on). Returns the call's code. */
    suspend fun place(session: DevhSession, conv: String, video: Boolean): String = withContext(Dispatchers.IO) {
        var token = session.accessToken()
        repeat(2) { attempt ->
            val req = Request.Builder().url("$CHAT_BASE/api/convs/$conv/call")
                .header("Authorization", "Bearer $token")
                .post(JSONObject().put("video", video).toString().toRequestBody("application/json".toMediaType())).build()
            http.newCall(req).execute().use { r ->
                if (r.code == 401 && attempt == 0) { token = session.refreshAfterUnauthorized(token); return@repeat }
                val text = r.body?.string().orEmpty()
                if (!r.isSuccessful) throw CallsApiException(r.code, runCatching { JSONObject(text).optString("error") }.getOrDefault("").ifBlank { "Couldn't start the call" })
                return@withContext JSONObject(text).getString("code")
            }
        }
        throw CallsApiException(401, "Sign in required")
    }
}
