package com.example.game.catalog

import androidx.compose.ui.graphics.Color
import com.example.data.TalentProgressState
import kotlin.math.pow
import kotlin.math.roundToLong

data class StandardTalentSpec(
    val id: String,
    val title: String,
    val desc: String,
    val maxLevel: Int,
    val accentColor: Color
)

data class InfiniteTalentSpec(
    val id: String,
    val title: String,
    val desc: String,
    val accentColor: Color
)

enum class TalentTreeBranch(
    val label: String,
    val subtitle: String,
    val accentColor: Color
) {
    DESTRUCTION("绯刃·毁灭之枝", "暴击溢出 · 极速斩杀", Color(0xFFFF4D6D)),
    BASTION("星盾·不朽之枝", "护盾壁垒 · 续航减伤", Color(0xFF2EE59D)),
    ARCANE("虚空·奥术之枝", "技能冷却 · 星炉工匠", Color(0xFFC084FC))
}

data class TalentTreeNodeSpec(
    val id: String,
    val branch: TalentTreeBranch,
    val title: String,
    val desc: String,
    val col: Int, // 0..2
    val row: Int, // 0..3
    val maxLevel: Int,
    val baseCost: Long,
    val prereqNodeIds: List<Pair<String, Int>> = emptyList(),
    val unlocksSkillId: String? = null,
    val isCapstone: Boolean = false
)

data class TalentBonusTotals(
    val atkPct: Float = 0f,
    val bonusHp: Int = 0,
    val bonusShield: Int = 0,
    val bonusEnergy: Int = 0,
    val critRate: Float = 0f,
    val critDamage: Float = 0f,
    val critOverflowConvertBonus: Float = 0f,
    val fireRatePct: Float = 0f,
    val moveSpeedPct: Float = 0f,
    val energyRegenPct: Float = 0f,
    val skillCdr: Float = 0f,
    val skillDamagePct: Float = 0f,
    val damageReduction: Float = 0f,
    val vampOnKill: Int = 0,
    val executeDamage: Float = 0f,
    val dashCdr: Float = 0f,
    val shieldBreakInvuln: Float = 0f,
    val shardBonusPct: Float = 0f,
    val luckBonus: Float = 0f,
    val forgeMasteryStepBonus: Float = 0f
)

/**
 * Pure-Kotlin catalog for:
 * - 4 expanded capped standard talents (complementing the 5 cloud talents)
 * - 6 uncapped infinite micro-growth base-stat talents (+1~2 per level)
 * - 18-node branching Talent Tree (3 branches × 6 nodes, unlocking 6 exclusive skills)
 */
object TalentCatalog {
    val standardTalents: List<StandardTalentSpec> = listOf(
        StandardTalentSpec(
            id = "std_crit_dmg",
            title = "致命锐化",
            desc = "每级暴击伤害 +4%",
            maxLevel = 20,
            accentColor = Color(0xFFFF8C42)
        ),
        StandardTalentSpec(
            id = "std_fire_rate",
            title = "极速扳机",
            desc = "每级攻击速度 +2.5%",
            maxLevel = 20,
            accentColor = Color(0xFF00F0FF)
        ),
        StandardTalentSpec(
            id = "std_shield_cap",
            title = "能量壁垒",
            desc = "每级护盾上限 +12，受击减伤 +0.5%",
            maxLevel = 20,
            accentColor = Color(0xFF38BDF8)
        ),
        StandardTalentSpec(
            id = "std_vamp_mastery",
            title = "战意复苏",
            desc = "每 2 级击杀回复血量 +1，每级锻造熟练度保底加成 +0.8%",
            maxLevel = 20,
            accentColor = Color(0xFF2EE59D)
        )
    )

    val infiniteTalents: List<InfiniteTalentSpec> = listOf(
        InfiniteTalentSpec(
            id = "inf_atk",
            title = "微芒淬刃",
            desc = "每级攻击力 +1.5%（无上限）",
            accentColor = Color(0xFFFF4D6D)
        ),
        InfiniteTalentSpec(
            id = "inf_hp",
            title = "体魄锻打",
            desc = "每级血量上限 +2（无上限）",
            accentColor = Color(0xFF2EE59D)
        ),
        InfiniteTalentSpec(
            id = "inf_shield",
            title = "星盾微调",
            desc = "每级护盾上限 +2（无上限）",
            accentColor = Color(0xFF38BDF8)
        ),
        InfiniteTalentSpec(
            id = "inf_speed",
            title = "疾步轻身",
            desc = "每级移动速度 +0.6%（无上限）",
            accentColor = Color(0xFF67E8F9)
        ),
        InfiniteTalentSpec(
            id = "inf_crit",
            title = "鹰眼校准",
            desc = "每级暴击率 +0.5%（无上限，支持超暴击溢出）",
            accentColor = Color(0xFFFFB830)
        ),
        InfiniteTalentSpec(
            id = "inf_energy",
            title = "星泉扩容",
            desc = "每级蓝量上限 +2，蓝量回复速度 +0.3%（无上限）",
            accentColor = Color(0xFFC084FC)
        )
    )

    val treeNodes: List<TalentTreeNodeSpec> = listOf(
        // --- Branch 1: DESTRUCTION ---
        TalentTreeNodeSpec(
            id = "tree_des_root",
            branch = TalentTreeBranch.DESTRUCTION,
            title = "锋刃启蒙",
            desc = "每级攻击力 +4%，暴击率 +2%",
            col = 1, row = 0, maxLevel = 3, baseCost = 180L
        ),
        TalentTreeNodeSpec(
            id = "tree_des_a1",
            branch = TalentTreeBranch.DESTRUCTION,
            title = "赤红裁断",
            desc = "每级暴击伤害 +10%",
            col = 0, row = 1, maxLevel = 3, baseCost = 320L,
            prereqNodeIds = listOf("tree_des_root" to 1)
        ),
        TalentTreeNodeSpec(
            id = "tree_des_b1",
            branch = TalentTreeBranch.DESTRUCTION,
            title = "狂风连击",
            desc = "每级攻击速度 +5%",
            col = 2, row = 1, maxLevel = 3, baseCost = 320L,
            prereqNodeIds = listOf("tree_des_root" to 1)
        ),
        TalentTreeNodeSpec(
            id = "tree_des_a2",
            branch = TalentTreeBranch.DESTRUCTION,
            title = "超限暴击",
            desc = "每级暴击率 +5%，暴击率溢出转化暴击伤害系数 +0.12",
            col = 0, row = 2, maxLevel = 3, baseCost = 580L,
            prereqNodeIds = listOf("tree_des_a1" to 2)
        ),
        TalentTreeNodeSpec(
            id = "tree_des_b2",
            branch = TalentTreeBranch.DESTRUCTION,
            title = "断头台律",
            desc = "每级低血目标斩杀伤害 +8%；点亮立即解锁主动技能《天谴绝杀斩》",
            col = 2, row = 2, maxLevel = 3, baseCost = 620L,
            prereqNodeIds = listOf("tree_des_b1" to 2),
            unlocksSkillId = "sk_tree_crimson_execution"
        ),
        TalentTreeNodeSpec(
            id = "tree_des_cap",
            branch = TalentTreeBranch.DESTRUCTION,
            title = "极暴主宰",
            desc = "暴击率 +15%，暴击伤害 +30%；点亮立即解锁神话奥义《极暴灭世炮》",
            col = 1, row = 3, maxLevel = 1, baseCost = 1_600L,
            prereqNodeIds = listOf("tree_des_a2" to 2, "tree_des_b2" to 2),
            unlocksSkillId = "sk_tree_supercrit_annihilation",
            isCapstone = true
        ),

        // --- Branch 2: BASTION ---
        TalentTreeNodeSpec(
            id = "tree_bas_root",
            branch = TalentTreeBranch.BASTION,
            title = "铁壁基石",
            desc = "每级血量上限 +20，护盾上限 +15",
            col = 1, row = 0, maxLevel = 3, baseCost = 180L
        ),
        TalentTreeNodeSpec(
            id = "tree_bas_a1",
            branch = TalentTreeBranch.BASTION,
            title = "晶盾折射",
            desc = "每级受击减伤 +3%",
            col = 0, row = 1, maxLevel = 3, baseCost = 320L,
            prereqNodeIds = listOf("tree_bas_root" to 1)
        ),
        TalentTreeNodeSpec(
            id = "tree_bas_b1",
            branch = TalentTreeBranch.BASTION,
            title = "生机涌流",
            desc = "每级血量上限 +25，击杀回复血量 +1",
            col = 2, row = 1, maxLevel = 3, baseCost = 320L,
            prereqNodeIds = listOf("tree_bas_root" to 1)
        ),
        TalentTreeNodeSpec(
            id = "tree_bas_a2",
            branch = TalentTreeBranch.BASTION,
            title = "不屈壁垒",
            desc = "每级护盾上限 +30，破盾后无敌时间 +0.12 秒；点亮解锁《不朽壁垒波》",
            col = 0, row = 2, maxLevel = 3, baseCost = 620L,
            prereqNodeIds = listOf("tree_bas_a1" to 2),
            unlocksSkillId = "sk_tree_iron_bastion"
        ),
        TalentTreeNodeSpec(
            id = "tree_bas_b2",
            branch = TalentTreeBranch.BASTION,
            title = "灵影步法",
            desc = "每级闪避冷却缩减 +5%，移动速度 +3%",
            col = 2, row = 2, maxLevel = 3, baseCost = 580L,
            prereqNodeIds = listOf("tree_bas_b1" to 2)
        ),
        TalentTreeNodeSpec(
            id = "tree_bas_cap",
            branch = TalentTreeBranch.BASTION,
            title = "不灭圣魂",
            desc = "血量上限 +80，受击减伤 +8%；点亮立即解锁神话奥义《不灭圣魂降临》",
            col = 1, row = 3, maxLevel = 1, baseCost = 1_600L,
            prereqNodeIds = listOf("tree_bas_a2" to 2, "tree_bas_b2" to 2),
            unlocksSkillId = "sk_tree_immortal_revival",
            isCapstone = true
        ),

        // --- Branch 3: ARCANE ---
        TalentTreeNodeSpec(
            id = "tree_arc_root",
            branch = TalentTreeBranch.ARCANE,
            title = "星泉导引",
            desc = "每级蓝量上限 +15，蓝量回复速度 +5%",
            col = 1, row = 0, maxLevel = 3, baseCost = 180L
        ),
        TalentTreeNodeSpec(
            id = "tree_arc_a1",
            branch = TalentTreeBranch.ARCANE,
            title = "时序回响",
            desc = "每级技能冷却缩减 +4%",
            col = 0, row = 1, maxLevel = 3, baseCost = 320L,
            prereqNodeIds = listOf("tree_arc_root" to 1)
        ),
        TalentTreeNodeSpec(
            id = "tree_arc_b1",
            branch = TalentTreeBranch.ARCANE,
            title = "星尘眷顾",
            desc = "每级魂晶掉率 +10%，极品幸运 +4%",
            col = 2, row = 1, maxLevel = 3, baseCost = 320L,
            prereqNodeIds = listOf("tree_arc_root" to 1)
        ),
        TalentTreeNodeSpec(
            id = "tree_arc_a2",
            branch = TalentTreeBranch.ARCANE,
            title = "奥术共鸣",
            desc = "每级全技能伤害 +10%；点亮立即解锁主动技能《星穹导能阵》",
            col = 0, row = 2, maxLevel = 3, baseCost = 620L,
            prereqNodeIds = listOf("tree_arc_a1" to 2),
            unlocksSkillId = "sk_tree_arcane_conduit"
        ),
        TalentTreeNodeSpec(
            id = "tree_arc_b2",
            branch = TalentTreeBranch.ARCANE,
            title = "星炉巧匠",
            desc = "每级锻造熟练度保底加成 +4%，提升打造稳定性",
            col = 2, row = 2, maxLevel = 3, baseCost = 580L,
            prereqNodeIds = listOf("tree_arc_b1" to 2)
        ),
        TalentTreeNodeSpec(
            id = "tree_arc_cap",
            branch = TalentTreeBranch.ARCANE,
            title = "万象星神",
            desc = "技能冷却缩减 +10%，蓝量上限 +40；点亮立即解锁神话奥义《万象星穹风暴》",
            col = 1, row = 3, maxLevel = 1, baseCost = 1_600L,
            prereqNodeIds = listOf("tree_arc_a2" to 2, "tree_arc_b2" to 2),
            unlocksSkillId = "sk_tree_astral_omni_storm",
            isCapstone = true
        )
    )

    fun nodesForBranch(branch: TalentTreeBranch): List<TalentTreeNodeSpec> =
        treeNodes.filter { it.branch == branch }

    fun treeNodeById(id: String): TalentTreeNodeSpec? =
        treeNodes.firstOrNull { it.id == id }

    fun standardTalentCost(currentLevel: Int): Long {
        val lv = currentLevel.coerceAtLeast(0).toDouble()
        val raw = 65.0 + lv * 52.0 + lv.pow(1.92) * 18.0 + 1.18.pow(lv) * 24.0
        return ((raw / 10.0).roundToLong() * 10L).coerceAtLeast(60L)
    }

    /** Gentle micro-growth cost curve for uncapped infinite base-stat talents. */
    fun infiniteTalentCost(currentLevel: Int): Long {
        val lv = currentLevel.coerceAtLeast(0).toDouble()
        val raw = 40.0 + lv * 18.0 + lv.pow(1.45) * 4.0
        return raw.roundToLong().coerceAtLeast(40L)
    }

    fun treeNodeCost(node: TalentTreeNodeSpec, currentLevel: Int): Long {
        val lv = currentLevel.coerceAtLeast(0).toDouble()
        return (node.baseCost * 1.75.pow(lv)).roundToLong().coerceAtLeast(node.baseCost)
    }

    fun isTreeNodeUnlocked(node: TalentTreeNodeSpec, state: TalentProgressState): Boolean =
        node.prereqNodeIds.all { (reqId, reqLv) ->
            (state.treeNodeLevels[reqId] ?: 0) >= reqLv
        }

    fun unlockedTreeSkillIds(state: TalentProgressState): Set<String> =
        treeNodes.mapNotNull { node ->
            val skId = node.unlocksSkillId ?: return@mapNotNull null
            if ((state.treeNodeLevels[node.id] ?: 0) >= 1) skId else null
        }.toSet()

    fun aggregateTalentBonuses(state: TalentProgressState): TalentBonusTotals {
        var atkPct = 0f
        var bonusHp = 0
        var bonusShield = 0
        var bonusEnergy = 0
        var critRate = 0f
        var critDamage = 0f
        var critOverflowConvert = 0f
        var fireRatePct = 0f
        var moveSpeedPct = 0f
        var energyRegenPct = 0f
        var skillCdr = 0f
        var skillDamagePct = 0f
        var damageReduction = 0f
        var vampOnKill = 0
        var executeDamage = 0f
        var dashCdr = 0f
        var shieldBreakInvuln = 0f
        var shardBonusPct = 0f
        var luckBonus = 0f
        var forgeMasteryStepBonus = 0f

        // 4 expanded capped standard talents
        val stdCritDmg = (state.standardLevels["std_crit_dmg"] ?: 0).coerceIn(0, 20)
        critDamage += stdCritDmg * 0.04f

        val stdFireRate = (state.standardLevels["std_fire_rate"] ?: 0).coerceIn(0, 20)
        fireRatePct += stdFireRate * 2.5f

        val stdShield = (state.standardLevels["std_shield_cap"] ?: 0).coerceIn(0, 20)
        bonusShield += stdShield * 12
        damageReduction += stdShield * 0.005f

        val stdVamp = (state.standardLevels["std_vamp_mastery"] ?: 0).coerceIn(0, 20)
        vampOnKill += stdVamp / 2
        forgeMasteryStepBonus += stdVamp * 0.008f

        // 6 uncapped infinite micro-growth talents
        atkPct += (state.infiniteLevels["inf_atk"] ?: 0).coerceAtLeast(0) * 1.5f
        bonusHp += (state.infiniteLevels["inf_hp"] ?: 0).coerceAtLeast(0) * 2
        bonusShield += (state.infiniteLevels["inf_shield"] ?: 0).coerceAtLeast(0) * 2
        moveSpeedPct += (state.infiniteLevels["inf_speed"] ?: 0).coerceAtLeast(0) * 0.6f
        critRate += (state.infiniteLevels["inf_crit"] ?: 0).coerceAtLeast(0) * 0.005f
        val infEnergy = (state.infiniteLevels["inf_energy"] ?: 0).coerceAtLeast(0)
        bonusEnergy += infEnergy * 2
        energyRegenPct += infEnergy * 0.3f

        // 18 Talent Tree nodes
        for (node in treeNodes) {
            val lv = (state.treeNodeLevels[node.id] ?: 0).coerceIn(0, node.maxLevel)
            if (lv <= 0) continue
            when (node.id) {
                "tree_des_root" -> { atkPct += lv * 4f; critRate += lv * 0.02f }
                "tree_des_a1" -> critDamage += lv * 0.10f
                "tree_des_b1" -> fireRatePct += lv * 5f
                "tree_des_a2" -> { critRate += lv * 0.05f; critOverflowConvert += lv * 0.12f }
                "tree_des_b2" -> executeDamage += lv * 0.08f
                "tree_des_cap" -> { critRate += 0.15f; critDamage += 0.30f }

                "tree_bas_root" -> { bonusHp += lv * 20; bonusShield += lv * 15 }
                "tree_bas_a1" -> damageReduction += lv * 0.03f
                "tree_bas_b1" -> { bonusHp += lv * 25; vampOnKill += lv }
                "tree_bas_a2" -> { bonusShield += lv * 30; shieldBreakInvuln += lv * 0.12f }
                "tree_bas_b2" -> { dashCdr += lv * 0.05f; moveSpeedPct += lv * 3f }
                "tree_bas_cap" -> { bonusHp += 80; damageReduction += 0.08f }

                "tree_arc_root" -> { bonusEnergy += lv * 15; energyRegenPct += lv * 5f }
                "tree_arc_a1" -> skillCdr += lv * 0.04f
                "tree_arc_b1" -> { shardBonusPct += lv * 10f; luckBonus += lv * 0.04f }
                "tree_arc_a2" -> skillDamagePct += lv * 0.10f
                "tree_arc_b2" -> forgeMasteryStepBonus += lv * 0.04f
                "tree_arc_cap" -> { skillCdr += 0.10f; bonusEnergy += 40 }
            }
        }

        return TalentBonusTotals(
            atkPct = atkPct,
            bonusHp = bonusHp,
            bonusShield = bonusShield,
            bonusEnergy = bonusEnergy,
            critRate = critRate,
            critDamage = critDamage,
            critOverflowConvertBonus = critOverflowConvert,
            fireRatePct = fireRatePct,
            moveSpeedPct = moveSpeedPct,
            energyRegenPct = energyRegenPct,
            skillCdr = skillCdr,
            skillDamagePct = skillDamagePct,
            damageReduction = damageReduction.coerceAtMost(0.45f),
            vampOnKill = vampOnKill,
            executeDamage = executeDamage,
            dashCdr = dashCdr.coerceAtMost(0.35f),
            shieldBreakInvuln = shieldBreakInvuln,
            shardBonusPct = shardBonusPct,
            luckBonus = luckBonus,
            forgeMasteryStepBonus = forgeMasteryStepBonus
        )
    }
}
