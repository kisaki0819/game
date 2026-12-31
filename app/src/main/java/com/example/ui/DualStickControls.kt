package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.PlayerControlSettings
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ArcaneViolet
import com.example.ui.theme.CrimsonMoon
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.SpireSurface
import com.example.ui.theme.TextPrimary
import kotlin.math.hypot

/**
 * High-precision virtual thumbstick using independent pointerInput gesture streams
 * so left movement stick and right aim/attack stick operate simultaneously without interference.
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

    Box(
        modifier = modifier
            .size(outerSize)
            .testTag(testTagName)
            .pointerInput(outerSize) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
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
                        onVectorChanged(nx * normMag, ny * normMag, true)
                    }

                    update(down.position)
                    val pointerId = down.id
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (!change.pressed) break
                        update(change.position)
                        change.consume()
                    }
                    active = false
                    knobOffset = Offset.Zero
                    onVectorChanged(0f, 0f, false)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(outerSize)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = SpireSurface.copy(alpha = if (active) 0.68f else 0.42f),
                radius = size.minDimension / 2f,
                center = c
            )
            drawCircle(
                color = accentColor.copy(alpha = if (active) 0.9f else 0.48f),
                radius = size.minDimension / 2f - 2f,
                center = c,
                style = Stroke(width = if (active) 3.5f else 2f)
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.22f),
                radius = size.minDimension * 0.24f,
                center = c,
                style = Stroke(width = 1.5f)
            )
            val knobCenter = c + knobOffset
            drawCircle(
                color = accentColor.copy(alpha = if (active) 0.4f else 0.22f),
                radius = size.minDimension * 0.24f,
                center = knobCenter
            )
            drawCircle(
                color = accentColor.copy(alpha = if (active) 0.95f else 0.72f),
                radius = size.minDimension * 0.17f,
                center = knobCenter
            )
        }
        if (!active) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary.copy(alpha = 0.7f),
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * Brawl Stars-style Attack & Aim Thumbstick:
 * - Quick Tap (< 210ms & small drag): triggers instant auto-aim shot (`onAutoAimTap`).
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

    Box(
        modifier = modifier
            .size(outerSize)
            .testTag(testTagName)
            .pointerInput(outerSize, releaseToFireMode) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downTimeMs = System.currentTimeMillis()
                    val center = Offset(radiusPx, radiusPx)
                    var maxDragDist = 0f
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
                        onManualAimChanged(nx, ny, normMag, true, cancelNow)
                    }

                    update(down.position)
                    val pointerId = down.id
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (!change.pressed) break
                        update(change.position)
                        change.consume()
                    }
                    val elapsedMs = System.currentTimeMillis() - downTimeMs
                    val wasQuickTap = elapsedMs <= 220L && maxDragDist < radiusPx * 0.30f
                    active = false
                    inCancel = false
                    knobOffset = Offset.Zero
                    if (wasQuickTap) {
                        onManualAimChanged(0f, 0f, 0f, false, true)
                        onAutoAimTap()
                    } else {
                        onManualAimChanged(0f, 0f, 0f, false, false)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val ringColor = if (inCancel) Color(0xFFFF4D6D) else accentColor
        Canvas(modifier = Modifier.size(outerSize)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = SpireSurface.copy(alpha = if (active) 0.72f else 0.44f),
                radius = size.minDimension / 2f,
                center = c
            )
            drawCircle(
                color = ringColor.copy(alpha = if (active) 0.94f else 0.52f),
                radius = size.minDimension / 2f - 2f,
                center = c,
                style = Stroke(width = if (active) 3.8f else 2f)
            )
            drawCircle(
                color = if (inCancel) Color(0xFFFF4D6D).copy(alpha = 0.45f) else accentColor.copy(alpha = 0.24f),
                radius = size.minDimension * 0.24f,
                center = c,
                style = Stroke(width = 1.8f)
            )
            val knobCenter = c + knobOffset
            drawCircle(
                color = ringColor.copy(alpha = if (active) 0.42f else 0.24f),
                radius = size.minDimension * 0.24f,
                center = knobCenter
            )
            drawCircle(
                color = ringColor.copy(alpha = if (active) 0.96f else 0.75f),
                radius = size.minDimension * 0.17f,
                center = knobCenter
            )
        }
        if (!active) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary.copy(alpha = 0.85f),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (releaseToFireMode) "拖瞄/点射" else "点自瞄/拖手瞄",
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor.copy(alpha = 0.85f)
                )
            }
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
 * Full customizable dual-stick & action button overlay.
 * Matches exact coordinates of KeybindEditorModal so player drag layouts apply 1:1 in battle.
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
    onSwapWeaponClick: () -> Unit,
    onInteractClick: () -> Unit,
    onOpenForgeClick: () -> Unit
) {
    val density = LocalDensity.current
    val scale = settings.controlScale.coerceIn(0.8f, 1.3f)
    val stickSize = (132f * scale).dp
    val skillSize = (64f * scale).coerceAtLeast(48f).dp
    val actionSize = (54f * scale).coerceAtLeast(48f).dp

    val moveAnchor = if (settings.leftHandedMode) Alignment.BottomEnd else Alignment.BottomStart
    val combatAnchor = if (settings.leftHandedMode) Alignment.BottomStart else Alignment.BottomEnd
    val sideSign = if (settings.leftHandedMode) 1f else -1f

    fun dpOffset(xDp: Float, yDp: Float): IntOffset = IntOffset(
        x = with(density) { xDp.dp.roundToPx() },
        y = with(density) { yDp.dp.roundToPx() }
    )

    // Contextual interact / pickup prompt above combat controls
    if (nearbyPrompt != null) {
        Surface(
            onClick = onInteractClick,
            color = AmberGold.copy(alpha = 0.94f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
                .testTag("interact_button")
        ) {
            Text(
                text = nearbyPrompt,
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFF0A0814),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }
    }

    // Move Virtual Joystick
    VirtualJoystick(
        label = "移动",
        accentColor = CyberCyan,
        outerSize = stickSize,
        testTagName = "left_move_joystick",
        onVectorChanged = onMoveStickChanged,
        modifier = Modifier
            .align(moveAnchor)
            .offset { dpOffset(settings.moveStickOffsetX, settings.moveStickOffsetY) }
    )

    // Brawl Stars Aim + Attack Joystick (Tap = Auto-Aim, Drag = Live Trajectory Manual Aim)
    BrawlAimJoystick(
        label = "攻击",
        accentColor = CrimsonMoon,
        outerSize = stickSize,
        releaseToFireMode = releaseToFireMode,
        testTagName = "right_aim_joystick",
        onAutoAimTap = onAutoAimTap,
        onManualAimChanged = onManualAimChanged,
        modifier = Modifier
            .align(combatAnchor)
            .offset { dpOffset(settings.aimStickOffsetX, settings.aimStickOffsetY) }
    )

    // Active Hero Skill 1 Ring Button
    SkillRingButton(
        skillName = skillName,
        shortLabel = "技能一",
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
                    sideSign * (146f * scale) + settings.skillBtnOffsetX,
                    -4f + settings.skillBtnOffsetY
                )
            }
    )

    // Active Hero Skill 2 (Ultimate) Ring Button positioned ergonomically above Aim Stick
    SkillRingButton(
        skillName = skill2Name,
        shortLabel = "奥义",
        accent = AmberGold,
        icon = Icons.Default.Whatshot,
        tag = "skill2_button",
        cooldownRemaining = skill2CooldownRemaining,
        cooldownTotal = skill2CooldownTotal,
        size = skillSize,
        onClick = onSkill2Click,
        modifier = Modifier
            .align(combatAnchor)
            .offset {
                dpOffset(
                    sideSign * (76f * scale) + settings.skill2BtnOffsetX,
                    -(142f * scale) + settings.skill2BtnOffsetY
                )
            }
    )

    // Dash Button
    ActionRoundButton(
        label = "闪避",
        accent = Color(0xFF2EE59D),
        cooldownText = if (dashCooldownRemaining > 0.05f) String.format("%.1f", dashCooldownRemaining) else null,
        icon = Icons.Default.Bolt,
        size = actionSize,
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

    // Swap Weapon Button
    ActionRoundButton(
        label = "切换($weaponCount)",
        accent = CyberCyan,
        cooldownText = null,
        icon = Icons.Default.SwapHoriz,
        size = actionSize,
        tag = "swap_weapon_button",
        onClick = onSwapWeaponClick,
        modifier = Modifier
            .align(combatAnchor)
            .offset {
                dpOffset(
                    sideSign * (146f * scale) + settings.swapBtnOffsetX,
                    -(76f * scale) + settings.swapBtnOffsetY
                )
            }
    )

    // Backpack & Forge Button
    ActionRoundButton(
        label = "背包$weaponCount/$maxBagSlots",
        accent = AmberGold,
        cooldownText = null,
        icon = Icons.Default.Handyman,
        size = actionSize,
        tag = "open_forge_button",
        onClick = onOpenForgeClick,
        modifier = Modifier
            .align(combatAnchor)
            .offset {
                dpOffset(
                    sideSign * (212f * scale) + settings.bagBtnOffsetX,
                    -(76f * scale) + settings.bagBtnOffsetY
                )
            }
    )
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
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = SpireSurface.copy(alpha = 0.85f),
        border = BorderStroke(1.5.dp, if (cooldownText == null) accent else Color.Gray),
        modifier = modifier
            .size(size)
            .testTag(tag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (cooldownText != null) {
                Text(cooldownText, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
            } else {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(19.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = TextPrimary, maxLines = 1)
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
    modifier: Modifier = Modifier
) {
    val ready = cooldownRemaining <= 0.05f
    val progress = if (cooldownTotal > 0f) (1f - cooldownRemaining / cooldownTotal).coerceIn(0f, 1f) else 1f
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (ready) accent.copy(alpha = 0.24f) else SpireSurface.copy(alpha = 0.82f),
        border = BorderStroke(2.dp, if (ready) accent else ArcaneViolet.copy(alpha = 0.5f)),
        modifier = modifier
            .size(size)
            .testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(size)) {
                drawArc(
                    color = accent,
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    style = Stroke(width = 4f)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (ready) {
                    Icon(icon, contentDescription = skillName, tint = accent, modifier = Modifier.size(22.dp))
                    Text(shortLabel, style = MaterialTheme.typography.labelSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
                } else {
                    Text(
                        text = String.format("%.1f", cooldownRemaining),
                        style = MaterialTheme.typography.titleMedium,
                        color = AmberGold,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
