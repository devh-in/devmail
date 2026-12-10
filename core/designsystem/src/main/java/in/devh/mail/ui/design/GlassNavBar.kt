package `in`.devh.mail.ui.design

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.launch

/** One destination on a bottom bar. [action] makes it a button (More) instead of a tab. */
data class NavSpec(val label: String, val selectedIcon: ImageVector, val icon: ImageVector, val badge: Int = 0, val action: (() -> Unit)? = null)

/** Height of the glass pill; screens pad by [GlassBarHeight] + [GlassBarGap] + the system bar. */
val GlassBarHeight = 64.dp
val GlassBarGap = 12.dp

private val LocalTabScale = staticCompositionLocalOf { { 1f } }

/**
 * The liquid-glass bottom bar, built like Kyant0's LiquidBottomTabs (as in SukiSU Nova):
 *
 * - a capsule that blurs, saturates and refracts the page ([backdrop], recorded from it with
 *   `Modifier.layerBackdrop`), nudged sideways by the drag like a jelly;
 * - an invisible copy of the tabs tinted in the accent colour, recorded as a second backdrop;
 * - the drop: a lens over both, so the tab under it shows in the accent colour through
 *   refracting glass. Held, it swells, lifts a shadow and shows chromatic edges; dragged,
 *   it follows the finger, stretching with speed, and snaps to the nearest tab on release.
 *
 * A tab that is an [NavSpec.action] (More) fires instead of taking the drop. Refraction needs
 * Android 13 and blur Android 12; older phones get a frosted, near-opaque capsule.
 */
@Composable
fun GlassNavBar(
    items: List<NavSpec>,
    selected: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
) {
    val count = items.size.coerceAtLeast(1)
    val c = MaterialTheme.colorScheme
    val dark = c.surface.luminance() < 0.5f
    val accent = c.primary
    val glassy = Build.VERSION.SDK_INT >= 31
    val container = (if (dark) c.surfaceContainer else c.surfaceContainerLowest).copy(if (glassy) 0.4f else 0.92f)
    val content = c.onSurface
    val tabsBackdrop = rememberLayerBackdrop()
    val haptic = LocalHapticFeedback.current
    val currentItems by rememberUpdatedState(items)
    val currentSelect by rememberUpdatedState(onSelect)
    val currentSelected by rememberUpdatedState(selected)

    BoxWithConstraints(
        modifier.padding(horizontal = 20.dp).fillMaxWidth()
            // Swipes anywhere on the bar belong to the bar, not to the drawer behind it.
            .pointerInput(Unit) { detectHorizontalDragGestures { change, _ -> change.consume() } },
        contentAlignment = Alignment.CenterStart,
    ) {
        val density = LocalDensity.current
        val maxW = constraints.maxWidth.toFloat()
        val tabWidth = with(density) { (maxW - 8.dp.toPx()) / count }
        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val scope = rememberCoroutineScope()
        val offsetAnim = remember { Animatable(0f) }
        val panelOffset by remember(density, maxW) {
            derivedStateOf {
                val f = (offsetAnim.value / maxW).fastCoerceIn(-1f, 1f)
                with(density) { 4.dp.toPx() * f.sign * EaseOut.transform(abs(f)) }
            }
        }
        val last = (count - 1).toFloat()
        val home = { currentSelected.coerceIn(0, count - 1).toFloat() }

        /** A finished tap or drag on [index]: tabs move the drop, actions fire and the drop goes home. */
        fun activate(index: Int, drop: DampedDragAnimation) {
            val item = currentItems.getOrNull(index) ?: return
            val action = item.action
            if (action != null) {
                drop.animateToValue(home())
                action()
            } else {
                drop.animateToValue(index.toFloat())
                if (index != currentSelected) {
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    currentSelect(index)
                }
            }
        }

        val drop = remember(scope, count) {
            DampedDragAnimation(
                animationScope = scope,
                initialValue = home(),
                valueRange = 0f..last.coerceAtLeast(0.0001f),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 78f / 56f,
                onDragStarted = {},
                onDragStopped = {
                    val target = targetValue.fastRoundToInt().fastCoerceIn(0, count - 1)
                    activate(target, this)
                    scope.launch { offsetAnim.animateTo(0f, spring(1f, 300f, 0.5f)) }
                },
                onDrag = { _, amount ->
                    val before = targetValue.fastRoundToInt()
                    updateValue((targetValue + amount.x / tabWidth * if (isLtr) 1f else -1f).fastCoerceIn(0f, last))
                    if (targetValue.fastRoundToInt() != before) haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                    scope.launch { offsetAnim.snapTo(offsetAnim.value + amount.x) }
                },
            )
        }
        // Selection changed from outside (drawer, More sheet, back): glide there.
        LaunchedEffect(selected, drop) { if (selected >= 0 && drop.targetValue.fastRoundToInt() != selected) drop.animateToValue(selected.toFloat()) }
        // A destination not on the bar (picked from More) has no drop.
        val dropAlpha = remember { Animatable(if (selected >= 0) 1f else 0f) }
        LaunchedEffect(selected >= 0) { dropAlpha.animateTo(if (selected >= 0) 1f else 0f, spring(1f, 400f)) }

        val highlight = remember(scope, drop) {
            InteractiveHighlight(scope) { size, _ ->
                Offset(
                    if (isLtr) (drop.value + 0.5f) * tabWidth + panelOffset else size.width - (drop.value + 0.5f) * tabWidth + panelOffset,
                    size.height / 2f,
                )
            }
        }
        val tabs: @Composable RowScope.() -> Unit = {
            items.forEachIndexed { i, spec -> GlassTab(spec, i == selected, onClick = { activate(i, drop) }) }
        }

        // 1. The glass capsule with the tabs in the content colour.
        CompositionLocalProvider(LocalContentColor provides content) {
            Row(
                Modifier
                    .graphicsLayer { translationX = panelOffset }
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { Capsule() },
                        effects = {
                            vibrancy()
                            blur(8.dp.toPx())
                            lens(24.dp.toPx(), 24.dp.toPx())
                        },
                        layerBlock = {
                            val s = lerp(1f, 1f + 16.dp.toPx() / size.width, drop.pressProgress)
                            scaleX = s; scaleY = s
                        },
                        onDrawSurface = { drawRect(container) },
                    )
                    .then(highlight.modifier)
                    .height(GlassBarHeight)
                    .fillMaxWidth()
                    .padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = tabs,
            )
        }

        // 2. The same tabs in the accent colour, never shown, recorded for the drop to refract.
        CompositionLocalProvider(
            LocalTabScale provides { lerp(1f, 1.2f, drop.pressProgress) },
            LocalContentColor provides content,
        ) {
            Row(
                Modifier
                    .clearAndSetSemantics {}
                    .alpha(0f)
                    .layerBackdrop(tabsBackdrop)
                    .graphicsLayer { translationX = panelOffset }
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { Capsule() },
                        effects = {
                            val p = drop.pressProgress
                            vibrancy()
                            blur(8.dp.toPx())
                            lens(24.dp.toPx() * p, 24.dp.toPx() * p)
                        },
                        highlight = { Highlight.Default.copy(alpha = drop.pressProgress) },
                        onDrawSurface = { drawRect(container) },
                    )
                    .then(highlight.modifier)
                    .height(GlassBarHeight - 8.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .graphicsLayer(colorFilter = ColorFilter.tint(accent)),
                verticalAlignment = Alignment.CenterVertically,
                content = tabs,
            )
        }

        // 3. The drop.
        Box(
            Modifier
                .padding(horizontal = 4.dp)
                .graphicsLayer {
                    translationX = if (isLtr) drop.value * tabWidth + panelOffset else size.width - (drop.value + 1f) * tabWidth + panelOffset
                    alpha = dropAlpha.value
                }
                .then(highlight.gestureModifier)
                .then(drop.modifier)
                .drawBackdrop(
                    backdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop),
                    shape = { Capsule() },
                    effects = {
                        val p = drop.pressProgress
                        lens(10.dp.toPx() * p, 14.dp.toPx() * p, chromaticAberration = true)
                    },
                    highlight = { Highlight.Default.copy(alpha = drop.pressProgress) },
                    shadow = { Shadow(alpha = drop.pressProgress) },
                    innerShadow = { InnerShadow(radius = 8.dp * drop.pressProgress, alpha = drop.pressProgress) },
                    layerBlock = {
                        scaleX = drop.scaleX
                        scaleY = drop.scaleY
                        val v = drop.velocity / 10f
                        scaleX /= 1f - (v * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                        scaleY *= 1f - (v * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                    },
                    onDrawSurface = {
                        val p = drop.pressProgress
                        drawRect(if (dark) Color.White.copy(0.1f) else Color.Black.copy(0.1f), alpha = 1f - p)
                        drawRect(Color.Black.copy(alpha = 0.03f * p))
                    },
                )
                .height(GlassBarHeight - 8.dp)
                .fillMaxWidth(1f / count),
        )
    }
}

@Composable
private fun RowScope.GlassTab(spec: NavSpec, selected: Boolean, onClick: () -> Unit) {
    val scale = LocalTabScale.current
    val tint = LocalContentColor.current
    Column(
        Modifier
            .clip(Capsule())
            .clickable(interactionSource = null, indication = null, role = if (spec.action != null) Role.Button else Role.Tab, onClick = onClick)
            .fillMaxHeight()
            .weight(1f)
            .graphicsLayer { val s = scale(); scaleX = s; scaleY = s },
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val icon: @Composable () -> Unit = { Icon(if (selected) spec.selectedIcon else spec.icon, contentDescription = spec.label, tint = tint, modifier = Modifier.size(24.dp)) }
        if (spec.badge > 0) BadgedBox(badge = { Badge { Text(if (spec.badge > 99) "99+" else spec.badge.toString()) } }) { icon() } else icon()
        Text(spec.label, color = tint, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
    }
}
