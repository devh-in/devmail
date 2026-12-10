package `in`.devh.mail.ui.design

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.shapes.Capsule
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** One destination on a bottom bar. */
data class NavSpec(val label: String, val selectedIcon: ImageVector, val icon: ImageVector, val badge: Int = 0)

/** Height of the glass pill; screens pad by [GlassBarHeight] + [GlassBarGap] + the system bar. */
val GlassBarHeight = 64.dp
val GlassBarGap = 12.dp

/**
 * The liquid-glass bottom bar: a floating capsule that blurs, saturates and refracts the page
 * under it ([backdrop] must be recorded from that page with `Modifier.layerBackdrop`). The
 * selection is a liquid drop that springs between tabs, stretches with its speed, swells while
 * held, and can be dragged across the bar. Full refraction needs Android 13, blur Android 12;
 * older phones get a frosted, near-opaque capsule.
 */
@Composable
fun GlassNavBar(
    items: List<NavSpec>,
    selected: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
) {
    val c = MaterialTheme.colorScheme
    val dark = LocalDesignDark.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val onSelectNow by rememberUpdatedState(onSelect)

    // Indicator position in tab units, and how "held" it is (0 resting, 1 pressed or dragged).
    val pos = remember { Animatable(selected.toFloat()) }
    val press = remember { Animatable(0f) }
    val travel = spring<Float>(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow)
    LaunchedEffect(selected) { if (press.value == 0f) pos.animateTo(selected.toFloat(), travel) }

    val surface = if (Build.VERSION.SDK_INT >= 31) c.surfaceContainer.copy(alpha = if (dark) 0.42f else 0.55f) else c.surfaceContainer.copy(alpha = 0.94f)
    val drop = c.secondaryContainer.copy(alpha = if (Build.VERSION.SDK_INT >= 31) 0.78f else 1f)

    BoxWithConstraints(
        modifier
            .widthIn(max = 440.dp)
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .height(GlassBarHeight),
    ) {
        val pad = 4.dp
        val tabW = (maxWidth - pad * 2) / items.size
        val tabPx = with(density) { tabW.toPx() }
        fun go(i: Int) {
            val t = i.coerceIn(0, items.lastIndex)
            if (t != selected) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onSelectNow(t)
            scope.launch { pos.animateTo(t.toFloat(), travel) }
        }

        // The glass itself.
        Box(
            Modifier
                .matchParentSize()
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { Capsule() },
                    effects = {
                        vibrancy()
                        blur(6.dp.toPx())
                        lens(14.dp.toPx(), 28.dp.toPx())
                    },
                    highlight = { Highlight.Default.copy(alpha = if (dark) 0.55f else 0.9f) },
                    layerBlock = {
                        val s = 1f + 0.03f * press.value
                        scaleX = s; scaleY = s
                    },
                    onDrawSurface = { drawRect(surface) },
                )
        )

        // The liquid drop under the selected tab.
        Box(
            Modifier
                .padding(pad)
                .width(tabW)
                .fillMaxHeight()
                .graphicsLayer {
                    translationX = pos.value * tabPx
                    val v = (abs(pos.velocity) / 12f).coerceAtMost(0.22f)
                    val swell = 1f + 0.1f * press.value
                    scaleX = swell * (1f + v)
                    scaleY = swell * (1f - v * 0.6f)
                }
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { Capsule() },
                    effects = {
                        if (press.value > 0.01f) lens(8.dp.toPx() * press.value, 16.dp.toPx() * press.value, depthEffect = true, chromaticAberration = true)
                    },
                    highlight = { Highlight.Default.copy(alpha = 0.35f + 0.5f * press.value) },
                    shadow = null,
                    onDrawSurface = { drawRect(drop.copy(alpha = drop.alpha * (1f - 0.55f * press.value))) },
                ),
        )

        Row(
            Modifier.matchParentSize().padding(pad).selectableGroup()
                .pointerInput(items.size, tabPx) {
                    detectHorizontalDragGestures(
                        onDragStart = { scope.launch { press.animateTo(1f, spring(stiffness = Spring.StiffnessMedium)) } },
                        onDragEnd = {
                            val i = pos.value.roundToInt()
                            scope.launch { press.animateTo(0f, spring(dampingRatio = 0.5f)) }
                            go(i)
                        },
                        onDragCancel = {
                            scope.launch { press.animateTo(0f); pos.animateTo(selected.toFloat(), travel) }
                        },
                    ) { change, dx ->
                        change.consume()
                        scope.launch { pos.snapTo((pos.value + dx / tabPx).coerceIn(-0.15f, items.lastIndex + 0.15f)) }
                    }
                },
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { i, item ->
                val on = i == selected
                val bounce = remember { Animatable(1f) }
                LaunchedEffect(on) { if (on) { bounce.snapTo(0.72f); bounce.animateTo(1f, spring(dampingRatio = 0.38f, stiffness = Spring.StiffnessMedium)) } }
                Column(
                    Modifier
                        .width(tabW)
                        .fillMaxHeight()
                        .semantics { role = Role.Tab; this.selected = on; onClick { go(i); true } }
                        .pointerInput(i) {
                            detectTapGestures(
                                onPress = {
                                    scope.launch { press.animateTo(1f, spring(stiffness = Spring.StiffnessMedium)) }
                                    tryAwaitRelease()
                                    scope.launch { press.animateTo(0f, spring(dampingRatio = 0.5f)) }
                                },
                                onTap = { go(i) },
                            )
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    val tint = if (on) c.onSecondaryContainer else c.onSurface
                    BadgedBox(badge = {
                        if (item.badge > 0) Badge(containerColor = c.error, contentColor = c.onError) { Text(if (item.badge > 99) "99+" else "${item.badge}") }
                    }) {
                        Icon(
                            if (on) item.selectedIcon else item.icon,
                            contentDescription = if (item.badge > 0) "${item.label}, ${item.badge} unread" else item.label,
                            tint = tint,
                            modifier = Modifier.size(24.dp).graphicsLayer { scaleX = bounce.value; scaleY = bounce.value },
                        )
                    }
                    Text(
                        item.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                        color = tint,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}
