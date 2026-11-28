package `in`.devh.mail.feature.inbox

import `in`.devh.mail.core.data.repository.SearchField

data class SearchFilters(
    val query: String = "",
    val searchField: SearchField = SearchField.ALL,
    val dateFrom: Long? = null,
    val dateTo: Long? = null,
    val hasAttachments: Boolean = false
) {
    val isEmpty: Boolean get() = query.isBlank() && dateFrom == null && dateTo == null && !hasAttachments
}
