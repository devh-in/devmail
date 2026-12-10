package `in`.devh.mail.feature.chat

/** A run of message text with the light Markdown the web client draws (web/src/components/chat/markdown.tsx). */
internal data class Span(val text: String, val bold: Boolean = false, val italic: Boolean = false, val strike: Boolean = false, val code: Boolean = false, val link: String? = null, val mention: Boolean = false)

private val TOKEN = Regex("""(`[^`\n]+`)|(\*\*[^*\n]+\*\*)|(~~[^~\n]+~~)|(\*[^*\n]+\*|(?<!\w)_[^_\n]+_(?!\w))|(https?://[^\s<>"')\]]+[^\s<>"')\].,;:!?])|((?<![\w.])@[A-Za-z0-9._-]*[A-Za-z0-9_-])""")

private fun inline(s: String, base: Span, out: MutableList<Span>) {
    var last = 0
    for (m in TOKEN.findAll(s)) {
        if (m.range.first > last) out += base.copy(text = s.substring(last, m.range.first))
        val t = m.value
        val g = m.groups
        when {
            g[1] != null -> out += base.copy(text = t.drop(1).dropLast(1), code = true)
            g[2] != null -> inline(t.drop(2).dropLast(2), base.copy(bold = true), out)
            g[3] != null -> inline(t.drop(2).dropLast(2), base.copy(strike = true), out)
            g[4] != null -> inline(t.drop(1).dropLast(1), base.copy(italic = true), out)
            g[5] != null -> out += base.copy(text = t, link = t)
            else -> out += base.copy(text = t, mention = true)
        }
        last = m.range.last + 1
    }
    if (last < s.length) out += base.copy(text = s.substring(last))
}

/** ``` blocks, > quotes and the inline marks, as spans to style. */
internal fun parseMessage(body: String): List<Span> {
    val out = mutableListOf<Span>()
    body.split("```").forEachIndexed { i, block ->
        if (i % 2 == 1) out += Span(block.replace(Regex("^[A-Za-z0-9+-]*\n"), "").removeSuffix("\n"), code = true)
        else block.split("\n").forEachIndexed { j, line ->
            if (j > 0) out += Span("\n")
            if (line.startsWith(">")) { out += Span("▎ "); inline(line.drop(1).removePrefix(" "), Span("", italic = true), out) }
            else inline(line, Span(""), out)
        }
    }
    return out
}

/** The "@partial" being typed at the end of [text], or null. */
internal fun mentionQuery(text: String): String? = Regex("""(?:^|\s)@([A-Za-z0-9._-]*)$""").find(text)?.groupValues?.get(1)

internal fun applyMention(text: String, who: String): String = text.dropLast(mentionQuery(text)?.length?.plus(1) ?: 0) + "@$who "
