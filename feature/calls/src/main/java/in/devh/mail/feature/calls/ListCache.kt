package `in`.devh.mail.feature.calls

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

/** Present while a screen asks for what was on disk last time, instead of the network. */
private object CacheOnly : AbstractCoroutineContextElement(Key), CoroutineContext.Element

private object Key : CoroutineContext.Key<CacheOnly>

/**
 * The last answer of each list request, so screens open filled and then update.
 * An API wraps a list request in [keep]; a screen reads it back with `cached { api.list() }`.
 */
class ListCache(private val dir: File) {
    suspend fun keep(key: String, fetch: suspend () -> String): String {
        val file = File(dir, MessageDigest.getInstance("SHA-256").digest(key.toByteArray()).joinToString("") { "%02x".format(it) })
        if (currentCoroutineContext()[Key] != null) return file.readText()
        return fetch().also { body -> runCatching { dir.mkdirs(); file.writeText(body) } }
    }

    /** What [block] gave last time, or null when it isn't on disk (or no longer parses). */
    suspend fun <T> cached(block: suspend () -> T): T? = runCatching { withContext(CacheOnly) { block() } }.getOrNull()

    fun clear() { dir.deleteRecursively() }
}
