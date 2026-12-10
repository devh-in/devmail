package `in`.devh.mail.ui.design

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * A page inside a feature host (a chat conversation, an event, a form, a folder) that answers the
 * predictive-back swipe: while the finger moves the page shrinks toward the opposite edge with
 * rounded corners, as in the system back preview; letting go goes back, cancelling springs it home.
 * Replaces a plain BackHandler around the same content. Shell gets the gesture without the motion.
 */
@Composable
fun PredictiveBackPage(
    enabled: Boolean = true,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shell = isShell
    val progress = remember { Animatable(0f) }
    var edge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    val scope = rememberCoroutineScope()
    PredictiveBackHandler(enabled) { events ->
        try {
            events.collect { e ->
                edge = e.swipeEdge
                progress.snapTo(FastOutSlowInEasing.transform(e.progress))
            }
            onBack()
            progress.snapTo(0f)
        } catch (c: CancellationException) {
            scope.launch { progress.animateTo(0f) }
            throw c
        }
    }
    Box(
        modifier.graphicsLayer {
            val p = if (shell) 0f else progress.value
            if (p > 0f) {
                val s = 1f - 0.1f * p
                scaleX = s; scaleY = s
                translationX = (if (edge == BackEventCompat.EDGE_LEFT) 1f else -1f) * 16.dp.toPx() * p
                shape = RoundedCornerShape(32.dp * p)
                clip = true
            }
        },
    ) { content() }
}
