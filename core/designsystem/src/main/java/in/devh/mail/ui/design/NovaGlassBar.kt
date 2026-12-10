package `in`.devh.mail.ui.design

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastCoerceIn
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
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt
import kotlin.math.sign

private val LocalNovaTabScale = staticCompositionLocalOf { { 1f } }

private const val GRAVITY_DIR_THRESHOLD_SQ = 0.01f // |g_xy| > 0.1, about 6° of tilt
private val GRAVITY_ANGLE_STEP_RAD = (3.0 * PI / 180.0).toFloat()

/** Direction of gravity in the screen plane, in 3° steps; straight down the screen when the phone lies flat. */
@Composable
private fun rememberGravityAngle(): State<Float> {
    val context = LocalContext.current
    val angle = remember { mutableFloatStateOf((-PI / 2).toFloat()) }
    DisposableEffect(context) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_GRAVITY)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val gx = -e.values[0] / SensorManager.GRAVITY_EARTH
                val gy = e.values[1] / SensorManager.GRAVITY_EARTH
                angle.floatValue = if (gx * gx + gy * gy > GRAVITY_DIR_THRESHOLD_SQ) {
                    (atan2(gy, gx) / GRAVITY_ANGLE_STEP_RAD).roundToInt() * GRAVITY_ANGLE_STEP_RAD
                } else (-PI / 2).toFloat()
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        if (sensor != null) sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm?.unregisterListener(listener) }
    }
    return angle
}

/** The rim light, turned to follow gravity by [extraDegrees]. */
private fun rim(angleRad: Float, extraDegrees: Float, alpha: Float) = Highlight(
    width = 1.dp,
    alpha = alpha,
    style = HighlightStyle.Default(
        color = Color.White.copy(alpha = 0.5f),
        angle = (angleRad * 180f / PI.toFloat()) + extraDegrees,
    ),
)

/**
 * SukiSU Nova's floating bottom bar (its FloatingBottomBar, from the miuix liquid-glass
 * navigation example), on the Kyant backdrop library: a pill that hugs its tabs, draggable
 * anywhere along it (a tap moves the drop to the touched tab), with a rim light that turns
 * with the phone's tilt, a soft drop shadow, and a depth lens with chromatic edges on the drop.
 */
@Composable
fun NovaGlassBar(
    items: List<NavSpec>,
    selected: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
) {
    val tabsCount = items.size.coerceAtLeast(1)
    val c = MaterialTheme.colorScheme
    val isInDark = c.surface.luminance() < 0.5f
    val pillShape = CircleShape
    val accentColor = c.primary
    val tabContentColor = c.onSurface
    val containerColor = c.surfaceContainer.copy(0.4f)
    val haptic = LocalHapticFeedback.current

    val tabsBackdrop = rememberLayerBackdrop()
    val density = LocalDensity.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val animationScope = rememberCoroutineScope()

    var tabWidthPx by remember { mutableFloatStateOf(0f) }
    var totalWidthPx by remember { mutableFloatStateOf(0f) }

    val offsetAnimation = remember { Animatable(0f) }
    val rubberBandPx = with(density) { 4.dp.toPx() }
    val panelOffset by remember(rubberBandPx) {
        derivedStateOf {
            if (totalWidthPx == 0f) 0f
            else {
                val fraction = (offsetAnimation.value / totalWidthPx).fastCoerceIn(-1f, 1f)
                rubberBandPx * fraction.sign * EaseOut.transform(abs(fraction))
            }
        }
    }

    val home = selected.coerceIn(0, tabsCount - 1)
    var currentIndex by remember { mutableIntStateOf(home) }
    val itemsNow by rememberUpdatedState(items)
    val onSelectedUpdated by rememberUpdatedState(onSelect)
    val selectedNow by rememberUpdatedState(selected)

    fun indexAt(positionX: Float): Int {
        if (tabWidthPx == 0f) return currentIndex
        val horizontalPaddingPx = with(density) { 4.dp.toPx() }
        val logicalX = if (isLtr) positionX else totalWidthPx - positionX
        return ((logicalX - horizontalPaddingPx) / tabWidthPx).toInt().coerceIn(0, tabsCount - 1)
    }

    /** Lands on [index]: a tab becomes current; an action (More) fires and the drop goes home. */
    fun land(index: Int, drop: DampedDragAnimation, animate: Boolean) {
        val action = itemsNow.getOrNull(index)?.action
        if (action != null) {
            val back = selectedNow.coerceIn(0, tabsCount - 1).toFloat()
            if (animate) drop.animateToValue(back) else drop.updateValue(back)
            currentIndex = selectedNow
            action()
            return
        }
        if (currentIndex != index) {
            currentIndex = index
            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onSelectedUpdated(index)
        }
        if (animate) drop.animateToValue(index.toFloat()) else drop.updateValue(index.toFloat())
    }

    val dampedDragAnimation = remember(animationScope, tabsCount, density, isLtr) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = home.toFloat(),
            valueRange = 0f..(tabsCount - 1).toFloat().coerceAtLeast(0.0001f),
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 78f / 56f,
            canDrag = { offset -> offset.x in 0f..totalWidthPx },
            onDragStarted = { position -> updateValue(indexAt(position.x).toFloat()) },
            onDragStopped = {
                val targetIndex = targetValue.roundToInt().coerceIn(0, tabsCount - 1)
                land(targetIndex, this, animate = false)
                animationScope.launch { offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f)) }
            },
            onDragCancelled = {
                updateValue(currentIndex.toFloat())
                animationScope.launch { offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f)) }
            },
            onDrag = { _, dragAmount ->
                if (tabWidthPx > 0f && dragAmount.x != 0f) {
                    updateValue((targetValue + dragAmount.x / tabWidthPx * if (isLtr) 1f else -1f).coerceIn(0f, (tabsCount - 1).toFloat()))
                    animationScope.launch { offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x) }
                }
            },
        )
    }

    LaunchedEffect(selected) {
        if (selected >= 0 && currentIndex != selected) {
            currentIndex = selected
            dampedDragAnimation.animateToValue(selected.toFloat())
        }
    }
    // A destination not on the bar (opened from More) has no drop.
    val dropAlpha = remember { Animatable(if (selected >= 0) 1f else 0f) }
    LaunchedEffect(selected >= 0) { dropAlpha.animateTo(if (selected >= 0) 1f else 0f, spring(1f, 400f)) }

    val interactiveHighlight = remember(animationScope, tabWidthPx, dampedDragAnimation) {
        InteractiveHighlight(animationScope) { size, _ ->
            Offset(
                if (isLtr) (dampedDragAnimation.value + 0.5f) * tabWidthPx + panelOffset
                else size.width - (dampedDragAnimation.value + 0.5f) * tabWidthPx + panelOffset,
                size.height / 2f,
            )
        }
    }

    val gravity = rememberGravityAngle()
    val combinedBackdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop)

    val tabs: @Composable RowScope.() -> Unit = {
        items.forEachIndexed { i, spec ->
            NovaItem(selected = i == selected, onClick = { land(i, dampedDragAnimation, animate = true) }, modifier = Modifier.defaultMinSize(minWidth = 76.dp)) {
                val tint = LocalContentColor.current
                val icon: @Composable () -> Unit = { Icon(if (i == selected) spec.selectedIcon else spec.icon, contentDescription = spec.label, tint = tint, modifier = Modifier.size(24.dp)) }
                if (spec.badge > 0) BadgedBox(badge = { Badge { Text(if (spec.badge > 99) "99+" else spec.badge.toString()) } }) { icon() } else icon()
                Text(spec.label, color = tint, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = if (i == selected) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
            }
        }
    }

    Box(
        modifier = modifier
            .padding(horizontal = 28.dp)
            .width(IntrinsicSize.Min)
            // Swipes on the bar belong to the bar, not to the drawer behind it.
            .pointerInput(Unit) { detectHorizontalDragGestures { change, _ -> change.consume() } },
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            Modifier
                .onGloballyPositioned { lc ->
                    totalWidthPx = lc.size.width.toFloat()
                    val contentWidthPx = totalWidthPx - with(density) { 8.dp.toPx() }
                    tabWidthPx = (contentWidthPx / tabsCount).coerceAtLeast(0f)
                }
                .selectableGroup()
                .graphicsLayer { translationX = panelOffset }
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { pillShape },
                    effects = {
                        vibrancy()
                        blur(4.dp.toPx())
                        lens(24.dp.toPx(), 24.dp.toPx())
                    },
                    highlight = { rim(gravity.value, -45f, 0.75f) },
                    shadow = { Shadow(radius = 10.dp, color = Color.Black, alpha = if (isInDark) 0.2f else 0.1f) },
                    layerBlock = {
                        val width = size.width.coerceAtLeast(1f)
                        val s = lerp(1f, 1f + 16.dp.toPx() / width, dampedDragAnimation.pressProgress)
                        scaleX = s; scaleY = s
                    },
                    onDrawSurface = { drawRect(containerColor) },
                )
                .then(interactiveHighlight.modifier.then(interactiveHighlight.gestureModifier))
                .then(dampedDragAnimation.modifier)
                .height(64.dp)
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompositionLocalProvider(LocalContentColor provides tabContentColor) { tabs() }
        }

        CompositionLocalProvider(
            LocalNovaTabScale provides { lerp(1f, 1.2f, dampedDragAnimation.pressProgress) },
            LocalContentColor provides accentColor,
        ) {
            Row(
                Modifier
                    .clearAndSetSemantics {}
                    .alpha(0f)
                    .layerBackdrop(tabsBackdrop)
                    .graphicsLayer { translationX = panelOffset }
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { pillShape },
                        effects = {
                            vibrancy()
                            blur(4.dp.toPx())
                            lens(24.dp.toPx(), 24.dp.toPx())
                        },
                        highlight = null,
                        shadow = null,
                        onDrawSurface = { drawRect(containerColor) },
                    )
                    .then(interactiveHighlight.modifier)
                    .height(56.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = tabs,
            )
        }

        if (tabWidthPx > 0f) {
            val tabWidthDp = with(density) { tabWidthPx.toDp() }
            Box(
                Modifier
                    .padding(horizontal = 4.dp)
                    .graphicsLayer {
                        val progressOffset = dampedDragAnimation.value * tabWidthPx
                        translationX = if (isLtr) progressOffset + panelOffset else -progressOffset + panelOffset
                        alpha = dropAlpha.value
                    }
                    .drawBackdrop(
                        backdrop = combinedBackdrop,
                        shape = { pillShape },
                        effects = {
                            val progress = dampedDragAnimation.pressProgress
                            lens(10.dp.toPx() * progress, 14.dp.toPx() * progress, depthEffect = true, chromaticAberration = true)
                        },
                        highlight = { rim(gravity.value, 90f, dampedDragAnimation.pressProgress) },
                        shadow = null,
                        innerShadow = {
                            InnerShadow(radius = 8.dp * dampedDragAnimation.pressProgress, color = Color.Black.copy(alpha = 0.15f), alpha = dampedDragAnimation.pressProgress)
                        },
                        layerBlock = {
                            scaleX = dampedDragAnimation.scaleX
                            scaleY = dampedDragAnimation.scaleY
                            val velocity = dampedDragAnimation.velocity / 10f
                            scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                            scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                        },
                        onDrawSurface = {
                            val progress = dampedDragAnimation.pressProgress
                            drawRect(if (!isInDark) Color.Black.copy(alpha = 0.1f) else Color.White.copy(alpha = 0.1f), alpha = 1f - progress)
                            drawRect(Color.Black.copy(alpha = 0.03f * progress))
                        },
                    )
                    .height(56.dp)
                    .width(tabWidthDp),
            )
        }
    }
}

/** A Nova tab: no ripple or click of its own (the bar's drag gesture picks it); semantics for TalkBack. */
@Composable
private fun RowScope.NovaItem(selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val scale = LocalNovaTabScale.current
    Column(
        modifier
            .semantics(mergeDescendants = true) {
                this.selected = selected
                role = Role.Tab
                onClick { onClick(); true }
            }
            .focusable()
            .fillMaxHeight()
            .weight(1f)
            .graphicsLayer { val s = scale(); scaleX = s; scaleY = s },
        verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}
