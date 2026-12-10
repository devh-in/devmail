@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package `in`.devh.mail.feature.settings

import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ShortText
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import `in`.devh.mail.core.data.settings.ThemeMode
import androidx.compose.ui.unit.dp
import androidx.compose.material3.SegmentedButton
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.sp
import `in`.devh.mail.ui.design.jiggle
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppearanceSettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val settings by viewModel.settings.collectAsState()
    val theme = viewModel.theme.collectAsState().value ?: `in`.devh.mail.core.data.settings.ThemePrefs()
    ScrollableSettingsScaffold(
        title = "Appearance",
        onBack = onBack
    ) {
        val material = !theme.shell
        ThemeLabel("Style")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StylePreview(shell = false, selected = material, Modifier.weight(1f)) { viewModel.setThemeStyle("material") }
            StylePreview(shell = true, selected = !material, Modifier.weight(1f)) { viewModel.setThemeStyle("shell") }
        }
        Text(
            if (material) "Material 3 Expressive. Saved to your devh profile, per account." else "Black and white, like a terminal. Saved to your devh profile, per account.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp)
        )
        ThemeLabel(if (material) "Material" else "Shell")
        SettingsCard {
            ModeRow(theme.mode) { viewModel.setThemeMode(it) }
            if (material) {
                CardDivider()
                SettingsToggleRow(
                    icon = Icons.Rounded.Contrast,
                    title = "AMOLED black",
                    subtitle = if (theme.mode == "light") "Applies in dark mode" else "Pure black backgrounds in dark mode",
                    checked = theme.amoled,
                    onCheckedChange = { viewModel.setAmoled(it) },
                    enabled = theme.mode != "light",
                )
                val canMonet = android.os.Build.VERSION.SDK_INT >= 31
                CardDivider()
                SettingsToggleRow(
                    icon = Icons.Rounded.Wallpaper,
                    title = "Wallpaper colours",
                    subtitle = if (canMonet) "Take colours from your wallpaper (Monet). Turn off to pick a colour" else "Needs Android 12 or newer",
                    checked = theme.dynamic && canMonet,
                    onCheckedChange = { viewModel.setDynamicColor(it) },
                    enabled = canMonet,
                )
                CardDivider()
                SeedPicker(theme.seed, enabled = !(theme.dynamic && canMonet)) { viewModel.setSeed(it) }
                CardDivider()
                SettingsToggleRow(
                    icon = Icons.Rounded.BlurOn,
                    title = "Liquid glass bar",
                    subtitle = if (android.os.Build.VERSION.SDK_INT >= 33) "A floating glass pill for Mail, Chat and Meet that bends what's behind it"
                        else "A floating frosted pill for Mail, Chat and Meet (full glass needs Android 13)",
                    checked = theme.glass,
                    onCheckedChange = { viewModel.setGlass(it) },
                )
                if (theme.glass) {
                    androidx.compose.foundation.layout.Row(
                        androidx.compose.ui.Modifier.fillMaxWidth().padding(start = 72.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
                    ) {
                        androidx.compose.material3.SingleChoiceSegmentedButtonRow(androidx.compose.ui.Modifier.fillMaxWidth()) {
                            listOf("devh" to "devh", "nova" to "Nova").forEachIndexed { i, (key, label) ->
                                SegmentedButton(
                                    selected = theme.glassStyle == key,
                                    onClick = { viewModel.setGlassStyle(key) },
                                    shape = androidx.compose.material3.SegmentedButtonDefaults.itemShape(i, 2),
                                ) { androidx.compose.material3.Text(label) }
                            }
                        }
                    }
                }
            }
        }
        ThemeLabel("Text and layout")
        SettingsCard {
            FontSizeRow(
                currentScale = settings.fontScale,
                onScaleChanged = { viewModel.setFontScale(it) }
            )
            if (material) {
            CardDivider()
            SettingsToggleRow(
                icon = Icons.Rounded.TextFields,
                title = "System Font",
                subtitle = "Use system font instead of Google Sans",
                checked = settings.useSystemFont,
                onCheckedChange = { viewModel.setUseSystemFont(it) }
            )
            }
            CardDivider()
            EmailColorsRow(
                currentTheme = settings.emailTheme,
                onThemeSelected = { viewModel.setEmailTheme(it) }
            )
            CardDivider()
            val avatarCtx = androidx.compose.ui.platform.LocalContext.current
            val hasAvatar = `in`.devh.mail.ui.design.ProfileAvatar.remember() != null
            val pickAvatar = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
                if (uri != null && !`in`.devh.mail.ui.design.ProfileAvatar.save(avatarCtx, uri)) android.widget.Toast.makeText(avatarCtx, "Couldn't use that image", android.widget.Toast.LENGTH_SHORT).show()
            }
            SettingsActionRow(
                icon = Icons.Rounded.AccountCircle,
                title = "Profile Picture",
                subtitle = if (hasAvatar) "Stored on this device only. Tap to change" else "Shown instead of your initials. Stored on this device only",
                onClick = { pickAvatar.launch("image/*") }
            )
            if (hasAvatar) {
                CardDivider()
                SettingsActionRow(
                    icon = Icons.Rounded.Delete,
                    title = "Remove Profile Picture",
                    subtitle = "Go back to initials",
                    onClick = { `in`.devh.mail.ui.design.ProfileAvatar.clear(avatarCtx) }
                )
            }
            if (material) {
            CardDivider()
            SettingsToggleRow(
                icon = Icons.Rounded.ViewHeadline,
                title = "Compact List",
                subtitle = "Reduce email list spacing",
                checked = settings.compactList,
                onCheckedChange = { viewModel.setCompactList(it) }
            )
            CardDivider()
            SettingsToggleRow(
                icon = Icons.Rounded.ShortText,
                title = "Show Snippet",
                subtitle = "Preview email body text in the list",
                checked = settings.showSnippet,
                onCheckedChange = { viewModel.setShowSnippet(it) }
            )
            CardDivider()
            SettingsToggleRow(
                icon = Icons.Rounded.CheckCircle,
                title = "Mark All Read Button",
                subtitle = "Show mark all as read button in the search bar",
                checked = settings.showMarkAllRead,
                onCheckedChange = { viewModel.setShowMarkAllRead(it) }
            )
            }
            CardDivider()
            SettingsToggleRow(
                icon = Icons.Rounded.Schedule,
                title = "24-Hour Time",
                subtitle = "Show times in 24-hour format (e.g. 15:30)",
                checked = settings.use24HourTime,
                onCheckedChange = { viewModel.setUse24HourTime(it) }
            )
        }
    }
}

@Composable
private fun ThemeLabel(text: String) {
    if (`in`.devh.mail.ui.design.isShell) {
        Text("# ${text.lowercase()}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
    } else {
        Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
    }
}

/** A miniature of each look, drawn with fixed tokens so both are visible whichever is active. */
@Composable
private fun StylePreview(shell: Boolean, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val outer = if (`in`.devh.mail.ui.design.isShell) androidx.compose.ui.graphics.RectangleShape else MaterialTheme.shapes.extraLarge
    Column(
        modifier
            .jiggle(interaction)
            .clip(outer)
            .border(if (selected) 3.dp else 1.dp, if (selected) c.primary else c.outlineVariant, outer)
            .clickable(interaction, indication = androidx.compose.material3.ripple(), onClick = onClick)
            .semantics { this.selected = selected; contentDescription = if (shell) "Shell style" else "Material style" }
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (shell) {
            val ink = androidx.compose.ui.graphics.Color.White
            val bg = androidx.compose.ui.graphics.Color(0xFF0E0E0E)
            val mono = `in`.devh.mail.ui.design.JetBrainsMono
            Column(Modifier.fillMaxWidth().height(116.dp).background(bg).padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("~/inbox", color = ink, fontFamily = mono, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                listOf("* ana   standup", "  bo    invoice", "  cy    lunch?").forEach { Text(it, color = ink.copy(alpha = .75f), fontFamily = mono, fontSize = 10.sp, maxLines = 1) }
                Spacer(Modifier.weight(1f))
                Box(Modifier.fillMaxWidth().background(ink).padding(vertical = 3.dp), contentAlignment = Alignment.Center) { Text(":compose", color = bg, fontFamily = mono, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
            }
        } else {
            Column(Modifier.fillMaxWidth().height(116.dp).clip(MaterialTheme.shapes.large).background(c.surfaceContainer).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Inbox", color = c.onSurface, style = MaterialTheme.typography.titleSmall)
                repeat(2) { i ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(18.dp).clip(`in`.devh.mail.ui.design.DevhShapes.avatar).background(if (i == 0) c.primaryContainer else c.tertiaryContainer))
                        Box(Modifier.padding(start = 6.dp).height(7.dp).fillMaxWidth(if (i == 0) .8f else .55f).clip(CircleShape).background(c.onSurfaceVariant.copy(alpha = .35f)))
                    }
                }
                Spacer(Modifier.weight(1f))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Box(Modifier.size(28.dp).clip(`in`.devh.mail.ui.design.DevhShapes.group).background(c.primaryContainer), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Edit, null, Modifier.size(14.dp), tint = c.onPrimaryContainer)
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = selected, onClick = onClick, modifier = Modifier.size(28.dp))
            Text(if (shell) "Shell" else "Material", style = MaterialTheme.typography.titleSmall, color = c.onSurface)
        }
    }
}

/** System / Light / Dark as a connected expressive button group (`[system] light dark` on Shell). */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ModeRow(mode: String, onMode: (String) -> Unit) {
    val modes = listOf("system" to "System", "light" to "Light", "dark" to "Dark")
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.DarkMode, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
            Text("Light or dark", Modifier.padding(start = 14.dp), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
        }
        Spacer(Modifier.height(10.dp))
        if (`in`.devh.mail.ui.design.isShell) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                modes.forEach { (k, l) ->
                    val on = k == mode
                    Text(if (on) "[${l.lowercase()}]" else " ${l.lowercase()} ", color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (on) FontWeight.ExtraBold else FontWeight.Normal, modifier = Modifier.clickable { onMode(k) }.padding(vertical = 6.dp))
                }
            }
            return
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
            modes.forEachIndexed { i, (k, l) ->
                ToggleButton(
                    checked = k == mode, onCheckedChange = { onMode(k) },
                    modifier = Modifier.weight(1f).semantics { role = androidx.compose.ui.semantics.Role.RadioButton },
                    shapes = when (i) { 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes(); modes.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes(); else -> ButtonGroupDefaults.connectedMiddleButtonShapes() },
                ) {
                    Icon(when (k) { "light" -> Icons.Rounded.LightMode; "dark" -> Icons.Rounded.DarkMode; else -> Icons.Rounded.BrightnessAuto }, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp)); Text(l)
                }
            }
        }
    }
}

/** Preset seeds as cookie swatches, plus a custom hex. Disabled (but visible) while wallpaper colours are on. */
@Composable
private fun SeedPicker(seed: String, enabled: Boolean, onSeed: (String) -> Unit) {
    var custom by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    val presets = `in`.devh.mail.ui.theme.SeedPresets.map { `in`.devh.mail.core.data.settings.ThemePrefs.hexOf(it.toArgb()) }
    val isCustom = presets.none { it.equals(seed, true) }
    Column(Modifier.fillMaxWidth().alpha(if (enabled) 1f else .38f).padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Palette, null, Modifier.size(20.dp), tint = c.primary)
            Column(Modifier.padding(start = 14.dp)) {
                Text("Colour", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = c.onSurface)
                Text(if (enabled) "The whole scheme is generated from this colour" else "Turn off wallpaper colours to pick one", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(12.dp))
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            presets.forEach { hex -> Swatch(androidx.compose.ui.graphics.Color(`in`.devh.mail.core.data.settings.ThemePrefs.parseHex(hex)!!), hex.equals(seed, true), enabled, hex) { onSeed(hex) } }
            Swatch(if (isCustom) androidx.compose.ui.graphics.Color(`in`.devh.mail.core.data.settings.ThemePrefs.parseHex(seed) ?: 0) else c.surfaceContainerHighest, isCustom, enabled, "Custom colour", custom = true) { custom = true }
        }
    }
    if (custom) CustomSeedDialog(seed, onDismiss = { custom = false }) { onSeed(it); custom = false }
}

@Composable
private fun Swatch(color: androidx.compose.ui.graphics.Color, selected: Boolean, enabled: Boolean, label: String, custom: Boolean = false, onClick: () -> Unit) {
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val shell = `in`.devh.mail.ui.design.isShell
    val shape = if (selected) `in`.devh.mail.ui.design.DevhShapes.sunny else `in`.devh.mail.ui.design.DevhShapes.avatar
    val scale by androidx.compose.animation.core.animateFloatAsState(if (selected) 1.12f else 1f, androidx.compose.animation.core.spring(dampingRatio = 0.35f, stiffness = 500f), label = "sw")
    Box(
        Modifier.size(44.dp).graphicsLayer { scaleX = scale; scaleY = scale }
            .jiggle(interaction)
            .clip(shape).background(color)
            .then(if (shell) Modifier.border(1.dp, MaterialTheme.colorScheme.outline) else Modifier)
            .clickable(interaction, androidx.compose.material3.ripple(), enabled = enabled, onClick = onClick)
            .semantics { contentDescription = label; this.selected = selected },
        contentAlignment = Alignment.Center
    ) {
        val on = if (color.luminance() > .45f) androidx.compose.ui.graphics.Color.Black else androidx.compose.ui.graphics.Color.White
        when {
            selected && !custom -> Icon(Icons.Rounded.Check, null, tint = on)
            custom -> Icon(if (selected) Icons.Rounded.Check else Icons.Rounded.Colorize, null, tint = if (selected) on else MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun CustomSeedDialog(seed: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var hex by remember { mutableStateOf(seed.removePrefix("#")) }
    val parsed = `in`.devh.mail.core.data.settings.ThemePrefs.parseHex(hex)
    `in`.devh.mail.ui.design.DevmailAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom colour") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).clip(`in`.devh.mail.ui.design.DevhShapes.avatar).background(parsed?.let { androidx.compose.ui.graphics.Color(it) } ?: MaterialTheme.colorScheme.surfaceContainerHighest))
                    OutlinedTextField(hex, { hex = it.removePrefix("#").take(6) }, Modifier.padding(start = 12.dp), singleLine = true,
                        prefix = { Text("#") }, label = { Text("Hex") }, isError = parsed == null,
                        supportingText = { if (parsed == null) Text("Six hex digits, like 6750a4") })
                }
            }
        },
        confirmButton = { TextButton({ parsed?.let { onPick(`in`.devh.mail.core.data.settings.ThemePrefs.hexOf(it)) } }, enabled = parsed != null) { Text("Use") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ScrollableSettingsScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val design = designOrNull()
    if (design != null) {
        val (ds, dt) = design
        Column(Modifier.fillMaxSize().background(dt.bg)) {
            DesignSettingsHeader(ds, dt, title, onBack)
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 24.dp, top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content
            )
        }
        return
    }
    val scrollBehavior = androidx.compose.material3.TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            androidx.compose.material3.LargeFlexibleTopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = onBack) {
                        Icon(androidx.compose.material.icons.Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}
