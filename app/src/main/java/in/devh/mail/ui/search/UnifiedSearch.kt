package `in`.devh.mail.ui.search

import `in`.devh.mail.core.model.Brand

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.devh.mail.feature.calls.DevhSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

/** One result: [app] is mail, chat, drive, docs, calendar or calls; [raw] is the app's own JSON for it. */
data class UnifiedHit(
    val app: String, val id: String, val title: String, val subtitle: String, val snippet: String,
    val date: Instant?, val url: String, val raw: JSONObject,
)

data class UnifiedSection(val app: String, val items: List<UnifiedHit>)
data class UnifiedResult(val sections: List<UnifiedSection>, val failed: List<String>)

/** search.devh.in: one query across every devh app, with the account's devh token. */
object UnifiedSearchApi {
    private const val BASE = "https://search.${Brand.DOMAIN}/api/search"
    private val http = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS).build()

    suspend fun search(session: DevhSession, q: String): UnifiedResult = withContext(Dispatchers.IO) {
        val url = "$BASE?q=" + URLEncoder.encode(q, "UTF-8")
        fun call(token: String) = http.newCall(
            Request.Builder().url(url).header("Authorization", "Bearer $token")
                .apply { session.activeOrg?.let { header("X-Devh-Org", it) } }.build()
        ).execute()
        var token = session.accessToken()
        var r = call(token)
        if (r.code == 401) {
            r.close()
            token = session.refreshAfterUnauthorized(token)
            r = call(token)
        }
        r.use {
            if (!it.isSuccessful) throw java.io.IOException("Search failed (${it.code})")
            parse(JSONObject(it.body?.string().orEmpty()))
        }
    }

    private fun parse(o: JSONObject): UnifiedResult {
        val sections = o.optJSONArray("sections").objects().map { s ->
            val app = s.optString("app")
            UnifiedSection(app, s.optJSONArray("items").objects().map { h ->
                UnifiedHit(
                    app = app, id = h.optString("id"), title = h.str("title"), subtitle = h.str("subtitle"),
                    snippet = h.str("snippet"), date = time(h.str("date")), url = h.str("url"),
                    raw = h.optJSONObject("raw") ?: JSONObject(),
                )
            })
        }
        val failed = o.optJSONArray("failed")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
        return UnifiedResult(sections, failed)
    }

    private fun JSONArray?.objects() = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
    private fun JSONObject.str(k: String) = if (isNull(k)) "" else optString(k).takeIf { it != "null" }.orEmpty()
    private fun time(s: String): Instant? = s.takeIf { it.isNotBlank() }?.let {
        runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() ?: runCatching { Instant.parse(it) }.getOrNull()
    }
}

private val APP_ORDER = listOf("mail", "chat", "drive", "docs", "calendar", "calls")

private fun appLabel(app: String) = when (app) {
    "mail" -> "Mail"; "chat" -> "Chat"; "drive" -> "Drive"; "docs" -> "Docs"; "calendar" -> "Calendar"; "calls" -> "Meet"
    else -> app.replaceFirstChar { it.uppercase() }
}

private fun appIcon(app: String): ImageVector = when (app) {
    "mail" -> Icons.Rounded.Mail
    "chat" -> Icons.AutoMirrored.Rounded.Chat
    "drive" -> Icons.Rounded.Folder
    "docs" -> Icons.Rounded.Description
    "calendar" -> Icons.Rounded.CalendarMonth
    else -> Icons.Rounded.Videocam
}

private val dayFmt = DateTimeFormatter.ofPattern("d MMM")
private val yearFmt = DateTimeFormatter.ofPattern("d MMM yyyy")
private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

private fun shortDate(i: Instant?): String {
    if (i == null) return ""
    val z = i.atZone(ZoneId.systemDefault())
    val now = java.time.ZonedDateTime.now()
    return when {
        z.toLocalDate() == now.toLocalDate() -> z.format(timeFmt)
        z.year == now.year -> z.format(dayFmt)
        else -> z.format(yearFmt)
    }
}

/**
 * Search everything: Mail, Chat, Drive, Docs, Calendar and Meet at once, in sections.
 * [onOpen] takes a result to its app.
 */
@Composable
fun UnifiedSearchScreen(
    session: DevhSession,
    initialQuery: String,
    onBack: () -> Unit,
    onOpen: (UnifiedHit) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf(initialQuery) }
    var result by remember { mutableStateOf<UnifiedResult?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var attempt by remember { mutableStateOf(0) }
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    BackHandler(onBack = onBack)
    LaunchedEffect(Unit) { if (initialQuery.isBlank()) runCatching { focus.requestFocus() } }

    LaunchedEffect(query, attempt) {
        val q = query.trim()
        if (q.length < 2) { result = null; error = null; loading = false; return@LaunchedEffect }
        delay(250) // typing: wait for a pause
        loading = true
        error = null
        // A dropped connection is retried quietly before anyone sees an error.
        var last: Throwable? = null
        for (i in 0 until 3) {
            val r = runCatching { UnifiedSearchApi.search(session, q) }
            if (r.isSuccess) { result = r.getOrNull(); last = null; break }
            last = r.exceptionOrNull()
            if (last is kotlinx.coroutines.CancellationException) throw last
            delay(600L shl i)
        }
        if (last != null) error = "Couldn't search. Check your connection."
        loading = false
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                TextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    placeholder = { Text("Search mail, chat, files, docs…") },
                    modifier = Modifier.weight(1f).focusRequester(focus),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    ),
                    trailingIcon = {
                        if (loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        else if (query.isNotEmpty()) IconButton(onClick = { query = ""; runCatching { focus.requestFocus() } }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear")
                        }
                    },
                )
            }
            val sections = result?.sections.orEmpty().sortedBy { APP_ORDER.indexOf(it.app).let { i -> if (i < 0) 99 else i } }
            if (sections.size > 1) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("All", filter == null) { filter = null }
                    sections.forEach { s -> Chip(appLabel(s.app), filter == s.app) { filter = if (filter == s.app) null else s.app } }
                }
            }
            HorizontalDivider()
            val shown = sections.filter { filter == null || it.app == filter }
            when {
                query.trim().length < 2 -> Hint("Search across Mail, Chat, Drive, Docs, Calendar and Meet.")
                error != null && result == null -> Hint(error!!, action = "Try again") { attempt++ }
                result != null && sections.isEmpty() && !loading -> Hint("Nothing found for “${query.trim()}”.")
                else -> LazyColumn(Modifier.fillMaxSize()) {
                    val failed = result?.failed.orEmpty()
                    if (failed.isNotEmpty()) item("failed") {
                        Text(
                            "Couldn't reach ${failed.joinToString { appLabel(it) }}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    shown.forEach { s ->
                        item("h-${s.app}") {
                            Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(appIcon(s.app), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text(appLabel(s.app), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(6.dp))
                                Text("${s.items.size}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        val list = if (filter == null) s.items.take(5) else s.items
                        items(list, key = { "${s.app}-${it.id}" }) { h -> HitRow(h) { focusManager.clearFocus(); onOpen(h) } }
                        if (filter == null && s.items.size > 5) item("more-${s.app}") {
                            Text(
                                "Show all ${s.items.size} in ${appLabel(s.app)}",
                                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.fillMaxWidth().clickable { filter = s.app }.padding(horizontal = 56.dp, vertical = 12.dp),
                            )
                        }
                    }
                    item("end") { Spacer(Modifier.height(32.dp)) }
                }
            }
        }
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    androidx.compose.material3.FilterChip(selected = selected, onClick = onClick, label = { Text(label) })
}

@Composable
private fun Hint(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.TopCenter) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (action != null) androidx.compose.material3.TextButton(onClick = onAction) { Text(action) }
        }
    }
}

@Composable
private fun HitRow(h: UnifiedHit, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.Top) {
        Icon(appIcon(h.app), null, Modifier.padding(top = 2.dp).size(22.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    h.title.ifBlank { "(untitled)" }, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                val d = shortDate(h.date)
                if (d.isNotEmpty()) Text(d, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
            }
            if (h.subtitle.isNotBlank()) Text(h.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (h.snippet.isNotBlank()) Text(h.snippet, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
