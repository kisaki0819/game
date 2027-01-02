package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PlayerControlSettings
import com.example.game.render.PixelSpriteAtlas
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ArcaneViolet
import com.example.ui.theme.CrimsonMoon
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.EmeraldVital
import com.example.ui.theme.SpireSurface
import com.example.ui.theme.TextPrimary
import java.util.Locale
import kotlin.math.hypot

/** Single source of truth for combat control sizes and base anchor offsets (shared with KeybindEditorModal). */
object CombatControlLayoutMetrics {
    const val MOVE_SIZE_DP = 122f
    const val AIM_SIZE_DP = 96f
    const val ULT_SIZE_DP = 56f
    const val SKILL_SIZE_DP = 52f
    const val DASH_SIZE_DP = 48f

    const val AIM_BASE_X_DP = 10f
    const val AIM_BASE_Y_DP = -4f
    const val DASH_BASE_X_DP = 132f
    const val DASH_BASE_Y_DP = -4f
    const val SKILL_BASE_X_DP = 136f
    const val SKILL_BASE_Y_DP = -76f
    const val ULT_BASE_X_DP = 98f
    const val ULT_BASE_Y_DP = -146f
}

/**
 * Floating left-half (or right-half in left-handed mode) movement joystick:
 * Touching ANY point inside the half-screen touch pad immediately spawns the joystick center
 * right under the thumb so dragging begins cleanly from center with zero jump.
 */
@Composable
fun FloatingMoveJoystickZone(
    accentColor: Color,
    outerSize: Dp = 132.dp,
    leftHanded: Boolean = false,
    restOffsetX: Float = 0f,
    restOffsetY: Float = 0f,
    enabled: Boolean = true,
    testTagName: String,
    onVectorChanged: (x: Float, y: Float, active: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val radiusPx = with(density) { (outerSize / 2f).toPx() }
    val knobMaxTravel = radiusPx * 0.62f
    val restOffXPx = with(density) { restOffsetX.dp.toPx() }
    val restOffYPx = with(density) { restOffsetY.dp.toPx() }
    val restEdgeX = with(density) { 14.dp.toPx() }
    val restEdgeY = with(density) { 10.dp.toPx() }

    var active by remember { mutableStateOf(false) }
    var touchOrigin by remember { mutableStateOf<Offset?>(null) }
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    val latestOnVectorChanged by rememberUpdatedState(onVectorChanged)
    val moveIcon = remember { PixelSpriteAtlas.hudIcon("btn_move") }

    DisposableEffect(Unit) {
        onDispose {
            latestOnVectorChanged(0f, 0f, false)
        }
    }

    Box(
        modifier = modifier
            .testTag(testTagName)
            .pointerInput(outerSize, enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val origin = down.position
                    touchOrigin = origin
                    knobOffset = Offset.Zero
                    active = true
                    latestOnVectorChanged(0f, 0f, true)

                    fun update(pos: Offset) {
                        val dx = pos.x - origin.x
                        val dy = pos.y - origin.y
                        val dist = hypot(dx, dy)
                        val clampedDist = dist.coerceAtMost(knobMaxTravel)
                        val nx = if (dist > 0.001f) dx / dist else 0f
                        val ny = if (dist > 0.001f) dy / dist else 0f
                        knobOffset = Offset(nx * clampedDist, ny * clampedDist)
                        val normMag = (clampedDist / knobMaxTravel).coerceIn(0f, 1f)
                        latestOnVectorChanged(nx * normMag, ny * normMag, true)
                    }

                    val pointerId = down.id
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) break
                            update(change.position)
                            change.consume()
                        }
                    } finally {
                        active = false
                        touchOrigin = null
                        knobOffset = Offset.Zero
                        latestOnVectorChanged(0f, 0f, false)
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val maxCenterX = (size.width - radiusPx).coerceAtLeast(radiusPx)
            val maxCenterY = (size.height - radiusPx).coerceAtLeast(radiusPx)
            val restCenterX = if (leftHanded) {
                (size.width - radiusPx - restEdgeX + restOffXPx).coerceIn(radiusPx, maxCenterX)
            } else {
                (radiusPx + restEdgeX + restOffXPx).coerceIn(radiusPx, maxCenterX)
            }
            val restCenterY = (size.height - radiusPx - restEdgeY + restOffYPx).coerceIn(radiusPx, maxCenterY)
            val c = touchOrigin ?: Offset(restCenterX, restCenterY)

            // Pixel-styled outer ring & 4 cardinal diamond ticks
            drawCircle(
                color = SpireSurface.copy(alpha = if (active) 0.50f else 0.28f),
                radius = radiusPx,
                center = c
            )
            drawCircle(
                color = Color(0xFF07050E).copy(alpha = 0.65f),
                radius = radiusPx - 1f,
                center = c,
                style = Stroke(width = 4.2f)
            )
            drawCircle(
                color = accentColor.copy(alpha = if (active) 0.90f else 0.42f),
                radius = radiusPx - 2.5f,
                center = c,
                style = Stroke(width = if (active) 2.8f else 1.8f)
            )
            val tickLen = 7.dp.toPx()
            val tAlpha = if (active) 0.85f else 0.42f
            drawLine(accentColor.copy(alpha = tAlpha), Offset(c.x, c.y - radiusPx + 3f), Offset(c.x, c.y - radiusPx + 3f + tickLen), strokeWidth = 2.6f)
            drawLine(accentColor.copy(alpha = tAlpha), Offset(c.x, c.y + radiusPx - 3f), Offset(c.x, c.y + radiusPx - 3f - tickLen), strokeWidth = 2.6f)
            drawLine(accentColor.copy(alpha = tAlpha), Offset(c.x - radiusPx + 3f, c.y), Offset(c.x - radiusPx + 3f + tickLen, c.y), strokeWidth = 2.6f)
            drawLine(accentColor.copy(alpha = tAlpha), Offset(c.x + radiusPx - 3f, c.y), Offset(c.x + radiusPx - 3f - tickLen, c.y), strokeWidth = 2.6f)
            drawCircle(
                color = accentColor.copy(alpha = if (active) 0.26f else 0.14f),
                radius = radiusPx * 0.46f,
                center = c,
                style = Stroke(width = 1.4f)
            )
            val knobCenter = c + knobOffset
            val knobR = radiusPx * 0.36f
            drawCircle(
                color = Color(0xFF07050E).copy(alpha = 0.86f),
                radius = knobR + 2.5f,
                center = knobCenter
            )
            drawCircle(
                color = Color(0xFF141830).copy(alpha = if (active) 0.94f else 0.78f),
                radius = knobR,
                center = knobCenter
            )
            drawCircle(
                color = accentColor.copy(alpha = if (active) 0.95f else 0.65f),
                radius = knobR,
                center = knobCenter,
                style = Stroke(width = 2.4f)
            )
            val iconPx = (knobR * 1.28f).toInt().coerceAtLeast(16)
            drawImage(
                image = moveIcon,
                dstOffset = IntOffset((knobCenter.x - iconPx / 2f).toInt(), (knobCenter.y - iconPx / 2f).toInt()),
                dstSize = IntSize(iconPx, iconPx),
                filterQuality = FilterQuality.None,
                alpha = if (active) 1f else 0.88f
            )
        }
    }
}

/**
 * Fixed-position virtual thumbstick (used when user switches to Fixed Joystick mode in Settings).
 */
@Composable
fun VirtualJoystick(
    label: String,
    accentColor: Color,
    outerSize: Dp = 132.dp,
    enabled: Boolean = true,
    testTagName: String,
    onVectorChanged: (x: Float, y: Float, active: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val radiusPx = with(density) { (outerSize / 2f).toPx() }
    val knobMaxTravel = radiusPx * 0.62f
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var active by remember { mutableStateOf(false) }
    val latestOnVectorChanged by rememberUpdatedState(onVectorChanged)
    val moveIcon = remember { PixelSpriteAtlas.hudIcon("btn_move") }

    DisposableEffect(Unit) {
        onDispose {
            latestOnVectorChanged(0f, 0f, false)
        }
    }

    Box(
        modifier = modifier
            .size(outerSize)
            .testTag(testTagName)
            .pointerInput(outerSize, enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val center = Offset(radiusPx, radiusPx)
                    active = true

                    fun update(pos: Offset) {
                        val dx = pos.x - center.x
                        val dy = pos.y - center.y
                        val dist = hypot(dx, dy)
                        val clampedDist = dist.coerceAtMost(knobMaxTravel)
                        val nx = if (dist > 0.001f) dx / dist else 0f
                        val ny = if (dist > 0.001f) dy / dist else 0f
                        knobOffset = Offset(nx * clampedDist, ny * clampedDist)
                        val normMag = (clampedDist / knobMaxTravel).coerceIn(0f, 1f)
                        latestOnVectorChanged(nx * normMag, ny * normMag, true)
                    }

                    val pointerId = down.id
                    try {
                        update(down.position)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) break
                            update(change.position)
                            change.consume()
                        }
                    } finally {
                        active = false
                        knobOffset = Offset.Zero
                        latestOnVectorChanged(0f, 0f, false)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(outerSize)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = SpireSurface.copy(alpha = if (active) 0.56f else 0.34f),
                radius = size.minDimension / 2f,
                center = c
            )
            drawCircle(
                color = accentColor.copy(alpha = if (active) 0.9f else 0.45f),
                radius = size.minDimension / 2f - 2f,
                center = c,
                style = Stroke(width = if (active) 3.5f else 2f)
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.20f),
                radius = size.minDimension * 0.24f,
                center = c,
                style = Stroke(width = 1.5f)
            )
            val knobCenter = c + knobOffset
            val knobR = size.minDimension * 0.20f
            drawCircle(
                color = Color(0xFF07050E).copy(alpha = 0.86f),
                radius = knobR + 2.5f,
                center = knobCenter
            )
            drawCircle(
                color = Color(0xFF141830).copy(alpha = if (active) 0.94f else 0.78f),
                radius = knobR,
                center = knobCenter
            )
            drawCircle(
                color = accentColor.copy(alpha = if (active) 0.95f else 0.65f),
                radius = knobR,
                center = knobCenter,
                style = Stroke(width = 2.4f)
            )
            val iconPx = (knobR * 1.28f).toInt().coerceAtLeast(16)
            drawImage(
                image = moveIcon,
                dstOffset = IntOffset((knobCenter.x - iconPx / 2f).toInt(), (knobCenter.y - iconPx / 2f).toInt()),
                dstSize = IntSize(iconPx, iconPx),
                filterQuality = FilterQuality.None,
                alpha = if (active) 1f else 0.88f
            )
        }
        if (!active && label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary.copy(alpha = 0.72f),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)
            )
        }
    }
}

/**
 * Floating attack/aim joystick mirroring FloatingMoveJoystickZone:
 * Touching ANY open point inside the combat half spawns the attack joystick centered
 * right under the thumb while preserving Brawl Stars semantics:
 * - Quick tap -> auto-aim nearest enemy (`onAutoAimTap`)
 * - Drag -> manual aim & live trajectory preview (`onManualAimChanged`)
 * - Release in center cancel zone (release-to-fire weapons) -> cancel shot
 */
@Composable
fun FloatingAimJoystickZone(
    accentColor: Color,
    outerSize: Dp = 96.dp,
    leftHanded: Boolean = false,
    restOffsetX: Float = 0f,
    restOffsetY: Float = 0f,
    releaseToFireMode: Boolean = false,
    enabled: Boolean = true,
    testTagName: String,
    onAutoAimTap: () -> Unit,
    onManualAimChanged: (nx: Float, ny: Float, mag: Float, active: Boolean, inCancelZone: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val radiusPx = with(density) { (outerSize / 2f).toPx() }
    val knobMaxTravel = radiusPx * 0.64f
    val cancelRadiusPx = radiusPx * 0.34f
    val restOffXPx = with(density) { restOffsetX.dp.toPx() }
    val restOffYPx = with(density) { restOffsetY.dp.toPx() }

    var active by remember { mutableStateOf(false) }
    var touchOrigin by remember { mutableStateOf<Offset?>(null) }
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var inCancel by remember { mutableStateOf(false) }
    val latestOnAutoAimTap by rememberUpdatedState(onAutoAimTap)
    val latestOnManualAimChanged by rememberUpdatedState(onManualAimChanged)
    val latestReleaseMode by rememberUpdatedState(releaseToFireMode)
    val atkIcon = remember { PixelSpriteAtlas.hudIcon("btn_attack") }

    DisposableEffect(Unit) {
        onDispose {
            latestOnManualAimChanged(0f, 0f, 0f, false, true)
        }
    }

    Box(
        modifier = modifier
            .testTag(testTagName)
            .pointerInput(outerSize, enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val downTimeMs = System.nanoTime() / 1_000_000L
                    val origin = down.position
                    var hasDragged = false
                    var maxFingerTravel = 0f
                    var lastNx = 0f
                    var lastNy = 0f
                    var lastNormMag = 0f
                    var endedByCancel = false
                    var completedNormally = false

                    touchOrigin = origin
                    knobOffset = Offset.Zero
                    active = true
                    inCancel = false

                    fun update(pos: Offset) {
                        val dx = pos.x - origin.x
                        val dy = pos.y - origin.y
                        val dist = hypot(dx, dy)
                        if (dist > maxFingerTravel) maxFingerTravel = dist
                        if (dist > radiusPx * 0.14f) {
                            hasDragged = true
                        }
                        val clampedDist = dist.coerceAtMost(knobMaxTravel)
                        val nx = if (dist > 0.001f) dx / dist else 0f
                        val ny = if (dist > 0.001f) dy / dist else 0f
                        knobOffset = Offset(nx * clampedDist, ny * clampedDist)
                        if (hasDragged) {
                            lastNx = nx
                            lastNy = ny
                            lastNormMag = (clampedDist / knobMaxTravel).coerceIn(0f, 1f)
                            val cancelNow = latestReleaseMode && dist < cancelRadiusPx
                            inCancel = cancelNow
                            endedByCancel = cancelNow
                            latestOnManualAimChanged(lastNx, lastNy, lastNormMag, true, cancelNow)
                        }
                    }

                    val pointerId = down.id
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) {
                                completedNormally = !change.isConsumed && event.type == PointerEventType.Release
                                break
                            }
                            update(change.position)
                            change.consume()
                        }
                    } finally {
                        val elapsedMs = System.nanoTime() / 1_000_000L - downTimeMs
                        val wasInCancel = endedByCancel || inCancel
                        val isQuickTap = completedNormally && !wasInCancel &&
                            (!hasDragged || (elapsedMs <= 220L && maxFingerTravel < radiusPx * 0.30f))
                        active = false
                        touchOrigin = null
                        knobOffset = Offset.Zero
                        inCancel = false
                        if (!completedNormally) {
                            latestOnManualAimChanged(0f, 0f, 0f, false, true)
                        } else if (isQuickTap) {
                            latestOnManualAimChanged(0f, 0f, 0f, false, true)
                            latestOnAutoAimTap()
                        } else if (hasDragged) {
                            latestOnManualAimChanged(lastNx, lastNy, lastNormMag, false, wasInCancel)
                        } else {
                            latestOnManualAimChanged(0f, 0f, 0f, false, true)
                        }
                    }
                }
            }
    ) {
        val ringColor = if (inCancel) Color(0xFFFF4D6D) else accentColor
        Canvas(modifier = Modifier.fillMaxSize()) {
            val maxCenterX = (size.width - radiusPx).coerceAtLeast(radiusPx)
            val maxCenterY = (size.height - radiusPx).coerceAtLeast(radiusPx)
            val restCenterX = if (leftHanded) {
                (radiusPx + restOffXPx).coerceIn(radiusPx, maxCenterX)
            } else {
                (size.width - radiusPx + restOffXPx).coerceIn(radiusPx, maxCenterX)
            }
            val restCenterY = (size.height - radiusPx + restOffYPx).coerceIn(radiusPx, maxCenterY)
            val c = touchOrigin ?: Offset(restCenterX, restCenterY)

            drawCircle(
                color = Color(0xFF0E0B1C).copy(alpha = if (active) 0.56f else 0.24f),
                radius = radiusPx,
                center = c
            )
            val tickAlpha = if (active) 0.65f else 0.28f
            drawLine(ringColor.copy(alpha = tickAlpha), Offset(c.x - radiusPx, c.y), Offset(c.x - radiusPx + 10f, c.y), strokeWidth = 2f)
            drawLine(ringColor.copy(alpha = tickAlpha), Offset(c.x + radiusPx - 10f, c.y), Offset(c.x + radiusPx, c.y), strokeWidth = 2f)
            drawLine(ringColor.copy(alpha = tickAlpha), Offset(c.x, c.y - radiusPx), Offset(c.x, c.y - radiusPx + 10f), strokeWidth = 2f)
            drawLine(ringColor.copy(alpha = tickAlpha), Offset(c.x, c.y + radiusPx - 10f), Offset(c.x, c.y + radiusPx), strokeWidth = 2f)
            drawCircle(
                color = ringColor.copy(alpha = if (active) 0.92f else 0.34f),
                radius = radiusPx - 2f,
                center = c,
                style = Stroke(width = if (active) 3.4f else 1.7f)
            )
            if (releaseToFireMode && active) {
                drawCircle(
                    color = if (inCancel) Color(0xFFFF4D6D).copy(alpha = 0.65f) else Color(0xFFFFFFFF).copy(alpha = 0.28f),
                    radius = cancelRadiusPx,
                    center = c,
                    style = Stroke(width = if (inCancel) 2.6f else 1.5f)
                )
            } else {
                drawCircle(
                    color = accentColor.copy(alpha = if (active) 0.30f else 0.14f),
                    radius = radiusPx * 0.50f,
                    center = c,
                    style = Stroke(width = 1.6f)
                )
            }
            val knobCenter = c + knobOffset
            val knobR = radiusPx * 0.48f
            drawCircle(
                color = Color(0xFF07050E).copy(alpha = 0.90f),
                radius = knobR + 2.5f,
                center = knobCenter
            )
            drawCircle(
                color = Color(0xFF281020).copy(alpha = if (active) 0.96f else 0.84f),
                radius = knobR,
                center = knobCenter
            )
            drawCircle(
                color = ringColor.copy(alpha = if (active) 0.98f else 0.78f),
                radius = knobR,
                center = knobCenter,
                style = Stroke(width = 2.6f)
            )
            if (inCancel) {
                val xr = knobR * 0.38f
                drawLine(Color(0xFFFF4D6D), Offset(knobCenter.x - xr, knobCenter.y - xr), Offset(knobCenter.x + xr, knobCenter.y + xr), strokeWidth = 4f)
                drawLine(Color(0xFFFF4D6D), Offset(knobCenter.x + xr, knobCenter.y - xr), Offset(knobCenter.x - xr, knobCenter.y + xr), strokeWidth = 4f)
            } else {
                val iconPx = (knobR * 1.32f).toInt().coerceAtLeast(18)
                drawImage(
                    image = atkIcon,
                    dstOffset = IntOffset((knobCenter.x - iconPx / 2f).toInt(), (knobCenter.y - iconPx / 2f).toInt()),
                    dstSize = IntSize(iconPx, iconPx),
                    filterQuality = FilterQuality.None,
                    alpha = if (active) 1f else 0.92f
                )
            }
        }
    }
}

/**
 * Brawl Stars-style Attack & Aim Thumbstick:
 * - Quick Tap (< 220ms & small drag): triggers instant auto-aim shot (`onAutoAimTap`).
 * - Drag beyond deadzone: shows live weapon trajectory preview on the Canvas and sends
 *   normalized direction, magnitude (controls lobber throw range), and center cancel zone state.
 */
@Composable
fun BrawlAimJoystick(
    label: String,
    accentColor: Color,
    outerSize: Dp = 132.dp,
    releaseToFireMode: Boolean = false,
    enabled: Boolean = true,
    testTagName: String,
    onAutoAimTap: () -> Unit,
    onManualAimChanged: (nx: Float, ny: Float, mag: Float, active: Boolean, inCancelZone: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val radiusPx = with(density) { (outerSize / 2f).toPx() }
    val knobMaxTravel = radiusPx * 0.64f
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var active by remember { mutableStateOf(false) }
    var inCancel by remember { mutableStateOf(false) }
    val latestOnAutoAimTap by rememberUpdatedState(onAutoAimTap)
    val latestOnManualAimChanged by rememberUpdatedState(onManualAimChanged)
    val atkIcon = remember { PixelSpriteAtlas.hudIcon("btn_attack") }

    DisposableEffect(Unit) {
        onDispose {
            latestOnManualAimChanged(0f, 0f, 0f, false, true)
        }
    }

    Box(
        modifier = modifier
            .size(outerSize)
            .testTag(testTagName)
            .pointerInput(outerSize, releaseToFireMode, enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val downTimeMs = System.nanoTime() / 1_000_000L
                    val center = Offset(radiusPx, radiusPx)
                    var maxDragFromCenter = 0f
                    var maxFingerTravel = 0f
                    var completedNormally = false
                    active = true
                    inCancel = false

                    fun update(pos: Offset) {
                        val travel = hypot(pos.x - down.position.x, pos.y - down.position.y)
                        if (travel > maxFingerTravel) maxFingerTravel = travel
                        val dx = pos.x - center.x
                        val dy = pos.y - center.y
                        val dist = hypot(dx, dy)
                        if (dist > maxDragFromCenter) maxDragFromCenter = dist
                        val clampedDist = dist.coerceAtMost(knobMaxTravel)
                        val nx = if (dist > 0.001f) dx / dist else 0f
                        val ny = if (dist > 0.001f) dy / dist else 0f
                        knobOffset = Offset(nx * clampedDist, ny * clampedDist)
                        val normMag = (clampedDist / knobMaxTravel).coerceIn(0f, 1f)
                        val cancelNow = releaseToFireMode && normMag < 0.24f && maxDragFromCenter > radiusPx * 0.28f
                        inCancel = cancelNow
                        latestOnManualAimChanged(nx, ny, normMag, true, cancelNow)
                    }

                    val pointerId = down.id
                    try {
                        update(down.position)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) {
                                completedNormally = !change.isConsumed && event.type == PointerEventType.Release
                                break
                            }
                            update(change.position)
                            change.consume()
                        }
                    } finally {
                        val elapsedMs = System.nanoTime() / 1_000_000L - downTimeMs
                        val wasQuickTap = completedNormally && elapsedMs <= 220L && maxFingerTravel < radiusPx * 0.30f
                        val wasInCancel = inCancel
                        active = false
                        inCancel = false
                        knobOffset = Offset.Zero
                        if (!completedNormally) {
                            latestOnManualAimChanged(0f, 0f, 0f, false, true)
                        } else if (wasQuickTap) {
                            latestOnManualAimChanged(0f, 0f, 0f, false, true)
                            latestOnAutoAimTap()
                        } else {
                            latestOnManualAimChanged(0f, 0f, 0f, false, wasInCancel)
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val ringColor = if (inCancel) Color(0xFFFF4D6D) else accentColor
        Canvas(modifier = Modifier.size(outerSize)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val outerR = size.minDimension / 2f
            drawCircle(
                color = Color(0xFF0E0B1C).copy(alpha = if (active) 0.56f else 0.24f),
                radius = outerR,
                center = c
            )
            // Subtle tactical crosshair ticks around RPG reticle ring
            val tickAlpha = if (active) 0.55f else 0.22f
            drawLine(ringColor.copy(alpha = tickAlpha), Offset(c.x - outerR, c.y), Offset(c.x - outerR + 10f, c.y), strokeWidth = 2f)
            drawLine(ringColor.copy(alpha = tickAlpha), Offset(c.x + outerR - 10f, c.y), Offset(c.x + outerR, c.y), strokeWidth = 2f)
            drawLine(ringColor.copy(alpha = tickAlpha), Offset(c.x, c.y - outerR), Offset(c.x, c.y - outerR + 10f), strokeWidth = 2f)
            drawLine(ringColor.copy(alpha = tickAlpha), Offset(c.x, c.y + outerR - 10f), Offset(c.x, c.y + outerR), strokeWidth = 2f)
            drawCircle(
                color = ringColor.copy(alpha = if (active) 0.92f else 0.28f),
                radius = outerR - 2f,
                center = c,
                style = Stroke(width = if (active) 3.4f else 1.5f)
            )
            drawCircle(
                color = if (inCancel) Color(0xFFFF4D6D).copy(alpha = 0.45f) else accentColor.copy(alpha = if (active) 0.30f else 0.14f),
                radius = size.minDimension * 0.25f,
                center = c,
                style = Stroke(width = 1.6f)
            )
            val knobCenter = c + knobOffset
            val knobR = size.minDimension * 0.24f
            drawCircle(
                color = Color(0xFF07050E).copy(alpha = 0.90f),
                radius = knobR + 2.5f,
                center = knobCenter
            )
            drawCircle(
                color = Color(0xFF281020).copy(alpha = if (active) 0.96f else 0.86f),
                radius = knobR,
                center = knobCenter
            )
            drawCircle(
                color = ringColor.copy(alpha = if (active) 0.98f else 0.78f),
                radius = knobR,
                center = knobCenter,
                style = Stroke(width = 2.6f)
            )
            if (!inCancel) {
                val iconPx = (knobR * 1.32f).toInt().coerceAtLeast(18)
                drawImage(
                    image = atkIcon,
                    dstOffset = IntOffset((knobCenter.x - iconPx / 2f).toInt(), (knobCenter.y - iconPx / 2f).toInt()),
                    dstSize = IntSize(iconPx, iconPx),
                    filterQuality = FilterQuality.None,
                    alpha = if (active) 1f else 0.94f
                )
            }
        }
        if (inCancel) {
            Text(
                text = "取消",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFFF4D6D),
                fontWeight = FontWeight.Bold
            )
        } else if (!active && label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.5.sp,
                color = TextPrimary.copy(alpha = 0.86f),
                fontWeight = FontWeight.Black,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)
            )
        }
    }
}

/**
 * Clean ergonomic combat overlay matching Image 1 ergonomics:
 * - Left half supports full-zone Floating Joystick (or Fixed Joystick via Settings)
 * - Bottom-right houses the Attack joystick surrounded by the 3-button arc (Ultimate, Skill 1, Dash),
 *   while Backpack lives cleanly beside the Top-Left minimap and Weapon switching sits at Top-Right.
 */
@Composable
fun BoxScope.CustomizableCombatControls(
    settings: PlayerControlSettings,
    skillName: String,
    skillCooldownRemaining: Float,
    skillCooldownTotal: Float,
    skill2Name: String,
    skill2CooldownRemaining: Float,
    skill2CooldownTotal: Float,
    dashCooldownRemaining: Float,
    releaseToFireMode: Boolean = false,
    enabled: Boolean = true,
    currentEnergy: Int = 999,
    skillEnergyCost: Int = 0,
    skill2EnergyCost: Int = 0,
    onMoveStickChanged: (Float, Float, Boolean) -> Unit,
    onAutoAimTap: () -> Unit,
    onManualAimChanged: (nx: Float, ny: Float, mag: Float, active: Boolean, inCancelZone: Boolean) -> Unit,
    onSkillClick: () -> Unit,
    onSkill2Click: () -> Unit,
    onDashClick: () -> Unit
) {
    val density = LocalDensity.current
    val scale = settings.controlScale.coerceIn(0.8f, 1.3f)
    val moveStickSize = (CombatControlLayoutMetrics.MOVE_SIZE_DP * scale).dp
    val aimStickSize = (CombatControlLayoutMetrics.AIM_SIZE_DP * scale).dp
    val skillSize = (CombatControlLayoutMetrics.SKILL_SIZE_DP * scale).coerceAtLeast(48f).dp
    val ultSize = (CombatControlLayoutMetrics.ULT_SIZE_DP * scale).coerceAtLeast(48f).dp
    val dashSize = (CombatControlLayoutMetrics.DASH_SIZE_DP * scale).coerceAtLeast(48f).dp

    val moveAnchor = if (settings.leftHandedMode) Alignment.BottomEnd else Alignment.BottomStart
    val combatAnchor = if (settings.leftHandedMode) Alignment.BottomStart else Alignment.BottomEnd
    val sideSign = if (settings.leftHandedMode) 1f else -1f

    fun dpOffset(xDp: Float, yDp: Float): IntOffset = IntOffset(
        x = with(density) { xDp.dp.roundToPx() },
        y = with(density) { yDp.dp.roundToPx() }
    )

    // Floating or Fixed Move Joystick
    if (settings.floatingMoveJoystick) {
        FloatingMoveJoystickZone(
            accentColor = CyberCyan,
            outerSize = moveStickSize,
            leftHanded = settings.leftHandedMode,
            restOffsetX = settings.moveStickOffsetX,
            restOffsetY = settings.moveStickOffsetY,
            enabled = enabled,
            testTagName = "left_move_joystick",
            onVectorChanged = onMoveStickChanged,
            modifier = Modifier
                .align(moveAnchor)
                .fillMaxWidth(0.46f)
                .fillMaxHeight(0.70f)
        )
    } else {
        VirtualJoystick(
            label = "移动",
            accentColor = CyberCyan,
            outerSize = moveStickSize,
            enabled = enabled,
            testTagName = "left_move_joystick",
            onVectorChanged = onMoveStickChanged,
            modifier = Modifier
                .align(moveAnchor)
                .offset { dpOffset(settings.moveStickOffsetX, settings.moveStickOffsetY) }
        )
    }

    // Floating or Fixed Attack/Aim Joystick (placed before Skill/Dash buttons so button clicks always win!)
    if (settings.floatingAimJoystick) {
        FloatingAimJoystickZone(
            accentColor = CrimsonMoon,
            outerSize = aimStickSize,
            leftHanded = settings.leftHandedMode,
            restOffsetX = sideSign * (CombatControlLayoutMetrics.AIM_BASE_X_DP * scale) + settings.aimStickOffsetX,
            restOffsetY = (CombatControlLayoutMetrics.AIM_BASE_Y_DP * scale) + settings.aimStickOffsetY,
            releaseToFireMode = releaseToFireMode,
            enabled = enabled,
            testTagName = "right_aim_joystick",
            onAutoAimTap = onAutoAimTap,
            onManualAimChanged = onManualAimChanged,
            modifier = Modifier
                .align(combatAnchor)
                .fillMaxWidth(0.54f)
                .fillMaxHeight(0.72f)
        )
    } else {
        BrawlAimJoystick(
            label = "攻击",
            accentColor = CrimsonMoon,
            outerSize = aimStickSize,
            releaseToFireMode = releaseToFireMode,
            enabled = enabled,
            testTagName = "right_aim_joystick",
            onAutoAimTap = onAutoAimTap,
            onManualAimChanged = onManualAimChanged,
            modifier = Modifier
                .align(combatAnchor)
                .offset {
                    dpOffset(
                        sideSign * (CombatControlLayoutMetrics.AIM_BASE_X_DP * scale) + settings.aimStickOffsetX,
                        (CombatControlLayoutMetrics.AIM_BASE_Y_DP * scale) + settings.aimStickOffsetY
                    )
                }
        )
    }

    // Active Hero Skill 1 Pixel-Art Octagon Button
    SkillRingButton(
        skillName = skillName,
        shortLabel = "技能",
        accent = CyberCyan,
        iconKey = "btn_skill1",
        tag = "skill_button",
        cooldownRemaining = skillCooldownRemaining,
        cooldownTotal = skillCooldownTotal,
        size = skillSize,
        enabled = enabled,
        energyCost = skillEnergyCost,
        hasEnoughEnergy = currentEnergy >= skillEnergyCost,
        onClick = onSkillClick,
        modifier = Modifier
            .align(combatAnchor)
            .offset {
                dpOffset(
                    sideSign * (CombatControlLayoutMetrics.SKILL_BASE_X_DP * scale) + settings.skillBtnOffsetX,
                    (CombatControlLayoutMetrics.SKILL_BASE_Y_DP * scale) + settings.skillBtnOffsetY
                )
            }
    )

    // Active Hero Skill 2 (Ultimate) Pixel-Art Octagon Button — highest visual priority gold double-ring
    SkillRingButton(
        skillName = skill2Name,
        shortLabel = "奥义",
        accent = AmberGold,
        iconKey = "btn_skill2",
        tag = "skill2_button",
        cooldownRemaining = skill2CooldownRemaining,
        cooldownTotal = skill2CooldownTotal,
        size = ultSize,
        enabled = enabled,
        energyCost = skill2EnergyCost,
        hasEnoughEnergy = currentEnergy >= skill2EnergyCost,
        onClick = onSkill2Click,
        isUltimate = true,
        modifier = Modifier
            .align(combatAnchor)
            .offset {
                dpOffset(
                    sideSign * (CombatControlLayoutMetrics.ULT_BASE_X_DP * scale) + settings.skill2BtnOffsetX,
                    (CombatControlLayoutMetrics.ULT_BASE_Y_DP * scale) + settings.skill2BtnOffsetY
                )
            }
    )

    // Dash Pixel-Art Button
    ActionRoundButton(
        label = "闪避",
        accent = EmeraldVital,
        cooldownText = if (dashCooldownRemaining > 0.05f) String.format(Locale.US, "%.1f", dashCooldownRemaining) else null,
        iconKey = "btn_dash",
        size = dashSize,
        tag = "dash_button",
        enabled = enabled,
        onClick = onDashClick,
        modifier = Modifier
            .align(combatAnchor)
            .offset {
                dpOffset(
                    sideSign * (CombatControlLayoutMetrics.DASH_BASE_X_DP * scale) + settings.dashBtnOffsetX,
                    (CombatControlLayoutMetrics.DASH_BASE_Y_DP * scale) + settings.dashBtnOffsetY
                )
            }
    )
}

@Composable
private fun ActionRoundButton(
    label: String,
    accent: Color,
    cooldownText: String?,
    iconKey: String,
    size: Dp,
    tag: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val iconBmp = remember(iconKey) { PixelSpriteAtlas.hudIcon(iconKey) }
    val ready = cooldownText == null
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = if (ready) Color(0xE8161229) else Color(0xDA100D1E),
        border = BorderStroke(
            width = if (ready) 2.2.dp else 1.8.dp,
            color = if (ready) accent.copy(alpha = 0.94f) else Color(0xFF55506A)
        ),
        modifier = modifier
            .size(size)
            .testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = this.size.minDimension * 0.5f
                if (ready) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = 0.22f), Color.Transparent),
                            center = Offset(r, r),
                            radius = r
                        ),
                        radius = (r - 2.dp.toPx()).coerceAtLeast(1f),
                        center = Offset(r, r)
                    )
                }
                drawCircle(
                    color = accent.copy(alpha = if (ready) 0.28f else 0.12f),
                    radius = (r - 4.dp.toPx()).coerceAtLeast(1f),
                    center = Offset(r, r),
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Image(
                    bitmap = iconBmp,
                    contentDescription = label,
                    filterQuality = FilterQuality.None,
                    alpha = if (ready) 1f else 0.34f,
                    modifier = Modifier.size(19.dp)
                )
                if (ready) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        lineHeight = 10.sp,
                        color = TextPrimary,
                        maxLines = 1,
                        fontWeight = FontWeight.Black
                    )
                }
            }
            if (cooldownText != null) {
                Text(
                    cooldownText,
                    style = MaterialTheme.typography.labelLarge.copy(
                        shadow = Shadow(color = Color.Black, offset = Offset(0f, 1f), blurRadius = 4f)
                    ),
                    color = AmberGold,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

@Composable
private fun SkillRingButton(
    skillName: String,
    shortLabel: String,
    accent: Color,
    iconKey: String,
    tag: String,
    cooldownRemaining: Float,
    cooldownTotal: Float,
    size: Dp,
    enabled: Boolean,
    energyCost: Int = 0,
    hasEnoughEnergy: Boolean = true,
    onClick: () -> Unit,
    isUltimate: Boolean = false,
    modifier: Modifier = Modifier
) {
    val ready = cooldownRemaining <= 0.05f
    val canCast = ready && hasEnoughEnergy
    val progress = if (cooldownTotal > 0f) (1f - cooldownRemaining / cooldownTotal).coerceIn(0f, 1f) else 1f
    val iconBmp = remember(iconKey) { PixelSpriteAtlas.hudIcon(iconKey) }
    val activeAccent = if (canCast) accent else if (ready) Color(0xFF64748B) else ArcaneViolet.copy(alpha = 0.55f)

    // Unclipped outer Box ensures the floating mana cost pill is NEVER clipped by CircleShape
    Box(
        modifier = modifier
            .size(size + 10.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            onClick = onClick,
            enabled = enabled,
            shape = CircleShape,
            color = if (canCast) Color(0xEC181230) else Color(0xDC0E0B1A),
            border = BorderStroke(
                width = if (isUltimate && canCast) 3.dp else 2.2.dp,
                color = activeAccent
            ),
            modifier = Modifier.size(size)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = this.size.minDimension * 0.5f
                    val center = Offset(r, r)
                    if (canCast) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    accent.copy(alpha = if (isUltimate) 0.34f else 0.22f),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = r
                            ),
                            radius = (r - 2.dp.toPx()).coerceAtLeast(1f),
                            center = center
                        )
                    } else if (!ready) {
                        // Subtle radial dark sweep showing remaining cooldown pie
                        drawArc(
                            color = Color(0x8A06040D),
                            startAngle = -90f + 360f * progress,
                            sweepAngle = (360f * (1f - progress)).coerceAtLeast(0f),
                            useCenter = true,
                            topLeft = Offset.Zero,
                            size = this.size
                        )
                    }
                    // Cooldown track & progress ring flush inside the circular rim
                    val arcInset = 3.2.dp.toPx()
                    val arcDim = (this.size.minDimension - arcInset * 2f).coerceAtLeast(1f)
                    drawArc(
                        color = Color(0x6607050E),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(arcInset, arcInset),
                        size = androidx.compose.ui.geometry.Size(arcDim, arcDim),
                        style = Stroke(width = 3.2.dp.toPx())
                    )
                    drawArc(
                        color = if (hasEnoughEnergy) accent else Color(0xFF64748B),
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        topLeft = Offset(arcInset, arcInset),
                        size = androidx.compose.ui.geometry.Size(arcDim, arcDim),
                        style = Stroke(width = if (isUltimate) 3.2.dp.toPx() else 2.6.dp.toPx())
                    )
                }

                // Pixel skill icon stays visible underneath cooldown countdown (dimmed while cooling down/OOM)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Image(
                        bitmap = iconBmp,
                        contentDescription = skillName,
                        filterQuality = FilterQuality.None,
                        alpha = if (canCast) 1f else 0.34f,
                        modifier = Modifier.size(if (isUltimate) 23.dp else 21.dp)
                    )
                    if (ready) {
                        Text(
                            shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            lineHeight = 10.sp,
                            color = if (hasEnoughEnergy) TextPrimary else Color(0xFF94A3B8),
                            fontWeight = FontWeight.Black,
                            maxLines = 1
                        )
                    }
                }

                if (!ready) {
                    Text(
                        text = String.format(Locale.US, "%.1f", cooldownRemaining),
                        style = MaterialTheme.typography.titleSmall.copy(
                            shadow = Shadow(color = Color.Black, offset = Offset(0f, 1.5f), blurRadius = 5f)
                        ),
                        color = AmberGold,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }

        // Unclipped floating mana cost pill anchored cleanly at top-right rim
        if (energyCost > 0) {
            Surface(
                color = if (hasEnoughEnergy) Color(0xF2082640) else Color(0xF24C0519),
                border = BorderStroke(1.dp, if (hasEnoughEnergy) CyberCyan else CrimsonMoon),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 1.dp, end = 1.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(4.5.dp)
                            .rotate(45f)
                            .background(if (hasEnoughEnergy) CyberCyan else CrimsonMoon)
                    )
                    Text(
                        text = "$energyCost",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        lineHeight = 10.sp,
                        color = if (hasEnoughEnergy) Color(0xFFBAE6FD) else Color(0xFFFDA4AF),
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }
    }
}
