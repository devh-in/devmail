package `in`.devh.mail.core.data.push

import `in`.devh.mail.core.data.auth.UserProfile

interface PushNotificationManager {
    suspend fun registerForPushNotifications(account: UserProfile)
    suspend fun unregisterForPushNotifications(account: UserProfile)
    suspend fun onTokenRefresh(newToken: String)
    /** This device's current FCM token, or null if push is unavailable. */
    suspend fun currentToken(): String? = null
}
