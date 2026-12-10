@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package `in`.devh.mail.feature.forms

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import `in`.devh.mail.ui.design.expressiveClick
import `in`.devh.mail.ui.design.reveal
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.devh.mail.feature.calls.DevhSession
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * devh Forms in the app, for owners on the go: the forms list (search, open/closed, folders),
 * a form's responses and per-question summary, opening/closing a form, sharing its link and
 * exporting responses as CSV. Building and editing questions stays on the web ("Edit on web").
 * [initialFormId] opens straight into one form (e.g. from a `forms.response` push, data "form").
 */
@Composable
fun FormsHost(session: DevhSession, onBack: () -> Unit, initialFormId: String? = null) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { FormsContent(session, onBack, initialFormId) }
}


private fun relative(t: Instant?): String =
    t?.let { DateUtils.getRelativeTimeSpanString(it.toEpochMilli(), System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString() } ?: ""

private fun fullTime(t: Instant?): String =
    t?.let { DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(Locale.getDefault()).format(it.atZone(ZoneId.systemDefault())) } ?: ""

private fun openUrl(context: Context, url: String) {
    // Forms opens the web app on purpose (to edit, or to fill): the browser, not back into this app.
    runCatching { check(`in`.devh.mail.ui.design.DevhLinks.openInBrowser(context, url)) }
        .onFailure { Toast.makeText(context, "No app can open this link", Toast.LENGTH_SHORT).show() }
}

private fun copyText(context: Context, label: String, text: String) {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(label, text))
    // Android 13+ shows its own confirmation.
    if (android.os.Build.VERSION.SDK_INT < 33) Toast.makeText(context, "Link copied", Toast.LENGTH_SHORT).show()
}

private fun shareText(context: Context, subject: String, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, subject).putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, "Share form link").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/** Shares through the app's FileProvider (`${applicationId}.fileprovider`, cache-path "attachments/"). */
private fun shareFile(context: Context, file: File, mime: String, subject: String) {
    val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val send = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_SUBJECT, subject)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(file.name, uri)
    context.startActivity(Intent.createChooser(send, "Share responses").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

private enum class StatusFilter(val label: String) { ALL("All"), OPEN("Open"), CLOSED("Closed"), DRAFT("Drafts") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FormsContent(session: DevhSession, onBack: () -> Unit, initialFormId: String?) {
    val api = remember(session) { FormsApi(session) }
    val context = LocalContext.current
    var openId by rememberSaveable { mutableStateOf(initialFormId) }
    var forms by remember { mutableStateOf<List<FormSummary>?>(null) }
    var folders by remember { mutableStateOf<List<Folder>>(emptyList()) }
    var err by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var refreshing by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(StatusFilter.ALL) }
    var folder by rememberSaveable { mutableStateOf<String?>(null) }
    var searching by rememberSaveable { mutableStateOf(false) }
    // Newest response per form, fetched lazily as rows show.
    val lastResponse = remember { mutableStateMapOf<String, Instant?>() }

    LaunchedEffect(reload) {
        err = null
        if (forms == null) {
            api.session.cached { api.forms() }?.let { forms = it }
            api.session.cached { api.folders() }?.let { folders = it }
        }
        runCatching { api.forms() }.fold({ forms = it; lastResponse.clear() }, { err = it.message ?: "Couldn't load your forms" })
        runCatching { api.folders() }.onSuccess { folders = it }
        refreshing = false
    }

    openId?.let { id ->
        `in`.devh.mail.ui.design.PredictiveBackPage(onBack = { openId = null; reload++ }) {
            FormScreen(api, id, onBack = { openId = null; reload++ })
        }
        return
    }

    val sk = `in`.devh.mail.ui.design.rememberDK()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (sk != null) {
                Column(Modifier.fillMaxWidth()) {
                    `in`.devh.mail.ui.design.ShellHeader(sk, "~/forms", onBack) {
                        `in`.devh.mail.ui.design.ShellAction(sk, "/", { searching = !searching; if (!searching) query = "" }, strong = searching)
                        `in`.devh.mail.ui.design.ShellAction(sk, "web", { openUrl(context, "$FORMS_BASE/forms") })
                    }
                    if (searching) Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        `in`.devh.mail.ui.design.DText("/ ", 15f, sk.fg, weight = 800, family = sk.family)
                        `in`.devh.mail.ui.design.DField(query, { query = it }, "search forms", sk.fg, sk.dim, sk.family, 15f, modifier = Modifier.weight(1f))
                    }
                }
                return@Scaffold
            }
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                if (searching) {
                    OutlinedTextField(query, { query = it }, Modifier.weight(1f), placeholder = { Text("Search forms") }, singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        trailingIcon = { IconButton({ query = ""; searching = false }) { Icon(Icons.Rounded.Close, "Close search") } })
                } else {
                    Text("Forms", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 4.dp))
                    IconButton({ searching = true }) { Icon(Icons.Rounded.Search, "Search") }
                    IconButton({ openUrl(context, "$FORMS_BASE/forms") }) { Icon(Icons.AutoMirrored.Rounded.OpenInNew, "Open devh Forms on the web") }
                }
            }
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            `in`.devh.mail.ui.design.DevhFilterTabs(StatusFilter.entries.map { it.label }, StatusFilter.entries.indexOf(filter), { filter = StatusFilter.entries[it] })
            if (folders.isNotEmpty()) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = if (sk != null) 20.dp else 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                folders.forEach { fo ->
                    if (sk != null) `in`.devh.mail.ui.design.DesignChip(sk, fo.name.lowercase() + "/", folder == fo.id, { folder = if (folder == fo.id) null else fo.id })
                    else FilterChip(folder == fo.id, { folder = if (folder == fo.id) null else fo.id }, label = { Text(fo.name) },
                        leadingIcon = { Icon(Icons.Rounded.Folder, null, Modifier.size(16.dp)) })
                }
            }
            val q = query.trim().lowercase()
            val shown = forms?.filter { f ->
                (q.isEmpty() || f.title.lowercase().contains(q) || f.slug.lowercase().contains(q)) &&
                    (folder == null || f.folderId == folder) &&
                    when (filter) {
                        StatusFilter.ALL -> true
                        StatusFilter.OPEN -> f.isOpen
                        StatusFilter.CLOSED -> f.status == "closed"
                        StatusFilter.DRAFT -> f.isDraft
                    }
            }
            val ptr = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
            PullToRefreshBox(refreshing, { refreshing = true; reload++ }, Modifier.fillMaxSize(), state = ptr, indicator = {
                `in`.devh.mail.ui.design.DevhRefreshIndicator(ptr, refreshing, Modifier.align(Alignment.TopCenter))
            }) {
                when {
                    err != null && forms == null -> Message(err!!, error = true) { reload++ }
                    shown == null -> `in`.devh.mail.ui.design.DevhLoading(Modifier.fillMaxSize())
                    forms!!.isEmpty() && sk != null -> `in`.devh.mail.ui.design.ShellComment(sk, "no forms yet. create them on the web; responses show up here")
                    forms!!.isEmpty() -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.Assignment, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("No forms yet", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
                        Text("Create forms on the web; their responses show up here.", textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                        `in`.devh.mail.ui.design.DevmailTextButton({ openUrl(context, "$FORMS_BASE/forms") }) { Text("Open devh Forms") }
                    }
                    shown.isEmpty() -> Message("No forms match")
                    else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = if (sk != null) PaddingValues(top = 6.dp, bottom = 32.dp) else PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 32.dp)) {
                        itemsIndexed(shown, key = { _, it -> it.id }) { i, f ->
                            if (f.submissions > 0 && !lastResponse.containsKey(f.id)) LaunchedEffect(f.id) {
                                runCatching { api.submissions(f.id, limit = 1).items.firstOrNull()?.created }.onSuccess { lastResponse[f.id] = it }
                            }
                            FormRow(f, lastResponse[f.id], folders.firstOrNull { it.id == f.folderId }?.name, index = i, count = shown.size) { openId = f.id }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Message(text: String, error: Boolean = false, onRetry: (() -> Unit)? = null) {
    `in`.devh.mail.ui.design.rememberDK()?.let { k ->
        if (error) `in`.devh.mail.ui.design.ShellError(k, text, onRetry) else `in`.devh.mail.ui.design.ShellComment(k, text.lowercase())
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text, textAlign = TextAlign.Center, color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
        onRetry?.let { `in`.devh.mail.ui.design.DevmailTextButton(it) { Text("Try again") } }
    }
}

@Composable
private fun StatusPill(status: String) {
    `in`.devh.mail.ui.design.rememberDK()?.let { k ->
        `in`.devh.mail.ui.design.DText(when (status) { "published" -> "[open]"; "closed" -> "[closed]"; else -> "[draft]" }, 12f, if (status == "published") k.fg else k.dim, weight = 800, family = k.family)
        return
    }
    val (label, color) = when (status) {
        "published" -> "Open" to `in`.devh.mail.ui.theme.DevmailTheme.extendedColors.positive
        "closed" -> "Closed" to MaterialTheme.colorScheme.error
        else -> "Draft" to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = color,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = .12f)).padding(horizontal = 8.dp, vertical = 2.dp))
}

@Composable
private fun FormRow(f: FormSummary, last: Instant?, folderName: String?, index: Int = 0, count: Int = 1, onClick: () -> Unit) {
    `in`.devh.mail.ui.design.rememberDK()?.let { k ->
        val meta = listOfNotNull("${f.submissions} resp", last?.let { "last ${relative(it)}" }, folderName?.let { it.lowercase() + "/" }, f.role?.takeIf { it != "owner" }?.let { "shared" }).joinToString("  ")
        `in`.devh.mail.ui.design.ShellLine(k, when { f.isOpen -> "+"; f.isDraft -> "~"; else -> "x" }, f.title, meta, onClick, bold = f.isOpen) { StatusPill(f.status) }
        return
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 1.dp).reveal(index, f.id)
            .expressiveClick(`in`.devh.mail.ui.design.groupShape(index, count), onClick = onClick)
            .background(MaterialTheme.colorScheme.surfaceContainer).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(f.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(8.dp))
                StatusPill(f.status)
            }
            val n = "${f.submissions} response${if (f.submissions == 1L) "" else "s"}"
            val sub = listOfNotNull(
                n,
                last?.let { "last ${relative(it)}" } ?: f.updated?.takeIf { f.submissions == 0L }?.let { "edited ${relative(it)}" },
                folderName,
                f.role?.takeIf { it != "owner" }?.let { "shared with you" },
            ).joinToString(" · ")
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ── one form ────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FormScreen(api: FormsApi, id: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }
    var form by remember { mutableStateOf<FormDetail?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var reload by remember { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    var toggling by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    var confirmToggle by remember { mutableStateOf(false) }

    LaunchedEffect(id, reload) {
        err = null
        runCatching { api.form(id) }.fold({ form = it }, { err = it.message ?: "Couldn't load the form" })
    }

    fun setOpen(open: Boolean) {
        toggling = true
        scope.launch {
            runCatching { api.setOpen(id, open) }.fold(
                { form = it; snack.showSnackbar(if (open) "Taking responses again" else "Closed: no new responses") },
                { snack.showSnackbar(it.message ?: "Couldn't change the form") })
            toggling = false
        }
    }

    fun export() {
        val f = form ?: return
        exporting = true
        scope.launch {
            runCatching { api.exportCsv(id, File(context.cacheDir, "attachments/forms")) }.fold(
                { shareFile(context, it, "text/csv", f.summary.title + " responses") },
                { snack.showSnackbar(it.message ?: "Couldn't export") })
            exporting = false
        }
    }

    val s = form?.summary
    val sk = `in`.devh.mail.ui.design.rememberDK()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snack) { `in`.devh.mail.ui.design.DevmailSnackbar(it) } },
        topBar = {
            if (sk != null) {
                Column(Modifier.fillMaxWidth()) {
                    `in`.devh.mail.ui.design.ShellHeader(sk, "~/forms/" + (s?.slug ?: "…").lowercase(), onBack) {
                        if (s != null) {
                            `in`.devh.mail.ui.design.ShellAction(sk, "share", { shareText(context, s.title, s.link) })
                            Box {
                                `in`.devh.mail.ui.design.ShellAction(sk, "⋮", { menu = true })
                                `in`.devh.mail.ui.design.DevmailMenu(menu, { menu = false }) {
                                    `in`.devh.mail.ui.design.DevmailMenuItem("Copy link") { menu = false; copyText(context, s.title, s.link) }
                                    `in`.devh.mail.ui.design.DevmailMenuItem("Open form") { menu = false; openUrl(context, s.link) }
                                    if (!exporting && s.submissions > 0) `in`.devh.mail.ui.design.DevmailMenuItem("Export CSV") { menu = false; export() }
                                    `in`.devh.mail.ui.design.DevmailMenuItem("Edit on web") { menu = false; openUrl(context, "$FORMS_BASE/forms/$id/edit") }
                                    `in`.devh.mail.ui.design.DevmailMenuItem("Refresh") { menu = false; reload++ }
                                }
                            }
                        }
                    }
                    if (s != null) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                `in`.devh.mail.ui.design.DText(s.title, 15f, sk.fg, weight = 800, family = sk.family, maxLines = 1)
                                `in`.devh.mail.ui.design.DText("${s.submissions} responses  " + s.link.removePrefix("https://"), 12.5f, sk.dim, family = sk.family, maxLines = 1)
                            }
                            when {
                                s.isDraft -> `in`.devh.mail.ui.design.ShellAction(sk, "publish on web", { openUrl(context, "$FORMS_BASE/forms/$id/edit") }, strong = true)
                                else -> `in`.devh.mail.ui.design.ShellAction(sk, if (s.isOpen) "x accepting" else "  closed", { confirmToggle = true }, strong = s.isOpen, enabled = s.canChange && !toggling)
                            }
                        }
                        `in`.devh.mail.ui.design.DevhTabs(listOf("responses", "summary"), tab, { tab = it })
                    }
                }
                return@Scaffold
            }
            Column(Modifier.statusBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                    Text(s?.title ?: "", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 4.dp))
                    if (s != null) {
                        IconButton({ shareText(context, s.title, s.link) }) { Icon(Icons.Rounded.Share, "Share link") }
                        Box {
                            IconButton({ menu = true }) { Icon(Icons.Rounded.MoreVert, "More") }
                            DropdownMenu(menu, { menu = false }) {
                                DropdownMenuItem(text = { Text("Copy link") }, leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) },
                                    onClick = { menu = false; copyText(context, s.title, s.link) })
                                DropdownMenuItem(text = { Text("Open form") }, leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null) },
                                    onClick = { menu = false; openUrl(context, s.link) })
                                DropdownMenuItem(text = { Text(if (exporting) "Exporting…" else "Export CSV") }, leadingIcon = { Icon(Icons.Rounded.Download, null) },
                                    enabled = !exporting && s.submissions > 0, onClick = { menu = false; export() })
                                DropdownMenuItem(text = { Text("Edit on web") }, leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                                    onClick = { menu = false; openUrl(context, "$FORMS_BASE/forms/$id/edit") })
                                DropdownMenuItem(text = { Text("Refresh") }, leadingIcon = { Icon(Icons.Rounded.Refresh, null) },
                                    onClick = { menu = false; reload++ })
                            }
                        }
                    }
                }
                if (s != null) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(s.status)
                                Text("  ${s.submissions} response${if (s.submissions == 1L) "" else "s"}", style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(s.link.removePrefix("https://"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp).clickable { copyText(context, s.title, s.link) })
                        }
                        when {
                            s.isDraft -> `in`.devh.mail.ui.design.DevmailTextButton({ openUrl(context, "$FORMS_BASE/forms/$id/edit") }) { Text("Publish on web") }
                            else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Switch(s.isOpen, { confirmToggle = true }, enabled = s.canChange && !toggling)
                                Text("Accepting", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    `in`.devh.mail.ui.design.DevhTabs(listOf("Responses", "Summary"), tab, { tab = it }, Modifier.padding(top = 8.dp))
                }
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            val f = form
            when {
                f == null && err != null -> Message(err!!, error = true) { reload++ }
                f == null -> `in`.devh.mail.ui.design.DevhLoading(Modifier.fillMaxSize())
                tab == 0 -> Responses(api, f, reload)
                else -> Summary(api, f, reload)
            }
        }
    }

    if (confirmToggle && s != null) {
        val open = !s.isOpen
        `in`.devh.mail.ui.design.DevmailAlertDialog(
            onDismissRequest = { confirmToggle = false },
            title = { Text(if (open) "Open the form?" else "Close the form?") },
            text = { Text(if (open) "People with the link can send responses again." else "People with the link will see that the form is closed. You keep all responses.") },
            confirmButton = { `in`.devh.mail.ui.design.DevmailTextButton({ confirmToggle = false; setOpen(open) }) { Text(if (open) "Open" else "Close") } },
            dismissButton = { `in`.devh.mail.ui.design.DevmailTextButton({ confirmToggle = false }) { Text("Cancel") } },
        )
    }
}

// ── responses ───────────────────────────────────────────────────────────────

/** A response's answer as text, and any uploaded files. */
private fun answerOf(field: Field?, v: Any?): Pair<String, List<FileRef>> {
    if (v == null || v == JSONObject.NULL) return "" to emptyList()
    val type = field?.type
    fun label(id: String) = field?.options?.firstOrNull { it.id == id }?.label ?: id
    return when {
        type == "file" && v is JSONArray -> "" to (0 until v.length()).mapNotNull { v.optJSONObject(it) }
            .map { FileRef(it.optString("id"), it.optString("name", "file"), it.optLong("size"), it.optString("type")) }
        v is Boolean -> (if (v) "Yes" else "No") to emptyList()
        type == "rating" && v is Number -> "${v} / ${(field.max ?: 5).coerceIn(3, 10)}" to emptyList()
        v is JSONObject && v.has("start") -> bookingText(v) to emptyList()
        v is JSONObject && v.has("email") -> (v.optString("email") + (v.optString("via").takeIf { it.isNotBlank() && it != "email" }?.let { " (via $it)" } ?: "")) to emptyList()
        v is JSONObject && v.has("other") -> "Other: ${v.optString("other")}" to emptyList()
        v is JSONArray -> (0 until v.length()).map { i ->
            when (val x = v.opt(i)) {
                is String -> label(x)
                is JSONObject -> x.optString("other").takeIf { it.isNotBlank() }?.let { "Other: $it" } ?: x.toString()
                else -> x.toString()
            }
        }.joinToString(", ") to emptyList()
        v is String && type == "choice" -> label(v) to emptyList()
        v is String && type == "datetime" -> v.replace('T', ' ') to emptyList()
        else -> v.toString() to emptyList()
    }
}

private fun bookingText(v: JSONObject): String {
    val start = runCatching { OffsetDateTime.parse(v.optString("start")).toInstant() }.getOrNull() ?: return v.optString("start")
    val end = runCatching { OffsetDateTime.parse(v.optString("end")).toInstant() }.getOrNull()
    val z = ZoneId.systemDefault()
    return fullTime(start) + (end?.let { " – " + DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(Locale.getDefault()).format(it.atZone(z)) } ?: "")
}

/** Who sent it, or the first short answer, for the list. */
private fun previewOf(f: FormDetail, r: Submission): Pair<String, String> {
    val texts = f.fields.mapNotNull { fl ->
        r.answers.opt(fl.id)?.let { answerOf(fl, it).first }?.takeIf { it.isNotBlank() }?.let { fl to it }
    }
    val title = r.submitter ?: texts.firstOrNull()?.second ?: "Response"
    val rest = texts.filter { it.second != title }.take(2).joinToString(" · ") { it.second }
    return title to rest
}

@Composable
private fun Responses(api: FormsApi, f: FormDetail, reload: Int) {
    val items = remember(f.summary.id) { mutableStateListOf<Submission>() }
    var next by remember(f.summary.id) { mutableStateOf<String?>(null) }
    var loaded by remember(f.summary.id) { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    var open by remember { mutableStateOf<Submission?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(f.summary.id, reload, retry) {
        err = null
        runCatching { api.submissions(f.summary.id) }.fold(
            { items.clear(); items.addAll(it.items); next = it.next; loaded = true },
            { err = it.message ?: "Couldn't load responses" })
    }
    fun more() {
        val n = next ?: return
        if (loadingMore) return
        loadingMore = true
        scope.launch {
            runCatching { api.submissions(f.summary.id, before = n) }.fold({ items.addAll(it.items); next = it.next }, { err = it.message })
            loadingMore = false
        }
    }

    when {
        !loaded && err != null -> Message(err!!, error = true) { retry++ }
        !loaded -> `in`.devh.mail.ui.design.DevhLoading(Modifier.fillMaxSize())
        items.isEmpty() -> Message(if (f.summary.isOpen) "No responses yet. Share the link to collect some." else "No responses yet")
        else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp)) {
            items(items, key = { it.id }) { r ->
                val (title, rest) = previewOf(f, r)
                val rk = `in`.devh.mail.ui.design.rememberDK()
                if (rk != null) { `in`.devh.mail.ui.design.ShellLine(rk, ">", title, listOf(relative(r.created), if (r.edited) "edited" else "", rest).filter { it.isNotBlank() }.joinToString("  "), { open = r }); return@items }
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer).clickable { open = r }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (rest.isNotBlank()) Text(rest, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(start = 8.dp)) {
                        Text(relative(r.created), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (r.edited) Text("edited", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                if (next != null) {
                    LaunchedEffect(next, items.size) { more() }
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        if (loadingMore) CircularProgressIndicator(Modifier.size(24.dp)) else `in`.devh.mail.ui.design.DevmailTextButton(::more) { Text("Load more") }
                    }
                }
                err?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(8.dp)) }
            }
        }
    }

    open?.let { r -> ResponseSheet(api, f, r) { open = null } }
}

@Composable
private fun ResponseSheet(api: FormsApi, f: FormDetail, r: Submission, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var err by remember { mutableStateOf<String?>(null) }
    `in`.devh.mail.ui.design.DevmailSheet(onDismissRequest = onDismiss, fullHeight = true) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text(r.submitter ?: "Response", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(fullTime(r.created) + if (r.edited) " · edited" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // Questions of the form, then anything answered on an older version.
            val known = f.fields.map { it.id }.toSet()
            val extra = r.answers.keys().asSequence().filter { it !in known }.map { Field(it, "", it, emptyList(), null) }.toList()
            (f.fields + extra).forEach { fl ->
                val (text, files) = answerOf(fl, r.answers.opt(fl.id))
                Text(fl.label.ifBlank { "Untitled question" }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 16.dp))
                when {
                    files.isNotEmpty() -> files.forEach { file ->
                        Row(Modifier.fillMaxWidth().padding(top = 4.dp).clip(RoundedCornerShape(10.dp)).clickable {
                            err = null
                            scope.launch { runCatching { api.fileUrl(r.id, file.id) }.fold({ openUrl(context, it) }, { err = it.message }) }
                        }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AttachFile, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                            Text(file.name, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f).padding(start = 8.dp),
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(android.text.format.Formatter.formatShortFileSize(context, file.size), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    text.isBlank() -> Text("No answer", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .6f))
                    else -> androidx.compose.foundation.text.selection.SelectionContainer {
                        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
            err?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 12.dp)) }
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

// ── summary ─────────────────────────────────────────────────────────────────

@Composable
private fun Summary(api: FormsApi, f: FormDetail, reload: Int) {
    var data by remember(f.summary.id) { mutableStateOf<Insights?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(f.summary.id, reload, retry) {
        err = null
        runCatching { api.insights(f.summary.id) }.fold({ data = it }, { err = it.message ?: "Couldn't load the summary" })
    }
    val d = data
    when {
        d == null && err != null -> Message(err!!, error = true) { retry++ }
        d == null -> `in`.devh.mail.ui.design.DevhLoading(Modifier.fillMaxSize())
        else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp)) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Stat("Responses", d.all, Modifier.weight(1f))
                    Stat("Last ${d.days} days", d.responses, Modifier.weight(1f))
                    Stat("Views", d.views, Modifier.weight(1f))
                }
                if (d.views > 0) Text("${(d.responses * 100 / d.views.coerceAtLeast(1))}% of views turned into responses",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp, start = 4.dp))
                if (d.sampled < d.all) Text("Based on the latest ${d.sampled} responses", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp, start = 4.dp))
            }
            if (d.fields.isEmpty()) item { Message("No questions to summarize") }
            items(d.fields, key = { it.id }) { q -> QuestionCard(q) }
        }
    }
}

@Composable
private fun Stat(label: String, value: Long, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainer).padding(12.dp)) {
        Text(value.toString(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun num(x: Double) = if (x % 1.0 == 0.0) x.toLong().toString() else String.format(Locale.getDefault(), "%.1f", x)

@Composable
private fun QuestionCard(q: FieldInsight) {
    Column(Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainer).padding(14.dp)) {
        Text(q.label.ifBlank { "Untitled question" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        val extra = when {
            q.type == "rating" && q.average != null -> " · average ${num(q.average)} / ${num(q.max ?: 5.0)}"
            q.type == "number" && q.average != null -> " · average ${num(q.average)}, ${num(q.min ?: 0.0)} to ${num(q.max ?: 0.0)}"
            else -> ""
        }
        Text("${q.answered} answered$extra", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (q.bars.isNotEmpty()) {
            val top = q.bars.maxOf { it.count }.coerceAtLeast(1)
            // Share of the people who answered (a multiple-choice answer can count in several bars).
            val total = (if (q.answered > 0) q.answered else q.bars.sumOf { it.count }).coerceAtLeast(1)
            q.bars.forEach { b ->
                Column(Modifier.padding(top = 8.dp)) {
                    Row {
                        Text(b.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${b.count} · ${b.count * 100 / total}%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Box(Modifier.padding(top = 3.dp).fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                        Box(Modifier.fillMaxWidth(b.count.toFloat() / top).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.primary))
                    }
                }
            }
        }
        if (q.samples.isNotEmpty()) {
            Text("Latest answers", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            q.samples.forEach { s ->
                Text("“$s”", style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}
