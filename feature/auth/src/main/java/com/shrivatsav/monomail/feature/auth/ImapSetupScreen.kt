package com.shrivatsav.monomail.feature.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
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

    LaunchedEffect(prefillEmail) {
        if (!prefillEmail.isNullOrBlank()) viewModel.setUsername(prefillEmail)
    }
    LaunchedEffect(state) {
        if (state is ImapTestState.Verified) viewModel.startInitialSync(onSetupComplete)
    }

    Scaffold(topBar = {
        TopAppBar(title = { Text("DEVMAIL") }, navigationIcon = {
            if (onBack != null) IconButton(onClick = onBack, enabled = !busy) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
        })
    }) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().imePadding()
                .verticalScroll(rememberScrollState()).padding(24.dp).widthIn(max = 480.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_signin_mark), contentDescription = null,
                modifier = Modifier.size(72.dp), tint = MaterialTheme.colorScheme.primary)
            Text("Welcome back.", style = MaterialTheme.typography.displaySmall)
            Text("Your Devmail inbox awaits.", style = MaterialTheme.typography.titleMedium)
            Text("Sign in with your full email address and account password.")
            Text("Securely connected to mail.devh.in", style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(
                value = username, onValueChange = viewModel::setUsername,
                label = { Text("Email address") }, singleLine = true, enabled = !busy,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = password, onValueChange = viewModel::setPassword,
                label = { Text("Password") }, singleLine = true, enabled = !busy,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (showPassword) "Hide password" else "Show password")
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            if (state is ImapTestState.Error) {
                Text((state as ImapTestState.Error).message, color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            Button(
                onClick = viewModel::testCredentials,
                enabled = !busy && username.isNotBlank() && password.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text(if (busy) "Connecting…" else "Sign in") }
            if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
    }
}
