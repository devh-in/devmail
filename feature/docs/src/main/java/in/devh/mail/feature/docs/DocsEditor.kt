package `in`.devh.mail.feature.docs

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.background
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.devh.mail.ui.design.*

// ---------- syntax highlighting (shared by the page view and the editor) ----------

private val KEYWORDS = setOf(
    "if", "else", "elif", "for", "while", "do", "return", "break", "continue", "switch", "case", "default", "when", "try", "catch", "except", "finally", "throw", "throws", "raise",
    "fun", "fn", "func", "function", "def", "class", "interface", "struct", "enum", "object", "trait", "impl", "type", "typealias", "import", "from", "package", "use", "mod", "pub",
    "val", "var", "let", "const", "static", "final", "public", "private", "protected", "internal", "override", "abstract", "open", "sealed", "data", "async", "await", "suspend", "yield",
    "new", "this", "self", "super", "in", "is", "as", "not", "and", "or", "null", "nil", "none", "None", "true", "false", "True", "False", "void", "int", "string", "bool", "boolean",
    "select", "insert", "update", "delete", "where", "join", "group", "order", "by", "limit", "create", "table", "into", "values", "set", "echo", "export", "local", "then", "fi", "done",
)
private val TOKEN = Regex("""(//[^\n]*|#[^\n]*|/\*[\s\S]*?\*/|--[^\n]*)|("(?:\\.|[^"\\\n])*"|'(?:\\.|[^'\\\n])*'|`(?:\\.|[^`\\])*`)|(\b\d[\d_.]*\b)|(\b[A-Za-z_][A-Za-z0-9_]*\b)""")

internal class CodeColors(val comment: Color, val string: Color, val number: Color, val keyword: Color)

@androidx.compose.runtime.Composable
internal fun codeColors(p: Pal) = CodeColors(
    comment = p.dim,
    string = if (p.k != null) p.fg else androidx.compose.material3.MaterialTheme.colorScheme.tertiary,
    number = if (p.k != null) p.fg else androidx.compose.material3.MaterialTheme.colorScheme.secondary,
    keyword = p.action.takeIf { it.luminance() in .08f..0.85f } ?: p.fg,
)

private fun Color.luminance(): Float = (0.2126f * red + 0.7152f * green + 0.0722f * blue)

/** Colours comments, strings, numbers and keywords in [text]. Plain text and unknown languages still get strings and numbers. */
internal fun highlightCode(text: String, lang: String, c: CodeColors, offset: Int = 0, into: AnnotatedString.Builder? = null): AnnotatedString {
    val plain = lang.lowercase() in setOf("text", "txt", "plain", "plaintext", "")
    val b = into ?: AnnotatedString.Builder()
    if (into == null) b.append(text)
    for (m in TOKEN.findAll(text)) {
        val g = m.groups
        val style = when {
            g[1] != null -> if (m.value.startsWith("#") && lang.lowercase() in setOf("js", "javascript", "ts", "typescript", "kotlin", "kt", "java", "rust", "go", "c", "cpp", "css")) null else SpanStyle(color = c.comment, fontStyle = FontStyle.Italic)
            g[2] != null -> SpanStyle(color = c.string)
            g[3] != null -> SpanStyle(color = c.number)
            g[4] != null && !plain && m.value in KEYWORDS -> SpanStyle(color = c.keyword, fontWeight = FontWeight.SemiBold)
            else -> null
        } ?: continue
        b.addStyle(style, offset + m.range.first, offset + m.range.last + 1)
    }
    return b.toAnnotatedString()
}

/** Editor-side highlighting: headings, emphasis, links, quotes, fenced code. Length-preserving, so the caret mapping is the identity. */
private class MdHighlight(val p: Pal, val cc: CodeColors) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val src = text.text
        val b = AnnotatedString.Builder(src)
        var pos = 0
        var fence: String? = null
        for (line in src.split("\n")) {
            val end = pos + line.length
            val t = line.trimStart()
            if (t.startsWith("```")) {
                b.addStyle(SpanStyle(color = p.dim), pos, end)
                fence = if (fence == null) t.removePrefix("```").trim() else null
            } else if (fence != null) {
                highlightCode(line, fence, cc, pos, b)
            } else {
                when {
                    t.startsWith("#") && Regex("""^#{1,6} """).containsMatchIn(t) -> b.addStyle(SpanStyle(color = p.action, fontWeight = FontWeight.Bold), pos, end)
                    t.startsWith(">") -> b.addStyle(SpanStyle(color = p.dim), pos, end)
                    Regex("""^([-*+]|\d+[.)]) """).containsMatchIn(t) -> { val o = pos + (line.length - t.length); b.addStyle(SpanStyle(color = p.action, fontWeight = FontWeight.Bold), o, o + t.indexOf(' ')) }
                }
                for (m in Regex("""\*\*[^*\n]+\*\*""").findAll(line)) b.addStyle(SpanStyle(fontWeight = FontWeight.Bold), pos + m.range.first, pos + m.range.last + 1)
                for (m in Regex("""`[^`\n]+`""").findAll(line)) b.addStyle(SpanStyle(color = cc.string), pos + m.range.first, pos + m.range.last + 1)
                for (m in Regex("""~~[^~\n]+~~""").findAll(line)) b.addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), pos + m.range.first, pos + m.range.last + 1)
                for (m in Regex("""!?\[[^\]\n]*]\([^)\n]*\)""").findAll(line)) b.addStyle(SpanStyle(color = p.action, textDecoration = TextDecoration.Underline), pos + m.range.first, pos + m.range.last + 1)
                for (m in Regex("""(?<![\w])@[\p{L}][\p{L}\p{N}._-]*""").findAll(line)) b.addStyle(SpanStyle(color = p.action, fontWeight = FontWeight.SemiBold), pos + m.range.first, pos + m.range.last + 1)
            }
            pos = end + 1
        }
        return TransformedText(b.toAnnotatedString(), OffsetMapping.Identity)
    }
}

// ---------- text operations for the toolbar and slash menu ----------

internal fun TextFieldValue.wrap(pre: String, post: String = pre, placeholder: String = ""): TextFieldValue {
    val s = selection.min; val e = selection.max
    val sel = text.substring(s, e).ifEmpty { placeholder }
    val t = text.substring(0, s) + pre + sel + post + text.substring(e)
    return copy(text = t, selection = TextRange(s + pre.length, s + pre.length + sel.length))
}

/** Puts [prefix] at the start of the current line (replacing a different block prefix), or removes it when already there. */
internal fun TextFieldValue.linePrefix(prefix: String): TextFieldValue {
    val c = selection.min
    val ls = text.lastIndexOf('\n', c - 1) + 1
    val le = text.indexOf('\n', c).let { if (it < 0) text.length else it }
    val line = text.substring(ls, le)
    val stripped = line.replace(Regex("""^(#{1,6} |[-*+] \[[ xX]\] |[-*+] |\d+[.)] |> )"""), "")
    val n = if (line.startsWith(prefix)) stripped else prefix + stripped
    return copy(text = text.substring(0, ls) + n + text.substring(le), selection = TextRange(ls + n.length))
}

internal fun TextFieldValue.insert(s: String): TextFieldValue {
    val a = selection.min; val z = selection.max
    return copy(text = text.substring(0, a) + s + text.substring(z), selection = TextRange(a + s.length))
}

/** If the caret sits right after a `/word` at the start of a line, the start offset and the word; otherwise null. */
internal fun TextFieldValue.slashQuery(): Pair<Int, String>? {
    if (!selection.collapsed) return null
    val c = selection.start
    val ls = text.lastIndexOf('\n', c - 1) + 1
    val before = text.substring(ls, c)
    val m = Regex("""^\s*/([A-Za-z0-9-]*)$""").find(before) ?: return null
    return ls + before.indexOf('/') to m.groupValues[1]
}

/** Text between the nearest `@` before the caret and the caret, when it is a mention being typed. */
internal fun TextFieldValue.mentionQuery(): Pair<Int, String>? {
    if (!selection.collapsed) return null
    val c = selection.start
    val before = text.substring(0, c)
    val m = Regex("""(?:^|[\s(])@([\p{L}\p{N}._-]{0,30})$""").find(before) ?: return null
    return before.length - m.groupValues[1].length - 1 to m.groupValues[1]
}

internal enum class SlashCmd(val label: String, val hint: String, val key: String) {
    H1("Heading 1", "Big section title", "h1 heading title"), H2("Heading 2", "Medium heading", "h2 heading"), H3("Heading 3", "Small heading", "h3 heading"),
    BULLET("Bullet list", "Simple list", "bullet list ul"), NUMBER("Numbered list", "Ordered steps", "number numbered list ol"), TODO("To-do list", "Track tasks", "todo task check"), DUE("Due date", "📅 date on a to-do (shows in Calendar)", "due date deadline remind calendar"),
    QUOTE("Quote", "Pull out a line", "quote blockquote"), CODE("Code block", "Monospace with colours", "code block pre"), DIVIDER("Divider", "A horizontal rule", "divider rule hr line"),
    TABLE("Table", "Rows and columns", "table grid"), IMAGE("Image", "Upload from your phone", "image picture photo upload"), MENTION("Mention", "Notify someone", "mention person at"),
}

internal fun TextFieldValue.runSlash(start: Int, cmd: SlashCmd): TextFieldValue {
    val c = selection.start
    val base = copy(text = text.substring(0, start) + text.substring(c), selection = TextRange(start))
    return when (cmd) {
        SlashCmd.H1 -> base.insert("# "); SlashCmd.H2 -> base.insert("## "); SlashCmd.H3 -> base.insert("### ")
        SlashCmd.BULLET -> base.insert("- "); SlashCmd.NUMBER -> base.insert("1. "); SlashCmd.TODO -> base.insert("- [ ] ")
        SlashCmd.DUE -> base.insert((if (start > 0 && !base.text[start - 1].isWhitespace()) " " else "") + "📅 " + java.time.LocalDate.now().plusDays(1))
        SlashCmd.QUOTE -> base.insert("> ")
        SlashCmd.CODE -> base.insert("```\n\n```").let { it.copy(selection = TextRange(start + 4)) }
        SlashCmd.DIVIDER -> base.insert("---\n")
        SlashCmd.TABLE -> base.insert("| Column | Column |\n| --- | --- |\n|  |  |\n").let { it.copy(selection = TextRange(start + 2, start + 8)) }
        SlashCmd.IMAGE, SlashCmd.MENTION -> base
    }
}

// ---------- the editor ----------

@Composable
internal fun MarkdownEditor(p: Pal, value: TextFieldValue, onChange: (TextFieldValue) -> Unit, hint: String, modifier: Modifier = Modifier) {
    val shell = p.k?.style == DesignStyle.SHELL
    val cc = codeColors(p)
    val vt = remember(p.fg, p.dim, p.action, p.bg, cc.string) { MdHighlight(p, cc) }
    Box(modifier.fillMaxWidth().then(if (shell) Modifier.border(1.dp, p.line) else Modifier.clip(p.card).background(p.surface)).padding(14.dp)) {
        if (value.text.isEmpty()) DText(hint, 15f, p.dim.copy(alpha = .6f), family = p.mono)
        BasicTextField(
            value, onChange,
            textStyle = TextStyle(color = p.fg, fontFamily = p.mono, fontSize = 15.sp, lineHeight = 22.sp),
            cursorBrush = SolidColor(if (shell) p.action else p.fg),
            visualTransformation = vt,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Formatting bar above the keyboard: same Action buttons as the page toolbar, so it matches every design. */
@Composable
internal fun FormatBar(p: Pal, v: TextFieldValue, onChange: (TextFieldValue) -> Unit, onImage: () -> Unit, onMention: () -> Unit) {
    val shell = p.k?.style == DesignStyle.SHELL
    Row(
        Modifier.fillMaxWidth().then(if (shell) Modifier.bTop(1.dp, p.line) else Modifier).horizontalScroll(rememberScrollState()).padding(horizontal = if (shell) 12.dp else 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(if (shell) 0.dp else 6.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Action(p, "Bold", { onChange(v.wrap("**", "**", "bold")) })
        Action(p, "Italic", { onChange(v.wrap("*", "*", "italic")) })
        Action(p, "Strike", { onChange(v.wrap("~~", "~~", "text")) })
        Action(p, "Code", { onChange(v.wrap("`", "`", "code")) })
        Action(p, "Link", { onChange(v.wrap("[", "](https://)", "text")) })
        Action(p, "H1", { onChange(v.linePrefix("# ")) })
        Action(p, "H2", { onChange(v.linePrefix("## ")) })
        Action(p, "List", { onChange(v.linePrefix("- ")) })
        Action(p, "1.", { onChange(v.linePrefix("1. ")) })
        Action(p, "To-do", { onChange(v.linePrefix("- [ ] ")) })
        Action(p, "Quote", { onChange(v.linePrefix("> ")) })
        Action(p, "Image", onImage)
        Action(p, "@", onMention)
    }
}

@Composable
internal fun SlashMenu(p: Pal, query: String, onPick: (SlashCmd) -> Unit) {
    val q = query.lowercase()
    val shown = SlashCmd.entries.filter { q.isEmpty() || it.key.contains(q) || it.label.lowercase().contains(q) }
    if (shown.isEmpty()) return
    val shell = p.k?.style == DesignStyle.SHELL
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).heightIn(max = 220.dp)
            .then(if (shell) Modifier.border(1.dp, p.line).background(p.bg) else Modifier.clip(p.card).background(p.surface))
            .verticalScroll(rememberScrollState())
    ) {
        shown.forEach { c ->
            Row(Modifier.fillMaxWidth().press({ onPick(c) }).padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Txt(p, c.label, 14.5f, 600, modifier = Modifier.weight(1f)); Txt(p, c.hint, 12f, dim = true, maxLines = 1)
            }
        }
    }
}
