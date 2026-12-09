package `in`.devh.mail.feature.calendar

import kotlinx.coroutines.flow.MutableStateFlow

/** cal.devh.in links (notifications, other apps, links inside the app) waiting to open in the app's Calendar. */
object CalDeepLinks {
    /** Event id to open; "" opens Calendar itself. */
    val pending = MutableStateFlow<String?>(null)
    private val EVENT = Regex("""^https://cal\.devh\.in/?\?(?:.*&)?event=([0-9a-fA-F-]{36})""")
    private val APP = Regex("""^https://cal\.devh\.in(/|/invitations/?)?([?#].*)?$""")
    fun eventOf(url: String?): String? = url?.let { EVENT.find(it)?.groupValues?.get(1) }
    /** The event id, or "" for a link to Calendar that names no event, or null when it isn't a Calendar link. */
    fun targetOf(url: String?): String? = eventOf(url) ?: url?.takeIf { APP.matches(it) }?.let { "" }
}
