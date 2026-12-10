package `in`.devh.mail.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.material3.toShape
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import `in`.devh.mail.ui.theme.cornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.devh.mail.ui.theme.MonoSpring
import `in`.devh.mail.ui.theme.MonoTween
import androidx.compose.ui.platform.LocalContext
import `in`.devh.mail.feature.settings.BuildConfig

enum class SettingsSection(val icon: ImageVector, val title: String, val subtitle: String) {
    ACCOUNTS(Icons.Rounded.ManageAccounts, "Accounts", "Your mailbox and server connection"),
    APPEARANCE(Icons.Rounded.Palette, "Appearance", "Theme, font size, colors"),
    INBOX(Icons.Rounded.Inbox, "Inbox & navigation", "Threading, grouping and swipe actions"),
    READING(Icons.Rounded.MenuBook, "Reading & privacy", "Inline images, attachments, remote images"),
    COMPOSE(Icons.AutoMirrored.Rounded.Send, "Compose", "Reply defaults, confirm send, undo send"),
    NOTIFICATIONS(Icons.Rounded.Notifications, "Notifications", "Alerts & sync"),
    DEVELOPER(Icons.Rounded.DeveloperMode, "Developer", "Developer mode & debug tools")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    authManager: `in`.devh.mail.core.data.auth.AuthManager,
    onNavigateBack: () -> Unit,
    onNavigateToLegal: (String) -> Unit,
    onOpenProfile: () -> Unit = {},
    initialSection: String? = null,
) {
    // Opened straight at a section (the drawer's Appearance): backing out of it leaves Settings.
    val direct = remember { initialSection?.let { n -> SettingsSection.entries.firstOrNull { it.name.equals(n, true) } } }
    var currentSection by remember { mutableStateOf<SettingsSection?>(direct) }
    BackHandler(currentSection != null) { if (direct != null && currentSection == direct) onNavigateBack() else currentSection = null }

    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val isTablet = configuration.screenWidthDp >= 600

    val DetailScreen: @Composable (SettingsSection) -> Unit = { section ->
        when (section) {
            SettingsSection.ACCOUNTS -> AccountsSettingsScreen(
                authManager = authManager,
                onBack = { currentSection = null }
            )
            SettingsSection.APPEARANCE -> AppearanceSettingsScreen(
                viewModel = viewModel,
                onBack = { if (direct == SettingsSection.APPEARANCE) onNavigateBack() else currentSection = null }
            )
            SettingsSection.INBOX -> InboxSettingsScreen(
                viewModel = viewModel,
                onBack = { currentSection = null }
            )
            SettingsSection.READING -> ReadingSettingsScreen(
                viewModel = viewModel,
                onBack = { currentSection = null }
            )
            SettingsSection.COMPOSE -> ComposeSettingsScreen(
                viewModel = viewModel,
                onBack = { currentSection = null }
            )
            SettingsSection.DEVELOPER -> DeveloperSettingsScreen(
                authManager = authManager,
                viewModel = viewModel,
                onBack = { currentSection = null }
            )
            SettingsSection.NOTIFICATIONS -> NotificationSettingsScreen(
                authManager = authManager,
                viewModel = viewModel,
                onBack = { currentSection = null }
            )
        }
    }

    if (isTablet) {
        androidx.compose.foundation.layout.Row(
            modifier = androidx.compose.ui.Modifier.fillMaxSize()
        ) {
            androidx.compose.foundation.layout.Box(modifier = androidx.compose.ui.Modifier.weight(0.4f)) {
                SettingsHubScreen(
                    viewModel = viewModel,
                    email = authManager.currentUser?.email,
                    onSectionClick = { currentSection = it },
                    onNavigateBack = onNavigateBack,
                    onNavigateToLegal = onNavigateToLegal,
                    onOpenProfile = onOpenProfile,
                )
            }
            androidx.compose.material3.VerticalDivider(
                color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant,
                thickness = 1.dp
            )
            androidx.compose.foundation.layout.Box(modifier = androidx.compose.ui.Modifier.weight(0.6f)) {
                AnimatedContent(
                    targetState = currentSection,
                    transitionSpec = {
                        (androidx.compose.animation.fadeIn(animationSpec = androidx.compose.animation.core.tween(220)))
                            .togetherWith(androidx.compose.animation.fadeOut(animationSpec = androidx.compose.animation.core.tween(180)))
                    },
                    label = "settingsTabletDetail"
                ) { section ->
                    if (section == null) {
                        androidx.compose.foundation.layout.Box(
                            modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                            contentAlignment = androidx.compose.ui.Alignment.Center
                        ) {
                            androidx.compose.foundation.layout.Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                                androidx.compose.material3.Icon(
                                    imageVector = androidx.compose.material.icons.Icons.Rounded.Settings,
                                    contentDescription = null,
                                    modifier = androidx.compose.ui.Modifier.size(64.dp),
                                    tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                )
                                androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.size(16.dp))
                                androidx.compose.material3.Text(
                                    text = "Select a setting to view",
                                    style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                )
                            }
                        }
                    } else {
                        DetailScreen(section)
                    }
                }
            }
        }
    } else {
        AnimatedContent(
            targetState = currentSection,
            transitionSpec = {
                val isDrill = targetState != null
                if (isDrill) {
                    (slideInHorizontally { width -> width } + fadeIn(animationSpec = MonoTween.fadeIn))
                        .togetherWith(slideOutHorizontally { width -> -width / 4 } + fadeOut(animationSpec = MonoTween.fadeOut))
                } else {
                    (slideInHorizontally { width -> -width / 4 } + fadeIn(animationSpec = MonoTween.fadeIn))
                        .togetherWith(slideOutHorizontally { width -> width } + fadeOut(animationSpec = MonoTween.fadeOut))
                }
            },
            label = "settingsNav"
        ) { section ->
            if (section == null) {
                SettingsHubScreen(
                    viewModel = viewModel,
                    email = authManager.currentUser?.email,
                    onSectionClick = { currentSection = it },
                    onNavigateBack = onNavigateBack,
                    onNavigateToLegal = onNavigateToLegal,
                    onOpenProfile = onOpenProfile,
                )
            } else {
                DetailScreen(section)
            }
        }
    }
}

// ── HUB SCREEN ───────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SettingsHubScreen(
    viewModel: SettingsViewModel,
    email: String?,
    onSectionClick: (SettingsSection) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToLegal: (String) -> Unit,
    onNavigateToLicensing: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val buildTypeName = if (`in`.devh.mail.feature.settings.BuildConfig.DEBUG) "Debug" else "Release"
    val versionName = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.0"
        } catch (_: Exception) { "1.0.0" }
    }
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    val settings by viewModel.settings.collectAsState()
    var devTapCount by remember { mutableIntStateOf(0) }
    val ext = `in`.devh.mail.ui.theme.DevmailTheme.extendedColors
    val sections = SettingsSection.entries.filter { it != SettingsSection.DEVELOPER || settings.isDeveloperMode }
    ScrollableSettingsScaffold(title = "Settings", onBack = onNavigateBack) {
        // The account's devh profile (name, picture, signed-in devices).
        SettingsCard {
            SectionRow(Icons.Rounded.AccountCircle, "Profile", email?.let { (`in`.devh.mail.ui.design.DevhProfiles.nameFor(it)?.plus(" · ") ?: "") + it } ?: "", onOpenProfile)
        }
        // One list, standard rows: icon, title, supporting text, chevron.
        SettingsCard {
            sections.forEachIndexed { i, section ->
                if (i > 0) CardDivider()
                SectionRow(section.icon, section.title, "") { onSectionClick(section) }
            }
        }

        SettingsCard {
            InfoRow(
                icon = Icons.Rounded.Info,
                title = "Version",
                value = "$versionName ($buildTypeName)",
                onClick = {
                    if (!settings.isDeveloperMode) {
                        devTapCount++
                        if (devTapCount >= 3) {
                            viewModel.setDeveloperMode(true)
                            devTapCount = 0
                            android.widget.Toast.makeText(context, "Developer Mode unlocked!", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DeveloperSettingsScreen(
    authManager: `in`.devh.mail.core.data.auth.AuthManager,
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
) {
    val settings by viewModel.settings.collectAsState()
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    ScrollableSettingsScaffold(
        title = "Developer",
        onBack = onBack
    ) {
        SettingsCard {
            SettingsToggleRow(
                icon = Icons.Rounded.BugReport,
                title = "Developer Mode",
                subtitle = "Enable share options for raw HTML/MD/plain text email body",
                checked = settings.isDeveloperMode,
                onCheckedChange = { viewModel.setDeveloperMode(it) }
            )
        }
        Spacer(Modifier.height(8.dp))
        SettingsCard {
            SettingsActionRow(
                icon = Icons.Rounded.NotificationsActive,
                title = "Send test notification",
                subtitle = "Preview the actions above",
                onClick = {
                    context.sendBroadcast(
                        android.content.Intent(context, `in`.devh.mail.core.data.worker.NotificationActionReceiver::class.java).apply {
                            action = `in`.devh.mail.core.data.worker.NotificationActionReceiver.ACTION_TEST_NOTIFICATION
                        }
                    )
                }
            )
            CardDivider()
            SettingsActionRow(
                icon = Icons.Rounded.ContentCopy,
                title = "Copy FCM token",
                subtitle = "This device's push token",
                onClick = {
                    scope.launch {
                        authManager.pushTokenOrError()
                            .onSuccess { token ->
                                val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
                                clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("FCM token", token))
                                android.widget.Toast.makeText(context, "FCM token copied", android.widget.Toast.LENGTH_SHORT).show()
                            }
                            .onFailure { e ->
                                android.widget.Toast.makeText(context, "No FCM token: ${e.message ?: e.javaClass.simpleName}", android.widget.Toast.LENGTH_LONG).show()
                            }
                    }
                }
            )
        }
        Spacer(Modifier.height(8.dp))
        if (BuildConfig.DEBUG) {
            SettingsCard {
                // Preview Welcome button (dev only)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = {
                            viewModel.resetWelcomePrompt()
                            android.widget.Toast.makeText(
                                context,
                                "Welcome prompt will show on next app launch",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        })
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Preview,
                        contentDescription = "Preview Welcome",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Preview Welcome",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            "Reset welcome prompt and show modal on next app launch",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                CardDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = {
                            throw RuntimeException("Intentional crash for testing purposes")
                        })
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Warning,
                        contentDescription = "Test Crash",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Test App Crash",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            "Intentionally crash the app to verify crash handler",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = `in`.devh.mail.ui.theme.DevmailTheme.extendedColors.onSurfaceMuted)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(20.dp))
    }
}
