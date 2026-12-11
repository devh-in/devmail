package `in`.devh.mail.feature.profile

import kotlinx.coroutines.flow.MutableStateFlow

/** profile.devh.in links opened from outside (notifications, mail, App Links): open the Profile screen. */
object ProfileDeepLinks {
    val pending = MutableStateFlow(false)
    fun isProfileLink(url: String?): Boolean {
        val u = url?.trim() ?: return false
        return Regex("""^https://profile\.devh\.in/?([?#].*)?$""").matches(u)
    }
}
