package `in`.devh.mail.feature.docs

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import `in`.devh.mail.ui.design.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

/** A picture in a page. Fetched with the devh sign-in; shows its alt text while loading or if it fails. */
@Composable
internal fun PageImage(api: DocsApi, p: Pal, b: Block.Image) {
    val bmp by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, b.src) {
        value = runCatching {
            val bytes = api.image(b.src)
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
            var s = 1
            while (o.outWidth / s > 2400) s *= 2
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = s })?.asImageBitmap()
        }.getOrNull()
    }
    val shell = p.k?.style == DesignStyle.SHELL
    val img = bmp
    if (img != null) Image(img, b.alt, Modifier.fillMaxWidth().then(if (shell) Modifier.border(1.dp, p.line) else Modifier.clip(p.card)), contentScale = ContentScale.FillWidth)
    else Box(Modifier.fillMaxWidth().height(96.dp).then(if (shell) Modifier.border(1.dp, p.line) else Modifier.clip(p.card).background(p.surface)), Alignment.Center) {
        Txt(p, b.alt.ifBlank { "Picture" }, 13f, dim = true)
    }
}

/** People matching what was typed after "@", shown above the keyboard. */
@Composable
internal fun MentionBar(api: DocsApi, p: Pal, query: String, onPick: (Person) -> Unit) {
    var found by remember { mutableStateOf<List<Person>>(emptyList()) }
    var failed by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(query) {
        delay(180)
        runCatching { api.people(query) }.fold({ found = it.take(8); failed = null }, { failed = it.message })
    }
    val shell = p.k?.style == DesignStyle.SHELL
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).heightIn(max = 220.dp)
            .then(if (shell) Modifier.border(1.dp, p.line).background(p.bg) else Modifier.clip(p.card).background(p.surface))
            .verticalScroll(rememberScrollState())
    ) {
        if (found.isEmpty()) Txt(p, failed ?: if (query.isEmpty()) "Type a name to mention someone" else "Nobody found", 13f, dim = true, modifier = Modifier.padding(14.dp))
        found.forEach { who ->
            Column(Modifier.fillMaxWidth().press({ onPick(who) }).padding(horizontal = 14.dp, vertical = 8.dp)) {
                Txt(p, who.name, 14.5f, 600, maxLines = 1); Txt(p, who.email, 12f, dim = true, maxLines = 1)
            }
        }
    }
}

/** Owner settings for reaching a page without a devh account: off, web link, or web link with a passcode; plus the short address. */
@Composable
internal fun PublishDialog(api: DocsApi, p: Pal, m: PageMeta, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var info by remember { mutableStateOf<AccessInfo?>(null) }
    var mode by remember { mutableStateOf("inherit") }
    var passcode by remember { mutableStateOf("") }
    var slug by remember { mutableStateOf(m.slug.orEmpty()) }
    var err by remember { mutableStateOf<String?>(null) }
    var saved by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { runCatching { api.access(m.id) }.fold({ info = it; mode = it.publicAccess ?: "inherit" }, { err = it.message }) }
    fun apply(f: JSONObject, done: String) = scope.launch {
        runCatching { api.patch(m.id, f) }.fold({ err = null; saved = done }, { err = it.message; saved = null })
    }
    Dialog(p, "Publish", onClose) {
        if (info == null) { Txt(p, err ?: "Loading…", 14f, dim = true); return@Dialog }
        Txt(p, "Who can open this page without signing in to devh", 13f, 600)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("inherit" to "Like parent", "off" to "Off", "web" to "Web link", "passcode" to "Passcode").forEach { (v, l) -> Chip(p, l, mode == v) { mode = v } }
        }
        info?.publicFrom?.let { Txt(p, "Currently set on \"$it\"", 12f, dim = true, modifier = Modifier.padding(top = 4.dp)) }
        if (mode == "passcode") {
            Box(Modifier.fillMaxWidth().padding(top = 8.dp).clip(p.card).background(if ((p.k?.style ?: DesignStyle.DECK) == DesignStyle.DECK) p.fg.copy(alpha = .08f) else p.line).padding(horizontal = 14.dp)) {
                DField(passcode, { passcode = it }, "Passcode (4 to 64 characters)", p.fg, p.dim, p.family, 15f)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
            Action(p, "Apply", {
                val f = JSONObject().put("public_access", mode)
                if (mode == "passcode" && passcode.isNotBlank()) f.put("passcode", passcode.trim())
                apply(f, "Saved")
            }, primary = true)
        }
        Spacer(Modifier.height(10.dp))
        Txt(p, "Short address", 13f, 600)
        Box(Modifier.fillMaxWidth().padding(top = 6.dp).clip(p.card).background(if ((p.k?.style ?: DesignStyle.DECK) == DesignStyle.DECK) p.fg.copy(alpha = .08f) else p.line).padding(horizontal = 14.dp)) {
            DField(slug, { slug = it.lowercase() }, "my-page (3 to 60 letters, digits, dashes)", p.fg, p.dim, p.family, 15f)
        }
        Txt(p, if (slug.isBlank()) "Empty removes the short address." else "$DOCS_BASE/$slug", 12f, dim = true, modifier = Modifier.padding(top = 4.dp))
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) { Action(p, "Save address", { apply(JSONObject().put("slug", slug.trim()), "Address saved") }, primary = true) }
        saved?.let { Txt(p, it, 13f, color = p.action, modifier = Modifier.padding(top = 6.dp)) }
        err?.let { Txt(p, it, 13f, color = if (p.k == null) androidx.compose.material3.MaterialTheme.colorScheme.error else p.action, modifier = Modifier.padding(top = 6.dp)) }
    }
}

/** For org admins: how much Docs is used, and the audit log. Counts only, never page contents. */
@Composable
internal fun AdminScreen(api: DocsApi, p: Pal, onBack: () -> Unit) {
    var tab by remember { mutableStateOf("use") }
    var stats by remember { mutableStateOf<AdminStats?>(null) }
    var audit by remember { mutableStateOf<List<AuditItem>>(emptyList()) }
    var next by remember { mutableStateOf<Long?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    var more by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { runCatching { stats = api.adminStats() }.onFailure { err = it.message } }
    LaunchedEffect(Unit) { runCatching { api.adminAudit() }.fold({ audit = it.items; next = it.next }, { err = it.message }) }
    androidx.activity.compose.BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize().background(p.bg).navigationBarsPadding()) {
        Header(p, "Docs admin", onBack)
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(p, "Use", tab == "use") { tab = "use" }; Chip(p, "Audit log", tab == "audit") { tab = "audit" }
        }
        err?.let { Txt(p, it, 13f, color = if (p.k == null) androidx.compose.material3.MaterialTheme.colorScheme.error else p.action, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(vertical = 8.dp)) {
            if (tab == "use") {
                val s = stats
                if (s == null) item { Txt(p, "loading…", 14f, dim = true, modifier = Modifier.padding(20.dp)) }
                else {
                    item { Txt(p, "${s.pages} pages in this organization. Admins see counts, never the pages.", 13f, dim = true, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp), lh = 1.4f) }
                    items(s.people, key = { it.sub }) { x -> ListRow(p, x.email, "${x.pages} pages · ${x.words} words" + (x.lastEdit?.let { " · edited ${ago(it)}" } ?: ""), "", 0, onClick = {}) }
                }
            } else {
                if (audit.isEmpty() && err == null) item { Txt(p, "Nothing logged yet.", 14f, dim = true, modifier = Modifier.padding(20.dp)) }
                items(audit, key = { it.id }) { a -> ListRow(p, a.action, listOfNotNull(a.actorEmail ?: a.actor, fmtDate(a.at)).joinToString(" · "), "", 0, onClick = {}) }
                if (next != null) item {
                    Box(Modifier.fillMaxWidth().padding(16.dp), Alignment.Center) {
                        Action(p, "Load more", { val n = next; if (n != null) scope.launch { runCatching { api.adminAudit(n) }.fold({ audit = audit + it.items; next = it.next }, { err = it.message }) } })
                    }
                }
            }
        }
    }
}
