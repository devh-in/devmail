package `in`.devh.mail.feature.docs

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle

/** A block of a page, parsed from the Markdown the Docs server hands out. */
internal sealed interface Block {
    data class Heading(val level: Int, val text: String) : Block
    data class Para(val text: String) : Block
    data class Bullet(val text: String, val depth: Int) : Block
    data class Numbered(val n: Int, val text: String, val depth: Int) : Block
    data class Todo(val done: Boolean, val text: String, val depth: Int) : Block
    data class Quote(val text: String) : Block
    data class Code(val lang: String, val text: String) : Block
    data class Image(val alt: String, val src: String) : Block
    data class Table(val rows: List<List<String>>) : Block
    data object Rule : Block
}

internal fun parseBlocks(md: String): List<Block> {
    val out = ArrayList<Block>()
    val lines = md.replace("\r\n", "\n").split("\n")
    var i = 0
    val para = StringBuilder()
    fun flush() { if (para.isNotEmpty()) { out += Block.Para(para.toString().trim()); para.clear() } }
    while (i < lines.size) {
        val raw = lines[i]
        val line = raw.trimEnd()
        val trimmed = line.trimStart()
        val depth = (line.length - trimmed.length) / 2
        when {
            trimmed.startsWith("```") -> {
                flush()
                val lang = trimmed.removePrefix("```").trim()
                val code = StringBuilder()
                i++
                while (i < lines.size && !lines[i].trimStart().startsWith("```")) { if (code.isNotEmpty()) code.append('\n'); code.append(lines[i]); i++ }
                out += Block.Code(lang, code.toString())
            }
            trimmed.isEmpty() -> flush()
            Regex("""^(-{3,}|\*{3,}|_{3,})$""").matches(trimmed) -> { flush(); out += Block.Rule }
            Regex("""^#{1,6} """).containsMatchIn(trimmed) -> {
                flush()
                val lvl = trimmed.takeWhile { it == '#' }.length
                out += Block.Heading(lvl, trimmed.drop(lvl).trim())
            }
            Regex("""^[-*+] \[[ xX]\] """).containsMatchIn(trimmed) -> {
                flush(); out += Block.Todo(trimmed[3].lowercaseChar() == 'x', trimmed.drop(6), depth)
            }
            Regex("""^[-*+] """).containsMatchIn(trimmed) -> { flush(); out += Block.Bullet(trimmed.drop(2), depth) }
            Regex("""^\d+[.)] """).containsMatchIn(trimmed) -> {
                flush()
                val n = trimmed.takeWhile { it.isDigit() }
                out += Block.Numbered(n.toInt(), trimmed.drop(n.length + 2), depth)
            }
            Regex("""^!\[([^\]]*)]\(([^)\s]+)[^)]*\)$""").matches(trimmed) -> {
                flush()
                val m = Regex("""^!\[([^\]]*)]\(([^)\s]+)""").find(trimmed)!!
                out += Block.Image(m.groupValues[1], m.groupValues[2])
            }
            trimmed.startsWith(">") -> { flush(); out += Block.Quote(trimmed.removePrefix(">").trim()) }
            trimmed.startsWith("|") -> {
                flush()
                val rows = ArrayList<List<String>>()
                while (i < lines.size && lines[i].trimStart().startsWith("|")) {
                    val cells = lines[i].trim().trim('|').split("|").map { it.trim() }
                    if (!cells.all { c -> c.isNotEmpty() && c.all { ch -> ch == '-' || ch == ':' } }) rows += cells
                    i++
                }
                i--
                out += Block.Table(rows)
            }
            else -> { if (para.isNotEmpty()) para.append('\n'); para.append(trimmed) }
        }
        i++
    }
    flush()
    return out
}

private val INLINE = Regex("""(\*\*(.+?)\*\*)|(~~(.+?)~~)|(==(.+?)==)|(`([^`]+)`)|(\*(.+?)\*)|(_([^_]+)_)|(\[([^\]]+)\]\(([^)]+)\))""")

/** Bold, italic, strike, highlight, inline code and links. */
internal fun inline(text: String, link: Color, codeBg: Color, mono: FontFamily): AnnotatedString = buildAnnotatedString {
    var pos = 0
    for (m in INLINE.findAll(text)) {
        append(text.substring(pos, m.range.first))
        val g = m.groupValues
        when {
            g[1].isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(g[2]) }
            g[3].isNotEmpty() -> withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { append(g[4]) }
            g[5].isNotEmpty() -> withStyle(SpanStyle(background = link.copy(alpha = 0.22f))) { append(g[6]) }
            g[7].isNotEmpty() -> withStyle(SpanStyle(fontFamily = mono, background = codeBg)) { append(g[8]) }
            g[9].isNotEmpty() -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(g[10]) }
            g[11].isNotEmpty() -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(g[12]) }
            else -> withStyle(SpanStyle(color = link, textDecoration = TextDecoration.Underline)) { append(g[14]) }
        }
        pos = m.range.last + 1
    }
    append(text.substring(pos))
}
