package `in`.devh.mail.feature.auth

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val Paper = Color(0xFFF3EEE4)
private val Navy = Color(0xFF14163A)
private val Blue = Color(0xFF2B3FD0)
private val Orange = Color(0xFFFF6B35)

private data class OnboardingPage(val title: String, val body: String)

private val pages = listOf(
    OnboardingPage("Mail, the moment it lands.", "Push notifications with reply, archive and mark-read built in. No polling, no waiting."),
    OnboardingPage("Read it, then be done.", "Clear type, a flush list and swipes that get out of your way. Your inbox, edited."),
    OnboardingPage("Yours alone.", "Devmail talks only to mail.devh.in. Your password is encrypted on this device and never leaves it."),
)

@Composable
fun OnboardingScreen(onFinishOnboarding: () -> Unit) {
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val last = pagerState.currentPage == pages.lastIndex

    Box(
        Modifier
            .fillMaxSize()
            .background(Paper)
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BrandTile(size = 36.dp)
                Spacer(Modifier.width(10.dp))
                Text("Devmail", color = Navy, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.weight(1f))
                if (!last) TextButton(onClick = onFinishOnboarding, colors = ButtonDefaults.textButtonColors(contentColor = Navy.copy(alpha = 0.7f))) { Text("Skip") }
            }

            HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { index ->
                val offset = ((pagerState.currentPage - index) + pagerState.currentPageOffsetFraction)
                Column(
                    Modifier
                        .fillMaxSize()
                        .widthIn(max = 560.dp)
                        .padding(horizontal = 28.dp)
                        .graphicsLayer { alpha = 1f - abs(offset).coerceIn(0f, 1f) * 0.8f; translationX = -offset * 60f },
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        PageArt(index, Modifier.fillMaxWidth(0.82f).aspectRatio(1f))
                    }
                    Text(pages[index].title, color = Blue, style = MaterialTheme.typography.displayMedium)
                    Spacer(Modifier.height(12.dp))
                    Text(pages[index].body, color = Navy.copy(alpha = 0.78f), style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(24.dp))
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 28.dp).padding(bottom = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    pages.indices.forEach { i ->
                        val active = i == pagerState.currentPage
                        val w by animateDpAsState(if (active) 28.dp else 8.dp, spring(), label = "dot")
                        Box(
                            Modifier.height(8.dp).width(w).clip(CircleShape)
                                .background(if (active) Blue else Navy.copy(alpha = 0.2f))
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                androidx.compose.material3.Button(
                    onClick = { if (last) onFinishOnboarding() else scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Blue, contentColor = Color.White),
                    modifier = Modifier.height(56.dp).semantics { contentDescription = if (last) "Get started" else "Next" }
                ) {
                    Text(if (last) "Get started" else "Continue", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(10.dp))
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun PageArt(page: Int, modifier: Modifier) {
    val t by rememberInfiniteTransition(label = "art").animateFloat(
        0f, 1f, infiniteRepeatable(tween(5200, easing = LinearEasing), RepeatMode.Restart), label = "t"
    )
    Canvas(modifier) {
        when (page) {
            0 -> pulseEnvelope(t)
            1 -> fanCards(t)
            else -> shieldRings(t)
        }
    }
}

private fun DrawScope.pulseEnvelope(t: Float) {
    // Two plates drifting in and out of register; the overlap prints dark.
    val c = center
    val r = size.minDimension * 0.30f
    val d = r * (0.55f + 0.25f * sin(t * 2 * PI).toFloat())
    drawCircle(Blue, r, Offset(c.x - d, c.y))
    drawCircle(Orange, r, Offset(c.x + d, c.y), blendMode = BlendMode.Multiply)
    val w = r * 1.5f
    val h = r * 1.0f
    val tl = Offset(c.x - w / 2, c.y - h / 2)
    drawRoundRect(Paper, tl, Size(w, h), CornerRadius(8.dp.toPx()))
    drawRoundRect(Navy, tl, Size(w, h), CornerRadius(8.dp.toPx()), style = Stroke(3.dp.toPx()))
    val flap = androidx.compose.ui.graphics.Path().apply {
        moveTo(tl.x + 6.dp.toPx(), tl.y + 8.dp.toPx())
        lineTo(c.x, c.y + h * 0.08f)
        lineTo(tl.x + w - 6.dp.toPx(), tl.y + 8.dp.toPx())
    }
    drawPath(flap, Navy, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
}

private fun DrawScope.fanCards(t: Float) {
    val c = center
    val w = size.minDimension * 0.5f
    val h = size.minDimension * 0.68f
    val sway = sin(t * 2 * PI).toFloat() * 4f
    val fills = listOf(Blue, Orange)
    listOf(-10f, 10f).forEachIndexed { i, angle ->
        rotate(angle + sway * (if (i == 0) 1 else -1), pivot = Offset(c.x, c.y + h * 0.4f)) {
            drawRoundRect(fills[i], Offset(c.x - w / 2, c.y - h / 2), Size(w, h), CornerRadius(10.dp.toPx()), blendMode = if (i == 1) BlendMode.Multiply else BlendMode.SrcOver)
        }
    }
    val tl = Offset(c.x - w / 2, c.y - h / 2)
    drawRoundRect(Paper, tl, Size(w, h), CornerRadius(10.dp.toPx()))
    drawRoundRect(Navy, tl, Size(w, h), CornerRadius(10.dp.toPx()), style = Stroke(3.dp.toPx()))
    drawRoundRect(Navy, Offset(tl.x + 18.dp.toPx(), tl.y + 22.dp.toPx()), Size(w * 0.45f, 9.dp.toPx()), CornerRadius(4.dp.toPx()))
    for (l in 0 until 5) drawRoundRect(Navy.copy(alpha = 0.55f - l * 0.07f), Offset(tl.x + 18.dp.toPx(), tl.y + 56.dp.toPx() + l * 22.dp.toPx()), Size(w * (0.8f - (l % 2) * 0.18f), 7.dp.toPx()), CornerRadius(3.dp.toPx()))
}

private fun DrawScope.shieldRings(t: Float) {
    val c = center
    val r = size.minDimension / 2f
    for (i in 0 until 3) {
        val rr = r * (0.42f + i * 0.2f)
        drawCircle(Navy.copy(alpha = 0.18f), rr, c, style = Stroke(1.5.dp.toPx()))
        val a = (t * 2 * PI + i * 2.1).toFloat() * (if (i % 2 == 0) 1 else -1)
        drawCircle(if (i == 1) Orange else Blue, 7.dp.toPx(), Offset(c.x + rr * cos(a), c.y + rr * sin(a)), blendMode = if (i == 1) BlendMode.Multiply else BlendMode.SrcOver)
    }
    val bw = r * 0.5f
    val bh = r * 0.38f
    drawArc(Navy, 180f, 180f, false, Offset(c.x - bw * 0.32f, c.y - bh * 0.95f), Size(bw * 0.64f, bh * 1.1f), style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
    drawRoundRect(Blue, Offset(c.x - bw / 2, c.y - bh / 4), Size(bw, bh), CornerRadius(8.dp.toPx()))
    drawRoundRect(Orange, Offset(c.x - bw / 2 + 8.dp.toPx(), c.y - bh / 4 + 8.dp.toPx()), Size(bw, bh), CornerRadius(8.dp.toPx()), blendMode = BlendMode.Multiply)
}
