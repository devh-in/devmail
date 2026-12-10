@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package `in`.devh.mail.feature.drive

import androidx.compose.ui.unit.sp
import androidx.compose.foundation.border
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import `in`.devh.mail.ui.design.expressiveClick
import `in`.devh.mail.ui.design.reveal
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import `in`.devh.mail.feature.calls.DevhSession
import `in`.devh.mail.ui.design.bBottom
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class Tab(val label: String, val view: String) {
    MINE("My files", "mine"), SHARED("Shared with me", "shared"), RECENT("Recent", "recent"), TRASH("Trash", "trash")
}

private enum class Sort(val label: String) { NAME("Name"), DATE("Last modified"), SIZE("Size") }

private const val TRASH_DAYS = 30L

private class Upload(val key: Long, val name: String, val size: Long, val parent: String?) {
    var progress by mutableFloatStateOf(0f)
    var job: Job? = null
}

private class Download(val node: DNode) {
    var progress by mutableFloatStateOf(0f)
    var job: Job? = null
}

/** What to do with a file once it is downloaded. */
private enum class After { VIEW, SEND, SAVE }

private val zone: ZoneId get() = ZoneId.systemDefault()

internal fun sizeText(n: Long): String {
    if (n < 1024) return "$n B"
    val units = listOf("KB", "MB", "GB", "TB")
    var v = n / 1024.0; var i = 0
    while (v >= 1024 && i < units.size - 1) { v /= 1024; i++ }
    return (if (v >= 100 || v % 1.0 == 0.0) "%.0f" else "%.1f").format(Locale.getDefault(), v) + " " + units[i]
}

private fun dateText(t: Instant): String {
    val d = t.atZone(zone)
    val today = LocalDate.now(zone)
    return when {
        d.toLocalDate() == today -> DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()).format(d)
        d.year == today.year -> DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()).format(d)
        else -> DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()).format(d)
    }
}

private fun fullDate(t: Instant): String = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.getDefault()).format(t.atZone(zone))

private fun daysLeft(until: Instant): Long = maxOf(0, Duration.between(Instant.now(), until).toHours().let { (it + 23) / 24 })

private fun expiryText(e: Instant): String = when (val d = daysLeft(e)) {
    0L -> "Deletes today"; 1L -> "Deletes tomorrow"; else -> "Deletes in $d days"
}

private fun iconOf(n: DNode): ImageVector = when {
    n.isFolder -> Icons.Rounded.Folder
    n.mime.startsWith("image/") -> Icons.Rounded.Image
    n.mime.startsWith("video/") -> Icons.Rounded.Movie
    n.mime.startsWith("audio/") -> Icons.Rounded.AudioFile
    n.mime == "application/pdf" -> Icons.Rounded.PictureAsPdf
    n.mime.contains("zip") || n.mime.contains("compressed") || n.mime.contains("tar") -> Icons.Rounded.FolderZip
    n.mime.startsWith("text/") || n.mime.contains("document") || n.mime.contains("msword") -> Icons.Rounded.Description
    n.mime.contains("sheet") || n.mime.contains("excel") || n.mime == "text/csv" -> Icons.Rounded.TableChart
    n.mime.contains("presentation") || n.mime.contains("powerpoint") -> Icons.Rounded.Slideshow
    else -> Icons.AutoMirrored.Rounded.InsertDriveFile
}

private fun fileMeta(context: Context, uri: Uri): Pair<String, Long> {
    var name = uri.lastPathSegment?.substringAfterLast('/') ?: "file"
    var size = -1L
    runCatching {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME, android.provider.OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                c.getString(0)?.let { name = it }
                if (!c.isNull(1)) size = c.getLong(1)
            }
        }
    }
    if (size < 0) size = runCatching { context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } }.getOrNull() ?: -1L
    return name to size
}

/** Where a downloaded file lives: under the app's shared FileProvider cache path. */
private fun cacheFile(context: Context, n: DNode): File {
    val safe = n.name.map { if (it == '/' || it == '\\' || it.code < 32) '_' else it }.joinToString("").ifBlank { "file" }
    return File(context.cacheDir, "attachments/drive/${n.id}-${n.updated.toEpochMilli()}/$safe")
}

private fun mimeFor(n: DNode): String = n.mime.ifBlank { null }
    ?: android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(n.name.substringAfterLast('.', "").lowercase())
    ?: "application/octet-stream"

/**
 * devh Drive in the app: browse folders, files shared with you, recent files and the trash;
 * upload, create folders, rename, move, delete and restore; open files with other apps or preview
 * images; share with people of the organization or by a public link.
 */
@Composable
fun DriveHost(session: DevhSession, onBack: () -> Unit, startFolder: String? = null) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { DriveContent(session, onBack, startFolder) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DriveContent(session: DevhSession, onBack: () -> Unit, startFolder: String? = null) {
    val api = remember(session) { DriveApi(session) }
    val context = LocalContext.current
    val loader = remember(api) {
        ImageLoader.Builder(context).okHttpClient(api.http).respectCacheHeaders(false).crossfade(true).build()
    }
    val scope = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }
    fun say(msg: String) { scope.launch { snack.currentSnackbarData?.dismiss(); snack.showSnackbar(msg) } }

    var tabName by rememberSaveable { mutableStateOf(Tab.MINE.name) }
    val tab = Tab.valueOf(tabName)
    val stack = remember { mutableStateListOf<Crumb>() }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var sortName by rememberSaveable { mutableStateOf(Sort.NAME.name) }
    val sort = Sort.valueOf(sortName)
    var desc by rememberSaveable { mutableStateOf(false) }

    var listing by remember { mutableStateOf<Listing?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    var usage by remember { mutableStateOf<Usage?>(null) }
    val uploads = remember { mutableStateListOf<Upload>() }
    var download by remember { mutableStateOf<Download?>(null) }

    var actions by remember { mutableStateOf<DNode?>(null) }
    var sharing by remember { mutableStateOf<DNode?>(null) }
    var moving by remember { mutableStateOf<DNode?>(null) }
    var renaming by remember { mutableStateOf<DNode?>(null) }
    var deleting by remember { mutableStateOf<DNode?>(null) }
    var preview by remember { mutableStateOf<DNode?>(null) }
    var newFolder by remember { mutableStateOf(false) }
    var addMenu by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var emptyTrash by remember { mutableStateOf(false) }
    var pendingSave by remember { mutableStateOf<Pair<DNode, File>?>(null) }

    val folderId = stack.lastOrNull()?.id
    val inSearch = searching && query.isNotBlank()
    val role = if (folderId == null) (if (tab == Tab.MINE) "owner" else "viewer") else listing?.role ?: "viewer"
    val canAdd = !inSearch && !searching && (if (folderId == null) tab == Tab.MINE else role == "owner" || role == "editor")

    LaunchedEffect(tab, folderId, if (searching) query else "", searching, reload) {
        err = null
        if (searching) {
            if (query.isBlank()) { listing = Listing(null, "owner", emptyList(), emptyList()); return@LaunchedEffect }
            delay(300)
        } else if (listing == null) api.session.cached { api.list(folderId, tab.view) }?.let { listing = it }
        runCatching {
            if (searching) api.list(null, "search", query.trim()) else api.list(folderId, tab.view)
        }.fold({ l ->
            listing = l
            if (folderId != null && l.path.isNotEmpty() && l.path.last().id == folderId && l.path != stack.toList()) {
                stack.clear(); stack.addAll(l.path)
            }
        }, { if (it !is CancellationException) err = it.message ?: "Couldn't load your files" })
        refreshing = false
    }
    LaunchedEffect(reload) { runCatching { api.usage() }.onSuccess { usage = it } }

    fun go(n: DNode) {
        if (searching) { searching = false; query = ""; tabName = (if (n.mine) Tab.MINE else Tab.SHARED).name; stack.clear() }
        else if (tab == Tab.RECENT || tab == Tab.TRASH) return
        listing = null
        stack.add(Crumb(n.id, n.name))
    }

    fun act(n: DNode, file: File, after: After) {
        when (after) {
            After.SAVE -> pendingSave = n to file
            else -> {
                val uri = runCatching { FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file) }.getOrElse { say("Couldn't open ${n.name}"); return }
                val intent = if (after == After.VIEW) Intent(Intent.ACTION_VIEW).setDataAndType(uri, mimeFor(n))
                else Intent(Intent.ACTION_SEND).setType(mimeFor(n)).putExtra(Intent.EXTRA_STREAM, uri).also { it.clipData = ClipData.newRawUri(n.name, uri) }
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                runCatching { context.startActivity(Intent.createChooser(intent, if (after == After.VIEW) "Open with" else "Send ${n.name}")) }
                    .onFailure { say("No app can open this file") }
            }
        }
    }

    fun fetch(n: DNode, after: After) {
        val file = cacheFile(context, n)
        if (file.exists() && file.length() == n.size) { act(n, file, after); return }
        // Old copies of this file (before it changed) are no longer needed.
        file.parentFile?.parentFile?.listFiles { f -> f.name.startsWith(n.id + "-") }?.forEach { it.deleteRecursively() }
        val d = Download(n)
        download = d
        d.job = scope.launch {
            runCatching { api.download(n.id, n.size, file) { p -> d.progress = p } }
                .onSuccess { if (download === d) { download = null; act(n, file, after) } }
                .onFailure { if (download === d) download = null; if (it !is CancellationException) say(it.message ?: "Download failed") }
        }
    }

    // A drive.devh.in/folder/{id} link: show that folder with its path.
    LaunchedEffect(startFolder) {
        val id = startFolder ?: return@LaunchedEffect
        runCatching { api.detail(id) }.onSuccess { d ->
            if (!d.node.isFolder) return@onSuccess
            searching = false; query = ""
            tabName = (if (d.node.mine) Tab.MINE else Tab.SHARED).name
            listing = null
            stack.clear()
            stack.addAll(d.path.filter { it.id != d.node.id })
            stack.add(Crumb(d.node.id, d.node.name))
        }.onFailure { say(it.message ?: "Couldn't open that folder") }
    }

    fun open(n: DNode) {
        when {
            n.trashed != null -> actions = n
            n.isFolder -> go(n)
            n.isImage -> preview = n
            else -> fetch(n, After.VIEW)
        }
    }

    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val (n, file) = pendingSave ?: return@rememberLauncherForActivityResult
        pendingSave = null
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } } ?: error("no stream")
                }
            }.fold({ say("Saved ${n.name}") }, { say("Couldn't save ${n.name}") })
        }
    }
    LaunchedEffect(pendingSave) { pendingSave?.let { saver.launch(it.first.name) } }

    fun startUploads(uris: List<Uri>) {
        val parent = folderId
        uris.forEach { uri ->
            val (name, size) = fileMeta(context, uri)
            if (size < 0) { say("Couldn't read $name"); return@forEach }
            usage?.let { u -> if (u.total > 0 && u.used + size > u.total) { say("Not enough space for $name"); return@forEach } }
            val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
            val up = Upload(System.nanoTime(), name, size, parent)
            uploads.add(up)
            up.job = scope.launch {
                runCatching {
                    api.upload(name, size, mime, parent, { context.contentResolver.openInputStream(uri) ?: error("Couldn't read $name") }) { p -> up.progress = p }
                }.fold({
                    uploads.remove(up); reload++; say("Uploaded $name")
                }, {
                    uploads.remove(up)
                    if (it !is CancellationException) say("$name: ${it.message ?: "upload failed"}")
                })
            }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris -> if (uris.isNotEmpty()) startUploads(uris) }

    fun mutate(done: String?, block: suspend () -> Unit) {
        scope.launch {
            runCatching { block() }.fold({ reload++; done?.let(::say) }, { say(it.message ?: "Something went wrong") })
        }
    }

    BackHandler(enabled = preview == null && (stack.isNotEmpty() || searching)) {
        when {
            searching -> { searching = false; query = "" }
            else -> { stack.removeAt(stack.lastIndex); listing = null }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            snackbarHost = { SnackbarHost(snack) { `in`.devh.mail.ui.design.DevmailSnackbar(it) } },
            topBar = {
                val sk = `in`.devh.mail.ui.design.rememberDK()
                if (sk != null) {
                    Column(Modifier.fillMaxWidth().background(sk.t.bg)) {
                        val path = "~/drive" + (if (stack.isEmpty() && tab != Tab.MINE) "/" + tab.view else "") + stack.joinToString("") { "/" + it.name.lowercase().replace(' ', '-') }
                        `in`.devh.mail.ui.design.ShellHeader(sk, path, onBack = {
                            when {
                                searching -> { searching = false; query = "" }
                                stack.isNotEmpty() -> { stack.removeAt(stack.lastIndex); listing = null }
                                else -> onBack()
                            }
                        }) {
                            `in`.devh.mail.ui.design.ShellAction(sk, "/", { searching = !searching; if (!searching) query = "" }, strong = searching)
                            Box {
                                `in`.devh.mail.ui.design.ShellAction(sk, "sort:" + sort.name.lowercase() + if (desc) "↓" else "↑", { sortMenu = true })
                                `in`.devh.mail.ui.design.DevmailMenu(sortMenu, { sortMenu = false }) {
                                    Sort.entries.forEach { st ->
                                        `in`.devh.mail.ui.design.DevmailMenuItem(st.label) {
                                            if (st == sort) desc = !desc else { sortName = st.name; desc = st != Sort.NAME }
                                            sortMenu = false
                                        }
                                    }
                                    if (tab == Tab.TRASH && !searching && listing?.items?.isNotEmpty() == true)
                                        `in`.devh.mail.ui.design.DevmailMenuItem("Empty trash", destructive = true) { sortMenu = false; emptyTrash = true }
                                }
                            }
                        }
                        if (searching) Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).bBottomShell(sk), verticalAlignment = Alignment.CenterVertically) {
                            `in`.devh.mail.ui.design.DText("/", 15f, sk.fg, weight = 800, family = sk.family)
                            Spacer(Modifier.width(10.dp))
                            `in`.devh.mail.ui.design.DField(query, { query = it }, "search drive", sk.fg, sk.dim, sk.family, 15f, modifier = Modifier.weight(1f))
                        } else if (stack.isEmpty()) {
                            `in`.devh.mail.ui.design.DevhTabs(Tab.entries.map { it.label.lowercase().substringBefore(" with") }, Tab.entries.indexOf(tab), { i -> val t = Tab.entries[i]; if (t != tab) { tabName = t.name; listing = null } })
                        }
                    }
                    return@Scaffold
                }
                Column(Modifier.fillMaxWidth().statusBarsPadding()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton({
                            when {
                                searching -> { searching = false; query = "" }
                                stack.isNotEmpty() -> { stack.removeAt(stack.lastIndex); listing = null }
                                else -> onBack()
                            }
                        }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                        if (searching) {
                            val focus = remember { androidx.compose.ui.focus.FocusRequester() }
                            LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
                            TextField(
                                query, { query = it }, Modifier.weight(1f).focusRequester(focus),
                                placeholder = { Text("Search in Drive") }, singleLine = true,
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                                ),
                                trailingIcon = { if (query.isNotEmpty()) IconButton({ query = "" }) { Icon(Icons.Rounded.Close, "Clear") } },
                            )
                        } else {
                            Text(stack.lastOrNull()?.name ?: "Drive", Modifier.weight(1f).padding(start = 4.dp),
                                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            IconButton({ searching = true }) { Icon(Icons.Rounded.Search, "Search") }
                        }
                        Box {
                            IconButton({ sortMenu = true }) { Icon(Icons.AutoMirrored.Rounded.Sort, "Sort") }
                            `in`.devh.mail.ui.design.DevmailMenu(sortMenu, { sortMenu = false }) {
                                Sort.entries.forEach { s ->
                                    val mark = if (s == sort) (if (desc) "  ↓" else "  ↑") else ""
                                    `in`.devh.mail.ui.design.DevmailMenuItem(s.label + mark) {
                                        if (s == sort) desc = !desc else { sortName = s.name; desc = s != Sort.NAME }
                                        sortMenu = false
                                    }
                                }
                                if (tab == Tab.TRASH && !searching && listing?.items?.isNotEmpty() == true) {
                                    HorizontalDivider()
                                    `in`.devh.mail.ui.design.DevmailMenuItem("Empty trash", destructive = true) { sortMenu = false; emptyTrash = true }
                                }
                            }
                        }
                    }
                    if (!searching) {
                        if (stack.isEmpty()) {
                            `in`.devh.mail.ui.design.DevhTabs(Tab.entries.map { it.label }, Tab.entries.indexOf(tab), { i -> val t = Tab.entries[i]; if (t != tab) { tabName = t.name; listing = null } })
                        } else {
                            Breadcrumbs(tab, stack) { i ->
                                if (i < 0) stack.clear() else { while (stack.size > i + 1) stack.removeAt(stack.lastIndex) }
                                listing = null
                            }
                        }
                    }
                }
            },
            floatingActionButton = {
                if (canAdd && !`in`.devh.mail.ui.design.isShell) MediumFloatingActionButton({ addMenu = true }) { Icon(Icons.Rounded.Add, "New", Modifier.size(FloatingActionButtonDefaults.MediumIconSize)) }
            },
        ) { pad ->
            val ptr = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
            PullToRefreshBox(refreshing, { refreshing = true; reload++ }, Modifier.fillMaxSize().padding(pad), state = ptr, indicator = {
                `in`.devh.mail.ui.design.DevhRefreshIndicator(ptr, refreshing, Modifier.align(Alignment.TopCenter))
            }) {
                val items = listing?.items?.let { l ->
                    val cmp: Comparator<DNode> = when (sort) {
                        Sort.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
                        Sort.DATE -> compareBy { if (tab == Tab.TRASH) it.trashed ?: it.updated else it.updated }
                        Sort.SIZE -> compareBy { it.size }
                    }
                    l.sortedWith(compareBy<DNode> { !it.isFolder }.then(if (desc) cmp.reversed() else cmp))
                }
                val visibleUploads = uploads.filter { it.parent == folderId && !searching && (folderId != null || tab == Tab.MINE) }
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
                    if (tab == Tab.MINE && stack.isEmpty() && !searching) usage?.let { u -> item("usage") { UsageCard(u) } }
                    if (tab == Tab.TRASH && stack.isEmpty() && !searching) item("trash-note") {
                        val sk = `in`.devh.mail.ui.design.rememberDK()
                        if (sk != null) { `in`.devh.mail.ui.design.ShellComment(sk, "items in the trash are deleted for good after $TRASH_DAYS days"); return@item }
                        Text("Items in the trash are deleted for good after $TRASH_DAYS days.", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                    }
                    items(visibleUploads, key = { "up-" + it.key }) { up -> UploadRow(up) { up.job?.cancel() } }
                    when {
                        err != null -> item("err") {
                            val sk = `in`.devh.mail.ui.design.rememberDK()
                            if (sk != null) { `in`.devh.mail.ui.design.ShellError(sk, err!!) { reload++ }; return@item }
                            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(err!!, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                                `in`.devh.mail.ui.design.DevmailTextButton({ reload++ }) { Text("Try again") }
                            }
                        }
                        items == null -> item("loading") { `in`.devh.mail.ui.design.DevhLoading(Modifier.fillMaxWidth().padding(32.dp)) }
                        items.isEmpty() && visibleUploads.isEmpty() -> item("empty") {
                            EmptyState(when {
                                searching && query.isBlank() -> "Search by name across your files and files shared with you"
                                searching -> "Nothing matches “${query.trim()}”"
                                stack.isNotEmpty() -> "This folder is empty"
                                tab == Tab.MINE -> "No files yet. Tap + to upload or make a folder"
                                tab == Tab.SHARED -> "Nothing has been shared with you yet"
                                tab == Tab.RECENT -> "No recent files"
                                else -> "The trash is empty"
                            })
                        }
                        else -> itemsIndexed(items, key = { _, it -> it.id }) { i, n ->
                            NodeRow(api, loader, n, tab, searching, onClick = { open(n) }, onMore = { actions = n }, index = i, count = items.size)
                        }
                    }
                }
                val fab = `in`.devh.mail.ui.design.rememberDK()
                if (fab != null && canAdd) `in`.devh.mail.ui.design.ShellFab(fab, "new", { addMenu = true }, Modifier.align(Alignment.BottomEnd).navigationBarsPadding())
            }
        }

        preview?.let { n ->
            ImagePreview(api, loader, n, onClose = { preview = null }, onOpenWith = { fetch(n, After.VIEW) }, onSend = { fetch(n, After.SEND) }, onMore = { actions = n })
        }
    }

    download?.let { d ->
        `in`.devh.mail.ui.design.DevmailAlertDialog(
            onDismissRequest = {},
            title = { Text("Downloading") },
            text = {
                Column {
                    Text(d.node.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(progress = { d.progress }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Text("${sizeText((d.node.size * d.progress).toLong())} of ${sizeText(d.node.size)}", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { `in`.devh.mail.ui.design.DevmailTextButton({ d.job?.cancel(); download = null }) { Text("Cancel") } },
        )
    }

    if (addMenu) {
        `in`.devh.mail.ui.design.DevmailSheet(onDismissRequest = { addMenu = false }) {
            Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                SheetAction(Icons.Rounded.UploadFile, "Upload files") { addMenu = false; picker.launch("*/*") }
                SheetAction(Icons.Rounded.CreateNewFolder, "New folder") { addMenu = false; newFolder = true }
            }
        }
    }

    if (newFolder) {
        NameDialog("New folder", "Untitled folder", "Create", selectBase = false, onDismiss = { newFolder = false }) { name ->
            newFolder = false
            mutate("Created $name") { api.createFolder(name, folderId) }
        }
    }

    renaming?.let { n ->
        NameDialog("Rename", n.name, "Rename", selectBase = !n.isFolder, onDismiss = { renaming = null }) { name ->
            renaming = null
            if (name != n.name) mutate("Renamed to $name") { api.rename(n.id, name) }
        }
    }

    deleting?.let { n ->
        `in`.devh.mail.ui.design.DevmailAlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete forever?") },
            text = { Text("“${n.name}” will be deleted for good. This can't be undone.") },
            confirmButton = { `in`.devh.mail.ui.design.DevmailTextButton({ deleting = null; mutate("Deleted ${n.name}") { api.deleteForever(n.id) } }) { Text("Delete forever", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { `in`.devh.mail.ui.design.DevmailTextButton({ deleting = null }) { Text("Cancel") } },
        )
    }

    if (emptyTrash) {
        `in`.devh.mail.ui.design.DevmailAlertDialog(
            onDismissRequest = { emptyTrash = false },
            title = { Text("Empty trash?") },
            text = { Text("Everything in the trash will be deleted for good. This can't be undone.") },
            confirmButton = { `in`.devh.mail.ui.design.DevmailTextButton({ emptyTrash = false; mutate("Trash emptied") { api.emptyTrash() } }) { Text("Empty trash", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { `in`.devh.mail.ui.design.DevmailTextButton({ emptyTrash = false }) { Text("Cancel") } },
        )
    }

    actions?.let { n ->
        ActionsSheet(api, n, inFolder = folderId != null, folderRole = role, onDismiss = { actions = null },
            onOpen = { actions = null; open(n) },
            onShare = { actions = null; sharing = n },
            onSend = { actions = null; fetch(n, After.SEND) },
            onSave = { actions = null; fetch(n, After.SAVE) },
            onRename = { actions = null; renaming = n },
            onMove = { actions = null; moving = n },
            onTrash = {
                actions = null
                if (preview?.id == n.id) preview = null
                scope.launch {
                    runCatching { api.trash(n.id) }.fold({
                        reload++
                        val r = snack.showSnackbar("Moved ${n.name} to the trash", actionLabel = "Undo", duration = SnackbarDuration.Short)
                        if (r == SnackbarResult.ActionPerformed) mutate(null) { api.restore(n.id) }
                    }, { say(it.message ?: "Couldn't delete") })
                }
            },
            onRestore = { actions = null; mutate("Restored ${n.name}") { api.restore(n.id) } },
            onDeleteForever = { actions = null; deleting = n },
        )
    }

    sharing?.let { n -> ShareSheet(api, n, onDismiss = { sharing = null; reload++ }, say = ::say) }

    moving?.let { n ->
        MoveSheet(api, n, onDismiss = { moving = null }) { dest ->
            moving = null
            mutate("Moved to ${dest?.name ?: "My files"}") { api.move(n.id, dest?.id) }
        }
    }
}

@Composable
private fun Breadcrumbs(tab: Tab, stack: List<Crumb>, onPick: (Int) -> Unit) {
    val scroll = rememberScrollState()
    LaunchedEffect(stack.size) { scroll.animateScrollTo(scroll.maxValue) }
    Row(Modifier.fillMaxWidth().horizontalScroll(scroll).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        `in`.devh.mail.ui.design.DevmailTextButton({ onPick(-1) }) { Text(if (tab == Tab.SHARED) "Shared" else "My files") }
        stack.forEachIndexed { i, c ->
            Icon(Icons.Rounded.ChevronRight, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            val last = i == stack.lastIndex
            `in`.devh.mail.ui.design.DevmailTextButton({ if (!last) onPick(i) }, enabled = true) {
                Text(c.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 180.dp),
                    fontWeight = if (last) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (last) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun UsageCard(u: Usage) {
    val frac = if (u.total > 0) (u.used.toFloat() / u.total).coerceIn(0f, 1f) else 0f
    `in`.devh.mail.ui.design.rememberDK()?.let { k ->
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
            `in`.devh.mail.ui.design.DText("$ df -h ~/drive", 12.5f, k.dim, family = k.family)
            `in`.devh.mail.ui.design.DText("${`in`.devh.mail.ui.design.shellMeter(frac)} ${(frac * 100).toInt()}%  ${sizeText(u.used)} / ${sizeText(u.total)}", 13f, k.fg, weight = if (frac > .9f) 800 else 400, family = k.family, maxLines = 1)
            `in`.devh.mail.ui.design.DText("# shared pool; yours: ${sizeText(u.mine)}", 12f, k.dim, family = k.family)
        }
        return
    }
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Cloud, null, tint = MaterialTheme.colorScheme.primary)
                Text("Storage", Modifier.padding(start = 8.dp).weight(1f), style = MaterialTheme.typography.titleSmall)
                Text("${sizeText(u.used)} of ${sizeText(u.total)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = if (frac > 0.9f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, drawStopIndicator = {})
            Spacer(Modifier.height(8.dp))
            Text("Shared by everyone in devh. Your files use ${sizeText(u.mine)}.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun EmptyState(text: String) {
    `in`.devh.mail.ui.design.rememberDK()?.let { k -> `in`.devh.mail.ui.design.ShellComment(k, text.lowercase()); return }
    Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Rounded.FolderOpen, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
        Spacer(Modifier.height(12.dp))
        Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Thumb(api: DriveApi, loader: ImageLoader, n: DNode, size: Int = 44) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(10.dp)
    Box(Modifier.size(size.dp).clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
        Icon(iconOf(n), null, tint = if (n.isFolder) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        if (n.isImage && n.size in 1..(25L shl 20) && n.trashed == null) {
            val key = "drive:${n.id}:${n.updated.toEpochMilli()}"
            AsyncImage(
                model = ImageRequest.Builder(context).data(api.contentUrl(n.id)).memoryCacheKey("$key:thumb").diskCacheKey(key).size(256).build(),
                contentDescription = null, imageLoader = loader, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun NodeRow(api: DriveApi, loader: ImageLoader, n: DNode, tab: Tab, searching: Boolean, onClick: () -> Unit, onMore: () -> Unit, index: Int = 0, count: Int = 1) {
    `in`.devh.mail.ui.design.rememberDK()?.let { k ->
        val meta = buildList {
            if (n.trashed != null) add("deleted ${dateText(n.trashed)}") else {
                add(if (n.isFolder) "dir" else sizeText(n.size)); add(dateText(n.updated))
                if (n.shared && n.mine) add("shared")
                if (!n.mine && (tab == Tab.SHARED || searching)) add(n.ownerEmail)
                n.expires?.let { add("! " + expiryText(it).lowercase()) }
            }
        }.joinToString("  ")
        `in`.devh.mail.ui.design.ShellLine(k, if (n.isFolder) "d" else "-", n.name + if (n.isFolder) "/" else "", meta, onClick, bold = n.isFolder, onLong = onMore) {
            `in`.devh.mail.ui.design.ShellAction(k, "⋮", onMore)
        }
        return
    }
    val shape = `in`.devh.mail.ui.design.groupShape(index, count)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 1.dp).reveal(index, n.id)
            .expressiveClick(shape, onLongClick = onMore, onClick = onClick)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Thumb(api, loader, n)
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(n.name, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
                if (n.shared && n.mine) Icon(Icons.Rounded.People, "Shared", Modifier.padding(start = 6.dp).size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val parts = buildList {
                if (n.trashed != null) {
                    add("Deleted ${dateText(n.trashed)}")
                    val left = daysLeft(n.trashed.plus(Duration.ofDays(TRASH_DAYS)))
                    add(if (left <= 1) "gone soon" else "$left days left")
                } else {
                    if (!n.isFolder) add(sizeText(n.size)) else add("Folder")
                    add(dateText(n.updated))
                    if (!n.mine && (tab == Tab.SHARED || searching)) add(n.ownerEmail)
                }
            }
            Text(parts.joinToString(" · "), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            n.expires?.let { e ->
                if (n.trashed == null) Text(expiryText(e), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
        }
        IconButton(onMore) { Icon(Icons.Rounded.MoreVert, "More for ${n.name}") }
    }
}

@Composable
private fun UploadRow(up: Upload, onCancel: () -> Unit) {
    `in`.devh.mail.ui.design.rememberDK()?.let { k ->
        `in`.devh.mail.ui.design.ShellLine(k, "↑", up.name, "${`in`.devh.mail.ui.design.shellMeter(up.progress, 12)} ${sizeText((up.size * up.progress).toLong())} / ${sizeText(up.size)}", null) {
            `in`.devh.mail.ui.design.ShellAction(k, "cancel", onCancel)
        }
        return
    }
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.CloudUpload, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(up.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(progress = { up.progress }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(2.dp))
            Text("Uploading · ${sizeText((up.size * up.progress).toLong())} of ${sizeText(up.size)}", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onCancel) { Icon(Icons.Rounded.Close, "Cancel upload") }
    }
}

@Composable
private fun SheetAction(icon: ImageVector, label: String, danger: Boolean = false, onClick: () -> Unit) {
    val k = `in`.devh.mail.ui.design.rememberDK()
    if (k != null) { `in`.devh.mail.ui.design.DesignRow(k, label.lowercase(), onClick, destructive = danger); return }
    val c = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = if (danger) c else MaterialTheme.colorScheme.onSurfaceVariant)
        Text(label, Modifier.padding(start = 20.dp), color = c, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun NameDialog(title: String, initial: String, confirm: String, selectBase: Boolean, onDismiss: () -> Unit, onDone: (String) -> Unit) {
    val end = if (selectBase && initial.lastIndexOf('.') > 0) initial.lastIndexOf('.') else initial.length
    var v by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, end))) }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val ok = v.text.trim().let { it.isNotEmpty() && it != "." && it != ".." && !it.contains('/') }
    val k = `in`.devh.mail.ui.design.rememberDK()
    if (k != null) {
        `in`.devh.mail.ui.design.DevmailAlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("# ${title.lowercase()}") },
            text = {
                Column {
                    // not ShellInput: renaming opens with the name selected and the extension left out
                    androidx.compose.foundation.text.BasicTextField(v, { v = it }, Modifier.fillMaxWidth().focusRequester(focus).border(1.dp, k.t.line).padding(12.dp), singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(color = k.fg, fontFamily = k.family, fontSize = 14.sp),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(k.fg))
                    if (v.text.contains('/')) `in`.devh.mail.ui.design.DText("! names can't contain /", 12.5f, k.fg, Modifier.padding(top = 8.dp), weight = 800, family = k.family)
                }
            },
            confirmButton = { `in`.devh.mail.ui.design.ShellAction(k, confirm.lowercase(), { onDone(v.text.trim()) }, strong = true, enabled = ok) },
            dismissButton = { `in`.devh.mail.ui.design.ShellAction(k, "cancel", onDismiss) },
        )
        return
    }
    `in`.devh.mail.ui.design.DevmailAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(v, { v = it }, Modifier.fillMaxWidth().focusRequester(focus), singleLine = true,
                isError = v.text.contains('/'), supportingText = if (v.text.contains('/')) ({ Text("Names can't contain /") }) else null)
        },
        confirmButton = { `in`.devh.mail.ui.design.DevmailTextButton({ onDone(v.text.trim()) }, enabled = ok) { Text(confirm) } },
        dismissButton = { `in`.devh.mail.ui.design.DevmailTextButton(onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ActionsSheet(
    api: DriveApi, n: DNode, inFolder: Boolean, folderRole: String, onDismiss: () -> Unit,
    onOpen: () -> Unit, onShare: () -> Unit, onSend: () -> Unit, onSave: () -> Unit, onRename: () -> Unit, onMove: () -> Unit,
    onTrash: () -> Unit, onRestore: () -> Unit, onDeleteForever: () -> Unit,
) {
    var detail by remember(n.id) { mutableStateOf<Detail?>(null) }
    if (n.trashed == null) LaunchedEffect(n.id) { runCatching { api.detail(n.id) }.onSuccess { detail = it } }
    val role = detail?.role ?: if (n.mine) "owner" else if (inFolder) folderRole else "viewer"
    val owner = role == "owner"
    val editor = owner || role == "editor"
    `in`.devh.mail.ui.design.DevmailSheet(onDismissRequest = onDismiss) {
        val k = `in`.devh.mail.ui.design.rememberDK()
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            if (k != null) {
                `in`.devh.mail.ui.design.DText("# ${n.name}", 15f, k.fg, weight = 800, family = k.family, maxLines = 2)
                val meta = listOfNotNull(
                    if (n.isFolder) null else sizeText(n.size), "modified ${fullDate(n.updated)}",
                    if (n.mine) null else "owner: ${n.ownerEmail}",
                    detail?.path?.dropLast(1)?.takeIf { it.isNotEmpty() }?.let { p -> "in " + p.joinToString(" / ") { it.name } },
                    n.expires?.let { expiryText(it).lowercase() },
                ).joinToString("\n")
                `in`.devh.mail.ui.design.DText(meta, 12.5f, k.dim, Modifier.padding(top = 4.dp, bottom = 8.dp), family = k.family, lh = 1.5f)
                Box(Modifier.fillMaxWidth().height(1.dp).background(k.t.line))
            } else {
            Row(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(iconOf(n), null, Modifier.size(32.dp), tint = if (n.isFolder) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                Column(Modifier.padding(start = 16.dp)) {
                    Text(n.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val sub = buildList {
                        if (!n.isFolder) add(sizeText(n.size))
                        add("Modified ${fullDate(n.updated)}")
                    }.joinToString(" · ")
                    Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!n.mine) Text("Owner: ${n.ownerEmail}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    detail?.path?.dropLast(1)?.takeIf { it.isNotEmpty() }?.let { p ->
                        Text("In " + p.joinToString(" / ") { it.name }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    n.expires?.let { Text(expiryText(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            }
            if (n.trashed != null) {
                SheetAction(Icons.Rounded.RestoreFromTrash, "Restore", onClick = onRestore)
                SheetAction(Icons.Rounded.DeleteForever, "Delete forever", danger = true, onClick = onDeleteForever)
                return@Column
            }
            SheetAction(if (n.isFolder) Icons.Rounded.FolderOpen else Icons.AutoMirrored.Rounded.OpenInNew, "Open", onClick = onOpen)
            if (owner) SheetAction(Icons.Rounded.PersonAdd, "Share", onClick = onShare)
            if (!n.isFolder) {
                SheetAction(Icons.AutoMirrored.Rounded.Send, "Send a copy", onClick = onSend)
                SheetAction(Icons.Rounded.Download, "Save to device", onClick = onSave)
            }
            if (editor) SheetAction(Icons.Rounded.DriveFileRenameOutline, "Rename", onClick = onRename)
            if (owner) SheetAction(Icons.Rounded.DriveFileMove, "Move", onClick = onMove)
            if (owner || (editor && inFolder)) SheetAction(Icons.Rounded.Delete, "Move to trash", danger = true, onClick = onTrash)
        }
    }
}

@Composable
private fun ShareSheet(api: DriveApi, n: DNode, onDismiss: () -> Unit, say: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var detail by remember { mutableStateOf<Detail?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var members by remember { mutableStateOf<List<Member>>(emptyList()) }
    var days by remember { mutableStateOf<Int?>(7) }
    var find by remember { mutableStateOf("") }
    LaunchedEffect(n.id) {
        runCatching { api.detail(n.id) }.fold({ detail = it }, { err = it.message })
        runCatching { api.members() }.onSuccess { members = it }
    }
    fun exec(block: suspend () -> Detail) {
        if (busy) return
        busy = true
        scope.launch { runCatching { block() }.fold({ detail = it }, { say(it.message ?: "Something went wrong") }); busy = false }
    }
    fun copy(url: String) {
        (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Link", url))
        say("Link copied")
    }
    fun send(url: String) {
        val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url).putExtra(Intent.EXTRA_SUBJECT, n.name)
        runCatching { context.startActivity(Intent.createChooser(i, "Share link")) }
    }

    `in`.devh.mail.ui.design.DevmailSheet(onDismissRequest = onDismiss, fullHeight = true) {
        val k = `in`.devh.mail.ui.design.rememberDK()
        if (k != null) {
            Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())) {
                @Composable
                fun note(text: String) = `in`.devh.mail.ui.design.DText("# $text", 12.5f, k.dim, Modifier.padding(vertical = 8.dp), family = k.family, lh = 1.4f)
                `in`.devh.mail.ui.design.DText("# share ${n.name}", 15f, k.fg, weight = 800, family = k.family, maxLines = 2)
                if (busy) note("saving…")
                val d = detail
                when {
                    err != null -> `in`.devh.mail.ui.design.DText("! $err", 13.5f, k.fg, Modifier.padding(vertical = 16.dp), weight = 800, family = k.family)
                    d == null -> note("loading…")
                    else -> {
                        note("people in your organization")
                        fun save(list: List<DShare>) = exec { api.setShares(n.id, list.map { it.sub to it.role }) }
                        if (d.shares.isEmpty()) note("only you have access")
                        d.shares.forEach { s ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    `in`.devh.mail.ui.design.DText(s.name, 13.5f, k.fg, family = k.family, maxLines = 1)
                                    if (s.name != s.email) `in`.devh.mail.ui.design.DText(s.email, 12f, k.dim, family = k.family, maxLines = 1)
                                }
                                var menu by remember { mutableStateOf(false) }
                                Box {
                                    `in`.devh.mail.ui.design.ShellAction(k, if (s.role == "editor") "can edit" else "can view", { menu = true }, strong = true)
                                    `in`.devh.mail.ui.design.DevmailMenu(menu, { menu = false }) {
                                        `in`.devh.mail.ui.design.DevmailMenuItem("Can view") { menu = false; if (s.role != "viewer") save(d.shares.map { if (it.sub == s.sub) it.copy(role = "viewer") else it }) }
                                        `in`.devh.mail.ui.design.DevmailMenuItem("Can edit") { menu = false; if (s.role != "editor") save(d.shares.map { if (it.sub == s.sub) it.copy(role = "editor") else it }) }
                                        `in`.devh.mail.ui.design.DevmailMenuItem("Remove access", destructive = true) { menu = false; save(d.shares.filter { it.sub != s.sub }) }
                                    }
                                }
                            }
                        }
                        `in`.devh.mail.ui.design.ShellInput(k, "add people by name or email", find, { find = it })
                        val q = find.trim().lowercase()
                        if (q.isNotEmpty()) {
                            val hits = members.filter { m -> d.shares.none { it.sub == m.sub } && (m.name.lowercase().contains(q) || m.email.lowercase().contains(q)) }.take(6)
                            if (hits.isEmpty()) note("no one in your organization matches")
                            hits.forEach { m -> `in`.devh.mail.ui.design.DesignRow(k, m.name, { find = ""; save(d.shares + DShare(m.sub, m.email, m.name, "viewer")) }, detail = m.email) }
                        }
                        Box(Modifier.padding(top = 16.dp).fillMaxWidth().height(1.dp).background(k.t.line))
                        note("public links: anyone with a link can view and download${if (n.isFolder) " everything in this folder" else " this file"}, no sign-in")
                        d.links.forEach { l ->
                            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).border(1.dp, k.t.line).padding(start = 12.dp, top = 10.dp, end = 4.dp)) {
                                `in`.devh.mail.ui.design.DText(l.url, 13f, k.fg, family = k.family, maxLines = 1)
                                val exp = l.expires?.let { e -> if (daysLeft(e) == 0L) "expires today" else "expires ${dateText(e)}" } ?: "never expires"
                                `in`.devh.mail.ui.design.DText("$exp · opened ${l.opened} time${if (l.opened == 1L) "" else "s"}", 12f, k.dim, Modifier.padding(top = 2.dp), family = k.family)
                                Row {
                                    `in`.devh.mail.ui.design.ShellAction(k, "copy", { copy(l.url) }, strong = true)
                                    `in`.devh.mail.ui.design.ShellAction(k, "share", { send(l.url) }, strong = true)
                                    Spacer(Modifier.weight(1f))
                                    `in`.devh.mail.ui.design.ShellAction(k, "remove", { exec { api.deleteLink(l.token) } })
                                }
                            }
                        }
                        note("new link expires after")
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1 to "1 day", 7 to "7 days", 30 to "30 days", null to "never").forEach { (v, label) ->
                                `in`.devh.mail.ui.design.DesignChip(k, label, days == v, { days = v })
                            }
                        }
                        `in`.devh.mail.ui.design.DesignButton(k, "create link", {
                            exec {
                                val before = d.links.map { it.token }.toSet()
                                api.createLink(n.id, days).also { r -> r.links.firstOrNull { it.token !in before }?.let { copy(it.url) } }
                            }
                        }, Modifier.padding(top = 8.dp), enabled = !busy)
                    }
                }
            }
            return@DevmailSheet
        }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
            Text("Share “${n.name}”", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp)) else Spacer(Modifier.height(12.dp))
            val d = detail
            when {
                err != null -> Text(err!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 16.dp))
                d == null -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                else -> {
                    // People
                    Text("People in your organization", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
                    fun save(list: List<DShare>) = exec { api.setShares(n.id, list.map { it.sub to it.role }) }
                    if (d.shares.isEmpty()) Text("Only you have access.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    d.shares.forEach { s ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AccountCircle, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(s.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (s.name != s.email) Text(s.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                            var menu by remember { mutableStateOf(false) }
                            Box {
                                `in`.devh.mail.ui.design.DevmailTextButton({ menu = true }) { Text(if (s.role == "editor") "Can edit" else "Can view"); Icon(Icons.Rounded.ArrowDropDown, null) }
                                `in`.devh.mail.ui.design.DevmailMenu(menu, { menu = false }) {
                                    `in`.devh.mail.ui.design.DevmailMenuItem("Can view") { menu = false; if (s.role != "viewer") save(d.shares.map { if (it.sub == s.sub) it.copy(role = "viewer") else it }) }
                                    `in`.devh.mail.ui.design.DevmailMenuItem("Can edit") { menu = false; if (s.role != "editor") save(d.shares.map { if (it.sub == s.sub) it.copy(role = "editor") else it }) }
                                    `in`.devh.mail.ui.design.DevmailMenuItem("Remove access", destructive = true) { menu = false; save(d.shares.filter { it.sub != s.sub }) }
                                }
                            }
                        }
                    }
                    OutlinedTextField(find, { find = it }, Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true,
                        placeholder = { Text("Add people by name or email") }, leadingIcon = { Icon(Icons.Rounded.PersonAdd, null) })
                    val q = find.trim().lowercase()
                    if (q.isNotEmpty()) {
                        val hits = members.filter { m -> d.shares.none { it.sub == m.sub } && (m.name.lowercase().contains(q) || m.email.lowercase().contains(q)) }.take(6)
                        if (hits.isEmpty()) Text("No one in your organization matches", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
                        hits.forEach { m ->
                            Row(Modifier.fillMaxWidth().clickable { find = ""; save(d.shares + DShare(m.sub, m.email, m.name, "viewer")) }.padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.AccountCircle, null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Column(Modifier.padding(start = 12.dp)) {
                                    Text(m.name, maxLines = 1)
                                    Text(m.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                }
                            }
                        }
                    }

                    HorizontalDivider(Modifier.padding(vertical = 16.dp))
                    // Links
                    Text("Public links", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text("Anyone with a link can view and download${if (n.isFolder) " everything in this folder" else " this file"}, no sign-in needed.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
                    d.links.forEach { l ->
                        Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                            Column(Modifier.padding(start = 14.dp, top = 10.dp, end = 4.dp, bottom = 4.dp)) {
                                Text(l.url, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val exp = l.expires?.let { e -> if (daysLeft(e) == 0L) "Expires today" else "Expires ${dateText(e)}" } ?: "Never expires"
                                Text("$exp · opened ${l.opened} time${if (l.opened == 1L) "" else "s"}", style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row {
                                    `in`.devh.mail.ui.design.DevmailTextButton({ copy(l.url) }) { Icon(Icons.Rounded.ContentCopy, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Copy") }
                                    `in`.devh.mail.ui.design.DevmailTextButton({ send(l.url) }) { Icon(Icons.Rounded.Share, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Share") }
                                    Spacer(Modifier.weight(1f))
                                    `in`.devh.mail.ui.design.DevmailTextButton({ exec { api.deleteLink(l.token) } }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                                }
                            }
                        }
                    }
                    Text("New link expires after", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1 to "1 day", 7 to "7 days", 30 to "30 days", null to "Never").forEach { (v, label) ->
                            FilterChip(days == v, { days = v }, label = { Text(label) })
                        }
                    }
                    Button({
                        exec {
                            val before = d.links.map { it.token }.toSet()
                            api.createLink(n.id, days).also { r ->
                                r.links.firstOrNull { it.token !in before }?.let { copy(it.url) }
                            }
                        }
                    }, Modifier.padding(top = 8.dp), enabled = !busy) {
                        Icon(Icons.Rounded.Link, null); Spacer(Modifier.width(8.dp)); Text("Create link")
                    }
                }
            }
        }
    }
}

@Composable
private fun MoveSheet(api: DriveApi, n: DNode, onDismiss: () -> Unit, onMove: (Crumb?) -> Unit) {
    val path = remember { mutableStateListOf<Crumb>() }
    var folders by remember { mutableStateOf<List<DNode>?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    val here = path.lastOrNull()
    LaunchedEffect(here?.id) {
        folders = null; err = null
        runCatching { api.list(here?.id, "mine") }.fold({ l -> folders = l.items.filter { it.isFolder && it.id != n.id && it.mine } }, { err = it.message })
    }
    `in`.devh.mail.ui.design.DevmailSheet(onDismissRequest = onDismiss, fullHeight = true) {
        val k = `in`.devh.mail.ui.design.rememberDK()
        if (k != null) {
            Column(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (here != null) `in`.devh.mail.ui.design.ShellBack(k.fg, k.t.line) { path.removeAt(path.lastIndex) }
                    Column(Modifier.weight(1f)) {
                        `in`.devh.mail.ui.design.DText("# move ${n.name}", 15f, k.fg, weight = 800, family = k.family, maxLines = 1)
                        `in`.devh.mail.ui.design.DText("~/" + path.joinToString("/") { it.name }, 12.5f, k.dim, family = k.family, maxLines = 1)
                    }
                }
                Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(1.dp).background(k.t.line))
                Box(Modifier.fillMaxWidth().heightIn(min = 160.dp, max = 420.dp)) {
                    val f = folders
                    when {
                        err != null -> `in`.devh.mail.ui.design.DText("! $err", 13.5f, k.fg, Modifier.padding(vertical = 16.dp), weight = 800, family = k.family)
                        f == null -> `in`.devh.mail.ui.design.DText("loading…", 12.5f, k.dim, Modifier.align(Alignment.Center), family = k.family)
                        f.isEmpty() -> `in`.devh.mail.ui.design.DText("# no folders here", 12.5f, k.dim, Modifier.align(Alignment.Center), family = k.family)
                        else -> LazyColumn {
                            items(f, key = { it.id }) { c -> `in`.devh.mail.ui.design.DesignRow(k, c.name, { path.add(Crumb(c.id, c.name)) }, lead = "/") }
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(k.t.line))
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    `in`.devh.mail.ui.design.DesignButton(k, "cancel", onDismiss, primary = false)
                    `in`.devh.mail.ui.design.DesignButton(k, "move here", { onMove(here) }, enabled = here?.id != n.parent)
                }
            }
            return@DevmailSheet
        }
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (here != null) IconButton({ path.removeAt(path.lastIndex) }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Up") }
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("Move “${n.name}”", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (here == null) "My files" else "My files / " + path.joinToString(" / ") { it.name }, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            HorizontalDivider(Modifier.padding(top = 8.dp))
            Box(Modifier.fillMaxWidth().heightIn(min = 160.dp, max = 420.dp)) {
                val f = folders
                when {
                    err != null -> Text(err!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(24.dp))
                    f == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    f.isEmpty() -> Text("No folders here", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.Center))
                    else -> LazyColumn {
                        items(f, key = { it.id }) { c ->
                            Row(Modifier.fillMaxWidth().clickable { path.add(Crumb(c.id, c.name)) }.padding(horizontal = 24.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Folder, null, tint = MaterialTheme.colorScheme.primary)
                                Text(c.name, Modifier.weight(1f).padding(start = 16.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            HorizontalDivider()
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.End) {
                `in`.devh.mail.ui.design.DevmailTextButton(onDismiss) { Text("Cancel") }
                Spacer(Modifier.width(8.dp))
                Button({ onMove(here) }, enabled = here?.id != n.parent) { Text("Move here") }
            }
        }
    }
}

@Composable
private fun ImagePreview(api: DriveApi, loader: ImageLoader, n: DNode, onClose: () -> Unit, onOpenWith: () -> Unit, onSend: () -> Unit, onMore: () -> Unit) {
    val context = LocalContext.current
    BackHandler(onBack = onClose)
    var scale by remember(n.id) { mutableFloatStateOf(1f) }
    var offset by remember(n.id) { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    var state by remember(n.id) { mutableStateOf("loading") }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        val key = "drive:${n.id}:${n.updated.toEpochMilli()}"
        AsyncImage(
            model = ImageRequest.Builder(context).data(api.contentUrl(n.id)).memoryCacheKey(key).diskCacheKey(key).build(),
            contentDescription = n.name, imageLoader = loader, contentScale = ContentScale.Fit,
            onSuccess = { state = "ok" }, onError = { state = "error" },
            modifier = Modifier.fillMaxSize()
                .pointerInput(n.id) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 6f)
                        offset = if (scale == 1f) androidx.compose.ui.geometry.Offset.Zero else offset + pan
                    }
                }
                .graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y),
        )
        when (state) {
            "loading" -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
            "error" -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Couldn't show this image", color = Color.White)
                `in`.devh.mail.ui.design.DevmailTextButton(onOpenWith) { Text("Open with another app") }
            }
        }
        Row(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.5f)).statusBarsPadding().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Close", tint = Color.White) }
            Column(Modifier.weight(1f)) {
                Text(n.name, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                Text(sizeText(n.size) + " · " + dateText(n.updated), color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onSend) { Icon(Icons.Rounded.Share, "Send a copy", tint = Color.White) }
            IconButton(onOpenWith) { Icon(Icons.AutoMirrored.Rounded.OpenInNew, "Open with", tint = Color.White) }
            IconButton(onMore) { Icon(Icons.Rounded.MoreVert, "More", tint = Color.White) }
        }
    }
}

private fun Modifier.bBottomShell(k: `in`.devh.mail.ui.design.DK): Modifier = this.bBottom(1.dp, k.t.line).padding(bottom = 4.dp)
