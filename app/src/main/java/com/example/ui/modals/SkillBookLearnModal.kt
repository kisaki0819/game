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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.MenuBook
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
import com.example.game.catalog.InRunShopOffer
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
 * Modal shown when the player picks up a dropped Skill Book or buys one from the in-run merchant.
 * Lets the player learn the rare skill and choose whether to replace Skill 1 or Ultimate (Skill 2).
 */
@Composable
fun SkillBookLearnModal(
    newSkill: SkillSpec,
    currentSkill1: SkillSpec,
    currentSkill2: SkillSpec,
    onReplaceSlot1: () -> Unit,
    onReplaceSlot2: () -> Unit,
    onDiscard: () -> Unit
) {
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
                        Icon(Icons.Default.MenuBook, contentDescription = "稀有技能书", tint = newSkill.rarity.color, modifier = Modifier.size(24.dp))
                        Column {
                            Text(
                                text = "发现稀世技能书！",
                                style = MaterialTheme.typography.titleMedium,
                                color = newSkill.rarity.color,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "选择学习并替换当前任意技能槽位",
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
                            text = newSkill.rarity.label,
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
                                text = newSkill.name,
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
                        slotTitle = "当前技能一",
                        skill = currentSkill1,
                        accent = CyberCyan,
                        modifier = Modifier.weight(1f)
                    )
                    CurrentSkillSlotCard(
                        slotTitle = "当前奥义(技能二)",
                        skill = currentSkill2,
                        accent = AmberGold,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Action buttons (>= 48.dp touch targets)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RpgGameButton(
                        onClick = onReplaceSlot1,
                        containerColor = CyberCyan,
                        contentColor = SpireVoid,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("learn_replace_skill1_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = "替换技能一", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("替换 技能一", fontWeight = FontWeight.Bold)
                    }
                    RpgGameButton(
                        onClick = onReplaceSlot2,
                        containerColor = AmberGold,
                        contentColor = SpireVoid,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("learn_replace_skill2_button")
                    ) {
                        Icon(Icons.Default.Whatshot, contentDescription = "替换奥义", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("替换 奥义", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onDiscard,
                        border = BorderStroke(1.dp, SpireBorder),
                        modifier = Modifier.height(48.dp).testTag("discard_skill_book_button")
                    ) {
                        Text("放弃", color = TextSecondary)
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
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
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
 * In-run Gold Shop section where players can spend Gold to buy supplies or refresh for an ultra-rare Skill Book.
 */
@Composable
fun InRunMerchantShopPane(
    gold: Int,
    refreshCost: Int,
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
                    text = "金币 $gold G   秘籍刷新率 9%",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            val canRefresh = gold >= refreshCost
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
                    "刷新 (${refreshCost}G)",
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
