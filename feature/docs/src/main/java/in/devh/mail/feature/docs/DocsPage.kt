package `in`.devh.mail.feature.docs

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.devh.mail.ui.design.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun PageScreen(api: DocsApi, p: Pal, id: String, onBack: () -> Unit, onOpen: (String) -> Unit, startEditing: Boolean = false) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var meta by remember(id) { mutableStateOf<PageMeta?>(null) }
    var text by remember(id) { mutableStateOf<PageText?>(null) }
    var error by remember(id) { mutableStateOf<String?>(null) }
    var editing by remember(id) { mutableStateOf(false) }
    var draftTitle by remember(id) { mutableStateOf("") }
    var draftBody by remember(id) { mutableStateOf(TextFieldValue("")) }
    val mentioned = remember(id) { mutableStateMapOf<String, Person>() }
    var picking by remember(id) { mutableStateOf(false) }
    var uploading by remember(id) { mutableStateOf(false) }
    var saving by remember(id) { mutableStateOf(false) }
    var dialog by remember(id) { mutableStateOf<String?>(null) }
    var tick by remember(id) { mutableIntStateOf(0) }
    var note by remember(id) { mutableStateOf<String?>(null) }

    val pickImage = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            uploading = true
            scope.launch {
                runCatching {
                    val cr = context.contentResolver
                    val mime = cr.getType(uri)?.takeIf { it.startsWith("image/") } ?: error("That isn't a picture")
                    val bytes = withContext(Dispatchers.IO) { cr.openInputStream(uri)?.use { it.readBytes() } } ?: error("Couldn't read the picture")
                    if (bytes.size > 15 shl 20) error("Pictures can be up to 15 MB")
                    val name = withContext(Dispatchers.IO) { cr.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null } } ?: "image"
                    name to api.uploadImage(id, bytes, mime, name)
                }.fold({ (name, src) -> draftBody = draftBody.insert("\n![${name.substringBeforeLast('.')}]($src)\n") }, { note = it.message })
                uploading = false
            }
        }
    }

    LaunchedEffect(id, tick) {
        runCatching { meta = api.meta(id); text = api.markdown(id); error = null }.onFailure { error = it.message }
    }
    // Who else has the page open on the web. While anyone does, the app stays read-only so a whole-page save can't overwrite them.
    var others by remember(id) { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(id) {
        val me = runCatching { api.session.me().sub }.getOrDefault("")
        while (true) {
            runCatching { api.presence(id, me).collect { others = it } }
            others = emptyList()
            kotlinx.coroutines.delay(4000)
        }
    }
    val locked = others.isNotEmpty()
    // A quick note opens ready to type.
    var autoEdit by remember(id) { mutableStateOf(startEditing) }
    LaunchedEffect(meta, text, autoEdit) {
        val mm = meta; val t = text
        if (autoEdit && mm != null && t != null) {
            autoEdit = false
            if (mm.canEdit) { draftTitle = t.title.ifBlank { mm.title }; draftBody = TextFieldValue(t.markdown); editing = true }
        }
    }
    // Edits from other people show up while reading.
    LaunchedEffect(id, editing) {
        while (!editing) { kotlinx.coroutines.delay(20_000); if (!editing) runCatching { text = api.markdown(id); meta = api.meta(id) } }
    }
    BackHandler2(editing) { editing = false }

    val m = meta
    val shell = p.k?.style == DesignStyle.SHELL
    fun fail(e: Throwable) { note = e.message }

    Column(Modifier.fillMaxSize().background(p.bg).navigationBarsPadding().imePadding()) {
        Header(p, if (editing) "Editing" else "Page", if (editing) ({ editing = false }) else onBack) {
            if (m != null && editing) Action(p, if (saving) "Saving…" else "Save", {
                saving = true
                scope.launch {
                    runCatching {
                        val md = draftBody.text.replace("]($DOCS_BASE/api/docs/", "](/api/docs/")
                        api.saveContent(id, draftTitle.trim(), md)
                        mentioned.values.filter { md.contains("@" + it.name) }.forEach { runCatching { api.mention(id, it.sub) } }
                    }.fold({ editing = false; mentioned.clear(); tick++ }, ::fail)
                    saving = false
                }
            }, primary = true, enabled = !saving && !locked)
            else if (m != null && m.canEdit) Action(p, if (locked) "Locked" else "Edit", { draftTitle = text?.title ?: m.title; draftBody = TextFieldValue(text?.markdown.orEmpty()); editing = true }, primary = !locked, enabled = !locked)
        }
        if (error != null && m == null) {
            val k = p.k
            if (k != null) DesignMessage(k, "Couldn't open the page", error, "Back", onBack)
            else Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text2(p, "Couldn't open the page", 18f, 600); Text2(p, error!!, 14f, dim = true); Spacer(Modifier.height(16.dp)); Action(p, "Back", onBack, primary = true)
            }
            return@Column
        }
        if (m == null || text == null) { val k = p.k; if (k != null) DesignLoading(k, "Opening") else Box(Modifier.fillMaxSize(), Alignment.Center) { androidx.compose.material3.CircularProgressIndicator() }; return@Column }

        if (locked) Txt(p, others.joinToString(", ").let { n -> if (editing) "$n opened this page. Saving is paused so their changes aren't overwritten." else "$n has this page open. Editing in the app is off until they leave." }, 13f, 600, color = if (p.k == null) androidx.compose.material3.MaterialTheme.colorScheme.error else p.action, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp), lh = 1.4f)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            if (m.path.size > 1 && !editing) Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                m.path.dropLast(1).forEach { c -> DText((c.icon.ifBlank { "" } + " " + c.title.ifBlank { "Untitled" }).trim() + (if (shell) " /" else " ›"), 13f, p.dim, Modifier.press({ onOpen(c.id) }).padding(vertical = 4.dp), family = p.family, maxLines = 1) }
            }
            if (editing) {
                Editor(p, draftTitle, { draftTitle = it }, "Untitled", 28f, 700, single = true)
                Spacer(Modifier.height(12.dp))
                MarkdownEditor(p, draftBody, { draftBody = it }, "Write in Markdown. Type / for blocks, @ to mention someone.", Modifier.heightIn(min = 320.dp))
                Spacer(Modifier.height(10.dp))
                Txt(p, "Saving replaces the page text. Tables and mentions made on the web are kept as Markdown. Changes from other people appear after you save.", 12f, dim = true, lh = 1.4f)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (m.icon.isNotBlank()) Txt(p, m.icon, 34f)
                    Txt(p, m.title.ifBlank { "Untitled" }, 30f, 700, modifier = Modifier.weight(1f), lh = 1.1f, ls = -0.03f)
                }
                Txt(p, listOfNotNull(m.owner.name, "edited ${ago(m.updated)}", "${m.words} words", if (!m.canEdit) "view only" else null).joinToString(" · "), 13f, dim = true, modifier = Modifier.padding(top = 6.dp, bottom = 14.dp))
                Body(p, text!!.markdown, api)
            }
            Spacer(Modifier.height(24.dp))
        }
        if (editing) {
            val sq = draftBody.slashQuery()
            val mq = draftBody.mentionQuery()
            if (sq != null) SlashMenu(p, sq.second) { c ->
                draftBody = draftBody.runSlash(sq.first, c)
                when (c) { SlashCmd.IMAGE -> pickImage.launch("image/*"); SlashCmd.MENTION -> { draftBody = draftBody.insert("@"); picking = true }; else -> {} }
            }
            else if (mq != null || picking) MentionBar(api, p, mq?.second.orEmpty()) { who ->
                val st = mq?.first ?: draftBody.selection.start
                val en = draftBody.selection.start
                val ins = "@${who.name} "
                draftBody = TextFieldValue(draftBody.text.substring(0, st) + ins + draftBody.text.substring(en), TextRange(st + ins.length))
                mentioned[who.sub] = who; picking = false
            }
            if (uploading) Txt(p, "Uploading picture…", 12.5f, dim = true, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            FormatBar(p, draftBody, { draftBody = it }, onImage = { if (!uploading) pickImage.launch("image/*") }, onMention = { draftBody = draftBody.let { v -> if (v.mentionQuery() == null) v.insert("@") else v }; picking = true })
        }
        if (!editing) Toolbar(p, m, onStar = { scope.launch { runCatching { api.star(id, !m.starred) }.fold({ tick++ }, ::fail) } }, onDialog = { dialog = it },
            onCopy = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText(m.title, "# ${text!!.title}\n\n${text!!.markdown}")); note = "Copied as Markdown"
            },
            onOpenWeb = { `in`.devh.mail.ui.design.DevhLinks.openInBrowser(context, "$DOCS_BASE/p/$id") },
            onNew = { scope.launch { runCatching { api.create(id) }.fold({ onOpen(it) }, ::fail) } })
    }
    note?.let { n -> NoteBar(p, n) { note = null } }

    when (dialog) {
        "share" -> if (m != null) ShareDialog(api, p, m, onClose = { dialog = null; tick++ })
        "publish" -> if (m != null) PublishDialog(api, p, m, onClose = { dialog = null; tick++ })
        "history" -> HistoryDialog(api, p, id) { dialog = null }
        "comments" -> CommentsDialog(api, p, id) { dialog = null }
        "icon" -> if (m != null) IconDialog(p, m.icon, { dialog = null }) { ic -> dialog = null; scope.launch { runCatching { api.setIcon(id, ic) }.fold({ tick++ }, ::fail) } }
        "trash" -> Dialog(p, "Move to trash?", { dialog = null }, "Trash", { dialog = null; scope.launch { runCatching { api.trash(id) }.fold({ onBack() }, ::fail) } }, destructive = true, body = "This page and the pages inside it stay in the trash for 30 days.")
    }
}

@Composable private fun BackHandler2(enabled: Boolean, onBack: () -> Unit) = androidx.activity.compose.BackHandler(enabled = enabled, onBack = onBack)

@Composable
private fun NoteBar(p: Pal, text: String, onDismiss: () -> Unit) {
    LaunchedEffect(text) { kotlinx.coroutines.delay(3500); onDismiss() }
    Box(Modifier.fillMaxSize().padding(bottom = 84.dp), contentAlignment = Alignment.BottomCenter) {
        Box(Modifier.padding(horizontal = 20.dp).clip(p.card).background(p.fg).press(onDismiss).padding(horizontal = 16.dp, vertical = 12.dp)) { DText(text, 14f, p.bg, family = p.family) }
    }
}

@Composable
private fun Editor(p: Pal, value: String, onChange: (String) -> Unit, hint: String, size: Float, weight: Int, single: Boolean, mono: Boolean = false, modifier: Modifier = Modifier) {
    var tfv by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(value)) }
    if (tfv.text != value) tfv = androidx.compose.ui.text.input.TextFieldValue(value, androidx.compose.ui.text.TextRange(value.length))
    val shell = p.k?.style == DesignStyle.SHELL
    Box(modifier.fillMaxWidth().then(if (!single) (if (shell) Modifier.border(1.dp, p.line) else Modifier.clip(p.card).background(p.surface)).padding(14.dp) else Modifier)) {
        if (value.isEmpty()) DText(hint, size, p.dim.copy(alpha = .6f), family = if (mono) p.mono else p.family, weight = weight)
        BasicTextField(
            tfv, { tfv = it; if (it.text != value) onChange(it.text) }, singleLine = single,
            textStyle = TextStyle(color = p.fg, fontFamily = if (mono) p.mono else p.family, fontSize = size.sp, fontWeight = FontWeight(weight), lineHeight = (size * 1.45f).sp),
            cursorBrush = SolidColor(if (shell) p.action else p.fg),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(capitalization = if (single) KeyboardCapitalization.Sentences else KeyboardCapitalization.None),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun Toolbar(p: Pal, m: PageMeta, onStar: () -> Unit, onDialog: (String) -> Unit, onCopy: () -> Unit, onOpenWeb: () -> Unit, onNew: () -> Unit) {
    val shell = p.k?.style == DesignStyle.SHELL
    Row(
        Modifier.fillMaxWidth().then(if (shell) Modifier.bTop(1.dp, p.k!!.t.ink) else Modifier).horizontalScroll(rememberScrollState()).padding(horizontal = if (shell) 12.dp else 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(if (shell) 0.dp else 8.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Action(p, if (m.starred) "Starred" else "Star", onStar)
        Action(p, "Comments", { onDialog("comments") })
        Action(p, "Share", { onDialog("share") })
        if (m.isOwner) Action(p, "Publish", { onDialog("publish") })
        Action(p, "History", { onDialog("history") })
        if (m.canEdit) Action(p, "Sub-page", onNew)
        if (m.isOwner) Action(p, "Icon", { onDialog("icon") })
        Action(p, "Copy", onCopy)
        Action(p, "Web", onOpenWeb)
        if (m.isOwner) Action(p, "Trash", { onDialog("trash") })
    }
}

@Composable
private fun Body(p: Pal, md: String, api: DocsApi) {
    val blocks = remember(md) { parseBlocks(md) }
    val link = if (p.k == null) androidx.compose.material3.MaterialTheme.colorScheme.primary else p.action
    val codeBg = p.fg.copy(alpha = .10f)
    fun ann(t: String) = inline(t, link, codeBg, p.mono)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (blocks.isEmpty()) Txt(p, if (p.k?.style == DesignStyle.SHELL) "# empty page" else "This page is empty.", 14f, dim = true)
        blocks.forEach { b ->
            when (b) {
                is Block.Heading -> Txt2(p, ann(b.text), when (b.level) { 1 -> 24f; 2 -> 20f; else -> 17f }, 700, Modifier.padding(top = if (b.level <= 2) 8.dp else 4.dp), prefix = if (p.k?.style == DesignStyle.SHELL) "#".repeat(b.level) + " " else "")
                is Block.Para -> Txt2(p, ann(b.text), 15.5f, 400)
                is Block.Bullet -> Row(Modifier.padding(start = (b.depth * 18).dp)) { DText(if (p.k?.style == DesignStyle.SHELL) "-" else "•", 15.5f, p.dim, Modifier.width(18.dp), family = p.family); Txt2(p, ann(b.text), 15.5f, 400, Modifier.weight(1f)) }
                is Block.Numbered -> Row(Modifier.padding(start = (b.depth * 18).dp)) { DText("${b.n}.", 15.5f, p.dim, Modifier.width(26.dp), family = p.family, tabular = true); Txt2(p, ann(b.text), 15.5f, 400, Modifier.weight(1f)) }
                is Block.Todo -> Row(Modifier.padding(start = (b.depth * 18).dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DText(if (b.done) "[x]" else "[ ]", 14f, if (b.done) p.action else p.dim, Modifier.padding(top = 1.dp), family = p.mono)
                    Txt2(p, ann(b.text), 15.5f, 400, Modifier.weight(1f), dim = b.done)
                }
                is Block.Quote -> Row(Modifier.height(IntrinsicSize.Min)) { Box(Modifier.width(3.dp).fillMaxHeight().background(p.action)); Spacer(Modifier.width(12.dp)); Txt2(p, ann(b.text), 15.5f, 400, dim = true) }
                is Block.Code -> Box(Modifier.fillMaxWidth().then(if (p.k?.style == DesignStyle.SHELL) Modifier.border(1.dp, p.line) else Modifier.clip(p.card).background(p.surface)).horizontalScroll(rememberScrollState()).padding(14.dp)) {
                    val ccs = codeColors(p)
                    val hl = remember(b.text, b.lang, p.fg, p.bg, ccs.string) { highlightCode(b.text, b.lang, ccs) }
                    androidx.compose.material3.Text(hl, color = p.fg, style = TextStyle(fontFamily = p.mono, fontSize = 13.sp, lineHeight = 19.sp))
                }
                is Block.Image -> PageImage(api, p, b)
                is Block.Table -> Column(Modifier.horizontalScroll(rememberScrollState()).then(if (p.k?.style == DesignStyle.SHELL) Modifier.border(1.dp, p.line) else Modifier.clip(p.card).background(p.surface))) {
                    b.rows.forEachIndexed { i, r -> Row { r.forEach { c -> DText(c, 13.5f, p.fg, Modifier.widthIn(min = 90.dp, max = 220.dp).padding(horizontal = 12.dp, vertical = 8.dp), weight = if (i == 0) 700 else 400, family = p.family) } } }
                }
                Block.Rule -> Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
            }
        }
    }
}

@Composable
private fun Txt2(p: Pal, text: androidx.compose.ui.text.AnnotatedString, size: Float, weight: Int, modifier: Modifier = Modifier, dim: Boolean = false, prefix: String = "") {
    val t = if (prefix.isEmpty()) text else androidx.compose.ui.text.buildAnnotatedString { append(prefix); append(text) }
    androidx.compose.material3.Text(
        t, modifier, color = if (dim) p.dim else p.fg,
        style = TextStyle(fontFamily = p.family, fontWeight = FontWeight(weight), fontSize = size.sp, lineHeight = (size * 1.45f).sp, platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false))
    )
}

@Composable
private fun ShareDialog(api: DocsApi, p: Pal, m: PageMeta, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var info by remember { mutableStateOf<AccessInfo?>(null) }
    var who by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("edit") }
    var err by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(tick) { runCatching { info = api.access(m.id) }.onFailure { err = it.message } }
    Dialog(p, "Share", onClose) {
        val a = info
        if (a == null) Txt(p, err ?: "Loading…", 14f, dim = true)
        else {
            Txt(p, "Owner: ${a.owner.name} · ${a.owner.email}", 13f, dim = true)
            if (m.isOwner) {
                Spacer(Modifier.height(12.dp))
                Txt(p, "Anyone signed in to devh with the link", 13f, 600)
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("none" to "No access", "view" to "Can view", "edit" to "Can edit").forEach { (v, l) ->
                        Chip(p, l, a.linkAccess == v) { scope.launch { runCatching { api.setLinkAccess(m.id, v) }.fold({ tick++ }, { err = it.message }) } }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Txt(p, "Invite by email", 13f, 600)
                Box(Modifier.fillMaxWidth().padding(top = 6.dp).clip(p.card).background(if (p.k == null) p.fg.copy(alpha = .08f) else p.line).padding(horizontal = 14.dp)) {
                    DField(who, { who = it }, "name@example.com", p.fg, p.dim, p.family, 15f, keyboard = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Email))
                }
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Chip(p, "Can edit", role == "edit") { role = "edit" }
                    Chip(p, "Can view", role == "view") { role = "view" }
                    Spacer(Modifier.weight(1f))
                    Action(p, "Invite", { val w = who.trim(); if (w.isNotEmpty()) scope.launch { runCatching { api.share(m.id, w, role) }.fold({ who = ""; err = null; tick++ }, { err = it.message }) } }, primary = true, enabled = who.isNotBlank())
                }
            }
            err?.let { Txt(p, it, 13f, color = if (p.k == null) androidx.compose.material3.MaterialTheme.colorScheme.error else p.action, modifier = Modifier.padding(top = 8.dp)) }
            Spacer(Modifier.height(14.dp))
            Txt(p, "People with access", 13f, 600)
            if (a.people.isEmpty()) Txt(p, "Nobody else yet.", 13f, dim = true, modifier = Modifier.padding(top = 4.dp))
            a.people.forEach { s ->
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Txt(p, s.person.name, 14f, 600, maxLines = 1)
                        Txt(p, s.person.email + (if (s.guest) " · outside devh" else "") + (s.inheritedFrom?.let { " · from \"$it\"" } ?: ""), 12f, dim = true, maxLines = 1)
                    }
                    Txt(p, s.role, 13f, dim = true, modifier = Modifier.padding(horizontal = 8.dp))
                    if (m.isOwner && s.inheritedFrom == null) Action(p, "Remove", { scope.launch { runCatching { api.share(m.id, s.person.email, null) }.fold({ tick++ }, { err = it.message }) } })
                }
            }
        }
    }
}

@Composable
private fun HistoryDialog(api: DocsApi, p: Pal, id: String, onClose: () -> Unit) {
    var list by remember { mutableStateOf<List<Version>?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(id) { runCatching { list = api.versions(id) }.onFailure { err = it.message } }
    Dialog(p, "History", onClose) {
        val l = list
        when {
            l == null -> Txt(p, err ?: "Loading…", 14f, dim = true)
            l.isEmpty() -> Txt(p, "No saved versions yet. One is made every 10 minutes while people edit.", 14f, dim = true, modifier = Modifier.fillMaxWidth())
            else -> Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState())) {
                l.forEach { v ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Txt(p, v.title.ifBlank { "Untitled" }, 14f, 600, maxLines = 1)
                        Txt(p, fmtDate(v.at), 12f, dim = true)
                    }
                }
                Txt(p, "Restore a version from the web app.", 12f, dim = true, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}

@Composable
private fun CommentsDialog(api: DocsApi, p: Pal, id: String, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var list by remember { mutableStateOf<List<Comment>?>(null) }
    var draft by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(id, tick) { runCatching { list = api.comments(id) }.onFailure { err = it.message } }
    Dialog(p, "Comments", onClose) {
        val l = list
        if (l == null) Txt(p, err ?: "Loading…", 14f, dim = true)
        else {
            Column(Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
                if (l.isEmpty()) Txt(p, "No comments yet.", 14f, dim = true)
                l.filter { !it.deleted }.forEach { c ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        if (c.kind == "system") Txt(p, c.body, 12.5f, dim = true)
                        else { Txt(p, c.senderName, 13f, 700); Txt(p, c.body, 14.5f, lh = 1.4f); Txt(p, ago(c.created), 11.5f, dim = true) }
                    }
                }
            }
            Box(Modifier.fillMaxWidth().padding(top = 8.dp).clip(p.card).background(if (p.k == null) p.fg.copy(alpha = .08f) else p.line).padding(horizontal = 14.dp)) {
                DField(draft, { draft = it }, "Add a comment", p.fg, p.dim, p.family, 15f)
            }
            err?.let { Txt(p, it, 13f, color = if (p.k == null) androidx.compose.material3.MaterialTheme.colorScheme.error else p.action, modifier = Modifier.padding(top = 6.dp)) }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                Action(p, "Send", { val b = draft.trim(); if (b.isNotEmpty()) scope.launch { runCatching { api.comment(id, b) }.fold({ draft = ""; err = null; tick++ }, { err = it.message }) } }, primary = true, enabled = draft.isNotBlank())
            }
        }
    }
}

private val ICONS = listOf("📄", "📝", "📘", "📌", "✅", "💡", "🗂️", "📅", "🚀", "🧾", "📊", "🔒", "⭐", "🎯", "🧠", "🛠️")

@Composable
private fun IconDialog(p: Pal, current: String, onClose: () -> Unit, onPick: (String) -> Unit) {
    Dialog(p, "Page icon", onClose) {
        ICONS.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                row.forEach { e -> Box(Modifier.size(52.dp).clip(p.pill).background(if (e == current) p.action.copy(alpha = .25f) else Color.Transparent).press({ onPick(e) }), contentAlignment = Alignment.Center) { DText(e, 26f, p.fg) } }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.End) { Action(p, "Remove icon", { onPick("") }) }
    }
}
