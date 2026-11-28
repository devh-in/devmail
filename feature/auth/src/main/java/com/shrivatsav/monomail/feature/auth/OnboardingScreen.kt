package com.shrivatsav.monomail.feature.auth

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

@Composable
fun OnboardingScreen(onFinishOnboarding: () -> Unit) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier.widthIn(max = 520.dp).fillMaxSize().padding(horizontal = 32.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Devmail", style = MaterialTheme.typography.titleMedium)
                Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    Icon(
                        painterResource(R.drawable.ic_signin_mark), contentDescription = null,
                        modifier = Modifier.size(96.dp), tint = MaterialTheme.colorScheme.primary
                    )
                    Text("Mail for\nmail.devh.in", style = MaterialTheme.typography.displayMedium)
                    Text(
                        "A fast, quiet inbox with instant new-mail notifications, built only for your devh.in address.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(onClick = onFinishOnboarding, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Text("Get started")
                }
            }
        }
    }
}
