package `in`.devh.mail.feature.forms

import kotlinx.coroutines.flow.MutableStateFlow

/** forms.devh.in links from notifications (a new response) waiting to open in the app's Forms. */
object FormsDeepLinks {
    /** Form id to open. */
    val pending = MutableStateFlow<String?>(null)
    private val FORM = Regex("""^https://forms\.devh\.in/forms/([0-9a-zA-Z_-]+)/responses""")
    fun formOf(url: String?): String? = url?.let { FORM.find(it)?.groupValues?.get(1) }
}
