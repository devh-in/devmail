package `in`.devh.mail.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Material controls that turn square and monospaced in Shell. On Material they are the plain M3 ones.

/** A dialog or inline text button: `[label]` in Shell. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DevmailTextButton(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shapes: ButtonShapes? = null, contentPadding: PaddingValues? = null,
    shape: androidx.compose.ui.graphics.Shape? = null, colors: ButtonColors? = null, content: @Composable RowScope.() -> Unit,
) {
    val k = rememberDK()
    if (k == null) {
        val pad = contentPadding ?: ButtonDefaults.TextButtonContentPadding
        val tint = colors ?: ButtonDefaults.textButtonColors()
        if (shapes != null) TextButton(onClick = onClick, shapes = shapes, modifier = modifier, enabled = enabled, colors = tint, contentPadding = pad, content = content)
        else TextButton(onClick = onClick, modifier = modifier, enabled = enabled, shape = shape ?: ButtonDefaults.textShape, colors = tint, contentPadding = pad, content = content)
        return
    }
    val ink = k.fg.copy(alpha = if (enabled) 1f else .4f)
    Row(
        modifier.then(if (enabled) Modifier.press(onClick) else Modifier).padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides ink) {
            ProvideTextStyle(TextStyle(fontFamily = k.family, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ink)) {
                Text("[")
                content()
                Text("]")
            }
        }
    }
}

/** A slider; in Shell a ruled track with a block for a thumb. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevmailSlider(
    value: Float, onValueChange: (Float) -> Unit, valueRange: ClosedFloatingPointRange<Float>, steps: Int,
    modifier: Modifier = Modifier, colors: SliderColors = SliderDefaults.colors(),
) {
    val k = rememberDK()
    if (k == null) { Slider(value = value, onValueChange = onValueChange, valueRange = valueRange, steps = steps, modifier = modifier, colors = colors); return }
    Slider(
        value = value, onValueChange = onValueChange, valueRange = valueRange, steps = steps, modifier = modifier,
        thumb = { Box(Modifier.size(width = 10.dp, height = 22.dp).background(k.fg)) },
        track = { state ->
            val span = state.valueRange.endInclusive - state.valueRange.start
            val done = if (span > 0f) ((state.value - state.valueRange.start) / span).coerceIn(0f, 1f) else 0f
            Box(Modifier.fillMaxWidth().height(2.dp).background(k.t.line)) { Box(Modifier.fillMaxWidth(done).fillMaxHeight().background(k.fg)) }
        },
    )
}
