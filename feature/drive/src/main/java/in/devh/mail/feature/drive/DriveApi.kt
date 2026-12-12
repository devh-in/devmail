package `in`.devh.mail.feature.drive

import `in`.devh.mail.core.model.Brand

import `in`.devh.mail.feature.calls.DevhSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import okhttp3.Authenticator
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.URLEncoder
import java.time.Instant
import java.time.OffsetDateTime
import java.util.concurrent.TimeUnit

const val DRIVE_BASE = "https://drive.${Brand.DOMAIN}"

class DriveApiException(val status: Int, val code: String) : Exception(
    when (code) {
        "not_found" -> "That item no longer exists"
        "forbidden" -> "You don't have permission to do that"
        "bad_name" -> "That name can't be used"
        "not_a_folder" -> "That isn't a folder"
        "into_itself" -> "A folder can't be moved into itself"
        "pool_full" -> "devh Drive is full. Free up some space first"
        "too_many" -> "Too many links or people on this item"
        "not_in_org" -> "That person isn't in your organization"
        "parts_missing", "bad_part", "bad_part_size" -> "The upload was interrupted. Try again"
        "storage_failed" -> "Storage is having trouble. Try again"
        "not_in_trash" -> "That item isn't in the trash"
        "bad_origin" -> "Request was refused"
        else -> code.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
)

/** A file or folder. [expires]: the file deletes itself then (chat attachments). */
data class DNode(
    val id: String, val kind: String, val name: String, val size: Long, val mime: String, val parent: String?,
    val owner: String, val ownerEmail: String, val mine: Boolean, val shared: Boolean,
    val trashed: Instant?, val created: Instant, val updated: Instant, val expires: Instant?,
) {
    val isFolder get() = kind == "folder"
    val isImage get() = mime in setOf("image/png", "image/jpeg", "image/gif", "image/webp", "image/avif", "image/heic", "image/bmp")
}

data class Crumb(val id: String, val name: String)
data class Listing(val folder: DNode?, val role: String, val path: List<Crumb>, val items: List<DNode>)
data class DShare(val sub: String, val email: String, val name: String, val role: String)
data class DLink(val token: String, val url: String, val created: Instant, val expires: Instant?, val opened: Long)
data class Detail(val node: DNode, val role: String, val path: List<Crumb>, val shares: List<DShare>, val links: List<DLink>)
data class Usage(val used: Long, val total: Long, val mine: Long)
data class Member(val sub: String, val email: String, val name: String)

private fun time(s: String?): Instant? = s?.takeIf { it.isNotBlank() && it != "null" }?.let { runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() }
private fun JSONArray?.objects() = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
private fun JSONObject.str(k: String) = optString(k).takeIf { !isNull(k) && it.isNotEmpty() && it != "null" }
private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

/** devh Drive's REST API, with the account's devh token. */
class DriveApi(val session: DevhSession) {
    /** Also used by the image loader for thumbnails and previews. */
    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).writeTimeout(5, TimeUnit.MINUTES)
        .addInterceptor { chain ->
            val req = chain.request()
            if (!req.url.host.endsWith("drive.${Brand.DOMAIN}")) return@addInterceptor chain.proceed(req)
            chain.proceed(req.newBuilder().header("Authorization", "Bearer " + runBlocking { session.accessToken() }).build())
        }
        .authenticator(Authenticator { _, response ->
            if (response.priorResponse != null) return@Authenticator null
            val stale = response.request.header("Authorization")?.removePrefix("Bearer ")
            val fresh = runCatching { runBlocking { session.refreshAfterUnauthorized(stale) } }.getOrNull() ?: return@Authenticator null
            response.request.newBuilder().header("Authorization", "Bearer $fresh").build()
        })
        .build()

    private fun fail(code: Int, text: String): Nothing =
        throw DriveApiException(code, runCatching { JSONObject(text).optString("error") }.getOrDefault("").ifBlank { "http_$code" })

    private suspend fun call(method: String, path: String, body: JSONObject? = null): String = withContext(Dispatchers.IO) {
        val rb = Request.Builder().url(DRIVE_BASE + path)
        when (method) {
            "GET" -> rb.get()
            "DELETE" -> rb.delete()
            else -> rb.method(method, (body?.toString() ?: "{}").toRequestBody("application/json".toMediaType()))
        }
        http.newCall(rb.build()).execute().use { r ->
            val text = r.body?.string().orEmpty()
            if (!r.isSuccessful) fail(r.code, text)
            text
        }
    }

    fun contentUrl(id: String) = "$DRIVE_BASE/api/nodes/$id/content"

    /** A folder's contents (`parent`), or a view: mine, shared, recent, trash, search (with [q]). */
    suspend fun list(parent: String?, view: String = "mine", q: String? = null): Listing {
        val path = if (parent != null) "/api/nodes?parent=${enc(parent)}" else "/api/nodes?view=${enc(view)}" + (q?.let { "&q=${enc(it)}" } ?: "")
        val o = JSONObject(if (q == null) session.keep("drive$path") { call("GET", path) } else call("GET", path))
        return Listing(
            folder = o.optJSONObject("folder")?.let(::nodeOf), role = o.optString("role", "owner"),
            path = o.optJSONArray("path").objects().map { Crumb(it.optString("id"), it.optString("name")) },
            items = o.optJSONArray("items").objects().map(::nodeOf),
        )
    }

    suspend fun detail(id: String): Detail = detailOf(JSONObject(call("GET", "/api/nodes/$id")))
    suspend fun createFolder(name: String, parent: String?): DNode =
        nodeOf(JSONObject(call("POST", "/api/folders", JSONObject().put("name", name).put("parent", parent ?: JSONObject.NULL))))
    suspend fun rename(id: String, name: String): Detail = detailOf(JSONObject(call("PATCH", "/api/nodes/$id", JSONObject().put("name", name))))
    /** Moves into folder [to], or the top level when null. */
    suspend fun move(id: String, to: String?): Detail = detailOf(JSONObject(call("PATCH", "/api/nodes/$id", JSONObject().put("move_to", to ?: "root"))))
    suspend fun trash(id: String) { call("DELETE", "/api/nodes/$id") }
    suspend fun deleteForever(id: String) { call("DELETE", "/api/nodes/$id?forever=1") }
    suspend fun restore(id: String) { call("POST", "/api/nodes/$id/restore") }
    suspend fun emptyTrash() { call("DELETE", "/api/trash") }
    suspend fun usage(): Usage = JSONObject(call("GET", "/api/usage")).let { Usage(it.optLong("used"), it.optLong("total"), it.optLong("mine")) }
    suspend fun members(): List<Member> = JSONArray(call("GET", "/api/org/members")).objects()
        .map { Member(it.optString("sub"), it.optString("email"), it.optString("name").ifBlank { it.optString("email") }) }
    /** Replaces who the item is shared with: (sub, viewer|editor). */
    suspend fun setShares(id: String, shares: List<Pair<String, String>>): Detail = detailOf(JSONObject(call("PUT", "/api/nodes/$id/shares",
        JSONObject().put("shares", JSONArray(shares.map { JSONObject().put("sub", it.first).put("role", it.second) })))))
    /** A link anyone can open; [days] null = until removed. */
    suspend fun createLink(id: String, days: Int?): Detail =
        detailOf(JSONObject(call("POST", "/api/nodes/$id/links", JSONObject().apply { if (days != null) put("days", days) })))
    suspend fun deleteLink(token: String): Detail = detailOf(JSONObject(call("DELETE", "/api/links/${enc(token)}")))

    /**
     * Uploads in parts of the size the server asks for, each PUT straight to storage on a presigned URL,
     * reporting 0..1. The server wrote the file's row (owner, folder) when the upload started and checks
     * with storage itself before it makes it a file. Cancelling the coroutine before the last part stops it
     * and frees the reserved space; after the last part it is never cancelled (the server finishes it).
     */
    suspend fun upload(name: String, size: Long, mime: String, parent: String?, open: () -> InputStream, progress: (Float) -> Unit): DNode = withContext(Dispatchers.IO) {
        val start = JSONObject(call("POST", "/api/uploads", JSONObject().put("name", name).put("size", size).put("mime", mime).put("parent", parent ?: JSONObject.NULL)))
        val id = start.getString("id")
        val parts = start.optInt("parts")
        if (parts == 0) return@withContext nodeOf(start.getJSONObject("node"))
        val partSize = start.optLong("part_size", 8L shl 20)
        val job = currentCoroutineContext().job
        val urls = HashMap<Int, String>()
        fun lenOf(n: Int) = if (n == parts) (size - partSize * (parts - 1)).toInt() else partSize.toInt()
        suspend fun urlFor(n: Int, fresh: Boolean): String {
            if (fresh || n !in urls) {
                val want = if (fresh) listOf(n) else (n..minOf(parts, n + 15)).filter { it !in urls }
                val r = JSONObject(call("POST", "/api/uploads/$id/urls", JSONObject().put("parts", JSONArray(want)))).getJSONObject("urls")
                r.keys().forEach { k -> urls[k.toInt()] = r.getString(k) }
            }
            return urls.getValue(n)
        }
        suspend fun send(n: Int, buf: ByteArray, base: Long) {
            val len = buf.size
            val body = object : RequestBody() {
                override fun contentType() = null
                override fun contentLength() = len.toLong()
                override fun writeTo(sink: okio.BufferedSink) {
                    var off = 0
                    while (off < len) {
                        if (!job.isActive) throw IOException("Cancelled")
                        val c = minOf(64 * 1024, len - off)
                        sink.write(buf, off, c); off += c
                        progress(((base + off).toFloat() / size).coerceIn(0f, 1f))
                    }
                }
            }
            var attempt = 0
            while (true) {
                ensureActive()
                // a retry gets a new URL: the old one may have run out
                val url = urlFor(n, attempt > 0)
                val err: Exception = try {
                    http.newCall(Request.Builder().url(url).put(body).build()).execute().use { r ->
                        if (r.isSuccessful) { urls.remove(n); return }
                        DriveApiException(r.code, "storage_${r.code}")
                    }
                } catch (e: IOException) { e }
                val retry = err is IOException || (err is DriveApiException && (err.status >= 500 || err.status == 403 || err.status == 408 || err.status == 429))
                if (!job.isActive || !retry || ++attempt >= 5) throw err
                kotlinx.coroutines.delay(1000L * attempt)
            }
        }
        fun readFully(input: InputStream, len: Int): ByteArray {
            val buf = ByteArray(len)
            var got = 0
            while (got < len) {
                val r = input.read(buf, got, len - got)
                if (r < 0) throw IOException("The file changed while uploading")
                got += r
            }
            return buf
        }
        try {
            open().use { input ->
                var sent = 0L
                for (n in 1..parts) {
                    ensureActive()
                    send(n, readFully(input, lenOf(n)), sent)
                    sent += lenOf(n)
                }
            }
        } catch (e: Throwable) {
            withContext(NonCancellable) { runCatching { call("DELETE", "/api/uploads/$id") } }
            throw e
        }
        // every part is in storage: finish, never cancel (the server's janitor finishes it otherwise)
        withContext(NonCancellable) {
            var attempt = 0
            while (true) {
                val (code, text) = try {
                    http.newCall(Request.Builder().url("$DRIVE_BASE/api/uploads/$id").post(ByteArray(0).toRequestBody(null)).build()).execute().use { r -> r.code to r.body?.string().orEmpty() }
                } catch (e: IOException) {
                    if (++attempt >= 4) throw e
                    kotlinx.coroutines.delay(1000L * attempt); continue
                }
                if (code in 200..299) return@withContext nodeOf(JSONObject(text))
                val o = runCatching { JSONObject(text) }.getOrNull()
                if (++attempt >= 4 || (code in 400..499 && o?.optString("error") != "parts_missing")) fail(code, text)
                val missing = o?.optJSONArray("parts")?.let { a -> (0 until a.length()).map { a.getInt(it) } }.orEmpty()
                if (missing.isNotEmpty()) open().use { input ->
                    var at = 0L
                    for (n in missing.sorted()) {
                        val from = partSize * (n - 1)
                        while (at < from) { val k = input.skip(from - at); if (k <= 0) throw IOException("The file changed while uploading"); at += k }
                        send(n, readFully(input, lenOf(n)), from)
                        at += lenOf(n)
                    }
                } else kotlinx.coroutines.delay(1000L * attempt)
            }
            @Suppress("UNREACHABLE_CODE") error("unreachable")
        }
    }

    /** Downloads the file into [dest], reporting 0..1. Cancelling the coroutine stops it. */
    suspend fun download(id: String, size: Long, dest: File, progress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        val tmp = File(dest.parentFile, dest.name + ".part")
        dest.parentFile?.mkdirs()
        val call = http.newCall(Request.Builder().url(contentUrl(id) + "?dl=1").get().build())
        val job = currentCoroutineContext().job
        val h = job.invokeOnCompletion { if (it != null) call.cancel() }
        try {
            call.execute().use { r ->
                if (!r.isSuccessful) fail(r.code, r.body?.string().orEmpty())
                val body = r.body ?: throw IOException("Empty response")
                val total = body.contentLength().takeIf { it > 0 } ?: size
                body.byteStream().use { input ->
                    tmp.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024); var got = 0L
                        while (true) {
                            if (!isActive) throw kotlinx.coroutines.CancellationException()
                            val n = input.read(buf); if (n < 0) break
                            out.write(buf, 0, n); got += n
                            if (total > 0) progress((got.toFloat() / total).coerceIn(0f, 1f))
                        }
                    }
                }
            }
            if (!tmp.renameTo(dest)) { tmp.copyTo(dest, overwrite = true); tmp.delete() }
        } catch (e: Throwable) {
            tmp.delete(); throw e
        } finally {
            h.dispose()
        }
    }

    companion object {
        fun nodeOf(o: JSONObject): DNode {
            val created = time(o.optString("created")) ?: Instant.EPOCH
            return DNode(
                id = o.optString("id"), kind = o.optString("kind"), name = o.optString("name"), size = o.optLong("size"),
                mime = o.optString("mime"), parent = o.str("parent"), owner = o.optString("owner"), ownerEmail = o.optString("owner_email"),
                mine = o.optBoolean("mine"), shared = o.optBoolean("shared"), trashed = time(o.str("trashed")),
                created = created, updated = time(o.str("updated")) ?: created, expires = time(o.str("expires")),
            )
        }

        fun detailOf(o: JSONObject) = Detail(
            node = nodeOf(o), role = o.optString("role", "viewer"),
            path = o.optJSONArray("path").objects().map { Crumb(it.optString("id"), it.optString("name")) },
            shares = o.optJSONArray("shares").objects().map { DShare(it.optString("sub"), it.optString("email"), it.optString("name").ifBlank { it.optString("email") }, it.optString("role")) },
            links = o.optJSONArray("links").objects().map {
                DLink(it.optString("token"), it.optString("url"), time(it.optString("created")) ?: Instant.EPOCH, time(it.str("expires")), it.optLong("opened"))
            },
        )
    }
}
