package com.example.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.catalog.WeaponInstance
import com.example.game.engine.GroundSkillBookDrop
import com.example.game.engine.GroundWeaponDrop
import com.example.game.engine.InteractiveProp
import com.example.game.engine.RoomRouteKind
import com.example.game.render.PixelSpriteAtlas
import com.example.ui.PixelRpgFrame
import com.example.ui.RpgGameButton
import com.example.ui.RpgTier
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.EmeraldVital
import com.example.ui.theme.SpireVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

/**
 * Enlarged contextual pickup / interaction inspection card anchored at bottom-center
 * above the floating joystick layer so players can inspect full weapon attack styles,
 * numeric stats, and affixes at a glance before tapping to pick up.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NearbyPickupInspectionOverlay(
    nearbySkillBookDrop: GroundSkillBookDrop?,
    nearbyWeaponDrop: GroundWeaponDrop?,
    nearbyPrompt: String?,
    bagFull: Boolean,
    onInteractClick: () -> Unit,
    modifier: Modifier = Modifier,
    activeWeapon: WeaponInstance? = null,
    nearbyPortal: InteractiveProp? = null,
    nextFloor: Int = 2
) {
    when {
        nearbySkillBookDrop != null -> {
            val skill = nearbySkillBookDrop.skill
            PixelRpgFrame(
                tier = RpgTier.SECTION,
                borderColor = skill.accentColor,
                accentStripeColor = skill.rarity.color,
                backgroundColor = Color(0xF2120E22),
                modifier = modifier.widthIn(min = 290.dp, max = 400.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(skill.accentColor.copy(alpha = 0.20f)),
                        contentAlignment = Alignment.Center
                    ) {
                        val bookBmp = remember(skill.rarity) { PixelSpriteAtlas.skillBookSprite(skill.rarity) }
                        Image(
                            bitmap = bookBmp,
                            contentDescription = skill.name,
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = skill.rarity.color.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = skill.rarity.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = skill.rarity.color,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                            Text(
                                text = skill.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "冷却 ${String.format(Locale.US, "%.1f", skill.cooldown)}秒",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = skill.desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    RpgGameButton(
                        onClick = onInteractClick,
                        containerColor = skill.accentColor,
                        contentColor = SpireVoid,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .widthIn(min = 72.dp)
                            .testTag("interact_button")
                    ) {
                        Text("研习", fontWeight = FontWeight.Black)
                    }
                }
            }
        }

        nearbyWeaponDrop != null -> {
            WeaponPickupCard(
                weapon = nearbyWeaponDrop.weapon,
                activeWeapon = activeWeapon,
                bagFull = bagFull,
                onPickUp = onInteractClick,
                modifier = modifier
            )
        }

        nearbyPortal != null -> {
            PortalInspectionCard(
                portal = nearbyPortal,
                nextFloor = nextFloor,
                onEnter = onInteractClick,
                modifier = modifier
            )
        }

        nearbyPrompt != null -> {
            RpgGameButton(
                onClick = onInteractClick,
                containerColor = Color(0xFF282040),
                contentColor = AmberGold,
                borderColor = AmberGold,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                modifier = modifier.testTag("interact_button")
            ) {
                Icon(
                    imageVector = Icons.Default.TouchApp,
                    contentDescription = nearbyPrompt,
                    tint = AmberGold,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = nearbyPrompt,
                    style = MaterialTheme.typography.titleSmall,
                    color = AmberGold,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeaponPickupCard(
    weapon: WeaponInstance,
    activeWeapon: WeaponInstance?,
    bagFull: Boolean,
    onPickUp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val wpnBmp = remember(weapon.template.id) { PixelSpriteAtlas.weaponSprite(weapon.template) }
    val rarityColor = weapon.rarity.color
    val fireRate = 1f / weapon.effectiveFireInterval.coerceAtLeast(0.05f)
    val thisDps = (weapon.effectiveDamage * weapon.effectiveProjectileCount * fireRate).toInt()
    val activeDps = activeWeapon?.let {
        (it.effectiveDamage * it.effectiveProjectileCount / it.effectiveFireInterval.coerceAtLeast(0.05f)).toInt()
    }
    val dpsDiff = if (activeDps != null) thisDps - activeDps else null
    val atkDiff = if (activeWeapon != null) (weapon.effectiveDamage * weapon.effectiveProjectileCount) - (activeWeapon.effectiveDamage * activeWeapon.effectiveProjectileCount) else null
    val dmgText = if (weapon.effectiveProjectileCount > 1) {
        "${weapon.effectiveDamage}×${weapon.effectiveProjectileCount}"
    } else {
        "${weapon.effectiveDamage}"
    }
    val energyText = if (weapon.effectiveEnergyCost <= 0) "免费" else "${weapon.effectiveEnergyCost}"

    PixelRpgFrame(
        tier = RpgTier.SECTION,
        borderColor = rarityColor,
        accentStripeColor = rarityColor,
        backgroundColor = Color(0xF4120E20),
        modifier = modifier.widthIn(min = 250.dp, max = 310.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top Row: Weapon Sprite + Name / Attack Style + Prominent Pick Up Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(rarityColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = wpnBmp,
                        contentDescription = weapon.displayName,
                        filterQuality = FilterQuality.None,
                        modifier = Modifier.size(44.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = rarityColor.copy(alpha = 0.24f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = weapon.rarityDisplayLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = rarityColor,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                        Text(
                            text = weapon.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = CyberCyan.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = weapon.template.trajectory.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = CyberCyan,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                        Text(
                            text = weapon.template.type.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberGold,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        text = weapon.template.trajectory.shortHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                RpgGameButton(
                    onClick = onPickUp,
                    containerColor = AmberGold,
                    contentColor = SpireVoid,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .widthIn(min = 74.dp)
                        .testTag("interact_button")
                ) {
                    Text(
                        text = if (bagFull) "替换" else "拾取",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            // Stats Strip: Attack / Speed / Energy / Range
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WeaponStatCell(label = "攻击", value = dmgText, accent = Color(0xFFFF7A90), modifier = Modifier.weight(1f))
                WeaponStatCell(
                    label = "攻击速度",
                    value = "${String.format(Locale.US, "%.1f", fireRate)}/秒",
                    accent = EmeraldVital,
                    modifier = Modifier.weight(1f)
                )
                WeaponStatCell(label = "蓝量消耗", value = energyText, accent = CyberCyan, modifier = Modifier.weight(1f))
                WeaponStatCell(label = "射程", value = "${weapon.template.range.toInt()}", accent = AmberGold, modifier = Modifier.weight(1f))
            }

            if (dpsDiff != null && atkDiff != null) {
                val dpsColor = if (dpsDiff > 0) EmeraldVital else if (dpsDiff < 0) Color(0xFFFF4D6D) else TextSecondary
                val atkColor = if (atkDiff > 0) EmeraldVital else if (atkDiff < 0) Color(0xFFFF4D6D) else TextSecondary
                val dpsStr = if (dpsDiff > 0) "↑+$dpsDiff" else if (dpsDiff < 0) "↓$dpsDiff" else "持平"
                val atkStr = if (atkDiff > 0) "↑+$atkDiff" else if (atkDiff < 0) "↓$atkDiff" else "持平"
                Surface(
                    color = Color(0xFF141028),
                    border = BorderStroke(1.dp, Color(0xFF3E3664)),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("对比当前手持", style = MaterialTheme.typography.labelSmall, fontSize = 9.5.sp, color = TextSecondary)
                        Text("每秒伤害 $dpsStr", style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = dpsColor, fontWeight = FontWeight.Black)
                        Text("单轮攻击 $atkStr", style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = atkColor, fontWeight = FontWeight.Black)
                    }
                }
            }

            // Affix Tags with Effects
            if (weapon.affixes.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    weapon.affixes.forEach { affix ->
                        Surface(
                            color = affix.color.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, affix.color.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = affix.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = affix.color,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.sp
                                )
                                Text(
                                    text = affix.shortDesc,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextPrimary.copy(alpha = 0.88f),
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PortalInspectionCard(
    portal: InteractiveProp,
    nextFloor: Int,
    onEnter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val route = portal.routeKind ?: RoomRouteKind.STANDARD
    val isVictory = portal.id == "portal_victory"
    val isBoss = portal.isBossPortal || route.isBossLair
    val isUnknown = route.isUnknown
    val accent = when {
        isVictory -> CyberCyan
        isBoss -> AmberGold
        else -> Color(route.accentHex)
    }
    val sprite = remember(portal.id, isBoss, isUnknown) {
        when {
            isBoss -> PixelSpriteAtlas.bossPortalSprite(0)
            isUnknown -> PixelSpriteAtlas.unknownPortalSprite(0)
            else -> PixelSpriteAtlas.portalSprite(0)
        }
    }
    val badgeText = when {
        isVictory -> "凯旋通关"
        isBoss -> "♛ 终极首领"
        isUnknown -> "??? 未知裂隙"
        else -> route.shortTag
    }
    val floorTag = if (isVictory) "胜利结算" else "前往第 $nextFloor 层"
    val ctaText = when {
        isVictory -> "凯旋通关"
        isBoss -> "挑战首领"
        isUnknown -> "踏入未知"
        else -> "进入"
    }
    val descText = portal.detailDesc.ifBlank { route.desc }

    PixelRpgFrame(
        tier = RpgTier.SECTION,
        borderColor = accent,
        accentStripeColor = if (isBoss && !isVictory) Color(0xFFFF2E63) else accent,
        backgroundColor = Color(0xF5120D22),
        modifier = modifier.widthIn(min = 320.dp, max = 460.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (isBoss) 62.dp else 54.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = sprite,
                    contentDescription = portal.label,
                    filterQuality = FilterQuality.None,
                    modifier = Modifier.size(if (isBoss) 56.dp else 48.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = accent.copy(alpha = 0.22f),
                        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.78f)),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    Surface(
                        color = Color(0xFF1E1833),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = floorTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = CyberCyan,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
                Text(
                    text = portal.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isBoss) AmberGold else TextPrimary,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = descText,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            RpgGameButton(
                onClick = onEnter,
                containerColor = accent,
                contentColor = SpireVoid,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier
                    .height(48.dp)
                    .widthIn(min = 78.dp)
                    .testTag("interact_button")
            ) {
                Text(ctaText, fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
private fun WeaponStatCell(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xFF1D1730),
        shape = RoundedCornerShape(7.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                fontSize = 10.sp
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = accent,
                fontWeight = FontWeight.Black,
                maxLines = 1
            )
        }
    }
}
