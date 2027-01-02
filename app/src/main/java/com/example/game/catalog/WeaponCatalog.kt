package com.example.game.catalog

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.ui.theme.RarityCommon
import com.example.ui.theme.RarityEpic
import com.example.ui.theme.RarityLegendary
import com.example.ui.theme.RarityMythic
import com.example.ui.theme.RarityRare
import kotlin.math.roundToInt
import kotlin.random.Random

enum class WeaponRarity(val label: String, val color: Color, val damageMult: Float, val affixCount: Int) {
    COMMON("普通", RarityCommon, 1.0f, 1),
    RARE("精良", RarityRare, 1.18f, 1),
    EPIC("史诗", RarityEpic, 1.42f, 2),
    LEGENDARY("传说", RarityLegendary, 1.72f, 3),
    MYTHIC("神话", RarityMythic, 2.15f, 3),
    SUPREME("太初", Color(0xFFFFE066), 2.75f, 4)
}

enum class WeaponType(val label: String) {
    BLADE("光刃"),
    PISTOL("双枪"),
    SHOTGUN("散射"),
    STAFF("法杖"),
    LASER("狙击/射线"),
    SCYTHE("重武")
}

/**
 * Distinct combat trajectory archetypes with matching Brawl Stars live aim previews.
 */
enum class WeaponTrajectory(val label: String, val shortHint: String, val releaseToFire: Boolean = false) {
    MELEE_CLEAVE("近战斩击", "宽幅月弧斩击，可劈散敌方弹幕"),
    STRAIGHT_RAPID("直线连射", "高机动精准直轨连发"),
    SPREAD_FAN("扇形散射", "扇面多发覆盖打击"),
    HOMING_SEEKER("自动追踪", "高阶弧线自动索敌弹道"),
    CURVED_WAVE("曲线回旋", "双螺旋波/回旋折返轨迹"),
    LOB_THROW("隔墙投掷", "抛物线越过掩体轰炸，松手投出", releaseToFire = true),
    CHARGE_BEAM("蓄力贯穿", "拖动蓄力最高2.1x破甲射线，松手发射", releaseToFire = true),
    TERRAIN_SHAPER("地形构筑", "击碎敌方掩体并展开能量晶壁/加速场", releaseToFire = true)
}

enum class WeaponAffix(val label: String, val shortDesc: String, val color: Color) {
    VAMPIRIC("吸血", "暴击回复 2 点血量", Color(0xFFFF4D6D)),
    FURY("暴怒", "暴击率+10%", Color(0xFFFFB830)),
    PIERCING("穿透", "子弹穿透目标", Color(0xFF00F0FF)),
    FROSTBITE("冰霜", "命中减速35%", Color(0xFF67E8F9)),
    IGNITE("烈焰", "附加灼烧伤害", Color(0xFFFF7A45)),
    CHAIN_LIGHTNING("雷链", "命中跳跃电弧", Color(0xFFB366FF)),
    MULTISHOT("分裂", "额外+1发弹体", Color(0xFF2EE59D)),
    OVERCLOCK("极速", "射速+16%", Color(0xFF38BDF8)),
    EXECUTIONER("斩杀", "低血目标+30%伤", Color(0xFFFF2E63)),
    HOMING("追踪", "子弹自动索敌", Color(0xFFC084FC)),
    EFFICIENT("聚能", "能量消耗减半", Color(0xFF5EEAD4)),
    COLOSSAL("巨化", "伤害+18%弹体变大", Color(0xFFFBBF24))
}

data class WeaponTemplate(
    val id: String,
    val name: String,
    val type: WeaponType,
    val baseRarity: WeaponRarity,
    val baseDamage: Int,
    val fireInterval: Float,
    val energyCost: Int,
    val projectileCount: Int,
    val spreadDeg: Float,
    val projectileSpeed: Float,
    val range: Float,
    val colorHex: Int,
    @DrawableRes val spriteRes: Int,
    val trajectory: WeaponTrajectory = WeaponTrajectory.STRAIGHT_RAPID,
    val isSynthesizedOnly: Boolean = false,
    val signatureTraitDesc: String = ""
)

data class SignatureAwakeningOption(
    val branch: Int,
    val title: String,
    val tag: String,
    val desc: String,
    val accentColor: Color
)

data class WeaponInstance(
    val uid: String,
    val template: WeaponTemplate,
    val rarity: WeaponRarity,
    val affixes: List<WeaponAffix>,
    val upgradeLevel: Int = 0,
    val isSignature: Boolean = false,
    val awakeningBranch: Int = 0,
    val forgeMastery: Int = 0,
    val guaranteedSupremeNext: Boolean = false
) {
    val awakeningLabel: String?
        get() = if (isSignature && awakeningBranch > 0) {
            WeaponCatalog.awakeningLabelFor(template.id, awakeningBranch)
        } else null

    val displayName: String
        get() = buildString {
            if (upgradeLevel > 0) append("+").append(upgradeLevel).append(" ")
            awakeningLabel?.let { append("【").append(it).append("】") }
            append(template.name)
        }

    val rarityDisplayLabel: String
        get() = if (rarity == WeaponRarity.SUPREME) {
            WeaponCatalog.supremeTitleFor(template.type)
        } else rarity.label

    val effectiveDamage: Int
        get() {
            var mult = rarity.damageMult * (1f + upgradeLevel * 0.12f)
            if (WeaponAffix.COLOSSAL in affixes) mult *= 1.18f
            return (template.baseDamage * mult).toInt().coerceAtLeast(1)
        }

    val effectiveFireInterval: Float
        get() = if (WeaponAffix.OVERCLOCK in affixes) {
            (template.fireInterval * 0.86f).coerceAtLeast(0.09f)
        } else template.fireInterval

    val effectiveEnergyCost: Int
        get() = if (WeaponAffix.EFFICIENT in affixes) (template.energyCost / 2) else template.energyCost

    val effectiveProjectileCount: Int
        get() = template.projectileCount + if (WeaponAffix.MULTISHOT in affixes) 1 else 0
}

data class SynthesisRecipe(
    val ingredientA: String,
    val ingredientB: String,
    val resultWeaponId: String
)

data class ForgeTierOutcome(
    val targetRarity: WeaponRarity,
    val tierGain: Int,
    val probability: Float
) {
    fun formattedPercent(): String = when {
        probability >= 0.10f -> "${(probability * 100f).roundToInt()}%"
        probability >= 0.01f -> String.format(java.util.Locale.US, "%.1f%%", probability * 100f)
        else -> String.format(java.util.Locale.US, "%.2f%%", probability * 100f)
    }
}

data class ForgePreview(
    val targetRarity: WeaponRarity,
    val successChance: Float,
    val matchedRecipe: SynthesisRecipe?,
    val breakdown: List<String>,
    val resultNamePreview: String,
    val outcomes: List<ForgeTierOutcome> = emptyList(),
    val stageBonus: Float = 0f,
    val masteryBonus: Float = 0f,
    val inheritedUpgradeLevel: Int = 0,
    val isGuaranteed: Boolean = false
) {
    fun formattedTotalSuccess(): String = when {
        successChance >= 0.10f -> "${(successChance * 100f).roundToInt()}%"
        successChance >= 0.01f -> String.format(java.util.Locale.US, "%.1f%%", successChance * 100f)
        else -> String.format(java.util.Locale.US, "%.2f%%", successChance * 100f)
    }
}

data class ForgeOutcome(
    val success: Boolean,
    val forgedWeapon: WeaponInstance?,
    val refundGold: Int,
    val refundShards: Int,
    val message: String,
    val primaryUpgradeBonus: Int = 0
)

object WeaponCatalog {
    /**
     * Rebalanced weapon catalog: every droppable weapon has a unique pixel-art sprite
     * and belongs to one of 8 distinct tactical trajectory mechanics.
     */
    val templates: List<WeaponTemplate> = listOf(
        // Starter & Common tier (~68–76 base DPS)
        WeaponTemplate("wpn_pulse_katana", "苍蓝脉冲刃", WeaponType.BLADE, WeaponRarity.COMMON, 22, 0.30f, 0, 1, 8f, 640f, 340f, 0xFF00F0FF.toInt(), R.drawable.sprite_wpn_katana, WeaponTrajectory.MELEE_CLEAVE, signatureTraitDesc = "【居合三连】连斩第3段瞬步居合，释出1.45×双交叉穿透霜蓝剑气并冰缓"),
        WeaponTemplate("wpn_crimson_pistols", "绯红双枪", WeaponType.PISTOL, WeaponRarity.COMMON, 10, 0.28f, 4, 2, 14f, 740f, 500f, 0xFFFF4D6D.toInt(), R.drawable.sprite_wpn_pistol, WeaponTrajectory.STRAIGHT_RAPID, signatureTraitDesc = "【过热双膛】左右交替点射叠加攻击速度(最高+22%)，第6发轰出高爆追踪榴弹"),
        WeaponTemplate("wpn_astral_staff", "星陨法杖", WeaponType.STAFF, WeaponRarity.COMMON, 15, 0.42f, 6, 2, 22f, 560f, 560f, 0xFFB366FF.toInt(), R.drawable.sprite_wpn_staff, WeaponTrajectory.CURVED_WAVE, signatureTraitDesc = "【天坠星陨】双螺旋星弹刻下星印，满3层降下无视掩体天坠星陨与紫雷链"),
        WeaponTemplate("wpn_shadow_scythe", "暗影巨镰", WeaponType.SCYTHE, WeaponRarity.COMMON, 30, 0.44f, 0, 1, 0f, 520f, 290f, 0xFFFF2E63.toInt(), R.drawable.sprite_wpn_scythe, WeaponTrajectory.MELEE_CLEAVE, signatureTraitDesc = "【回旋血镰】360°血环清弹并掷出穿透回旋巨镰往返双段收割，牵引敌群并吸血"),
        WeaponTemplate("wpn_thunder_kunai", "雷樱苦无扇", WeaponType.PISTOL, WeaponRarity.COMMON, 10, 0.30f, 3, 3, 24f, 800f, 520f, 0xFFC084FC.toInt(), R.drawable.sprite_wpn_kunai, WeaponTrajectory.SPREAD_FAN, signatureTraitDesc = "【千鸟雷印】扇形齐射3枚穿透雷苦无叠雷印，满4层引爆千鸟雷莲并回复蓝量"),
        WeaponTemplate("wpn_seraph_harp_lance", "圣咏光矛琴", WeaponType.LASER, WeaponRarity.COMMON, 26, 0.44f, 6, 1, 0f, 1140f, 760f, 0xFFFFD166.toInt(), R.drawable.sprite_wpn_harp_lance, WeaponTrajectory.CHARGE_BEAM, signatureTraitDesc = "【圣咏光矛】轻击穿透回复护盾，蓄满轰出2.15×贯穿审判光束并绽放圣光回响"),

        // Rare tier (~82–100 base DPS)
        WeaponTemplate("wpn_void_smg", "虚空冲锋枪", WeaponType.PISTOL, WeaponRarity.RARE, 11, 0.145f, 3, 1, 16f, 820f, 510f, 0xFFC084FC.toInt(), R.drawable.sprite_wpn_smg, WeaponTrajectory.STRAIGHT_RAPID),
        WeaponTemplate("wpn_thermal_blade", "炽焰太刀", WeaponType.BLADE, WeaponRarity.RARE, 28, 0.31f, 3, 1, 12f, 660f, 360f, 0xFFFF7A45.toInt(), R.drawable.sprite_wpn_flameblade, WeaponTrajectory.MELEE_CLEAVE),
        WeaponTemplate("wpn_frost_shotgun", "霜蓝晶弓", WeaponType.SHOTGUN, WeaponRarity.RARE, 10, 0.52f, 8, 5, 34f, 680f, 460f, 0xFF67E8F9.toInt(), R.drawable.sprite_wpn_bow, WeaponTrajectory.SPREAD_FAN),
        WeaponTemplate("wpn_blast_shotgun", "爆裂迫击炮", WeaponType.SHOTGUN, WeaponRarity.RARE, 34, 0.62f, 9, 1, 0f, 560f, 540f, 0xFFFF9F43.toInt(), R.drawable.sprite_wpn_shotgun, WeaponTrajectory.LOB_THROW),
        WeaponTemplate("wpn_shadow_shuriken", "影刃手里剑", WeaponType.PISTOL, WeaponRarity.RARE, 13, 0.28f, 5, 2, 22f, 760f, 540f, 0xFF22D3EE.toInt(), R.drawable.sprite_wpn_shuriken, WeaponTrajectory.HOMING_SEEKER),
        WeaponTemplate("wpn_thunder_scepter", "雷霆三叉戟", WeaponType.STAFF, WeaponRarity.RARE, 19, 0.38f, 7, 2, 14f, 680f, 580f, 0xFF38BDF8.toInt(), R.drawable.sprite_wpn_trident, WeaponTrajectory.CURVED_WAVE),

        // Epic tier (~96–118 base DPS)
        WeaponTemplate("wpn_starlight_crossbow", "星辉连弩", WeaponType.PISTOL, WeaponRarity.EPIC, 16, 0.28f, 5, 2, 10f, 880f, 620f, 0xFFE879F9.toInt(), R.drawable.sprite_wpn_crossbow, WeaponTrajectory.STRAIGHT_RAPID),
        WeaponTemplate("wpn_blood_greatsword", "血月大剑", WeaponType.BLADE, WeaponRarity.EPIC, 38, 0.48f, 5, 2, 24f, 580f, 350f, 0xFFFF2E63.toInt(), R.drawable.sprite_wpn_greatsword, WeaponTrajectory.MELEE_CLEAVE),
        WeaponTemplate("wpn_neon_chakram", "霓虹回旋轮", WeaponType.SHOTGUN, WeaponRarity.EPIC, 18, 0.40f, 7, 2, 24f, 640f, 520f, 0xFF2EE59D.toInt(), R.drawable.sprite_wpn_chakram, WeaponTrajectory.CURVED_WAVE),
        WeaponTemplate("wpn_thunder_hammer", "裂地构筑锤", WeaponType.SCYTHE, WeaponRarity.EPIC, 44, 0.62f, 9, 1, 0f, 520f, 480f, 0xFF38BDF8.toInt(), R.drawable.sprite_wpn_hammer, WeaponTrajectory.TERRAIN_SHAPER),
        WeaponTemplate("wpn_prism_railgun", "棱镜轨道炮", WeaponType.LASER, WeaponRarity.EPIC, 48, 0.54f, 12, 1, 0f, 1180f, 780f, 0xFF00F0FF.toInt(), R.drawable.sprite_wpn_railgun, WeaponTrajectory.CHARGE_BEAM),

        // Legendary tier (~115–138 base DPS)
        WeaponTemplate("wpn_phantom_sniper", "幽影狙击枪", WeaponType.LASER, WeaponRarity.LEGENDARY, 74, 0.66f, 14, 1, 0f, 1360f, 900f, 0xFFFFB830.toInt(), R.drawable.sprite_wpn_sniper, WeaponTrajectory.CHARGE_BEAM),
        WeaponTemplate("wpn_valkyrie_lance", "女武神天降炮", WeaponType.LASER, WeaponRarity.LEGENDARY, 56, 0.60f, 13, 1, 0f, 620f, 620f, 0xFFFFB830.toInt(), R.drawable.sprite_wpn_cannon, WeaponTrajectory.LOB_THROW),

        // Synthesized Mythic Weapons (高阶锻造神话武器)
        WeaponTemplate("wpn_mythic_twin_icey", "双生幻刃", WeaponType.BLADE, WeaponRarity.MYTHIC, 44, 0.22f, 4, 2, 16f, 820f, 460f, 0xFF00F0FF.toInt(), R.drawable.sprite_wpn_flameblade, WeaponTrajectory.MELEE_CLEAVE, isSynthesizedOnly = true),
        WeaponTemplate("wpn_mythic_frost_storm", "极寒弹幕风暴", WeaponType.SHOTGUN, WeaponRarity.MYTHIC, 18, 0.26f, 8, 6, 34f, 840f, 560f, 0xFF67E8F9.toInt(), R.drawable.sprite_wpn_crossbow, WeaponTrajectory.SPREAD_FAN, isSynthesizedOnly = true),
        WeaponTemplate("wpn_mythic_spire_tome", "尖塔灭世星书", WeaponType.STAFF, WeaponRarity.MYTHIC, 34, 0.28f, 10, 4, 38f, 720f, 650f, 0xFFB366FF.toInt(), R.drawable.sprite_wpn_grimoire, WeaponTrajectory.HOMING_SEEKER, isSynthesizedOnly = true),
        WeaponTemplate("wpn_mythic_crimson_reaper", "猩红血月收割者", WeaponType.SCYTHE, WeaponRarity.MYTHIC, 58, 0.34f, 6, 3, 32f, 700f, 440f, 0xFFFF2E63.toInt(), R.drawable.sprite_wpn_greatsword, WeaponTrajectory.MELEE_CLEAVE, isSynthesizedOnly = true),
        WeaponTemplate("wpn_mythic_hyperion_beam", "终焉超频圣光炮", WeaponType.LASER, WeaponRarity.MYTHIC, 64, 0.36f, 14, 2, 10f, 1240f, 860f, 0xFFFFB830.toInt(), R.drawable.sprite_wpn_sniper, WeaponTrajectory.CHARGE_BEAM, isSynthesizedOnly = true)
    )

    val recipes: List<SynthesisRecipe> = listOf(
        SynthesisRecipe("wpn_pulse_katana", "wpn_thermal_blade", "wpn_mythic_twin_icey"),
        SynthesisRecipe("wpn_crimson_pistols", "wpn_frost_shotgun", "wpn_mythic_frost_storm"),
        SynthesisRecipe("wpn_astral_staff", "wpn_thunder_scepter", "wpn_mythic_spire_tome"),
        SynthesisRecipe("wpn_shadow_scythe", "wpn_blood_greatsword", "wpn_mythic_crimson_reaper"),
        SynthesisRecipe("wpn_prism_railgun", "wpn_void_smg", "wpn_mythic_hyperion_beam"),
        SynthesisRecipe("wpn_blast_shotgun", "wpn_starlight_crossbow", "wpn_mythic_frost_storm"),
        SynthesisRecipe("wpn_thunder_hammer", "wpn_shadow_shuriken", "wpn_mythic_twin_icey"),
        SynthesisRecipe("wpn_thunder_kunai", "wpn_shadow_shuriken", "wpn_mythic_twin_icey"),
        SynthesisRecipe("wpn_seraph_harp_lance", "wpn_prism_railgun", "wpn_mythic_hyperion_beam")
    )

    fun templateById(id: String): WeaponTemplate =
        templates.firstOrNull { it.id == id } ?: templates.first()

    fun createStartingWeapon(weaponId: String, isSignature: Boolean = false): WeaponInstance {
        val tpl = templateById(weaponId)
        val initialAffix = when (tpl.id) {
            "wpn_thunder_kunai" -> WeaponAffix.PIERCING
            "wpn_seraph_harp_lance" -> WeaponAffix.EFFICIENT
            else -> when (tpl.type) {
                WeaponType.BLADE -> WeaponAffix.FURY
                WeaponType.PISTOL -> WeaponAffix.EFFICIENT
                WeaponType.STAFF -> WeaponAffix.CHAIN_LIGHTNING
                WeaponType.SCYTHE -> WeaponAffix.VAMPIRIC
                else -> WeaponAffix.PIERCING
            }
        }
        return WeaponInstance(
            uid = if (isSignature) "sig_${tpl.id}" else "start_${tpl.id}",
            template = tpl,
            rarity = WeaponRarity.COMMON,
            affixes = listOf(initialAffix),
            isSignature = isSignature
        )
    }

    fun supremeTitleFor(type: WeaponType): String = when (type) {
        WeaponType.BLADE -> "太初·斩界"
        WeaponType.PISTOL -> "星穹·终律"
        WeaponType.SHOTGUN -> "寰宇·破晓"
        WeaponType.STAFF -> "阿卡西·圣典"
        WeaponType.LASER -> "苍穹·裁决"
        WeaponType.SCYTHE -> "永夜·灭世"
    }

    fun signatureAwakeningOptionsFor(heroId: String): List<SignatureAwakeningOption> = when (heroId) {
        "iceya" -> listOf(
            SignatureAwakeningOption(1, "双月冰痕", "连斩增幅", "每次近战斩击额外释放 2 道扇形霜蓝穿透剑气，触发冰霜减速", Color(0xFF67E8F9)),
            SignatureAwakeningOption(2, "极寒破甲", "暴击毁灭", "专属武器基础伤害 +24%，暴击伤害额外 +35%，对减速目标造成必暴斩击", Color(0xFF00F0FF))
        )
        "lumina" -> listOf(
            SignatureAwakeningOption(1, "超频双膛", "倾泻连射", "攻击速度 +22%、额外 +1 发弹体，且暴击返还 4 点蓝量", Color(0xFFFFB830)),
            SignatureAwakeningOption(2, "微导轰炸", "追踪爆破", "每第 2 次射击发射高爆追踪微弹，命中产生范围灼烧爆裂", Color(0xFFFF4D6D))
        )
        "nova" -> listOf(
            SignatureAwakeningOption(1, "群星分裂", "弹幕法阵", "星弹数量 +2 且附带强力自动追踪，命中几率触发冰霜减速", Color(0xFFC084FC)),
            SignatureAwakeningOption(2, "秘术雷涌", "雷链增幅", "法杖攻击必定附带雷链跳跃，暴击额外缩减技能冷却 0.35 秒", Color(0xFF38BDF8))
        )
        "lilith" -> listOf(
            SignatureAwakeningOption(1, "猩红旋风", "范围清弹", "巨镰斩击范围 +35% 并附带烈焰灼烧，劈散弹幕时回复 5 点护盾", Color(0xFFFF2E63)),
            SignatureAwakeningOption(2, "噬魂血宴", "嗜血狂斩", "专属武器伤害 +20%、暴击率 +12%，暴击回复 4 点血量并附加斩杀效果", Color(0xFFE879F9))
        )
        "kuroha" -> listOf(
            SignatureAwakeningOption(1, "影分身连投", "连投增幅", "额外+2枚雷苦无且弹墙1次", Color(0xFFC084FC)),
            SignatureAwakeningOption(2, "瞬雷雷狱", "雷印爆发", "雷印3层引爆并附带减速", Color(0xFF38BDF8))
        )
        "seraphina" -> listOf(
            SignatureAwakeningOption(1, "晨曦连奏", "急速蓄力", "蓄力速度+45%且满蓄伴随2枚追踪音符", Color(0xFFFFD166)),
            SignatureAwakeningOption(2, "天堂圣裁", "圣光易伤", "满蓄伤害×1.35且对命中敌施加易伤25%(4秒)", Color(0xFF67E8F9))
        )
        else -> listOf(
            SignatureAwakeningOption(1, "星锋觉醒", "连斩增幅", "专属武器攻击速度 +18%，额外释放 1 道穿透星刃", Color(0xFF00F0FF)),
            SignatureAwakeningOption(2, "破晓觉醒", "暴击毁灭", "专属武器伤害 +24%，暴击率 +10%", Color(0xFFFFB830))
        )
    }

    fun awakeningLabelFor(weaponTemplateId: String, branch: Int): String? {
        if (branch <= 0) return null
        val heroId = when (weaponTemplateId) {
            "wpn_pulse_katana" -> "iceya"
            "wpn_crimson_pistols" -> "lumina"
            "wpn_astral_staff" -> "nova"
            "wpn_shadow_scythe" -> "lilith"
            "wpn_thunder_kunai" -> "kuroha"
            "wpn_seraph_harp_lance" -> "seraphina"
            else -> ""
        }
        return signatureAwakeningOptionsFor(heroId).firstOrNull { it.branch == branch }?.title
    }

    fun rollWeaponDrop(
        floor: Int,
        luckBonus: Float,
        rng: Random,
        minRarity: WeaponRarity = WeaponRarity.COMMON
    ): WeaponInstance {
        val pool = templates.filter { !it.isSynthesizedOnly }
        val template = pool[rng.nextInt(pool.size)]
        val luckTilt = (luckBonus * 0.08f).coerceIn(0f, 0.05f)
        val (legW, epicW, rareW) = when {
            floor <= 2 -> Triple(0.0f, 0.015f + luckTilt * 0.25f, 0.125f + luckTilt * 0.75f)
            floor <= 4 -> Triple(0.005f + luckTilt * 0.1f, 0.065f + luckTilt * 0.4f, 0.25f + luckTilt * 0.5f)
            floor <= 6 -> Triple(0.030f + luckTilt * 0.3f, 0.15f + luckTilt * 0.5f, 0.34f)
            floor <= 8 -> Triple(0.090f + luckTilt * 0.5f, 0.25f + luckTilt * 0.3f, 0.36f)
            else -> {
                val leg = (0.16f + ((floor - 9) * 0.012f).coerceAtMost(0.10f) + luckTilt * 0.5f).coerceAtMost(0.28f)
                Triple(leg, 0.34f, 0.32f)
            }
        }
        val r = rng.nextFloat()
        val rolledRarity = when {
            r < legW -> WeaponRarity.LEGENDARY
            r < legW + epicW -> WeaponRarity.EPIC
            r < legW + epicW + rareW -> WeaponRarity.RARE
            else -> WeaponRarity.COMMON
        }
        val rarity = if (rolledRarity.ordinal < minRarity.ordinal) minRarity else rolledRarity
        val allAffixes = WeaponAffix.entries.shuffled(rng)
        val affixes = allAffixes.take(rarity.affixCount)
        return WeaponInstance(
            uid = "drop_${System.nanoTime()}_${rng.nextInt(9999)}",
            template = template,
            rarity = rarity,
            affixes = affixes,
            upgradeLevel = (floor / 4).coerceAtMost(5)
        )
    }

    /** Stricter floor-tiered weapon rewards for Blood Altar & Cursed Vault random events. */
    fun rollEventWeaponDrop(
        floor: Int,
        isCursedVault: Boolean,
        rng: Random
    ): WeaponInstance {
        val pool = templates.filter { !it.isSynthesizedOnly }
        val template = pool[rng.nextInt(pool.size)]
        val (legW, epicW, rareW) = if (!isCursedVault) {
            when {
                floor <= 2 -> Triple(0.0f, 0.04f, 0.36f)
                floor <= 4 -> Triple(0.02f, 0.20f, 0.58f)
                floor <= 6 -> Triple(0.10f, 0.55f, 0.35f)
                else -> Triple(0.28f, 0.62f, 0.10f)
            }
        } else {
            when {
                floor <= 2 -> Triple(0.0f, 0.05f, 0.40f)
                floor <= 5 -> Triple(0.05f, 0.27f, 0.53f)
                else -> Triple(0.25f, 0.55f, 0.20f)
            }
        }
        val r = rng.nextFloat()
        val rarity = when {
            r < legW -> WeaponRarity.LEGENDARY
            r < legW + epicW -> WeaponRarity.EPIC
            r < legW + rareW -> WeaponRarity.RARE
            else -> WeaponRarity.COMMON
        }
        val affixes = WeaponAffix.entries.shuffled(rng).take(rarity.affixCount)
        return WeaponInstance(
            uid = "evt_${System.nanoTime()}_${rng.nextInt(9999)}",
            template = template,
            rarity = rarity,
            affixes = affixes,
            upgradeLevel = (floor / 4).coerceAtMost(5)
        )
    }

    fun findRecipe(a: WeaponInstance, b: WeaponInstance): SynthesisRecipe? {
        return recipes.firstOrNull {
            (it.ingredientA == a.template.id && it.ingredientB == b.template.id) ||
                (it.ingredientA == b.template.id && it.ingredientB == a.template.id)
        }
    }

    fun previewForge(primary: WeaponInstance, catalyst: WeaponInstance, masteryStepBonus: Float = 0f): ForgePreview =
        previewForge(primary, listOf(catalyst), masteryStepBonus)

    /**
     * 1 Primary + 1..2 Catalysts forging rules:
     * - Triple-Mythic (1 Mythic primary + 2 Mythic catalysts) ONLY unlocks SUPREME tier (20%, +5% recipe).
     *   If it fails, primary gains +2 upgradeLevel AND guaranteedSupremeNext = true (next attempt is 100%!).
     * - Both primary & catalyst enhancement stages grant POSITIVE stageBonus and inherit on success.
     * - Failed non-triple-mythic attempts increment primary.forgeMastery, boosting future odds until 100%.
     *   Upon success, forgeMastery and guaranteedSupremeNext reset to 0 / false.
     */
    fun previewForge(
        primary: WeaponInstance,
        rawCatalysts: List<WeaponInstance>,
        masteryStepBonus: Float = 0f
    ): ForgePreview {
        val catalysts = rawCatalysts.take(2)
        if (catalysts.isEmpty()) {
            return ForgePreview(primary.rarity, 0f, null, listOf("请至少放入 1 把祭品武器"), primary.template.name, emptyList())
        }
        val pTier = primary.rarity.ordinal
        val highestCatalystTier = catalysts.maxOf { it.rarity.ordinal }
        val isTripleMythic = primary.rarity == WeaponRarity.MYTHIC &&
            catalysts.size == 2 &&
            catalysts.all { it.rarity == WeaponRarity.MYTHIC }
        val matchedRecipe = catalysts.firstNotNullOfOrNull { findRecipe(primary, it) }
        val primaryStageBonus = (primary.upgradeLevel * 0.015f).coerceAtMost(0.15f)
        val catalystStageBonus = (catalysts.sumOf { it.upgradeLevel } * 0.025f).coerceAtMost(0.25f)
        val stageBonus = (primaryStageBonus + catalystStageBonus).coerceAtMost(0.32f)
        val inheritedUpgradeLevel = primary.upgradeLevel + 1 + (catalysts.sumOf { it.upgradeLevel } / 2).coerceAtMost(4)
        val perMasteryStep = (0.18f + masteryStepBonus.coerceAtLeast(0f))
        val masteryBonus = (primary.forgeMastery * perMasteryStep).coerceAtLeast(0f)
        val breakdown = mutableListOf<String>()

        if (isTripleMythic) {
            val title = supremeTitleFor(primary.template.type)
            if (primary.guaranteedSupremeNext) {
                breakdown.add("★ 三神话保底已激活：本次必定突破【$title】 (100%)")
                breakdown.add("成功继承强化 +$inheritedUpgradeLevel（熟练度归零）")
                return ForgePreview(
                    targetRarity = WeaponRarity.SUPREME,
                    successChance = 1.0f,
                    matchedRecipe = matchedRecipe,
                    breakdown = breakdown,
                    resultNamePreview = "$title·${primary.template.name}",
                    outcomes = listOf(ForgeTierOutcome(WeaponRarity.SUPREME, 1, 1.0f)),
                    stageBonus = stageBonus,
                    masteryBonus = 1.0f,
                    inheritedUpgradeLevel = inheritedUpgradeLevel,
                    isGuaranteed = true
                )
            }
            var chance = 0.20f
            if (matchedRecipe != null) {
                chance += 0.05f
                breakdown.add("神话配方共鸣 +5%")
            }
            if (stageBonus > 0f) {
                val sb = stageBonus * 0.5f
                chance += sb
                breakdown.add("强化阶数加成 +${(sb * 100f).roundToInt()}%")
            }
            val clamped = chance.coerceIn(0.20f, 0.95f)
            breakdown.add(0, "三神话终极共鸣：可突破至【$title】，失败主武强化+2且下次必成！")
            val outcomes = listOf(
                ForgeTierOutcome(WeaponRarity.MYTHIC, 0, 1f - clamped),
                ForgeTierOutcome(WeaponRarity.SUPREME, 1, clamped)
            )
            return ForgePreview(
                targetRarity = WeaponRarity.SUPREME,
                successChance = clamped,
                matchedRecipe = matchedRecipe,
                breakdown = breakdown,
                resultNamePreview = "$title·${primary.template.name}",
                outcomes = outcomes,
                stageBonus = stageBonus * 0.5f,
                masteryBonus = 0f,
                inheritedUpgradeLevel = inheritedUpgradeLevel,
                isGuaranteed = false
            )
        }

        val highTier = maxOf(pTier, highestCatalystTier)
        val maxTier = maxOf(pTier, minOf(WeaponRarity.MYTHIC.ordinal, highTier + 1))
        val base1Plus1 = floatArrayOf(0.48f, 0.30f, 0.16f, 0.07f, 0.38f, 0.35f)
        val base3In1 = floatArrayOf(0.78f, 0.56f, 0.34f, 0.18f, 0.20f, 0.45f)
        val weights = linkedMapOf<Int, Float>()

        if (highestCatalystTier > pTier) {
            val table: Map<Int, Float> = when (pTier to highestCatalystTier) {
                0 to 1 -> linkedMapOf(0 to 0.08f, 1 to 0.912f, 2 to 0.008f)
                1 to 2 -> linkedMapOf(1 to 0.12f, 2 to 0.875f, 3 to 0.005f)
                2 to 3 -> linkedMapOf(2 to 0.18f, 3 to 0.8185f, 4 to 0.0015f)
                3 to 4 -> linkedMapOf(3 to 0.22f, 4 to 0.78f)
                0 to 2 -> linkedMapOf(0 to 0.03f, 1 to 0.38f, 2 to 0.5885f, 3 to 0.0015f)
                1 to 3 -> linkedMapOf(1 to 0.05f, 2 to 0.42f, 3 to 0.5295f, 4 to 0.0005f)
                2 to 4 -> linkedMapOf(2 to 0.04f, 3 to 0.48f, 4 to 0.48f)
                0 to 3 -> linkedMapOf(0 to 0.015f, 1 to 0.185f, 2 to 0.48f, 3 to 0.3197f, 4 to 0.0003f)
                1 to 4 -> linkedMapOf(1 to 0.02f, 2 to 0.32f, 3 to 0.46f, 4 to 0.20f)
                0 to 4 -> linkedMapOf(0 to 0.01f, 1 to 0.12f, 2 to 0.35f, 3 to 0.40f, 4 to 0.12f)
                else -> linkedMapOf(pTier to 0.10f, highestCatalystTier to 0.90f)
            }
            weights.putAll(table)
            breakdown.add("高阶祭品注能(+${highestCatalystTier - pTier}阶)：最高冲击【${WeaponRarity.entries[maxTier].label}】")

            if (catalysts.size == 2) {
                val secondTier = catalysts.minOf { it.rarity.ordinal }
                val boostScale = (secondTier + 1) * 0.045f
                val lowWeight = weights[pTier] ?: 0f
                val shift = minOf(lowWeight * 0.55f, boostScale)
                if (shift > 0f && weights.containsKey(highestCatalystTier)) {
                    weights[pTier] = (lowWeight - shift).coerceAtLeast(0.005f)
                    weights[highestCatalystTier] = (weights[highestCatalystTier] ?: 0f) + shift
                }
                if (pTier + 2 <= maxTier && highestCatalystTier < WeaponRarity.MYTHIC.ordinal) {
                    val curTop = weights[maxTier] ?: 0f
                    val bonusTop = minOf(0.010f, curTop * (1.25f + secondTier * 0.10f)) - curTop
                    val curMid = weights[highestCatalystTier] ?: 0f
                    if (bonusTop > 0f && curMid > bonusTop) {
                        weights[highestCatalystTier] = curMid - bonusTop
                        weights[maxTier] = curTop + bonusTop
                    }
                }
                breakdown.add("双祭品共鸣注入（升阶权重上移）")
            }

            if (matchedRecipe != null) {
                val curTop = weights[maxTier] ?: 0f
                val maxAllowedTop = if (pTier + 2 <= maxTier && highestCatalystTier < WeaponRarity.MYTHIC.ordinal) 0.010f else 0.92f
                val boostedTop = minOf(maxAllowedTop, curTop * 1.4f)
                val delta = (boostedTop - curTop).coerceAtLeast(0f)
                if (delta > 0f) {
                    val curLow = weights[pTier] ?: 0f
                    val take = minOf(delta, (curLow - 0.005f).coerceAtLeast(0f))
                    if (take > 0f) {
                        weights[pTier] = curLow - take
                        weights[maxTier] = curTop + take
                    }
                }
                breakdown.add("专属配方共鸣（突破几率提升）")
            }

            // Apply positive stage bonus + mastery bonus strictly moving fail weight into +1 tier (never inflating jackpot!)
            val extraBoost = stageBonus + masteryBonus
            if (extraBoost > 0f) {
                val curFail = weights[pTier] ?: 0f
                val shift = minOf(curFail, extraBoost)
                val boostKey = if (weights.containsKey(pTier + 1)) pTier + 1 else highestCatalystTier
                weights[pTier] = (curFail - shift).coerceAtLeast(0f)
                weights[boostKey] = (weights[boostKey] ?: 0f) + shift
                if (stageBonus > 0f) breakdown.add("阶数加成 +${(stageBonus * 100f).roundToInt()}%")
                if (masteryBonus > 0f) breakdown.add("熟练度保底 Lv.${primary.forgeMastery} (+${(masteryBonus * 100f).roundToInt()}%)")
            }
        } else if (catalysts.size == 2 && catalysts.all { it.rarity.ordinal == pTier }) {
            var upgrade = base3In1[pTier.coerceIn(0, base3In1.lastIndex)]
            if (matchedRecipe != null) {
                upgrade += 0.08f
                breakdown.add("专属配方共鸣 +8%")
            }
            if (stageBonus > 0f) {
                upgrade += stageBonus
                breakdown.add("阶数加成 +${(stageBonus * 100f).roundToInt()}%")
            }
            if (masteryBonus > 0f) {
                upgrade += masteryBonus
                breakdown.add("熟练度保底 Lv.${primary.forgeMastery} (+${(masteryBonus * 100f).roundToInt()}%)")
            }
            val clamped = upgrade.coerceIn(0.02f, 1.0f)
            breakdown.add(0, "同阶三合一升阶：目标【${WeaponRarity.entries[maxTier].label}】")
            if (1f - clamped > 0.0001f) weights[pTier] = 1f - clamped
            weights[-1] = clamped
        } else if (highestCatalystTier == pTier) {
            var upgrade = base1Plus1[pTier.coerceIn(0, base1Plus1.lastIndex)]
            if (catalysts.size == 2) {
                val secondTier = catalysts.minOf { it.rarity.ordinal }
                val gap = (pTier - secondTier).coerceAtLeast(1)
                val gapFactor = when (gap) {
                    1 -> 0.35f
                    2 -> 0.08f
                    3 -> 0.015f
                    else -> 0.005f
                }
                val bonus = base1Plus1[pTier.coerceIn(0, base1Plus1.lastIndex)] * gapFactor * 0.65f
                upgrade = minOf(base3In1[pTier.coerceIn(0, base3In1.lastIndex)], upgrade + bonus)
                breakdown.add("副祭品助燃 +${(bonus * 100f).roundToInt()}%")
            }
            if (matchedRecipe != null) {
                upgrade += 0.08f
                breakdown.add("专属配方共鸣 +8%")
            }
            if (stageBonus > 0f) {
                upgrade += stageBonus
                breakdown.add("阶数加成 +${(stageBonus * 100f).roundToInt()}%")
            }
            if (masteryBonus > 0f) {
                upgrade += masteryBonus
                breakdown.add("熟练度保底 Lv.${primary.forgeMastery} (+${(masteryBonus * 100f).roundToInt()}%)")
            }
            val clamped = upgrade.coerceIn(0.01f, 1.0f)
            val labelText = if (pTier == WeaponRarity.MYTHIC.ordinal) "神话淬炼（需三神话才可突破太初）" else "目标【${WeaponRarity.entries[maxTier].label}】"
            breakdown.add(0, "同阶共鸣升阶：$labelText")
            if (1f - clamped > 0.0001f) weights[pTier] = 1f - clamped
            weights[-1] = clamped
        } else {
            fun fodderContribution(cTier: Int): Float {
                val gap = pTier - cTier
                val gapFactor = when (gap) {
                    1 -> 0.35f
                    2 -> 0.08f
                    3 -> 0.015f
                    else -> 0.005f
                }
                return base1Plus1[pTier.coerceIn(0, base1Plus1.lastIndex)] * gapFactor
            }
            val sortedTiers = catalysts.map { it.rarity.ordinal }.sortedDescending()
            var upgrade = fodderContribution(sortedTiers[0])
            if (sortedTiers.size == 2) {
                val extra = fodderContribution(sortedTiers[1]) * 0.65f
                upgrade = minOf(base3In1[pTier.coerceIn(0, base3In1.lastIndex)], upgrade + extra)
                breakdown.add("双低阶祭品叠加（副祭品系数×0.65）")
            }
            if (matchedRecipe != null) {
                upgrade *= 1.35f
                breakdown.add("专属配方共鸣 ×1.35")
            }
            if (stageBonus > 0f) {
                upgrade += stageBonus * 0.5f
                breakdown.add("阶数加成 +${(stageBonus * 50f).roundToInt()}%")
            }
            if (masteryBonus > 0f) {
                upgrade += masteryBonus
                breakdown.add("熟练度保底 Lv.${primary.forgeMastery} (+${(masteryBonus * 100f).roundToInt()}%)")
            }
            val clamped = upgrade.coerceIn(0.001f, 1.0f)
            breakdown.add(0, "低阶祭品淬炼(最高低${pTier - highestCatalystTier}阶)：基础概率衰减，熟练度可累至100%")
            if (1f - clamped > 0.0001f) weights[pTier] = 1f - clamped
            weights[-1] = clamped
        }

        val totalWeight = weights.values.sum().coerceAtLeast(0.0001f)
        val outcomes = weights.entries.mapNotNull { (tierKey, rawProb) ->
            val prob = (rawProb / totalWeight).coerceAtLeast(0f)
            if (prob <= 0.00001f) return@mapNotNull null
            if (tierKey == -1) {
                ForgeTierOutcome(
                    targetRarity = WeaponRarity.entries[maxTier],
                    tierGain = maxOf(1, maxTier - pTier),
                    probability = prob
                )
            } else {
                ForgeTierOutcome(
                    targetRarity = WeaponRarity.entries[tierKey.coerceIn(0, WeaponRarity.entries.lastIndex)],
                    tierGain = (tierKey - pTier).coerceAtLeast(0),
                    probability = prob
                )
            }
        }

        val successChance = outcomes
            .filter { it.tierGain > 0 }
            .sumOf { it.probability.toDouble() }
            .toFloat()
            .coerceIn(0f, 1f)
        val isGuaranteed = successChance >= 0.9999f
        if (isGuaranteed) {
            breakdown.add("★ 熟练度满额：本次锻造必定成功 (100%)！")
        }
        val targetRarity = WeaponRarity.entries[maxTier]
        val resultName = when {
            primary.isSignature || primary.rarity >= WeaponRarity.MYTHIC -> primary.template.name + if (primary.isSignature) "（专属）" else ""
            targetRarity == WeaponRarity.MYTHIC && matchedRecipe != null -> templateById(matchedRecipe.resultWeaponId).name
            targetRarity == WeaponRarity.MYTHIC -> "随机神话神兵"
            else -> primary.template.name
        }
        return ForgePreview(
            targetRarity = targetRarity,
            successChance = successChance,
            matchedRecipe = matchedRecipe,
            breakdown = breakdown,
            resultNamePreview = resultName,
            outcomes = outcomes,
            stageBonus = stageBonus,
            masteryBonus = masteryBonus,
            inheritedUpgradeLevel = inheritedUpgradeLevel,
            isGuaranteed = isGuaranteed
        )
    }

    fun attemptForge(
        primary: WeaponInstance,
        catalyst: WeaponInstance,
        rng: Random = Random.Default,
        masteryStepBonus: Float = 0f
    ): ForgeOutcome = attemptForge(primary, listOf(catalyst), rng, masteryStepBonus)

    fun attemptForge(
        primary: WeaponInstance,
        rawCatalysts: List<WeaponInstance>,
        rng: Random = Random.Default,
        masteryStepBonus: Float = 0f
    ): ForgeOutcome {
        val catalysts = rawCatalysts.take(2)
        if (catalysts.isEmpty()) {
            return ForgeOutcome(false, null, 0, 0, "请至少放入 1 把祭品武器")
        }
        if (catalysts.any { it.isSignature }) {
            return ForgeOutcome(false, null, 0, 0, "专属武器不可作为祭品消耗")
        }
        val isTripleMythic = primary.rarity == WeaponRarity.MYTHIC &&
            catalysts.size == 2 &&
            catalysts.all { it.rarity == WeaponRarity.MYTHIC }
        val preview = previewForge(primary, catalysts, masteryStepBonus)
        val rolled = rng.nextFloat()
        var acc = 0f
        var chosen = preview.outcomes.lastOrNull()
            ?: ForgeTierOutcome(primary.rarity, 0, 1f)
        for (o in preview.outcomes) {
            acc += o.probability
            if (rolled <= acc) {
                chosen = o
                break
            }
        }
        if (preview.isGuaranteed) {
            chosen = preview.outcomes.firstOrNull { it.tierGain > 0 } ?: chosen
        }

        if (chosen.tierGain <= 0) {
            val refundGold = catalysts.sumOf { 35 + it.rarity.ordinal * 28 }
            val refundShards = catalysts.sumOf { 12 + it.rarity.ordinal * 12 }
            if (isTripleMythic) {
                val pityPrimary = primary.copy(
                    upgradeLevel = primary.upgradeLevel + 2,
                    forgeMastery = primary.forgeMastery + 1,
                    guaranteedSupremeNext = true
                )
                return ForgeOutcome(
                    success = false,
                    forgedWeapon = pityPrimary,
                    refundGold = refundGold,
                    refundShards = refundShards,
                    primaryUpgradeBonus = 2,
                    message = "三神话未突破至太初！保底主武强化 +2（现+${pityPrimary.upgradeLevel}），下次三神话锻造必定成功！返还 ${refundGold}金 / ${refundShards}魂晶。"
                )
            }
            val nextMastery = primary.forgeMastery + 1
            val nextBonusPct = (nextMastery * (0.18f + masteryStepBonus) * 100f).roundToInt()
            val masteryPrimary = primary.copy(forgeMastery = nextMastery)
            val names = catalysts.joinToString("、") { "「${it.template.name}」" }
            return ForgeOutcome(
                success = false,
                forgedWeapon = masteryPrimary,
                refundGold = refundGold,
                refundShards = refundShards,
                message = "星炉未升阶！祭品 $names 碎裂返还 ${refundGold}金 / ${refundShards}魂晶；主武熟练度提升至 Lv.$nextMastery（下次升阶加成 +${nextBonusPct}%）。"
            )
        }

        val targetRarity = chosen.targetRarity
        val desiredAffixCount = targetRarity.affixCount.coerceAtLeast(1)
        val mergedAffixes = (primary.affixes + catalysts.flatMap { it.affixes }).distinct().toMutableList()
        if (mergedAffixes.size < desiredAffixCount) {
            val extra = WeaponAffix.entries.filter { it !in mergedAffixes }.shuffled(rng)
            mergedAffixes.addAll(extra.take(desiredAffixCount - mergedAffixes.size))
        }
        val finalAffixes = mergedAffixes.take(desiredAffixCount)
        val nextUpgrade = preview.inheritedUpgradeLevel

        val resultTemplate = when {
            primary.isSignature || primary.rarity >= WeaponRarity.MYTHIC -> primary.template
            targetRarity == WeaponRarity.MYTHIC && preview.matchedRecipe != null ->
                templateById(preview.matchedRecipe.resultWeaponId)
            targetRarity == WeaponRarity.MYTHIC ->
                templates.filter { it.isSynthesizedOnly }.let { it[rng.nextInt(it.size)] }
            else -> primary.template
        }
        val forged = WeaponInstance(
            uid = if (primary.isSignature) primary.uid else "forge_${System.nanoTime()}_${rng.nextInt(999)}",
            template = resultTemplate,
            rarity = targetRarity,
            affixes = finalAffixes,
            upgradeLevel = nextUpgrade,
            isSignature = primary.isSignature,
            awakeningBranch = if (primary.isSignature) primary.awakeningBranch else 0,
            forgeMastery = 0,
            guaranteedSupremeNext = false
        )
        val label = forged.rarityDisplayLabel
        val msg = when {
            targetRarity == WeaponRarity.SUPREME ->
                "✦ 至高诞世！三神话突破为【$label】${forged.displayName}！（熟练度已清零）"
            chosen.tierGain >= 2 && forged.isSignature ->
                "✦ 奇迹跳阶(+${chosen.tierGain}阶)！专属淬炼为【$label】${forged.displayName}（熟练度已清零）"
            chosen.tierGain >= 2 ->
                "✦ 奇迹跳阶(+${chosen.tierGain}阶)！锻造为【$label】${forged.displayName}（熟练度已清零）"
            forged.isSignature ->
                "专属淬炼成功！进阶为【$label】${forged.displayName}（熟练度已清零）"
            else ->
                "锻造成功！升阶为【$label】${forged.displayName}（熟练度已清零）"
        }
        return ForgeOutcome(
            success = true,
            forgedWeapon = forged,
            refundGold = 0,
            refundShards = 0,
            message = msg
        )
    }
}
