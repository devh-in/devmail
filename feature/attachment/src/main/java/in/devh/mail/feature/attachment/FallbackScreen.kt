@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package `in`.devh.mail.feature.attachment

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import `in`.devh.mail.ui.components.formatFileSize
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FallbackScreen(
    name: String,
    mimeType: String,
    size: Long,
    bytes: ByteArray?,
    onBack: () -> Unit
) {
    val context = LocalContext.current

    Scaffold(
        topBar = {
            `in`.devh.mail.ui.design.DevmailTopBar(name, onBack)
        }
    ) { padding ->
        val k = `in`.devh.mail.ui.design.rememberDK()
        if (k != null) {
            Column(Modifier.fillMaxSize().padding(padding).padding(28.dp), verticalArrangement = Arrangement.Center) {
                `in`.devh.mail.ui.design.DText("$ $name", 16f, k.fg, weight = 800, family = k.family, maxLines = 2)
                `in`.devh.mail.ui.design.DText("# " + (if (size > 0) formatFileSize(size) + " · " else "") + "no preview for this file type", 13f, k.dim, Modifier.padding(top = 8.dp), family = k.family, lh = 1.5f)
                if (bytes != null) `in`.devh.mail.ui.design.DesignButton(k, "open in app", {
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", cacheAttachment(context, name, bytes))
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, mimeType)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, "Open with..."))
                }, Modifier.padding(top = 20.dp))
            }
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.AttachFile,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.size(64.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (size > 0) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = formatFileSize(size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Preview not available for this file type.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Open in app
            if (bytes != null) {
                Button(
                    shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = {
                        val safeName = name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                        val dir = File(context.cacheDir, "attachments")
                        dir.mkdirs()
                        val file = File(dir, safeName)
                        file.writeBytes(bytes)
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            file
                        )
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, mimeType)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "Open with..."))
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("Open in App")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Download
            OutlinedButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = {
                // Trigger download via ACTION_VIEW with no target — saves to cache
                if (bytes != null) {
                    val safeName = name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    val dir = File(context.cacheDir, "attachments")
                    dir.mkdirs()
                    val file = File(dir, safeName)
                    file.writeBytes(bytes)
                }
            }) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text("Saved to device")
            }
        }
    }
}

private fun cacheAttachment(context: android.content.Context, name: String, bytes: ByteArray): File {
    val dir = File(context.cacheDir, "attachments").apply { mkdirs() }
    return File(dir, name.replace(Regex("[^a-zA-Z0-9._-]"), "_")).apply { writeBytes(bytes) }
}
