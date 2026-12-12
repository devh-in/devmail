package `in`.devh.mail.feature.calls

import `in`.devh.mail.core.model.Brand

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import okhttp3.Authenticator
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

const val CALLS_BASE = "https://calls.${Brand.DOMAIN}"

class CallsApiException(val status: Int, val code: String) : Exception(
    when (code) {
        "not_found" -> "Not found"
        else -> code.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
)

data class Next(val title: String, val startsAt: String, val durationMin: Int)
data class RoomSummary(
    val id: String, val code: String, val title: String, val description: String, val access: String,
    val role: String?, val live: Int, val members: Int, val ownerEmail: String, val next: Next?
)
data class Member(val id: String, val kind: String, val sub: String?, val email: String, val name: String, val role: String, val code: String?)
data class Meeting(val id: String, val title: String, val startsAt: String, val durationMin: Int, val notes: String, val cancelled: Boolean)
data class CallLog(val id: String, val started: String, val ended: String?, val peak: Int, val participants: List<String>)
data class RoomDetail(val summary: RoomSummary, val url: String, val members: List<Member>, val meetings: List<Meeting>, val calls: List<CallLog>)
data class JoinInfo(
    val roomId: String, val code: String, val title: String, val you: String, val host: Boolean, val live: Int,
    /** "direct" (a two-person chat), "group" (a chat group) or "room" (a Meet room). */
    val kind: String = "room", val chat: String? = null, val peerName: String? = null,
)
data class RingCallee(val sub: String, val name: String, val state: String)
data class RingInfo(
    val id: String, val roomId: String, val code: String, val title: String, val byName: String, val bySub: String,
    val video: Boolean, val direct: Boolean, val chat: String?, val expires: Long, val to: List<RingCallee>,
)
data class OrgMember(val sub: String, val email: String, val name: String)

/** In-memory guest cookie (room-scoped) for /j/ links. */
internal object GuestCookies : CookieJar {
    private val store = HashMap<String, List<Cookie>>()
    @Synchronized override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) { store[url.host] = cookies }
    @Synchronized override fun loadForRequest(url: HttpUrl): List<Cookie> = store[url.host].orEmpty()
}

/** Calls REST API. Bearer + X-Devh-Org on every request; never sends an Origin header. */
class CallsApi(val session: DevhSession) {
    val http: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(GuestCookies)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .pingInterval(0, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val b = chain.request().newBuilder()
            if (chain.request().header("X-Devh-Client") == null) {
                b.header("Authorization", "Bearer " + runBlocking { session.accessToken() })
                session.activeOrg?.let { b.header("X-Devh-Org", it) }
            }
            chain.proceed(b.build())
        }
        .authenticator(Authenticator { _, response ->
            if (response.request.header("X-Devh-Client") != null || response.priorResponse != null) return@Authenticator null
            val stale = response.request.header("Authorization")?.removePrefix("Bearer ")
            val fresh = runCatching { runBlocking { session.refreshAfterUnauthorized(stale) } }.getOrNull() ?: return@Authenticator null
            response.request.newBuilder().header("Authorization", "Bearer $fresh").build()
        })
        .build()

    private val json = "application/json".toMediaType()
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private suspend fun call(method: String, path: String, body: JSONObject? = null, extra: Request.Builder.() -> Unit = {}): String =
        withContext(Dispatchers.IO) {
            val rb = Request.Builder().url(CALLS_BASE + path).apply(extra)
            when (method) {
                "GET" -> rb.get()
                "DELETE" -> rb.delete(body?.toString()?.toRequestBody(json))
                else -> rb.method(method, (body?.toString() ?: "{}").toRequestBody(json))
            }
            http.newCall(rb.build()).execute().use { r ->
                val text = r.body?.string().orEmpty()
                if (!r.isSuccessful) {
                    val code = runCatching { JSONObject(text).optString("error") }.getOrDefault("").ifBlank { "http_${r.code}" }
                    throw CallsApiException(r.code, code)
                }
                text
            }
        }

    suspend fun rooms(): List<RoomSummary> = JSONArray(session.keep("calls" + "/api/rooms") { call("GET", "/api/rooms") }).objects().map(::summary)

    suspend fun createRoom(title: String, description: String = "", access: String = "invited"): RoomSummary =
        summary(JSONObject(call("POST", "/api/rooms", JSONObject().put("title", title).put("description", description).put("access", access))))

    suspend fun room(id: String): RoomDetail = detail(JSONObject(session.keep("calls" + "/api/rooms/${enc(id)}") { call("GET", "/api/rooms/${enc(id)}") }))

    suspend fun updateRoom(id: String, title: String? = null, description: String? = null, access: String? = null) {
        val b = JSONObject()
        title?.let { b.put("title", it) }; description?.let { b.put("description", it) }; access?.let { b.put("access", it) }
        call("PATCH", "/api/rooms/${enc(id)}", b)
    }

    suspend fun deleteRoom(id: String) { call("DELETE", "/api/rooms/${enc(id)}") }

    suspend fun addInternalMember(roomId: String, sub: String, role: String = "member", invite: Boolean = false): RoomDetail =
        detail(JSONObject(call("POST", "/api/rooms/${enc(roomId)}/members",
            JSONObject().put("kind", "internal").put("sub", sub).put("role", role).put("invite", invite))))

    suspend fun addExternalMember(roomId: String, name: String, email: String, role: String = "member", invite: Boolean = true): RoomDetail =
        detail(JSONObject(call("POST", "/api/rooms/${enc(roomId)}/members",
            JSONObject().put("kind", "external").put("name", name).put("email", email).put("role", role).put("invite", invite))))

    suspend fun setMemberRole(roomId: String, memberId: String, role: String): RoomDetail =
        detail(JSONObject(call("PATCH", "/api/rooms/${enc(roomId)}/members/${enc(memberId)}", JSONObject().put("role", role))))

    suspend fun removeMember(roomId: String, memberId: String): RoomDetail =
        detail(JSONObject(call("DELETE", "/api/rooms/${enc(roomId)}/members/${enc(memberId)}")))

    suspend fun newMemberCode(roomId: String, memberId: String): RoomDetail =
        detail(JSONObject(call("POST", "/api/rooms/${enc(roomId)}/members/${enc(memberId)}/code")))

    suspend fun inviteMember(roomId: String, memberId: String): RoomDetail =
        detail(JSONObject(call("POST", "/api/rooms/${enc(roomId)}/members/${enc(memberId)}/invite")))

    suspend fun orgMembers(): List<OrgMember> = JSONArray(call("GET", "/api/org/members")).objects()
        .map { OrgMember(it.optString("sub"), it.optString("email"), it.optString("name").ifBlank { it.optString("email") }) }

    suspend fun createMeeting(roomId: String, title: String, startsAtRfc3339: String, durationMin: Int, notes: String, whenText: String, notify: Boolean): RoomDetail =
        detail(JSONObject(call("POST", "/api/rooms/${enc(roomId)}/meetings",
            JSONObject().put("title", title).put("starts_at", startsAtRfc3339).put("duration_min", durationMin)
                .put("notes", notes).put("when_text", whenText).put("notify", notify))))

    suspend fun cancelMeeting(roomId: String, meetingId: String, notify: Boolean, whenText: String): RoomDetail =
        detail(JSONObject(call("DELETE", "/api/rooms/${enc(roomId)}/meetings/${enc(meetingId)}?notify=${if (notify) 1 else 0}&when_text=${enc(whenText)}")))

    suspend fun callChat(roomId: String, callId: String): List<Triple<String, String, String>> =
        JSONArray(call("GET", "/api/rooms/${enc(roomId)}/calls/${enc(callId)}/chat")).objects()
            .map { Triple(it.optString("name"), it.optString("text"), it.optString("at")) }

    suspend fun joinInfo(code: String): JoinInfo {
        val j = try { JSONObject(call("GET", "/api/join/${enc(code)}")) } catch (e: CallsApiException) {
            if (e.status == 404 || e.status == 403) throw CallsApiException(e.status, "You can't join this call. Check the meeting ID or ask the host to add you.")
            throw e
        }
        val room = j.optJSONObject("room") ?: JSONObject()
        val you = j.optJSONObject("you") ?: JSONObject()
        val peer = room.optJSONObject("peer")
        val kind = room.optString("kind", "room")
        val peerName = peer?.optString("name")?.takeIf { it.isNotBlank() }
        // a one-to-one call is called after the other person
        val title = if (kind == "direct" && peerName != null) peerName else room.optString("title").ifBlank { peerName ?: "Call" }
        return JoinInfo(room.optString("id"), room.optString("code", code), title,
            you.optString("name"), you.optBoolean("host"), j.optInt("live"),
            kind = kind, chat = room.optString("chat").takeIf { it.isNotBlank() && it != "null" }, peerName = peerName)
    }

    /** People across devh to invite or call: by name or email. */
    suspend fun people(q: String): List<OrgMember> = JSONArray(call("GET", "/api/people?q=${enc(q)}")).objects()
        .map { OrgMember(it.optString("sub"), it.optString("email"), it.optString("name").ifBlank { it.optString("email") }) }

    /** Ring people into a room's call (subs or email addresses). Hosts may ring people who aren't members yet. */
    suspend fun ring(roomId: String, who: List<String>, video: Boolean) {
        call("POST", "/api/rooms/${enc(roomId)}/ring", JSONObject().put("who", JSONArray(who)).put("video", video))
    }
    suspend fun cancelRing(id: String) { call("DELETE", "/api/rings/${enc(id)}") }
    suspend fun answerRing(id: String, accept: Boolean) { call("POST", "/api/rings/${enc(id)}/answer", JSONObject().put("accept", accept)) }

    // Guests: the /j/{code}#{pin} link. Sets a room-scoped cookie that the websocket reuses.
    suspend fun guestEnter(code: String, pin: String): JoinInfo {
        call("POST", "/api/guest/${enc(code)}", JSONObject().put("pin", pin)) { header("X-Devh-Client", "android") }
        return guestInfo(code)
    }

    suspend fun guestInfo(code: String): JoinInfo {
        val j = JSONObject(call("GET", "/api/guest/${enc(code)}") { header("X-Devh-Client", "android") })
        val room = j.optJSONObject("room") ?: JSONObject()
        val you = j.optJSONObject("you") ?: JSONObject()
        return JoinInfo(room.optString("id"), room.optString("code", code), room.optString("title").ifBlank { "Call" },
            you.optString("name"), false, j.optInt("live"))
    }

    // ── parsing ──
    companion object {
        fun ringOf(o: JSONObject): RingInfo {
            val by = o.optJSONObject("by") ?: JSONObject()
            return RingInfo(
                o.optString("id"), o.optString("room"), o.optString("code"), o.optString("title"),
                by.optString("name"), by.optString("sub"), o.optBoolean("video"), o.optBoolean("direct"),
                o.optString("chat").takeIf { it.isNotBlank() && it != "null" },
                runCatching { java.time.OffsetDateTime.parse(o.optString("expires")).toInstant().toEpochMilli() }.getOrDefault(0L),
                (o.optJSONArray("to")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } } ?: emptyList())
                    .map { RingCallee(it.optString("sub"), it.optString("name"), it.optString("state")) }
            )
        }
    }
    private fun JSONArray.objects() = (0 until length()).mapNotNull { optJSONObject(it) }

    private fun summary(o: JSONObject): RoomSummary {
        val membersField = o.opt("members")
        return RoomSummary(
            id = o.optString("id"), code = o.optString("code"), title = o.optString("title").ifBlank { "Room" },
            description = o.optString("description"), access = o.optString("access", "invited"),
            role = o.optString("role").takeIf { it.isNotEmpty() && it != "null" }, live = o.optInt("live"),
            members = when (membersField) { is JSONArray -> membersField.length(); is Number -> membersField.toInt(); else -> 0 },
            ownerEmail = o.optString("owner_email"),
            next = o.optJSONObject("next")?.let { Next(it.optString("title"), it.optString("starts_at"), it.optInt("duration_min")) }
        )
    }

    private fun detail(o: JSONObject) = RoomDetail(
        summary = summary(o), url = o.optString("url", "$CALLS_BASE/c/${o.optString("code")}"),
        members = (o.optJSONArray("members")?.objects() ?: emptyList()).map {
            Member(it.optString("id"), it.optString("kind"), it.optString("sub").takeIf { s -> s.isNotEmpty() && s != "null" },
                it.optString("email"), it.optString("name"), it.optString("role", "member"),
                it.optString("code").takeIf { s -> s.isNotEmpty() && s != "null" })
        },
        meetings = (o.optJSONArray("meetings")?.objects() ?: emptyList()).map {
            Meeting(it.optString("id"), it.optString("title"), it.optString("starts_at"), it.optInt("duration_min"), it.optString("notes"), it.optBoolean("cancelled"))
        },
        calls = (o.optJSONArray("calls")?.objects() ?: emptyList()).map { c ->
            CallLog(c.optString("id"), c.optString("started"), c.optString("ended").takeIf { s -> s.isNotEmpty() && s != "null" }, c.optInt("peak"),
                (c.optJSONArray("participants")?.objects() ?: emptyList()).map { p -> p.optString("name") }.distinct())
        }
    )
}
