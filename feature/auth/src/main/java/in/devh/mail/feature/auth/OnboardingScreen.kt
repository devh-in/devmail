@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package `in`.devh.mail.feature.auth

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs

private data class OnboardingPage(val title: String, val body: String, val icon: ImageVector)

private val pages = listOf(
    OnboardingPage("Mail, the moment it lands.", "Push notifications with reply, archive and mark-read built in. No polling, no waiting.", Icons.Rounded.Bolt),
    OnboardingPage("Read it, then be done.", "Clear type, a calm list and swipes that get out of your way. Your inbox, edited.", Icons.Rounded.MarkEmailRead),
    OnboardingPage("Yours alone.", "Devmail talks only to its own mail server. Your password is encrypted on this device and never leaves it.", Icons.Rounded.Lock),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OnboardingScreen(onFinishOnboarding: () -> Unit) {
    val designStyle = `in`.devh.mail.ui.design.LocalDesignStyle.current
    if (designStyle != `in`.devh.mail.ui.design.DesignStyle.MATERIAL) {
        DesignOnboarding(designStyle, onFinishOnboarding)
        return
    }
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val last = pagerState.currentPage == pages.lastIndex
    val scheme = MaterialTheme.colorScheme

    Box(Modifier.fillMaxSize().background(scheme.surface)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BrandTile(size = 36.dp)
                Spacer(Modifier.width(12.dp))
                Text("Devmail", color = scheme.onSurface, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                if (!last) `in`.devh.mail.ui.design.DevmailTextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = onFinishOnboarding) { Text("Skip") }
            }

            HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { index ->
                val offset = (pagerState.currentPage - index) + pagerState.currentPageOffsetFraction
                Column(
                    Modifier
                        .fillMaxSize()
                        .widthIn(max = 560.dp)
                        .padding(horizontal = 28.dp)
                        .graphicsLayer { alpha = 1f - abs(offset).coerceIn(0f, 1f) * 0.8f; translationX = -offset * 60f },
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        PageArt(index, Modifier.fillMaxWidth(0.8f).aspectRatio(1f))
                    }
                    Text(pages[index].title, color = scheme.onSurface, style = MaterialTheme.typography.displaySmall)
                    Spacer(Modifier.height(12.dp))
                    Text(pages[index].body, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(24.dp))
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 28.dp).padding(bottom = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    pages.indices.forEach { i ->
                        val active = i == pagerState.currentPage
                        Box(
                            Modifier.size(if (active) 14.dp else 10.dp)
                                .clip((if (active) MaterialShapes.Cookie9Sided else MaterialShapes.Circle).toShape())
                                .background(if (active) scheme.primary else scheme.outlineVariant)
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = { if (last) onFinishOnboarding() else scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } },
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
                    modifier = Modifier.height(ButtonDefaults.MediumContainerHeight).semantics { contentDescription = if (last) "Get started" else "Next" }
                ) {
                    Text(if (last) "Get started" else "Continue", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.width(10.dp))
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

/** A large expressive shape, slowly rotating, with the page's icon on it and two smaller satellite shapes. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PageArt(page: Int, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val t by rememberInfiniteTransition(label = "art").animateFloat(
        0f, 360f, infiniteRepeatable(tween(36000, easing = LinearEasing), RepeatMode.Restart), label = "spin"
    )
    val (big, bigColor, onBig) = when (page) {
        0 -> Triple(MaterialShapes.Cookie12Sided, scheme.primaryContainer, scheme.onPrimaryContainer)
        1 -> Triple(MaterialShapes.SoftBurst, scheme.tertiaryContainer, scheme.onTertiaryContainer)
        else -> Triple(MaterialShapes.Clover8Leaf, scheme.secondaryContainer, scheme.onSecondaryContainer)
    }
    val small1 = when (page) { 0 -> MaterialShapes.Pill; 1 -> MaterialShapes.Cookie6Sided; else -> MaterialShapes.Pentagon }
    val small2 = when (page) { 0 -> MaterialShapes.Sunny; 1 -> MaterialShapes.Flower; else -> MaterialShapes.Gem }
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).graphicsLayer { rotationZ = t }.clip(big.toShape()).background(bigColor))
        Icon(pages[page].icon, null, tint = onBig, modifier = Modifier.size(96.dp))
        Box(Modifier.align(Alignment.TopEnd).size(64.dp).graphicsLayer { rotationZ = -t * 1.5f }.clip(small1.toShape()).background(scheme.tertiary))
        Box(Modifier.align(Alignment.BottomStart).size(48.dp).graphicsLayer { rotationZ = t * 2f }.clip(small2.toShape()).background(scheme.primary))
    }
}
