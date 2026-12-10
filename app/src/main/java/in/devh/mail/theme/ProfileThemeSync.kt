package `in`.devh.mail.theme

import android.content.Context
import android.util.Log
import `in`.devh.mail.core.data.auth.AccountManager
import `in`.devh.mail.core.data.auth.UserProfile
import `in`.devh.mail.core.data.settings.ThemePrefs
import `in`.devh.mail.core.data.settings.ThemeStore
import `in`.devh.mail.feature.calls.DevhSession
import `in`.devh.mail.security.SecurityUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Keeps each account's theme in step with profile.devh.in (`theme` in `/api/me`).
 *
 * - On start, for every devh account: push the local theme if it changed while offline,
 *   otherwise pull the server's and apply it.
 * - A new account (sign-in) starts with the device's look, then takes its profile's.
 * - A local change is saved at once (ThemeStore) and PATCHed shortly after; failures stay
 *   marked unsynced and are retried with backoff, and again on the next start.
 *
 * The profile service may be missing or down: every failure is quiet and the local theme stands.
 */
class ProfileThemeSync(
    private val context: Context,
    private val accounts: AccountManager,
    private val themes: ThemeStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val http = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS).build()
    private val locks = HashMap<String, Mutex>()
    private var retry: Job? = null

    @OptIn(FlowPreview::class)
    fun start() {
        // Start and sign-in: every time the set of accounts changes, sync the new ones.
        scope.launch {
            val seen = HashSet<String>()
            accounts.accountsFlow.map { list -> list.map { it.id }.toSet() }.distinctUntilChanged().collect { ids ->
                for (id in ids - seen) {
                    // After the first emission, a new id is a sign-in happening now.
                    val signingIn = seen.isNotEmpty()
                    if (signingIn) themes.seedAccount(id)
                    scope.launch { syncWhenSignedIn(id, waitForSignIn = signingIn) }
                }
                for (id in seen - ids) themes.forget(id)
                seen.clear(); seen.addAll(ids)
            }
        }
        // Local changes: push after the user stops fiddling with the picker.
        scope.launch {
            themes.localChanges.debounce(800).collect { id -> push(id) }
        }
    }

    private suspend fun syncWhenSignedIn(id: String, waitForSignIn: Boolean) {
        // Right after sign-in the devh session is created a moment after the account is added.
        val waits = if (waitForSignIn) listOf(0L, 3_000L, 10_000L, 30_000L) else listOf(0L)
        for (w in waits) {
            delay(w)
            val s = session(id) ?: continue
            if (s.cachedUser == null) continue
            sync(id)
            return
        }
    }

    /** Push if there is an unsynced local change, else pull. */
    suspend fun sync(id: String) = lock(id).withLock {
        if (themes.isDirty(id)) pushLocked(id) else pull(id)
    }

    private suspend fun push(id: String) = lock(id).withLock { pushLocked(id) }

    private suspend fun pull(id: String) {
        val me = call(id, "GET", null) ?: return
        val theme = me.optJSONObject("theme") ?: return
        themes.applyRemote(id, ThemePrefs.fromJson(theme))
    }

    private suspend fun pushLocked(id: String) {
        if (!themes.isDirty(id)) return
        val local = themes.current(id)
        val me = call(id, "PATCH", JSONObject().put("theme", local.toJson()))
        if (me == null) { scheduleRetry(); return }
        themes.markSynced(id, local)
    }

    private fun scheduleRetry() {
        if (retry?.isActive == true) return
        retry = scope.launch {
            for (wait in listOf(30_000L, 120_000L, 600_000L, 1_800_000L)) {
                delay(wait)
                val pending = accounts.getAccounts().map { it.id }.filter { themes.isDirty(it) }
                if (pending.isEmpty()) return@launch
                pending.forEach { push(it) }
            }
        }
    }

    /** One call to the profile API with the account's devh token. Null on any failure (offline, 404, signed out). */
    private suspend fun call(id: String, method: String, body: JSONObject?): JSONObject? = withContext(Dispatchers.IO) {
        val session = session(id) ?: return@withContext null
        if (session.cachedUser == null) return@withContext null // not a devh account; never send its password anywhere
        runCatching {
            var token = session.accessToken()
            repeat(2) { attempt ->
                val req = Request.Builder().url("$PROFILE_BASE/api/me").header("Authorization", "Bearer $token")
                    .method(method, body?.toString()?.toRequestBody(JSON))
                    .build()
                http.newCall(req).execute().use { r ->
                    if (r.code == 401 && attempt == 0) { token = session.refreshAfterUnauthorized(token); return@repeat }
                    if (!r.isSuccessful) { Log.i(TAG, "$method /api/me: HTTP ${r.code}"); return@runCatching null }
                    return@runCatching JSONObject(r.body?.string().orEmpty())
                }
            }
            null
        }.onFailure { Log.i(TAG, "$method /api/me failed: ${it.message}") }.getOrNull()
    }

    private suspend fun session(id: String): DevhSession? {
        val acc: UserProfile = accounts.getAccounts().firstOrNull { it.id == id } ?: return null
        return DevhSession.of(context, acc.id) {
            runCatching { SecurityUtil.decryptString(acc.refreshToken) }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { acc.email to it }
        }
    }

    @Synchronized private fun lock(id: String) = locks.getOrPut(id) { Mutex() }

    private companion object {
        const val TAG = "ProfileThemeSync"
        const val PROFILE_BASE = "https://profile.devh.in"
        val JSON = "application/json".toMediaType()
    }
}
