@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package `in`.devh.mail.feature.inbox

import `in`.devh.mail.core.model.Brand

import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.asPaddingValues
import `in`.devh.mail.ui.theme.cornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import `in`.devh.mail.feature.inbox.components.*

import `in`.devh.mail.ui.components.AvatarCircle
import `in`.devh.mail.ui.components.TooltipIconButton
import `in`.devh.mail.model.InboxTab
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import `in`.devh.mail.feature.auth.R as AuthR
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import `in`.devh.mail.core.data.auth.UserProfile
import `in`.devh.mail.data.model.EmailThread
import kotlinx.coroutines.launch
import `in`.devh.mail.core.data.repository.BodyBackfillState
import `in`.devh.mail.core.data.repository.BodyDownloadStats

data class InboxNavActions(
    val onEmailClick: (String, String, String?) -> Unit,
    val onSignOut: () -> Unit,
    val onCompose: () -> Unit = {},
    val onSettings: () -> Unit = {},
    val onAddAccount: () -> Unit = {},
    val onScheduledClick: () -> Unit = {},
    val onNavigateToImapSetup: (String?, String?) -> Unit = { _, _ -> },
    val onCalls: () -> Unit = {},
    val onChat: () -> Unit = {},
    val onDocs: () -> Unit = {},
    val onCalendar: () -> Unit = {},
    val onForms: () -> Unit = {},
    val onDrive: () -> Unit = {},
    val onJoinMeeting: (String) -> Unit = {},
    val onProfile: () -> Unit = {},
    val onAppearance: () -> Unit = onSettings,
    /** Search every devh app (search.devh.in) for this text. */
    val onSearchAll: (String) -> Unit = {},
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    viewModel: InboxViewModel,
    userProfile: UserProfile?,
    navActions: InboxNavActions,
    meetingPeek: `in`.devh.mail.model.MeetingPeek? = null,
    chatTab: (@Composable (onMeet: () -> Unit, onBack: () -> Unit) -> Unit)? = null,
    meetTab: (@Composable (onBack: () -> Unit) -> Unit)? = null,
    chatUnread: Int = 0,
    /** Calendar, Drive, Forms and Docs as tabs of the frame; its argument goes back to Mail. */
    appTab: (@Composable (tab: String, onBack: () -> Unit) -> Unit)? = null,
) {
    // Mail, Chat, Meet and the apps are tabs of one frame: a drawer and bar in Material, a key row in Shell.
    val material = `in`.devh.mail.ui.design.LocalDesignStyle.current == `in`.devh.mail.ui.design.DesignStyle.MATERIAL
    val useFrame = chatTab != null && meetTab != null
    var mainTab by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(MainTab.MAIL) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    var barsHidden by remember { mutableStateOf(false) }
    val frameScope = rememberCoroutineScope()
    val navActions = if (useFrame) navActions.copy(
        onChat = { mainTab = MainTab.CHAT }, onCalls = { mainTab = MainTab.MEET },
        onCalendar = if (appTab != null) ({ mainTab = MainTab.CALENDAR }) else navActions.onCalendar,
        onDrive = if (appTab != null) ({ mainTab = MainTab.DRIVE }) else navActions.onDrive,
        onForms = if (appTab != null) ({ mainTab = MainTab.FORMS }) else navActions.onForms,
        onDocs = if (appTab != null) ({ mainTab = MainTab.DOCS }) else navActions.onDocs,
    ) else navActions
    if (useFrame && drawerState.isOpen) BackHandler { frameScope.launch { drawerState.close() } }
    else if (useFrame && mainTab != MainTab.MAIL) BackHandler { mainTab = MainTab.MAIL }
    val state by viewModel.state.collectAsState()
    val unifiedInboxEnabled by viewModel.unifiedInboxEnabled.collectAsState()
    val showWelcomePrompt by viewModel.showWelcomePrompt.collectAsState()
    val scheduledCount by viewModel.scheduledCount.collectAsState()
    val outboxCount by viewModel.outboxCount.collectAsState()
    val outboxBusy by viewModel.outboxBusy.collectAsState()
    val accounts = viewModel.accounts.collectAsState().value.map { it.withDevhProfile() }
    val syncState by viewModel.inboxSyncState.collectAsState()
    val immediateTab by viewModel.currentTab.collectAsState()
    var showBackfillDialog by remember { mutableStateOf(false) }

    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> viewModel.setForegroundPollingEnabled(true)
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> viewModel.setForegroundPollingEnabled(false)
                else -> {}
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            viewModel.setForegroundPollingEnabled(false)
            lifecycle.removeObserver(observer)
        }
    }

    val appSettings by viewModel.appSettingsState.collectAsState()
    var activeModal by remember { mutableStateOf<ModalType?>(null) }
    var threadToDelete by remember { mutableStateOf<EmailThread?>(null) }
    val searchFilters by viewModel.searchFilters.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()

    val pullToRefreshState = rememberPullToRefreshState()
    val currentThreads = (state as? InboxState.Success)?.threads ?: emptyList()
    val hapticFeedback = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    var longPressedThread by remember { mutableStateOf<EmailThread?>(null) }
    var showSnoozePicker by remember { mutableStateOf(false) }
    var snoozeThread by remember { mutableStateOf<EmailThread?>(null) }
    var showPerformanceWarningDialog by remember { mutableStateOf(false) }
    var showMoveToTrashDialog by remember { mutableStateOf(false) }
    var showEmptyTrashDialog by remember { mutableStateOf(false) }
    var threadToDeleteForever by remember { mutableStateOf<EmailThread?>(null) }

    val onSnoozeSelected: (EmailThread) -> Unit = remember { { thread -> snoozeThread = thread; showSnoozePicker = true } }
    val isBulkMode by viewModel.isBulkSelectMode.collectAsState()
    val selectedThreadIds by viewModel.selectedThreadIds.collectAsState()
    val selectedCount by viewModel.selectedCount.collectAsState()
    var isSearchFocused by remember { mutableStateOf(false) }
    val isSearchActive = searchFilters.query.isNotEmpty()
    // When the connection comes back after a drop, refresh by ourselves instead of waiting for the next poll.
    val onlineNow = rememberConnectivityState()
    var wasOffline by remember { mutableStateOf(false) }
    LaunchedEffect(onlineNow) {
        if (!onlineNow) wasOffline = true
        else if (wasOffline) { wasOffline = false; kotlinx.coroutines.delay(1500); viewModel.refresh() }
    }
    // Remember the list order so the reader can swipe to the next / previous mail.
    val readerList = if (isSearchActive) searchResults else currentThreads
    androidx.compose.runtime.SideEffect {
        `in`.devh.mail.model.ReaderSequence.items = readerList.map { `in`.devh.mail.model.ReaderSequence.Item(it.accountId, it.threadId) }
    }
    val unreadCount = currentThreads.count { !it.isRead }
    val designStyle = `in`.devh.mail.ui.design.LocalDesignStyle.current
    if (isSearchActive) {
        BackHandler {
            viewModel.clearSearch()
            focusManager.clearFocus()
        }
    } else if (isSearchFocused) {
        BackHandler {
            focusManager.clearFocus()
        }
    } else if (isBulkMode) {
        BackHandler { viewModel.exitBulkSelectMode() }
    } else if (immediateTab != InboxTab.INBOX) {
        BackHandler { viewModel.switchTab(InboxTab.INBOX) }
    }

    val isRefreshing = (state as? InboxState.Success)?.isRefreshing == true
    val navBarHeight = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(viewModel) {
        viewModel.uiError.collect { errorMsg ->
            snackbarHostState.showSnackbar(errorMsg)
        }
    }
    val currentAppSettings by rememberUpdatedState(appSettings)
    LaunchedEffect(Unit) {
        viewModel.scheduledEmailEvents.collect { event ->
            val pattern = if (currentAppSettings.use24HourTime) "MMM dd, HH:mm" else "MMM dd, hh:mm a"
            val formatted = java.text.SimpleDateFormat(pattern, java.util.Locale.getDefault())
                .format(java.util.Date(event.scheduledAt))
            snackbarHostState.showSnackbar(
                "Email scheduled for $formatted"
            )
        }
    }


    val accountOverlay: @Composable () -> Unit = {
        ModalOverlay(
            activeModal = activeModal,
            userProfile = userProfile,
            accounts = accounts,
            callbacks = ModalCallbacks(
                onDismiss = { activeModal = null },
                onSignOut = { activeModal = null; navActions.onSignOut() },
                onSwitchAccount = { viewModel.switchAccount(it); activeModal = null },
                onCycleAccount = { viewModel.switchAccount(it) },
                onAddAccount = {
                    when {
                        accounts.size >= 10 -> coroutineScope.launch {
                            snackbarHostState.showSnackbar("Maximum limit of 10 accounts reached.")
                        }
                        accounts.size >= 3 -> showPerformanceWarningDialog = true
                        else -> activeModal = ModalType.ADD_ACCOUNT
                    }
                },
                onShowSwitchAccount = { activeModal = ModalType.SWITCH_ACCOUNT },
                onBackToProfile = { activeModal = ModalType.PROFILE },
                onSettings = { activeModal = null; navActions.onSettings() },
                onNavigateToImapSetup = navActions.onNavigateToImapSetup,
                onToggleUnified = { viewModel.setUnifiedInboxEnabled(it) },
                onCalls = { activeModal = null; navActions.onCalls() },
                onChat = { activeModal = null; navActions.onChat() },
                onDocs = { activeModal = null; navActions.onDocs() },
                onCalendar = { activeModal = null; navActions.onCalendar() },
                onForms = { activeModal = null; navActions.onForms() },
                onDrive = { activeModal = null; navActions.onDrive() },
                onProfile = { activeModal = null; navActions.onProfile() },
            ),
            unifiedInboxEnabled = unifiedInboxEnabled
        )
    }

    val mailScreen: @Composable () -> Unit = {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) { `in`.devh.mail.ui.design.DevmailSnackbar(it) } },
        contentWindowInsets = WindowInsets(0.dp)
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // not for the account sheet: it dims the page itself, and a blur would outlast its closing
            val shouldBlur =
                longPressedThread != null || threadToDelete != null || showWelcomePrompt

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (shouldBlur) Modifier.blur(12.dp) else Modifier)
            ) {
                if (designStyle != `in`.devh.mail.ui.design.DesignStyle.MATERIAL) {
                    val st = state
                    val withFiles by viewModel.threadsWithAttachments.collectAsState()
                    val lastSynced by viewModel.lastSyncedMillis.collectAsState()
                    `in`.devh.mail.feature.inbox.design.DesignInbox(
                        style = designStyle,
                        model = `in`.devh.mail.feature.inbox.design.DesignInboxModel(
                            threads = when {
                                isSearchActive -> searchResults
                                searchFilters.hasAttachments -> currentThreads.filter { "${it.accountId}/${it.threadId}" in withFiles }
                                else -> currentThreads
                            },
                            tab = immediateTab,
                            tabTitle = folderTitle(immediateTab, unifiedInboxEnabled),
                            unreadCount = unreadCount,
                            accountEmail = userProfile?.email,
                            query = searchFilters.query,
                            attachmentsOnly = searchFilters.hasAttachments,
                            isRefreshing = isRefreshing,
                            use24HourTime = appSettings.use24HourTime,
                            unifiedInboxEnabled = unifiedInboxEnabled,
                            isLoading = st is InboxState.Loading,
                            errorMessage = (st as? InboxState.Error)?.message,
                            lastSyncedMillis = lastSynced,
                            meeting = meetingPeek,
                            offline = !onlineNow,
                            outboxCount = outboxCount,
                            outboxBusy = outboxBusy,
                            scheduledCount = scheduledCount,
                            downloading = syncState.backfillProgress.takeIf { syncState.isBackfilling },
                            downloadError = syncState.backfillError,
                            selecting = isBulkMode,
                            selected = selectedThreadIds,
                        ),
                        actions = `in`.devh.mail.feature.inbox.design.DesignInboxActions(
                            onOpen = { navActions.onEmailClick(it.accountId, it.threadId, it.latestMessageId) },
                            onLongPress = { longPressedThread = it },
                            onTab = { viewModel.switchTab(it) },
                            onQuery = { viewModel.updateSearch(searchFilters.copy(query = it)) },
                            onToggleAttachments = { viewModel.updateSearch(searchFilters.copy(hasAttachments = !searchFilters.hasAttachments)) },
                            onCompose = { navActions.onCompose() },
                            onMeet = { navActions.onCalls() },
                            onChat = { navActions.onChat() },
                            onDocs = { navActions.onDocs() },
                            onCalendar = { navActions.onCalendar() },
                            onForms = { navActions.onForms() },
                            onDrive = { navActions.onDrive() },
                            onSettings = { navActions.onSettings() },
                            onProfile = { activeModal = ModalType.PROFILE },
                            onRefresh = { viewModel.refresh() },
                            onLoadMore = { viewModel.loadMore() },
                            onArchive = { viewModel.archiveThread(it.threadId, it.accountId) },
                            onSnooze = { onSnoozeSelected(it) },
                            onMarkRead = { viewModel.markThreadAsRead(it.threadId, it.accountId) },
                            onJoinMeeting = { navActions.onJoinMeeting(it) },
                            onEmptyTrash = { showEmptyTrashDialog = true },
                            onNavChange = { viewModel.setNav(it) },
                            onServerSearch = { viewModel.searchServer(it) },
                            onSearchAll = { navActions.onSearchAll(it) },
                            onRetryOutbox = { viewModel.retryOutbox() },
                            onDiscardOutbox = { viewModel.discardOutbox() },
                            onScheduled = { navActions.onScheduledClick() },
                            onMarkAllRead = { viewModel.markAllAsRead() },
                            onSpamToTrash = { showMoveToTrashDialog = true },
                            onCancelDownload = { viewModel.cancelBodyBackfill() },
                            onStartSelect = { viewModel.enterBulkSelectMode(it.threadId) },
                            onToggleSelect = { viewModel.toggleThreadSelection(it.threadId) },
                            onSelectAll = { list -> viewModel.selectThreads(list.map { it.threadId }) },
                            onEndSelect = { viewModel.exitBulkSelectMode() },
                            onBulk = { what -> when (what) {
                                "archive" -> viewModel.bulkArchive()
                                "delete" -> viewModel.bulkDelete()
                                "read" -> viewModel.bulkMarkRead()
                                "unread" -> viewModel.bulkMarkUnread()
                                "star" -> viewModel.bulkToggleStar()
                                "unarchive" -> viewModel.bulkUnarchive()
                                "restore" -> viewModel.bulkRestore()
                                "notspam" -> viewModel.bulkReportNotSpam()
                            } },
                        ),
                    )
                } else Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(top = if (useFrame && !isBulkMode) 0.dp else WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
                ) {

                    if (useFrame && !isBulkMode) {
                        `in`.devh.mail.ui.design.TopSearchBar(
                            "Search in mail", searchFilters.query, { viewModel.updateSearch(searchFilters.copy(query = it)) },
                            onSearch = { viewModel.searchServer(it) }, onFocus = { isSearchFocused = it },
                        )
                    } else InboxSearchBar(
                        userProfile = userProfile,
                        accounts = accounts,
                        query = searchFilters.query,
                        onQueryChange = { viewModel.updateSearch(searchFilters.copy(query = it)) },
                        onServerSearch = { viewModel.searchServer(it) },
                        onFocusChange = { isSearchFocused = it },
                        actions = SearchBarActions(
                            onMarkAllRead = { viewModel.markAllAsRead() },
                            onScheduledClick = navActions.onScheduledClick,
                            scheduledCount = scheduledCount,
                            onUndo = { viewModel.undoAction() },
                            onOpenProfile = { activeModal = ModalType.PROFILE },
                            showMarkAllRead = appSettings.showMarkAllRead
                        ),
                        isRefreshing = isRefreshing,
                        bulkSelection = BulkSelectionState(
                            isBulkMode = isBulkMode,
                            selectedCount = selectedCount,
                            totalCount = if (isSearchActive) searchResults.size else currentThreads.size,
                            onSelectAll = { viewModel.selectThreads((if (isSearchActive) searchResults else currentThreads).map { it.threadId }) },
                            onDeselectAll = { viewModel.deselectAll() },
                            onDone = { viewModel.exitBulkSelectMode() }
                        ),
                        unifiedInboxEnabled = unifiedInboxEnabled,
                        title = folderTitle(immediateTab, unifiedInboxEnabled),
                        subtitle = headerSubtitle(unreadCount, userProfile?.email, currentThreads.size, immediateTab)
                    )

                    if (useFrame) AnimatedVisibility(
                        visible = !isSearchActive && !isBulkMode,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(folderTitle(immediateTab, unifiedInboxEnabled), style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            if (appSettings.showMarkAllRead && unreadCount > 0 && (immediateTab == InboxTab.INBOX || immediateTab == InboxTab.UNIFIED))
                                `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = { viewModel.markAllAsRead() }) { Text("Mark all read") }
                            else Spacer(Modifier.height(48.dp))
                        }
                    } else                     AnimatedVisibility(
                        visible = !isSearchActive && !isBulkMode && !isSearchFocused,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        FolderRibbon(
                            currentTab = immediateTab,
                            unifiedInboxEnabled = unifiedInboxEnabled,
                            unreadCount = if (immediateTab == InboxTab.INBOX || immediateTab == InboxTab.UNIFIED) unreadCount else 0,
                            onTab = { viewModel.switchTab(it) },
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }

                    SearchFilterBar(
                        filters = searchFilters,
                        onFiltersChanged = { viewModel.updateSearch(it) },
                        visible = isSearchActive
                    )

                    val isOnline = rememberConnectivityState()
                    AnimatedVisibility(
                        visible = !isOnline,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        OfflineBanner()
                    }
                    AnimatedVisibility(
                        visible = syncState.backfillError != null,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        BackfillErrorBanner(errorMessage = syncState.backfillError ?: "")
                    }
                    AnimatedVisibility(
                        visible = syncState.isBackfilling && syncState.backfillError == null,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        BackfillProgressBanner(
                            progress = syncState.backfillProgress,
                            onClick = { showBackfillDialog = true }
                        )
                    }
                    if (showBackfillDialog && syncState.backfillProgress != null) {
                        BackfillProgressDialog(
                            progress = syncState.backfillProgress!!,
                            onCancel = {
                                viewModel.cancelBodyBackfill()
                                showBackfillDialog = false
                            },
                            onDismiss = { showBackfillDialog = false }
                        )
                    }
                    when (val s = state) {
                        is InboxState.Loading -> {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                repeat(8) { ShimmerEmailItem() }
                            }
                        }

                        is InboxState.Error -> {
                            `in`.devh.mail.ui.components.EmptyStateView(
                                illustration = `in`.devh.mail.ui.components.IllustrationType.ERROR_CLOUD,
                                title = "Something went wrong",
                                subtitle = s.message,
                                ctaText = "Retry",
                                onCtaClick = { viewModel.refresh() }
                            )
                        }

                        is InboxState.Success -> {
                            val currentTab = s.currentTab
                            key(currentTab) {
                            val savedPos = viewModel.scrollPositions.collectAsState().value[currentTab] ?: (0 to 0)
                            val listState = rememberLazyListState(
                                initialFirstVisibleItemIndex = savedPos.first,
                                initialFirstVisibleItemScrollOffset = savedPos.second
                            )
                            val shouldLoadMore by remember {
                                derivedStateOf {
                                    val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                                    val totalItems = listState.layoutInfo.totalItemsCount
                                    totalItems > 0 && lastVisible >= totalItems - 5
                                }
                            }
                            LaunchedEffect(Unit) {
                                snapshotFlow { shouldLoadMore }.collect { if (it) viewModel.loadMore() }
                            }
                            LaunchedEffect(listState, currentTab) {
                                snapshotFlow {
                                    listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
                                }.collect { (index, offset) ->
                                    viewModel.saveScrollState(currentTab, index, offset)
                                }
                            }
                            val threadsToDisplay = if (isSearchActive) searchResults else s.threads
                            var expandedGroupsList by androidx.compose.runtime.saveable.rememberSaveable {
                                mutableStateOf(emptyList<String>())
                            }
                            var inboxStructure by remember { mutableStateOf(InboxStructure(emptyList(), emptyList())) }
                            var isComputingStructure by remember { mutableStateOf(true) }
                            LaunchedEffect(threadsToDisplay, appSettings.smartGroupingEnabled, appSettings.smartGroupingRecentOnly) {
                                isComputingStructure = true
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                                    val useGrouping = appSettings.smartGroupingEnabled &&
                                            !isSearchActive && currentTab == InboxTab.INBOX
                                    val result = computeInboxStructure(
                                        threadsToDisplay,
                                        useGrouping,
                                        appSettings.smartGroupingRecentOnly
                                    )
                                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                        inboxStructure = result
                                        isComputingStructure = false
                                    }
                                }
                            }
                            val displayItems = remember(inboxStructure, expandedGroupsList) {
                                flattenDisplayItems(inboxStructure, expandedGroupsList.toSet(), tabPrefix = currentTab.name)
                            }
                            val orderedThreadIds by remember(displayItems) {
                                derivedStateOf {
                                    displayItems.mapNotNull { item ->
                                        when (item) {
                                            is InboxDisplayItem.SingleThread -> item.thread.threadId
                                            is InboxDisplayItem.NestedThread -> item.thread.threadId
                                            else -> null
                                        }
                                    }
                                }
                            }
                            PullToRefreshBox(
                                isRefreshing = s.isRefreshing,
                                onRefresh = { viewModel.refresh() },
                                state = pullToRefreshState,
                                modifier = Modifier.fillMaxSize(),
                                indicator = {
                                    androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.LoadingIndicator(
                                        state = pullToRefreshState, isRefreshing = s.isRefreshing,
                                        modifier = Modifier.align(Alignment.TopCenter),
                                    )
                                }
                            ) {
                                if (threadsToDisplay.isEmpty()) {
                                    var illustration: `in`.devh.mail.ui.components.IllustrationType = `in`.devh.mail.ui.components.IllustrationType.INBOX_ZERO
                                    var title = ""
                                    var subtitle = ""
                                    var ctaText: String? = null
                                    var onCtaClick: (() -> Unit)? = null
                                    if (isSearchActive) {
                                        illustration = `in`.devh.mail.ui.components.IllustrationType.SEARCH_EMPTY
                                        title = "No results found"
                                        subtitle = "Try searching on the server instead."
                                        ctaText = "Search server"
                                    } else {
                                        // During an active sync an empty tab is
                                        // usually just "not synced yet" — show a
                                        // cloud + "tab is syncing" instead of the
                                        // misleading "You're all caught up".
                                        val tabFolderName = when (currentTab) {
                                            InboxTab.INBOX -> "Inbox"
                                            InboxTab.SENT -> "Sent"
                                            InboxTab.ARCHIVED -> "Archived"
                                            InboxTab.SPAM -> "Spam"
                                            InboxTab.TRASH -> "Trash"
                                            InboxTab.DRAFTS -> "Drafts"
                                            else -> null
                                        }
                                        val tabIsSyncing = when (currentTab) {
                                            // Aggregate tabs cover every folder's sync.
                                            InboxTab.UNIFIED, InboxTab.STARRED, InboxTab.SNOOZED ->
                                                syncState.deepSyncProgress != null || syncState.isBackfilling
                                            else -> tabFolderName != null && (
                                                syncState.deepSyncProgress?.folder == tabFolderName ||
                                                    syncState.backfillProgress?.folder == tabFolderName
                                                )
                                        }
                                        if (tabIsSyncing) {
                                            val tabLabel = when (currentTab) {
                                                InboxTab.INBOX -> "Inbox"
                                                InboxTab.SENT -> "Sent"
                                                InboxTab.ARCHIVED -> "Archived"
                                                InboxTab.SPAM -> "Spam"
                                                InboxTab.TRASH -> "Trash"
                                                InboxTab.DRAFTS -> "Drafts"
                                                InboxTab.STARRED -> "Starred"
                                                InboxTab.SNOOZED -> "Snoozed"
                                                InboxTab.UNIFIED -> "Unified inbox"
                                            }
                                            illustration = `in`.devh.mail.ui.components.IllustrationType.CLOUD_SYNC
                                            title = "$tabLabel tab is syncing"
                                            subtitle = "Please wait until it completes."
                                            ctaText = null
                                            onCtaClick = null
                                        } else {
                                        when (currentTab) {
                                            InboxTab.SENT -> {
                                                illustration = `in`.devh.mail.ui.components.IllustrationType.PAPER_PLANE
                                                title = "Nothing sent yet"
                                                subtitle = "Your sent emails will appear here."
                                                ctaText = "Compose"
                                                onCtaClick = { navActions.onCompose() }
                                            }
                                            InboxTab.STARRED -> {
                                                illustration = `in`.devh.mail.ui.components.IllustrationType.INBOX_ZERO
                                                title = "No starred emails"
                                                subtitle = "Star important emails to find them here."
                                                ctaText = null
                                                onCtaClick = null
                                            }
                                            InboxTab.TRASH, InboxTab.SPAM -> {
                                                illustration = `in`.devh.mail.ui.components.IllustrationType.INBOX_ZERO
                                                title = "Empty"
                                                subtitle = "No messages here."
                                                ctaText = null
                                                onCtaClick = null
                                            }
                                            InboxTab.ARCHIVED -> {
                                                illustration = `in`.devh.mail.ui.components.IllustrationType.INBOX_ZERO
                                                title = "No archived emails"
                                                subtitle = "Emails you archive will appear here."
                                                ctaText = null
                                                onCtaClick = null
                                            }
                                            InboxTab.SNOOZED -> {
                                                illustration = `in`.devh.mail.ui.components.IllustrationType.INBOX_ZERO
                                                title = "Nothing snoozed"
                                                subtitle = "Snoozed emails will reappear when ready."
                                                ctaText = null
                                                onCtaClick = null
                                            }
                                            InboxTab.UNIFIED -> {
                                                illustration = `in`.devh.mail.ui.components.IllustrationType.INBOX_ZERO
                                                title = "You're all caught up"
                                                subtitle = "No emails across all your accounts."
                                                ctaText = null
                                                onCtaClick = null
                                            }
                                            else -> {
                                                illustration = `in`.devh.mail.ui.components.IllustrationType.INBOX_ZERO
                                                title = "You're all caught up"
                                                subtitle = "Your inbox is empty."
                                                ctaText = null
                                                onCtaClick = null
                                            }
                                        }
                                    }
                                    }
                                    `in`.devh.mail.ui.components.EmptyStateView(
                                        illustration = illustration,
                                        title = title,
                                        subtitle = subtitle,
                                        ctaText = ctaText,
                                        onCtaClick = onCtaClick
                                    )
                                } else {
                                    val itemKeyFn = { it: InboxDisplayItem -> it.key }
                                    LazyColumn(
                                        state = listState,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .nestedScroll(NavigationBarState.navScrollConnection),
                                        contentPadding = PaddingValues(bottom = if (useFrame) 96.dp + `in`.devh.mail.ui.design.LocalBarInset.current else navBarHeight + 168.dp)
                                    ) {
                                        if (outboxCount > 0 && !isSearchActive) item(key = "outbox_banner") {
                                            androidx.compose.material3.Surface(
                                                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                                                color = MaterialTheme.colorScheme.errorContainer,
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                                            ) {
                                                Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        if (outboxCount == 1) "1 message waiting to send" else "$outboxCount messages waiting to send",
                                                        modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onErrorContainer,
                                                        style = MaterialTheme.typography.bodyMedium
                                                    )
                                                    `in`.devh.mail.ui.design.DevmailTextButton(onClick = { viewModel.retryOutbox() }, enabled = !outboxBusy) { Text(if (outboxBusy) "Sending…" else "Retry") }
                                                    `in`.devh.mail.ui.design.DevmailTextButton(onClick = { viewModel.discardOutbox() }) { Text("Discard") }
                                                }
                                            }
                                        }
                                        itemsIndexed(displayItems, key = { _, it -> itemKeyFn(it) }) { index, displayItem ->
                                            `in`.devh.mail.ui.components.AnimatedListItem(
                                                index = index,
                                                itemKey = itemKeyFn(displayItem),
                                                animatedItemsTracker = viewModel.animatedItemsTracker
                                            ) {
                                                when (displayItem) {
                                                is InboxDisplayItem.DateHeader -> {
                                                    `in`.devh.mail.ui.components.SectionHeader(
                                                        label = displayItem.title,
                                                        showTopDivider = false,
                                                        modifier = Modifier.animateItem().background(MaterialTheme.colorScheme.background)
                                                    )
                                                }

                                                is InboxDisplayItem.GroupHeader -> {
                                                    GroupHeaderItem(
                                                        modifier = Modifier.animateItem(),
                                                        groupName = displayItem.groupName,
                                                        count = displayItem.count,
                                                        unreadCount = displayItem.unreadCount,
                                                        fromEmail = displayItem.fromEmail,
                                                        isExpanded = displayItem.isExpanded,
                                                        onClick = {
                                                            expandedGroupsList =
                                                                if (expandedGroupsList.contains(
                                                                        displayItem.groupName
                                                                    )
                                                                ) {
                                                                    expandedGroupsList - displayItem.groupName
                                                                } else {
                                                                    expandedGroupsList + displayItem.groupName
                                                                }
                                                        }
                                                    )
                                                }
                                                is InboxDisplayItem.SingleThread -> {
                                                    val isUnread = !displayItem.thread.isRead
                                                    val prevIsSingle = index > 0 && displayItems[index - 1] is InboxDisplayItem.SingleThread
                                                    val nextIsSingle = index < displayItems.lastIndex && displayItems[index + 1] is InboxDisplayItem.SingleThread
                                                    val groupPos = when {
                                                        !prevIsSingle && !nextIsSingle -> `in`.devh.mail.feature.inbox.components.GroupPosition.SOLO
                                                        !prevIsSingle -> `in`.devh.mail.feature.inbox.components.GroupPosition.TOP
                                                        !nextIsSingle -> `in`.devh.mail.feature.inbox.components.GroupPosition.BOTTOM
                                                        else -> `in`.devh.mail.feature.inbox.components.GroupPosition.MIDDLE
                                                    }
                                                    val prevUnread = isUnread && index > 0 && displayItems[index - 1].let {
                                                        it is InboxDisplayItem.SingleThread && !it.thread.isRead
                                                    }
                                                    val nextUnread = isUnread && index < displayItems.lastIndex && displayItems[index + 1].let {
                                                        it is InboxDisplayItem.SingleThread && !it.thread.isRead
                                                    }
                                                    val unreadPos = when {
                                                        !isUnread -> `in`.devh.mail.feature.inbox.components.UnreadPosition.SOLO
                                                        prevUnread && nextUnread -> `in`.devh.mail.feature.inbox.components.UnreadPosition.MIDDLE
                                                        prevUnread -> `in`.devh.mail.feature.inbox.components.UnreadPosition.BOTTOM
                                                        nextUnread -> `in`.devh.mail.feature.inbox.components.UnreadPosition.TOP
                                                        else -> `in`.devh.mail.feature.inbox.components.UnreadPosition.SOLO
                                                    }
                                                    SwipeableEmailItem(
                                                        modifier = Modifier.animateItem(),
                                                        thread = displayItem.thread,
                                                        tabForSwipe = currentTab,
                                                        appSettings = appSettings,
                                                        viewModel = viewModel,
                                                        callbacks = SwipeCallbacks(
                                                            onThreadToDeleteChange = { threadToDelete = it },
                                                            onEmailClick = { navActions.onEmailClick(displayItem.thread.accountId, displayItem.thread.threadId, displayItem.thread.latestMessageId) },
                                                            onLongClick = {
                                                                hapticFeedback.performHapticFeedback(
                                                                    HapticFeedbackType.LongPress
                                                                )
                                                                longPressedThread = displayItem.thread
                                                            },
                                                            isNested = false
                                                        ),
                                                        selection = SelectionState(
                                                            isSelected = displayItem.thread.threadId in selectedThreadIds,
                                                            isBulkMode = isBulkMode,
                                                            onSelectToggle = { viewModel.toggleThreadSelection(displayItem.thread.threadId) },
                                                            onRangeSelect = { viewModel.rangeSelectTo(displayItem.thread.threadId, orderedThreadIds) },
                                                            onAvatarLongClick = {
                                                                viewModel.enterBulkSelectMode(displayItem.thread.threadId)
                                                            }
                                                        ),
                                                        unreadPosition = unreadPos,
                                                        groupPosition = groupPos
                                                    )
                                                }

                                                is InboxDisplayItem.NestedThread -> {
                                                    val isUnread = !displayItem.thread.isRead
                                                    val prevIsNested = index > 0 && displayItems[index - 1] is InboxDisplayItem.NestedThread
                                                    val nextIsNested = index < displayItems.lastIndex && displayItems[index + 1] is InboxDisplayItem.NestedThread
                                                    val groupPos = when {
                                                        !prevIsNested && !nextIsNested -> `in`.devh.mail.feature.inbox.components.GroupPosition.SOLO
                                                        !prevIsNested -> `in`.devh.mail.feature.inbox.components.GroupPosition.TOP
                                                        !nextIsNested -> `in`.devh.mail.feature.inbox.components.GroupPosition.BOTTOM
                                                        else -> `in`.devh.mail.feature.inbox.components.GroupPosition.MIDDLE
                                                    }
                                                    val prevUnread = isUnread && index > 0 && displayItems[index - 1].let {
                                                        it is InboxDisplayItem.NestedThread && !it.thread.isRead
                                                    }
                                                    val nextUnread = isUnread && index < displayItems.lastIndex && displayItems[index + 1].let {
                                                        it is InboxDisplayItem.NestedThread && !it.thread.isRead
                                                    }
                                                    val unreadPos = when {
                                                        !isUnread -> `in`.devh.mail.feature.inbox.components.UnreadPosition.SOLO
                                                        prevUnread && nextUnread -> `in`.devh.mail.feature.inbox.components.UnreadPosition.MIDDLE
                                                        prevUnread -> `in`.devh.mail.feature.inbox.components.UnreadPosition.BOTTOM
                                                        nextUnread -> `in`.devh.mail.feature.inbox.components.UnreadPosition.TOP
                                                        else -> `in`.devh.mail.feature.inbox.components.UnreadPosition.SOLO
                                                    }
                                                    Column {
                                                        AnimatedVisibility(
                                                            visible = displayItem.isVisible,
                                                            enter = expandVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                                                            exit = shrinkVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut()
                                                        ) {
                                                            SwipeableEmailItem(
                                                                modifier = Modifier.animateItem(),
                                                                thread = displayItem.thread,
                                                                tabForSwipe = currentTab,
                                                                appSettings = appSettings,
                                                                viewModel = viewModel,
                                                                callbacks = SwipeCallbacks(
                                                                    onThreadToDeleteChange = { threadToDelete = it },
                                                                    onEmailClick = { navActions.onEmailClick(displayItem.thread.accountId, displayItem.thread.threadId, displayItem.thread.latestMessageId) },
                                                                    onLongClick = {
                                                                        hapticFeedback.performHapticFeedback(
                                                                            HapticFeedbackType.LongPress
                                                                        )
                                                                        longPressedThread = displayItem.thread
                                                                    },
                                                                    isNested = true
                                                                ),
                                                                selection = SelectionState(
                                                                    isSelected = displayItem.thread.threadId in selectedThreadIds,
                                                                    isBulkMode = isBulkMode,
                                                                    onSelectToggle = { viewModel.toggleThreadSelection(displayItem.thread.threadId) },
                                                                    onRangeSelect = { viewModel.rangeSelectTo(displayItem.thread.threadId, orderedThreadIds) },
                                                                    onAvatarLongClick = {
                                                                        viewModel.enterBulkSelectMode(displayItem.thread.threadId)
                                                                    }
                                                                ),
                                                                unreadPosition = unreadPos,
                                                                groupPosition = groupPos
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        }

                                        if (isSearchActive && s.threads.isNotEmpty()) {
                                            item(key = "search_server_cta") {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(
                                                            horizontal = 24.dp,
                                                            vertical = 28.dp
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    OutlinedButton(
                                                        onClick = { viewModel.searchServer(searchFilters.query) },
                                                        shape = MaterialTheme.shapes.large
                                                    ) { Text("Search server for older emails") }
                                                    }
                                                }
                                            }
                                            item(key = "search_all_cta") {
                                                Box(Modifier.fillMaxWidth().padding(bottom = 24.dp), contentAlignment = Alignment.Center) {
                                                    androidx.compose.material3.TextButton(onClick = { navActions.onSearchAll(searchFilters.query) }) {
                                                        Text("Search all devh apps")
                                                }
                                            }
                                        }

                                        if (s.isLoadingMore) {
                                            item(key = "loading_more") {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(16.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(24.dp),
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        strokeWidth = 2.dp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            } // key(currentTab)
                        }
                    }
                }
            }


            AnimatedVisibility(
                visible = designStyle == `in`.devh.mail.ui.design.DesignStyle.MATERIAL && longPressedThread == null && activeModal == null && !isBulkMode,
                enter = fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.9f),
                exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.9f),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                    ) {
                        BottomFabArea(
                            framed = useFrame,
                            immediateTab = immediateTab,
                            appSettings = appSettings,
                            unifiedInboxEnabled = unifiedInboxEnabled,
                            navActions = navActions,
                            viewModel = viewModel,
                            navBarHeight = navBarHeight,
                            onMoveSpamToTrash = {
                            val hasSpamThreads = currentThreads.isNotEmpty()
                            if (hasSpamThreads) {
                                showMoveToTrashDialog = true
                            } else {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("No spam to move")
                                }
                            }
                        },
                            onEmptyTrash = {
                                if (currentThreads.isNotEmpty()) {
                                    showEmptyTrashDialog = true
                                } else {
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Trash is already empty") }
                                }
                            },
                        )
                    }
            }


            AnimatedVisibility(
                visible = isBulkMode && designStyle == `in`.devh.mail.ui.design.DesignStyle.MATERIAL,
                enter = fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.9f),
                exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.9f),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                BulkActionBar(
                    currentTab = immediateTab,
                    callbacks = BulkActionBarCallbacks(
                        onArchive = { viewModel.bulkArchive() },
                        onDelete = { viewModel.bulkDelete() },
                        onMarkRead = { viewModel.bulkMarkRead() },
                        onMarkUnread = { viewModel.bulkMarkUnread() },
                        onToggleStar = { viewModel.bulkToggleStar() },
                        onUnarchive = { viewModel.bulkUnarchive() },
                        onRestore = { viewModel.bulkRestore() },
                        onReportNotSpam = { viewModel.bulkReportNotSpam() },
                    ),
                    modifier = Modifier.padding(bottom = navBarHeight + 8.dp)
                )
            }

            
            var displayedThread by remember { mutableStateOf<EmailThread?>(null) }
            LaunchedEffect(longPressedThread) {
                if (longPressedThread != null) displayedThread = longPressedThread
            }

            AnimatedVisibility(
                visible = longPressedThread != null,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(200))
            ) {
                val thread = displayedThread ?: return@AnimatedVisibility
                BackHandler { longPressedThread = null }
                LongPressMenu(
                    thread = thread,
                    state = state,
                    use24HourTime = appSettings.use24HourTime,
                    onDismiss = { longPressedThread = null },
                    actions = LongPressMenuActions(
                        onEmailClick = { navActions.onEmailClick(thread.accountId, thread.threadId, thread.latestMessageId) },
                        onStar = { viewModel.toggleStar(thread.threadId, thread.accountId) },
                        onArchive = { tab -> when (tab) {
                            InboxTab.ARCHIVED -> viewModel.unarchiveThread(thread.threadId, thread.accountId)
                            InboxTab.SPAM -> viewModel.deleteThread(thread.threadId, thread.accountId)
                            else -> viewModel.archiveThread(thread.threadId, thread.accountId)
                        } },
                        onRestore = { viewModel.restoreThread(thread.threadId, thread.accountId) },
                        onToggleRead = {
                            if (thread.isRead) viewModel.markThreadAsUnread(thread.threadId, thread.accountId)
                            else viewModel.markThreadAsRead(thread.threadId, thread.accountId)
                        },
                        onDelete = { threadToDelete = thread },
                        onDeleteForever = { threadToDeleteForever = thread },
                        onEmptyTrash = { showEmptyTrashDialog = true },
                        onSnooze = { onSnoozeSelected(thread) },
                        onUnsnooze = { viewModel.unsnoozeThread(thread.threadId, thread.accountId) }
                    )
                )
            }

            
            if (!useFrame) accountOverlay()
        }
            
            val toastState by viewModel.toastState.collectAsState()
            Box {
                TopAlertBanner(
                    toastState = toastState,
                    onUndo = { viewModel.undoAction() }
                )
            }
    }

    }

    if (useFrame) {
        val chrome = remember(userProfile?.email, userProfile?.photoUrl, userProfile?.displayName) {
            `in`.devh.mail.ui.design.TopLevelChrome(
                onMenu = { frameScope.launch { drawerState.open() } },
                onAvatar = { activeModal = ModalType.PROFILE },
                name = userProfile?.displayName, email = userProfile?.email, photoUrl = userProfile?.photoUrl,
                setBarsHidden = { barsHidden = it },
            )
        }
        val onTab: (MainTab) -> Unit = { if (it == mainTab && it == MainTab.MAIL) viewModel.switchTab(InboxTab.INBOX); mainTab = it; barsHidden = false }
        val toMail = { mainTab = MainTab.MAIL }
        val page: @Composable (MainTab) -> Unit = { t ->
            when (t) {
                MainTab.MAIL -> mailScreen()
                MainTab.CHAT -> chatTab!!({ mainTab = MainTab.MEET }, toMail)
                MainTab.MEET -> meetTab!!(toMail)
                // These hosts don't know about the floating glass bar: keep their FABs above it.
                else -> androidx.compose.foundation.layout.Box(Modifier.padding(bottom = `in`.devh.mail.ui.design.LocalBarInset.current)) {
                    appTab?.invoke(t.key, toMail)
                }
            }
        }
        androidx.compose.runtime.CompositionLocalProvider(`in`.devh.mail.ui.design.LocalTopLevel provides chrome) {
            if (!material) `in`.devh.mail.feature.inbox.design.ShellFrame(
                tab = mainTab.key, bar = `in`.devh.mail.ui.theme.LocalThemeConfig.current.nav, barsHidden = barsHidden,
                onTab = { key -> MainTab.of(key)?.let(onTab) }, onNavChange = { viewModel.setNav(it) }, chatUnread = chatUnread,
            ) { page(mainTab) }
            else MainFrame(
                tab = mainTab, onTab = onTab,
                drawerState = drawerState, barsHidden = barsHidden,
                onNavChange = { viewModel.setNav(it) },
                mailUnread = unreadCount, chatUnread = chatUnread,
                drawer = {
                    MailDrawer(
                        current = if (mainTab == MainTab.MAIL) immediateTab else null,
                        unifiedInboxEnabled = unifiedInboxEnabled, unread = unreadCount, scheduledCount = scheduledCount,
                        account = userProfile?.email,
                        actions = DrawerActions(
                            onFolder = { mainTab = MainTab.MAIL; viewModel.switchTab(it); frameScope.launch { drawerState.close() } },
                            onScheduled = { frameScope.launch { drawerState.close() }; navActions.onScheduledClick() },
                            onCalendar = { frameScope.launch { drawerState.close() }; navActions.onCalendar() },
                            onDrive = { frameScope.launch { drawerState.close() }; navActions.onDrive() },
                            onForms = { frameScope.launch { drawerState.close() }; navActions.onForms() },
                            onDocs = { frameScope.launch { drawerState.close() }; navActions.onDocs() },
                            onSearchAll = { frameScope.launch { drawerState.close() }; navActions.onSearchAll("") },
                            onSettings = { frameScope.launch { drawerState.close() }; navActions.onSettings() },
                            onAppearance = { frameScope.launch { drawerState.close() }; navActions.onAppearance() },
                        ),
                    )
                },
            ) { t -> page(t) }
            accountOverlay()
        }
    } else mailScreen()

    // ── Welcome to Devmail modal ────────────────────────────────────

    `in`.devh.mail.ui.components.BlurredModalOverlay(
        visible = showWelcomePrompt,
        onDismiss = { viewModel.dismissWelcomePrompt() }
    ) {
        Surface(
            shape = cornerShape(28.dp),
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
            shadowElevation = 32.dp,
            modifier = Modifier.fillMaxWidth(0.88f)
        ) {
            val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
            val context = androidx.compose.ui.platform.LocalContext.current

            val versionName = remember {
                try {
                    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.7.24"
                } catch (_: Exception) { "1.7.24" }
            }

            val matchedNotes = remember(versionName) {
                allReleaseNotes.firstOrNull { it.version == versionName }
            }
            androidx.compose.foundation.layout.BoxWithConstraints {
                val isWide = maxWidth >= 500.dp


            val HeaderBlock: @Composable () -> Unit = {
                Text(
                    text = "Welcome to Devmail",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "v$versionName · Fast, quiet mail for mail.${Brand.DOMAIN}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val WhatsNewBlock: @Composable () -> Unit = {
                Surface(
                    shape = cornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.NewReleases,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "What's New",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        val notes = matchedNotes ?: allReleaseNotes.first()
                        notes.changes.forEach { change ->
                            Row(
                                modifier = Modifier.padding(vertical = 2.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    "•",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(end = 8.dp)
                                )
                                Text(
                                    change,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            val SupportBlock: @Composable () -> Unit = {}

            val ActionsBlock: @Composable () -> Unit = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TooltipIconButton(
                        icon = Icons.Rounded.Share,
                        contentDescription = "Share Devmail",
                        onClick = {
                            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    android.content.Intent.EXTRA_TEXT,
                                    "Check out Devmail - a private, open-source email client: ${Brand.WEBSITE}"
                                )
                            }
                            context.startActivity(android.content.Intent.createChooser(intent, "Share Devmail"))
                        }
                    )
                    TooltipIconButton(
                        icon = Icons.Rounded.BugReport,
                        contentDescription = "Report Issue",
                        onClick = { uriHandler.openUri(Brand.WEBSITE) }
                    )
                    TooltipIconButton(
                        icon = Icons.Rounded.AccountBalanceWallet,
                        contentDescription = "Donate Crypto (BASE)",
                        onClick = {
                            val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Crypto Address", "0xB27Ba9241de81F6DBCB322aDd76a9d9686462e9E"))
                            android.widget.Toast.makeText(context, "Address copied to clipboard", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                Spacer(Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    FilledTonalButton(
                        onClick = { viewModel.dismissWelcomePrompt() },
                        shape = cornerShape(16.dp)
                    ) {
                        Text(
                            "Get Started",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
            }

                Column(
                    modifier = Modifier
                        .padding(26.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (isWide) {
                        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                HeaderBlock()
                                Spacer(Modifier.height(24.dp))
                                WhatsNewBlock()
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                SupportBlock()
                                Spacer(Modifier.height(18.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                Spacer(Modifier.height(12.dp))
                                ActionsBlock()
                            }
                        }
                    } else {
                        HeaderBlock()
                        Spacer(Modifier.height(24.dp))
                        WhatsNewBlock()
                        Spacer(Modifier.height(20.dp))
                        SupportBlock()
                        Spacer(Modifier.height(18.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        Spacer(Modifier.height(12.dp))
                        ActionsBlock()
                    }
                }
            }
        }
    }


    // Performance warning dialog for adding 4th+ account (background polling cost)
    if (showPerformanceWarningDialog) {
        `in`.devh.mail.ui.design.DevmailAlertDialog(
            onDismissRequest = { showPerformanceWarningDialog = false },
            title = {
                Text("Heads up", fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "Adding more accounts may affect performance. " +
                    "The app might lag, email delivery may be delayed, " +
                    "and you may experience slower sync times.\n\n" +
                    "You can add up to 10 accounts total."
                )
            },
            confirmButton = {
                `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = {
                    showPerformanceWarningDialog = false
                    activeModal = ModalType.ADD_ACCOUNT
                }) {
                    Text("I understand, add anyway", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = { showPerformanceWarningDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (threadToDeleteForever != null) {
        `in`.devh.mail.ui.design.DevmailAlertDialog(
            onDismissRequest = { threadToDeleteForever = null },
            title = { Text("Delete forever?", fontWeight = FontWeight.Bold) },
            text = { Text("This conversation will be permanently deleted. This can't be undone.") },
            confirmButton = {
                `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = {
                    threadToDeleteForever?.let { viewModel.deleteForever(it.threadId, it.accountId) }
                    threadToDeleteForever = null
                }) { Text("Delete forever", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = { threadToDeleteForever = null }) { Text("Cancel") } }
        )
    }

    if (showEmptyTrashDialog) {
        `in`.devh.mail.ui.design.DevmailAlertDialog(
            onDismissRequest = { showEmptyTrashDialog = false },
            title = { Text("Empty trash?", fontWeight = FontWeight.Bold) },
            text = { Text("All messages in Trash will be permanently deleted. This can't be undone.") },
            confirmButton = {
                `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = {
                    showEmptyTrashDialog = false
                    viewModel.emptyTrash()
                }) {
                    Text("Delete forever", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = { showEmptyTrashDialog = false }) { Text("Cancel") } }
        )
    }

    if (showMoveToTrashDialog) {
        `in`.devh.mail.ui.design.DevmailAlertDialog(
            onDismissRequest = { showMoveToTrashDialog = false },
            title = {
                Text("Move all spam to trash?", fontWeight = FontWeight.Bold)
            },
            text = {
                Text("All spam messages will be moved to the Trash folder. Undo available.")
            },
            confirmButton = {
                `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = {
                    showMoveToTrashDialog = false
                    viewModel.moveSpamToTrash()
                }) {
                    Text("Move", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = { showMoveToTrashDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }


    `in`.devh.mail.ui.components.BlurredModalOverlay(
        visible = threadToDelete != null,
        onDismiss = { threadToDelete = null }
    ) {
        Surface(
            shape = cornerShape(28.dp),
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
            shadowElevation = 32.dp,
            modifier = Modifier.fillMaxWidth(0.88f)
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = "Move to Trash?",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Are you sure you want to move this conversation to the trash?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = { threadToDelete = null }) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = {
                        threadToDelete?.let { viewModel.deleteThread(it.threadId, it.accountId) }
                        threadToDelete = null
                    }) {
                        Text("Move to Trash")
                    }
                }
            }
        }
    }



    if (showSnoozePicker && snoozeThread != null) {
        SnoozePickerDialog(
            onDismiss = { showSnoozePicker = false },
            onSnooze = { timestamp ->
                snoozeThread?.let { viewModel.snoozeThread(it.threadId, timestamp, it.accountId) }
                showSnoozePicker = false
            }
        )
    }
}



@Composable
private fun BottomFabArea(
    framed: Boolean,
    immediateTab: InboxTab,
    appSettings: `in`.devh.mail.core.data.settings.AppSettings,
    unifiedInboxEnabled: Boolean,
    navActions: InboxNavActions,
    viewModel: InboxViewModel,
    navBarHeight: Dp,
    onMoveSpamToTrash: () -> Unit,
    onEmptyTrash: () -> Unit,
) {
    val action = when (immediateTab) {
        InboxTab.SPAM -> DockAction.MOVE_SPAM_TO_TRASH
        InboxTab.TRASH -> DockAction.EMPTY_TRASH
        else -> DockAction.COMPOSE
    }
    if (framed) {
        val run = {
            when (action) {
                DockAction.COMPOSE -> navActions.onCompose()
                DockAction.MOVE_SPAM_TO_TRASH -> onMoveSpamToTrash()
                DockAction.EMPTY_TRASH -> onEmptyTrash()
            }
        }
        // Extended while the list rests at the top or scrolls back up; just the icon while reading down.
        ExtendedFloatingActionButton(
            onClick = run,
            expanded = NavigationBarState.navLabelVisibility > 0.5f,
            icon = { Icon(action.icon, contentDescription = null) },
            text = { Text(action.label) },
            containerColor = if (action.destructive) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
            contentColor = if (action.destructive) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.fillMaxWidth().wrapContentWidth(Alignment.End).navigationBarsPadding().padding(end = 16.dp, bottom = 16.dp + `in`.devh.mail.ui.design.LocalBarInset.current)
        )
        return
    }
    MailNavigation(
        action = action,
        onAction = {
            when (action) {
                DockAction.COMPOSE -> navActions.onCompose()
                DockAction.MOVE_SPAM_TO_TRASH -> onMoveSpamToTrash()
                DockAction.EMPTY_TRASH -> onEmptyTrash()
            }
        },
        onMail = { viewModel.switchTab(InboxTab.INBOX) },
        onMeet = navActions.onCalls,
        onChat = navActions.onChat,
        onSettings = navActions.onSettings,
        modifier = Modifier.fillMaxWidth()
    )
}

private fun folderTitle(tab: InboxTab, unified: Boolean): String = when (tab) {
    InboxTab.INBOX -> if (unified) "All mail" else "Inbox"
    InboxTab.UNIFIED -> "All mail"
    InboxTab.SENT -> "Sent"
    InboxTab.ARCHIVED -> "Archive"
    InboxTab.STARRED -> "Starred"
    InboxTab.TRASH -> "Trash"
    InboxTab.SNOOZED -> "Snoozed"
    InboxTab.SPAM -> "Spam"
    InboxTab.DRAFTS -> "Drafts"
}

private fun headerSubtitle(unread: Int, email: String?, total: Int, tab: InboxTab): String {
    val count = when {
        (tab == InboxTab.INBOX || tab == InboxTab.UNIFIED) && unread > 0 -> "$unread unread"
        (tab == InboxTab.INBOX || tab == InboxTab.UNIFIED) -> "All caught up"
        total == 1 -> "1 conversation"
        else -> "$total conversations"
    }
    return if (email.isNullOrBlank()) count else "$count  \u00B7  $email"
}

private data class LongPressMenuActions(
    val onEmailClick: () -> Unit,
    val onStar: () -> Unit,
    val onArchive: (InboxTab) -> Unit,
    val onRestore: () -> Unit,
    val onToggleRead: () -> Unit,
    val onDelete: () -> Unit,
    val onDeleteForever: () -> Unit,
    val onEmptyTrash: () -> Unit,
    val onSnooze: () -> Unit,
    val onUnsnooze: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LongPressMenu(
    thread: EmailThread,
    state: InboxState,
    onDismiss: () -> Unit,
    use24HourTime: Boolean,
    actions: LongPressMenuActions
) {
    val tabForMenu = (state as? InboxState.Success)?.currentTab ?: InboxTab.INBOX
    BackHandler { onDismiss() }
    val dk = `in`.devh.mail.ui.design.rememberDK()
    if (dk != null) { DesignLongPress(dk, thread, tabForMenu, actions, onDismiss); return }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.5f))
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { onDismiss() }
    )
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.fillMaxWidth(0.85f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(shape = cornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 0.dp, shadowElevation = 8.dp) {
                EmailItem(thread = thread, onClick = { onDismiss(); actions.onEmailClick() }, onLongClick = {}, use24HourTime = use24HourTime, modifier = Modifier)
            }
            Spacer(Modifier.height(8.dp))
            Surface(shape = cornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 0.dp, shadowElevation = 8.dp) {
                LongPressActionRow(thread, tabForMenu, actions) { onDismiss() }
            }
        }
    }
}

/** The long-press popup in the active design: a short preview, then the actions as list rows. */
@Composable
private fun DesignLongPress(dk: `in`.devh.mail.ui.design.DK, thread: EmailThread, tab: InboxTab, actions: LongPressMenuActions, onDismiss: () -> Unit) {
    val shell = dk.sharp
    val lead = if (shell) ":" else null
    val shape = if (shell) androidx.compose.ui.graphics.RectangleShape else RoundedCornerShape(24.dp)
    Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f)).clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { onDismiss() })
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.fillMaxWidth(0.88f).clip(shape).background(if (shell) dk.t.bg else dk.surface).then(if (shell) Modifier.border(1.dp, dk.t.line) else Modifier)
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {}.padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            `in`.devh.mail.ui.design.DText(if (shell) "# ${thread.from.substringBefore('<').trim().lowercase().ifBlank { "message" }}" else thread.from.substringBefore('<').trim().ifBlank { "Message" }, if (shell) 13f else 15f, if (shell) dk.t.acc else dk.onSurfaceDim, weight = 700, family = dk.family, maxLines = 1)
            `in`.devh.mail.ui.design.DText(thread.subject, if (shell) 15f else 18f, dk.onSurface, Modifier.padding(top = 4.dp, bottom = 8.dp), weight = 700, family = dk.family, maxLines = 2)
            if (tab == InboxTab.SNOOZED) `in`.devh.mail.ui.design.DesignRow(dk, "Unsnooze", { actions.onUnsnooze(); onDismiss() }, lead = lead)
            else `in`.devh.mail.ui.design.DesignRow(dk, if (thread.isStarred) "Unstar" else "Star", { actions.onStar(); onDismiss() }, lead = lead)
            `in`.devh.mail.ui.design.DesignRow(dk, when (tab) { InboxTab.ARCHIVED -> "Unarchive"; InboxTab.SPAM -> "Trash"; else -> "Archive" }, { actions.onArchive(tab); onDismiss() }, lead = lead)
            `in`.devh.mail.ui.design.DesignRow(dk, if (thread.isRead) "Mark unread" else "Mark read", { actions.onToggleRead(); onDismiss() }, lead = lead)
            if (tab != InboxTab.TRASH && tab != InboxTab.SNOOZED && tab != InboxTab.SPAM) `in`.devh.mail.ui.design.DesignRow(dk, "Snooze", { onDismiss(); actions.onSnooze() }, lead = lead)
            `in`.devh.mail.ui.design.DesignRow(dk, if (tab == InboxTab.TRASH) "Restore" else "Delete", { if (tab == InboxTab.TRASH) actions.onRestore() else actions.onDelete(); onDismiss() }, destructive = tab != InboxTab.TRASH, lead = lead)
            if (tab == InboxTab.TRASH) {
                `in`.devh.mail.ui.design.DesignRow(dk, "Delete forever", { actions.onDeleteForever(); onDismiss() }, destructive = true, lead = lead)
                `in`.devh.mail.ui.design.DesignRow(dk, "Empty trash", { actions.onEmptyTrash(); onDismiss() }, destructive = true, lead = lead)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LongPressActionRow(thread: EmailThread, tabForMenu: InboxTab, actions: LongPressMenuActions, onDismiss: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
        StarOrUnsnoozeAction(thread, tabForMenu, actions, onDismiss)
        ArchiveOrRestoreAction(tabForMenu, actions, onDismiss)
        ReadUnreadAction(thread, actions, onDismiss)
        if (tabForMenu != InboxTab.TRASH && tabForMenu != InboxTab.SNOOZED && tabForMenu != InboxTab.SPAM) {
            LongPressAction(icon = Icons.Rounded.Schedule, label = "Snooze", tint = MaterialTheme.colorScheme.onSurface, onClick = { onDismiss(); actions.onSnooze() })
        }
        DeleteOrRestoreAction(tabForMenu, actions, onDismiss)
        if (tabForMenu == InboxTab.TRASH) {
            LongPressAction(icon = Icons.Rounded.DeleteForever, label = "Delete forever", tint = MaterialTheme.colorScheme.error, onClick = { actions.onDeleteForever(); onDismiss() })
        }
    }
}

@Composable
private fun StarOrUnsnoozeAction(thread: EmailThread, tabForMenu: InboxTab, actions: LongPressMenuActions, onDismiss: () -> Unit) {
    if (tabForMenu == InboxTab.SNOOZED) {
        LongPressAction(icon = Icons.Rounded.Restore, label = "Unsnooze", tint = MaterialTheme.colorScheme.onSurface, onClick = { actions.onUnsnooze(); onDismiss() })
    } else {
        LongPressAction(icon = if (thread.isStarred) Icons.Rounded.Star else Icons.Rounded.StarBorder, label = if (thread.isStarred) "Unstar" else "Star", tint = MaterialTheme.colorScheme.onSurface, onClick = { actions.onStar(); onDismiss() })
    }
}

@Composable
private fun ArchiveOrRestoreAction(tabForMenu: InboxTab, actions: LongPressMenuActions, onDismiss: () -> Unit) {
    LongPressAction(
        icon = if (tabForMenu == InboxTab.ARCHIVED) Icons.Rounded.Inbox else Icons.Rounded.Archive,
        label = when (tabForMenu) { InboxTab.ARCHIVED -> "Unarchive"; InboxTab.SPAM -> "Trash"; else -> "Archive" },
        tint = MaterialTheme.colorScheme.onSurface,
        onClick = { actions.onArchive(tabForMenu); onDismiss() }
    )
}

@Composable
private fun ReadUnreadAction(thread: EmailThread, actions: LongPressMenuActions, onDismiss: () -> Unit) {
    LongPressAction(icon = if (thread.isRead) Icons.Rounded.MarkEmailUnread else Icons.Rounded.CheckCircle, label = if (thread.isRead) "Unread" else "Read", tint = MaterialTheme.colorScheme.onSurface, onClick = { actions.onToggleRead(); onDismiss() })
}

@Composable
private fun DeleteOrRestoreAction(tabForMenu: InboxTab, actions: LongPressMenuActions, onDismiss: () -> Unit) {
    LongPressAction(
        icon = if (tabForMenu == InboxTab.TRASH) Icons.Rounded.Restore else Icons.Rounded.Delete,
        label = if (tabForMenu == InboxTab.TRASH) "Restore" else "Delete",
        tint = if (tabForMenu == InboxTab.TRASH) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
        onClick = { if (tabForMenu == InboxTab.TRASH) { actions.onRestore() } else { actions.onDelete() }; onDismiss() }
    )
}

@Composable
private fun SnoozePickerDialog(
    onDismiss: () -> Unit,
    onSnooze: (Long) -> Unit
) {
    val now = System.currentTimeMillis()
    val options = remember {
        val cal = java.util.Calendar.getInstance()
        buildList {
            val c = cal.clone() as java.util.Calendar
            c.timeInMillis = now
            c.set(java.util.Calendar.SECOND, 0)
            c.set(java.util.Calendar.MILLISECOND, 0)
            c.add(java.util.Calendar.HOUR_OF_DAY, 1)
            add(SnoozeOption("In 1 hour", c.timeInMillis))

            c.timeInMillis = now
            c.set(java.util.Calendar.HOUR_OF_DAY, 18)
            c.set(java.util.Calendar.MINUTE, 0)
            if (c.timeInMillis <= now) c.add(java.util.Calendar.DAY_OF_MONTH, 1)
            add(SnoozeOption("Later today", c.timeInMillis))

            c.timeInMillis = now
            c.set(java.util.Calendar.HOUR_OF_DAY, 20)
            c.set(java.util.Calendar.MINUTE, 0)
            if (c.timeInMillis <= now) c.add(java.util.Calendar.DAY_OF_MONTH, 1)
            add(SnoozeOption("This evening", c.timeInMillis))

            c.timeInMillis = now
            c.add(java.util.Calendar.DAY_OF_MONTH, 1)
            c.set(java.util.Calendar.HOUR_OF_DAY, 8)
            c.set(java.util.Calendar.MINUTE, 0)
            add(SnoozeOption("Tomorrow morning", c.timeInMillis))

            c.timeInMillis = now
            val currentDay = c.get(java.util.Calendar.DAY_OF_WEEK)
            var diff = java.util.Calendar.SATURDAY - currentDay
            if (diff <= 0) diff += 7
            c.add(java.util.Calendar.DAY_OF_MONTH, diff)
            c.set(java.util.Calendar.HOUR_OF_DAY, 9)
            c.set(java.util.Calendar.MINUTE, 0)
            add(SnoozeOption("This weekend", c.timeInMillis))

            c.timeInMillis = now
            var mDiff = java.util.Calendar.MONDAY - c.get(java.util.Calendar.DAY_OF_WEEK)
            if (mDiff <= 0) mDiff += 7
            c.add(java.util.Calendar.DAY_OF_MONTH, mDiff)
            c.set(java.util.Calendar.HOUR_OF_DAY, 9)
            c.set(java.util.Calendar.MINUTE, 0)
            add(SnoozeOption("Next week", c.timeInMillis))
        }
    }

    `in`.devh.mail.ui.components.BlurredModalOverlay(
        visible = true,
        onDismiss = onDismiss
    ) {
        Surface(
            shape = cornerShape(28.dp),
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
            shadowElevation = 32.dp,
            modifier = Modifier.fillMaxWidth(0.88f)
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = "Snooze until",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(16.dp))
                options.forEach { opt ->
                    `in`.devh.mail.ui.design.DevmailTextButton(
                        onClick = { onSnooze(opt.timestamp) },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = cornerShape(12.dp)
                    ) {
                        Text(opt.label, modifier = Modifier.fillMaxWidth())
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = onDismiss) { Text("Cancel") }
                }
            }
        }
    }
}

private data class SnoozeOption(val label: String, val timestamp: Long)


@Composable
private fun LongPressAction(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(cornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        val neutral = tint == MaterialTheme.colorScheme.onSurface
        val iconTint = if (neutral) MaterialTheme.colorScheme.onPrimaryContainer else tint
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(
                    if (neutral) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = iconTint, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (neutral) MaterialTheme.colorScheme.onSurface else tint)
    }
}





@Composable
private fun GroupHeaderItem(
    modifier: Modifier = Modifier,
    groupName: String,
    count: Int,
    unreadCount: Int,
    fromEmail: String,
    isExpanded: Boolean,
    onClick: () -> Unit
) {
    // The same card as a mail row.
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .clip(`in`.devh.mail.ui.design.groupShape(first = true, last = true))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvatarCircle(
            photoUrl = `in`.devh.mail.ui.design.DevhProfiles.avatarByEmail(fromEmail),
            displayName = groupName,
            size = 40.dp,
            textStyle = MaterialTheme.typography.titleMedium
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = groupName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (unreadCount > 0) FontWeight.Bold else FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "$count emails",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
            )
        }
        if (unreadCount > 0) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
        }
        val rotation by animateFloatAsState(
            targetValue = if (isExpanded) 180f else 0f,
            animationSpec = tween(250),
            label = "chevron"
        )
        Icon(
            imageVector = Icons.Rounded.ExpandMore,
            contentDescription = if (isExpanded) "Collapse" else "Expand",
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
            modifier = Modifier.rotate(rotation)
        )
    }
}





@Composable
private fun ShimmerEmailItem() {
    val infiniteTransition = rememberInfiniteTransition(label = "shimmer")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.7f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shimmerAlpha"
    )
    val color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.5f)
                    .height(14.dp)
                    .clip(cornerShape(4.dp))
                    .background(color)
            )
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(12.dp)
                    .clip(cornerShape(4.dp))
                    .background(color.copy(alpha = 0.5f))
            )
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.6f)
                    .height(10.dp)
                    .clip(cornerShape(4.dp))
                    .background(color.copy(alpha = 0.3f))
            )
        }
        Spacer(Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .width(40.dp)
                .height(12.dp)
                .clip(cornerShape(4.dp))
                .background(color.copy(alpha = 0.3f))
        )
    }
}

@Composable
private fun WelcomeActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable (Modifier) -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = cornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        icon(Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun rememberConnectivityState(): Boolean {
    val cm = androidx.compose.ui.platform.LocalContext.current
        .getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val currentOnline = remember {
        val activeNetwork = cm.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }
    var isOnline by remember { mutableStateOf(currentOnline) }
    DisposableEffect(Unit) {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { isOnline = true }
            override fun onLost(network: Network) { isOnline = false }
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                isOnline = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            }
        }
        cm.registerDefaultNetworkCallback(callback)
        onDispose { cm.unregisterNetworkCallback(callback) }
    }
    return isOnline
}

@Composable
private fun OfflineBanner() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Rounded.CloudOff,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onErrorContainer
        )
        Spacer(Modifier.width(8.dp))
        Text(
            "You are offline",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onErrorContainer
        )
    }
}
@Composable
private fun BackfillProgressBanner(progress: BodyBackfillState?, onClick: () -> Unit = {}) {
    val total = progress?.total ?: 0
    val completed = progress?.completed ?: 0
    val pct = if (total > 0) (completed.toFloat() / total * 100).toInt() else 0
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .background(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = `in`.devh.mail.ui.theme.cornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                Icons.Rounded.CloudDownload,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onTertiaryContainer
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    if (progress?.folder != null) "Downloading ${progress.folder} content" else "Downloading email content",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Text(
                    "$completed of $total emails · $pct%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        CircularProgressIndicator(
            progress = { if (total > 0) completed.toFloat() / total else 0f },
            modifier = Modifier.size(28.dp),
            color = MaterialTheme.colorScheme.tertiary,
            trackColor = MaterialTheme.colorScheme.tertiaryContainer,
            strokeWidth = 3.dp
        )
    }
}

/** Modal opened by tapping the download banner: live progress + Cancel. */
@Composable
private fun BackfillProgressDialog(
    progress: BodyBackfillState,
    onCancel: () -> Unit,
    onDismiss: () -> Unit
) {
    val pct = if (progress.total > 0) (progress.completed.toFloat() / progress.total * 100).toInt() else 0
    `in`.devh.mail.ui.design.DevmailAlertDialog(
        onDismissRequest = onDismiss,
        title = { androidx.compose.material3.Text("Downloading email content") },
        confirmButton = {
            `in`.devh.mail.ui.design.DevmailTextButton(onClick = onCancel) {
                androidx.compose.material3.Text("Cancel download")
            }
        },
        dismissButton = {
            `in`.devh.mail.ui.design.DevmailTextButton(onClick = onDismiss) {
                androidx.compose.material3.Text("Close")
            }
        },
        text = {
            androidx.compose.foundation.layout.Column {
                androidx.compose.material3.Text(
                    if (progress.folder != null) "Downloading ${progress.folder} content" else "Downloading email content",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                LinearProgressIndicator(
                    progress = { progress.progress },
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                    color = MaterialTheme.colorScheme.tertiary,
                    trackColor = MaterialTheme.colorScheme.tertiaryContainer,
                )
                Spacer(Modifier.height(12.dp))
                androidx.compose.material3.Text(
                    "${progress.completed} of ${progress.total} emails · $pct%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                )
            }
        }
    )
}


@Composable
private fun BackfillErrorBanner(errorMessage: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Rounded.CloudOff,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onErrorContainer
        )
        Spacer(Modifier.width(8.dp))
        Text(
            errorMessage,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.weight(1f)
        )
    }
}

// ── Release notes data ──────────────────────────────────────────────────

private data class ReleaseNotes(
    val version: String,
    val changes: List<String>
)

private val allReleaseNotes = listOf(
    ReleaseNotes(version = "1.7.51", changes = listOf(
        "Introduced a responsive center-split layout for reading emails on tablets",
        "Updated the Welcome and Sign-In screens with a clean two-column layout for wider screens",
        "Fixed a scroll cutoff bug in the Welcome modal on horizontal devices",
        "Optimized layout constraints for smoother visual transitions"
    )),
    ReleaseNotes(version = "1.7.38", changes = listOf(
        "Optimized email detail loading with asynchronous parsing and pre-warmed instances",
        "Completed a major architectural overhaul, modularizing the application",
        "Abstracted authentication logic to support specific flavor builds",
        "Fixed a critical crash on launch related to missing HiltWorker processing",
        "Restored the custom Devmail notification icon",
        "Settings screen now accurately displays the application version"
    )),
    ReleaseNotes(version = "1.7.24", changes = listOf(
        "Optimized build times with configuration caching",
        "Email and password sign-in for mail.${Brand.DOMAIN}",
        "Enhanced FAB positioning in dock bar",
        "Improved Discord icon theming",
        "Various UI polish and bug fixes"
    )),
    ReleaseNotes(version = "1.7.23", changes = listOf(
        "Redesigned bottom dock bar with custom layout options",
        "Added template-backed scheduled send",
        "Improved swipe gesture responsiveness",
        "Enhanced tablet layout support"
    ))
)

@Composable
private fun TopAlertBanner(
    toastState: InboxViewModel.ToastState?,
    onUndo: () -> Unit
) {
    androidx.compose.animation.AnimatedVisibility(
        visible = toastState != null,
        enter = fadeIn(tween(220)) + slideInVertically(
            initialOffsetY = { -it },
            animationSpec = tween(300, easing = FastOutSlowInEasing)
        ),
        exit = fadeOut(tween(180)) + slideOutVertically(
            targetOffsetY = { -it },
            animationSpec = tween(250)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 8.dp)
    ) {
        val dk = `in`.devh.mail.ui.design.rememberDK()
        if (toastState != null && dk != null) {
            val shell = dk.sharp
            Row(
                Modifier.fillMaxWidth().clip(if (shell) androidx.compose.ui.graphics.RectangleShape else RoundedCornerShape(18.dp))
                    .background(if (shell) dk.t.bg else dk.action).then(if (shell) Modifier.border(1.dp, dk.t.acc) else Modifier)
                    .padding(start = 16.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                `in`.devh.mail.ui.design.DText(if (shell) "> ${toastState.message.lowercase()}" else toastState.message, 14f, if (shell) dk.t.ink else dk.onAction, Modifier.weight(1f).padding(vertical = 10.dp), weight = 600, family = dk.family, maxLines = 2)
                `in`.devh.mail.ui.design.DText(if (shell) ":undo" else "Undo", 14f, if (shell) dk.t.acc else dk.onAction, Modifier.clickable(onClick = onUndo).padding(horizontal = 14.dp, vertical = 14.dp), weight = 800, family = dk.family)
            }
        } else if (toastState != null) {
            Surface(
                shape = cornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                val icon = when (toastState.actionType) {
                    InboxViewModel.ActionType.ARCHIVE -> Icons.Rounded.Archive
                    InboxViewModel.ActionType.DELETE -> Icons.Rounded.Delete
                    InboxViewModel.ActionType.EMPTY_TRASH -> Icons.Rounded.Delete
                    InboxViewModel.ActionType.SEND -> Icons.Rounded.Send
                    InboxViewModel.ActionType.SNOOZE -> Icons.Rounded.Schedule
                    InboxViewModel.ActionType.UNARCHIVE -> Icons.Rounded.Unarchive
                    InboxViewModel.ActionType.RESTORE -> Icons.Rounded.Restore
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(icon, null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(
                        toastState.message, modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    `in`.devh.mail.ui.design.DevmailTextButton(
                        onClick = onUndo,
                        shape = cornerShape(24.dp),
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) { Text("Undo", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
