package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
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
    testTagName: String,
    onVectorChanged: (x: Float, y: Float, active: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val radiusPx = with(density) { (outerSize / 2f).toPx() }
    val knobMaxTravel = radiusPx * 0.62f
    val restOffXPx = with(density) { restOffsetX.dp.toPx() }
    val restOffYPx = with(density) { restOffsetY.dp.toPx() }

    var active by remember { mutableStateOf(false) }
    var touchOrigin by remember { mutableStateOf<Offset?>(null) }
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    val latestOnVectorChanged by rememberUpdatedState(onVectorChanged)

    DisposableEffect(Unit) {
        onDispose {
            latestOnVectorChanged(0f, 0f, false)
        }
    }

    Box(
        modifier = modifier
            .testTag(testTagName)
            .pointerInput(outerSize) {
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
                (size.width - radiusPx - 14f + restOffXPx).coerceIn(radiusPx, maxCenterX)
            } else {
                (radiusPx + 14f + restOffXPx).coerceIn(radiusPx, maxCenterX)
            }
            val restCenterY = (size.height - radiusPx - 10f + restOffYPx).coerceIn(radiusPx, maxCenterY)
            val c = touchOrigin ?: Offset(restCenterX, restCenterY)

            // Subtle translucent outer halo when active, ultra-clean idle anchor hint when resting
            drawCircle(
                color = SpireSurface.copy(alpha = if (active) 0.44f else 0.24f),
                radius = radiusPx,
                center = c
            )
            drawCircle(
                color = accentColor.copy(alpha = if (active) 0.85f else 0.34f),
                radius = radiusPx - 2f,
                center = c,
                style = Stroke(width = if (active) 3.2f else 1.8f)
            )
            drawCircle(
                color = accentColor.copy(alpha = if (active) 0.22f else 0.14f),
                radius = radiusPx * 0.46f,
                center = c,
                style = Stroke(width = 1.4f)
            )
            val knobCenter = c + knobOffset
            drawCircle(
                color = accentColor.copy(alpha = if (active) 0.34f else 0.16f),
                radius = radiusPx * 0.46f,
                center = knobCenter
            )
            drawCircle(
                color = accentColor.copy(alpha = if (active) 0.92f else 0.56f),
                radius = radiusPx * 0.32f,
                center = knobCenter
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

    DisposableEffect(Unit) {
        onDispose {
            latestOnVectorChanged(0f, 0f, false)
        }
    }

    Box(
        modifier = modifier
            .size(outerSize)
            .testTag(testTagName)
            .pointerInput(outerSize) {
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
            drawCircle(
                color = accentColor.copy(alpha = if (active) 0.38f else 0.20f),
                radius = size.minDimension * 0.24f,
                center = knobCenter
            )
            drawCircle(
                color = accentColor.copy(alpha = if (active) 0.94f else 0.68f),
                radius = size.minDimension * 0.17f,
                center = knobCenter
            )
        }
        if (!active) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary.copy(alpha = 0.72f),
                fontWeight = FontWeight.Bold
            )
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

    DisposableEffect(Unit) {
        onDispose {
            latestOnManualAimChanged(0f, 0f, 0f, false, true)
        }
    }

    Box(
        modifier = modifier
            .size(outerSize)
            .testTag(testTagName)
            .pointerInput(outerSize, releaseToFireMode) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val downTimeMs = System.currentTimeMillis()
                    val center = Offset(radiusPx, radiusPx)
                    var maxDragDist = 0f
                    var completedNormally = false
                    active = true
                    inCancel = false

                    fun update(pos: Offset) {
                        val dx = pos.x - center.x
                        val dy = pos.y - center.y
                        val dist = hypot(dx, dy)
                        if (dist > maxDragDist) maxDragDist = dist
                        val clampedDist = dist.coerceAtMost(knobMaxTravel)
                        val nx = if (dist > 0.001f) dx / dist else 0f
                        val ny = if (dist > 0.001f) dy / dist else 0f
                        knobOffset = Offset(nx * clampedDist, ny * clampedDist)
                        val normMag = (clampedDist / knobMaxTravel).coerceIn(0f, 1f)
                        val cancelNow = releaseToFireMode && normMag < 0.24f && maxDragDist > radiusPx * 0.28f
                        inCancel = cancelNow
                        latestOnManualAimChanged(nx, ny, normMag, true, cancelNow)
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
                        completedNormally = true
                    } finally {
                        val elapsedMs = System.currentTimeMillis() - downTimeMs
                        val wasQuickTap = completedNormally && elapsedMs <= 220L && maxDragDist < radiusPx * 0.30f
                        active = false
                        inCancel = false
                        knobOffset = Offset.Zero
                        if (!completedNormally) {
                            latestOnManualAimChanged(0f, 0f, 0f, false, true)
                        } else if (wasQuickTap) {
                            latestOnManualAimChanged(0f, 0f, 0f, false, true)
                            latestOnAutoAimTap()
                        } else {
                            latestOnManualAimChanged(0f, 0f, 0f, false, false)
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
            drawCircle(
                color = Color(0xFF07050E).copy(alpha = if (active) 0.85f else 0.60f),
                radius = size.minDimension * 0.21f,
                center = knobCenter
            )
            drawCircle(
                color = ringColor.copy(alpha = if (active) 0.95f else 0.72f),
                radius = size.minDimension * 0.18f,
                center = knobCenter
            )
            drawCircle(
                color = Color.White.copy(alpha = if (active) 0.38f else 0.22f),
                radius = size.minDimension * 0.08f,
                center = Offset(knobCenter.x - 3f, knobCenter.y - 3f)
            )
        }
        if (!active) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary.copy(alpha = 0.88f),
                fontWeight = FontWeight.Black
            )
        } else if (inCancel) {
            Text(
                text = "取消",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFFF4D6D),
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * Clean ergonomic combat overlay matching commercial pixel-roguelike ergonomics:
 * - Left half supports full-zone Floating Joystick (or Fixed Joystick via Settings)
 * - Right-edge weapon switching is handled by the 3 vertical weapon slot frames in GameplayScreen,
 *   keeping the bottom-right button cluster clean and spacious!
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
    weaponCount: Int,
    maxBagSlots: Int,
    releaseToFireMode: Boolean = false,
    nearbyPrompt: String?,
    onMoveStickChanged: (Float, Float, Boolean) -> Unit,
    onAutoAimTap: () -> Unit,
    onManualAimChanged: (nx: Float, ny: Float, mag: Float, active: Boolean, inCancelZone: Boolean) -> Unit,
    onSkillClick: () -> Unit,
    onSkill2Click: () -> Unit,
    onDashClick: () -> Unit,
    onInteractClick: () -> Unit,
    onOpenForgeClick: () -> Unit
) {
    val density = LocalDensity.current
    val scale = settings.controlScale.coerceIn(0.8f, 1.3f)
    val moveStickSize = (130f * scale).dp
    val aimStickSize = (118f * scale).dp
    val skillSize = (64f * scale).coerceAtLeast(48f).dp
    val ultSize = (62f * scale).coerceAtLeast(48f).dp
    val dashSize = (52f * scale).coerceAtLeast(48f).dp
    val bagSize = 48.dp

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
            testTagName = "left_move_joystick",
            onVectorChanged = onMoveStickChanged,
            modifier = Modifier
                .align(moveAnchor)
                .offset { dpOffset(settings.moveStickOffsetX, settings.moveStickOffsetY) }
        )
    }

    // Brawl Stars Aim + Attack Joystick (compact 118dp inset so right weapon bar & floor stay unobstructed)
    BrawlAimJoystick(
        label = "攻击",
        accentColor = CrimsonMoon,
        outerSize = aimStickSize,
        releaseToFireMode = releaseToFireMode,
        testTagName = "right_aim_joystick",
        onAutoAimTap = onAutoAimTap,
        onManualAimChanged = onManualAimChanged,
        modifier = Modifier
            .align(combatAnchor)
            .offset { dpOffset(sideSign * 8f + settings.aimStickOffsetX, -8f + settings.aimStickOffsetY) }
    )

    // Active Hero Skill 1 Ring Button
    SkillRingButton(
        skillName = skillName,
        shortLabel = "技能",
        accent = CyberCyan,
        icon = Icons.Default.AutoAwesome,
        tag = "skill_button",
        cooldownRemaining = skillCooldownRemaining,
        cooldownTotal = skillCooldownTotal,
        size = skillSize,
        onClick = onSkillClick,
        modifier = Modifier
            .align(combatAnchor)
            .offset {
                dpOffset(
                    sideSign * (142f * scale) + settings.skillBtnOffsetX,
                    -6f + settings.skillBtnOffsetY
                )
            }
    )

    // Active Hero Skill 2 (Ultimate) Ring Button — highest visual priority gold double-ring
    SkillRingButton(
        skillName = skill2Name,
        shortLabel = "奥义",
        accent = AmberGold,
        icon = Icons.Default.Whatshot,
        tag = "skill2_button",
        cooldownRemaining = skill2CooldownRemaining,
        cooldownTotal = skill2CooldownTotal,
        size = ultSize,
        onClick = onSkill2Click,
        isUltimate = true,
        modifier = Modifier
            .align(combatAnchor)
            .offset {
                dpOffset(
                    sideSign * (142f * scale) + settings.skill2BtnOffsetX,
                    -(82f * scale) + settings.skill2BtnOffsetY
                )
            }
    )

    // Dash Button
    ActionRoundButton(
        label = "闪避",
        accent = EmeraldVital,
        cooldownText = if (dashCooldownRemaining > 0.05f) String.format(Locale.US, "%.1f", dashCooldownRemaining) else null,
        icon = Icons.Default.Bolt,
        size = dashSize,
        tag = "dash_button",
        onClick = onDashClick,
        modifier = Modifier
            .align(combatAnchor)
            .offset {
                dpOffset(
                    sideSign * (216f * scale) + settings.dashBtnOffsetX,
                    -6f + settings.dashBtnOffsetY
                )
            }
    )

    // Backpack utility button — intentionally muted slate-steel so Ultimate & Skill stay dominant!
    BagUtilityButton(
        label = "$weaponCount/$maxBagSlots",
        size = bagSize,
        tag = "open_forge_button",
        onClick = onOpenForgeClick,
        modifier = Modifier
            .align(combatAnchor)
            .offset {
                dpOffset(
                    sideSign * (216f * scale) + settings.bagBtnOffsetX,
                    -(72f * scale) + settings.bagBtnOffsetY
                )
            }
    )
}

@Composable
private fun BagUtilityButton(
    label: String,
    size: Dp,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bagBmp = remember { PixelSpriteAtlas.hudIcon("bag") }
    PixelRpgFrame(
        onClick = onClick,
        tier = RpgTier.CANVAS,
        borderColor = Color(0xFF7D88A8),
        backgroundColor = Color(0xCC141224),
        cutSize = 6.dp,
        showRivets = false,
        modifier = modifier
            .size(size)
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
        ) {
            Image(
                bitmap = bagBmp,
                contentDescription = "背包",
                filterQuality = FilterQuality.None,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFB8C2DF),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ActionRoundButton(
    label: String,
    accent: Color,
    cooldownText: String?,
    icon: ImageVector,
    size: Dp,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    PixelRpgFrame(
        onClick = onClick,
        tier = RpgTier.SECTION,
        backgroundColor = if (cooldownText == null) Color(0xE2161229) else Color(0xD8100D1E),
        borderColor = if (cooldownText == null) accent.copy(alpha = 0.92f) else Color(0xFF55506A),
        cutSize = 8.dp,
        showRivets = false,
        modifier = modifier
            .size(size)
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
        ) {
            if (cooldownText != null) {
                Text(cooldownText, style = MaterialTheme.typography.labelLarge, color = TextPrimary, fontWeight = FontWeight.Bold)
            } else {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(18.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = TextPrimary, maxLines = 1, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SkillRingButton(
    skillName: String,
    shortLabel: String,
    accent: Color,
    icon: ImageVector,
    tag: String,
    cooldownRemaining: Float,
    cooldownTotal: Float,
    size: Dp,
    onClick: () -> Unit,
    isUltimate: Boolean = false,
    modifier: Modifier = Modifier
) {
    val ready = cooldownRemaining <= 0.05f
    val progress = if (cooldownTotal > 0f) (1f - cooldownRemaining / cooldownTotal).coerceIn(0f, 1f) else 1f
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (ready) Color(0xE6181230) else Color(0xD8100D1E),
        border = BorderStroke(
            width = if (isUltimate && ready) 2.6.dp else 2.dp,
            color = if (ready) accent else ArcaneViolet.copy(alpha = 0.45f)
        ),
        modifier = modifier
            .size(size)
            .testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(size)) {
                val r = this.size.minDimension * 0.5f
                // Subtle dark beveled inner ring for tactile arcade depth
                drawCircle(
                    color = Color(0xFF07050E).copy(alpha = 0.55f),
                    radius = r - 3.dp.toPx(),
                    center = Offset(r, r),
                    style = Stroke(width = 3.dp.toPx())
                )
                if (ready) {
                    drawCircle(
                        color = accent.copy(alpha = if (isUltimate) 0.28f else 0.16f),
                        radius = r - 4f,
                        center = Offset(r, r)
                    )
                    if (isUltimate) {
                        drawCircle(
                            color = accent.copy(alpha = 0.62f),
                            radius = r - 6.dp.toPx(),
                            center = Offset(r, r),
                            style = Stroke(width = 1.6.dp.toPx())
                        )
                    }
                }
                drawArc(
                    color = accent,
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    style = Stroke(width = 4.6f)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (ready) {
                    Icon(icon, contentDescription = skillName, tint = accent, modifier = Modifier.size(if (isUltimate) 22.dp else 20.dp))
                    Text(shortLabel, style = MaterialTheme.typography.labelSmall, color = TextPrimary, fontWeight = FontWeight.Black)
                } else {
                    Text(
                        text = String.format(Locale.US, "%.1f", cooldownRemaining),
                        style = MaterialTheme.typography.titleMedium,
                        color = AmberGold,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
