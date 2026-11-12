/*
 * SPDX-License-Identifier: AGPL-3.0-or-later
 * Ported from Riteshp2001/mpvRx. See third_party/mpvrx/NOTICE.md.
 */
package com.shrivatsav.monomail.feature.inbox.components

import dev.chrisbanes.haze.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ExpressivePillNavigationBar(
  visibleTabs: List<Int>,
  selectedTab: Int,
  onTabSelected: (Int) -> Unit,
  modifier: Modifier = Modifier,
  labels: List<String>,
  icons: List<ImageVector>,
) {
  if (visibleTabs.isEmpty()) return

  val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
  val selectedIndex = visibleTabs.indexOf(selectedTab).coerceAtLeast(0)
  fun visualIndex(index: Int) = if (isRtl) visibleTabs.lastIndex - index else index
  val motion = remember(visibleTabs, isRtl) { NavigationJellyMotion(visualIndex(selectedIndex), visibleTabs.size) }
  val reducedMotion = !android.animation.ValueAnimator.areAnimatorsEnabled()
  val density = LocalDensity.current
  val currentSelectedTab by rememberUpdatedState(selectedTab)
  val currentOnTabSelected by rememberUpdatedState(onTabSelected)
  val navigationHaptics = LocalHapticFeedback.current
  val glowStrength = 1f
  val compactIcons = androidx.compose.ui.platform.LocalConfiguration.current.smallestScreenWidthDp >= 600
  val iconSize = if (compactIcons) 24.dp else 28.dp
  val labelStyle = if (compactIcons) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium
  val activeLabelStyle =
    if (compactIcons) MaterialTheme.typography.labelSmallEmphasized else MaterialTheme.typography.labelMediumEmphasized
  val labelLineCount = if (density.fontScale > 1f) 2 else 1
  val labelHeight = with(density) { labelStyle.lineHeight.toDp() } * labelLineCount
  val labelFraction by animateFloatAsState(
    targetValue = NavigationBarState.navLabelVisibility,
    animationSpec = if (reducedMotion) snap() else tween(300, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)),
    label = "navigation_labels",
  )
  val dockProgress = 0f
  val standaloneCorner = (48.dp + labelHeight * labelFraction) / 2f
  val joiningCorner = standaloneCorner * (1f - dockProgress) + 4.dp * dockProgress
  val outsideCorner = standaloneCorner * (1f - dockProgress) + 20.dp * dockProgress
  val navigationShape = if (dockProgress <= 0f) CircleShape else RoundedCornerShape(
    topStart = joiningCorner,
    topEnd = joiningCorner,
    bottomEnd = outsideCorner,
    bottomStart = outsideCorner,
  )
  LaunchedEffect(selectedTab) { NavigationBarState.expandNavLabels() }
  LaunchedEffect(selectedIndex, motion, reducedMotion) {
    if (reducedMotion) motion.snapTo(visualIndex(selectedIndex)) else motion.select(visualIndex(selectedIndex))
  }
  LaunchedEffect(motion.running, reducedMotion) {
    if (!motion.running || reducedMotion) return@LaunchedEffect
    var previousFrame = withFrameNanos { it }
    while (motion.running) {
      withFrameNanos { now ->
        motion.advance((now - previousFrame) / 1_000_000_000.0)
        previousFrame = now
      }
    }
  }

  val surfaceColor = MaterialTheme.colorScheme.surfaceContainerHigh
  val accentColor = MaterialTheme.colorScheme.primary
  val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
  val selectedSurface = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
  val selectedContent = MaterialTheme.colorScheme.onSurface

  val tabRow: @Composable (Boolean) -> Unit = { active ->
      Row(
        modifier = Modifier.fillMaxSize().padding(4.dp).clearAndSetSemantics {},
        verticalAlignment = Alignment.CenterVertically,
      ) {
        visibleTabs.forEachIndexed { index, tab ->
          key(tab) {
            val label = labels[index]
            val contentColor = if (active) selectedContent else mutedColor

            Box(
              modifier =
                Modifier
                  .weight(1f)
                  .fillMaxHeight()
                  .graphicsLayer {
                    val contentScale = if (active) motion.frame.contentScale else 1f
                    scaleX = contentScale
                    scaleY = contentScale
                  },
              contentAlignment = Alignment.Center,
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
              ) {
                Box(Modifier.size(iconSize).graphicsLayer { translationY = 2.dp.toPx() * labelFraction }) {
                  Icon(icons[index], contentDescription = null, tint = contentColor, modifier = Modifier.size(iconSize))
                }
                Box(Modifier.height(labelHeight * labelFraction).fillMaxWidth().clipToBounds().graphicsLayer { alpha = labelFraction }) {
                Text(
                  text = label,
                  style = if (active) activeLabelStyle else labelStyle,
                  color = contentColor,
                  maxLines = labelLineCount,
                  softWrap = true,
                  overflow = TextOverflow.Ellipsis,
                  textAlign = TextAlign.Center,
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                )
                }
              }
            }
          }
        }
      }
  }

  val baseModifier =
    modifier
      .widthIn(max = 400.dp)
      .fillMaxWidth()
      .height(48.dp + labelHeight * labelFraction)
      .onSizeChanged { motion.resize(it.width / density.density, it.height / density.density) }
      .then(
        if (reducedMotion) Modifier else Modifier.pointerInput(motion, density, isRtl, navigationHaptics) {
          awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            motion.begin(down.position.x / density.density, down.position.y / density.density)
            var claimed = false
            var finished = false
            try {
              while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (!motion.dragging) { finished = true; break }
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (event.changes.count { it.pressed } > 1) break
                val delta = change.position - down.position
                if (maxOf(kotlin.math.abs(delta.x), kotlin.math.abs(delta.y)) > viewConfiguration.touchSlop) claimed = true
                if (claimed) change.consume()
                awaitPointerEvent(PointerEventPass.Main)
                if (!motion.dragging) { finished = true; break }
                if (change.isConsumed && !claimed) break
                motion.drag(delta.x / density.density, delta.y / density.density)
                if (!change.pressed) {
                  val target = motion.finish()
                  finished = true
                  val targetTab = visibleTabs[if (isRtl) visibleTabs.lastIndex - target else target]
                  if (targetTab != currentSelectedTab) navigationHaptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  currentOnTabSelected(targetTab)
                  change.consume()
                  break
                }
              }
            } finally {
              if (!finished) {
                val restoreIndex = visualIndex(visibleTabs.indexOf(currentSelectedTab).coerceAtLeast(0))
                if (reducedMotion) motion.snapTo(restoreIndex) else motion.select(restoreIndex)
              }
            }
          }
        },
      )

  val renderLiquidGlass = false
  val pixelsPerDp = density.density
  val navigationMotionLayer: GraphicsLayerScope.() -> Unit = {
    val frame = motion.frame
    val scale = frame.trackScale
    val stretch = frame.trackScaleX
    val origin = frame.originX * pixelsPerDp
    transformOrigin = TransformOrigin.Center
    scaleX = scale * stretch
    scaleY = scale
    translationX = scale * (stretch * frame.panelOffset * pixelsPerDp + (1f - stretch) * (origin - size.width / 2f))
    translationY = scale * frame.trackOffsetY * pixelsPerDp
  }
  val navigationMotionModifier = Modifier.graphicsLayer(block = navigationMotionLayer)

  Box(baseModifier) {
    Box(
      Modifier.matchParentSize().then(if (renderLiquidGlass) Modifier else navigationMotionModifier),
    ) {

        Box(
          modifier = Modifier.matchParentSize()
            .clip(navigationShape)
            .drawWithContent {
              drawContent()
              drawNavigationJellyGlow(motion.frame, accentColor.copy(alpha = glowStrength))
            },
        ) {
          Box(Modifier.matchParentSize().hazeEffect(
            state = NavigationBarState.backdrop,
            style = HazeStyle(backgroundColor = surfaceColor, tint = HazeTint(surfaceColor.copy(alpha = 0.65f)), blurRadius = 24.dp, noiseFactor = 0f)
          ))
        }

      Box(Modifier.matchParentSize().then(if (renderLiquidGlass) navigationMotionModifier else Modifier)) {
        Box(Modifier.matchParentSize().drawWithContent {
          clipPath(navigationJellyPath(motion.frame, visibleTabs.size), ClipOp.Difference) {
            this@drawWithContent.drawContent()
          }
        }) { tabRow(false) }
        Box(Modifier.matchParentSize().drawWithContent {
          val pillPath = navigationJellyPath(motion.frame, visibleTabs.size)
          drawPath(pillPath, selectedSurface)
          clipPath(pillPath) {
            drawNavigationJellyGlow(motion.frame, accentColor.copy(alpha = glowStrength))
            this@drawWithContent.drawContent()
          }
        }) { tabRow(true) }
        Row(Modifier.matchParentSize().padding(horizontal = 4.dp).selectableGroup()) {
          visibleTabs.forEachIndexed { index, tab ->
            Box(
              Modifier.weight(1f).fillMaxHeight()
                .clip(CircleShape)
                .selectable(
                  selected = tab == selectedTab,
                  role = Role.Tab,
                  interactionSource = remember { MutableInteractionSource() },
                  indication = null,
                ) {
                  if (tab != selectedTab) navigationHaptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  if (reducedMotion) motion.snapTo(visualIndex(index)) else motion.select(visualIndex(index))
                  onTabSelected(tab)
                }
                .semantics { contentDescription = labels[index] },
            )
          }
        }
      }
    }
  }
}
