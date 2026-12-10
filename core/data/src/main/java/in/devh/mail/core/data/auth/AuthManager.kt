package `in`.devh.mail.core.data.auth
import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import `in`.devh.mail.core.data.worker.NotificationChannelManager
import `in`.devh.mail.core.data.push.PushNotificationManager

data class ReauthInfo(val email: String, val provider: String)
class AuthManager(
    private val context: Context,
    private val accountManager: AccountManager,
    private val pushNotificationManager: PushNotificationManager,
    private val database: `in`.devh.mail.core.database.local.AppDatabase
) {
    companion object {
        private const val TAG = "AuthManager"
        private const val PUSH_REGISTRATION_FAILED = "registerForPushNotifications failed"
    }
    private val _isSignedIn = MutableStateFlow(false)
    val isSignedIn: StateFlow<Boolean> = _isSignedIn.asStateFlow()
    private var _userProfile: UserProfile? = null
    val currentUser: UserProfile? get() = _userProfile
    val accountsFlow = accountManager.accountsFlow
    val activeAccountFlow = accountManager.activeAccountFlow
    private val _reauthNeeded = MutableStateFlow<ReauthInfo?>(null)
    val reauthNeeded: StateFlow<ReauthInfo?> = _reauthNeeded.asStateFlow()
    fun notifyReauthRequired(email: String, provider: String) {
        _reauthNeeded.value = ReauthInfo(email, provider)
    }
    fun dismissReauth() {
        _reauthNeeded.value = null
    }
    suspend fun restoreSession(): Boolean {
        val profile = accountManager.getActiveAccount() ?: return false
        _userProfile = profile
        _isSignedIn.value = true
        try { pushNotificationManager.registerForPushNotifications(profile) } catch (e: Exception) { android.util.Log.w(TAG, PUSH_REGISTRATION_FAILED, e) }
        return true
    }

    /**
     * Fast path for cold start: reads the stored profile and sets signed-in state
     * without blocking on push registration.
     * Returns true if a previously-signed-in account exists.
     */
    suspend fun restoreSessionQuick(): Boolean {
        val profile = accountManager.getActiveAccount() ?: return false
        _userProfile = profile
        _isSignedIn.value = true
        return true
    }
    suspend fun getAccounts(): List<UserProfile> = accountManager.getAccounts()
    suspend fun addAccount(profile: UserProfile) {
        try {
            accountManager.addAccount(profile)
        } catch (e: Exception) {
            android.util.Log.e("AuthManager", "addAccount failed for ${profile.email}", e)
            // Propagate so the caller can show an error to the user
            throw e
        }
    }
    /** Send this device's FCM token for [profile]; call after the password sign-in. Best effort. */
    /** This device's FCM token, for copying from notification settings. */
    suspend fun pushToken(): String? =
        try { pushNotificationManager.currentToken() } catch (e: Exception) { null }

    suspend fun pushTokenOrError(): Result<String> =
        try { pushNotificationManager.tokenOrError() } catch (e: Exception) { Result.failure(e) }

    suspend fun registerPush(profile: UserProfile) {
        try { pushNotificationManager.registerForPushNotifications(profile) } catch (e: Exception) { android.util.Log.w(TAG, PUSH_REGISTRATION_FAILED, e) }
    }
    suspend fun switchAccount(accountId: String) {
        accountManager.setActiveAccountId(accountId)
        val profile = accountManager.getActiveAccount()
        if (profile != null) {
            _userProfile = profile
            _isSignedIn.value = true
        } else {
            _isSignedIn.value = false
            _userProfile = null
        }
    }
    suspend fun removeAccount(accountId: String) {
        val allAccounts = accountManager.getAccounts()
        val target = allAccounts.find { it.id == accountId } ?: return
        try { pushNotificationManager.unregisterForPushNotifications(target) } catch (e: Exception) { android.util.Log.w(TAG, "push unregister failed during removeAccount for ${target.id}", e) }
        accountManager.removeAccount(accountId)
        dropLists(accountId)
        try { NotificationChannelManager.deleteChannel(context, target.id) } catch (e: Exception) { android.util.Log.w(TAG, "notification channel delete failed during removeAccount for ${target.id}", e) }
        try {
            database.emailDao().clearForAccount(accountId)
            database.threadDao().clearForAccount(accountId)
            database.pendingActionDao().clearForAccount(accountId)
            database.scheduledMessageDao().clearForAccount(accountId)
            database.pendingSendDao().clearForAccount(accountId)
        } catch (e: Exception) {
            android.util.Log.w(TAG, "Failed to clear database for $accountId", e)
        }
        val remaining = accountManager.getAccounts()
        if (remaining.isNotEmpty()) {
            val newActive = if (_userProfile?.id == accountId) remaining.first() else _userProfile
            if (newActive != null) {
                _userProfile = newActive
                _isSignedIn.value = true
                accountManager.setActiveAccountId(newActive.id)
            }
        } else {
            _isSignedIn.value = false
            _userProfile = null
        }
    }
    suspend fun signOutActiveAccount() {
        val active = _userProfile ?: return
        try { pushNotificationManager.unregisterForPushNotifications(active) } catch (e: Exception) {
            android.util.Log.w("AuthManager", "push unregister failed during signOut for ${active.id}", e)
        }
        accountManager.removeAccount(active.id)
        dropLists(active.id)
        try { NotificationChannelManager.deleteChannel(context, active.id) } catch (e: Exception) {
            android.util.Log.w(TAG, "notification channel delete failed during signOut for ${active.id}", e)
        }
        try {
            database.emailDao().clearForAccount(active.id)
            database.threadDao().clearForAccount(active.id)
            database.pendingActionDao().clearForAccount(active.id)
            database.scheduledMessageDao().clearForAccount(active.id)
            database.pendingSendDao().clearForAccount(active.id)
        } catch (e: Exception) {
            android.util.Log.w("AuthManager", "Failed to clear database for ${active.id}", e)
        }
        val newActive = accountManager.getActiveAccount()
        if (newActive != null) {
            _userProfile = newActive
            _isSignedIn.value = true
        } else {
            _isSignedIn.value = false
            _userProfile = null
        }
    }
    suspend fun signOutAll() {
        val accounts = accountManager.getAccounts()
        accounts.forEach {
            try { pushNotificationManager.unregisterForPushNotifications(it) } catch (e: Exception) {
                android.util.Log.w("AuthManager", "push unregister failed during signOutAll for ${it.id}", e)
            }
        }
        accountManager.clearAll()
        dropLists("")
        _isSignedIn.value = false
        _userProfile = null
    }
    /** The devh screens keep their last lists on disk, per account ("" is every account). */
    private fun dropLists(accountId: String) { java.io.File(context.cacheDir, "lists/$accountId").deleteRecursively() }
    fun isUserSignedIn(): Boolean = _isSignedIn.value
}
