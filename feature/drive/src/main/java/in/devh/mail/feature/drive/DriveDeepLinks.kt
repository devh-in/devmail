package `in`.devh.mail.feature.drive

import kotlinx.coroutines.flow.MutableStateFlow

/** drive.devh.in links waiting to open in the app's Drive. Public share links (/s/…) stay on the web. */
object DriveDeepLinks {
    /** Folder id to open; "" opens Drive itself. */
    val pending = MutableStateFlow<String?>(null)
    private val FOLDER = Regex("""^https://drive\.devh\.in/folder/([0-9a-fA-F-]{36})/?([?#].*)?$""")
    private val APP = Regex("""^https://drive\.devh\.in(/|/recent/?|/shared/?|/trash/?)?([?#].*)?$""")
    fun targetOf(url: String?): String? = url?.let { FOLDER.find(it)?.groupValues?.get(1) ?: it.takeIf { u -> APP.matches(u) }?.let { "" } }
}
