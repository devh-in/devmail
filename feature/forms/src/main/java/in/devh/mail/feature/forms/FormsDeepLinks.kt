package `in`.devh.mail.feature.forms

import kotlinx.coroutines.flow.MutableStateFlow

/** forms.devh.in links (a new response, other apps, links inside the app) waiting to open in the app's Forms. */
object FormsDeepLinks {
    /** Form id to open; "" opens the list. */
    val pending = MutableStateFlow<String?>(null)
    private val FORM = Regex("""^https://forms\.devh\.in/forms/([0-9a-zA-Z_-]+)(/(responses|edit))?/?([?#].*)?$""")
    private val LIST = Regex("""^https://forms\.devh\.in/forms/?([?#].*)?$""")
    fun formOf(url: String?): String? = url?.let { FORM.find(it)?.groupValues?.get(1) }
    /** The form id, "" for the forms list, or null when it isn't a link the app opens (fill links stay on the web). */
    fun targetOf(url: String?): String? = formOf(url) ?: url?.takeIf { LIST.matches(it) }?.let { "" }
}
