package `in`.devh.mail.feature.profile

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import `in`.devh.mail.feature.calls.DevhSession
import `in`.devh.mail.ui.design.DevhProfile
import `in`.devh.mail.ui.design.DevhProfiles
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import java.io.File

private val Context.profileStore: DataStore<Preferences> by preferencesDataStore(name = "devh_profiles")

/**
 * Each signed-in account's `/api/me` (name and picture): kept in memory ([DevhProfiles], which
 * the avatars read) and in DataStore, so pictures show at once on the next start. Refreshed from
 * profile.devh.in on every app start and after each change on the profile screen.
 */
object ProfileStore {
    private fun key(email: String) = stringPreferencesKey("me." + email.lowercase())
    @Volatile private var loaded = false

    /** The backend for an account: the real service, or the stand-in when a debug build asks for it. */
    fun backend(context: Context, session: DevhSession, email: String): ProfileBackend =
        if (useFake(context)) fakes.getOrPut(email.lowercase()) { FakeProfileBackend(email) } else ProfileApi(session)

    private val fakes = HashMap<String, FakeProfileBackend>()
    private fun useFake(context: Context) =
        (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0 && File(context.filesDir, "profile_fake").exists()

    /** Puts the saved profiles into memory (once). */
    suspend fun load(context: Context) {
        if (loaded) return
        val prefs = context.applicationContext.profileStore.data.first()
        DevhProfiles.putAll(prefs.asMap().mapNotNull { (k, v) ->
            if (!k.name.startsWith("me.")) null else runCatching {
                val o = JSONObject(v as String)
                DevhProfile(o.optString("sub"), k.name.removePrefix("me."), o.optString("name"), o.optString("avatar").takeIf { it.isNotBlank() && it != "null" })
            }.getOrNull()
        })
        loaded = true
    }

    /** Remembers [me] for the account signed in as [accountEmail]. */
    suspend fun save(context: Context, accountEmail: String, me: Me) {
        DevhProfiles.put(DevhProfile(me.sub, accountEmail.lowercase(), me.name, me.avatar))
        context.applicationContext.profileStore.edit {
            it[key(accountEmail)] = JSONObject().put("sub", me.sub).put("email", me.email).put("name", me.name).put("avatar", me.avatar ?: JSONObject.NULL).toString()
        }
    }

    suspend fun forget(context: Context, accountEmail: String) {
        DevhProfiles.remove(accountEmail)
        context.applicationContext.profileStore.edit { it.remove(key(accountEmail)) }
    }

    /** Loads the saved profiles, then asks profile.devh.in for each account's. Failures keep what was saved. */
    suspend fun refreshAll(context: Context, accounts: List<Pair<String, DevhSession>>) {
        runCatching { load(context) }
        for ((email, session) in accounts) {
            runCatching { backend(context, session, email).me() }.onSuccess { save(context, email, it) }
        }
    }
}
