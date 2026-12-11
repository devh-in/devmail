package `in`.devh.mail

import android.os.Bundle
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity as LocalDensityComposable
import androidx.compose.ui.unit.Density
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import `in`.devh.mail.core.data.auth.AccountManager
import `in`.devh.mail.core.data.auth.AuthManager
import `in`.devh.mail.core.data.push.MailDeepLinks
import `in`.devh.mail.core.data.repository.EmailRepository
import `in`.devh.mail.core.data.repository.dismissSyncCompletionNotifications
import `in`.devh.mail.core.data.settings.FontScale
import `in`.devh.mail.core.data.settings.SettingsDataStore
import `in`.devh.mail.core.data.settings.SyncFrequency
import `in`.devh.mail.ui.navigation.NavGraph
import `in`.devh.mail.ui.theme.DevmailTheme
import `in`.devh.mail.theme.toConfig
import `in`.devh.mail.core.data.worker.EmailSyncWorker
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var authManager: AuthManager
    @Inject lateinit var emailRepository: EmailRepository
    @Inject lateinit var settingsDataStore: SettingsDataStore
    @Inject lateinit var accountManager: AccountManager
    @Inject lateinit var themeStore: `in`.devh.mail.core.data.settings.ThemeStore


    private fun handleCallLink(i: android.content.Intent?) {
        handleCallIntent(i)
        val url = i?.data?.toString()
        if (i?.action == android.content.Intent.ACTION_VIEW && `in`.devh.mail.feature.calls.CallDeepLinks.isCallLink(url)) {
            `in`.devh.mail.feature.calls.CallDeepLinks.pending.value = url
        }
        if (i?.action == android.content.Intent.ACTION_VIEW) `in`.devh.mail.feature.forms.FormsDeepLinks.targetOf(url)?.let {
            `in`.devh.mail.feature.forms.FormsDeepLinks.pending.value = it
        }
        if (i?.action == android.content.Intent.ACTION_VIEW) `in`.devh.mail.feature.calendar.CalDeepLinks.targetOf(url)?.let {
            `in`.devh.mail.feature.calendar.CalDeepLinks.pending.value = it
        }
        if (i?.action == android.content.Intent.ACTION_VIEW) `in`.devh.mail.feature.drive.DriveDeepLinks.targetOf(url)?.let {
            `in`.devh.mail.feature.drive.DriveDeepLinks.pending.value = it
        }
        if (i?.action == android.content.Intent.ACTION_VIEW) `in`.devh.mail.feature.chat.ChatLinks.convOf(url)?.let {
            `in`.devh.mail.feature.chat.ChatState.pendingOpen.value = it
        }
        if (i?.action == android.content.Intent.ACTION_VIEW && `in`.devh.mail.feature.docs.DocsDeepLinks.isDocsLink(url)) {
            `in`.devh.mail.feature.docs.DocsDeepLinks.pending.value = url
        }
        if (i?.action == android.content.Intent.ACTION_VIEW && `in`.devh.mail.feature.profile.ProfileDeepLinks.isProfileLink(url)) {
            `in`.devh.mail.feature.profile.ProfileDeepLinks.pending.value = true
        }
    }

    /** Answering a ring, calling back from a missed call, or opening a chat from a notification. */
    private fun handleCallIntent(i: android.content.Intent?) {
        val P = `in`.devh.mail.push.IncomingCalls
        val calls = `in`.devh.mail.feature.calls.CallManager
        i?.getStringExtra(P.EXTRA_TAG)?.let { `in`.devh.mail.push.PushNotifications.dismiss(this, it) }
        // Reopening from recents redelivers the old intent: don't answer or place that call again.
        if (i != null && i.flags and android.content.Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        when (i?.action) {
            P.ACTION_ANSWER -> {
                val code = i.getStringExtra(P.EXTRA_CODE) ?: return
                calls.request(`in`.devh.mail.feature.calls.JoinRequest(code = code, title = i.getStringExtra(P.EXTRA_TITLE).orEmpty(),
                    video = i.getBooleanExtra(P.EXTRA_VIDEO, false), account = i.getStringExtra(P.EXTRA_ACCOUNT), ring = i.getStringExtra(P.EXTRA_RING)))
            }
            P.ACTION_CALL_CHAT -> {
                val conv = i.getStringExtra(P.EXTRA_CONV) ?: return
                calls.request(`in`.devh.mail.feature.calls.JoinRequest(code = "", video = i.getBooleanExtra(P.EXTRA_VIDEO, false), account = i.getStringExtra(P.EXTRA_ACCOUNT), chatConv = conv))
            }
            P.ACTION_OPEN_CHAT -> i.getStringExtra(P.EXTRA_CONV)?.let { `in`.devh.mail.feature.chat.ChatState.pendingOpen.value = it }
            else -> return
        }
        // handled: don't run it again after a configuration change
        i.action = null
    }

    /** Notification tap: open the thread it names (see [MailDeepLinks]). */
    private fun handleMailLink(i: android.content.Intent?) {
        MailDeepLinks.fromIntent(i)?.let { MailDeepLinks.pending.value = it }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleCallLink(intent)
        handleMailLink(intent)
    }

    /** Leaving the app during a call keeps it on screen in a small window. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        enterCallPip()
    }

    private fun enterCallPip() {
        if (!`in`.devh.mail.feature.calls.CallManager.isInCall) return
        runCatching {
            enterPictureInPictureMode(
                android.app.PictureInPictureParams.Builder().setAspectRatio(android.util.Rational(9, 16)).build()
            )
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        `in`.devh.mail.feature.calls.CallManager.inPip.value = isInPictureInPictureMode
    }

    /** Tracks whether content is ready for the SplashScreen transition. */
    @Volatile
    var isContentReady: Boolean = false
        private set

    private val requestPermissionLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            android.util.Log.d("MainActivity", "Notification permission granted")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        if (CrashHandler.getLastError(this) != null) {
            startActivity(android.content.Intent(this, CrashActivity::class.java))
            finish()
            return
        }
        // Request notification permission on Android 13+ for body backfill and sync progress
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        handleCallLink(intent)
        if (savedInstanceState == null) handleMailLink(intent)
        splashScreen.setKeepOnScreenCondition {
            // Keep splash visible until content is ready
            !isContentReady
        }
        enableEdgeToEdge()
        setContent {
            val settings by settingsDataStore.settingsFlow.collectAsState()
            // The active account's theme; null until read, which keeps the splash up.
            val theme = themeStore.active.collectAsState().value ?: return@setContent
            val fontScaleMultiplier = when (settings.fontScale) {
                FontScale.EXTRA_SMALL -> 0.8f
                FontScale.SMALL       -> 0.9f
                FontScale.DEFAULT     -> 1.0f
                FontScale.LARGE       -> 1.15f
                FontScale.EXTRA_LARGE -> 1.3f
            }
            val density = LocalDensityComposable.current
            androidx.compose.runtime.CompositionLocalProvider(
                LocalDensityComposable provides Density(
                    density = density.density,
                    fontScale = density.fontScale * fontScaleMultiplier
                )
            ) {
                DevmailTheme(theme.toConfig(settings.useSystemFont)) {
                    // Status / nav bar icons follow the app's light or dark, not the system's.
                    val lightBars = !`in`.devh.mail.ui.design.LocalDesignDark.current
                    val view = androidx.compose.ui.platform.LocalView.current
                    androidx.compose.runtime.SideEffect {
                        androidx.core.view.WindowCompat.getInsetsController(window, view).apply {
                            isAppearanceLightStatusBars = lightBars
                            isAppearanceLightNavigationBars = lightBars
                        }
                    }
                    Box(modifier = Modifier.fillMaxSize()) {
                        NavGraph(
                            authManager = authManager,
                            emailRepository = emailRepository,
                            settingsDataStore = settingsDataStore,
                            onContentReady = { isContentReady = true }
                        )
                    }
                }
            // Re-schedule background sync whenever sync frequency changes
            LaunchedEffect(settings.syncFrequency) {
                scheduleBackgroundSync(settings.syncFrequency)
            }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        dismissSyncCompletionNotifications(this)
        CoroutineScope(Dispatchers.IO).launch {
            accountManager.setLastActiveTime(System.currentTimeMillis())
        }
    }


    override fun onStart() {
        super.onStart()
        `in`.devh.mail.feature.chat.ChatStore.setForeground(true)
    }

    override fun onStop() {
        super.onStop()
        `in`.devh.mail.feature.chat.ChatStore.setForeground(false)
        scheduleAdaptiveSync()
    }

    private fun scheduleAdaptiveSync() {
        val workRequest = OneTimeWorkRequestBuilder<EmailSyncWorker>()
            .setInitialDelay(1, TimeUnit.MINUTES)
            .setInputData(
                androidx.work.workDataOf(EmailSyncWorker.KEY_CONTINUE_ADAPTIVE_SYNC to true)
            )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        WorkManager.getInstance(this).enqueueUniqueWork(
            "adaptive_email_sync",
            ExistingWorkPolicy.REPLACE,
            workRequest
        )
    }

    private fun scheduleBackgroundSync(frequency: SyncFrequency) {
        val intervalMinutes = when (frequency) {
            SyncFrequency.MIN_15 -> 15L
            SyncFrequency.MIN_30 -> 30L
            SyncFrequency.HOUR_1 -> 60L
            SyncFrequency.MANUAL -> {
                // Manual: no frequent background checks, but keep a quiet 6h
                // safety-net sync so accounts never go fully stale (GitHub builds
                // have no push to fall back on).
                6 * 60L
            }
        }
        val workRequest = PeriodicWorkRequestBuilder<EmailSyncWorker>(
            intervalMinutes, TimeUnit.MINUTES
        )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "EmailSyncWork",
            ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
            workRequest
        )
        WorkManager.getInstance(this).cancelUniqueWork("GraphSubscriptionRenewalWork")
    }
    
}
