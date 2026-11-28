package `in`.devh.mail.feature.detail

import androidx.core.text.HtmlCompat

private val HEAD_BLOCK = Regex("(?is)<head\\b.*?</head>")
private val STYLE_BLOCK = Regex("(?is)<style\\b.*?</style>")
private val SCRIPT_BLOCK = Regex("(?is)<script\\b.*?</script>")
private val TITLE_BLOCK = Regex("(?is)<title\\b.*?</title>")
private val COMMENT_BLOCK = Regex("(?s)<!--.*?-->")
private val HIDDEN_BLOCK = Regex("(?is)<(div|span|p)\\b[^>]*display\\s*:\\s*none[^>]*>.*?</\\1>")
private val BREAK_TAGS = Regex("(?i)<br\\s*/?>|</(p|div|tr|li|h[1-6]|table|blockquote)>")
private val HORIZONTAL_SPACE = Regex("[ \\t\\u00A0]+")
private val BLANK_LINES = Regex("\\n[ ]*(\\n[ ]*){2,}")

/**
 * Converts an HTML email body to readable plain text. Unlike a bare
 * [HtmlCompat.fromHtml], this drops `<head>`, `<style>`, `<script>`, comments and
 * hidden pre-header blocks first, so CSS rules never leak into the text view
 * or into verification-code detection.
 */
internal fun htmlToReadableText(html: String): String {
    val cleaned = html
        .replace(COMMENT_BLOCK, " ")
        .replace(HEAD_BLOCK, " ")
        .replace(STYLE_BLOCK, " ")
        .replace(SCRIPT_BLOCK, " ")
        .replace(TITLE_BLOCK, " ")
        .replace(HIDDEN_BLOCK, " ")
        .replace(BREAK_TAGS) { if (it.value.startsWith("<br", true)) "<br>" else "${it.value}<br>" }
    val text = try {
        HtmlCompat.fromHtml(cleaned, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()
    } catch (_: Exception) {
        cleaned.replace(Regex("<[^>]+>"), " ")
    }
    return text
        .replace('￼', ' ')
        .lines().joinToString("\n") { it.replace(HORIZONTAL_SPACE, " ").trim() }
        .replace(BLANK_LINES, "\n\n")
        .trim()
}
