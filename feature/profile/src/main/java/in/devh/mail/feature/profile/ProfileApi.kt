package `in`.devh.mail.feature.profile

import `in`.devh.mail.core.model.Brand

import `in`.devh.mail.feature.calls.DevhSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import okhttp3.Authenticator
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.OffsetDateTime
import java.util.concurrent.TimeUnit

const val PROFILE_BASE = "https://profile.${Brand.DOMAIN}"

class ProfileApiException(val status: Int, val code: String) : Exception(
    when (code) {
        "name_required", "bad_name" -> "Enter a name (1 to 64 characters)"
        "name_too_long" -> "That name is too long (64 characters at most)"
        "too_large", "payload_too_large", "http_413" -> "That picture is too big (8 MB at most)"
        "bad_image", "unsupported_media_type", "http_415" -> "That file isn't a picture we can use"
        "not_found", "http_404" -> "The profile service isn't available yet"
        "unauthorized", "http_401" -> "Sign in again to change your profile"
        else -> code.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
)

/** The account's profile, as profile.devh.in `/api/me` gives it. */
data class Me(val sub: String, val email: String, val name: String, val avatar: String?)

/** A browser or app install signed in to the account. */
data class Device(
    val id: String, val kind: String, val label: String, val client: String, val userAgent: String,
    val ip: String, val created: Instant?, val lastSeen: Instant?, val current: Boolean,
)

/** What the profile screen needs from profile.devh.in. */
interface ProfileBackend {
    suspend fun me(): Me
    suspend fun setName(name: String): Me
    /** Uploads [bytes] as the picture; [progress] gets 0..1 as it is sent. */
    suspend fun uploadAvatar(bytes: ByteArray, mime: String, progress: (Float) -> Unit): Me
    suspend fun deleteAvatar(): Me
    suspend fun devices(): List<Device>
    suspend fun revoke(id: String)
}

private fun time(s: String?): Instant? = s?.takeIf { it.isNotBlank() && it != "null" }?.let { runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() }
private fun JSONObject.str(k: String) = optString(k).takeIf { it.isNotEmpty() && it != "null" }

internal fun meOf(o: JSONObject) = Me(
    sub = o.optString("sub"), email = o.optString("email"),
    name = o.str("name") ?: o.optString("email"), avatar = o.str("avatar"),
)

internal fun deviceOf(o: JSONObject) = Device(
    id = o.optString("id"), kind = o.optString("kind", "app"), label = o.str("label") ?: "", client = o.str("client") ?: "",
    userAgent = o.str("user_agent") ?: "", ip = o.str("ip") ?: "", created = time(o.str("created")), lastSeen = time(o.str("last_seen")),
    current = o.optBoolean("current"),
)

/** profile.devh.in with the account's devh token (refreshed on 401, like Calendar and Drive). */
class ProfileApi(val session: DevhSession) : ProfileBackend {
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).writeTimeout(60, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            chain.proceed(chain.request().newBuilder().header("Authorization", "Bearer " + runBlocking { session.accessToken() }).build())
        }
        .authenticator(Authenticator { _, response ->
            if (response.priorResponse != null) return@Authenticator null
            val stale = response.request.header("Authorization")?.removePrefix("Bearer ")
            val fresh = runCatching { runBlocking { session.refreshAfterUnauthorized(stale) } }.getOrNull() ?: return@Authenticator null
            response.request.newBuilder().header("Authorization", "Bearer $fresh").build()
        })
        .build()

    private suspend fun call(method: String, path: String, body: RequestBody? = null): String = withContext(Dispatchers.IO) {
        val rb = Request.Builder().url(PROFILE_BASE + path)
        when (method) {
            "GET" -> rb.get()
            "DELETE" -> rb.delete()
            else -> rb.method(method, body ?: "{}".toRequestBody(JSON))
        }
        http.newCall(rb.build()).execute().use { r ->
            val text = r.body?.string().orEmpty()
            if (!r.isSuccessful) throw ProfileApiException(r.code, runCatching { JSONObject(text).optString("error") }.getOrDefault("").ifBlank { "http_${r.code}" })
            text
        }
    }

    override suspend fun me(): Me = meOf(JSONObject(call("GET", "/api/me")))

    override suspend fun setName(name: String): Me =
        meOf(JSONObject(call("PATCH", "/api/me", JSONObject().put("name", name.trim()).toString().toRequestBody(JSON))))

    override suspend fun uploadAvatar(bytes: ByteArray, mime: String, progress: (Float) -> Unit): Me =
        meOf(JSONObject(call("PUT", "/api/me/avatar", ProgressBody(bytes, mime.toMediaType(), progress))))

    override suspend fun deleteAvatar(): Me {
        val text = call("DELETE", "/api/me/avatar")
        // The contract gives the full object; a bare 204 is fine too.
        return if (text.isBlank()) me() else meOf(JSONObject(text))
    }

    override suspend fun devices(): List<Device> {
        val a = JSONArray(call("GET", "/api/me/devices"))
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map(::deviceOf)
    }

    override suspend fun revoke(id: String) { call("DELETE", "/api/me/devices/${android.net.Uri.encode(id)}") }

    private class ProgressBody(val bytes: ByteArray, val type: MediaType, val progress: (Float) -> Unit) : RequestBody() {
        override fun contentType() = type
        override fun contentLength() = bytes.size.toLong()
        override fun writeTo(sink: BufferedSink) {
            val chunk = 16 * 1024
            var sent = 0
            while (sent < bytes.size) {
                val n = minOf(chunk, bytes.size - sent)
                sink.write(bytes, sent, n)
                sent += n
                progress(sent.toFloat() / bytes.size)
            }
        }
    }

    companion object { private val JSON = "application/json".toMediaType() }
}

/**
 * Stand-in for profile.devh.in, for checking the screen before the service is live. Used only
 * in debuggable builds when `files/profile_fake` exists in the app's data directory.
 */
class FakeProfileBackend(private val email: String) : ProfileBackend {
    private var me = Me(email.substringBefore('@'), email, email.substringBefore('@').replaceFirstChar { it.uppercase() }, null)
    private val list = mutableListOf(
        Device("app-1", "app", "Pixel 8", "devh Mail for Android", "okhttp", "10.0.2.2", Instant.now().minusSeconds(86_400 * 3), Instant.now(), true),
        Device("web-1", "browser", "Firefox on Linux", "mail.${Brand.DOMAIN}, chat.${Brand.DOMAIN}", "Mozilla/5.0", "203.0.113.5", Instant.now().minusSeconds(86_400 * 20), Instant.now().minusSeconds(3 * 3600), false),
        Device("web-2", "browser", "Safari on iPhone", "calls.${Brand.DOMAIN}", "Mozilla/5.0", "198.51.100.7", Instant.now().minusSeconds(86_400 * 40), Instant.now().minusSeconds(86_400 * 6), false),
    )
    private suspend fun pause() = kotlinx.coroutines.delay(400)
    override suspend fun me(): Me { pause(); return me }
    override suspend fun setName(name: String): Me {
        pause(); val n = name.trim()
        if (n.isEmpty() || n.length > 64) throw ProfileApiException(400, "bad_name")
        me = me.copy(name = n); return me
    }
    override suspend fun uploadAvatar(bytes: ByteArray, mime: String, progress: (Float) -> Unit): Me {
        for (i in 1..20) { kotlinx.coroutines.delay(60); progress(i / 20f) }
        me = me.copy(avatar = "https://picsum.photos/seed/${me.sub}${System.currentTimeMillis() % 1000}/256"); return me
    }
    override suspend fun deleteAvatar(): Me { pause(); me = me.copy(avatar = null); return me }
    override suspend fun devices(): List<Device> { pause(); return list.toList() }
    override suspend fun revoke(id: String) { pause(); list.removeAll { it.id == id } }
}
