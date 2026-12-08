package `in`.devh.mail.model

/** The threads of the list the user opened a mail from, in order, so the reader can swipe to the next / previous one. */
object ReaderSequence {
    data class Item(val accountId: String, val threadId: String)

    @Volatile var items: List<Item> = emptyList()

    /** +1 while moving to the next mail (new one comes from the right), -1 for the previous one, 0 otherwise. */
    @Volatile var switchDirection: Int = 0

    /** The thread [offset] places after (+1) or before (-1) [threadId] in the list, or null at the ends / unknown. */
    fun neighbour(accountId: String, threadId: String, offset: Int): Item? {
        val list = items
        val i = list.indexOfFirst { it.threadId == threadId && (accountId.isEmpty() || it.accountId == accountId) }
        if (i < 0) return null
        return list.getOrNull(i + offset)
    }
}
