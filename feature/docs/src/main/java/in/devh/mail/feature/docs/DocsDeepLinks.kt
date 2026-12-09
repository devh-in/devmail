package `in`.devh.mail.feature.docs

import kotlinx.coroutines.flow.MutableStateFlow

/** docs.devh.in page links opened from outside (mail, browser, App Links) waiting to be opened in the app. */
object DocsDeepLinks {
    val pending = MutableStateFlow<String?>(null)
    fun isDocsLink(url: String?) = url != null && Regex("""^https://docs\.devh\.in/p/[0-9a-fA-F-]{36}""").containsMatchIn(url)
}
