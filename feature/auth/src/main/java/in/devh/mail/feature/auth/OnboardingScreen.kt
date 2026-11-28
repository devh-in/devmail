package `in`.devh.mail.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val HeroTop = Color(0xFF0B5F59)
private val HeroBottom = Color(0xFF0F766E)
private val Mint = Color(0xFF5ED6C8)

@Composable
fun OnboardingScreen(onFinishOnboarding: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Brand hero
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1.05f)
                .background(
                    Brush.verticalGradient(listOf(HeroTop, HeroBottom)),
                    RoundedCornerShape(bottomStart = 40.dp, bottomEnd = 40.dp)
                )
                .statusBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
                BrandTile(size = 112.dp, tile = Color.White.copy(alpha = 0.14f), mark = Color.White)
                Text(
                    "Devmail",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    "Mail for your devh.in address",
                    style = MaterialTheme.typography.titleMedium,
                    color = Mint
                )
            }
        }
        // Value props + CTA
        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 520.dp)
                .align(Alignment.CenterHorizontally)
                .padding(horizontal = 28.dp)
                .navigationBarsPadding()
                .padding(top = 28.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Feature(Icons.Rounded.NotificationsActive, "Instant notifications", "New mail the moment it lands, with reply, archive and mark-read actions.")
                Feature(Icons.Rounded.Bolt, "Fast and quiet", "A clean inbox that syncs in the background without nagging you.")
                Feature(Icons.Rounded.Lock, "Private by design", "Talks only to mail.devh.in. Your password stays encrypted on this device.")
            }
            Button(
                onClick = onFinishOnboarding,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = RoundedCornerShape(18.dp)
            ) { Text("Get started", style = MaterialTheme.typography.titleMedium) }
        }
    }
}

@Composable
private fun Feature(icon: ImageVector, title: String, body: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier.size(44.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(22.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
