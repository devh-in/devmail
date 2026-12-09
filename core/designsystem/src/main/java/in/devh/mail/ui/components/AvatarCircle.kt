package `in`.devh.mail.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import coil.compose.AsyncImage
import `in`.devh.mail.ui.design.DevhProfiles

@Composable
fun AvatarCircle(
    photoUrl: String?,
    displayName: String,
    size: Dp,
    textStyle: TextStyle,
) {
    // The initial shows until the picture has loaded, and stays if it fails (404: no picture).
    var loaded by remember(photoUrl) { mutableStateOf(false) }
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        if (!loaded) InitialCircle(displayName, size, textStyle)
        if (!photoUrl.isNullOrEmpty()) {
            AsyncImage(
                model = photoUrl,
                contentDescription = displayName,
                contentScale = ContentScale.Crop,
                onSuccess = { loaded = true },
                onError = { loaded = false; if (photoUrl.startsWith(DevhProfiles.BASE)) DevhProfiles.miss(photoUrl) },
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
            )
        }
    }
}

@Composable
private fun InitialCircle(displayName: String, size: Dp, textStyle: TextStyle) {
    val hue = (displayName.lowercase().hashCode().toLong().let { if (it < 0) -it else it } % 360).toFloat()
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val avatarBg = Color.hsl(hue, 0.42f, if (dark) 0.26f else 0.86f)
    val avatarFg = Color.hsl(hue, 0.55f, if (dark) 0.86f else 0.26f)
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(avatarBg),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = displayName.firstOrNull()?.uppercase() ?: "?",
            style = textStyle,
            fontWeight = FontWeight.Bold,
            color = avatarFg
        )
    }
}
