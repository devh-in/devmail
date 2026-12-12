package `in`.devh.mail.feature.calls

import `in`.devh.mail.core.model.Brand

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

const val DEVH_AUTH_BASE = "https://mail.${Brand.DOMAIN}/webmail/devh"
const val DEVH_CLIENT_ID = "devh-android"

data class DevhOrg(val id: String, val owner: Boolean)
data class DevhUser(val sub: String, val email: String, val name: String, val kind: String, val orgs: List<DevhOrg>)

/** Failure from the devh token endpoint. [code] is the OAuth error (invalid_grant, slow_down, ...). */
class DevhAuthException(val code: String, message: String) : Exception(message) {
    val isBadCredentials get() = code == "invalid_grant"
}

/** Source of the stored mail credentials (email, password) for silent re-sign-in. */
fun interface DevhCredentials { suspend fun get(): Pair<String, String>? }

private val authHttp: OkHttpClient by lazy {
    OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build()
}

private object TokenStore {
    @Volatile private var prefs: SharedPreferences? = null
    fun get(context: Context): SharedPreferences = prefs ?: synchronized(this) {
        prefs ?: EncryptedSharedPreferences.create(
            context.applicationContext, "devh_tokens",
            MasterKey.Builder(context.applicationContext).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        ).also { prefs = it }
    }
}

/**
 * One devh sign-in per mail account: password grant with the mail credentials, 1 h access
 * tokens refreshed (serialised) before they expire, silent re-login if the refresh token dies.
 */
class DevhSession private constructor(
    private val context: Context,
    val accountKey: String,
    private val credentials: DevhCredentials
) {
    private val mutex = Mutex()
    private val prefs get() = TokenStore.get(context)
    private fun k(name: String) = "$accountKey.$name"

    private val lists = ListCache(java.io.File(context.cacheDir, "lists/$accountKey"))
    /** Keeps a list request's answer for next time (per org). */
    suspend fun keep(key: String, fetch: suspend () -> String): String = lists.keep("$activeOrg|$key", fetch)
    /** The same request's last answer, without the network; null when there is none. */
    suspend fun <T> cached(block: suspend () -> T): T? = lists.cached(block)

    val activeOrg: String? get() = prefs.getString(k("org"), null)
    fun setActiveOrg(id: String?) { prefs.edit().apply { if (id == null) remove(k("org")) else putString(k("org"), id) }.apply() }

    val cachedUser: DevhUser? get() = prefs.getString(k("user"), null)?.let { runCatching { parseUser(JSONObject(it)) }.getOrNull() }

    /** Sign in with the given mail credentials (right after IMAP login). Never retried automatically. */
    suspend fun signIn(email: String, password: String): DevhUser = mutex.withLock { passwordGrant(email, password) }

    /** A currently valid access token, signing in or refreshing as needed. */
    suspend fun accessToken(): String = mutex.withLock {
        val token = prefs.getString(k("access"), null)
        val exp = prefs.getLong(k("exp"), 0)
        if (token != null && exp - System.currentTimeMillis() > 120_000) return token
        refreshLocked()
    }

    /** Called after a 401: refresh unless somebody already did. */
    suspend fun refreshAfterUnauthorized(stale: String?): String = mutex.withLock {
        val cur = prefs.getString(k("access"), null)
        if (cur != null && cur != stale) cur else refreshLocked()
    }

    private suspend fun refreshLocked(): String {
        val refresh = prefs.getString(k("refresh"), null)
        if (refresh != null) {
            try {
                return tokenRequest(
                    FormBody.Builder().add("grant_type", "refresh_token").add("client_id", DEVH_CLIENT_ID)
                        .add("refresh_token", refresh).build()
                ).first
            } catch (e: DevhAuthException) {
                if (!e.isBadCredentials) throw e
                clearLocal()
            }
        }
        val (email, password) = credentials.get() ?: throw DevhAuthException("invalid_grant", "Sign in required")
        passwordGrant(email, password)
        return prefs.getString(k("access"), null) ?: throw DevhAuthException("invalid_grant", "Sign in required")
    }

    private suspend fun passwordGrant(email: String, password: String): DevhUser = tokenRequest(
        FormBody.Builder().add("grant_type", "password").add("client_id", DEVH_CLIENT_ID)
            .add("username", email).add("password", password).build()
    ).second

    private suspend fun tokenRequest(body: FormBody): Pair<String, DevhUser> = withContext(Dispatchers.IO) {
        val req = Request.Builder().url("$DEVH_AUTH_BASE/token").post(body).build()
        authHttp.newCall(req).execute().use { r ->
            val text = r.body?.string().orEmpty()
            val json = runCatching { JSONObject(text) }.getOrNull()
            if (!r.isSuccessful || json == null) {
                val code = json?.optString("error").orEmpty().ifBlank { "http_${r.code}" }
                val msg = when {
                    code == "invalid_grant" && json?.optString("error_description").orEmpty().contains("disabled") -> "This account is disabled"
                    code == "invalid_grant" -> "Wrong email or password"
                    code == "slow_down" -> "Too many attempts. Wait a moment and try again."
                    else -> json?.optString("error_description").orEmpty().ifBlank { "Sign-in failed (${r.code})" }
                }
                throw DevhAuthException(code, msg)
            }
            val access = json.getString("access_token")
            val user = parseUser(json.getJSONObject("user"))
            prefs.edit()
                .putString(k("access"), access)
                .putString(k("refresh"), json.getString("refresh_token"))
                .putLong(k("exp"), System.currentTimeMillis() + json.optLong("expires_in", 3600) * 1000)
                .putString(k("user"), json.getJSONObject("user").toString())
                .apply()
            access to user
        }
    }

    suspend fun me(): DevhUser = withContext(Dispatchers.IO) {
        var token = accessToken()
        repeat(2) { attempt ->
            val req = Request.Builder().url("$DEVH_AUTH_BASE/me").header("Authorization", "Bearer $token").build()
            authHttp.newCall(req).execute().use { r ->
                if (r.code == 401 && attempt == 0) { token = refreshAfterUnauthorized(token); return@repeat }
                if (!r.isSuccessful) throw DevhAuthException("http_${r.code}", "Couldn't load your devh profile")
                val j = JSONObject(r.body?.string().orEmpty())
                prefs.edit().putString(k("user"), j.toString()).apply()
                return@withContext parseUser(j)
            }
        }
        throw DevhAuthException("invalid_grant", "Sign in required")
    }

    suspend fun signOut() = mutex.withLock {
        val refresh = prefs.getString(k("refresh"), null)
        val access = prefs.getString(k("access"), null)
        clearLocal()
        withContext(Dispatchers.IO) {
            for (t in listOfNotNull(refresh, access)) runCatching {
                authHttp.newCall(
                    Request.Builder().url("$DEVH_AUTH_BASE/revoke")
                        .post(FormBody.Builder().add("client_id", DEVH_CLIENT_ID).add("token", t).build()).build()
                ).execute().close()
            }
        }
    }

    private fun clearLocal() {
        lists.clear()
        prefs.edit().remove(k("access")).remove(k("refresh")).remove(k("exp")).remove(k("user")).apply()
    }

    companion object {
        private val sessions = HashMap<String, DevhSession>()

        @Synchronized
        fun of(context: Context, accountKey: String, credentials: DevhCredentials): DevhSession =
            sessions.getOrPut(accountKey) { DevhSession(context.applicationContext, accountKey, credentials) }

        private fun parseUser(j: JSONObject) = DevhUser(
            sub = j.optString("sub"), email = j.optString("email"),
            name = j.optString("name").ifBlank { j.optString("email") }, kind = j.optString("kind", "user"),
            orgs = j.optJSONArray("orgs")?.let { a ->
                (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { DevhOrg(it.optString("id"), it.optBoolean("owner")) }
            } ?: emptyList()
        )
    }
}
