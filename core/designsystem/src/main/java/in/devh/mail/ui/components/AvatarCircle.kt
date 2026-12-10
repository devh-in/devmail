package `in`.devh.mail.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import `in`.devh.mail.ui.design.DevhShapes
import `in`.devh.mail.ui.design.isShell

/**
 * A person: their photo, or their initial on a cookie-shaped container (Material; one of the
 * scheme's three container colours, picked by name so a person keeps theirs), or in a ruled
 * square (Shell).
 */
@Composable
fun AvatarCircle(
    photoUrl: String?,
    displayName: String,
    size: Dp,
    textStyle: TextStyle,
) {
    val shape = DevhShapes.avatar
    if (!photoUrl.isNullOrEmpty()) {
        AsyncImage(model = photoUrl, contentDescription = displayName, modifier = Modifier.size(size).clip(shape))
        return
    }
    val c = MaterialTheme.colorScheme
    val shell = isShell
    val (bg, fg) = when (Math.floorMod(displayName.lowercase().hashCode(), 3)) {
        0 -> c.primaryContainer to c.onPrimaryContainer
        1 -> c.secondaryContainer to c.onSecondaryContainer
        else -> c.tertiaryContainer to c.onTertiaryContainer
    }
    Box(
        modifier = Modifier.size(size).then(if (shell) Modifier.border(1.dp, c.outlineVariant) else Modifier.clip(shape).background(bg)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = displayName.trim().firstOrNull()?.uppercase() ?: "?",
            style = textStyle,
            fontWeight = FontWeight.Bold,
            color = if (shell) c.onSurface else fg
        )
    }
}
