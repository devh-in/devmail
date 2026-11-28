package `in`.devh.mail.feature.inbox.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/**
 * Floating bottom navigation: a solid rounded bar with a pill indicator behind the
 * selected icon. Deliberately cheap to draw (no blur or per-frame path animation) so
 * scrolling and screen transitions stay smooth; labels collapse while the list scrolls.
 */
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
    val haptics = LocalHapticFeedback.current
    val labelFraction by animateFloatAsState(
        targetValue = NavigationBarState.navLabelVisibility,
        animationSpec = tween(180),
        label = "navLabels"
    )
    val barHeight by animateDpAsState(
        targetValue = 52.dp + 16.dp * labelFraction,
        animationSpec = tween(180),
        label = "navHeight"
    )
    androidx.compose.runtime.LaunchedEffect(selectedTab) { NavigationBarState.expandNavLabels() }

    Surface(
        modifier = modifier.widthIn(max = 400.dp).fillMaxWidth(),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 8.dp,
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier.height(barHeight).padding(horizontal = 6.dp).selectableGroup(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            visibleTabs.forEachIndexed { index, tab ->
                val selected = tab == selectedTab
                val indicator by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer
                    else androidx.compose.ui.graphics.Color.Transparent,
                    animationSpec = tween(160),
                    label = "navIndicator"
                )
                val content by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(160),
                    label = "navContent"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                if (!selected) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onTabSelected(tab)
                            }
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .height(32.dp)
                            .widthIn(min = 56.dp)
                            .background(indicator, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icons[index], contentDescription = labels[index], tint = content, modifier = Modifier.size(24.dp))
                    }
                    if (labelFraction > 0.01f) {
                        Text(
                            text = labels[index],
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = content,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .graphicsLayer { alpha = labelFraction }
                        )
                    }
                }
            }
        }
    }
}
