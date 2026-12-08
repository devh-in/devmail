package `in`.devh.mail.push

import android.content.Context
import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging
import `in`.devh.mail.core.data.auth.AccountManager
import `in`.devh.mail.core.data.auth.UserProfile
import `in`.devh.mail.core.data.push.PushNotificationManager
import `in`.devh.mail.feature.calls.DevhSession
import `in`.devh.mail.security.SecurityUtil
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Registers this device's FCM token with the devh push backend (push.devh.in), which sends
 * mail, calls, calendar, forms, drive and security notifications as data-only FCM messages.
 * Everything here is best effort: when push is unavailable the periodic sync still runs.
 */
@Singleton
class PushNotificationManagerImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val pushBackendClient: PushBackendClient,
    private val accountManager: AccountManager
) : PushNotificationManager {

    /** Stable per-install id, sent as deviceId so the backend can replace a rotated token. */
    private val installationId: String by lazy {
        val preferences = context.getSharedPreferences("push_installation", Context.MODE_PRIVATE)
        preferences.getString("installation_id", null) ?: UUID.randomUUID().toString().also {
            preferences.edit().putString("installation_id", it).apply()
        }
    }

    override suspend fun registerForPushNotifications(account: UserProfile) {
        if (!pushBackendClient.isConfigured) {
            Log.i(TAG, "Push backend not configured; relying on periodic sync")
            return
        }
        try {
            val token = FirebaseMessaging.getInstance().token.await()
            registerWithToken(account, token)
        } catch (e: Exception) {
            Log.w(TAG, "Push registration failed (non-fatal)", e)
        }
    }

    override suspend fun unregisterForPushNotifications(account: UserProfile) {
        if (!pushBackendClient.isConfigured) return
        val token = runCatching { FirebaseMessaging.getInstance().token.await() }
            .onFailure { Log.w(TAG, "No FCM token to unregister (non-fatal)", it) }
            .getOrNull() ?: return
        pushBackendClient.unregisterDevice(token, account.email)
            .onFailure { Log.w(TAG, "Push unregistration failed (non-fatal)", it) }
    }

    override suspend fun onTokenRefresh(newToken: String) {
        if (!pushBackendClient.isConfigured) return
        accountManager.getAccounts().forEach { registerWithToken(it, newToken) }
    }

    override suspend fun currentToken(): String? =
        runCatching { FirebaseMessaging.getInstance().token.await() }
            .onFailure { Log.w(TAG, "No FCM token (non-fatal)", it) }
            .getOrNull()

    override suspend fun tokenOrError(): Result<String> {
        val options = runCatching { com.google.firebase.FirebaseApp.getInstance().options }.getOrNull()
            ?: return Result.failure(IllegalStateException("Firebase is not initialised (missing google-services.json)"))
        if (options.apiKey.contains("placeholder", ignoreCase = true) || options.projectId?.contains("placeholder", ignoreCase = true) == true) {
            return Result.failure(IllegalStateException("This build uses a placeholder Firebase config; rebuild with the project's real google-services.json"))
        }
        return runCatching { FirebaseMessaging.getInstance().token.await() }
            .mapCatching { it.takeIf { t -> t.isNotBlank() } ?: error("Firebase returned an empty token") }
            .onFailure { Log.w(TAG, "FCM token failed", it) }
    }

    /** Re-register every account on app start, so the backend always has the current token. */
    suspend fun registerAll() {
        accountManager.getAccounts().forEach { registerForPushNotifications(it) }
    }

    private suspend fun registerWithToken(account: UserProfile, token: String) {
        // The backend needs the account's devh token; an account that never signed in to devh
        // with its password is skipped and keeps the periodic sync.
        val accessToken = devhAccessToken(account) ?: run {
            Log.i(TAG, "No devh sign-in for ${account.email}; push not registered")
            return
        }
        pushBackendClient.registerDevice(account.email, token, installationId, accessToken)
            .onSuccess { Log.i(TAG, "Registered for push (${account.email})") }
            .onFailure { Log.w(TAG, "Push registration rejected (non-fatal)", it) }
    }

    /**
     * The account's devh access token from the password sign-in. Null if the account never
     * signed in to devh, so registering never starts a password sign-in by itself.
     */
    internal suspend fun devhAccessToken(account: UserProfile): String? {
        val session = DevhSession.of(context, account.id) {
            runCatching { SecurityUtil.decryptString(account.refreshToken) }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { account.email to it }
        }
        if (session.cachedUser == null) return null
        return runCatching { session.accessToken() }
            .onFailure { Log.w(TAG, "No devh token for push registration (non-fatal)", it) }
            .getOrNull()
    }

    private companion object {
        const val TAG = "PushManager"
    }
}
