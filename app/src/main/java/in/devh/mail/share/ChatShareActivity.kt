package `in`.devh.mail.share

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import `in`.devh.mail.MainActivity
import `in`.devh.mail.feature.chat.ChatShare
import `in`.devh.mail.feature.chat.ChatState
import `in`.devh.mail.feature.chat.SharedFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * "devh Chat" in the system share sheet. Copies what was shared into the cache (the sharing
 * app's read permission ends with this activity), hands it to Chat, which asks where to send it.
 */
class ChatShareActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val i = intent
        val uris: List<Uri> = when (i?.action) {
            Intent.ACTION_SEND_MULTIPLE -> i.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
            Intent.ACTION_SEND -> listOfNotNull(i.getParcelableExtra(Intent.EXTRA_STREAM))
            else -> emptyList()
        }
        val text = listOfNotNull(i?.getStringExtra(Intent.EXTRA_SUBJECT)?.takeIf { uris.isEmpty() }, i?.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString())
            .filter { it.isNotBlank() }.distinct().joinToString("\n")
        if (uris.isEmpty() && text.isBlank()) { finish(); return }
        lifecycleScope.launch {
            val files = withContext(Dispatchers.IO) { uris.mapNotNull { copy(it) } }
            if (uris.isNotEmpty() && files.isEmpty()) {
                Toast.makeText(this@ChatShareActivity, "Couldn't read what was shared", Toast.LENGTH_SHORT).show()
                finish(); return@launch
            }
            if (files.size < uris.size) Toast.makeText(this@ChatShareActivity, "Some files were over 100 MB or unreadable", Toast.LENGTH_SHORT).show()
            ChatState.pendingShare.value = ChatShare(text, files)
            startActivity(Intent(this@ChatShareActivity, MainActivity::class.java).setAction(ACTION).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
            finish()
        }
    }

    private fun copy(uri: Uri): SharedFile? = runCatching {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "file"
        var size = -1L
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                c.getString(0)?.let { name = it }
                if (!c.isNull(1)) size = c.getLong(1)
            }
        }
        if (size > MAX) return null
        val dir = File(cacheDir, "share").apply { mkdirs() }
        val out = File(dir, "${System.nanoTime()}-${name.replace('/', '_')}")
        val n = contentResolver.openInputStream(uri)?.use { input -> out.outputStream().use { input.copyTo(it) } } ?: return null
        if (n > MAX || n == 0L) { out.delete(); return null }
        SharedFile(out.path, name, contentResolver.getType(uri) ?: "application/octet-stream", n)
    }.getOrNull()

    companion object {
        const val ACTION = "in.devh.mail.chat.SHARE"
        private const val MAX = 100L * 1024 * 1024
    }
}
