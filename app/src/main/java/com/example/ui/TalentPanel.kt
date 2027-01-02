package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Workspaces
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PlayerControlSettings
import com.example.data.TalentProgressState
import com.example.data.UserProfile
import com.example.game.catalog.SkillCatalog
import com.example.game.catalog.TalentCatalog
import com.example.game.catalog.TalentTreeBranch
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ArcaneViolet
import com.example.ui.theme.CrimsonMoon
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.EmeraldVital
import com.example.ui.theme.SpireBorder
import com.example.ui.theme.SpireSurfaceElevated
import com.example.ui.theme.SpireVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

/**
 * Full-featured Talent Hub featuring:
 * - Sub-tab 0「基础与无限天赋」: Backpack expansion + 5 cloud talents + 4 expanded capped talents + 6 uncapped infinite micro-growth talents
 * - Sub-tab 1「星塔天赋树」: 3-branch × 6-node prerequisite graph with Canvas lines & 6 exclusive skill unlocks
 */
@Composable
fun TalentPanel(
    profile: UserProfile,
    controlSettings: PlayerControlSettings,
    talentProgress: TalentProgressState,
    viewModel: MainViewModel
) {
    var activeSubTab by remember { mutableIntStateOf(0) }
    var selectedBranch by remember { mutableStateOf(TalentTreeBranch.DESTRUCTION) }
    var selectedNodeId by remember { mutableStateOf("tree_des_root") }

    val talTotals = remember(talentProgress) { TalentCatalog.aggregateTalentBonuses(talentProgress) }
    val unlockedTreeSkillCount = remember(talentProgress) { TalentCatalog.unlockedTreeSkillIds(talentProgress).size }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header sub-tab switcher + compact live talent bonus summary
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RpgGameButton(
                    onClick = { activeSubTab = 0 },
                    containerColor = if (activeSubTab == 0) AmberGold else SpireSurfaceElevated,
                    contentColor = if (activeSubTab == 0) SpireVoid else TextPrimary,
                    modifier = Modifier.height(36.dp).testTag("talent_tab_base")
                ) {
                    Icon(Icons.Default.AllInclusive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("基础与无限天赋", fontWeight = FontWeight.Black, fontSize = 12.sp)
                }
                RpgGameButton(
                    onClick = { activeSubTab = 1 },
                    containerColor = if (activeSubTab == 1) ArcaneViolet else SpireSurfaceElevated,
                    contentColor = if (activeSubTab == 1) SpireVoid else TextPrimary,
                    modifier = Modifier.height(36.dp).testTag("talent_tab_tree")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("星塔天赋树 ($unlockedTreeSkillCount/6 技能)", fontWeight = FontWeight.Black, fontSize = 12.sp)
                }
            }
            Surface(
                color = Color(0xCC16112C),
                border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = "扩展加成 · 攻击力+${talTotals.atkPct.roundToInt()}%  血量+${talTotals.bonusHp}  护盾+${talTotals.bonusShield}  暴击率+${(talTotals.critRate * 100).roundToInt()}%  蓝量+${talTotals.bonusEnergy}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyberCyan,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }

        if (activeSubTab == 0) {
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // LEFT (52%): Backpack expansion + 5 Cloud Talents + 4 Extended Capped Talents
                PixelRpgFrame(
                    tier = RpgTier.SECTION,
                    borderColor = AmberGold.copy(alpha = 0.65f),
                    backgroundColor = Color(0xE8120F24),
                    cutSize = 5.dp,
                    showRivets = false,
                    modifier = Modifier.weight(0.52f).fillMaxHeight()
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        item {
                            val bagMax = controlSettings.bagLevel >= PlayerControlSettings.MAX_BAG_LEVEL
                            val bagCost = viewModel.backpackUpgradeCost(controlSettings.bagLevel)
                            TalentRowCard(
                                title = "次元行囊",
                                badge = "${controlSettings.maxBagSlots}/11 (+2局内)",
                                desc = "永久扩充 +1 格（最高 1+10 格，局内奇遇另可临时 +2 格）",
                                accent = EmeraldVital,
                                isMax = bagMax,
                                cost = bagCost,
                                canAfford = profile.soulShards >= bagCost,
                                onClick = { viewModel.upgradeBackpack() }
                            )
                        }
                        items(TalentKind.entries) { kind ->
                            val lv = when (kind) {
                                TalentKind.ATK -> profile.atkLevel
                                TalentKind.HP -> profile.hpLevel
                                TalentKind.CRIT -> profile.critLevel
                                TalentKind.ENERGY -> profile.energyLevel
                                TalentKind.GREED -> profile.greedLevel
                            }
                            val cost = viewModel.talentCost(lv)
                            val accent = when (kind) {
                                TalentKind.ATK -> CrimsonMoon
                                TalentKind.HP -> EmeraldVital
                                TalentKind.CRIT -> CyberCyan
                                TalentKind.ENERGY -> ArcaneViolet
                                TalentKind.GREED -> AmberGold
                            }
                            TalentRowCard(
                                title = kind.title,
                                badge = "Lv.$lv/${kind.maxLevel}",
                                desc = kind.desc,
                                accent = accent,
                                isMax = lv >= kind.maxLevel,
                                cost = cost,
                                canAfford = profile.soulShards >= cost,
                                onClick = { viewModel.upgradeTalent(kind) }
                            )
                        }
                        items(TalentCatalog.standardTalents, key = { it.id }) { spec ->
                            val lv = talentProgress.standardLevels[spec.id] ?: 0
                            val cost = TalentCatalog.standardTalentCost(lv)
                            TalentRowCard(
                                title = spec.title,
                                badge = "Lv.$lv/${spec.maxLevel}",
                                desc = spec.desc,
                                accent = spec.accentColor,
                                isMax = lv >= spec.maxLevel,
                                cost = cost,
                                canAfford = profile.soulShards >= cost,
                                onClick = { viewModel.upgradeStandardTalent(spec.id) }
                            )
                        }
                    }
                }

                // RIGHT (48%): 6 Uncapped Infinite Micro-Growth Base-Stat Talents
                PixelRpgFrame(
                    tier = RpgTier.SECTION,
                    borderColor = CyberCyan.copy(alpha = 0.72f),
                    backgroundColor = Color(0xE8101226),
                    cutSize = 5.dp,
                    showRivets = true,
                    modifier = Modifier.weight(0.48f).fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "∞ 无限微成长基础天赋",
                                style = MaterialTheme.typography.titleSmall,
                                color = CyberCyan,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "无等级上限 · 稳定积累",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            items(TalentCatalog.infiniteTalents, key = { it.id }) { spec ->
                                val lv = talentProgress.infiniteLevels[spec.id] ?: 0
                                val cost1 = TalentCatalog.infiniteTalentCost(lv)
                                val cost5 = (0 until 5).sumOf { TalentCatalog.infiniteTalentCost(lv + it) }
                                PixelRpgFrame(
                                    tier = RpgTier.SLOT,
                                    borderColor = spec.accentColor.copy(alpha = 0.72f),
                                    accentStripeColor = spec.accentColor,
                                    backgroundColor = SpireSurfaceElevated,
                                    cutSize = 4.dp,
                                    showRivets = false,
                                    modifier = Modifier.fillMaxWidth().testTag("inf_talent_${spec.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Text(spec.title, style = MaterialTheme.typography.labelLarge, color = spec.accentColor, fontWeight = FontWeight.Black)
                                                Surface(
                                                    color = spec.accentColor.copy(alpha = 0.18f),
                                                    shape = RoundedCornerShape(4.dp)
                                                ) {
                                                    Text(
                                                        text = "Lv.$lv / ∞",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontSize = 9.sp,
                                                        color = spec.accentColor,
                                                        fontWeight = FontWeight.Black,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                            Text(spec.desc, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 2)
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.End) {
                                            RpgGameButton(
                                                onClick = { viewModel.upgradeInfiniteTalent(spec.id, 1) },
                                                enabled = profile.soulShards >= cost1,
                                                containerColor = spec.accentColor,
                                                contentColor = SpireVoid,
                                                modifier = Modifier.height(28.dp)
                                            ) {
                                                Text("+1 · $cost1", fontSize = 10.sp, fontWeight = FontWeight.Black)
                                            }
                                            RpgGameButton(
                                                onClick = { viewModel.upgradeInfiniteTalent(spec.id, 5) },
                                                enabled = profile.soulShards >= cost5,
                                                containerColor = Color(0xFF231D3A),
                                                contentColor = spec.accentColor,
                                                borderColor = spec.accentColor.copy(alpha = 0.8f),
                                                modifier = Modifier.height(26.dp)
                                            ) {
                                                Text("+5 · $cost5", fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // ==================== TAB 1: BRANCHING TALENT TREE ====================
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TalentTreeBranch.entries.forEach { branch ->
                    val active = branch == selectedBranch
                    val branchNodes = TalentCatalog.nodesForBranch(branch)
                    val branchPts = branchNodes.sumOf { talentProgress.treeNodeLevels[it.id] ?: 0 }
                    val branchMax = branchNodes.sumOf { it.maxLevel }
                    Surface(
                        color = if (active) branch.accentColor.copy(alpha = 0.24f) else Color(0xCC151128),
                        border = BorderStroke(if (active) 1.6.dp else 1.dp, if (active) branch.accentColor else SpireBorder),
                        shape = RoundedCornerShape(7.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                selectedBranch = branch
                                selectedNodeId = branchNodes.first().id
                            }
                            .testTag("tree_branch_${branch.name}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "${branch.label} ($branchPts/$branchMax)",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) branch.accentColor else TextPrimary,
                                fontWeight = FontWeight.Black,
                                maxLines = 1
                            )
                            Text(
                                text = branch.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.sp,
                                color = TextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            val branchNodes = remember(selectedBranch) { TalentCatalog.nodesForBranch(selectedBranch) }
            val activeNode = branchNodes.firstOrNull { it.id == selectedNodeId } ?: branchNodes.first()

            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // LEFT (58%): Glowing Interactive 4-Row × 3-Col Prerequisite Graph
                PixelRpgFrame(
                    tier = RpgTier.CANVAS,
                    borderColor = selectedBranch.accentColor.copy(alpha = 0.78f),
                    backgroundColor = Color(0xF00D0A1B),
                    cutSize = 5.dp,
                    showRivets = true,
                    modifier = Modifier.weight(0.58f).fillMaxHeight()
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    listOf(selectedBranch.accentColor.copy(alpha = 0.14f), Color.Transparent)
                                )
                            )
                            .padding(14.dp)
                    ) {
                        val w = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                        val h = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                        fun centerFor(col: Int, row: Int): Offset {
                            val cx = w * ((col + 0.5f) / 3f)
                            val cy = h * ((row + 0.48f) / 4f)
                            return Offset(cx, cy)
                        }

                        // Glowing prerequisite connection lines
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            for (node in branchNodes) {
                                val to = centerFor(node.col, node.row)
                                for ((reqId, reqLv) in node.prereqNodeIds) {
                                    val reqNode = branchNodes.firstOrNull { it.id == reqId } ?: continue
                                    val from = centerFor(reqNode.col, reqNode.row)
                                    val met = (talentProgress.treeNodeLevels[reqId] ?: 0) >= reqLv
                                    drawLine(
                                        color = if (met) selectedBranch.accentColor.copy(alpha = 0.85f) else Color(0xFF3A3458),
                                        start = from,
                                        end = to,
                                        strokeWidth = if (met) 4.dp.toPx() else 2.2.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                }
                            }
                        }

                        val cardW = 122.dp
                        val cardH = 54.dp
                        branchNodes.forEach { node ->
                            val c = centerFor(node.col, node.row)
                            val lv = talentProgress.treeNodeLevels[node.id] ?: 0
                            val unlocked = TalentCatalog.isTreeNodeUnlocked(node, talentProgress)
                            val isSelected = node.id == activeNode.id
                            val isMax = lv >= node.maxLevel
                            val hasSkill = node.unlocksSkillId != null
                            val border = when {
                                isSelected -> AmberGold
                                isMax -> EmeraldVital
                                lv > 0 -> selectedBranch.accentColor
                                unlocked -> selectedBranch.accentColor.copy(alpha = 0.58f)
                                else -> Color(0xFF3D3759)
                            }
                            Surface(
                                color = when {
                                    isSelected -> selectedBranch.accentColor.copy(alpha = 0.28f)
                                    lv > 0 -> selectedBranch.accentColor.copy(alpha = 0.16f)
                                    else -> Color(0xEB151128)
                                },
                                border = BorderStroke(if (isSelected) 2.dp else 1.2.dp, border),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .offset {
                                        IntOffset(
                                            (c.x - cardW.toPx() * 0.5f).roundToInt(),
                                            (c.y - cardH.toPx() * 0.5f).roundToInt()
                                        )
                                    }
                                    .size(width = cardW, height = cardH)
                                    .clickable { selectedNodeId = node.id }
                                    .testTag("tree_node_${node.id}")
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        if (!unlocked) {
                                            Icon(Icons.Default.Lock, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(11.dp))
                                        } else if (hasSkill) {
                                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = AmberGold, modifier = Modifier.size(11.dp))
                                        }
                                        Text(
                                            text = node.title,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = if (unlocked) TextPrimary else TextSecondary,
                                            fontWeight = FontWeight.Black,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = if (hasSkill) "Lv.$lv/${node.maxLevel} · 解锁技能" else "Lv.$lv/${node.maxLevel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 8.5.sp,
                                        color = if (isMax) EmeraldVital else if (hasSkill) AmberGold else selectedBranch.accentColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // RIGHT (42%): Selected Node Inspector & Upgrade / Unlocked Skill Card
                val nodeLv = talentProgress.treeNodeLevels[activeNode.id] ?: 0
                val nodeUnlocked = TalentCatalog.isTreeNodeUnlocked(activeNode, talentProgress)
                val nodeMax = nodeLv >= activeNode.maxLevel
                val nodeCost = TalentCatalog.treeNodeCost(activeNode, nodeLv)
                val linkedSkill = activeNode.unlocksSkillId?.let { SkillCatalog.byId(it) }

                PixelRpgFrame(
                    tier = RpgTier.SECTION,
                    borderColor = activeNode.branch.accentColor,
                    accentStripeColor = activeNode.branch.accentColor,
                    backgroundColor = Color(0xEE130F26),
                    cutSize = 5.dp,
                    showRivets = true,
                    modifier = Modifier.weight(0.42f).fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(12.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = activeNode.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = activeNode.branch.accentColor,
                                fontWeight = FontWeight.Black
                            )
                            Surface(
                                color = activeNode.branch.accentColor.copy(alpha = 0.20f),
                                border = BorderStroke(1.dp, activeNode.branch.accentColor),
                                shape = RoundedCornerShape(5.dp)
                            ) {
                                Text(
                                    text = "Lv.$nodeLv / ${activeNode.maxLevel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = activeNode.branch.accentColor,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(activeNode.desc, style = MaterialTheme.typography.bodySmall, color = TextPrimary)

                        if (activeNode.prereqNodeIds.isNotEmpty()) {
                            Surface(
                                color = SpireVoid,
                                border = BorderStroke(1.dp, if (nodeUnlocked) EmeraldVital.copy(alpha = 0.6f) else CrimsonMoon.copy(alpha = 0.6f)),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = if (nodeUnlocked) "✓ 前置条件已满足" else "前置节点要求：",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (nodeUnlocked) EmeraldVital else CrimsonMoon,
                                        fontWeight = FontWeight.Bold
                                    )
                                    activeNode.prereqNodeIds.forEach { (reqId, reqLv) ->
                                        val reqSpec = TalentCatalog.treeNodeById(reqId)
                                        val curReq = talentProgress.treeNodeLevels[reqId] ?: 0
                                        Text(
                                            text = "· ${reqSpec?.title ?: reqId} 达到 Lv.$reqLv（当前 Lv.$curReq）",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (curReq >= reqLv) EmeraldVital else TextSecondary
                                        )
                                    }
                                }
                            }
                        }

                        if (linkedSkill != null) {
                            Surface(
                                color = linkedSkill.accentColor.copy(alpha = 0.14f),
                                border = BorderStroke(1.2.dp, linkedSkill.accentColor),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Default.Workspaces, contentDescription = null, tint = linkedSkill.accentColor, modifier = Modifier.size(14.dp))
                                        Text(
                                            text = "里程碑技能：[${linkedSkill.rarity.label}] 《${linkedSkill.name}》",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = linkedSkill.accentColor,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                    if (linkedSkill.specSummary.isNotBlank()) {
                                        Text(linkedSkill.specSummary, style = MaterialTheme.typography.labelSmall, color = AmberGold, fontWeight = FontWeight.Bold)
                                    }
                                    Text(linkedSkill.desc, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                                }
                            }
                        }

                        Spacer(Modifier.weight(1f))

                        RpgGameButton(
                            onClick = { viewModel.upgradeTalentTreeNode(activeNode.id) },
                            enabled = nodeUnlocked && !nodeMax && profile.soulShards >= nodeCost,
                            containerColor = activeNode.branch.accentColor,
                            contentColor = SpireVoid,
                            modifier = Modifier.fillMaxWidth().height(44.dp).testTag("upgrade_tree_node_button")
                        ) {
                            Text(
                                text = when {
                                    nodeMax -> "已点亮至最高等级"
                                    !nodeUnlocked -> "前置条件未满足"
                                    profile.soulShards < nodeCost -> "魂晶不足（需 $nodeCost）"
                                    else -> "点亮 / 强化（$nodeCost 魂晶）"
                                },
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TalentRowCard(
    title: String,
    badge: String,
    desc: String,
    accent: Color,
    isMax: Boolean,
    cost: Long,
    canAfford: Boolean,
    onClick: () -> Unit
) {
    PixelRpgFrame(
        tier = RpgTier.SLOT,
        borderColor = accent.copy(alpha = 0.72f),
        accentStripeColor = accent,
        backgroundColor = SpireSurfaceElevated,
        cutSize = 4.dp,
        showRivets = false,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.labelLarge, color = accent, fontWeight = FontWeight.Black)
                    Surface(color = accent.copy(alpha = 0.18f), shape = RoundedCornerShape(4.dp)) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            color = if (isMax) EmeraldVital else accent,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
                Text(desc, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 2)
            }
            RpgGameButton(
                onClick = onClick,
                enabled = !isMax && canAfford,
                containerColor = if (isMax) Color(0xFF1F2A26) else accent,
                contentColor = if (isMax) EmeraldVital else SpireVoid,
                modifier = Modifier.height(34.dp)
            ) {
                Text(
                    text = if (isMax) "满级" else "$cost 魂晶",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}
