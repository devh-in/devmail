package `in`.devh.mail.feature.auth

import androidx.compose.foundation.layout.*
import `in`.devh.mail.core.network.provider.imap.ImapAccountConfig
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

/** Sign in to mail.devh.in. Typing just the part before "@" is enough; "@devh.in" is added for you. */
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
    val domain by viewModel.domain.collectAsState()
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

    Scaffold(topBar = {
        TopAppBar(
            title = {},
            navigationIcon = {
                if (onBack != null) IconButton(onClick = onBack, enabled = !busy) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            }
        )
    }) { padding ->
        Box(
            modifier = Modifier.padding(padding).fillMaxSize().imePadding()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                BrandTile(size = 72.dp)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Welcome back", style = MaterialTheme.typography.displaySmall, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    Text(
                        "Sign in with your Devmail address.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = username,
                    onValueChange = viewModel::setUsername,
                    label = { Text("Email or username") },
                    singleLine = true,
                    enabled = !busy,
                    suffix = { if ('@' !in username) Text("@$domain") },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                        .semantics { contentType = ContentType.Username + ContentType.EmailAddress }
                )
                if ('@' !in username) {
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ImapAccountConfig.SUPPORTED_DOMAINS.forEach { d ->
                            FilterChip(
                                selected = d == domain,
                                onClick = { viewModel.setDomain(d) },
                                enabled = !busy,
                                label = { Text("@$d") }
                            )
                        }
                    }
                }
                OutlinedTextField(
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
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password"
                            )
                        }
                    },
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                        .semantics { contentType = ContentType.Password }
                )
                if (state is ImapTestState.Error) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Text(
                            (state as ImapTestState.Error).message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                Button(
                    onClick = submit,
                    enabled = canSubmit,
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                ) { Text(if (busy) "Connecting…" else "Sign in") }
                if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(
                    "Your password is stored encrypted on this device and sent only to the Devmail mail server (mail.devh.in) over TLS.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
