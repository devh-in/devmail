package `in`.devh.mail.feature.chat

import `in`.devh.mail.feature.calls.CHAT_BASE
import `in`.devh.mail.feature.calls.DevhSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import okhttp3.Authenticator
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.time.OffsetDateTime
import java.util.concurrent.TimeUnit

class ChatApiException(val status: Int, val code: String) : Exception(
    when (code) {
        "not_found" -> "Not found"
        "calls_unavailable" -> "Calls are unavailable right now"
        "too_large" -> "That file is over 100 MB"
        "drive_full" -> "devh Drive is full"
        "files_off" -> "Files are unavailable right now"
        "expired" -> "This file has expired"
        else -> code.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
)

data class ChatMember(val sub: String, val email: String, val name: String, val role: String, val lastRead: Long)
data class LastMsg(val id: Long, val sender: String, val senderName: String, val body: String, val created: Long, val deleted: Boolean, val kind: String)
data class Conv(
    val id: String, val kind: String, val name: String, val topic: String, val members: List<ChatMember>,
    val last: LastMsg?, val lastAt: Long, val unread: Int, val lastRead: Long, val muted: Boolean, val role: String?, val link: String?,
    /** The pinned message; [canPin] is false on a server without pins. */
    val pinned: ReplyRef? = null, val canPin: Boolean = false,
)
data class Reaction(val emoji: String, val subs: List<String>, val names: List<String>)
data class ReplyRef(val id: Long, val senderName: String, val body: String, val deleted: Boolean)
data class Msg(
    val id: Long, val conv: String, val sender: String, val senderName: String, val kind: String, val body: String,
    val replyTo: ReplyRef?, val edited: Boolean, val deleted: Boolean, val created: Long, val reactions: List<Reaction>,
    val file: ChatFile? = null,
    /** The first link's page: comes a moment after the message, as an update. */
    val preview: LinkPreview? = null,
    /** Sent on from another conversation. */
    val forwarded: Boolean = false,
)
/** A link's page, for a card under the message. */
data class LinkPreview(val url: String, val title: String, val description: String, val image: String?, val site: String)
/** A message found by search, with where it is and a piece of it around the match. */
data class SearchHit(val msg: Msg, val convName: String, val convKind: String, val snippet: String)
/** A file in a message: in the sender's devh Drive, deleted after 7 days unless someone keeps it. */
data class ChatFile(
    val name: String, val size: Long, val mime: String, val expires: Long, val expired: Boolean,
    val kept: Boolean, val keptName: String?, val url: String?, val download: String?,
) {
    val image get() = mime.startsWith("image/")
    val video get() = mime.startsWith("video/")
    val audio get() = mime.startsWith("audio/")
}
data class CallBody(val state: String, val video: Boolean, val direct: Boolean, val code: String, val ring: String?, val bySub: String, val byName: String, val seconds: Long)
data class Person(val sub: String, val email: String, val name: String)

internal fun time(s: String?): Long = s?.takeIf { it.isNotBlank() && it != "null" }?.let { runCatching { OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() } ?: 0L
private fun JSONArray?.objects() = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
private fun JSONObject.str(k: String) = optString(k).takeIf { it.isNotEmpty() && it != "null" }

fun Msg.call(): CallBody? = if (kind != "call") null else runCatching {
    val o = JSONObject(body); val by = o.optJSONObject("by") ?: JSONObject()
    CallBody(o.optString("state"), o.optBoolean("video"), o.optBoolean("direct"), o.optString("code"), o.str("ring"), by.optString("sub"), by.optString("name"), o.optLong("seconds"))
}.getOrNull()

/** devh Chat's REST API, with the account's devh token. */
class ChatApi(val session: DevhSession) {
    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(25, TimeUnit.SECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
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

    private suspend fun call(method: String, path: String, body: JSONObject? = null): String = withContext(Dispatchers.IO) {
        val rb = Request.Builder().url(CHAT_BASE + path)
        val json = "application/json".toMediaType()
        when (method) {
            "GET" -> rb.get()
            "DELETE" -> rb.delete()
            else -> rb.method(method, (body?.toString() ?: "{}").toRequestBody(json))
        }
        http.newCall(rb.build()).execute().use { r ->
            val text = r.body?.string().orEmpty()
            if (!r.isSuccessful) throw ChatApiException(r.code, runCatching { JSONObject(text).optString("error") }.getOrDefault("").ifBlank { "http_${r.code}" })
            text
        }
    }

    suspend fun convs(): List<Conv> = JSONArray(session.keep("chat" + "/api/convs") { call("GET", "/api/convs") }).objects().map(::convOf)
    suspend fun conv(id: String): Conv = convOf(JSONObject(call("GET", "/api/convs/$id")))
    suspend fun messages(id: String, before: Long? = null, limit: Int = 50): Pair<List<Msg>, Boolean> {
        val path = "/api/convs/$id/messages?limit=$limit" + (before?.let { "&before=$it" } ?: "")
        // Only the newest page is kept for next time.
        val o = JSONObject(if (before == null) session.keep("chat$path") { call("GET", path) } else call("GET", path))
        return o.optJSONArray("messages").objects().map(::msgOf) to o.optBoolean("more")
    }
    suspend fun send(id: String, body: String, replyTo: Long?, forwarded: Boolean = false): Msg =
        msgOf(JSONObject(call("POST", "/api/convs/$id/messages", JSONObject().put("body", body).apply { replyTo?.let { put("reply_to", it) }; if (forwarded) put("forwarded", true) })))
    /**
     * Sends a file: it goes to your devh Drive and deletes itself after 7 days unless kept.
     * [open] gives a fresh stream of the bytes (OkHttp may retry); [progress] gets 0..1.
     */
    suspend fun sendFile(
        id: String, name: String, size: Long, mime: String, caption: String, replyTo: Long?,
        open: () -> java.io.InputStream, progress: (Float) -> Unit = {}, forwarded: Boolean = false,
    ): Msg = withContext(Dispatchers.IO) {
        fun enc(s: String) = java.net.URLEncoder.encode(s, "UTF-8")
        val url = CHAT_BASE + "/api/convs/$id/files?name=${enc(name)}&size=$size&mime=${enc(mime)}&caption=${enc(caption)}" +
            (replyTo?.let { "&reply_to=$it" } ?: "") + (if (forwarded) "&forwarded=true" else "")
        val body = object : okhttp3.RequestBody() {
            override fun contentType() = "application/octet-stream".toMediaType()
            override fun contentLength() = size
            override fun writeTo(sink: okio.BufferedSink) {
                open().use { input ->
                    val buf = ByteArray(64 * 1024); var sent = 0L
                    while (true) {
                        val n = input.read(buf); if (n < 0) break
                        sink.write(buf, 0, n); sent += n
                        progress((sent.toFloat() / size).coerceIn(0f, 1f))
                    }
                }
            }
        }
        val client = http.newBuilder().writeTimeout(10, TimeUnit.MINUTES).readTimeout(5, TimeUnit.MINUTES).build()
        client.newCall(Request.Builder().url(url).post(body).build()).execute().use { r ->
            val text = r.body?.string().orEmpty()
            if (!r.isSuccessful) throw ChatApiException(r.code, runCatching { JSONObject(text).optString("error") }.getOrDefault("").ifBlank { "http_${r.code}" })
            msgOf(JSONObject(text))
        }
    }
    suspend fun keep(mid: Long): Msg = msgOf(JSONObject(call("POST", "/api/messages/$mid/keep")))
    suspend fun edit(mid: Long, body: String) { call("PATCH", "/api/messages/$mid", JSONObject().put("body", body)) }
    suspend fun delete(mid: Long) { call("DELETE", "/api/messages/$mid") }
    suspend fun react(mid: Long, emoji: String) { call("POST", "/api/messages/$mid/reactions", JSONObject().put("emoji", emoji)) }
    suspend fun pin(id: String, mid: Long?): Conv = convOf(JSONObject(call("PUT", "/api/convs/$id/pin", JSONObject().put("id", mid ?: JSONObject.NULL))))
    suspend fun read(id: String, mid: Long) { call("POST", "/api/convs/$id/read", JSONObject().put("id", mid)) }
    suspend fun dm(who: String): Conv = convOf(JSONObject(call("POST", "/api/dms", JSONObject().put("who", who))))
    suspend fun createGroup(name: String, members: List<String>): Conv =
        convOf(JSONObject(call("POST", "/api/convs", JSONObject().put("name", name).put("members", JSONArray(members)))))
    suspend fun people(q: String): List<Person> = JSONArray(call("GET", "/api/people?q=${java.net.URLEncoder.encode(q, "UTF-8")}")).objects()
        .map { Person(it.optString("sub"), it.optString("email"), it.optString("name").ifBlank { it.optString("email") }) }
    /** Messages in my conversations (or in [conv]) matching [q], newest first; [before] a hit's id for more. */
    suspend fun search(q: String, conv: String? = null, before: Long? = null, limit: Int = 30): List<SearchHit> {
        val path = "/api/search?q=${java.net.URLEncoder.encode(q, "UTF-8")}&limit=$limit" + (conv?.let { "&conv=$it" } ?: "") + (before?.let { "&before=$it" } ?: "")
        return JSONArray(call("GET", path)).objects().map {
            SearchHit(msgOf(it), it.optString("conv_name"), it.optString("conv_kind"), it.optString("snippet").ifBlank { it.optString("body") })
        }
    }
    suspend fun leave(id: String, sub: String) { call("DELETE", "/api/convs/$id/members/$sub") }
    suspend fun addMembers(id: String, who: List<String>): Conv = convOf(JSONObject(call("POST", "/api/convs/$id/members", JSONObject().put("who", JSONArray(who)))))
    suspend fun setRole(id: String, sub: String, role: String): Conv = convOf(JSONObject(call("PUT", "/api/convs/$id/members/$sub/role", JSONObject().put("role", role))))
    suspend fun rename(id: String, name: String): Conv = convOf(JSONObject(call("PATCH", "/api/convs/$id", JSONObject().put("name", name))))
    suspend fun deleteConv(id: String) { call("DELETE", "/api/convs/$id") }
    suspend fun mute(id: String, muted: Boolean) { call("PATCH", "/api/convs/$id/me", JSONObject().put("muted", muted)) }

    companion object {
        fun convOf(o: JSONObject) = Conv(
            id = o.optString("id"), kind = o.optString("kind"), name = o.optString("name"), topic = o.optString("topic"),
            members = o.optJSONArray("members").objects().map { ChatMember(it.optString("sub"), it.optString("email"), it.optString("name").ifBlank { it.optString("email") }, it.optString("role"), it.optLong("last_read")) },
            last = o.optJSONObject("last")?.let { LastMsg(it.optLong("id"), it.optString("sender"), it.optString("sender_name"), it.optString("body"), time(it.optString("created")), it.optBoolean("deleted"), it.optString("kind", "text")) },
            lastAt = time(o.optString("last_at")).takeIf { it > 0 } ?: time(o.optString("created")),
            unread = o.optInt("unread"), lastRead = o.optLong("last_read"), muted = o.optBoolean("muted"),
            role = o.str("role"), link = o.str("link"),
            pinned = o.optJSONObject("pinned")?.let { ReplyRef(it.optLong("id"), it.optString("sender_name"), it.optString("body"), it.optBoolean("deleted")) },
            canPin = o.has("pinned"),
        )
        fun msgOf(o: JSONObject) = Msg(
            id = o.optLong("id"), conv = o.optString("conv"), sender = o.optString("sender"), senderName = o.optString("sender_name"),
            kind = o.optString("kind", "text"), body = o.optString("body"),
            replyTo = o.optJSONObject("reply_to")?.let { ReplyRef(it.optLong("id"), it.optString("sender_name"), it.optString("body"), it.optBoolean("deleted")) },
            edited = o.str("edited") != null, deleted = o.optBoolean("deleted"), created = time(o.optString("created")),
            reactions = o.optJSONArray("reactions").objects().map { r ->
                Reaction(r.optString("emoji"), r.optJSONArray("subs")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList(),
                    r.optJSONArray("names")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList())
            },
            file = o.optJSONObject("file")?.let { f ->
                ChatFile(f.optString("name"), f.optLong("size"), f.optString("mime"), time(f.optString("expires")), f.optBoolean("expired"),
                    f.optBoolean("kept"), f.str("kept_name"), f.str("url"), f.str("download"))
            },
            preview = o.optJSONObject("preview")?.let { p ->
                LinkPreview(p.optString("url"), p.optString("title"), p.optString("description"), p.str("image"), p.optString("site"))
            }?.takeIf { it.url.isNotBlank() },
            forwarded = o.optBoolean("forwarded"),
        )
    }
}
