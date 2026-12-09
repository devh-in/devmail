package `in`.devh.mail.feature.calendar

import kotlinx.coroutines.flow.MutableStateFlow

/** cal.devh.in event links (from notifications) waiting to be opened in the app's Calendar. */
object CalDeepLinks {
    /** Event id to open. */
    val pending = MutableStateFlow<String?>(null)
    private val EVENT = Regex("""^https://cal\.devh\.in/?\?(?:.*&)?event=([0-9a-fA-F-]{36})""")
    fun eventOf(url: String?): String? = url?.let { EVENT.find(it)?.groupValues?.get(1) }
}
