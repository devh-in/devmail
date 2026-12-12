package `in`.devh.mail.feature.docs

import `in`.devh.mail.core.model.Brand

import `in`.devh.mail.feature.calls.DevhSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import okhttp3.Authenticator
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

const val DOCS_BASE = "https://docs.${Brand.DOMAIN}"

class DocsApiException(val status: Int, val code: String) : Exception(
    when (code) {
        "forbidden" -> "You don't have access to this page"
        "not_found" -> "Page not found"
        "too_large" -> "That page is too large"
        "too_many_pages" -> "You've reached the page limit"
        "task_changed" -> "That task changed in its page. Refreshed."
        else -> code.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
)

data class PageItem(
    val id: String, val parent: String?, val title: String, val icon: String, val owner: String, val ownerName: String,
    val updated: String, val position: Double, val starred: Boolean, val opened: String?
)
data class Person(val sub: String, val email: String, val name: String)
data class Crumb(val id: String, val title: String, val icon: String)
data class PageMeta(
    val id: String, val parent: String?, val title: String, val icon: String, val owner: Person, val linkAccess: String,
    val updated: String, val words: Int, val role: String, val starred: Boolean, val path: List<Crumb>, val slug: String? = null
) { val canEdit get() = role == "edit" || role == "owner"; val isOwner get() = role == "owner" }
data class PageText(val title: String, val markdown: String)
data class Pages(val mine: List<PageItem>, val linked: List<PageItem>)
data class Sharee(val person: Person, val role: String, val guest: Boolean, val inheritedFrom: String?)
data class AccessInfo(val owner: Person, val linkAccess: String, val people: List<Sharee>, val publicAccess: String?, val publicFrom: String?)
data class AdminPerson(val sub: String, val email: String, val pages: Int, val words: Long, val lastEdit: String?)
data class AdminStats(val pages: Int, val people: List<AdminPerson>)
data class AuditItem(val id: Long, val actor: String, val actorEmail: String?, val action: String, val target: String?, val data: String?, val at: String)
data class AuditPage(val items: List<AuditItem>, val next: Long?)
data class Version(val id: Long, val title: String, val by: String?, val at: String)
data class TrashItem(val id: String, val title: String, val icon: String, val trashed: String)
/** A checklist item from a page: assigned to me ([mine]) or given by me to someone else. [due] is local "YYYY-MM-DD" or "YYYY-MM-DDTHH:MM" in [tz]. */
data class DocTask(
    val doc: String, val idx: Int, val text: String, val done: Boolean, val due: String?, val tz: String?,
    val assigneeName: String?, val byName: String?, val assigned: Boolean, val pageTitle: String, val pageIcon: String, val mine: Boolean, val canCheck: Boolean
)
data class Comment(val id: Long, val sender: String, val senderName: String, val kind: String, val body: String, val created: String, val deleted: Boolean)

/** devh Docs REST API. Bearer + X-Devh-Org on every request; never sends an Origin header. */
class DocsApi(val session: DevhSession) {
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val b = chain.request().newBuilder()
            b.header("Authorization", "Bearer " + runBlocking { session.accessToken() })
            session.activeOrg?.let { b.header("X-Devh-Org", it) }
            chain.proceed(b.build())
        }
        .authenticator(Authenticator { _, response ->
            if (response.priorResponse != null) return@Authenticator null
            val stale = response.request.header("Authorization")?.removePrefix("Bearer ")
            val fresh = runCatching { runBlocking { session.refreshAfterUnauthorized(stale) } }.getOrNull() ?: return@Authenticator null
            response.request.newBuilder().header("Authorization", "Bearer $fresh").build()
        })
        .build()

    private val json = "application/json".toMediaType()
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private suspend fun call(method: String, path: String, body: JSONObject? = null): String = withContext(Dispatchers.IO) {
        val rb = Request.Builder().url(DOCS_BASE + path)
        when (method) {
            "GET" -> rb.get()
            "DELETE" -> rb.delete()
            else -> rb.method(method, (body?.toString() ?: "{}").toRequestBody(json))
        }
        http.newCall(rb.build()).execute().use { r ->
            val text = r.body?.string().orEmpty()
            if (!r.isSuccessful) {
                val code = runCatching { JSONObject(text).optString("error") }.getOrDefault("").ifBlank { "http_${r.code}" }
                throw DocsApiException(r.code, code)
            }
            text
        }
    }

    private fun page(o: JSONObject) = PageItem(
        o.getString("id"), o.optString("parent").takeIf { it.isNotEmpty() && !o.isNull("parent") }, o.optString("title"), o.optString("icon"),
        o.optString("owner"), o.optString("owner_name"), o.optString("updated"), o.optDouble("position"), o.optBoolean("starred"),
        o.optString("opened").takeIf { it.isNotEmpty() && !o.isNull("opened") }
    )
    private fun person(o: JSONObject) = Person(o.optString("sub"), o.optString("email"), o.optString("name").ifBlank { o.optString("email") })
    private fun <T> JSONArray.map(f: (JSONObject) -> T) = (0 until length()).mapNotNull { optJSONObject(it) }.map(f)

    suspend fun pages(): Pages {
        val j = JSONObject(session.keep("docs" + "/api/docs") { call("GET", "/api/docs") })
        return Pages(j.optJSONArray("pages")?.map(::page).orEmpty(), j.optJSONArray("linked")?.map(::page).orEmpty())
    }

    suspend fun create(parent: String?, title: String? = null): String {
        val b = JSONObject().put("parent", parent ?: JSONObject.NULL)
        if (!title.isNullOrBlank()) b.put("title", title)
        return JSONObject(call("POST", "/api/docs", b)).getString("id")
    }

    suspend fun meta(id: String): PageMeta {
        val j = JSONObject(call("GET", "/api/docs/${enc(id)}"))
        return PageMeta(
            j.getString("id"), j.optString("parent").takeIf { it.isNotEmpty() && !j.isNull("parent") }, j.optString("title"), j.optString("icon"),
            person(j.getJSONObject("owner")), j.optString("link_access", "none"), j.optString("updated"), j.optInt("words"),
            j.optString("role", "view"), j.optBoolean("starred"),
            j.optJSONArray("path")?.map { Crumb(it.optString("id"), it.optString("title"), it.optString("icon")) }.orEmpty(),
            j.optString("slug").takeIf { it.isNotEmpty() && !j.isNull("slug") }
        )
    }

    suspend fun markdown(id: String): PageText {
        val j = JSONObject(call("GET", "/api/docs/${enc(id)}/markdown"))
        return PageText(j.optString("title"), j.optString("markdown"))
    }

    /** Replaces the page body (and title when given). People with the page open see it live. */
    suspend fun saveContent(id: String, title: String?, markdown: String) {
        val b = JSONObject().put("markdown", markdown).put("mode", "replace")
        if (title != null) b.put("title", title)
        call("PUT", "/api/docs/${enc(id)}/content", b)
    }

    suspend fun setIcon(id: String, icon: String) { call("PATCH", "/api/docs/${enc(id)}", JSONObject().put("icon", icon)) }
    suspend fun setLinkAccess(id: String, access: String) { call("PATCH", "/api/docs/${enc(id)}", JSONObject().put("link_access", access)) }
    suspend fun star(id: String, starred: Boolean) { call("POST", "/api/docs/${enc(id)}/star", JSONObject().put("starred", starred)) }
    suspend fun trash(id: String) { call("DELETE", "/api/docs/${enc(id)}") }
    suspend fun deleteForever(id: String) { call("DELETE", "/api/docs/${enc(id)}?forever=1") }
    suspend fun restore(id: String) { call("POST", "/api/docs/${enc(id)}/restore") }

    suspend fun tasks(done: Boolean = false): List<DocTask> {
        val j = JSONObject(call("GET", "/api/tasks" + if (done) "?done=true" else ""))
        fun JSONObject.str(k: String) = optString(k).takeIf { it.isNotEmpty() && !isNull(k) }
        return j.optJSONArray("tasks")?.map {
            DocTask(it.getString("doc"), it.optInt("idx"), it.optString("text"), it.optBoolean("done"), it.str("due"), it.str("tz"),
                it.str("assignee_name"), it.str("by_name"), it.str("assignee") != null, it.optString("page_title"), it.optString("page_icon"),
                it.optBoolean("mine"), it.optBoolean("can_check"))
        }.orEmpty()
    }

    /** Ticks a task in its page (live for people who have it open). */
    suspend fun checkTask(t: DocTask, done: Boolean) {
        call("POST", "/api/tasks/check", JSONObject().put("doc", t.doc).put("idx", t.idx).put("text", t.text).put("done", done))
    }

    suspend fun trashList(): List<TrashItem> =
        JSONArray(session.keep("docs" + "/api/trash") { call("GET", "/api/trash") }).map { TrashItem(it.getString("id"), it.optString("title"), it.optString("icon"), it.optString("trashed")) }

    suspend fun access(id: String): AccessInfo {
        val j = JSONObject(call("GET", "/api/docs/${enc(id)}/access"))
        return AccessInfo(
            person(j.getJSONObject("owner")), j.optString("link_access", "none"),
            j.optJSONArray("people")?.map {
                Sharee(person(it), it.optString("role", "view"), it.optBoolean("guest"), it.optJSONObject("from")?.optString("title"))
            }.orEmpty(),
            j.optJSONObject("public")?.optString("access")?.takeIf { it.isNotEmpty() },
            j.optJSONObject("public")?.optJSONObject("from")?.optString("title")
        )
    }

    /** [who] is an email address; [role] null removes the share. */
    suspend fun share(id: String, who: String, role: String?) {
        call("PUT", "/api/docs/${enc(id)}/access", JSONObject().put("who", who).put("role", role ?: JSONObject.NULL))
    }

    suspend fun versions(id: String): List<Version> =
        JSONArray(call("GET", "/api/docs/${enc(id)}/versions")).map { Version(it.optLong("id"), it.optString("title"), it.optString("by").takeIf { s -> s.isNotEmpty() && !it.isNull("by") }, it.optString("at")) }

    suspend fun comments(id: String): List<Comment> {
        val j = JSONObject(call("GET", "/api/docs/${enc(id)}/comments"))
        return j.optJSONObject("messages")?.optJSONArray("messages")?.map(::comment).orEmpty()
    }

    suspend fun comment(id: String, body: String): Comment =
        comment(JSONObject(call("POST", "/api/docs/${enc(id)}/comments", JSONObject().put("body", body))))

    private fun comment(o: JSONObject) = Comment(
        o.optLong("id"), o.optString("sender"), o.optString("sender_name"), o.optString("kind", "text"),
        o.optString("body"), o.optString("created"), o.optBoolean("deleted")
    )

    /** Owner-only publishing: [fields] may hold slug, inherit, public_access (inherit/off/web/passcode) and passcode. */
    suspend fun patch(id: String, fields: JSONObject) { call("PATCH", "/api/docs/${enc(id)}", fields) }

    suspend fun people(q: String): List<Person> =
        JSONArray(call("GET", "/api/people?q=${enc(q)}")).map(::person)

    /** Tells the server someone was @-mentioned so they get a notification. */
    suspend fun mention(id: String, sub: String) { call("POST", "/api/docs/${enc(id)}/mentions", JSONObject().put("sub", sub)) }

    /** Uploads a picture into the page's owner Drive; returns the page-relative address to put in Markdown. */
    suspend fun uploadImage(id: String, bytes: ByteArray, mime: String, name: String): String = withContext(Dispatchers.IO) {
        val rb = Request.Builder().url("$DOCS_BASE/api/docs/${enc(id)}/images")
            .header("X-File-Name", name.filter { it.code in 32..126 && it != '/' && it != '\\' }.ifBlank { "image" })
            .post(bytes.toRequestBody(mime.toMediaType()))
        http.newCall(rb.build()).execute().use { r ->
            val text = r.body?.string().orEmpty()
            if (!r.isSuccessful) throw DocsApiException(r.code, runCatching { JSONObject(text).optString("error") }.getOrDefault("").ifBlank { "http_${r.code}" })
            JSONObject(text).getString("src")
        }
    }

    /** A picture inside a page, fetched with the sign-in (page images are not public). */
    suspend fun image(url: String): ByteArray = withContext(Dispatchers.IO) {
        val full = if (url.startsWith("/")) DOCS_BASE + url else url
        if (!full.startsWith("$DOCS_BASE/")) throw DocsApiException(400, "not_a_docs_image")
        http.newCall(Request.Builder().url(full).get().build()).execute().use { r ->
            if (!r.isSuccessful) throw DocsApiException(r.code, "http_${r.code}")
            r.body?.bytes() ?: ByteArray(0)
        }
    }

    suspend fun adminStats(): AdminStats {
        val j = JSONObject(call("GET", "/api/admin/stats"))
        return AdminStats(j.optInt("pages"), j.optJSONArray("people")?.map {
            AdminPerson(it.optString("sub"), it.optString("email"), it.optInt("pages"), it.optLong("words"), it.optString("last_edit").takeIf { s -> s.isNotEmpty() && !it.isNull("last_edit") })
        }.orEmpty())
    }

    suspend fun adminAudit(before: Long? = null): AuditPage {
        val j = JSONObject(call("GET", "/api/admin/audit?limit=50" + (before?.let { "&before=$it" } ?: "")))
        return AuditPage(j.optJSONArray("items")?.map {
            AuditItem(it.optLong("id"), it.optString("actor"), it.optString("actor_email").takeIf { s -> s.isNotEmpty() && !it.isNull("actor_email") },
                it.optString("action"), it.optString("target").takeIf { s -> s.isNotEmpty() && !it.isNull("target") },
                it.optJSONObject("data")?.toString(), it.optString("at"))
        }.orEmpty(), if (j.isNull("next")) null else j.optLong("next"))
    }

    /**
     * Who else has the page open right now, by listening to the live-editing room's awareness messages only.
     * Never sends anything, so the app doesn't show up as a participant. Emits the names of people other than [meSub];
     * completes when the connection drops (the caller reconnects).
     */
    fun presence(id: String, meSub: String): Flow<List<String>> = callbackFlow {
        val users = HashMap<Long, Pair<String, String>>() // awareness client id -> (sub, name)
        val ws = http.newBuilder().readTimeout(0, TimeUnit.MILLISECONDS).pingInterval(20, TimeUnit.SECONDS).build()
            .newWebSocket(Request.Builder().url("$DOCS_BASE/ws/docs/${enc(id)}").build(), object : WebSocketListener() {
                override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                    if (parseAwareness(bytes.toByteArray(), users)) {
                        trySend(users.values.filter { it.first != meSub }.map { it.second.ifBlank { it.first } }.distinct())
                    }
                }
                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { close() }
                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { close(t) }
            })
        awaitClose { ws.cancel() }
    }

    /** y-protocols message: varuint type (1 = awareness), then a byte array holding count and (client, clock, json) entries. */
    private fun parseAwareness(b: ByteArray, users: MutableMap<Long, Pair<String, String>>): Boolean {
        var i = 0
        fun vu(): Long { var n = 0L; var sh = 0; while (true) { val x = b[i++].toInt() and 0xff; n = n or ((x and 0x7f).toLong() shl sh); if (x < 0x80) return n; sh += 7 } }
        return runCatching {
            if (vu() != 1L) return false
            vu() // byte length of the update
            val count = vu()
            var changed = false
            repeat(count.toInt()) {
                val client = vu(); vu()
                val len = vu().toInt()
                val json = String(b, i, len, Charsets.UTF_8); i += len
                val u = if (json == "null") null else JSONObject(json).optJSONObject("user")
                if (u == null) { if (users.remove(client) != null) changed = true }
                else { users[client] = u.optString("sub") to u.optString("name"); changed = true }
            }
            changed
        }.getOrDefault(false)
    }
}
