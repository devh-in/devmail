package `in`.devh.mail.ui.design

import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

const val TNUM = "tnum"

/** Text with the artboards' units: size in px-as-dp, letter spacing in em, line height as a multiple. */
@Composable
fun DText(
    text: String, size: Float, color: Color, modifier: Modifier = Modifier,
    weight: Int = 400, family: FontFamily? = null, ls: Float = 0f, lh: Float = 0f,
    maxLines: Int = Int.MAX_VALUE, tabular: Boolean = false, align: androidx.compose.ui.text.style.TextAlign? = null,
) {
    Text(
        text, modifier = modifier, color = color, maxLines = maxLines,
        overflow = if (maxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis,
        textAlign = align,
        style = TextStyle(
            fontFamily = family, fontWeight = FontWeight(weight), fontSize = size.sp,
            letterSpacing = (ls * size).sp,
            lineHeight = if (lh > 0f) (lh * size).sp else TextUnit.Unspecified,
            fontFeatureSettings = if (tabular) TNUM else null,
            platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
        )
    )
}

fun Modifier.press(onClick: () -> Unit, label: String? = null, onLong: (() -> Unit)? = null): Modifier =
    this.combinedClickable(onClick = onClick, onLongClick = onLong).let { if (label != null) it.semantics { contentDescription = label } else it }

fun Modifier.bTop(w: Dp, c: Color): Modifier = this.drawBehind {
    drawRect(c, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Size(size.width, w.toPx()))
}
fun Modifier.bBottom(w: Dp, c: Color): Modifier = this.drawBehind {
    val h = w.toPx(); drawRect(c, androidx.compose.ui.geometry.Offset(0f, size.height - h), androidx.compose.ui.geometry.Size(size.width, h))
}
fun Modifier.bLeft(w: Dp, c: Color): Modifier = this.drawBehind {
    drawRect(c, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Size(w.toPx(), size.height))
}
fun Modifier.bRight(w: Dp, c: Color): Modifier = this.drawBehind {
    val wd = w.toPx(); drawRect(c, androidx.compose.ui.geometry.Offset(size.width - wd, 0f), androidx.compose.ui.geometry.Size(wd, size.height))
}

/** A bare text field in a design's type, with a placeholder. */
@Composable
fun DField(
    value: String, onChange: (String) -> Unit, placeholder: String, ink: Color, dim: Color, family: FontFamily?,
    size: Float = 16f, weight: Int = 400, modifier: Modifier = Modifier, enabled: Boolean = true,
    password: Boolean = false, keyboard: KeyboardOptions = KeyboardOptions.Default, actions: KeyboardActions = KeyboardActions.Default,
    cursor: Color = ink, lines: Int = 1,
) {
    // Own the text + cursor locally and sync from outside only when the outside value really differs.
    // The plain String overload fights a ViewModel that updates a frame later, which drops characters and the cursor.
    var tfv by remember { androidx.compose.runtime.mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(value)) }
    if (tfv.text != value) tfv = androidx.compose.ui.text.input.TextFieldValue(value, androidx.compose.ui.text.TextRange(value.length))
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    Box(
        modifier.heightIn(min = 40.dp).then(
            if (enabled) Modifier.clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) { focus.requestFocus() } else Modifier
        ),
        contentAlignment = Alignment.CenterStart
    ) {
        if (value.isEmpty()) DText(placeholder, size, dim, family = family, weight = weight)
        BasicTextField(
            value = tfv, onValueChange = { tfv = it; if (it.text != value) onChange(it.text) }, singleLine = lines == 1, maxLines = lines, enabled = enabled,
            textStyle = TextStyle(color = ink, fontFamily = family, fontSize = size.sp, fontWeight = FontWeight(weight)),
            cursorBrush = SolidColor(cursor), keyboardOptions = keyboard, keyboardActions = actions,
            visualTransformation = if (password) androidx.compose.ui.text.input.PasswordVisualTransformation() else VisualTransformation.None,
            modifier = Modifier.fillMaxWidth().focusRequester(focus)
        )
    }
}
