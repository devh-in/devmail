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
import androidx.compose.material.icons.rounded.Lock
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight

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

    val inkColor = Color(0xFF0A0E0D)
    val onInk = Color(0xFFEFF2EE)
    val citron = Color(0xFFD9F36B)
    val fieldColors = TextFieldDefaults.colors(
        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent,
        errorIndicatorColor = Color.Transparent,
    )
    val fieldShape = RoundedCornerShape(18.dp)

    Box(
        Modifier
            .fillMaxSize()
            .background(inkColor)
            .background(Brush.radialGradient(listOf(Color(0xFF0E7A66).copy(alpha = 0.40f), Color.Transparent), center = Offset(200f, 120f), radius = 900f))
    ) {
        Column(Modifier.fillMaxSize().imePadding()) {
            // Ink hero: brand, serif greeting, back affordance.
            Column(Modifier.statusBarsPadding().padding(horizontal = 24.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onBack != null) {
                        IconButton(onClick = onBack, enabled = !busy) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = onInk)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    BrandTile(size = 44.dp)
                }
                Spacer(Modifier.height(20.dp))
                Text("Welcome back.", style = MaterialTheme.typography.displayMedium, color = onInk)
                Spacer(Modifier.height(8.dp))
                Text("Sign in to your Devmail address.", style = MaterialTheme.typography.bodyLarge, color = onInk.copy(alpha = 0.66f))
                Spacer(Modifier.height(28.dp))
            }

            // Form sheet sliding up over the hero.
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp))
                    .background(MaterialTheme.colorScheme.background)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 28.dp)
                    .widthIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("EMAIL", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = androidx.compose.ui.unit.TextUnit(1.4f, androidx.compose.ui.unit.TextUnitType.Sp))
                    TextField(
                        value = username,
                        onValueChange = viewModel::setUsername,
                        placeholder = { Text("you") },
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
                        shape = fieldShape,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp)
                            .semantics { contentType = ContentType.Username + ContentType.EmailAddress }
                    )
                    if ('@' !in username) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ImapAccountConfig.SUPPORTED_DOMAINS.forEach { d ->
                                FilterChip(
                                    selected = d == domain,
                                    onClick = { viewModel.setDomain(d) },
                                    enabled = !busy,
                                    shape = RoundedCornerShape(50),
                                    label = { Text("@$d") }
                                )
                            }
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("PASSWORD", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = androidx.compose.ui.unit.TextUnit(1.4f, androidx.compose.ui.unit.TextUnitType.Sp))
                    TextField(
                        value = password,
                        onValueChange = viewModel::setPassword,
                        placeholder = { Text("Your password") },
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
                        shape = fieldShape,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp)
                            .semantics { contentType = ContentType.Password }
                    )
                }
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
                Button(
                    onClick = submit,
                    enabled = canSubmit,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = inkColor, contentColor = citron,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.fillMaxWidth().height(60.dp)
                ) { Text(if (busy) "Connecting\u2026" else "Sign in", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
                if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp).padding(top = 2.dp))
                    Text(
                        "Your password is stored encrypted on this device and sent only to the Devmail mail server (mail.devh.in) over TLS.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
