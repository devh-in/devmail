package `in`.devh.mail.feature.calendar

import `in`.devh.mail.core.model.Brand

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
import java.net.URLEncoder
import java.time.Instant
import java.time.OffsetDateTime
import java.util.concurrent.TimeUnit

const val CAL_BASE = "https://cal.${Brand.DOMAIN}"

class CalApiException(val status: Int, val code: String) : Exception(
    when (code) {
        "not_found" -> "That event no longer exists"
        "title_required" -> "Give the event a title"
        "bad_time" -> "The end has to be after the start"
        "bad_url" -> "The link has to start with https://"
        "bad_email" -> "One of the guests isn't an email address"
        "managed_elsewhere" -> "This event is managed by another app"
        "forbidden" -> "Only the organizer can change this event"
        else -> code.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
)

data class Guest(val email: String, val name: String, val sub: String?, val status: String)

/** One occurrence of an event (a repeat gives one per time it happens). */
data class Occ(
    val id: String, val title: String, val description: String, val location: String, val url: String,
    val start: Instant, val end: Instant, val allDay: Boolean, val tz: String,
    val freq: String?, val every: Int, val until: Instant?, val color: String,
    val owner: String, val ownerEmail: String, val ownerName: String, val mine: Boolean, val source: String?,
    val myStatus: String?, val guests: List<Guest>, val first: Instant,
) {
    val editable get() = mine && source == null
    val repeats get() = freq != null
}

data class OrgPerson(val sub: String, val email: String, val name: String)

/** What the editor sends. */
data class EventInput(
    val title: String, val description: String, val location: String, val url: String,
    val start: Instant, val end: Instant, val allDay: Boolean, val tz: String,
    val freq: String?, val every: Int, val until: Instant?, val color: String,
    val guests: List<Pair<String, String>>, val notify: Boolean, val whenText: String,
)

private fun time(s: String?): Instant? = s?.takeIf { it.isNotBlank() && it != "null" }?.let { runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() }
private fun JSONArray?.objects() = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
private fun JSONObject.str(k: String) = optString(k).takeIf { it.isNotEmpty() && it != "null" }
private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

/** devh Calendar's REST API, with the account's devh token. */
class CalApi(val session: DevhSession) {
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS)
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
        val rb = Request.Builder().url(CAL_BASE + path)
        when (method) {
            "GET" -> rb.get()
            "DELETE" -> rb.delete()
            else -> rb.method(method, (body?.toString() ?: "{}").toRequestBody("application/json".toMediaType()))
        }
        http.newCall(rb.build()).execute().use { r ->
            val text = r.body?.string().orEmpty()
            if (!r.isSuccessful) throw CalApiException(r.code, runCatching { JSONObject(text).optString("error") }.getOrDefault("").ifBlank { "http_${r.code}" })
            text
        }
    }

    suspend fun events(from: Instant, to: Instant): List<Occ> =
        JSONArray(session.keep("cal" + "/api/events?from=${enc(from.toString())}&to=${enc(to.toString())}") { call("GET", "/api/events?from=${enc(from.toString())}&to=${enc(to.toString())}") }).objects().map(::occOf)

    suspend fun event(id: String): Occ = occOf(JSONObject(call("GET", "/api/events/$id")))

    /** Saves; gives the event and how many guests were sent an invitation. */
    suspend fun save(id: String?, e: EventInput): Pair<Occ, Int> {
        val o = JSONObject()
            .put("title", e.title).put("description", e.description).put("location", e.location).put("url", e.url)
            .put("start", e.start.toString()).put("end", e.end.toString()).put("all_day", e.allDay).put("tz", e.tz)
            .put("freq", e.freq ?: JSONObject.NULL).put("every", e.every).put("until", e.until?.toString() ?: JSONObject.NULL)
            .put("color", e.color).put("notify", e.notify).put("when_text", e.whenText)
            .put("attendees", JSONArray(e.guests.map { JSONObject().put("email", it.first).put("name", it.second) }))
        val r = JSONObject(if (id == null) call("POST", "/api/events", o) else call("PUT", "/api/events/$id", o))
        return occOf(r) to r.optInt("notified")
    }

    /** Deletes the event, or with [occurrence] only that time of a repeat. */
    suspend fun delete(id: String, occurrence: Instant?, notify: Boolean, whenText: String) {
        call("DELETE", "/api/events/$id?when_text=${enc(whenText)}" + (occurrence?.let { "&occurrence=${enc(it.toString())}" } ?: "") + (if (notify) "&notify=1" else ""))
    }

    suspend fun rsvp(id: String, status: String) { call("POST", "/api/events/$id/rsvp", JSONObject().put("status", status)) }

    /** (minutes before timed events, 0 = none; minute of the day for all-day events, null = none). */
    suspend fun reminders(): Pair<Int, Int?> = JSONObject(call("GET", "/api/me/reminders")).let { it.optInt("minutes", 10) to (if (it.isNull("all_day_at")) null else it.optInt("all_day_at")) }
    suspend fun setReminders(minutes: Int, allDayAt: Int?) {
        call("PUT", "/api/me/reminders", JSONObject().put("minutes", minutes).put("all_day_at", allDayAt ?: JSONObject.NULL))
    }

    suspend fun members(): List<OrgPerson> = JSONArray(call("GET", "/api/org/members")).objects()
        .map { OrgPerson(it.optString("sub"), it.optString("email"), it.optString("name").ifBlank { it.optString("email") }) }

    companion object {
        fun occOf(o: JSONObject): Occ {
            val start = time(o.optString("start")) ?: Instant.EPOCH
            return Occ(
                id = o.optString("id"), title = o.optString("title"), description = o.optString("description"),
                location = o.optString("location"), url = o.optString("url"),
                start = start, end = time(o.optString("end")) ?: start, allDay = o.optBoolean("all_day"), tz = o.optString("tz"),
                freq = o.str("freq"), every = o.optInt("every", 1), until = time(o.optString("until")), color = o.optString("color"),
                owner = o.optString("owner"), ownerEmail = o.optString("owner_email"), ownerName = o.optString("owner_name"),
                mine = o.optBoolean("mine"), source = o.str("source"), myStatus = o.str("my_status"),
                guests = o.optJSONArray("attendees").objects().map { Guest(it.optString("email"), it.optString("name"), it.str("sub"), it.optString("status")) },
                first = time(o.optString("first")) ?: start,
            )
        }
    }
}
