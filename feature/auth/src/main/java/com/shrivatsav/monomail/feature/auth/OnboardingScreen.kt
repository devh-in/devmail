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
        Column(Modifier.safeDrawingPadding().padding(32.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text("DEVMAIL", style = MaterialTheme.typography.labelLarge)
            Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                Icon(painterResource(R.drawable.ic_signin_mark), contentDescription = null,
                    modifier = Modifier.size(96.dp), tint = MaterialTheme.colorScheme.primary)
                Text("Your mail.\nYour space.", style = MaterialTheme.typography.displayMedium)
                Text("A quieter inbox for your everyday conversations.", style = MaterialTheme.typography.bodyLarge)
            }
            Button(onClick = onFinishOnboarding, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text("Get started")
            }
        }
    }
}
