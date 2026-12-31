package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
    val stickSize = (132f * scale).dp
    val skillSize = (64f * scale).coerceAtLeast(48f).dp
    val actionSize = (54f * scale).coerceAtLeast(48f).dp

    val moveAnchor = if (settings.leftHandedMode) Alignment.BottomEnd else Alignment.BottomStart
    val combatAnchor = if (settings.leftHandedMode) Alignment.BottomStart else Alignment.BottomEnd

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE80A0816))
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

        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            // Top floating toolbar
            Surface(
                color = SpireSurface.copy(alpha = 0.95f),
                border = BorderStroke(1.5.dp, AmberGold),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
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

                    // Left-handed mirror switch
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("左手模式", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                        Switch(
                            checked = settings.leftHandedMode,
                            onCheckedChange = { checked -> onUpdateSettings { it.copy(leftHandedMode = checked) } },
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

                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = SpireVoid),
                        modifier = Modifier.height(48.dp).testTag("keybind_done_button")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = "完成", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("保存完成", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Draggable Move Stick
            DraggableControlPreview(
                label = "移动摇杆",
                accent = CyberCyan,
                size = stickSize,
                offsetX = settings.moveStickOffsetX,
                offsetY = settings.moveStickOffsetY,
                icon = null,
                tag = "drag_move_stick",
                onDragDelta = { dx, dy ->
                    onUpdateSettings {
                        it.copy(
                            moveStickOffsetX = (it.moveStickOffsetX + dx).coerceIn(-260f, 260f),
                            moveStickOffsetY = (it.moveStickOffsetY + dy).coerceIn(-220f, 80f)
                        )
                    }
                },
                modifier = Modifier.align(moveAnchor)
            )

            // Draggable Combat Cluster controls (same base anchor positions as Gameplay!)
            val aimBaseX = 0f
            val aimBaseY = 0f
            val sideSign = if (settings.leftHandedMode) 1f else -1f

            // Aim Stick
            DraggableControlPreview(
                label = "攻击摇杆",
                accent = CrimsonMoon,
                size = stickSize,
                offsetX = aimBaseX + settings.aimStickOffsetX,
                offsetY = aimBaseY + settings.aimStickOffsetY,
                icon = null,
                tag = "drag_aim_stick",
                onDragDelta = { dx, dy ->
                    onUpdateSettings {
                        it.copy(
                            aimStickOffsetX = (it.aimStickOffsetX + dx).coerceIn(-260f, 260f),
                            aimStickOffsetY = (it.aimStickOffsetY + dy).coerceIn(-220f, 80f)
                        )
                    }
                },
                modifier = Modifier.align(combatAnchor)
            )

            // Skill 1 Button
            DraggableControlPreview(
                label = "技能一",
                accent = CyberCyan,
                size = skillSize,
                offsetX = sideSign * (146f * scale) + settings.skillBtnOffsetX,
                offsetY = -4f + settings.skillBtnOffsetY,
                icon = Icons.Default.AutoAwesome,
                tag = "drag_skill_btn",
                onDragDelta = { dx, dy ->
                    onUpdateSettings {
                        it.copy(
                            skillBtnOffsetX = (it.skillBtnOffsetX + dx).coerceIn(-240f, 240f),
                            skillBtnOffsetY = (it.skillBtnOffsetY + dy).coerceIn(-220f, 80f)
                        )
                    }
                },
                modifier = Modifier.align(combatAnchor)
            )

            // Skill 2 (Ultimate) Button
            DraggableControlPreview(
                label = "奥义",
                accent = AmberGold,
                size = skillSize,
                offsetX = sideSign * (76f * scale) + settings.skill2BtnOffsetX,
                offsetY = -(142f * scale) + settings.skill2BtnOffsetY,
                icon = Icons.Default.Whatshot,
                tag = "drag_skill2_btn",
                onDragDelta = { dx, dy ->
                    onUpdateSettings {
                        it.copy(
                            skill2BtnOffsetX = (it.skill2BtnOffsetX + dx).coerceIn(-240f, 240f),
                            skill2BtnOffsetY = (it.skill2BtnOffsetY + dy).coerceIn(-220f, 140f)
                        )
                    }
                },
                modifier = Modifier.align(combatAnchor)
            )

            // Dash Button
            DraggableControlPreview(
                label = "闪避",
                accent = EmeraldVital,
                size = actionSize,
                offsetX = sideSign * (216f * scale) + settings.dashBtnOffsetX,
                offsetY = -6f + settings.dashBtnOffsetY,
                icon = Icons.Default.Bolt,
                tag = "drag_dash_btn",
                onDragDelta = { dx, dy ->
                    onUpdateSettings {
                        it.copy(
                            dashBtnOffsetX = (it.dashBtnOffsetX + dx).coerceIn(-240f, 240f),
                            dashBtnOffsetY = (it.dashBtnOffsetY + dy).coerceIn(-220f, 80f)
                        )
                    }
                },
                modifier = Modifier.align(combatAnchor)
            )

            // Swap Weapon Button
            DraggableControlPreview(
                label = "切武器",
                accent = CyberCyan,
                size = actionSize,
                offsetX = sideSign * (146f * scale) + settings.swapBtnOffsetX,
                offsetY = -(76f * scale) + settings.swapBtnOffsetY,
                icon = Icons.Default.SwapHoriz,
                tag = "drag_swap_btn",
                onDragDelta = { dx, dy ->
                    onUpdateSettings {
                        it.copy(
                            swapBtnOffsetX = (it.swapBtnOffsetX + dx).coerceIn(-240f, 240f),
                            swapBtnOffsetY = (it.swapBtnOffsetY + dy).coerceIn(-220f, 120f)
                        )
                    }
                },
                modifier = Modifier.align(combatAnchor)
            )

            // Bag / Forge Button
            DraggableControlPreview(
                label = "背包",
                accent = AmberGold,
                size = actionSize,
                offsetX = sideSign * (212f * scale) + settings.bagBtnOffsetX,
                offsetY = -(76f * scale) + settings.bagBtnOffsetY,
                icon = Icons.Default.Handyman,
                tag = "drag_bag_btn",
                onDragDelta = { dx, dy ->
                    onUpdateSettings {
                        it.copy(
                            bagBtnOffsetX = (it.bagBtnOffsetX + dx).coerceIn(-240f, 240f),
                            bagBtnOffsetY = (it.bagBtnOffsetY + dy).coerceIn(-220f, 120f)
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
                    onDragDelta(dxDp, dyDp)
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
