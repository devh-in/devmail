package `in`.devh.mail.core.data.repository

import `in`.devh.mail.core.model.Brand

private const val SIGNATURE = "<br><br><p>Sent by <a href=\"${Brand.WEBSITE}\">Devmail</a></p>"
private const val QUOTE_OPEN = "<br><br><blockquote>"
private const val QUOTE_CLOSE = "</blockquote>"

/** What actually goes out: the typed text, then the signature, then the quoted mail. */
fun outgoingBody(typed: String, signature: Boolean, quoted: String?): String =
    typed + (if (signature) SIGNATURE else "") + (if (quoted != null) QUOTE_OPEN + quoted + QUOTE_CLOSE else "")

/** The reverse of [outgoingBody], so editing a scheduled mail neither doubles the signature nor puts the quote in the editor. */
fun splitOutgoingBody(stored: String, isReply: Boolean): Pair<String, String?> {
    val signatureAt = stored.lastIndexOf(SIGNATURE).takeIf { it >= 0 }
    val quoteAt = if (isReply) stored.indexOf(QUOTE_OPEN, signatureAt ?: 0).takeIf { it >= 0 } else null
    val quoted = quoteAt?.let { stored.substring(it + QUOTE_OPEN.length).removeSuffix(QUOTE_CLOSE) }
    val typed = stored.substring(0, signatureAt ?: quoteAt ?: stored.length)
    return typed to quoted
}
