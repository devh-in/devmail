package `in`.devh.mail.ui.design

import `in`.devh.mail.core.model.Brand

import android.net.Uri
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/** What profile.devh.in says about a signed-in account: its name and picture. */
data class DevhProfile(val sub: String, val email: String, val name: String, val avatar: String?)

/**
 * The signed-in accounts' devh profiles (from profile.devh.in `/api/me`), by mail address,
 * as Compose state so every avatar and name that reads them updates when they change.
 * feature/profile fills and persists it; anything can read it.
 */
object DevhProfiles {
    const val BASE = "https://profile.${Brand.DOMAIN}"

    private val byEmail = mutableStateMapOf<String, DevhProfile>()
    /** Avatar URLs that answered 404 (or failed) this run: not asked again. */
    private val misses: MutableSet<String> = java.util.Collections.synchronizedSet(HashSet())

    /** The active account's mail address; the inbox avatar shows its picture. */
    var activeEmail: String? by mutableStateOf(null)

    fun get(email: String?): DevhProfile? = email?.let { byEmail[it.lowercase()] }

    fun put(p: DevhProfile) { byEmail[p.email.lowercase()] = p }
    fun putAll(ps: Collection<DevhProfile>) { ps.forEach(::put) }
    fun remove(email: String) { byEmail.remove(email.lowercase()) }

    /** The account's picture, or null (show the initial) when it has none or isn't known yet. */
    fun avatarFor(email: String?): String? = get(email)?.avatar?.takeIf { it.isNotBlank() }

    /** The account's devh name, or null when it isn't known. */
    fun nameFor(email: String?): String? = get(email)?.name?.takeIf { it.isNotBlank() }

    /** Anyone's picture by sub; 404 (initial fallback) when they have none. */
    fun avatarBySub(sub: String?): String? = sub?.takeIf { it.isNotBlank() }?.let { "$BASE/api/avatar/${Uri.encode(it)}" }?.takeUnless { it in misses }

    /**
     * Anyone's picture by mail address; 404 (initial fallback) when they have none. Only asked
     * for addresses on devh-hosted domains (devh.in and the signed-in accounts' domains).
     */
    fun avatarByEmail(email: String?): String? {
        val e = email?.trim()?.lowercase()?.takeIf { it.contains('@') } ?: return null
        get(e)?.let { return it.avatar }
        val domain = e.substringAfterLast('@')
        if (domain != "${Brand.DOMAIN}" && byEmail.keys.none { it.substringAfterLast('@') == domain }) return null
        return "$BASE/api/avatar?email=${Uri.encode(e)}".takeUnless { it in misses }
    }

    fun miss(url: String) { misses += url }
}
