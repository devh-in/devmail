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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppearanceSettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val settings by viewModel.settings.collectAsState()
    ScrollableSettingsScaffold(
        title = "Appearance",
        onBack = onBack
    ) {
        SettingsCard {
            val designs = `in`.devh.mail.ui.design.DesignStyle.entries
            val currentDesign = `in`.devh.mail.ui.design.DesignStyle.from(settings.designStyle)
            BottomSheetPickerRow(
                icon = Icons.Rounded.Palette,
                title = "Design",
                currentValue = currentDesign.label,
                options = designs.map { "${it.label}: ${it.blurb}" },
                onSelected = { idx -> viewModel.setDesignStyle(designs[idx].name) }
            )
            CardDivider()
            BottomSheetPickerRow(
                icon = Icons.Rounded.DarkMode,
                title = "Theme (light / dark)",
                currentValue = settings.themeMode.displayName(),
                options = ThemeMode.entries.map { it.displayName() },
                onSelected = { idx -> viewModel.setThemeMode(ThemeMode.entries[idx]) }
            )
            CardDivider()
            MonochromeToggleRow(
                monochrome = settings.monochromeTheme,
                onToggle = { viewModel.setMonochromeTheme(it) }
            )
            if (android.os.Build.VERSION.SDK_INT >= 31 && !settings.monochromeTheme) {
                CardDivider()
                SettingsToggleRow(
                    icon = Icons.Rounded.Palette,
                    title = "Wallpaper colors",
                    subtitle = "Use your phone's dynamic colors instead of the Devmail palette",
                    checked = settings.dynamicColor,
                    onCheckedChange = { viewModel.setDynamicColor(it) }
                )
            }
            CardDivider()
            FontSizeRow(
                currentScale = settings.fontScale,
                onScaleChanged = { viewModel.setFontScale(it) }
            )
            CardDivider()
            SettingsToggleRow(
                icon = Icons.Rounded.TextFields,
                title = "System Font",
                subtitle = "Use system font instead of Google Sans",
                checked = settings.useSystemFont,
                onCheckedChange = { viewModel.setUseSystemFont(it) }
            )
            CardDivider()
            BottomSheetPickerRow(
                icon = Icons.Rounded.RoundedCorner,
                title = "Corner Style",
                currentValue = settings.cornerStyle.name.lowercase().replace("_", " ").replaceFirstChar { it.titlecase() },
                options = `in`.devh.mail.core.data.settings.CornerStyle.entries.map { it.name.lowercase().replace("_", " ").replaceFirstChar { it.titlecase() } },
                onSelected = { idx -> viewModel.setCornerStyle(`in`.devh.mail.core.data.settings.CornerStyle.entries[idx]) }
            )
            CardDivider()
            EmailColorsRow(
                currentTheme = settings.emailTheme,
                onThemeSelected = { viewModel.setEmailTheme(it) }
            )
            CardDivider()
            SettingsToggleRow(
                icon = Icons.Rounded.DataArray,
                title = "Show Dividers",
                subtitle = "Show horizontal lines between emails",
                checked = settings.showDividers,
                onCheckedChange = { viewModel.setShowDividers(it) }
            )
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
                    IconButton(onClick = onBack) {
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
