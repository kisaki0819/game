package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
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
import com.example.ui.theme.CrimsonMoon
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.EmeraldVital
import com.example.ui.theme.SpireBorder
import com.example.ui.theme.SpireSurface
import com.example.ui.theme.SpireVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

/**
 * Interactive full-screen landscape keybind layout editor.
 * Players can drag any joystick or action button anywhere on screen, adjust button scale,
 * switch to left-handed mirror mode, or reset to defaults.
 */
@Composable
fun KeybindEditorModal(
    settings: PlayerControlSettings,
    onUpdateSettings: ((PlayerControlSettings) -> PlayerControlSettings) -> Unit,
    onResetKeybinds: () -> Unit,
    onDismiss: () -> Unit
) {
    val scale = settings.controlScale.coerceIn(0.8f, 1.3f)
    val moveStickSize = (CombatControlLayoutMetrics.MOVE_SIZE_DP * scale).dp
    val aimStickSize = (CombatControlLayoutMetrics.AIM_SIZE_DP * scale).dp
    val skillSize = (CombatControlLayoutMetrics.SKILL_SIZE_DP * scale).coerceAtLeast(48f).dp
    val ultSize = (CombatControlLayoutMetrics.ULT_SIZE_DP * scale).coerceAtLeast(48f).dp
    val dashSize = (CombatControlLayoutMetrics.DASH_SIZE_DP * scale).coerceAtLeast(48f).dp
    val bagSize = CombatControlLayoutMetrics.BAG_SIZE_DP.dp

    val moveAnchor = if (settings.leftHandedMode) Alignment.BottomEnd else Alignment.BottomStart
    val combatAnchor = if (settings.leftHandedMode) Alignment.BottomStart else Alignment.BottomEnd

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE80A0816))
            .consumeAllPointerEvents()
            .testTag("keybind_editor_modal")
    ) {
        // Subtle tactical alignment grid
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 48.dp.toPx()
            var x = step
            while (x < size.width) {
                drawLine(Color(0x18FFFFFF), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += step
            }
            var y = step
            while (y < size.height) {
                drawLine(Color(0x18FFFFFF), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += step
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            val availW = maxWidth.value.coerceAtLeast(320f)
            val availH = maxHeight.value.coerceAtLeast(240f)
            val sideSign = if (settings.leftHandedMode) 1f else -1f

            fun clampXFor(sizeDp: Dp, baseDp: Float, rawOffset: Float, isRightAligned: Boolean): Float {
                val maxTravel = (availW - sizeDp.value).coerceAtLeast(0f)
                return if (isRightAligned) {
                    (baseDp + rawOffset).coerceIn(-maxTravel, 0f) - baseDp
                } else {
                    (baseDp + rawOffset).coerceIn(0f, maxTravel) - baseDp
                }
            }

            fun clampYFor(sizeDp: Dp, baseDp: Float, rawOffset: Float): Float {
                val maxUp = (availH - sizeDp.value - 64f).coerceAtLeast(0f)
                return (baseDp + rawOffset).coerceIn(-maxUp, 0f) - baseDp
            }

            // Top floating toolbar (horizontally scrollable on narrow landscape screens)
            PixelRpgFrame(
                tier = RpgTier.SECTION,
                borderColor = AmberGold,
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.OpenWith, contentDescription = "拖动调整", tint = AmberGold, modifier = Modifier.size(18.dp))
                        Column {
                            Text("自定义键位布局", style = MaterialTheme.typography.titleSmall, color = AmberGold, fontWeight = FontWeight.Bold)
                            Text("直接拖动下方按键或摇杆调整位置", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }

                    // Button scale slider
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.width(175.dp)
                    ) {
                        Text("缩放 ${(scale * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = CyberCyan, fontWeight = FontWeight.Bold)
                        Slider(
                            value = scale,
                            onValueChange = { v -> onUpdateSettings { it.copy(controlScale = v.coerceIn(0.8f, 1.3f)) } },
                            valueRange = 0.8f..1.3f,
                            colors = SliderDefaults.colors(thumbColor = CyberCyan, activeTrackColor = CyberCyan),
                            modifier = Modifier.weight(1f).testTag("keybind_scale_slider")
                        )
                    }

                    // Floating vs Fixed Joystick switch
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(if (settings.floatingMoveJoystick) "悬浮摇杆" else "固定摇杆", style = MaterialTheme.typography.labelMedium, color = AmberGold)
                        Switch(
                            checked = settings.floatingMoveJoystick,
                            onCheckedChange = { checked -> onUpdateSettings { it.copy(floatingMoveJoystick = checked) } },
                            colors = SwitchDefaults.colors(checkedThumbColor = SpireVoid, checkedTrackColor = AmberGold),
                            modifier = Modifier.testTag("keybind_floating_switch")
                        )
                    }

                    // Left-handed mirror switch
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("左手", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                        Switch(
                            checked = settings.leftHandedMode,
                            onCheckedChange = { checked ->
                                onUpdateSettings {
                                    if (it.leftHandedMode == checked) it
                                    else it.copy(
                                        leftHandedMode = checked,
                                        moveStickOffsetX = -it.moveStickOffsetX,
                                        aimStickOffsetX = -it.aimStickOffsetX,
                                        skillBtnOffsetX = -it.skillBtnOffsetX,
                                        skill2BtnOffsetX = -it.skill2BtnOffsetX,
                                        dashBtnOffsetX = -it.dashBtnOffsetX,
                                        bagBtnOffsetX = -it.bagBtnOffsetX
                                    )
                                }
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = SpireVoid, checkedTrackColor = EmeraldVital),
                            modifier = Modifier.testTag("keybind_lefthand_switch")
                        )
                    }

                    OutlinedButton(
                        onClick = onResetKeybinds,
                        border = BorderStroke(1.dp, SpireBorder),
                        modifier = Modifier.height(48.dp).testTag("keybind_reset_button")
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = "重置", tint = TextPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("恢复默认", color = TextPrimary)
                    }

                    RpgGameButton(
                        onClick = onDismiss,
                        containerColor = AmberGold,
                        contentColor = SpireVoid,
                        modifier = Modifier.height(48.dp).testTag("keybind_done_button")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = "完成", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("保存完成", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Draggable Move Stick
            val moveRight = settings.leftHandedMode
            val combatRight = !settings.leftHandedMode
            DraggableControlPreview(
                label = "移动摇杆",
                accent = CyberCyan,
                size = moveStickSize,
                offsetX = settings.moveStickOffsetX,
                offsetY = settings.moveStickOffsetY,
                icon = null,
                tag = "drag_move_stick",
                onDragDelta = { dx, dy ->
                    onUpdateSettings {
                        it.copy(
                            moveStickOffsetX = clampXFor(moveStickSize, 0f, it.moveStickOffsetX + dx, moveRight),
                            moveStickOffsetY = clampYFor(moveStickSize, 0f, it.moveStickOffsetY + dy)
                        )
                    }
                },
                modifier = Modifier.align(moveAnchor)
            )

            // Aim Stick (exact 1:1 metrics matching Gameplay)
            val aimBaseX = sideSign * CombatControlLayoutMetrics.AIM_BASE_X_DP
            val aimBaseY = CombatControlLayoutMetrics.AIM_BASE_Y_DP
            DraggableControlPreview(
                label = "攻击摇杆",
                accent = CrimsonMoon,
                size = aimStickSize,
                offsetX = aimBaseX + settings.aimStickOffsetX,
                offsetY = aimBaseY + settings.aimStickOffsetY,
                icon = null,
                tag = "drag_aim_stick",
                onDragDelta = { dx, dy ->
                    onUpdateSettings {
                        it.copy(
                            aimStickOffsetX = clampXFor(aimStickSize, aimBaseX, it.aimStickOffsetX + dx, combatRight),
                            aimStickOffsetY = clampYFor(aimStickSize, aimBaseY, it.aimStickOffsetY + dy)
                        )
                    }
                },
                modifier = Modifier.align(combatAnchor)
            )

            // Skill 1 Button
            val skillBaseX = sideSign * (CombatControlLayoutMetrics.SKILL_BASE_X_DP * scale)
            val skillBaseY = CombatControlLayoutMetrics.SKILL_BASE_Y_DP
            DraggableControlPreview(
                label = "技能一",
                accent = CyberCyan,
                size = skillSize,
                offsetX = skillBaseX + settings.skillBtnOffsetX,
                offsetY = skillBaseY + settings.skillBtnOffsetY,
                icon = Icons.Default.AutoAwesome,
                tag = "drag_skill_btn",
                onDragDelta = { dx, dy ->
                    onUpdateSettings {
                        it.copy(
                            skillBtnOffsetX = clampXFor(skillSize, skillBaseX, it.skillBtnOffsetX + dx, combatRight),
                            skillBtnOffsetY = clampYFor(skillSize, skillBaseY, it.skillBtnOffsetY + dy)
                        )
                    }
                },
                modifier = Modifier.align(combatAnchor)
            )

            // Skill 2 (Ultimate) Button
            val ultBaseX = sideSign * (CombatControlLayoutMetrics.ULT_BASE_X_DP * scale)
            val ultBaseY = CombatControlLayoutMetrics.ULT_BASE_Y_DP * scale
            DraggableControlPreview(
                label = "奥义",
                accent = AmberGold,
                size = ultSize,
                offsetX = ultBaseX + settings.skill2BtnOffsetX,
                offsetY = ultBaseY + settings.skill2BtnOffsetY,
                icon = Icons.Default.Whatshot,
                tag = "drag_skill2_btn",
                onDragDelta = { dx, dy ->
                    onUpdateSettings {
                        it.copy(
                            skill2BtnOffsetX = clampXFor(ultSize, ultBaseX, it.skill2BtnOffsetX + dx, combatRight),
                            skill2BtnOffsetY = clampYFor(ultSize, ultBaseY, it.skill2BtnOffsetY + dy)
                        )
                    }
                },
                modifier = Modifier.align(combatAnchor)
            )

            // Dash Button
            val dashBaseX = sideSign * (CombatControlLayoutMetrics.DASH_BASE_X_DP * scale)
            val dashBaseY = CombatControlLayoutMetrics.DASH_BASE_Y_DP
            DraggableControlPreview(
                label = "闪避",
                accent = EmeraldVital,
                size = dashSize,
                offsetX = dashBaseX + settings.dashBtnOffsetX,
                offsetY = dashBaseY + settings.dashBtnOffsetY,
                icon = Icons.Default.Bolt,
                tag = "drag_dash_btn",
                onDragDelta = { dx, dy ->
                    onUpdateSettings {
                        it.copy(
                            dashBtnOffsetX = clampXFor(dashSize, dashBaseX, it.dashBtnOffsetX + dx, combatRight),
                            dashBtnOffsetY = clampYFor(dashSize, dashBaseY, it.dashBtnOffsetY + dy)
                        )
                    }
                },
                modifier = Modifier.align(combatAnchor)
            )

            // Bag Button (muted slate-steel utility priority)
            val bagBaseX = sideSign * (CombatControlLayoutMetrics.BAG_BASE_X_DP * scale)
            val bagBaseY = CombatControlLayoutMetrics.BAG_BASE_Y_DP * scale
            DraggableControlPreview(
                label = "背包",
                accent = Color(0xFF7D88A8),
                size = bagSize,
                offsetX = bagBaseX + settings.bagBtnOffsetX,
                offsetY = bagBaseY + settings.bagBtnOffsetY,
                icon = Icons.Default.Inventory2,
                tag = "drag_bag_btn",
                onDragDelta = { dx, dy ->
                    onUpdateSettings {
                        it.copy(
                            bagBtnOffsetX = clampXFor(bagSize, bagBaseX, it.bagBtnOffsetX + dx, combatRight),
                            bagBtnOffsetY = clampYFor(bagSize, bagBaseY, it.bagBtnOffsetY + dy)
                        )
                    }
                },
                modifier = Modifier.align(combatAnchor)
            )
        }
    }
}

@Composable
private fun DraggableControlPreview(
    label: String,
    accent: Color,
    size: Dp,
    offsetX: Float,
    offsetY: Float,
    icon: ImageVector?,
    tag: String,
    onDragDelta: (dxDp: Float, dyDp: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val latestOnDragDelta by rememberUpdatedState(onDragDelta)
    Surface(
        shape = CircleShape,
        color = SpireSurface.copy(alpha = 0.85f),
        border = BorderStroke(2.dp, accent),
        modifier = modifier
            .offset {
                IntOffset(
                    x = with(density) { offsetX.dp.roundToPx() },
                    y = with(density) { offsetY.dp.roundToPx() }
                )
            }
            .size(size)
            .testTag(tag)
            .pointerInput(tag) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val dxDp = with(density) { dragAmount.x.toDp().value }
                    val dyDp = with(density) { dragAmount.y.toDp().value }
                    latestOnDragDelta(dxDp, dyDp)
                }
            }
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(20.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "拖动",
                style = MaterialTheme.typography.labelSmall,
                color = accent.copy(alpha = 0.8f)
            )
        }
    }
}
