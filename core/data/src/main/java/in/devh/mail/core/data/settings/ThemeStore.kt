package `in`.devh.mail.core.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import `in`.devh.mail.core.data.auth.AccountManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * How the app looks for one account. Mirrors `theme` in profile.devh.in's `/api/me`:
 * [style] `material` | `shell`, [mode] `system` | `light` | `dark`, [amoled] pure black dark
 * surfaces, [dynamic] wallpaper colours (Monet; [seed] is ignored while on), [seed] `#rrggbb`.
 */
data class ThemePrefs(
    val style: String = "material",
    val mode: String = "system",
    val amoled: Boolean = false,
    val dynamic: Boolean = true,
    val seed: String = DEFAULT_SEED,
    /** Material only: the bottom bar as a floating liquid-glass pill. */
    val glass: Boolean = false,
    /** Look of the glass bar: `devh` (full-width capsule) or `nova` (SukiSU Nova's compact pill). */
    val glassStyle: String = "devh",
    /** Material bottom bar: destination keys, `mail` first, at most five (see [NAV_ITEMS]). */
    val nav: List<String> = DEFAULT_NAV,
) {
    val shell: Boolean get() = style == "shell"

    fun toJson(): JSONObject = JSONObject()
        .put("style", style).put("mode", mode).put("amoled", amoled).put("dynamic", dynamic).put("seed", seed).put("glass", glass).put("glass_style", glassStyle).put("nav", org.json.JSONArray(nav))

    /** The seed as ARGB, falling back to the default for anything that isn't `#rrggbb`. */
    val seedArgb: Int get() = parseHex(seed) ?: parseHex(DEFAULT_SEED)!!

    companion object {
        const val DEFAULT_SEED = "#6750a4"
        val NAV_ITEMS = listOf("mail", "chat", "meet", "calendar", "drive", "forms", "docs")
        val DEFAULT_NAV = listOf("mail", "chat", "meet")

        /** A valid bar: `mail` first, known keys, no repeats, at most five. */
        fun cleanNav(list: List<String>): List<String> {
            val out = (listOf("mail") + list).filter { it in NAV_ITEMS }.distinct().take(5)
            return out
        }

        fun parseHex(s: String?): Int? {
            val h = s?.trim()?.removePrefix("#") ?: return null
            if (h.length != 6 || h.any { it.lowercaseChar() !in "0123456789abcdef" }) return null
            return (0xFF000000 or h.toLong(16)).toInt()
        }

        fun hexOf(argb: Int): String = "#%06x".format(argb and 0xFFFFFF)

        /** Reads a theme object; unknown or missing fields keep [base]'s values. */
        fun fromJson(j: JSONObject?, base: ThemePrefs = ThemePrefs()): ThemePrefs {
            if (j == null) return base
            return ThemePrefs(
                style = j.optString("style").lowercase().takeIf { it == "material" || it == "shell" } ?: base.style,
                mode = j.optString("mode").lowercase().takeIf { it == "system" || it == "light" || it == "dark" } ?: base.mode,
                amoled = if (j.has("amoled") && !j.isNull("amoled")) j.optBoolean("amoled") else base.amoled,
                dynamic = if (j.has("dynamic") && !j.isNull("dynamic")) j.optBoolean("dynamic") else base.dynamic,
                seed = j.optString("seed").takeIf { parseHex(it) != null }?.lowercase() ?: base.seed,
                glass = if (j.has("glass") && !j.isNull("glass")) j.optBoolean("glass") else base.glass,
                glassStyle = j.optString("glass_style").takeIf { it == "devh" || it == "nova" } ?: base.glassStyle,
                nav = j.optJSONArray("nav")?.let { a -> cleanNav((0 until a.length()).map { a.optString(it) }) } ?: base.nav,
            )
        }
    }
}

private val Context.themeStore: DataStore<Preferences> by preferencesDataStore(name = "theme_prefs")

/**
 * Theme per account. The active account's theme is the app's theme, so switching account
 * switches the look. Changes are saved here first and marked unsynced; the app's profile sync
 * pushes them to profile.devh.in and pulls the server's copy when nothing local is pending.
 */
class ThemeStore(
    private val context: Context,
    private val settings: SettingsDataStore,
    private val accounts: AccountManager,
) {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val store get() = context.themeStore

    private fun themeKey(account: String?) = stringPreferencesKey("theme_" + (account ?: DEVICE))
    private fun dirtyKey(account: String?) = booleanPreferencesKey("dirty_" + (account ?: DEVICE))

    /** The signed-in account whose theme applies, or null when nobody is signed in. */
    val activeAccountId: StateFlow<String?> = accounts.activeAccountFlow
        .map { it?.id }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, null)

    /** Emits an account id each time that account's theme is changed locally (for the sync). */
    val localChanges = MutableSharedFlow<String>(extraBufferCapacity = 8)

    /** The theme to draw with. Null until the stored value has been read (keeps the splash up). */
    val active: StateFlow<ThemePrefs?> = combine(accounts.activeAccountFlow.map { it?.id }, store.data, settings.legacyTheme) { id, prefs, legacy ->
        prefs[themeKey(id)]?.let { decode(it) } ?: prefs[themeKey(null)]?.let { decode(it) } ?: legacy ?: ThemePrefs()
    }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, null)

    init {
        // An install that chose a look before themes were per account keeps it: the old app-wide
        // choice becomes each account's theme and is pushed to the profile on the next sync.
        scope.launch {
            val legacy = settings.legacyTheme.first() ?: return@launch
            val ids = accounts.getAccounts().map { it.id }
            store.edit { p ->
                if (p[themeKey(null)] == null) p[themeKey(null)] = legacy.toJson().toString()
                for (id in ids) if (p[themeKey(id)] == null) { p[themeKey(id)] = legacy.toJson().toString(); p[dirtyKey(id)] = true }
            }
            settings.clearLegacyTheme()
        }
    }

    fun themeFor(account: String): Flow<ThemePrefs> = store.data.map { p -> p[themeKey(account)]?.let { decode(it) } ?: p[themeKey(null)]?.let { decode(it) } ?: ThemePrefs() }

    suspend fun isDirty(account: String): Boolean = store.data.first()[dirtyKey(account)] == true

    suspend fun current(account: String): ThemePrefs = themeFor(account).first()

    /** Changes the active account's theme: saved now, synced after. */
    fun update(change: (ThemePrefs) -> ThemePrefs) {
        scope.launch {
            val id = activeAccountId.value ?: accounts.getActiveAccount()?.id
            val next = change(active.value ?: ThemePrefs())
            store.edit { p ->
                p[themeKey(id)] = next.toJson().toString()
                // The device default follows the last choice, for sign-in screens and new accounts.
                p[themeKey(null)] = next.toJson().toString()
                if (id != null) p[dirtyKey(id)] = true
            }
            if (id != null) localChanges.tryEmit(id)
        }
    }

    /** The server's theme for [account]; ignored while a local change is still waiting to sync. */
    suspend fun applyRemote(account: String, theme: ThemePrefs) {
        store.edit { p ->
            if (p[dirtyKey(account)] == true) return@edit
            p[themeKey(account)] = theme.toJson().toString()
        }
    }

    /** [sent] reached the server: clear the pending flag unless it changed again meanwhile. */
    suspend fun markSynced(account: String, sent: ThemePrefs) {
        store.edit { p ->
            val now = p[themeKey(account)]?.let { decode(it) }
            if (now == null || now == sent) p[dirtyKey(account)] = false
        }
    }

    /** A new account starts with the device's current look until its profile says otherwise. */
    suspend fun seedAccount(account: String) {
        store.edit { p -> if (p[themeKey(account)] == null) p[themeKey(null)]?.let { p[themeKey(account)] = it } }
    }

    suspend fun forget(account: String) {
        store.edit { p -> p.remove(themeKey(account)); p.remove(dirtyKey(account)) }
    }

    private fun decode(s: String): ThemePrefs? = runCatching { ThemePrefs.fromJson(JSONObject(s)) }.getOrNull()

    private companion object { const val DEVICE = "_device" }
}
