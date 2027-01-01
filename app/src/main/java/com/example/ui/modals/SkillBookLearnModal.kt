package com.example.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.game.catalog.HeroCatalog
import com.example.game.catalog.InRunShopOffer
import com.example.game.catalog.SkillCatalog
import com.example.game.catalog.SkillSlotType
import com.example.game.catalog.SkillSpec
import com.example.ui.PixelRpgFrame
import com.example.ui.RpgGameButton
import com.example.ui.RpgTier
import com.example.ui.consumeAllPointerEvents
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.EmeraldVital
import com.example.ui.theme.SpireBorder
import com.example.ui.theme.SpireSurfaceElevated
import com.example.ui.theme.SpireVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Modal shown when discovering or purchasing a rare Skill Book.
 * Books unlock permanently for the out-of-run Skill Library and equip strictly by slot type
 * (ACTIVE -> Slot 1, ULTIMATE -> Slot 2) when compatible with the current hero.
 */
@Composable
fun SkillBookLearnModal(
    newSkill: SkillSpec,
    currentSkill1: SkillSpec,
    currentSkill2: SkillSpec,
    currentHeroId: String = "",
    newlyUnlocked: Boolean = true,
    onReplaceSlot1: () -> Unit,
    onReplaceSlot2: () -> Unit,
    onDiscard: () -> Unit
) {
    val compatible = currentHeroId.isBlank() || SkillCatalog.canHeroEquip(newSkill, currentHeroId)
    val isUltimate = newSkill.slotType == SkillSlotType.ULTIMATE
    val ownerHeroName = newSkill.heroId?.let { HeroCatalog.heroById(it).name }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD9080614))
            .consumeAllPointerEvents()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp)
            .testTag("skill_book_learn_modal"),
        contentAlignment = Alignment.Center
    ) {
        PixelRpgFrame(
            tier = RpgTier.SECTION,
            borderColor = newSkill.rarity.color,
            accentStripeColor = newSkill.rarity.color,
            modifier = Modifier.widthIn(max = 660.dp).fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = "稀有技能书", tint = newSkill.rarity.color, modifier = Modifier.size(24.dp))
                        Column {
                            Text(
                                text = if (newlyUnlocked) "★ 已永久解锁稀世技能书！" else "已拥有此秘籍 · 已返还魂晶",
                                style = MaterialTheme.typography.titleMedium,
                                color = newSkill.rarity.color,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = when {
                                    !compatible && ownerHeroName != null -> "此为【${ownerHeroName}专属】，可在营地「技能」中为该角色装配"
                                    isUltimate -> "定位为【奥义】，仅可装配至奥义槽位（或收入技能库）"
                                    else -> "定位为【主动技能】，仅可装配至技能槽 1（或收入技能库）"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                    Surface(
                        color = newSkill.rarity.color.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, newSkill.rarity.color),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "${newSkill.rarity.label}·${newSkill.slotType.label}",
                            style = MaterialTheme.typography.labelMedium,
                            color = newSkill.rarity.color,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                // New Skill Highlight Card
                Surface(
                    color = newSkill.accentColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.5.dp, newSkill.accentColor),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (ownerHeroName != null) "[$ownerHeroName] ${newSkill.name}" else "[通用] ${newSkill.name}",
                                style = MaterialTheme.typography.titleMedium,
                                color = newSkill.accentColor,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "冷却 ${String.format(java.util.Locale.US, "%.1f", newSkill.cooldown)}s",
                                style = MaterialTheme.typography.labelMedium,
                                color = AmberGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = newSkill.desc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                    }
                }

                // Current 2 Skill Slots Comparison
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CurrentSkillSlotCard(
                        slotTitle = "当前技能槽 1（主动）",
                        skill = currentSkill1,
                        accent = if (compatible && !isUltimate) CyberCyan else SpireBorder,
                        modifier = Modifier.weight(1f)
                    )
                    CurrentSkillSlotCard(
                        slotTitle = "当前奥义槽 2（终极）",
                        skill = currentSkill2,
                        accent = if (compatible && isUltimate) AmberGold else SpireBorder,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Slot-typed action buttons (>= 48.dp touch targets)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (compatible && !isUltimate) {
                        RpgGameButton(
                            onClick = onReplaceSlot1,
                            containerColor = CyberCyan,
                            contentColor = SpireVoid,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("learn_replace_skill1_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = "装备至技能槽1", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("立即装备到 技能槽1", fontWeight = FontWeight.Bold)
                        }
                    }
                    if (compatible && isUltimate) {
                        RpgGameButton(
                            onClick = onReplaceSlot2,
                            containerColor = AmberGold,
                            contentColor = SpireVoid,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("learn_replace_skill2_button")
                        ) {
                            Icon(Icons.Default.Whatshot, contentDescription = "装备至奥义槽2", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("立即装备到 奥义槽2", fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedButton(
                        onClick = onDiscard,
                        border = BorderStroke(1.dp, SpireBorder),
                        modifier = Modifier.height(48.dp).testTag("discard_skill_book_button")
                    ) {
                        Text(if (compatible) "仅收入技能库 (+30G)" else "收入技能库", color = TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun CurrentSkillSlotCard(
    slotTitle: String,
    skill: SkillSpec,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SpireSurfaceElevated,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(slotTitle, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
            Text(
                text = "${skill.name} (${String.format(java.util.Locale.US, "%.1f", skill.cooldown)}s)",
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = skill.desc,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Rebalanced in-run Gold Shop pane with capped refreshes (max 3 per floor) and F3+ ultra-rare Skill Books.
 */
@Composable
fun InRunMerchantShopPane(
    gold: Int,
    refreshCost: Int,
    refreshesRemaining: Int = 3,
    maxRefreshes: Int = 3,
    offers: List<InRunShopOffer>,
    onBuyOffer: (String) -> Unit,
    onRefreshShop: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "地牢行商",
                    style = MaterialTheme.typography.titleSmall,
                    color = AmberGold,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "金币 $gold G · 秘籍 0.75%(F3+) · 剩余刷新 $refreshesRemaining/$maxRefreshes 次",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            val canRefresh = refreshesRemaining > 0 && gold >= refreshCost
            OutlinedButton(
                onClick = onRefreshShop,
                enabled = canRefresh,
                border = BorderStroke(1.dp, if (canRefresh) CyberCyan else SpireBorder),
                modifier = Modifier.height(48.dp).testTag("refresh_inrun_shop_button")
            ) {
                Icon(
                    Icons.Default.Refresh,
                    contentDescription = "刷新商铺",
                    tint = if (canRefresh) CyberCyan else TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (refreshesRemaining <= 0) "已达上限" else "刷新 (${refreshCost}G)",
                    color = if (canRefresh) CyberCyan else TextSecondary,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        offers.forEach { offer ->
            val canAfford = !offer.sold && gold >= offer.goldPrice
            Surface(
                color = if (offer.skillBook != null) offer.accentColor.copy(alpha = 0.14f) else SpireSurfaceElevated,
                border = BorderStroke(1.2.dp, if (offer.sold) SpireBorder else offer.accentColor),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = offer.title,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (offer.sold) TextSecondary else offer.accentColor,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = offer.desc,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    RpgGameButton(
                        onClick = { onBuyOffer(offer.id) },
                        enabled = canAfford,
                        containerColor = EmeraldVital,
                        contentColor = SpireVoid,
                        modifier = Modifier.height(48.dp).testTag("buy_inrun_offer_${offer.id}")
                    ) {
                        Text(
                            text = if (offer.sold) "已购" else "${offer.goldPrice}G",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
