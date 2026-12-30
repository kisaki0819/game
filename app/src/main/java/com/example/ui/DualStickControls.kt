package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.SwapHoriz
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
            .pointerInput(Unit) {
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
            // Inner crosshair guides
            drawCircle(
                color = accentColor.copy(alpha = 0.22f),
                radius = size.minDimension * 0.24f,
                center = c,
                style = Stroke(width = 1.5f)
            )
            // Movable thumb knob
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

@Composable
fun CombatActionCluster(
    skillName: String,
    skillCooldownRemaining: Float,
    skillCooldownTotal: Float,
    dashCooldownRemaining: Float,
    weaponCount: Int,
    nearbyPrompt: String?,
    onAimStickChanged: (Float, Float, Boolean) -> Unit,
    onSkillClick: () -> Unit,
    onDashClick: () -> Unit,
    onSwapWeaponClick: () -> Unit,
    onInteractClick: () -> Unit,
    onOpenForgeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (nearbyPrompt != null) {
            Surface(
                onClick = onInteractClick,
                color = AmberGold.copy(alpha = 0.92f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("interact_button")
            ) {
                Text(
                    text = nearbyPrompt,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFF0A0814),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }

        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Secondary combat column: Swap, Forge, Dash
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionRoundButton(
                        label = "合成",
                        accent = ArcaneViolet,
                        cooldownText = null,
                        icon = Icons.Default.Handyman,
                        tag = "open_forge_button",
                        onClick = onOpenForgeClick
                    )
                    ActionRoundButton(
                        label = "切枪($weaponCount)",
                        accent = CyberCyan,
                        cooldownText = null,
                        icon = Icons.Default.SwapHoriz,
                        tag = "swap_weapon_button",
                        onClick = onSwapWeaponClick
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActionRoundButton(
                        label = "闪避",
                        accent = Color(0xFF2EE59D),
                        cooldownText = if (dashCooldownRemaining > 0.05f) String.format("%.1f", dashCooldownRemaining) else null,
                        icon = Icons.Default.Bolt,
                        tag = "dash_button",
                        onClick = onDashClick
                    )
                    SkillRingButton(
                        skillName = skillName,
                        cooldownRemaining = skillCooldownRemaining,
                        cooldownTotal = skillCooldownTotal,
                        onClick = onSkillClick
                    )
                }
            }

            // Right Aim + Fire Virtual Stick
            VirtualJoystick(
                label = "瞄准/开火",
                accentColor = CrimsonMoon,
                outerSize = 132.dp,
                testTagName = "right_aim_joystick",
                onVectorChanged = onAimStickChanged
            )
        }
    }
}

@Composable
private fun ActionRoundButton(
    label: String,
    accent: Color,
    cooldownText: String?,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = SpireSurface.copy(alpha = 0.85f),
        border = BorderStroke(1.5.dp, if (cooldownText == null) accent else Color.Gray),
        modifier = Modifier
            .size(54.dp)
            .testTag(tag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (cooldownText != null) {
                Text(cooldownText, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
            } else {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(20.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
            }
        }
    }
}

@Composable
private fun SkillRingButton(
    skillName: String,
    cooldownRemaining: Float,
    cooldownTotal: Float,
    onClick: () -> Unit
) {
    val ready = cooldownRemaining <= 0.05f
    val progress = if (cooldownTotal > 0f) (1f - cooldownRemaining / cooldownTotal).coerceIn(0f, 1f) else 1f
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (ready) CyberCyan.copy(alpha = 0.24f) else SpireSurface.copy(alpha = 0.82f),
        border = BorderStroke(2.dp, if (ready) CyberCyan else ArcaneViolet.copy(alpha = 0.5f)),
        modifier = Modifier
            .size(64.dp)
            .testTag("skill_button")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(64.dp)) {
                drawArc(
                    color = CyberCyan,
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    style = Stroke(width = 4f)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (ready) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = skillName, tint = CyberCyan, modifier = Modifier.size(22.dp))
                    Text("技能", style = MaterialTheme.typography.labelSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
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
