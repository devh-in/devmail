package `in`.devh.mail.feature.inbox.components

import `in`.devh.mail.feature.inbox.*

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import `in`.devh.mail.ui.theme.cornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import `in`.devh.mail.core.data.auth.UserProfile

internal enum class ModalType { PROFILE, SWITCH_ACCOUNT, ADD_ACCOUNT }

internal data class ModalCallbacks(
    val onDismiss: () -> Unit,
    val onSignOut: () -> Unit,
    val onSwitchAccount: (String) -> Unit,
    val onAddAccount: () -> Unit,
    val onShowSwitchAccount: () -> Unit,
    val onBackToProfile: () -> Unit,
    val onCycleAccount: (String) -> Unit,
    val onSettings: () -> Unit,
    val onNavigateToImapSetup: (String?, String?) -> Unit = { _, _ -> },
    val onToggleUnified: (Boolean) -> Unit = {},
    val onCalls: () -> Unit = {},
    val onChat: () -> Unit = {},
    val onDocs: () -> Unit = {},
    val onCalendar: () -> Unit = {},
    val onForms: () -> Unit = {},
    val onDrive: () -> Unit = {},
    val onProfile: () -> Unit = {},
)

@SuppressLint("UnusedContentLambdaTargetStateParameter")
@Composable
internal fun ModalOverlay(
    activeModal: ModalType?,
    userProfile: UserProfile?,
    accounts: List<UserProfile>,
    callbacks: ModalCallbacks,
    unifiedInboxEnabled: Boolean = false,
) {
    var displayed by remember { mutableStateOf<ModalType?>(null) }
    displayed = activeModal ?: displayed

    // The account menu is a modal bottom sheet (Material: rounded with a handle; Shell: a square terminal pane).
    AccountSheet(activeModal, userProfile, accounts, callbacks, unifiedInboxEnabled)
    return


    if (activeModal != null) {
        BackHandler {
            when (activeModal) {
                ModalType.SWITCH_ACCOUNT -> callbacks.onBackToProfile()
                ModalType.PROFILE -> callbacks.onDismiss()
                ModalType.ADD_ACCOUNT -> callbacks.onDismiss()
            }
        }
    }

    val isVisible = activeModal != null

    // 1. Scrim layer (fades in)
    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(180)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { callbacks.onDismiss() }
        )
    }

    // 2. Modal content layer (slides down)
    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn(tween(220)) + slideInVertically(
            initialOffsetY = { -it },
            animationSpec = tween(300, easing = FastOutSlowInEasing)
        ),
        exit = fadeOut(tween(180)) + slideOutVertically(
            targetOffsetY = { -it },
            animationSpec = tween(250)
        ),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            AnimatedContent(
                targetState = displayed,
                transitionSpec = {
                    fadeIn(tween(200)) togetherWith fadeOut(tween(180))
                },
                label = "ModalContent",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 16.dp)
            ) { modal ->
                ModalContentBody(
                    modal = modal,
                    userProfile = userProfile,
                    accounts = accounts,
                    callbacks = callbacks,
                    unifiedInboxEnabled = unifiedInboxEnabled,
                )
            }
        }
    }
}

@Composable
private fun ModalContentBody(
    modal: ModalType?,
    userProfile: UserProfile?,
    accounts: List<UserProfile>,
    callbacks: ModalCallbacks,
    unifiedInboxEnabled: Boolean,
) {
    Box(
        modifier = Modifier.clickable(
            indication = null,
            interactionSource = remember { MutableInteractionSource() }
        ) {},
        contentAlignment = Alignment.Center
    ) {
        when (modal) {
            ModalType.ADD_ACCOUNT -> {
                LaunchedEffect(Unit) {
                    callbacks.onDismiss()
                    callbacks.onNavigateToImapSetup(null, null)
                }
            }
            ModalType.PROFILE -> {
                if (userProfile != null) {
                    ProfileCard(
                        userProfile = userProfile,
                        accounts = accounts,
                        callbacks = ProfileCardCallbacks(
                            onSignOut = callbacks.onSignOut,
                            onShowSwitchAccount = callbacks.onShowSwitchAccount,
                            onCycleAccount = callbacks.onCycleAccount,
                            onSettings = callbacks.onSettings,
                            onAddAccount = callbacks.onAddAccount,
                            onToggleUnified = callbacks.onToggleUnified,
                            onSwitchAccount = callbacks.onSwitchAccount,
                            onCalls = callbacks.onCalls,
                            onChat = callbacks.onChat,
                            onDocs = callbacks.onDocs,
                            onCalendar = callbacks.onCalendar,
                            onForms = callbacks.onForms,
                            onDrive = callbacks.onDrive,
                            onProfile = callbacks.onProfile,
                        ),
                        unifiedInboxEnabled = unifiedInboxEnabled,
                    )
                }
            }
            ModalType.SWITCH_ACCOUNT -> {
                if (userProfile != null) {
                    SwitchAccountCard(
                        userProfile = userProfile,
                        accounts = accounts,
                        onSwitchAccount = callbacks.onSwitchAccount,
                        onAddAccount = callbacks.onAddAccount,
                        onBack = callbacks.onBackToProfile,
                    )
                }
            }
            null -> { /* no modal */ }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun AccountSheet(
    activeModal: ModalType?,
    userProfile: UserProfile?,
    accounts: List<UserProfile>,
    callbacks: ModalCallbacks,
    unifiedInboxEnabled: Boolean,
) {
    if (activeModal == ModalType.ADD_ACCOUNT) {
        LaunchedEffect(Unit) { callbacks.onDismiss(); callbacks.onNavigateToImapSetup(null, null) }
        return
    }
    if (activeModal == null || userProfile == null) return
    val dk = `in`.devh.mail.ui.design.rememberDK()
    val shell = dk != null && dk.style == `in`.devh.mail.ui.design.DesignStyle.SHELL
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = callbacks.onDismiss,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = if (shell) dk!!.t.bg else MaterialTheme.colorScheme.surfaceContainerLow,
        shape = if (shell) androidx.compose.ui.graphics.RectangleShape else androidx.compose.material3.BottomSheetDefaults.ExpandedShape,
        dragHandle = if (shell) null else ({ androidx.compose.material3.BottomSheetDefaults.DragHandle() }),
        tonalElevation = if (shell) 0.dp else androidx.compose.material3.BottomSheetDefaults.Elevation,
    ) {
        ProfileCard(
            userProfile = userProfile,
            accounts = accounts,
            callbacks = ProfileCardCallbacks(
                onSignOut = callbacks.onSignOut,
                onShowSwitchAccount = callbacks.onShowSwitchAccount,
                onCycleAccount = callbacks.onCycleAccount,
                onSettings = callbacks.onSettings,
                onAddAccount = callbacks.onAddAccount,
                onToggleUnified = callbacks.onToggleUnified,
                onSwitchAccount = callbacks.onSwitchAccount,
                onCalls = callbacks.onCalls,
                onChat = callbacks.onChat,
                onDocs = callbacks.onDocs,
                onCalendar = callbacks.onCalendar,
                onForms = callbacks.onForms,
                onDrive = callbacks.onDrive,
                onProfile = callbacks.onProfile,
            ),
            unifiedInboxEnabled = unifiedInboxEnabled,
            inSheet = true,
        )
    }
}
