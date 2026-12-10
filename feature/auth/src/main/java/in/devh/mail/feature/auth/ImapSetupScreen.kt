@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package `in`.devh.mail.feature.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight

/** Sign in with a full email address and password. Server addresses are fixed in [ImapAccountConfig]. */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ImapSetupScreen(
    viewModel: ImapSetupViewModel,
    prefillEmail: String? = null,
    onBack: (() -> Unit)? = null,
    onSetupComplete: () -> Unit
) {
    val state by viewModel.testState.collectAsState()
    val username by viewModel.username.collectAsState()
    val password by viewModel.password.collectAsState()
    var showPassword by remember { mutableStateOf(false) }
    val busy = state is ImapTestState.Testing || state is ImapTestState.Syncing
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val canSubmit = !busy && username.isNotBlank() && password.isNotEmpty()
    val submit = {
        keyboard?.hide()
        viewModel.testCredentials()
    }

    LaunchedEffect(prefillEmail) {
        if (!prefillEmail.isNullOrBlank()) viewModel.setUsername(prefillEmail)
    }
    LaunchedEffect(state) {
        if (state is ImapTestState.Verified) viewModel.startInitialSync(onSetupComplete)
    }

    val designStyle = `in`.devh.mail.ui.design.LocalDesignStyle.current
    if (designStyle != `in`.devh.mail.ui.design.DesignStyle.MATERIAL) {
        DesignSignIn(
            designStyle,
            SignInModel(
                username = username, password = password, busy = busy,
                error = (state as? ImapTestState.Error)?.message, canSubmit = canSubmit,
                onUsername = viewModel::setUsername, onPassword = viewModel::setPassword, onSubmit = submit, onBack = onBack,
            )
        )
        return
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Box(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), contentAlignment = Alignment.CenterStart) {
            if (onBack != null) {
                IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = onBack, enabled = !busy) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            }
        }
        Column(
            Modifier.weight(1f).align(Alignment.CenterHorizontally).widthIn(max = 520.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            BrandTile(size = 56.dp)
            Text("Sign in", style = MaterialTheme.typography.headlineLarge)
            TextField(
                value = username,
                onValueChange = viewModel::setUsername,
                label = { Text("Email address") },
                singleLine = true,
                enabled = !busy,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.Username + ContentType.EmailAddress }
            )
            TextField(
                value = password,
                onValueChange = viewModel::setPassword,
                label = { Text("Password") },
                singleLine = true,
                enabled = !busy,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { if (canSubmit) submit() }),
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { showPassword = !showPassword }) {
                        Icon(
                            if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (showPassword) "Hide password" else "Show password"
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.Password }
            )
                if (state is ImapTestState.Error) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.errorContainer)
                            .padding(12.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite }
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                        Text(
                            (state as ImapTestState.Error).message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                Button(onClick = submit, enabled = canSubmit, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                    Text(if (busy) "Connecting\u2026" else "Sign in", style = MaterialTheme.typography.titleMedium)
                }
                if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)))
        }
    }
}
