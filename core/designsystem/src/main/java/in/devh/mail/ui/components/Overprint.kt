package `in`.devh.mail.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import `in`.devh.mail.ui.theme.DevmailTheme

/**
 * The product's signature move: a title printed in two spot inks that are slightly out of register.
 * The orange plate sits a few dp down and right of the blue plate, like a misaligned riso pass.
 * Use for the one screen title, never for body text.
 */
@Composable
fun OverprintText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.displaySmall,
    offset: Dp = 3.dp,
) {
    val ext = DevmailTheme.extendedColors
    Box(modifier) {
        Text(
            text, style = style, color = ext.highlight, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.offset(x = offset, y = offset * 0.66f)
        )
        Text(text, style = style, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Unread marker: two ink dots overlapping, the overlap showing the overprint colour. */
@Composable
fun OverprintDot(modifier: Modifier = Modifier, size: Dp = 12.dp) {
    val ext = DevmailTheme.extendedColors
    val blue = MaterialTheme.colorScheme.primary
    Canvas(modifier.size(size).graphicsLayer(compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen)) {
        val r = this.size.minDimension * 0.34f
        val a = Offset(r, this.size.height / 2f)
        val b = Offset(this.size.width - r, this.size.height / 2f)
        drawCircle(blue, r, a)
        // Multiply: where the orange plate lands on the blue one, the overlap prints dark, like real overprint.
        drawCircle(ext.highlight, r, b, blendMode = BlendMode.Multiply)
    }
}
