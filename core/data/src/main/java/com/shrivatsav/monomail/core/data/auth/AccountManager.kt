package com.shrivatsav.monomail.core.data.auth
import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import com.shrivatsav.monomail.security.SecurityUtil
import com.shrivatsav.monomail.core.network.provider.ProviderCache
private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "auth_prefs")
class AccountManager(private val context: Context) {
    data class TimestampAdvance(
        val previousTimestamp: Long?,
        val advanced: Boolean
    )

    companion object {
        private const val TAG = "AccountManager"
        private val KEY_ACCOUNTS_JSON = stringPreferencesKey("accounts_json")
        private val KEY_ACTIVE_ACCOUNT_ID = stringPreferencesKey("active_account_id")
    }
    private val gson = Gson()

    // Emits true when SecurityUtil.decryptString fails (e.g. KeyStore corruption),
    // allowing the UI to show a specific error instead of a silent empty state.
    private val _decryptionFailed = MutableStateFlow(false)
    val decryptionFailed: StateFlow<Boolean> = _decryptionFailed.asStateFlow()
    fun clearDecryptionFailed() { _decryptionFailed.value = false }

    suspend fun getAccounts(): List<UserProfile> {
        val prefs = context.dataStore.data.first()
        val json = prefs[KEY_ACCOUNTS_JSON]
        if (json != null) {
            val decryptedJson = SecurityUtil.decryptString(json)
            if (decryptedJson == null) {
                Log.w(TAG, "Failed to decrypt accounts data — treating as corrupt")
                _decryptionFailed.value = true
                return emptyList()
            }
            val type = object : TypeToken<List<UserProfile>>() {}.type
            try {
                return gson.fromJson<List<UserProfile>>(decryptedJson, type).filter { it.provider == "imap" }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to deserialize accounts data", e)
                return emptyList()
            }
        }
        return emptyList()
    }
    suspend fun addAccount(profile: UserProfile) {
        // Cap at 10 accounts to prevent runaway storage
        context.dataStore.edit { prefs ->
            val json = prefs[KEY_ACCOUNTS_JSON]
            val accounts = if (json != null) {
                val decryptedJson = SecurityUtil.decryptString(json)
                if (decryptedJson == null) {
                    Log.w(TAG, "Failed to decrypt accounts in addAccount — treating as corrupt")
                    _decryptionFailed.value = true
                    error("Could not decrypt saved accounts")
                }
                gson.fromJson(decryptedJson, Array<UserProfile>::class.java).toMutableList()
            } else {
                mutableListOf()
            }
            val index = accounts.indexOfFirst { it.email == profile.email && it.provider == profile.provider }
            check(index != -1 || accounts.count { it.provider == "imap" } < 10) { "Account limit reached (10)" }
            if (index != -1) {
                accounts[index] = profile
            } else {
                accounts.add(profile)
            }
            // Propagate save failures so sign-in cannot succeed without saved credentials.
            try {
                val serialized = gson.toJson(accounts)
                prefs[KEY_ACCOUNTS_JSON] = SecurityUtil.encryptString(serialized)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to serialize/encrypt accounts on add", e)
                throw e
            }
            ProviderCache.invalidate(profile.id)
        }
    }
    suspend fun removeAccount(accountId: String) {
        context.dataStore.edit { prefs ->
            val json = prefs[KEY_ACCOUNTS_JSON]
            if (json != null) {
                val decryptedJson = SecurityUtil.decryptString(json)
                if (decryptedJson == null) {
                    Log.w(TAG, "Failed to decrypt accounts in removeAccount — treating as corrupt")
                    _decryptionFailed.value = true
                    return@edit
                }
                val accounts = gson.fromJson(decryptedJson, Array<UserProfile>::class.java).toMutableList()
                accounts.removeAll { it.id == accountId }
                try { prefs[KEY_ACCOUNTS_JSON] = SecurityUtil.encryptString(gson.toJson(accounts)) } catch (e: Exception) { Log.e(TAG, "Failed to serialize accounts", e) }
            }
            if (prefs[KEY_ACTIVE_ACCOUNT_ID] == accountId) {
                prefs.remove(KEY_ACTIVE_ACCOUNT_ID)
            }
        }
    }
    suspend fun getActiveAccount(): UserProfile? {
        val prefs = context.dataStore.data.first()
        val json = prefs[KEY_ACCOUNTS_JSON] ?: return null
        val decryptedJson = SecurityUtil.decryptString(json)
        if (decryptedJson == null) {
            Log.w(TAG, "Failed to decrypt accounts data in getActiveAccount")
            _decryptionFailed.value = true
            return null
        }
        val type = object : TypeToken<List<UserProfile>>() {}.type
        val accounts: List<UserProfile> = try {
            gson.fromJson<List<UserProfile>>(decryptedJson, type).filter { it.provider == "imap" }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to deserialize accounts in getActiveAccount", e)
            return null
        }
        if (accounts.isEmpty()) return null
        val activeId = prefs[KEY_ACTIVE_ACCOUNT_ID]
        return accounts.find { it.id == activeId } ?: accounts.first()
    }
    suspend fun setActiveAccountId(accountId: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_ACTIVE_ACCOUNT_ID] = accountId
        }
    }
    suspend fun clearAll() {
        context.dataStore.edit { it.clear() }
    }
    /**
     * Atomically advances the notification watermark for an account.
     *
     * Push, periodic, and adaptive sync can overlap. DataStore serializes
     * [edit] calls, ensuring that only one worker claims a newer timestamp.
     */
    suspend fun advanceLastKnownEmailTimestamp(accountId: String, timestamp: Long): TimestampAdvance {
        var result = TimestampAdvance(previousTimestamp = null, advanced = false)
        context.dataStore.edit { prefs ->
            val key = stringPreferencesKey("last_timestamp_$accountId")
            val previous = prefs[key]?.toLongOrNull()
            val advanced = previous == null || timestamp > previous
            if (advanced) prefs[key] = timestamp.toString()
            result = TimestampAdvance(previousTimestamp = previous, advanced = advanced)
        }
        return result
    }
    suspend fun getLastActiveTime(): Long {
        val prefs = context.dataStore.data.first()
        val stored = prefs[stringPreferencesKey("last_active_time")]
        return stored?.toLongOrNull() ?: 0L
    }
    suspend fun setLastActiveTime(time: Long) {
        context.dataStore.edit { prefs ->
            prefs[stringPreferencesKey("last_active_time")] = time.toString()
        }
    }
    val accountsFlow: Flow<List<UserProfile>> = context.dataStore.data.map { prefs ->
        val json = prefs[KEY_ACCOUNTS_JSON] ?: return@map emptyList()
        val decryptedJson = SecurityUtil.decryptString(json)
        if (decryptedJson == null) {
            Log.w(TAG, "Failed to decrypt accounts data in accountsFlow")
            _decryptionFailed.value = true
            return@map emptyList()
        }
        val type = object : TypeToken<List<UserProfile>>() {}.type
        try { gson.fromJson<List<UserProfile>>(decryptedJson, type).filter { it.provider == "imap" } } catch (e: Exception) { emptyList() }
    }
    val activeAccountFlow: Flow<UserProfile?> = context.dataStore.data.map { prefs ->
        val json = prefs[KEY_ACCOUNTS_JSON] ?: return@map null
        val decryptedJson = SecurityUtil.decryptString(json)
        if (decryptedJson == null) {
            Log.w(TAG, "Failed to decrypt accounts data in activeAccountFlow")
            _decryptionFailed.value = true
            return@map null
        }
        val type = object : TypeToken<List<UserProfile>>() {}.type
        val accounts: List<UserProfile> = try { gson.fromJson<List<UserProfile>>(decryptedJson, type).filter { it.provider == "imap" } } catch (e: Exception) { emptyList() }
        if (accounts.isEmpty()) return@map null
        val activeId = prefs[KEY_ACTIVE_ACCOUNT_ID]
        accounts.find { it.id == activeId } ?: accounts.first()
    }
}
