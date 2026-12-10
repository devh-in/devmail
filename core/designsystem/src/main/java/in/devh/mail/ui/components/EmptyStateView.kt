@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package `in`.devh.mail.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import `in`.devh.mail.ui.theme.MonoOpacity

@Composable
fun EmptyStateView(
    illustration: IllustrationType,
    title: String,
    subtitle: String,
    ctaText: String? = null,
    onCtaClick: (() -> Unit)? = null,
    isError: Boolean = false,
    modifier: Modifier = Modifier
) {
    `in`.devh.mail.ui.design.rememberDK()?.let { k ->
        `in`.devh.mail.ui.design.DesignMessage(k, title, subtitle, ctaText, onCtaClick, modifier)
        return
    }
    val ext = `in`.devh.mail.ui.theme.DevmailTheme.extendedColors
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 36.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Illustration sits on a soft "stage" so empty screens feel designed, not blank.
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .size(188.dp)
                .background(MaterialTheme.colorScheme.surfaceContainer, androidx.compose.foundation.shape.RoundedCornerShape(56.dp)),
            contentAlignment = Alignment.Center
        ) {
            MonoIllustration(type = illustration, size = 128.dp)
        }

        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = ext.onSurfaceMuted,
            textAlign = TextAlign.Center
        )

        if (ctaText != null && onCtaClick != null) {
            Spacer(modifier = Modifier.height(28.dp))
            Button(
                onClick = onCtaClick,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isError) MaterialTheme.colorScheme.error else ext.ink,
                    contentColor = if (isError) MaterialTheme.colorScheme.onError else ext.onInk
                ),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 28.dp, vertical = 14.dp)
            ) {
                Text(text = ctaText, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
