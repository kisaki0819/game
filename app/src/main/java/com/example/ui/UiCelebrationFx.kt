package com.example.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CrimsonMoon
import com.example.ui.theme.SpireVoid
import com.example.ui.theme.TextPrimary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class CelebrationKind {
    UPGRADE,
    FORGE_SUCCESS,
    FORGE_MYTHIC,
    FORGE_FAIL,
    REROLL,
    REROLL_GODROLL,
    UNLOCK_OR_BUY
}

data class CelebrationFxEvent(
    val id: Long,
    val kind: CelebrationKind,
    val title: String,
    val subtitle: String,
    val accentColor: Color
)

private data class FxSpark(
    val angle: Float,
    val speed: Float,
    val size: Float,
    val isStar: Boolean,
    val tintMix: Float,
    val delay: Float
)

/**
 * Full-screen non-blocking dazzling celebration overlay for forging, upgrades,
 * affix rerolls, mystery boxes, and hero/skin/pet unlocks.
 */
@Composable
fun UiCelebrationOverlay(
    event: CelebrationFxEvent?,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (event == null) return

    val progress = remember(event.id) { Animatable(0f) }
    val isGrand = event.kind == CelebrationKind.FORGE_MYTHIC ||
        event.kind == CelebrationKind.REROLL_GODROLL ||
        event.kind == CelebrationKind.FORGE_SUCCESS ||
        event.kind == CelebrationKind.UNLOCK_OR_BUY
    val isFail = event.kind == CelebrationKind.FORGE_FAIL

    val sparks = remember(event.id) {
        val rng = Random(event.id)
        val count = if (isGrand) 64 else 44
        List(count) {
            FxSpark(
                angle = rng.nextFloat() * (PI.toFloat() * 2f),
                speed = 0.24f + rng.nextFloat() * 0.72f,
                size = if (isGrand) 4.5f + rng.nextFloat() * 7.5f else 3.5f + rng.nextFloat() * 5.5f,
                isStar = !isFail && rng.nextFloat() < 0.42f,
                tintMix = rng.nextFloat(),
                delay = rng.nextFloat() * 0.14f
            )
        }
    }

    LaunchedEffect(event.id) {
        val durationMs = if (isGrand) 1320 else 1020
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = LinearEasing)
        )
        onFinished()
    }

    val t = progress.value.coerceIn(0f, 1f)
    val accent = event.accentColor
    val secondaryColor = when {
        isFail -> Color(0xFFFF7A45)
        event.kind == CelebrationKind.FORGE_MYTHIC -> Color(0xFFFFE58F)
        event.kind == CelebrationKind.REROLL_GODROLL -> AmberGold
        else -> Color(0xFFFFFFFF)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 1f || size.height <= 1f) return@Canvas
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val maxRadius = (size.minDimension * 0.62f).coerceAtLeast(80f)

            // 1. Screen flash / radial bloom
            val bloomAlpha = ((1f - t * 1.45f).coerceIn(0f, 1f) * if (isGrand) 0.44f else 0.30f)
            if (bloomAlpha > 0.01f) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = bloomAlpha),
                            accent.copy(alpha = bloomAlpha * 0.35f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = (maxRadius * (1.1f + t * 0.7f)).coerceAtLeast(64f)
                    )
                )
            }

            // 2. Rotating sunburst rays (celebration successes, upgrades, mythic/god-roll!)
            if (!isFail) {
                val rayAlpha = (sin(t * PI.toFloat()).coerceIn(0f, 1f) * if (isGrand) 0.42f else 0.24f)
                if (rayAlpha > 0.01f) {
                    val rayCount = if (isGrand) 14 else 10
                    val rotOffset = t * 0.95f
                    val rayLen = maxRadius * (0.65f + t * 0.65f)
                    for (i in 0 until rayCount) {
                        val baseAngle = rotOffset + i * (PI.toFloat() * 2f / rayCount)
                        val halfWidth = if (i % 2 == 0) 0.085f else 0.045f
                        val path = Path().apply {
                            moveTo(cx, cy)
                            lineTo(cx + cos(baseAngle - halfWidth) * rayLen, cy + sin(baseAngle - halfWidth) * rayLen)
                            lineTo(cx + cos(baseAngle + halfWidth) * rayLen, cy + sin(baseAngle + halfWidth) * rayLen)
                            close()
                        }
                        drawPath(
                            path = path,
                            color = (if (i % 2 == 0) accent else secondaryColor).copy(alpha = rayAlpha)
                        )
                    }
                }
            }

            // 3. Staggered expanding luminous shockwaves
            val ringCount = if (isGrand) 3 else 2
            for (rIdx in 0 until ringCount) {
                val rt = ((t - rIdx * 0.11f) / 0.72f).coerceIn(0f, 1f)
                if (rt > 0f && rt < 1f) {
                    val eased = 1f - (1f - rt) * (1f - rt) * (1f - rt)
                    val radius = (16f + eased * maxRadius * (0.85f + rIdx * 0.18f)).coerceAtLeast(16f)
                    val alpha = ((1f - rt) * if (rIdx == 0) 0.92f else 0.58f).coerceIn(0f, 1f)
                    val strokeW = ((1f - rt) * (if (isGrand) 10f else 7f) + 1.5f).coerceAtLeast(1.5f)
                    drawCircle(
                        color = (if (rIdx % 2 == 0) accent else secondaryColor).copy(alpha = alpha),
                        radius = radius,
                        center = Offset(cx, cy),
                        style = Stroke(width = strokeW)
                    )
                }
            }

            // Extra cracked shatter lines on forge failure
            if (isFail && t < 0.78f) {
                val crackAlpha = ((1f - t / 0.78f) * 0.85f).coerceIn(0f, 1f)
                for (k in 0 until 6) {
                    val a = k * (PI.toFloat() * 2f / 6f) + 0.35f
                    val r1 = maxRadius * 0.12f
                    val r2 = maxRadius * (0.28f + t * 0.36f)
                    val r3 = maxRadius * (0.44f + t * 0.45f)
                    val p1 = Offset(cx + cos(a) * r1, cy + sin(a) * r1)
                    val p2 = Offset(cx + cos(a + 0.14f) * r2, cy + sin(a + 0.14f) * r2)
                    val p3 = Offset(cx + cos(a - 0.08f) * r3, cy + sin(a - 0.08f) * r3)
                    drawLine(CrimsonMoon.copy(alpha = crackAlpha), p1, p2, strokeWidth = 5f, cap = StrokeCap.Round)
                    drawLine(Color(0xFFFF9FB2).copy(alpha = crackAlpha), p2, p3, strokeWidth = 3f, cap = StrokeCap.Round)
                }
            }

            // 4. Radial flying sparks, stars, and shatter shards
            for (sp in sparks) {
                val st = ((t - sp.delay) / (1f - sp.delay)).coerceIn(0f, 1f)
                if (st <= 0f || st >= 1f) continue
                val easeOut = 1f - (1f - st) * (1f - st)
                val travel = easeOut * maxRadius * sp.speed * 1.35f
                val gravityY = if (isFail) st * st * maxRadius * 0.65f else st * st * maxRadius * 0.14f
                val px = cx + cos(sp.angle) * travel
                val py = cy + sin(sp.angle) * travel + gravityY
                val alpha = ((1f - st) * 1.15f).coerceIn(0f, 1f)
                val sz = (sp.size * (1f - st * 0.45f)).coerceAtLeast(1.5f)
                val col = when {
                    sp.tintMix < 0.55f -> accent
                    sp.tintMix < 0.85f -> secondaryColor
                    else -> Color.White
                }.copy(alpha = alpha)

                if (sp.isStar) {
                    // 4-point glowing diamond star
                    val starPath = Path().apply {
                        moveTo(px, py - sz * 1.7f)
                        lineTo(px + sz * 0.55f, py - sz * 0.55f)
                        lineTo(px + sz * 1.7f, py)
                        lineTo(px + sz * 0.55f, py + sz * 0.55f)
                        lineTo(px, py + sz * 1.7f)
                        lineTo(px - sz * 0.55f, py + sz * 0.55f)
                        lineTo(px - sz * 1.7f, py)
                        lineTo(px - sz * 0.55f, py - sz * 0.55f)
                        close()
                    }
                    drawPath(starPath, color = col)
                } else {
                    // Glowing streak / shard
                    val tailX = px - cos(sp.angle) * sz * 2.4f
                    val tailY = py - sin(sp.angle) * sz * 2.4f
                    drawLine(
                        color = col,
                        start = Offset(tailX, tailY),
                        end = Offset(px, py),
                        strokeWidth = sz.coerceAtLeast(2f),
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        // 5. Snappy spring-animated floating celebration badge
        val bannerAlpha = when {
            t < 0.14f -> (t / 0.14f).coerceIn(0f, 1f)
            t > 0.74f -> ((1f - t) / 0.26f).coerceIn(0f, 1f)
            else -> 1f
        }
        val bannerScale = when {
            t < 0.16f -> 0.62f + (t / 0.16f) * 0.48f
            t < 0.28f -> 1.10f - ((t - 0.16f) / 0.12f) * 0.10f
            else -> 1.0f
        }
        val floatY = if (isFail) t * 14f else -t * 22f

        Surface(
            color = SpireVoid.copy(alpha = 0.90f * bannerAlpha),
            border = BorderStroke(2.dp, accent.copy(alpha = bannerAlpha)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.graphicsLayer {
                alpha = bannerAlpha
                scaleX = bannerScale
                scaleY = bannerScale
                translationY = floatY
            }
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = accent,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center
                )
                if (event.subtitle.isNotBlank()) {
                    Text(
                        text = event.subtitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
