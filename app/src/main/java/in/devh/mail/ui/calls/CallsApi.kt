package `in`.devh.mail.ui.calls

import android.webkit.CookieManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

const val CALLS_BASE = "https://calls.devh.in"

class CallsAuthException : Exception("Sign in required")

data class CallsMe(val sub: String, val name: String, val email: String)
data class CallsRoom(val id: String, val code: String, val title: String, val live: Int, val members: Int, val description: String)

/** Shares the WebView cookie store, so the one-time sign-in covers REST and the call socket. */
private object WebViewCookieJar : CookieJar {
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val cm = CookieManager.getInstance()
        cookies.forEach { cm.setCookie(url.toString(), it.toString()) }
        cm.flush()
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val raw = CookieManager.getInstance().getCookie(url.toString()) ?: return emptyList()
        return raw.split(";").mapNotNull { Cookie.parse(url, it.trim()) }
    }
}

object CallsApi {
    val http: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(WebViewCookieJar)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    @Volatile var sub: String = ""

    fun hasSession(): Boolean = CookieManager.getInstance().getCookie(CALLS_BASE)?.isNotBlank() == true

    private fun builder(path: String) = Request.Builder().url(CALLS_BASE + path).apply {
        if (sub.isNotEmpty()) header("X-Devh-Sub", sub)
    }

    private suspend fun call(req: Request): Pair<Int, JSONObject?> = withContext(Dispatchers.IO) {
        http.newCall(req).execute().use { r ->
            val text = r.body?.string().orEmpty()
            if (r.code == 401) throw CallsAuthException()
            val json = runCatching { JSONObject(text) }.getOrNull()
            r.code to json
        }
    }

    private suspend fun callArray(req: Request): JSONArray = withContext(Dispatchers.IO) {
        http.newCall(req).execute().use { r ->
            if (r.code == 401) throw CallsAuthException()
            if (!r.isSuccessful) error("HTTP ${r.code}")
            JSONArray(r.body?.string().orEmpty())
        }
    }

    suspend fun me(): CallsMe {
        withContext(Dispatchers.IO) {
            runCatching { http.newCall(Request.Builder().url("$CALLS_BASE/auth/sync").post(ByteArray(0).toRequestBody()).build()).execute().close() }
        }
        val (code, json) = call(builder("/api/me").build())
        if (code !in 200..299 || json == null) error("HTTP $code")
        val me = CallsMe(
            sub = json.optString("sub"),
            name = json.optString("name").ifBlank { json.optString("email") },
            email = json.optString("email")
        )
        sub = me.sub
        return me
    }

    suspend fun rooms(): List<CallsRoom> {
        val arr = callArray(builder("/api/rooms").build())
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.map { o ->
            CallsRoom(
                id = o.optString("id"),
                code = o.optString("code"),
                title = o.optString("title").ifBlank { "Room" },
                live = o.optInt("live"),
                members = o.optInt("members").takeIf { o.has("members") && o.opt("members") !is JSONArray }
                    ?: (o.optJSONArray("members")?.length() ?: 0),
                description = o.optString("description")
            )
        }
    }

    /** Room title for a meeting code, or throws if you can't join it. */
    suspend fun joinInfo(code: String): String {
        val (status, json) = call(builder("/api/join/${java.net.URLEncoder.encode(code, "UTF-8")}").build())
        if (status == 404 || status == 403) error("You can't join this call. Check the meeting ID or ask the host to add you.")
        if (status !in 200..299 || json == null) error("HTTP $status")
        return json.optJSONObject("room")?.optString("title").orEmpty().ifBlank { "Call" }
    }

    fun signOutLocal() {
        val cm = CookieManager.getInstance()
        cm.removeAllCookies(null)
        cm.flush()
        sub = ""
    }

    val JSON = "application/json".toMediaType()
}
