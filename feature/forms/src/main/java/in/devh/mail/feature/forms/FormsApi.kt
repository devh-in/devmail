package `in`.devh.mail.feature.forms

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
import java.io.File
import java.time.Instant
import java.time.OffsetDateTime
import java.util.concurrent.TimeUnit

const val FORMS_BASE = "https://forms.${Brand.DOMAIN}"

class FormsApiException(val status: Int, val code: String) : Exception(
    when (code) {
        "not_found" -> "That form no longer exists"
        "forbidden" -> "You can only view this form, not change it"
        "not_published" -> "Publish the form on the web first"
        "unauthorized", "http_401" -> "Sign in again to use Forms"
        else -> code.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
)

data class Folder(val id: String, val name: String)

data class FormSummary(
    val id: String, val title: String, val folderId: String?, val slug: String,
    /** draft | published | closed */
    val status: String, val access: String, val submissions: Long, val updated: Instant?,
    val links: List<String>, val role: String?, val version: Int?,
) {
    val isOpen get() = status == "published"
    val isDraft get() = status == "draft"
    val canChange get() = role == "owner" || role == "editor"
    val link get() = links.firstOrNull() ?: "$FORMS_BASE/f/$slug"
}

data class Option(val id: String, val label: String)
data class Field(val id: String, val type: String, val label: String, val options: List<Option>, val max: Int?)

data class FormDetail(val summary: FormSummary, val fields: List<Field>)

data class Submission(val id: String, val answers: JSONObject, val submitter: String?, val created: Instant?, val edited: Boolean)
data class Page(val items: List<Submission>, val next: String?)

data class Bar(val label: String, val count: Long)
data class FieldInsight(
    val id: String, val type: String, val label: String, val answered: Long,
    val bars: List<Bar>, val average: Double?, val max: Double?, val min: Double?, val samples: List<String>,
)
data class Insights(val days: Int, val views: Long, val starts: Long, val responses: Long, val all: Long, val sampled: Long, val fields: List<FieldInsight>)

/** One uploaded file in a response. */
data class FileRef(val id: String, val name: String, val size: Long, val type: String)

private fun time(s: String?): Instant? = s?.takeIf { it.isNotBlank() && it != "null" }?.let { runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() }
private fun JSONArray?.objects() = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
private fun JSONArray?.strings() = if (this == null) emptyList() else (0 until length()).mapNotNull { opt(it) as? String }
private fun JSONObject.str(k: String) = optString(k).takeIf { has(k) && !isNull(k) && it.isNotEmpty() }

/** devh Forms' REST API (owner side), with the account's devh token. */
class FormsApi(val session: DevhSession) {
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val b = chain.request().newBuilder().header("Authorization", "Bearer " + runBlocking { session.accessToken() })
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
    /** File downloads answer with a redirect to a signed URL; we want that URL, not the bytes. */
    private val noRedirects = http.newBuilder().followRedirects(false).followSslRedirects(false).build()

    private suspend fun call(method: String, path: String, body: JSONObject? = null): String = withContext(Dispatchers.IO) {
        val rb = Request.Builder().url(FORMS_BASE + path)
        when (method) {
            "GET" -> rb.get()
            "DELETE" -> rb.delete()
            else -> rb.method(method, (body?.toString() ?: "{}").toRequestBody("application/json".toMediaType()))
        }
        http.newCall(rb.build()).execute().use { r ->
            val text = r.body?.string().orEmpty()
            if (!r.isSuccessful) throw FormsApiException(r.code, runCatching { JSONObject(text).optString("error") }.getOrDefault("").ifBlank { "http_${r.code}" })
            text
        }
    }

    suspend fun forms(): List<FormSummary> = JSONArray(session.keep("forms" + "/api/forms") { call("GET", "/api/forms") }).objects().map(::summaryOf)

    suspend fun folders(): List<Folder> = JSONArray(session.keep("forms" + "/api/folders") { call("GET", "/api/folders") }).objects().map { Folder(it.optString("id"), it.optString("name")) }

    suspend fun form(id: String): FormDetail = detailOf(JSONObject(call("GET", "/api/forms/$id")))

    /** Opens (true) or closes (false) a published form for responses. */
    suspend fun setOpen(id: String, open: Boolean): FormDetail =
        detailOf(JSONObject(call("POST", "/api/forms/$id/" + if (open) "open" else "close")))

    suspend fun submissions(id: String, before: String? = null, limit: Int = 30): Page {
        val o = JSONObject(call("GET", "/api/forms/$id/submissions?limit=$limit" + (before?.let { "&before=$it" } ?: "")))
        return Page(o.optJSONArray("items").objects().map(::submissionOf), o.str("next"))
    }

    suspend fun submission(sid: String): Submission = submissionOf(JSONObject(call("GET", "/api/submissions/$sid")))

    suspend fun insights(id: String, days: Int = 30): Insights {
        val o = JSONObject(call("GET", "/api/forms/$id/insights?days=$days"))
        val t = o.optJSONObject("totals") ?: JSONObject()
        return Insights(
            days = o.optInt("days", days), views = t.optLong("views"), starts = t.optLong("starts"),
            responses = t.optLong("responses"), all = t.optLong("all_responses"), sampled = o.optLong("sampled"),
            fields = o.optJSONArray("fields").objects().map { f ->
                FieldInsight(
                    id = f.optString("id"), type = f.optString("type"), label = f.optString("label"), answered = f.optLong("answered"),
                    bars = f.optJSONArray("bars").objects().map { Bar(it.optString("label"), it.optLong("count")) },
                    average = f.optDouble("average").takeUnless { it.isNaN() }, max = f.optDouble("max").takeUnless { it.isNaN() },
                    min = f.optDouble("min").takeUnless { it.isNaN() }, samples = f.optJSONArray("samples").strings(),
                )
            },
        )
    }

    /** Downloads the CSV export into [dir]; gives the file. */
    suspend fun exportCsv(id: String, dir: File): File = withContext(Dispatchers.IO) {
        http.newCall(Request.Builder().url("$FORMS_BASE/api/forms/$id/export.csv").build()).execute().use { r ->
            if (!r.isSuccessful) throw FormsApiException(r.code, runCatching { JSONObject(r.body?.string().orEmpty()).optString("error") }.getOrDefault("").ifBlank { "http_${r.code}" })
            val name = r.header("Content-Disposition")?.let { Regex("filename=\"?([^\";]+)\"?").find(it)?.groupValues?.get(1) }
                ?.replace(Regex("[^A-Za-z0-9._-]"), "")?.takeIf { it.endsWith(".csv") } ?: "responses.csv"
            dir.mkdirs()
            val f = File(dir, name)
            f.outputStream().use { out -> r.body!!.byteStream().copyTo(out) }
            f
        }
    }

    /** A short-lived signed URL for an uploaded file in a response. */
    suspend fun fileUrl(sid: String, fileId: String): String = withContext(Dispatchers.IO) {
        noRedirects.newCall(Request.Builder().url("$FORMS_BASE/api/submissions/$sid/files/$fileId").build()).execute().use { r ->
            r.header("Location")?.takeIf { r.isRedirect } ?: throw FormsApiException(r.code,
                runCatching { JSONObject(r.body?.string().orEmpty()).optString("error") }.getOrDefault("").ifBlank { "http_${r.code}" })
        }
    }

    companion object {
        fun summaryOf(o: JSONObject) = FormSummary(
            id = o.optString("id"), title = o.optString("title").ifBlank { "Untitled form" }, folderId = o.str("folder_id"),
            slug = o.optString("slug"), status = o.optString("status"), access = o.optString("access"),
            submissions = o.optLong("submissions"), updated = time(o.optString("updated")),
            links = o.optJSONArray("links").strings(), role = o.str("role"),
            version = if (o.has("version") && !o.isNull("version")) o.optInt("version") else null,
        )

        /** Questions in answer order: the published version's first, then any only in the draft. */
        fun detailOf(o: JSONObject): FormDetail {
            val seen = HashSet<String>()
            val fields = listOfNotNull(o.optJSONObject("published_definition"), o.optJSONObject("definition"))
                .flatMap { it.optJSONArray("fields").objects() }
                .filter { it.optString("type") !in LAYOUT && seen.add(it.optString("id")) }
                .map { f ->
                    Field(f.optString("id"), f.optString("type"), f.optString("label"),
                        f.optJSONArray("options").objects().map { Option(it.optString("id"), it.optString("label")) },
                        if (f.has("max") && !f.isNull("max")) f.optInt("max") else null)
                }
            return FormDetail(summaryOf(o), fields)
        }

        fun submissionOf(o: JSONObject) = Submission(
            id = o.optString("id"), answers = o.optJSONObject("answers") ?: JSONObject(),
            submitter = o.str("submitter"), created = time(o.optString("created")), edited = o.optBoolean("edited"),
        )

        private val LAYOUT = setOf("section", "divider", "content", "page")
    }
}
