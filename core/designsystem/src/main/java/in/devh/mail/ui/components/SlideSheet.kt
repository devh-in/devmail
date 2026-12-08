package `in`.devh.mail.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import `in`.devh.mail.ui.theme.cornerShape

/**
 * Floating bottom "slide sheet": a full-width [Dialog] anchored to the bottom of the
 * screen, with a drag handle, an optional title + divider header, an optional divider +
 * action row footer, and a scrim that dismisses on tap.
 *
 * This encapsulates the scaffolding that was previously copy-pasted across the settings,
 * template, picker, provider and attachment sheets so the individual sheets only need to
 * supply their own body [content].
 */
@Composable
fun SlideSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    contentPadding: PaddingValues = PaddingValues(vertical = 24.dp),
    actions: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val k = `in`.devh.mail.ui.design.rememberDK()
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                shape = if (k != null) (if (k.sharp) androidx.compose.ui.graphics.RectangleShape else androidx.compose.foundation.shape.RoundedCornerShape(26.dp)) else cornerShape(24.dp),
                color = if (k != null) k.surface else MaterialTheme.colorScheme.surface,
                contentColor = if (k != null) k.onSurface else MaterialTheme.colorScheme.onSurface,
                border = if (k != null && k.sharp) androidx.compose.foundation.BorderStroke(k.outlineW, k.outline) else null,
                shadowElevation = if (k != null) 0.dp else 8.dp,
                modifier = modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .padding(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
                    .clickable(onClick = {})
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(contentPadding),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (k == null || !k.sharp) Box(
                        modifier = Modifier
                            .width(32.dp)
                            .height(4.dp)
                            .background(
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                CircleShape
                            )
                    )
                    if (title != null) {
                        Spacer(modifier = Modifier.height(16.dp))
                        if (k != null) `in`.devh.mail.ui.design.DText(
                            if (k.style == `in`.devh.mail.ui.design.DesignStyle.SHELL) "# $title" else title,
                            if (k.style == `in`.devh.mail.ui.design.DesignStyle.SLAB) 26f else 18f,
                            if (k.style == `in`.devh.mail.ui.design.DesignStyle.SHELL) k.t.acc else k.onSurface,
                            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), weight = 700, family = k.family, ls = -0.02f
                        ) else Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    }
                    content()
                    if (actions != null) {
                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.End,
                            content = actions
                        )
                    }
                }
            }
        }
    }
}
