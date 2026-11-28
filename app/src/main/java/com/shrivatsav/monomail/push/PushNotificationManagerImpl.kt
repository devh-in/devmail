package com.shrivatsav.monomail.push

import android.content.Context
import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging
import com.shrivatsav.monomail.core.data.auth.AccountManager
import com.shrivatsav.monomail.core.data.auth.UserProfile
import com.shrivatsav.monomail.core.data.push.PushNotificationManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Registers this device's FCM token with the Devmail push relay so new mail on
 * mail.devh.in wakes the app immediately instead of waiting for the next poll.
 * Everything here is best effort: when push is unavailable the periodic sync still runs.
 */
@Singleton
class PushNotificationManagerImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val pushBackendClient: PushBackendClient,
    private val accountManager: AccountManager
) : PushNotificationManager {

    private val installationId: String by lazy {
        val preferences = context.getSharedPreferences("push_installation", Context.MODE_PRIVATE)
        preferences.getString("installation_id", null) ?: UUID.randomUUID().toString().also {
            preferences.edit().putString("installation_id", it).apply()
        }
    }

    override suspend fun registerForPushNotifications(account: UserProfile) {
        if (!pushBackendClient.isConfigured) {
            Log.i(TAG, "Push relay not configured; relying on periodic sync")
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
        pushBackendClient.unregisterDevice(account.email, installationId)
            .onFailure { Log.w(TAG, "Push unregistration failed (non-fatal)", it) }
    }

    override suspend fun onTokenRefresh(newToken: String) {
        if (!pushBackendClient.isConfigured) return
        accountManager.getAccounts().forEach { registerWithToken(it, newToken) }
    }

    /** Re-register every account, e.g. on app start, to renew the relay's expiring registration. */
    suspend fun registerAll() {
        accountManager.getAccounts().forEach { registerForPushNotifications(it) }
    }

    private suspend fun registerWithToken(account: UserProfile, token: String) {
        pushBackendClient.registerDevice(account.email, token, installationId)
            .onSuccess { Log.i(TAG, "Registered for push (${account.email})") }
            .onFailure { Log.w(TAG, "Push registration rejected (non-fatal)", it) }
    }

    private companion object {
        const val TAG = "PushManager"
    }
}
