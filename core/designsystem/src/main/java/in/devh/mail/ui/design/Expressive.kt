package `in`.devh.mail.ui.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** True when the Shell look is active. */
val isShell: Boolean
    @Composable get() = LocalDesignStyle.current == DesignStyle.SHELL

/**
 * Expressive shapes for Material, flat squares for Shell. Avatars are 9-sided cookies,
 * group/room marks are 4-sided cookies, hero icons are clovers, and buttons stay pill-shaped.
 */
object DevhShapes {
    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    val avatar: Shape @Composable get() = if (isShell) RectangleShape else MaterialShapes.Cookie9Sided.toShape()
    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    val group: Shape @Composable get() = if (isShell) RectangleShape else MaterialShapes.Cookie4Sided.toShape()
    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    val hero: Shape @Composable get() = if (isShell) RectangleShape else MaterialShapes.Clover4Leaf.toShape()
    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    val sunny: Shape @Composable get() = if (isShell) RectangleShape else MaterialShapes.Sunny.toShape()
    /** The rounded-square "squircle" used for cards and tiles. */
    val squircle: Shape @Composable get() = if (isShell) RectangleShape else MaterialTheme.shapes.extraLarge
}

/**
 * The expressive "jiggle": a springy squash on press and an overshooting bounce back on
 * release. No-op on Shell, where nothing moves. Pass the clickable's [interactionSource].
 */
fun Modifier.jiggle(interactionSource: MutableInteractionSource, pressedScale: Float = 0.92f): Modifier = composed {
    if (isShell) return@composed this
    val scale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { i ->
            when (i) {
                is PressInteraction.Press -> scope.launch { scale.animateTo(pressedScale, spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMedium)) }
                is PressInteraction.Release, is PressInteraction.Cancel -> scope.launch {
                    scale.animateTo(1f, spring(dampingRatio = 0.32f, stiffness = Spring.StiffnessMediumLow))
                }
            }
        }
    }
    this.graphicsLayer { scaleX = scale.value; scaleY = scale.value }
}

/** Loading: the expressive morphing indicator on Material, a blinking `loading…_` on Shell. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DevhLoading(modifier: Modifier = Modifier, label: String = "Loading", contained: Boolean = false) {
    val k = rememberDK()
    if (k != null) { DesignLoading(k, label, modifier); return }
    Box(modifier, contentAlignment = Alignment.Center) {
        if (contained) ContainedLoadingIndicator() else LoadingIndicator()
    }
}

/** Top-level tabs (Chats / Calls, My files / Shared …): PrimaryTabRow on Material, `[Chats]  Calls` on Shell. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevhTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val k = rememberDK()
    if (k != null) {
        Row(modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            labels.forEachIndexed { i, l -> DesignChip(k, l, i == selected, { onSelect(i) }) }
        }
        return
    }
    PrimaryTabRow(selectedTabIndex = selected, modifier = modifier, containerColor = MaterialTheme.colorScheme.background) {
        labels.forEachIndexed { i, l -> Tab(selected = i == selected, onClick = { onSelect(i) }, text = { Text(l, maxLines = 1) }) }
    }
}

/** Filters inside a page (All / Open / Closed …): SecondaryTabRow (scrollable past four) on Material, chips on Shell. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevhFilterTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val k = rememberDK()
    if (k != null) {
        Row(modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            labels.forEachIndexed { i, l -> DesignChip(k, l.lowercase(), i == selected, { onSelect(i) }) }
        }
        return
    }
    val tabs: @Composable () -> Unit = {
        labels.forEachIndexed { i, l -> Tab(selected = i == selected, onClick = { onSelect(i) }, text = { Text(l, maxLines = 1) }) }
    }
    if (labels.size > 4) SecondaryScrollableTabRow(selectedTabIndex = selected, modifier = modifier, containerColor = MaterialTheme.colorScheme.background, edgePadding = 12.dp, tabs = tabs)
    else SecondaryTabRow(selectedTabIndex = selected, modifier = modifier, containerColor = MaterialTheme.colorScheme.background, tabs = tabs)
}

/** A shape-masked icon badge: cookie on Material in a container colour, bordered square on Shell. */
@Composable
fun DevhBadgeIcon(size: Dp, shape: Shape = DevhShapes.group, container: Color = MaterialTheme.colorScheme.secondaryContainer, content: @Composable () -> Unit) {
    val k = rememberDK()
    val m = if (k != null) Modifier.size(size).border(1.dp, k.t.line)
    else Modifier.size(size).clip(shape).background(container)
    Box(m, contentAlignment = Alignment.Center) { content() }
}

/**
 * Click with the expressive feel: a spring squash while pressed, an overshooting release, a
 * ripple clipped to [shape] and a light haptic tick. Plain click on Shell.
 */
fun Modifier.expressiveClick(
    shape: Shape? = null,
    pressedScale: Float = 0.95f,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val base = if (shape != null) this.jiggle(src, pressedScale).clip(shape) else this.jiggle(src, pressedScale)
    base.combinedClickable(
        interactionSource = src,
        indication = androidx.compose.material3.ripple(),
        onLongClick = onLongClick?.let { l -> { haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress); l() } },
        onClick = { haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.ContextClick); onClick() },
    )
}

/**
 * Segmented-list corners, Material 3 Expressive style: the first and last rows of a group get
 * large outer corners, rows inside get small ones, and a selected row rounds fully. Animated.
 */
@Composable
fun groupShape(index: Int, count: Int, selected: Boolean = false, outer: Dp = 24.dp, inner: Dp = 6.dp): Shape =
    groupShape(first = index == 0, last = index == count - 1, selected = selected, outer = outer, inner = inner)

/** [groupShape] for a row that knows only whether it starts or ends its group. */
@Composable
fun groupShape(first: Boolean, last: Boolean, selected: Boolean = false, outer: Dp = 24.dp, inner: Dp = 6.dp): Shape {
    if (isShell) return RectangleShape
    val spec = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
    val top by androidx.compose.animation.core.animateDpAsState(if (first || selected) outer else inner, spec, label = "gt")
    val bottom by androidx.compose.animation.core.animateDpAsState(if (last || selected) outer else inner, spec, label = "gb")
    return androidx.compose.foundation.shape.RoundedCornerShape(top, top, bottom, bottom)
}

/**
 * Rise-and-fade entrance for the first screenful of a list, staggered by [index]; runs once per
 * key, so scrolling back never replays it. Nothing on Shell or past the ninth row.
 */
fun Modifier.reveal(index: Int, key: Any? = Unit): Modifier = composed {
    if (isShell || index > 8) return@composed this
    var done by androidx.compose.runtime.saveable.rememberSaveable(key) { androidx.compose.runtime.mutableStateOf(false) }
    if (done) return@composed this
    val p = remember { Animatable(0f) }
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(key) { kotlinx.coroutines.delay(index * 40L); p.animateTo(1f, spec); done = true }
    this.graphicsLayer { alpha = p.value.coerceIn(0f, 1f); translationY = (1f - p.value) * 24.dp.toPx() }
}
