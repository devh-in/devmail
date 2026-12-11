package `in`.devh.mail.feature.docs

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.rounded.Add
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import `in`.devh.mail.feature.calls.DevhAuthException
import `in`.devh.mail.feature.calls.DevhCredentials
import `in`.devh.mail.feature.calls.DevhSession
import `in`.devh.mail.ui.design.*
import kotlinx.coroutines.launch

private val PAGE_LINK = Regex("""docs\.devh\.in/(?:p/)?([0-9a-fA-F-]{36})""")

private enum class Filter(val label: String) { ALL("All"), TASKS("My tasks"), STARRED("Starred"), RECENT("Recent"), SHARED("Shared"), TRASH("Trash") }

private fun isQuickNote(l: String?) = l?.trimEnd('/') == DocsDeepLinks.QUICK_NOTE
private fun isMyTasks(l: String?) = l?.trimEnd('/') == DocsDeepLinks.MY_TASKS

/**
 * The Docs tab: devh sign-in (silent, with the mail password), the page tree, search, starred / recent / shared / trash,
 * and a page view with editing, sharing, history and comments. [accountKey] scopes the stored tokens to one mail account.
 */
@Composable
fun DocsHost(accountKey: String, credentials: DevhCredentials, startLink: String? = null, onBack: () -> Unit) {
    androidx.compose.material3.Surface(androidx.compose.ui.Modifier.fillMaxSize(), color = androidx.compose.material3.MaterialTheme.colorScheme.background) { DocsHostContent(accountKey, credentials, startLink, onBack) }
}

@Composable
private fun DocsHostContent(accountKey: String, credentials: DevhCredentials, startLink: String?, onBack: () -> Unit) {
    val context = LocalContext.current
    val session = remember(accountKey) { DevhSession.of(context, accountKey, credentials) }
    val api = remember(session) { DocsApi(session) }
    val p = rememberPal()
    var ready by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var open by remember { mutableStateOf<String?>(startLink?.let { PAGE_LINK.find(it)?.groupValues?.get(1) }) }
    LaunchedEffect(startLink) { startLink?.let { PAGE_LINK.find(it)?.groupValues?.get(1) }?.let { open = it } }
    var isAdmin by remember { mutableStateOf(false) }
    var admin by remember { mutableStateOf(false) }
    // Launcher shortcuts: a new note opens ready to type; My tasks opens the tasks list.
    var editNew by remember { mutableStateOf<String?>(null) }
    var noteWanted by remember { mutableStateOf(isQuickNote(startLink)) }
    var tasksWanted by remember { mutableIntStateOf(if (isMyTasks(startLink)) 1 else 0) }
    LaunchedEffect(startLink) { if (isQuickNote(startLink)) noteWanted = true; if (isMyTasks(startLink)) { open = null; tasksWanted++ } }
    var noteError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(noteWanted, ready) {
        if (noteWanted && ready) {
            noteWanted = false
            runCatching { api.create(null, quickNoteTitle()) }.fold({ editNew = it; open = it }, { noteError = it.message })
        }
    }

    LaunchedEffect(session, reload) {
        val known = session.cachedUser
        authError = null; ready = known != null; isAdmin = known != null && known.kind != "user"
        runCatching { session.me() }.fold({ ready = true; isAdmin = it.kind != "user" }, { if (!ready || it is DevhAuthException) authError = (it as? DevhAuthException)?.message ?: it.message ?: "Couldn't sign in" })
    }

    val id = open
    BackHandler(enabled = id != null && !admin) { open = null }
    when {
        authError != null -> Column(Modifier.fillMaxSize().background(p.bg)) {
            Header(p, "Docs", onBack)
            val msg = authError + "\nIf you changed your mail password, remove and re-add the account."
            val k = p.k
            if (k != null) DesignMessage(k, "Couldn't sign in to devh", msg, "Try again", { reload++ })
            else Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text2(p, "Couldn't sign in to devh", 18f, 600); Spacer(Modifier.height(6.dp)); Text2(p, msg, 14f, dim = true)
                Spacer(Modifier.height(16.dp)); Action(p, "Try again", { reload++ }, primary = true)
            }
        }
        !ready -> Box(Modifier.fillMaxSize().background(p.bg), contentAlignment = Alignment.Center) {
            val k = p.k
            if (k != null) DesignLoading(k, "Connecting") else CircularProgressIndicator()
        }
        admin -> AdminScreen(api, p, onBack = { admin = false })
        id != null -> PageScreen(api, p, id, onBack = { open = null; editNew = null }, onOpen = { open = it }, startEditing = id == editNew)
        else -> HomeScreen(api, p, onBack, onOpen = { open = it }, onAdmin = if (isAdmin) ({ admin = true }) else null,
            onQuickNote = { noteWanted = true }, showTasks = tasksWanted, startError = noteError)
    }
}

@Composable
internal fun Text2(p: Pal, text: String, size: Float, weight: Int = 400, dim: Boolean = false) =
    Txt(p, text, size, weight, dim, lh = 1.4f)

@Composable
private fun HomeScreen(api: DocsApi, p: Pal, onBack: () -> Unit, onOpen: (String) -> Unit, onAdmin: (() -> Unit)?, onQuickNote: () -> Unit, showTasks: Int, startError: String?) {
    val scope = rememberCoroutineScope()
    var pages by remember { mutableStateOf<Pages?>(null) }
    var trash by remember { mutableStateOf<List<TrashItem>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var filter by remember { mutableStateOf(Filter.ALL) }
    var query by remember { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }
    var confirmForever by remember { mutableStateOf<TrashItem?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    var tasks by remember { mutableStateOf<List<DocTask>?>(null) }
    var showDone by remember { mutableStateOf(false) }
    LaunchedEffect(showTasks) { if (showTasks > 0) filter = Filter.TASKS }
    LaunchedEffect(startError) { if (startError != null) error = startError }
    LaunchedEffect(filter, showDone, tick) {
        if (filter == Filter.TASKS) runCatching { api.tasks(showDone) }.fold({ tasks = it; error = null }, { error = it.message })
    }
    fun check(t: DocTask, done: Boolean) {
        tasks = tasks?.map { if (it.doc == t.doc && it.idx == t.idx) it.copy(done = done) else it }
        scope.launch { runCatching { api.checkTask(t, done) }.onFailure { error = it.message; tick++ } }
    }

    LaunchedEffect(tick) {
        if (pages == null) {
            api.session.cached { api.pages() }?.let { pages = it }
            api.session.cached { api.trashList() }?.let { trash = it }
        }
        runCatching { api.pages() }.fold({ pages = it; error = null }, { error = it.message })
        runCatching { api.trashList() }.onSuccess { trash = it }
    }

    fun create(parent: String? = null) {
        if (creating) return
        creating = true
        scope.launch {
            runCatching { api.create(parent) }.fold({ onOpen(it) }, { error = it.message })
            creating = false
        }
    }

    val shell = p.k?.style == DesignStyle.SHELL
    Column(Modifier.fillMaxSize().background(p.bg).navigationBarsPadding()) {
        Header(p, "Docs", onBack) {
            Action(p, "Quick note", onQuickNote)
            if (onAdmin != null) Action(p, "Admin", onAdmin)
        }
        // search
        val dimSearch = p.dim.copy(alpha = if (shell) .55f else 1f)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 8.dp).then(if (shell) Modifier.bBottom(1.dp, p.line) else Modifier.height(50.dp).then(Modifier.background(p.surface, p.pill)).padding(horizontal = 18.dp)),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (shell) DText("/", 15f, p.action, weight = 800, family = p.family)
            DField(query, { query = it }, if (shell) "search pages" else "Search pages", p.fg, dimSearch, p.family, 15f, modifier = Modifier.weight(1f), cursor = if (shell) p.action else p.fg)
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Filter.entries.forEach { f -> Chip(p, f.label, filter == f) { filter = f } }
        }
        val all = pages
        val q = query.trim().lowercase()
        val shown: List<PageItem>
        val depths = HashMap<String, Int>()
        if (all != null) {
            val mine = all.mine
            val byId = (all.mine + all.linked).associateBy { it.id }
            fun depth(x: PageItem): Int { var d = 0; var c = x.parent; while (c != null && byId.containsKey(c) && d < 8) { d++; c = byId[c]?.parent }; return d }
            shown = when {
                q.isNotEmpty() -> (mine + all.linked).distinctBy { it.id }.filter { it.title.lowercase().contains(q) }
                filter == Filter.STARRED -> (mine + all.linked).distinctBy { it.id }.filter { it.starred }
                filter == Filter.RECENT -> (mine + all.linked).distinctBy { it.id }.filter { it.opened != null }.sortedByDescending { it.opened }.take(30)
                filter == Filter.SHARED -> all.linked
                filter == Filter.TRASH || filter == Filter.TASKS -> emptyList()
                else -> ordered(mine.filter { it.parent == null || !byId.containsKey(it.parent) }, mine).also { l -> l.forEach { depths[it.id] = depth(it) } }
            }
        } else shown = emptyList()

        Box(Modifier.weight(1f).fillMaxWidth()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 6.dp, bottom = 88.dp)) {
            if (all == null && error == null) item { Txt(p, "loading…", 14f, dim = true, modifier = Modifier.padding(20.dp)) }
            error?.let { e -> item { Txt(p, e, 13f, color = if (shell) p.action else MaterialErr(p), modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) } }
            if (filter == Filter.TASKS && q.isEmpty()) {
                val t = tasks
                item(key = "tasks:top") {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Txt(p, "To-dos from your pages and ones people gave you. Dated ones are in your calendar too.", 13f, dim = true, modifier = Modifier.weight(1f), lh = 1.4f)
                        Chip(p, "Done", showDone) { showDone = !showDone }
                    }
                }
                if (t == null && error == null) item { Txt(p, "loading…", 14f, dim = true, modifier = Modifier.padding(20.dp)) }
                if (t != null && t.none { !it.done || showDone }) item {
                    Txt(p, "No tasks. Add \"- [ ] \" to-dos to a page; type /due to give one a date and @name to give it to someone.", 14f, dim = true, modifier = Modifier.padding(20.dp), lh = 1.4f)
                }
                if (t != null) taskList(p, t, showDone, onOpen, ::check)
            } else if (filter == Filter.TRASH && q.isEmpty()) {
                val t = trash.orEmpty()
                if (trash != null && t.isEmpty()) item { Txt(p, "Trash is empty. Pages stay here for 30 days.", 14f, dim = true, modifier = Modifier.padding(20.dp)) }
                items(t, key = { it.id }) { x ->
                    ListRow(p, x.title, "Deleted ${ago(x.trashed)}", x.icon, 0, onClick = {}) {
                        Action(p, "Restore", { scope.launch { runCatching { api.restore(x.id) }.onFailure { error = it.message }; tick++ } })
                        Action(p, "Delete", { confirmForever = x })
                    }
                }
            } else {
                if (all != null && shown.isEmpty() && error == null) item {
                    Txt(p, when { q.isNotEmpty() -> "No pages match."; filter == Filter.STARRED -> "Star a page to keep it here."; filter == Filter.RECENT -> "Pages you open show up here."; filter == Filter.SHARED -> "Nothing has been shared with you."; else -> "No pages yet. Start one." }, 14f, dim = true, modifier = Modifier.padding(20.dp))
                }
                items(shown, key = { it.id }) { x ->
                    ListRow(p, x.title, (if (x.owner.isNotBlank() && filter == Filter.SHARED) "${x.ownerName} · " else "") + "Edited ${ago(x.updated)}", x.icon, depths[x.id] ?: 0, onClick = { onOpen(x.id) }) {
                        if (x.starred) Txt(p, if (shell) "*" else "★", 15f, color = p.action)
                    }
                }
            }
        }
        if (shell) ShellFab(p.k!!, if (creating) "creating…" else "new page", { create() }, Modifier.align(Alignment.BottomEnd))
        else androidx.compose.material3.ExtendedFloatingActionButton(
            onClick = { create() },
            icon = { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Rounded.Add, null) },
            text = { androidx.compose.material3.Text(if (creating) "Creating…" else "New page") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
        }
    }
    confirmForever?.let { t ->
        Dialog(p, "Delete forever?", { confirmForever = null }, "Delete", { confirmForever = null; scope.launch { runCatching { api.deleteForever(t.id) }.onFailure { error = it.message }; tick++ } }, destructive = true, body = "\"${t.title.ifBlank { "Untitled" }}\" and the pages inside it will be gone for good.")
    }
}

@Composable
private fun MaterialErr(p: Pal): androidx.compose.ui.graphics.Color = if (p.k == null) androidx.compose.material3.MaterialTheme.colorScheme.error else p.action

private fun quickNoteTitle(): String =
    "Note, " + java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("d MMM HH:mm"))

/** Pages in tree order: each parent followed by its children (by position). */
private fun ordered(roots: List<PageItem>, all: List<PageItem>): List<PageItem> {
    val kids = all.groupBy { it.parent }
    val out = ArrayList<PageItem>()
    fun walk(x: PageItem, d: Int) { out += x; if (d < 8) kids[x.id]?.sortedBy { it.position }?.forEach { walk(it, d + 1) } }
    roots.sortedBy { it.position }.forEach { walk(it, 0) }
    return out
}
