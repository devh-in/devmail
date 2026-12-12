@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package `in`.devh.mail.ui.navigation

import `in`.devh.mail.core.model.Brand
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.composable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import `in`.devh.mail.core.data.auth.AuthManager
import `in`.devh.mail.core.data.repository.EmailRepository
import `in`.devh.mail.core.data.settings.SettingsDataStore
import `in`.devh.mail.feature.auth.ImapSetupScreen
import `in`.devh.mail.feature.auth.ImapSetupViewModel
import `in`.devh.mail.feature.compose.ComposeMode
import `in`.devh.mail.feature.compose.ComposeScreen
import `in`.devh.mail.feature.compose.ComposeViewModel
import `in`.devh.mail.data.model.EmailAttachment
import `in`.devh.mail.model.InboxTab
import `in`.devh.mail.feature.detail.EmailDetailScreen
import `in`.devh.mail.feature.detail.EmailDetailViewModel
import `in`.devh.mail.feature.inbox.InboxScreen
import `in`.devh.mail.feature.inbox.InboxNavActions
import `in`.devh.mail.feature.inbox.InboxViewModel
import `in`.devh.mail.feature.inbox.scheduled.ScheduledMessagesScreen
import `in`.devh.mail.feature.inbox.scheduled.ScheduledMessagesViewModel
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Email
import `in`.devh.mail.feature.settings.SettingsScreen
import `in`.devh.mail.feature.inbox.withDevhProfile
import `in`.devh.mail.feature.settings.SettingsViewModel
import `in`.devh.mail.feature.attachment.AttachmentViewerScreen

sealed class Screen(val route: String) {
    object Onboarding   : Screen("onboarding")
    object SignIn       : Screen("sign_in")
    object ImapSetup : Screen("imap_setup?prefillEmail={prefillEmail}") {
        fun createRoute(prefillEmail: String? = null): String =
            if (prefillEmail == null) "imap_setup" else "imap_setup?prefillEmail=${Uri.encode(prefillEmail)}"
    }
    object Calls        : Screen("calls?url={url}") {
        fun createRoute(url: String? = null): String = if (url == null) "calls" else "calls?url=${Uri.encode(url)}"
    }
    object Chat         : Screen("chat?conv={conv}") {
        fun createRoute(conv: String? = null): String = if (conv == null) "chat" else "chat?conv=${Uri.encode(conv)}"
    }
    object Drive        : Screen("drive?folder={folder}") {
        fun createRoute(folder: String? = null): String = if (folder.isNullOrEmpty()) "drive" else "drive?folder=$folder"
    }
    object Forms        : Screen("forms?form={form}") {
        fun createRoute(form: String? = null): String = if (form == null) "forms" else "forms?form=$form"
    }
    object Calendar     : Screen("calendar?event={event}") {
        fun createRoute(event: String? = null): String = if (event == null) "calendar" else "calendar?event=$event"
    }
    object Docs         : Screen("docs?url={url}") {
        fun createRoute(url: String? = null): String = if (url == null) "docs" else "docs?url=${Uri.encode(url)}"
    }
    object Inbox        : Screen("inbox")
    object Search       : Screen("search?q={q}") {
        fun createRoute(q: String = ""): String = if (q.isBlank()) "search" else "search?q=${Uri.encode(q)}"
    }
    object ThreadDetail : Screen("thread/{accountId}/{threadId}?focusedId={focusedId}") {
        fun createRoute(accountId: String, threadId: String, focusedId: String? = null): String {
            val base = "thread/${Uri.encode(accountId)}/${Uri.encode(threadId)}"
            return if (focusedId != null) "$base?focusedId=${Uri.encode(focusedId)}" else base
        }
    }
    object Compose      : Screen("compose?mode={mode}&to={to}&subject={subject}&threadId={threadId}&messageId={messageId}&scheduledId={scheduledId}&unified={unified}&accountId={accountId}") {
        fun createRoute(
            mode: ComposeMode = ComposeMode.NEW,
            to: String = "",
            subject: String = "",
            threadId: String = "",
            messageId: String = "",
            scheduledId: String = "",
            unified: Boolean = false,
            accountId: String = ""
        ): String {
            val enc = { s: String -> Uri.encode(s) }
            return "compose?mode=${mode.name}&to=${enc(to)}&subject=${enc(subject)}&threadId=${enc(threadId)}&messageId=${enc(messageId)}&scheduledId=${enc(scheduledId)}&unified=$unified&accountId=${enc(accountId)}"
        }
    }
    object Scheduled : Screen("scheduled")
    object Settings : Screen("settings?section={section}") {
        fun createRoute(section: String? = null): String = if (section == null) "settings" else "settings?section=$section"
    }
    object Profile : Screen("profile")
    object Legal : Screen("legal/{type}") {
        fun createRoute(type: String) = "legal/$type"
    }
    object AttachmentViewer : Screen("attachment-viewer/{accountId}/{messageId}/{attachmentId}?mimeType={mimeType}&name={name}") {
        fun createRoute(accountId: String, messageId: String, attachmentId: String, mimeType: String, name: String): String {
            val enc = { s: String -> Uri.encode(s) }
            return "attachment-viewer/${enc(accountId)}/${enc(messageId)}/${enc(attachmentId)}?mimeType=${enc(mimeType)}&name=${enc(name)}"
        }
    }
}

private fun openLegalUrl(context: android.content.Context, type: String) {
    val url = if (type == "privacy") Brand.WEBSITE else Brand.WEBSITE
    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(url))
        .apply { addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK) }
    try { context.startActivity(intent) } catch (e: Exception) { android.util.Log.w("NavGraph", "Failed to open legal URL", e) }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ReauthDialog(
    authManager: AuthManager,
    navController: androidx.navigation.NavHostController,
    scope: CoroutineScope
) {
    val reauthInfo by authManager.reauthNeeded.collectAsState()
    val reauth = reauthInfo
    if (reauth == null) return

    `in`.devh.mail.ui.design.DevmailAlertDialog(
        onDismissRequest = { authManager.dismissReauth() },
        title = { Text("Sign in required") },
        text = {
            Text(
                "Enter the password for ${reauth.email} to reconnect to mail.${Brand.DOMAIN}."
            )
        },
        confirmButton = {
            Column {
                `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = {
                    authManager.dismissReauth()
                    navController.navigate(Screen.ImapSetup.createRoute(reauth.email))
                }) {
                    Text("Sign in")
                }
                `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = {
                    scope.launch {
                        authManager.dismissReauth()
                        val accounts = authManager.getAccounts()
                        val targetId = accounts.find { it.email.equals(reauth.email, ignoreCase = true) }?.id ?: return@launch
                        authManager.removeAccount(targetId)
                        val remaining = authManager.getAccounts()
                        if (remaining.isEmpty()) {
                            authManager.signOutAll()
                            navController.navigate(Screen.SignIn.route) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    }
                }) {
                    Text("Sign out this account", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        dismissButton = {
            `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = { authManager.dismissReauth() }) {
                Text("Later")
            }
        }
    )
}

private fun routeType(route: String?): String = when {
    route?.startsWith("compose") == true -> "compose"
    route?.startsWith("thread") == true || route?.startsWith("settings") == true || route?.startsWith("profile") == true || route?.startsWith("calls") == true || route?.startsWith("docs") == true -> "thread"
    else -> ""
}

// Transitions are deliberately light: the screen underneath only fades (it is heavy to
// redraw while moving), and the incoming screen slides a short distance with a fade.
private val NavEasing = androidx.compose.animation.core.FastOutSlowInEasing

private fun AnimatedContentTransitionScope<androidx.navigation.NavBackStackEntry>.slideInForRoute() = when (routeType(targetState.destination.route)) {
    "compose" -> slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Up, animationSpec = tween(260, easing = NavEasing)) + fadeIn(animationSpec = tween(200))
    "thread" -> {
        val dir = `in`.devh.mail.model.ReaderSequence.switchDirection
        if (dir != 0) slideInHorizontally(animationSpec = tween(260, easing = NavEasing)) { if (dir > 0) it else -it } + fadeIn(animationSpec = tween(200))
        else slideInHorizontally(animationSpec = tween(240, easing = NavEasing)) { it / 5 } + fadeIn(animationSpec = tween(200))
    }
    else -> fadeIn(animationSpec = tween(180))
}

private fun AnimatedContentTransitionScope<androidx.navigation.NavBackStackEntry>.slideOutForRoute(): androidx.compose.animation.ExitTransition {
    val dir = `in`.devh.mail.model.ReaderSequence.switchDirection
    return if (dir != 0 && routeType(initialState.destination.route) == "thread")
        slideOutHorizontally(animationSpec = tween(260, easing = NavEasing)) { if (dir > 0) -it else it } + fadeOut(animationSpec = tween(200))
    else fadeOut(animationSpec = tween(120))
}

// Back (and the predictive-back swipe, which scrubs these same transitions with the finger):
// the page being left shrinks toward the centre and fades, as in the system back preview, and
// the page underneath settles in from a slightly smaller scale. Compose still drops downward.
private fun AnimatedContentTransitionScope<androidx.navigation.NavBackStackEntry>.popExitForRoute() = when (routeType(initialState.destination.route)) {
    "compose" -> slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Down, animationSpec = tween(260, easing = NavEasing)) + fadeOut(animationSpec = tween(200))
    else -> scaleOut(targetScale = 0.88f, animationSpec = tween(260, easing = NavEasing)) +
        slideOutHorizontally(animationSpec = tween(260, easing = NavEasing)) { it / 10 } +
        fadeOut(animationSpec = tween(220, delayMillis = 40))
}

private fun AnimatedContentTransitionScope<androidx.navigation.NavBackStackEntry>.popEnterForRoute() =
    scaleIn(initialScale = 0.94f, animationSpec = tween(260, easing = NavEasing)) + fadeIn(animationSpec = tween(200))

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NavGraph(
    authManager: AuthManager,
    emailRepository: EmailRepository,
    settingsDataStore: SettingsDataStore,
    onContentReady: () -> Unit = {}
) {
    val navController = rememberNavController()
    val appContext = LocalContext.current.applicationContext
    // Calls and chat find the devh session of an account by its mail address (null: the active account).
    remember {
        `in`.devh.mail.feature.calls.CallManager.sessions = `in`.devh.mail.feature.calls.DevhSessions { email ->
            val accounts = authManager.getAccounts()
            val acc = accounts.firstOrNull { email != null && it.email.equals(email, ignoreCase = true) } ?: authManager.currentUser ?: accounts.firstOrNull()
            acc?.let { devhSessionOf(appContext, it) }
        }
        true
    }
    // devh profiles (name, picture) for every account: saved ones at once, then fresh from profile.devh.in.
    val profileAccount by authManager.activeAccountFlow.collectAsState(initial = authManager.currentUser)
    LaunchedEffect(profileAccount?.id) {
        `in`.devh.mail.ui.design.DevhProfiles.activeEmail = profileAccount?.email
        val accounts = authManager.getAccounts()
        `in`.devh.mail.feature.profile.ProfileStore.refreshAll(appContext, accounts.map { it.email to devhSessionOf(appContext, it) })
    }
    val pendingCallLink by `in`.devh.mail.feature.calls.CallDeepLinks.pending.collectAsState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(true) }
    var isAuthenticated by remember { mutableStateOf(false) }
    var hasSeenWelcomePrompt by remember { mutableStateOf(false) }
    LaunchedEffect(pendingCallLink, isAuthenticated, isLoading) {
        val l = pendingCallLink
        if (l != null && isAuthenticated && !isLoading) {
            navController.navigate(Screen.Calls.createRoute(l)) { launchSingleTop = true }
        }
    }
    val pendingChat by `in`.devh.mail.feature.chat.ChatState.pendingOpen.collectAsState()
    LaunchedEffect(pendingChat, isAuthenticated, isLoading) {
        val conv = pendingChat
        if (conv != null && isAuthenticated && !isLoading && navController.currentDestination?.route?.startsWith("chat") != true) {
            `in`.devh.mail.feature.chat.ChatState.pendingOpen.value = null
            navController.navigate(Screen.Chat.createRoute(conv)) { launchSingleTop = true }
        }
    }
    val pendingShare by `in`.devh.mail.feature.chat.ChatState.pendingShare.collectAsState()
    LaunchedEffect(pendingShare, isAuthenticated, isLoading) {
        if (pendingShare != null && isAuthenticated && !isLoading && navController.currentDestination?.route?.startsWith("chat") != true) {
            navController.navigate(Screen.Chat.createRoute()) { launchSingleTop = true }
        }
    }
    val pendingForm by `in`.devh.mail.feature.forms.FormsDeepLinks.pending.collectAsState()
    LaunchedEffect(pendingForm, isAuthenticated, isLoading) {
        val f = pendingForm
        if (f != null && isAuthenticated && !isLoading) {
            `in`.devh.mail.feature.forms.FormsDeepLinks.pending.value = null
            navController.popBackStack(Screen.Forms.route, inclusive = true)
            navController.navigate(Screen.Forms.createRoute(f.ifEmpty { null })) { launchSingleTop = true }
        }
    }
    val pendingCalEvent by `in`.devh.mail.feature.calendar.CalDeepLinks.pending.collectAsState()
    LaunchedEffect(pendingCalEvent, isAuthenticated, isLoading) {
        val ev = pendingCalEvent
        if (ev != null && isAuthenticated && !isLoading) {
            `in`.devh.mail.feature.calendar.CalDeepLinks.pending.value = null
            // A Calendar already open keeps its arguments: replace it so the event opens.
            navController.popBackStack(Screen.Calendar.route, inclusive = true)
            navController.navigate(Screen.Calendar.createRoute(ev.ifEmpty { null })) { launchSingleTop = true }
        }
    }
    val pendingDrive by `in`.devh.mail.feature.drive.DriveDeepLinks.pending.collectAsState()
    LaunchedEffect(pendingDrive, isAuthenticated, isLoading) {
        val f = pendingDrive
        if (f != null && isAuthenticated && !isLoading) {
            `in`.devh.mail.feature.drive.DriveDeepLinks.pending.value = null
            navController.popBackStack(Screen.Drive.route, inclusive = true)
            navController.navigate(Screen.Drive.createRoute(f)) { launchSingleTop = true }
        }
    }
    val pendingDocsLink by `in`.devh.mail.feature.docs.DocsDeepLinks.pending.collectAsState()
    LaunchedEffect(pendingDocsLink, isAuthenticated, isLoading) {
        val l = pendingDocsLink
        if (l != null && isAuthenticated && !isLoading) {
            `in`.devh.mail.feature.docs.DocsDeepLinks.pending.value = null
            navController.navigate(Screen.Docs.createRoute(l)) { launchSingleTop = true }
        }
    }
    val pendingProfile by `in`.devh.mail.feature.profile.ProfileDeepLinks.pending.collectAsState()
    LaunchedEffect(pendingProfile, isAuthenticated, isLoading) {
        if (pendingProfile && isAuthenticated && !isLoading) {
            `in`.devh.mail.feature.profile.ProfileDeepLinks.pending.value = false
            navController.navigate(Screen.Profile.route) { launchSingleTop = true }
        }
    }
    val pendingMailLink by `in`.devh.mail.core.data.push.MailDeepLinks.pending.collectAsState()
    LaunchedEffect(pendingMailLink, isAuthenticated, isLoading) {
        val link = pendingMailLink
        if (link != null && isAuthenticated && !isLoading) {
            `in`.devh.mail.core.data.push.MailDeepLinks.pending.value = null
            val target = resolveMailLink(link, authManager, emailRepository)
            if (target != null) {
                navController.navigate(Screen.ThreadDetail.createRoute(target.first, target.second)) { launchSingleTop = true }
            }
        }
    }
    LaunchedEffect(Unit) {
        isAuthenticated = authManager.restoreSessionQuick()
        hasSeenWelcomePrompt = settingsDataStore.settingsFlow.first().hasSeenWelcomePrompt
        isLoading = false
        onContentReady()
        if (isAuthenticated) {
            scope.launch { authManager.restoreSession() }
        }
    }
    if (isLoading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            LoadingIndicator(
                modifier = Modifier.size(48.dp),
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        return
    }
    val startDestination = when {
        isAuthenticated -> Screen.Inbox.route
        !hasSeenWelcomePrompt -> Screen.Onboarding.route
        else -> Screen.SignIn.route
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ReauthDialog(authManager, navController, scope)

        androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
        val backEntry by navController.currentBackStackEntryAsState()
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.weight(1f),
            enterTransition = { slideInForRoute() },
            exitTransition = { slideOutForRoute() },
            popEnterTransition = { popEnterForRoute() },
            popExitTransition = { popExitForRoute() }
        ) {
            composable(Screen.Onboarding.route) {
                val onboardingScope = androidx.compose.runtime.rememberCoroutineScope()
                `in`.devh.mail.feature.auth.OnboardingScreen(
                    onFinishOnboarding = {
                        onboardingScope.launch {
                            settingsDataStore.setHasSeenWelcomePrompt(true)
                            navController.navigate(Screen.SignIn.route) {
                                popUpTo(Screen.Onboarding.route) { inclusive = true }
                            }
                        }
                    }
                )
            }
            composable(Screen.SignIn.route) {
                val vm: ImapSetupViewModel = hiltViewModel()
                ImapSetupScreen(viewModel = vm, onSetupComplete = {
                    navController.navigate(Screen.Inbox.route) {
                        popUpTo(Screen.SignIn.route) { inclusive = true }
                    }
                })
            }
            composable(Screen.ImapSetup.route) {
                val vm: ImapSetupViewModel = hiltViewModel()
                val prefillEmail = it.arguments?.getString("prefillEmail")
                ImapSetupScreen(
                    viewModel = vm,
                    prefillEmail = prefillEmail,
                    onSetupComplete = {
                        // Adding an account from Settings: return to the existing inbox
                        // instead of stacking a second one on top of the setup screen.
                        if (!navController.popBackStack(Screen.Inbox.route, inclusive = false)) {
                            navController.navigate(Screen.Inbox.route) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    },
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Screen.Inbox.route) {
                val vm: InboxViewModel = hiltViewModel()
                val inboxScope = androidx.compose.runtime.rememberCoroutineScope()
                val activeAccount by authManager.activeAccountFlow.collectAsState(initial = authManager.currentUser)
                val peekCreds = remember(activeAccount?.id) {
                    activeAccount?.let { acc ->
                        `in`.devh.mail.feature.calls.DevhCredentials {
                            val pw = `in`.devh.mail.security.SecurityUtil.decryptString(acc.refreshToken)
                            if (pw.isNullOrEmpty()) null else acc.email to pw
                        }
                    }
                }
                val meetingPeek by `in`.devh.mail.feature.calls.rememberMeetingPeek(activeAccount?.id, peekCreds)
                // Chat and Meet are tabs of the inbox's main frame, not pushed screens.
                val tabAcc = activeAccount
                val material = `in`.devh.mail.ui.design.LocalDesignStyle.current == `in`.devh.mail.ui.design.DesignStyle.MATERIAL
                val chatSession = remember(tabAcc?.id) { tabAcc?.let { devhSessionOf(appContext, it) } }
                val chatUnread = `in`.devh.mail.feature.chat.rememberChatUnread(chatSession)
                val chatTab: @Composable (() -> Unit, () -> Unit) -> Unit = { onMeet, back ->
                    if (tabAcc != null && chatSession != null) `in`.devh.mail.feature.chat.ChatHost(
                        session = chatSession, account = tabAcc.email, startConv = null, onBack = back, onMeet = onMeet
                    )
                }
                val meetTab: @Composable (() -> Unit) -> Unit = { back ->
                    if (tabAcc != null && peekCreds != null) `in`.devh.mail.feature.calls.MeetHost(
                        accountKey = tabAcc.id, credentials = peekCreds, startLink = null, onBack = back
                    )
                }
                val tabCtx = LocalContext.current
                val appTab: @Composable (String, () -> Unit) -> Unit = { key, back ->
                    if (tabAcc != null) {
                        val session = remember(tabAcc.id) { devhSessionOf(appContext, tabAcc) }
                        when (key) {
                            "calendar" -> `in`.devh.mail.feature.calendar.CalendarHost(
                                session = session, startEvent = null, onBack = back,
                                onOpenLink = { url ->
                                    if (url.contains("calls.${Brand.DOMAIN}")) navController.navigate(Screen.Calls.createRoute(url)) { launchSingleTop = true }
                                    else `in`.devh.mail.ui.design.DevhLinks.open(tabCtx, url)
                                },
                            )
                            "drive" -> `in`.devh.mail.feature.drive.DriveHost(session = session, onBack = back, startFolder = null)
                            "forms" -> `in`.devh.mail.feature.forms.FormsHost(session = session, onBack = back, initialFormId = null)
                            "docs" -> `in`.devh.mail.feature.docs.DocsHost(
                                accountKey = tabAcc.id,
                                credentials = `in`.devh.mail.feature.calls.DevhCredentials {
                                    val pw = `in`.devh.mail.security.SecurityUtil.decryptString(tabAcc.refreshToken)
                                    if (pw.isNullOrEmpty()) null else tabAcc.email to pw
                                },
                                startLink = null, onBack = back,
                            )
                        }
                    }
                }
                val configuration = androidx.compose.ui.platform.LocalConfiguration.current
                val isTablet = configuration.screenWidthDp >= 600
                var selectedThreadId by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
                var selectedAccountId by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }

                if (isTablet) {
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        androidx.compose.foundation.layout.Box(modifier = Modifier.weight(0.4f)) {
                            InboxScreen(
                                viewModel = vm,
                                userProfile = activeAccount?.withDevhProfile(),
                                meetingPeek = meetingPeek,
                                chatTab = chatTab, meetTab = meetTab, chatUnread = chatUnread, appTab = appTab,
                                navActions = InboxNavActions(
                                    onAppearance = { navController.navigate(Screen.Settings.createRoute("appearance")) { launchSingleTop = true } },
                                    onProfile = { navController.navigate(Screen.Profile.route) { launchSingleTop = true } },
                                    onCalls = { navController.navigate(Screen.Calls.createRoute()) { launchSingleTop = true } },
                                    onChat = { navController.navigate(Screen.Chat.createRoute()) { launchSingleTop = true } },
                                    onDocs = { navController.navigate(Screen.Docs.createRoute()) { launchSingleTop = true } },
                                    onCalendar = { navController.navigate(Screen.Calendar.createRoute()) { launchSingleTop = true } },
                                    onForms = { navController.navigate(Screen.Forms.createRoute()) { launchSingleTop = true } },
                                    onDrive = { navController.navigate(Screen.Drive.route) { launchSingleTop = true } },
                                    onSearchAll = { q -> navController.navigate(Screen.Search.createRoute(q)) { launchSingleTop = true } },
                                    onJoinMeeting = { code -> navController.navigate(Screen.Calls.createRoute("https://calls.${Brand.DOMAIN}/c/$code")) { launchSingleTop = true } },
                                    onEmailClick = { accountId, threadId, _ ->
                                        selectedAccountId = accountId
                                        selectedThreadId = threadId
                                    },
                                    onSignOut = {
                                        inboxScope.launch {
                                            authManager.signOutActiveAccount()
                                            if (authManager.getAccounts().isEmpty()) {
                                                navController.navigate(Screen.SignIn.route) { popUpTo(0) { inclusive = true } }
                                                emailRepository.clearLocalData()
                                            }
                                        }
                                    },
                                    onCompose = {
                                        val isUnified = vm.currentTab.value == InboxTab.UNIFIED
                                        navController.navigate(Screen.Compose.createRoute(unified = isUnified)) { launchSingleTop = true }
                                    },
                                    onSettings = { navController.navigate(Screen.Settings.createRoute()) { launchSingleTop = true } },
                                    onScheduledClick = { navController.navigate(Screen.Scheduled.route) { launchSingleTop = true } },
                                    onNavigateToImapSetup = { _, _ ->
                                        navController.navigate(Screen.ImapSetup.createRoute()) { launchSingleTop = true }
                                    },
                                )
                            )
                        }
                        androidx.compose.material3.VerticalDivider(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            thickness = 1.dp
                        )
                        androidx.compose.foundation.layout.Box(modifier = Modifier.weight(0.6f)) {
                            if (selectedThreadId != null) {
                                val detailViewModel: EmailDetailViewModel = hiltViewModel(key = "${selectedAccountId}:${selectedThreadId}")
                                androidx.compose.runtime.LaunchedEffect(selectedAccountId, selectedThreadId) {
                                    detailViewModel.setThread(selectedThreadId!!, selectedAccountId.orEmpty())
                                }
                                EmailDetailScreen(
                                    viewModel = detailViewModel,
                                    onBack = { selectedThreadId = null },
                                    onReply = { to, subject, body, threadId, messageId ->
                                        navController.navigate(
                                            Screen.Compose.createRoute(
                                                mode = ComposeMode.REPLY,
                                                to = to,
                                                subject = subject,
                                                threadId = threadId,
                                                messageId = messageId,
                                                accountId = detailViewModel.accountId
                                            )
                                        )
                                    },
                                    onForward = { subject, body, threadId, messageId ->
                                        navController.navigate(
                                            Screen.Compose.createRoute(
                                                mode = ComposeMode.FORWARD,
                                                subject = subject,
                                                threadId = threadId,
                                                messageId = messageId,
                                                accountId = detailViewModel.accountId
                                            )
                                        )
                                    },
                                    onFetchAttachment = { msg, att -> detailViewModel.fetchAttachmentBytes(msg, att) },
                                    onNavigateToAttachmentViewer = { mId, aId, mime, name ->
                                        navController.navigate(Screen.AttachmentViewer.createRoute(detailViewModel.accountId, mId, aId, mime, name))
                                    },
                                    onSwitchThread = { acc, tid -> selectedAccountId = acc; selectedThreadId = tid }
                                )
                            } else {
                                androidx.compose.foundation.layout.Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        androidx.compose.material3.Icon(
                                            imageVector = Icons.Rounded.Email,
                                            contentDescription = null,
                                            modifier = Modifier.size(64.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                        )
                                        androidx.compose.foundation.layout.Spacer(modifier = Modifier.size(16.dp))
                                        androidx.compose.material3.Text(
                                            text = "Select an email to read",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    InboxScreen(
                        viewModel    = vm,
                        userProfile  = activeAccount?.withDevhProfile(),
                        meetingPeek  = meetingPeek,
                        chatTab = chatTab, meetTab = meetTab, chatUnread = chatUnread, appTab = appTab,
                        navActions = InboxNavActions(
                            onAppearance = { navController.navigate(Screen.Settings.createRoute("appearance")) { launchSingleTop = true } },
                            onProfile = { navController.navigate(Screen.Profile.route) { launchSingleTop = true } },
                            onCalls = { navController.navigate(Screen.Calls.createRoute()) { launchSingleTop = true } },
                            onChat = { navController.navigate(Screen.Chat.createRoute()) { launchSingleTop = true } },
                            onDocs = { navController.navigate(Screen.Docs.createRoute()) { launchSingleTop = true } },
                                    onCalendar = { navController.navigate(Screen.Calendar.createRoute()) { launchSingleTop = true } },
                                    onForms = { navController.navigate(Screen.Forms.createRoute()) { launchSingleTop = true } },
                                    onDrive = { navController.navigate(Screen.Drive.route) { launchSingleTop = true } },
                                    onSearchAll = { q -> navController.navigate(Screen.Search.createRoute(q)) { launchSingleTop = true } },
                                    onJoinMeeting = { code -> navController.navigate(Screen.Calls.createRoute("https://calls.${Brand.DOMAIN}/c/$code")) { launchSingleTop = true } },
                            onEmailClick = { accountId, threadId, focusedId ->
                                navController.navigate(Screen.ThreadDetail.createRoute(accountId, threadId, focusedId)) { launchSingleTop = true }
                            },
                            onSignOut = {
                                inboxScope.launch {
                                    authManager.signOutActiveAccount()
                                    val accounts = authManager.getAccounts()
                                    if (accounts.isEmpty()) {
                                        navController.navigate(Screen.SignIn.route) {
                                            popUpTo(0) { inclusive = true }
                                        }
                                        emailRepository.clearLocalData()
                                    }
                                }
                            },
                            onCompose = {
                                val isUnified = vm.currentTab.value == InboxTab.UNIFIED
                                navController.navigate(Screen.Compose.createRoute(unified = isUnified)) { launchSingleTop = true }
                            },
                            onSettings = {
                                navController.navigate(Screen.Settings.createRoute()) { launchSingleTop = true }
                            },
                            onScheduledClick = {
                                navController.navigate(Screen.Scheduled.route) { launchSingleTop = true }
                            },
                            onNavigateToImapSetup = { _, _ ->
                                navController.navigate(Screen.ImapSetup.createRoute()) { launchSingleTop = true }
                            },
                        )
                    )
                }
            }
            composable(Screen.Settings.route, arguments = listOf(navArgument("section") { type = NavType.StringType; nullable = true; defaultValue = null })) { settingsEntry ->
                val settingsViewModel: SettingsViewModel = hiltViewModel()
                val ctx = LocalContext.current
                SettingsScreen(
                    viewModel = settingsViewModel,
                    authManager = authManager,
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToLegal = { type -> openLegalUrl(ctx, type) },
                    onOpenProfile = { navController.navigate(Screen.Profile.route) { launchSingleTop = true } },
                    initialSection = settingsEntry.arguments?.getString("section"),
                )
            }
            composable(Screen.Profile.route) {
                val account by authManager.activeAccountFlow.collectAsState(initial = authManager.currentUser)
                val acc = account
                val profileScope = androidx.compose.runtime.rememberCoroutineScope()
                if (acc != null) {
                    val session = remember(acc.id) { devhSessionOf(appContext, acc) }
                    `in`.devh.mail.feature.profile.ProfileHost(
                        session = session,
                        accountEmail = acc.email,
                        accountName = acc.displayName,
                        onBack = { navController.popBackStack() },
                        // This device was revoked: the account is signed out here, like "Sign out" in the account menu.
                        onSignedOut = {
                            profileScope.launch {
                                runCatching { session.signOut() }
                                runCatching { `in`.devh.mail.feature.profile.ProfileStore.forget(appContext, acc.email) }
                                authManager.removeAccount(acc.id)
                                if (authManager.getAccounts().isEmpty()) {
                                    authManager.signOutAll()
                                    navController.navigate(Screen.SignIn.route) { popUpTo(0) { inclusive = true } }
                                    emailRepository.clearLocalData()
                                } else navController.popBackStack(Screen.Inbox.route, inclusive = false)
                            }
                        },
                    )
                }
            }

            composable(
                route = Screen.Legal.route,
                arguments = listOf(navArgument("type") { type = NavType.StringType })
            ) { backStackEntry ->
                val type = backStackEntry.arguments?.getString("type") ?: "privacy"
                `in`.devh.mail.feature.settings.LegalScreen(
                    type = type,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(
                route = Screen.ThreadDetail.route,
                arguments = listOf(
                    navArgument("accountId") { type = NavType.StringType },
                    navArgument("threadId") { type = NavType.StringType },
                    navArgument("focusedId") { type = NavType.StringType; nullable = true; defaultValue = null }
                )
            ) { _ ->
                val vm: EmailDetailViewModel = hiltViewModel()
                androidx.compose.runtime.CompositionLocalProvider(
                    `in`.devh.mail.feature.detail.LocalCallLinkHandler provides { url ->
                        navController.navigate(Screen.Calls.createRoute(url)) { launchSingleTop = true }
                    }
                ) {
                EmailDetailScreen(
                    viewModel = vm,
                    onBack    = { navController.popBackStack() },
                    onReply   = { to, subject, _, tid, messageId ->
                        navController.navigate(
                            Screen.Compose.createRoute(
                                mode = ComposeMode.REPLY,
                                to = to,
                                subject = subject,
                                threadId = tid,
                                messageId = messageId,
                                accountId = vm.accountId
                            )
                        )
                    },
                    onForward = { subject, _, tid, messageId ->
                        navController.navigate(
                            Screen.Compose.createRoute(
                                mode = ComposeMode.FORWARD,
                                to = "",
                                subject = subject,
                                threadId = tid,
                                messageId = messageId,
                                accountId = vm.accountId
                            )
                        )
                    },
                    onFetchAttachment = { messageId, attachmentId ->
                        vm.fetchAttachmentBytes(messageId, attachmentId)
                    },
                    onNavigateToAttachmentViewer = { messageId, attachmentId, mimeType, name ->
                        navController.navigate(
                            Screen.AttachmentViewer.createRoute(vm.accountId, messageId, attachmentId, mimeType, name)
                        )
                    },
                    onSwitchThread = { acc, tid ->
                        val cur = vm.currentThreadId
                        val seq = `in`.devh.mail.model.ReaderSequence.items
                        val from = seq.indexOfFirst { it.threadId == cur }
                        val to = seq.indexOfFirst { it.threadId == tid }
                        `in`.devh.mail.model.ReaderSequence.switchDirection = if (to >= from) 1 else -1
                        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ `in`.devh.mail.model.ReaderSequence.switchDirection = 0 }, 700)
                        navController.navigate(Screen.ThreadDetail.createRoute(acc, tid, null)) {
                            popUpTo(Screen.ThreadDetail.route) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                )
                }
            }
            composable(
                route = Screen.Calls.route,
                arguments = listOf(
                    navArgument("url") { type = NavType.StringType; nullable = true; defaultValue = null }
                )
            ) { entry ->
                val account by authManager.activeAccountFlow.collectAsState(initial = authManager.currentUser)
                val link = entry.arguments?.getString("url")
                val acc = account
                if (acc != null) {
                    `in`.devh.mail.feature.calls.MeetHost(
                        accountKey = acc.id,
                        credentials = `in`.devh.mail.feature.calls.DevhCredentials {
                            val pw = `in`.devh.mail.security.SecurityUtil.decryptString(acc.refreshToken)
                            if (pw.isNullOrEmpty()) null else acc.email to pw
                        },
                        startLink = link,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
            composable(
                route = Screen.Chat.route,
                arguments = listOf(navArgument("conv") { type = NavType.StringType; nullable = true; defaultValue = null })
            ) { entry ->
                val account by authManager.activeAccountFlow.collectAsState(initial = authManager.currentUser)
                val acc = account
                if (acc != null) {
                    val session = remember(acc.id) { devhSessionOf(appContext, acc) }
                    `in`.devh.mail.feature.chat.ChatHost(
                        session = session, account = acc.email, startConv = entry.arguments?.getString("conv"),
                        onBack = { navController.popBackStack() },
                        onMeet = { navController.navigate(Screen.Calls.createRoute()) { launchSingleTop = true } }
                    )
                }
            }
            composable(
                Screen.Drive.route,
                arguments = listOf(navArgument("folder") { type = NavType.StringType; nullable = true; defaultValue = null }),
            ) { entry ->
                val account by authManager.activeAccountFlow.collectAsState(initial = authManager.currentUser)
                val acc = account
                if (acc != null) {
                    val session = remember(acc.id) { devhSessionOf(appContext, acc) }
                    `in`.devh.mail.feature.drive.DriveHost(session = session, onBack = { navController.popBackStack() }, startFolder = entry.arguments?.getString("folder"))
                }
            }
            composable(
                route = Screen.Forms.route,
                arguments = listOf(navArgument("form") { type = NavType.StringType; nullable = true; defaultValue = null })
            ) { entry ->
                val account by authManager.activeAccountFlow.collectAsState(initial = authManager.currentUser)
                val acc = account
                if (acc != null) {
                    val session = remember(acc.id) { devhSessionOf(appContext, acc) }
                    `in`.devh.mail.feature.forms.FormsHost(session = session, onBack = { navController.popBackStack() }, initialFormId = entry.arguments?.getString("form"))
                }
            }
            composable(
                route = Screen.Calendar.route,
                arguments = listOf(navArgument("event") { type = NavType.StringType; nullable = true; defaultValue = null })
            ) { entry ->
                val account by authManager.activeAccountFlow.collectAsState(initial = authManager.currentUser)
                val acc = account
                val ctx = LocalContext.current
                if (acc != null) {
                    val session = remember(acc.id) { devhSessionOf(appContext, acc) }
                    `in`.devh.mail.feature.calendar.CalendarHost(
                        session = session,
                        startEvent = entry.arguments?.getString("event"),
                        onBack = { navController.popBackStack() },
                        onOpenLink = { url ->
                            if (url.contains("calls.${Brand.DOMAIN}")) navController.navigate(Screen.Calls.createRoute(url)) { launchSingleTop = true }
                            else `in`.devh.mail.ui.design.DevhLinks.open(ctx, url)
                        }
                    )
                }
            }
            composable(
                route = Screen.Docs.route,
                arguments = listOf(
                    navArgument("url") { type = NavType.StringType; nullable = true; defaultValue = null }
                )
            ) { entry ->
                val account by authManager.activeAccountFlow.collectAsState(initial = authManager.currentUser)
                val acc = account
                if (acc != null) {
                    `in`.devh.mail.feature.docs.DocsHost(
                        accountKey = acc.id,
                        credentials = `in`.devh.mail.feature.calls.DevhCredentials {
                            val pw = `in`.devh.mail.security.SecurityUtil.decryptString(acc.refreshToken)
                            if (pw.isNullOrEmpty()) null else acc.email to pw
                        },
                        startLink = entry.arguments?.getString("url"),
                        onBack = { navController.popBackStack() }
                    )
                }
            }
            composable(
                route = Screen.Compose.route,
                arguments = listOf(
                    navArgument("mode") { type = NavType.StringType; defaultValue = "NEW" },
                    navArgument("to") { type = NavType.StringType; defaultValue = "" },
                    navArgument("subject") { type = NavType.StringType; defaultValue = "" },
                    navArgument("threadId") { type = NavType.StringType; defaultValue = "" },
                    navArgument("messageId") { type = NavType.StringType; defaultValue = "" },
                    navArgument("scheduledId") { type = NavType.StringType; defaultValue = "" },
                    navArgument("unified") { type = NavType.BoolType; defaultValue = false },
                    navArgument("accountId") { type = NavType.StringType; defaultValue = "" }
                ),
                deepLinks = listOf(
                    androidx.navigation.navDeepLink { action = Intent.ACTION_SEND; mimeType = "*/*" },
                    androidx.navigation.navDeepLink { action = Intent.ACTION_SEND_MULTIPLE; mimeType = "*/*" },
                    androidx.navigation.navDeepLink { action = Intent.ACTION_SENDTO; uriPattern = "mailto:.*" },
                    androidx.navigation.navDeepLink { action = Intent.ACTION_VIEW; uriPattern = "mailto:.*" }
                )
            ) { backStackEntry ->
                val vm: ComposeViewModel = hiltViewModel()
                val context = LocalContext.current
                LaunchedEffect(Unit) {
                    val intent = backStackEntry.arguments?.getParcelable(androidx.navigation.NavController.KEY_DEEP_LINK_INTENT) as? Intent
                    if (intent != null) applyComposeIntent(intent, context, vm)
                }
                ComposeScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onSent = { navController.popBackStack() }
                )
            }
            composable(Screen.Search.route, arguments = listOf(navArgument("q") { type = NavType.StringType; nullable = true; defaultValue = null })) { entry ->
                val acc by authManager.activeAccountFlow.collectAsState(initial = authManager.currentUser)
                val a = acc
                val ctx = LocalContext.current
                val searchScope = androidx.compose.runtime.rememberCoroutineScope()
                if (a != null) {
                    val session = remember(a.id) { devhSessionOf(appContext, a) }
                    `in`.devh.mail.ui.search.UnifiedSearchScreen(
                        session = session,
                        initialQuery = entry.arguments?.getString("q").orEmpty(),
                        onBack = { navController.popBackStack() },
                        onOpen = { h -> searchScope.launch { openUnifiedHit(h, a, ctx, navController, emailRepository) } },
                    )
                }
            }
            composable(Screen.Scheduled.route) {
                val vm: ScheduledMessagesViewModel = hiltViewModel()
                val appSettings by settingsDataStore.settingsFlow.collectAsState()
                ScheduledMessagesScreen(
                    viewModel = vm,
                    use24HourTime = appSettings.use24HourTime,
                    onBack = { navController.popBackStack() },
                    onCompose = {
                        navController.navigate(Screen.Compose.createRoute())
                    },
                    onEdit = { scheduled ->
                        navController.navigate(
                            Screen.Compose.createRoute(
                                to = scheduled.to,
                                subject = scheduled.subject,
                                scheduledId = scheduled.id,
                                accountId = scheduled.accountId
                            )
                        )
                    }
                )
            }
            composable(
                route = Screen.AttachmentViewer.route,
                arguments = listOf(
                    navArgument("accountId") { type = NavType.StringType },
                    navArgument("messageId") { type = NavType.StringType },
                    navArgument("attachmentId") { type = NavType.StringType },
                    navArgument("mimeType") { type = NavType.StringType; defaultValue = "application/octet-stream" },
                    navArgument("name") { type = NavType.StringType; defaultValue = "attachment" }
                )
            ) {
                AttachmentViewerScreen(
                    onBack = { navController.popBackStack() }
                )
            }
        }
        }
        // The call, over every screen: full screen, or a small window while you use the app.
        `in`.devh.mail.feature.calls.CallOverlay(onOpenChat = { conv -> navController.navigate(Screen.Chat.createRoute(conv)) { launchSingleTop = true } })
    }
}

/** Takes a unified search result to its app. */
private suspend fun openUnifiedHit(
    h: `in`.devh.mail.ui.search.UnifiedHit,
    acc: `in`.devh.mail.core.data.auth.UserProfile,
    context: android.content.Context,
    nav: androidx.navigation.NavHostController,
    emailRepository: EmailRepository,
) {
    val r = h.raw
    when (h.app) {
        "mail" -> {
            val mid = r.optString("message_id").takeIf { it.isNotBlank() && it != "null" }
            var thread = mid?.let { emailRepository.findThreadIdByMessageId(it, acc.id) }
            if (thread == null && mid != null) {
                // Not on the phone yet (older mail): fetch it from its folder, then open it.
                val box = r.optString("mailbox").lowercase()
                val tab = when {
                    r.optBoolean("trash") || box.startsWith("trash") -> `in`.devh.mail.model.InboxTab.TRASH
                    box.startsWith("sent") -> `in`.devh.mail.model.InboxTab.SENT
                    box.startsWith("archive") -> `in`.devh.mail.model.InboxTab.ARCHIVED
                    box.startsWith("draft") -> `in`.devh.mail.model.InboxTab.DRAFTS
                    else -> `in`.devh.mail.model.InboxTab.INBOX
                }
                val subject = r.optString("subject").trim()
                if (subject.isNotEmpty()) emailRepository.refreshInbox(tab, query = subject, accountId = acc.id)
                thread = emailRepository.findThreadIdByMessageId(mid, acc.id)
            }
            if (thread != null) nav.navigate(Screen.ThreadDetail.createRoute(acc.id, thread)) { launchSingleTop = true }
            else android.widget.Toast.makeText(context, "Couldn't open that message", android.widget.Toast.LENGTH_SHORT).show()
        }
        "chat" -> nav.navigate(Screen.Chat.createRoute(r.optString("conv"))) { launchSingleTop = true }
        "drive" -> {
            val folder = if (r.optString("kind") == "folder") h.id else r.optString("parent").takeIf { it.isNotBlank() && it != "null" }
            nav.popBackStack(Screen.Drive.route, inclusive = true)
            nav.navigate(Screen.Drive.createRoute(folder)) { launchSingleTop = true }
        }
        "docs" -> nav.navigate(Screen.Docs.createRoute("https://docs.${Brand.DOMAIN}/p/${h.id}")) { launchSingleTop = true }
        "calendar" -> {
            nav.popBackStack(Screen.Calendar.route, inclusive = true)
            nav.navigate(Screen.Calendar.createRoute(h.id)) { launchSingleTop = true }
        }
        "calls" -> r.optString("code").takeIf { it.isNotBlank() }?.let { code ->
            nav.navigate(Screen.Calls.createRoute("https://calls.${Brand.DOMAIN}/c/$code")) { launchSingleTop = true }
        } ?: `in`.devh.mail.ui.design.DevhLinks.open(context, h.url)
        else -> `in`.devh.mail.ui.design.DevhLinks.open(context, h.url)
    }
}

private fun devhSessionOf(context: android.content.Context, acc: `in`.devh.mail.core.data.auth.UserProfile) =
    `in`.devh.mail.feature.calls.DevhSession.of(context, acc.id) {
        val pw = `in`.devh.mail.security.SecurityUtil.decryptString(acc.refreshToken)
        if (pw.isNullOrEmpty()) null else acc.email to pw
    }

/**
 * Reads display name, size and mime type for a shared content URI.
 */
private fun readSharedAttachment(context: Context, uri: Uri): EmailAttachment {
    val resolver = context.contentResolver
    var name = "attachment"
    var size = 0L
    val mime = resolver.getType(uri) ?: "application/octet-stream"
    resolver.query(uri, null, null, null, null)?.use { c ->
        if (c.moveToFirst()) {
            val nameIndex = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIndex = c.getColumnIndex(OpenableColumns.SIZE)
            if (nameIndex != -1) name = c.getString(nameIndex) ?: name
            if (sizeIndex != -1) size = c.getLong(sizeIndex)
        }
    }
    return EmailAttachment(uri, name, size, mime)
}

/**
 * Populates the compose screen from a share-sheet / mailto deep link intent.
 */
private fun applyComposeIntent(intent: Intent, context: Context, vm: ComposeViewModel) {
    val action = intent.action
    if (action == Intent.ACTION_SENDTO || action == Intent.ACTION_VIEW) {
        intent.data?.takeIf { it.scheme.equals("mailto", ignoreCase = true) }?.let { uri ->
            uri.schemeSpecificPart?.let { ssp ->
                val parts = ssp.split("?", limit = 2)
                vm.updateTo(parts[0])
                if (parts.size > 1) {
                    val query = parts[1]
                    val params = query.split("&").associate {
                        val kv = it.split("=", limit = 2)
                        kv[0] to kv.getOrElse(1) { "" }
                    }
                    params["subject"]?.let { vm.updateSubject(android.net.Uri.decode(it)) }
                    params["body"]?.let { vm.updateBody(android.net.Uri.decode(it)) }
                }
            }
        }
    }
    intent.getStringExtra(Intent.EXTRA_EMAIL)?.let { vm.updateTo(it) }
    intent.getStringArrayExtra(Intent.EXTRA_EMAIL)?.firstOrNull()?.let { vm.updateTo(it) }
    intent.getStringExtra(Intent.EXTRA_SUBJECT)?.let { vm.updateSubject(it) }
    intent.getStringExtra(Intent.EXTRA_TEXT)?.let { vm.updateBody(it) }

    val streamUris = if (action == Intent.ACTION_SEND_MULTIPLE) {
        intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
    } else {
        listOfNotNull(intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
    }
    streamUris.forEach { vm.addAttachment(readSharedAttachment(context, it)) }
}

/** (accountId, threadId) for a notification tap, or null to stay on the inbox. */
private suspend fun resolveMailLink(
    link: `in`.devh.mail.core.data.push.MailDeepLinks.Target,
    authManager: AuthManager,
    emailRepository: EmailRepository
): Pair<String, String>? {
    val accounts = authManager.getAccounts()
    val account = accounts.firstOrNull { it.id == link.accountId }
        ?: accounts.firstOrNull { link.email != null && it.email.equals(link.email, ignoreCase = true) }
        ?: return null
    link.threadId?.let { return account.id to it }
    // A push names the message by its Message-ID; null if it has not synced yet (stay on the inbox).
    val messageId = link.messageId ?: return null
    return emailRepository.findThreadIdByMessageId(messageId, account.id)?.let { account.id to it }
}
