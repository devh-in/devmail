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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import `in`.devh.mail.ui.theme.cornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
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
) {
    var currentSection by remember { mutableStateOf<SettingsSection?>(null) }
    BackHandler(currentSection != null) { currentSection = null }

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
                onBack = { currentSection = null }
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
                )
            } else {
                DetailScreen(section)
            }
        }
    }
}

// ── HUB SCREEN ───────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsHubScreen(
    viewModel: SettingsViewModel,
    email: String?,
    onSectionClick: (SettingsSection) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToLegal: (String) -> Unit,
    onNavigateToLicensing: () -> Unit = {},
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
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundBackButton(onNavigateBack)
        }
        Text("Settings", style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(top = 8.dp, bottom = 20.dp))

        // Identity panel: the connected mailbox, on ink.
        Surface(shape = cornerShape(28.dp), color = ext.ink, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(56.dp).background(ext.highlight, cornerShape(18.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        email?.firstOrNull()?.uppercase() ?: "D",
                        style = MaterialTheme.typography.headlineSmall,
                        color = ext.onHighlight
                    )
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(email ?: "Devmail", style = MaterialTheme.typography.titleMedium, color = ext.onInk, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).background(ext.highlight, androidx.compose.foundation.shape.CircleShape))
                        Spacer(Modifier.width(8.dp))
                        Text("Connected to mail.devh.in", style = MaterialTheme.typography.labelMedium, color = ext.onInk.copy(alpha = 0.7f))
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        Text("PREFERENCES", style = MaterialTheme.typography.labelSmall, color = ext.onSurfaceMuted,
            letterSpacing = androidx.compose.ui.unit.TextUnit(1.4f, androidx.compose.ui.unit.TextUnitType.Sp),
            modifier = Modifier.padding(start = 4.dp, bottom = 12.dp))

        // Bento grid: two columns of square-ish tiles; the first tile spans the full width.
        sections.chunked(2).forEachIndexed { rowIndex, pair ->
            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEachIndexed { i, section ->
                    SectionTile(
                        icon = section.icon,
                        title = section.title,
                        subtitle = section.subtitle,
                        emphasized = rowIndex == 0 && i == 0,
                        onClick = { onSectionClick(section) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        Spacer(Modifier.height(8.dp))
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
        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp), contentAlignment = Alignment.Center) {
            Text(
                "Devmail  \u00B7  mail.devh.in",
                style = MaterialTheme.typography.labelMedium,
                color = ext.onSurfaceMuted
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DeveloperSettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
) {
    val settings by viewModel.settings.collectAsState()
    val context = LocalContext.current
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
private fun SectionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    emphasized: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = MonoSpring.bouncy(),
        label = "tileScale"
    )
    val ext = `in`.devh.mail.ui.theme.DevmailTheme.extendedColors
    val container = if (emphasized) ext.highlight else MaterialTheme.colorScheme.surfaceContainerLowest
    val content = if (emphasized) ext.onHighlight else MaterialTheme.colorScheme.onSurface
    val sub = if (emphasized) ext.onHighlight.copy(alpha = 0.72f) else ext.onSurfaceMuted
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = cornerShape(24.dp),
        color = container,
        border = if (emphasized) null else androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.heightIn(min = 156.dp).graphicsLayer(scaleX = scale, scaleY = scale)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Box(
                Modifier.size(44.dp).background(if (emphasized) ext.onHighlight.copy(alpha = 0.10f) else MaterialTheme.colorScheme.secondaryContainer, cornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) { Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(24.dp)) }
            Spacer(Modifier.height(20.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = content)
                Spacer(Modifier.height(4.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = sub, maxLines = 3)
            }
        }
    }
}
