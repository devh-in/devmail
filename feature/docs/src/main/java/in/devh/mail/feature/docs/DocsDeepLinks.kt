package `in`.devh.mail.feature.docs

import `in`.devh.mail.core.model.Brand

import kotlinx.coroutines.flow.MutableStateFlow

/** docs.devh.in page links opened from outside (mail, browser, App Links) waiting to be opened in the app. */
object DocsDeepLinks {
    val pending = MutableStateFlow<String?>(null)
    /** Launcher shortcuts (and the same addresses on the web): a new note, and My tasks. */
    const val QUICK_NOTE = "https://docs.${Brand.DOMAIN}/note"
    const val MY_TASKS = "https://docs.${Brand.DOMAIN}/tasks"
    fun isDocsLink(url: String?) = url != null && (Regex("""^https://docs\.devh\.in/p/[0-9a-fA-F-]{36}""").containsMatchIn(url) || url.trimEnd('/') == QUICK_NOTE || url.trimEnd('/') == MY_TASKS)
}
