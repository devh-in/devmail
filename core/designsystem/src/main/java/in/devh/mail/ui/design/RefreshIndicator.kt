package `in`.devh.mail.ui.design

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** The pull-to-refresh mark: a text meter in Shell, Material 3's loading shape otherwise. Place it at the top centre. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DevhRefreshIndicator(state: PullToRefreshState, refreshing: Boolean, modifier: Modifier = Modifier) {
    val k = rememberDK()
    if (k == null) { PullToRefreshDefaults.LoadingIndicator(state = state, isRefreshing = refreshing, modifier = modifier); return }
    val pull = state.distanceFraction
    if (!refreshing && pull <= 0.05f) return
    val text = when {
        refreshing -> {
            val step by rememberInfiniteTransition(label = "spin").animateFloat(0f, 4f, infiniteRepeatable(tween(600, easing = LinearEasing)), label = "s")
            "${"|/-\\"[step.toInt() % 4]} refreshing"
        }
        pull >= 1f -> "↑ release"
        else -> "↓ ${shellMeter(pull, 10)}"
    }
    Box(modifier.padding(top = 8.dp).background(k.t.bg).border(1.dp, k.fg).padding(horizontal = 14.dp, vertical = 8.dp)) {
        DText(text, 13f, k.fg, weight = 700, family = k.family)
    }
}
