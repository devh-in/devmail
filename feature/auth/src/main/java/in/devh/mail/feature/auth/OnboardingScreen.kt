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
import androidx.compose.ui.graphics.Brush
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

private val Ink = Color(0xFF0A0E0D)
private val OnInk = Color(0xFFEFF2EE)
private val Citron = Color(0xFFD9F36B)
private val Emerald = Color(0xFF0E7A66)

private data class OnboardingPage(val kicker: String, val title: String, val body: String)

private val pages = listOf(
    OnboardingPage("01  Arrives instantly", "Mail, the moment it lands.", "Push notifications with reply, archive and mark-read built in. No polling, no waiting."),
    OnboardingPage("02  Calm by design", "A quieter way to read.", "Clear typography, flush lists and gestures that get out of your way. Your inbox, edited."),
    OnboardingPage("03  Private to you", "Your mail stays yours.", "Talks only to mail.devh.in. Your password is encrypted on this device and never leaves it."),
)

/** Three-step introduction on an ink canvas: animated artwork, serif headline, one clear action. */
@Composable
fun OnboardingScreen(onFinishOnboarding: () -> Unit) {
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val last = pagerState.currentPage == pages.lastIndex

    Box(
        Modifier
            .fillMaxSize()
            .background(Ink)
            .background(Brush.radialGradient(listOf(Emerald.copy(alpha = 0.38f), Color.Transparent), center = Offset(300f, 300f), radius = 1100f))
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
                Text("Devmail", color = OnInk, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                if (!last) TextButton(onClick = onFinishOnboarding, colors = ButtonDefaults.textButtonColors(contentColor = OnInk.copy(alpha = 0.7f))) { Text("Skip") }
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
                    Text(pages[index].kicker.uppercase(), color = Citron, style = MaterialTheme.typography.labelMedium, letterSpacing = androidx.compose.ui.unit.TextUnit(1.6f, androidx.compose.ui.unit.TextUnitType.Sp))
                    Spacer(Modifier.height(12.dp))
                    Text(pages[index].title, color = OnInk, style = MaterialTheme.typography.displaySmall)
                    Spacer(Modifier.height(12.dp))
                    Text(pages[index].body, color = OnInk.copy(alpha = 0.68f), style = MaterialTheme.typography.bodyLarge)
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
                                .background(if (active) Citron else OnInk.copy(alpha = 0.25f))
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Surface(
                    onClick = { if (last) onFinishOnboarding() else scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } },
                    shape = RoundedCornerShape(50),
                    color = Citron,
                    contentColor = Color(0xFF1A2300),
                    modifier = Modifier.height(60.dp).semantics { contentDescription = if (last) "Get started" else "Next" }
                ) {
                    Row(Modifier.padding(horizontal = 28.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (last) "Get started" else "Continue", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.width(10.dp))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, modifier = Modifier.size(20.dp))
                    }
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
    val c = center
    val r = size.minDimension / 2f
    for (i in 0 until 3) {
        val p = (t + i / 3f) % 1f
        drawCircle(Citron.copy(alpha = (1f - p) * 0.35f), radius = r * (0.35f + p * 0.65f), center = c, style = Stroke(2.dp.toPx()))
    }
    val w = r * 0.9f
    val h = r * 0.62f
    val tl = Offset(c.x - w / 2, c.y - h / 2)
    drawRoundRect(Color(0xFF16201D), tl, Size(w, h), CornerRadius(18.dp.toPx()))
    drawRoundRect(OnInk.copy(alpha = 0.9f), tl, Size(w, h), CornerRadius(18.dp.toPx()), style = Stroke(2.5.dp.toPx()))
    val flap = androidx.compose.ui.graphics.Path().apply {
        moveTo(tl.x + 10.dp.toPx(), tl.y + 12.dp.toPx())
        lineTo(c.x, c.y + h * 0.1f)
        lineTo(tl.x + w - 10.dp.toPx(), tl.y + 12.dp.toPx())
    }
    drawPath(flap, Citron, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
    drawCircle(Citron, radius = 9.dp.toPx(), center = Offset(tl.x + w, tl.y))
}

private fun DrawScope.fanCards(t: Float) {
    val c = center
    val w = size.minDimension * 0.52f
    val h = size.minDimension * 0.7f
    val sway = sin(t * 2 * PI).toFloat() * 3f
    val fills = listOf(Color(0xFF1B2623), Color(0xFF23322E), Color(0xFF0E7A66))
    listOf(-16f, 0f, 16f).forEachIndexed { i, angle ->
        rotate(angle + sway * (i - 1), pivot = Offset(c.x, c.y + h * 0.45f)) {
            val tl = Offset(c.x - w / 2, c.y - h / 2)
            drawRoundRect(fills[i], tl, Size(w, h), CornerRadius(22.dp.toPx()))
            drawRoundRect(OnInk.copy(alpha = 0.18f), tl, Size(w, h), CornerRadius(22.dp.toPx()), style = Stroke(1.5.dp.toPx()))
            if (i == 2) {
                drawRoundRect(Citron, Offset(tl.x + 20.dp.toPx(), tl.y + 24.dp.toPx()), Size(w * 0.4f, 8.dp.toPx()), CornerRadius(4.dp.toPx()))
                for (l in 0 until 4) drawRoundRect(OnInk.copy(alpha = 0.5f - l * 0.08f), Offset(tl.x + 20.dp.toPx(), tl.y + 56.dp.toPx() + l * 20.dp.toPx()), Size(w * (0.78f - l * 0.1f), 7.dp.toPx()), CornerRadius(4.dp.toPx()))
            }
        }
    }
}

private fun DrawScope.shieldRings(t: Float) {
    val c = center
    val r = size.minDimension / 2f
    for (i in 0 until 3) {
        val rr = r * (0.45f + i * 0.2f)
        drawCircle(OnInk.copy(alpha = 0.14f), rr, c, style = Stroke(1.5.dp.toPx()))
        val a = (t * 2 * PI + i * 2.1).toFloat() * (if (i % 2 == 0) 1 else -1)
        drawCircle(Citron, 6.dp.toPx(), Offset(c.x + rr * cos(a), c.y + rr * sin(a)))
    }
    val bw = r * 0.5f
    val bh = r * 0.38f
    drawRoundRect(Citron, Offset(c.x - bw / 2, c.y - bh / 4), Size(bw, bh), CornerRadius(12.dp.toPx()))
    drawArc(Citron, 180f, 180f, false, Offset(c.x - bw * 0.32f, c.y - bh * 0.95f), Size(bw * 0.64f, bh * 1.1f), style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
    drawCircle(Color(0xFF1A2300), 5.dp.toPx(), Offset(c.x, c.y + bh * 0.2f))
}
