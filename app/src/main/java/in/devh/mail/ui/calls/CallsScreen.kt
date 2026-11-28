package `in`.devh.mail.ui.calls

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch

const val CALLS_HOME_URL = "$CALLS_BASE/"
private val CODE_RE = Regex("""calls\.devh\.in/c/([A-Za-z0-9-]+)""")

private sealed interface Auth {
    data object Checking : Auth
    data object SignedOut : Auth
    data class Ready(val me: CallsMe) : Auth
}

/** Native calls: sign in once, pick a room (or type a meeting ID), then the in-app call view. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallsScreen(startUrl: String?, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var auth by remember { mutableStateOf<Auth>(Auth.Checking) }
    var joinCode by remember { mutableStateOf(startUrl?.let { CODE_RE.find(it)?.groupValues?.get(1) }) }
    var client by remember { mutableStateOf<CallClient?>(null) }
    var joinError by remember { mutableStateOf<String?>(null) }

    fun check() {
        auth = Auth.Checking
        scope.launch {
            auth = runCatching { CallsApi.me() }.fold(
                { Auth.Ready(it) },
                { if (it is CallsAuthException) Auth.SignedOut else Auth.SignedOut.also { _ -> joinError = it.message } }
            )
        }
    }
    LaunchedEffect(Unit) { check() }

    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        val code = joinCode
        if (code != null && grants[Manifest.permission.RECORD_AUDIO] != false) {
            client = CallClient(context.applicationContext, code).also { it.start(micOn = true, camOn = false) }
        } else if (code != null) {
            joinError = "Microphone permission is needed to join a call."
            joinCode = null
        }
    }

    fun beginJoin(code: String) {
        joinError = null
        scope.launch {
            runCatching { CallsApi.joinInfo(code) }.fold(
                {
                    joinCode = code
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        client = CallClient(context.applicationContext, code).also { it.start(micOn = true, camOn = false) }
                    } else permissions.launch(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA))
                },
                { e -> if (e is CallsAuthException) auth = Auth.SignedOut else { joinError = e.message; joinCode = null } }
            )
        }
    }

    // A link opened from mail joins as soon as we're signed in.
    LaunchedEffect(auth, startUrl) {
        val code = startUrl?.let { CODE_RE.find(it)?.groupValues?.get(1) }
        if (auth is Auth.Ready && code != null && client == null) beginJoin(code)
    }

    val activity = context as? android.app.Activity
    DisposableEffect(client) {
        if (client != null) activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    DisposableEffect(Unit) { onDispose { client?.release() } }

    val active = client
    if (active != null) {
        BackHandler { /* leaving requires the end-call button */ }
        CallView(active) { client?.release(); client = null; joinCode = null }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Calls", fontWeight = FontWeight.SemiBold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
                actions = {
                    if (auth is Auth.Ready) {
                        IconButton(onClick = {
                            scope.launch { runCatching { CallsApi.signOutLocal() }; auth = Auth.SignedOut }
                        }) { Icon(Icons.AutoMirrored.Rounded.Logout, "Sign out of Calls") }
                    }
                }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (val a = auth) {
                Auth.Checking -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                Auth.SignedOut -> SignIn(joinError) { check() }
                is Auth.Ready -> Home(a.me, joinError, onJoin = { beginJoin(it) })
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SignIn(error: String?, onDone: () -> Unit) {
    var started by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        if (!started) {
            Column(
                Modifier.fillMaxSize().padding(32.dp),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Rounded.Videocam, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(16.dp))
                Text("Sign in to Calls", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Use the same devh account as your mail. You only need to do this once.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (error != null) { Spacer(Modifier.height(12.dp)); Text(error, color = MaterialTheme.colorScheme.error) }
                Spacer(Modifier.height(24.dp))
                Button(onClick = { started = true }, shape = RoundedCornerShape(20.dp)) { Text("Continue") }
            }
        } else {
            AndroidView(modifier = Modifier.fillMaxSize(), factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String) {
                            val u = android.net.Uri.parse(url)
                            if (u.host == "calls.devh.in" && u.path?.startsWith("/auth") != true) {
                                CookieManager.getInstance().flush()
                                onDone()
                            }
                        }
                    }
                    loadUrl("$CALLS_BASE/auth/login?next=%2F")
                }
            })
        }
    }
}

@Composable
private fun Home(me: CallsMe, error: String?, onJoin: (String) -> Unit) {
    var rooms by remember { mutableStateOf<List<CallsRoom>?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var code by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        while (true) {
            runCatching { CallsApi.rooms() }.fold({ rooms = it; loadError = null }, { loadError = it.message })
            kotlinx.coroutines.delay(20_000)
        }
    }
    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Signed in as ${me.name}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = code, onValueChange = { code = it }, singleLine = true, modifier = Modifier.weight(1f),
                    label = { Text("Meeting ID or link") }, shape = RoundedCornerShape(16.dp)
                )
                Spacer(Modifier.width(10.dp))
                Button(
                    enabled = code.isNotBlank(), shape = RoundedCornerShape(16.dp),
                    onClick = {
                        val c = CODE_RE.find(code)?.groupValues?.get(1) ?: code.trim().lowercase().replace(" ", "")
                        onJoin(c)
                    }
                ) { Text("Join") }
            }
            (error ?: loadError)?.let { Spacer(Modifier.height(8.dp)); Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Spacer(Modifier.height(8.dp))
            Text("Your rooms", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        val list = rooms
        if (list == null) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        else if (list.isEmpty()) item { Text("No rooms yet. Ask a host to add you, or enter a meeting ID above.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        else items(list, key = { it.id }) { r ->
            Surface(
                onClick = { onJoin(r.code) }, shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(r.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            buildString {
                                append(r.code)
                                if (r.members > 0) append(" · ${r.members} members")
                            },
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (r.live > 0) {
                        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
                            Text("${r.live} live", Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                    FilledTonalButton(onClick = { onJoin(r.code) }, shape = RoundedCornerShape(14.dp)) { Text("Join") }
                }
            }
        }
    }
}
