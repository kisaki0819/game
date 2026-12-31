package com.example.game.catalog

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.ui.theme.RarityCommon
import com.example.ui.theme.RarityEpic
import com.example.ui.theme.RarityLegendary
import com.example.ui.theme.RarityMythic
import com.example.ui.theme.RarityRare
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

enum class WeaponRarity(val label: String, val color: Color, val damageMult: Float, val affixCount: Int) {
    COMMON("普通", RarityCommon, 1.0f, 1),
    RARE("精良", RarityRare, 1.18f, 1),
    EPIC("史诗", RarityEpic, 1.42f, 2),
    LEGENDARY("传说", RarityLegendary, 1.72f, 3),
    MYTHIC("神话", RarityMythic, 2.15f, 3)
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
    VAMPIRIC("吸血", "暴击回复2生命", Color(0xFFFF4D6D)),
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
    val isSynthesizedOnly: Boolean = false
)

data class WeaponInstance(
    val uid: String,
    val template: WeaponTemplate,
    val rarity: WeaponRarity,
    val affixes: List<WeaponAffix>,
    val upgradeLevel: Int = 0,
    val isSignature: Boolean = false
) {
    val displayName: String
        get() = buildString {
            if (upgradeLevel > 0) append("+").append(upgradeLevel).append(" ")
            append(template.name)
        }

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
    val resultWeaponId: String,
    val recipeName: String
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
    val outcomes: List<ForgeTierOutcome> = emptyList()
) {
    val successPercent: Int get() = (successChance * 100f).roundToInt().coerceIn(0, 99)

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
    val message: String
)

object WeaponCatalog {
    /**
     * Rebalanced weapon catalog: every droppable weapon has a unique pixel-art sprite
     * and belongs to one of 8 distinct tactical trajectory mechanics.
     */
    val templates: List<WeaponTemplate> = listOf(
        // Starter & Common tier (~68–76 base DPS)
        WeaponTemplate("wpn_pulse_katana", "苍蓝脉冲刃", WeaponType.BLADE, WeaponRarity.COMMON, 22, 0.30f, 0, 1, 8f, 640f, 340f, 0xFF00F0FF.toInt(), R.drawable.sprite_wpn_katana, WeaponTrajectory.MELEE_CLEAVE),
        WeaponTemplate("wpn_crimson_pistols", "绯红双枪", WeaponType.PISTOL, WeaponRarity.COMMON, 10, 0.28f, 2, 2, 14f, 740f, 500f, 0xFFFF4D6D.toInt(), R.drawable.sprite_wpn_pistol, WeaponTrajectory.STRAIGHT_RAPID),
        WeaponTemplate("wpn_astral_staff", "星陨法杖", WeaponType.STAFF, WeaponRarity.COMMON, 15, 0.42f, 3, 2, 22f, 560f, 560f, 0xFFB366FF.toInt(), R.drawable.sprite_wpn_staff, WeaponTrajectory.HOMING_SEEKER),
        WeaponTemplate("wpn_shadow_scythe", "暗影巨镰", WeaponType.SCYTHE, WeaponRarity.COMMON, 30, 0.44f, 0, 1, 0f, 520f, 290f, 0xFFFF2E63.toInt(), R.drawable.sprite_wpn_scythe, WeaponTrajectory.MELEE_CLEAVE),

        // Rare tier (~82–100 base DPS)
        WeaponTemplate("wpn_void_smg", "虚空冲锋枪", WeaponType.PISTOL, WeaponRarity.RARE, 11, 0.145f, 1, 1, 16f, 820f, 510f, 0xFFC084FC.toInt(), R.drawable.sprite_wpn_smg, WeaponTrajectory.STRAIGHT_RAPID),
        WeaponTemplate("wpn_thermal_blade", "炽焰太刀", WeaponType.BLADE, WeaponRarity.RARE, 28, 0.31f, 1, 1, 12f, 660f, 360f, 0xFFFF7A45.toInt(), R.drawable.sprite_wpn_flameblade, WeaponTrajectory.MELEE_CLEAVE),
        WeaponTemplate("wpn_frost_shotgun", "霜蓝晶弓", WeaponType.SHOTGUN, WeaponRarity.RARE, 10, 0.52f, 4, 5, 34f, 680f, 460f, 0xFF67E8F9.toInt(), R.drawable.sprite_wpn_bow, WeaponTrajectory.SPREAD_FAN),
        WeaponTemplate("wpn_blast_shotgun", "爆裂迫击炮", WeaponType.SHOTGUN, WeaponRarity.RARE, 34, 0.62f, 4, 1, 0f, 560f, 540f, 0xFFFF9F43.toInt(), R.drawable.sprite_wpn_shotgun, WeaponTrajectory.LOB_THROW),
        WeaponTemplate("wpn_shadow_shuriken", "影刃手里剑", WeaponType.PISTOL, WeaponRarity.RARE, 13, 0.28f, 2, 2, 22f, 760f, 540f, 0xFF22D3EE.toInt(), R.drawable.sprite_wpn_shuriken, WeaponTrajectory.HOMING_SEEKER),
        WeaponTemplate("wpn_thunder_scepter", "雷霆三叉戟", WeaponType.STAFF, WeaponRarity.RARE, 19, 0.38f, 3, 2, 14f, 680f, 580f, 0xFF38BDF8.toInt(), R.drawable.sprite_wpn_trident, WeaponTrajectory.CURVED_WAVE),

        // Epic tier (~96–118 base DPS)
        WeaponTemplate("wpn_starlight_crossbow", "星辉连弩", WeaponType.PISTOL, WeaponRarity.EPIC, 16, 0.28f, 2, 2, 10f, 880f, 620f, 0xFFE879F9.toInt(), R.drawable.sprite_wpn_crossbow, WeaponTrajectory.STRAIGHT_RAPID),
        WeaponTemplate("wpn_blood_greatsword", "血月大剑", WeaponType.BLADE, WeaponRarity.EPIC, 38, 0.48f, 2, 2, 24f, 580f, 350f, 0xFFFF2E63.toInt(), R.drawable.sprite_wpn_greatsword, WeaponTrajectory.MELEE_CLEAVE),
        WeaponTemplate("wpn_neon_chakram", "霓虹回旋轮", WeaponType.SHOTGUN, WeaponRarity.EPIC, 18, 0.40f, 3, 2, 24f, 640f, 520f, 0xFF2EE59D.toInt(), R.drawable.sprite_wpn_chakram, WeaponTrajectory.CURVED_WAVE),
        WeaponTemplate("wpn_thunder_hammer", "裂地构筑锤", WeaponType.SCYTHE, WeaponRarity.EPIC, 44, 0.62f, 4, 1, 0f, 520f, 480f, 0xFF38BDF8.toInt(), R.drawable.sprite_wpn_hammer, WeaponTrajectory.TERRAIN_SHAPER),
        WeaponTemplate("wpn_prism_railgun", "棱镜轨道炮", WeaponType.LASER, WeaponRarity.EPIC, 48, 0.54f, 5, 1, 0f, 1180f, 780f, 0xFF00F0FF.toInt(), R.drawable.sprite_wpn_railgun, WeaponTrajectory.CHARGE_BEAM),

        // Legendary tier (~115–138 base DPS)
        WeaponTemplate("wpn_phantom_sniper", "幽影狙击枪", WeaponType.LASER, WeaponRarity.LEGENDARY, 74, 0.66f, 5, 1, 0f, 1360f, 900f, 0xFFFFB830.toInt(), R.drawable.sprite_wpn_sniper, WeaponTrajectory.CHARGE_BEAM),
        WeaponTemplate("wpn_valkyrie_lance", "女武神天降炮", WeaponType.LASER, WeaponRarity.LEGENDARY, 56, 0.60f, 5, 1, 0f, 620f, 620f, 0xFFFFB830.toInt(), R.drawable.sprite_wpn_cannon, WeaponTrajectory.LOB_THROW),

        // Synthesized Mythic Weapons (高阶锻造神话武器)
        WeaponTemplate("wpn_mythic_twin_icey", "双生幻刃", WeaponType.BLADE, WeaponRarity.MYTHIC, 44, 0.22f, 1, 2, 16f, 820f, 460f, 0xFF00F0FF.toInt(), R.drawable.sprite_wpn_flameblade, WeaponTrajectory.MELEE_CLEAVE, isSynthesizedOnly = true),
        WeaponTemplate("wpn_mythic_frost_storm", "极寒弹幕风暴", WeaponType.SHOTGUN, WeaponRarity.MYTHIC, 18, 0.26f, 3, 6, 34f, 840f, 560f, 0xFF67E8F9.toInt(), R.drawable.sprite_wpn_crossbow, WeaponTrajectory.SPREAD_FAN, isSynthesizedOnly = true),
        WeaponTemplate("wpn_mythic_spire_tome", "尖塔灭世星书", WeaponType.STAFF, WeaponRarity.MYTHIC, 34, 0.28f, 4, 4, 38f, 720f, 650f, 0xFFB366FF.toInt(), R.drawable.sprite_wpn_grimoire, WeaponTrajectory.HOMING_SEEKER, isSynthesizedOnly = true),
        WeaponTemplate("wpn_mythic_crimson_reaper", "猩红血月收割者", WeaponType.SCYTHE, WeaponRarity.MYTHIC, 58, 0.34f, 2, 3, 32f, 700f, 440f, 0xFFFF2E63.toInt(), R.drawable.sprite_wpn_greatsword, WeaponTrajectory.MELEE_CLEAVE, isSynthesizedOnly = true),
        WeaponTemplate("wpn_mythic_hyperion_beam", "终焉超频圣光炮", WeaponType.LASER, WeaponRarity.MYTHIC, 64, 0.36f, 5, 2, 10f, 1240f, 860f, 0xFFFFB830.toInt(), R.drawable.sprite_wpn_sniper, WeaponTrajectory.CHARGE_BEAM, isSynthesizedOnly = true)
    )

    val recipes: List<SynthesisRecipe> = listOf(
        SynthesisRecipe("wpn_pulse_katana", "wpn_thermal_blade", "wpn_mythic_twin_icey", "苍蓝脉冲刃 + 炽焰太刀 (专属共鸣)"),
        SynthesisRecipe("wpn_crimson_pistols", "wpn_frost_shotgun", "wpn_mythic_frost_storm", "绯红双枪 + 霜蓝晶弓 (专属共鸣)"),
        SynthesisRecipe("wpn_astral_staff", "wpn_thunder_scepter", "wpn_mythic_spire_tome", "星陨法杖 + 雷霆三叉戟 (专属共鸣)"),
        SynthesisRecipe("wpn_shadow_scythe", "wpn_blood_greatsword", "wpn_mythic_crimson_reaper", "暗影巨镰 + 血月大剑 (专属共鸣)"),
        SynthesisRecipe("wpn_prism_railgun", "wpn_void_smg", "wpn_mythic_hyperion_beam", "棱镜轨道炮 + 虚空冲锋枪 (专属共鸣)"),
        SynthesisRecipe("wpn_blast_shotgun", "wpn_starlight_crossbow", "wpn_mythic_frost_storm", "爆裂迫击炮 + 星辉连弩 (专属共鸣)"),
        SynthesisRecipe("wpn_thunder_hammer", "wpn_shadow_shuriken", "wpn_mythic_twin_icey", "裂地构筑锤 + 影刃手里剑 (专属共鸣)")
    )

    fun templateById(id: String): WeaponTemplate =
        templates.firstOrNull { it.id == id } ?: templates.first()

    fun createStartingWeapon(weaponId: String, isSignature: Boolean = false): WeaponInstance {
        val tpl = templateById(weaponId)
        val initialAffix = when (tpl.type) {
            WeaponType.BLADE -> WeaponAffix.FURY
            WeaponType.PISTOL -> WeaponAffix.EFFICIENT
            WeaponType.STAFF -> WeaponAffix.CHAIN_LIGHTNING
            WeaponType.SCYTHE -> WeaponAffix.VAMPIRIC
            else -> WeaponAffix.PIERCING
        }
        return WeaponInstance(
            uid = if (isSignature) "sig_${tpl.id}" else "start_${tpl.id}",
            template = tpl,
            rarity = WeaponRarity.COMMON,
            affixes = listOf(initialAffix),
            isSignature = isSignature
        )
    }

    fun rollWeaponDrop(floor: Int, luckBonus: Float, rng: Random): WeaponInstance {
        val pool = templates.filter { !it.isSynthesizedOnly }
        val template = pool[rng.nextInt(pool.size)]
        val roll = rng.nextFloat() + floor * 0.032f + luckBonus
        val rarity = when {
            roll > 1.28f -> WeaponRarity.LEGENDARY
            roll > 0.88f -> WeaponRarity.EPIC
            roll > 0.48f -> WeaponRarity.RARE
            else -> WeaponRarity.COMMON
        }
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

    fun findRecipe(a: WeaponInstance, b: WeaponInstance): SynthesisRecipe? {
        return recipes.firstOrNull {
            (it.ingredientA == a.template.id && it.ingredientB == b.template.id) ||
                (it.ingredientA == b.template.id && it.ingredientB == a.template.id)
        }
    }

    /**
     * Gap-based multi-outcome forging odds:
     * - Output quality is strictly capped at min(MYTHIC, max(primary, catalyst) + 1).
     * - Sacrificing a HIGHER-quality weapon into a lower-quality primary reliably upgrades
     *   by +1 or more tiers based on quality gap, with a tiny jackpot chance (0.03%-0.80%)
     *   to break through to catalyst + 1!
     * - Equal-tier forging offers standard +1 tier resonance odds.
     * - Lower-tier fodder into a higher-quality primary suffers realistic decay.
     */
    fun previewForge(primary: WeaponInstance, catalyst: WeaponInstance): ForgePreview {
        val pTier = primary.rarity.ordinal
        val cTier = catalyst.rarity.ordinal
        val highTier = maxOf(pTier, cTier)
        val maxTier = minOf(WeaponRarity.MYTHIC.ordinal, highTier + 1)
        val recipe = findRecipe(primary, catalyst)
        val maxStage = maxOf(primary.upgradeLevel, catalyst.upgradeLevel)
        val breakdown = mutableListOf<String>()

        val baseUpgradeByTier = floatArrayOf(0.78f, 0.56f, 0.34f, 0.16f, 0.45f)
        val weights = linkedMapOf<Int, Float>()

        if (cTier > pTier) {
            val table: Map<Int, Float> = when (pTier to cTier) {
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
                else -> linkedMapOf(pTier to 0.10f, cTier to 0.90f)
            }
            weights.putAll(table)
            breakdown.add("高阶祭品注能(+${cTier - pTier}阶)：极高概率升阶，最高可冲击【${WeaponRarity.entries[maxTier].label}】")

            if (recipe != null) {
                val curTop = weights[maxTier] ?: 0f
                val maxAllowedTop = if (pTier + 2 <= maxTier && cTier < WeaponRarity.MYTHIC.ordinal) 0.03f else 0.92f
                val boostedTop = minOf(maxAllowedTop, curTop * 1.5f)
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
        } else if (cTier == pTier) {
            var upgrade = baseUpgradeByTier[pTier]
            if (recipe != null) {
                upgrade += 0.08f
                breakdown.add("专属配方共鸣 +8%")
            }
            if (maxStage > 0) {
                val mult = 1f - (maxStage * 0.025f).coerceAtMost(0.12f)
                upgrade *= mult
                breakdown.add("强化稳定修正(+${maxStage}) -${((1f - mult) * 100f).roundToInt()}%")
            }
            val clamped = upgrade.coerceIn(0.01f, 0.92f)
            val labelText = if (pTier == WeaponRarity.MYTHIC.ordinal) "神话淬炼" else "目标【${WeaponRarity.entries[maxTier].label}】"
            breakdown.add(0, "同阶共鸣升阶：$labelText")
            weights[pTier] = 1f - clamped
            weights[-1] = clamped // Sentinel for +1 tier / mythic refine success
        } else {
            val gap = pTier - cTier
            val gapFactor = when (gap) {
                1 -> 0.35f
                2 -> 0.08f
                3 -> 0.015f
                else -> 0.005f
            }
            var upgrade = baseUpgradeByTier[pTier] * gapFactor
            if (recipe != null) {
                upgrade *= 1.35f
                breakdown.add("专属配方共鸣 ×1.35")
            }
            if (maxStage > 0) {
                val mult = 1f - (maxStage * 0.025f).coerceAtMost(0.12f)
                upgrade *= mult
                breakdown.add("强化稳定修正(+${maxStage}) -${((1f - mult) * 100f).roundToInt()}%")
            }
            val clamped = upgrade.coerceIn(0.001f, 0.85f)
            breakdown.add(0, "低阶祭品淬炼(低${gap}阶)：突破概率大幅衰减")
            weights[pTier] = 1f - clamped
            weights[-1] = clamped
        }

        val totalWeight = weights.values.sum().coerceAtLeast(0.0001f)
        val outcomes = weights.entries.mapNotNull { (tierKey, rawProb) ->
            val prob = (rawProb / totalWeight).coerceAtLeast(0f)
            if (prob <= 0f) return@mapNotNull null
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
        val targetRarity = WeaponRarity.entries[maxTier]
        val resultName = when {
            primary.isSignature -> "${primary.template.name}（专属）"
            targetRarity == WeaponRarity.MYTHIC && recipe != null -> templateById(recipe.resultWeaponId).name
            else -> primary.template.name
        }
        return ForgePreview(
            targetRarity = targetRarity,
            successChance = successChance,
            matchedRecipe = recipe,
            breakdown = breakdown,
            resultNamePreview = resultName,
            outcomes = outcomes
        )
    }

    /**
     * Executes a forge attempt by sampling directly from previewForge().outcomes.
     * On no-upgrade failure, the catalyst weapon shatters into Gold & Soul Shards while the primary survives.
     * Hero signature weapons stay bound to their original template and upgrade in-place.
     */
    fun attemptForge(
        primary: WeaponInstance,
        catalyst: WeaponInstance,
        rng: Random = Random.Default
    ): ForgeOutcome {
        if (catalyst.isSignature) {
            return ForgeOutcome(
                success = false,
                forgedWeapon = null,
                refundGold = 0,
                refundShards = 0,
                message = "专属武器不可作为祭品消耗"
            )
        }
        val preview = previewForge(primary, catalyst)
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

        if (chosen.tierGain <= 0) {
            val refundGold = 35 + catalyst.rarity.ordinal * 28
            val refundShards = 12 + catalyst.rarity.ordinal * 12
            return ForgeOutcome(
                success = false,
                forgedWeapon = null,
                refundGold = refundGold,
                refundShards = refundShards,
                message = "星炉未触发升阶（不升阶）！副武器「${catalyst.template.name}」碎裂，返还 ${refundGold}金 / ${refundShards}魂晶，主武器保留。"
            )
        }

        val targetRarity = chosen.targetRarity
        val desiredAffixCount = targetRarity.affixCount.coerceAtLeast(1)
        val mergedAffixes = (primary.affixes + catalyst.affixes).distinct().toMutableList()
        if (mergedAffixes.size < desiredAffixCount) {
            val extra = WeaponAffix.entries.filter { it !in mergedAffixes }.shuffled(rng)
            mergedAffixes.addAll(extra.take(desiredAffixCount - mergedAffixes.size))
        }
        val finalAffixes = mergedAffixes.take(desiredAffixCount)
        val nextUpgrade = maxOf(primary.upgradeLevel, catalyst.upgradeLevel) + 1

        val resultTemplate = when {
            primary.isSignature -> primary.template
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
            isSignature = primary.isSignature
        )
        val msg = when {
            chosen.tierGain >= 2 && forged.isSignature ->
                "✦ 奇迹跳阶(+${chosen.tierGain}阶)！专属淬炼为【${targetRarity.label}】${forged.displayName}"
            chosen.tierGain >= 2 ->
                "✦ 奇迹跳阶(+${chosen.tierGain}阶)！锻造为【${targetRarity.label}】${forged.displayName}"
            forged.isSignature ->
                "专属淬炼成功！进阶为【${targetRarity.label}】${forged.displayName}"
            else ->
                "锻造成功！升阶为【${targetRarity.label}】${forged.displayName}"
        }
        return ForgeOutcome(
            success = true,
            forgedWeapon = forged,
            refundGold = 0,
            refundShards = 0,
            message = msg
        )
    }

    /** Legacy helper kept for deterministic recipe preview / compatibility checks. */
    fun synthesize(a: WeaponInstance, b: WeaponInstance, rng: Random = Random.Default): WeaponInstance {
        val preview = previewForge(a, b)
        val targetRarity = preview.targetRarity
        val mergedAffixes = (a.affixes + b.affixes).distinct().toMutableList()
        if (mergedAffixes.size < targetRarity.affixCount) {
            val extra = WeaponAffix.entries.filter { it !in mergedAffixes }.shuffled(rng)
            mergedAffixes.addAll(extra.take(targetRarity.affixCount - mergedAffixes.size))
        }
        val resultTemplate = when {
            targetRarity == WeaponRarity.MYTHIC && preview.matchedRecipe != null ->
                templateById(preview.matchedRecipe.resultWeaponId)
            targetRarity == WeaponRarity.MYTHIC ->
                templates.filter { it.isSynthesizedOnly }.let { it[rng.nextInt(it.size)] }
            else -> a.template
        }
        return WeaponInstance(
            uid = "synth_${System.nanoTime()}",
            template = resultTemplate,
            rarity = targetRarity,
            affixes = mergedAffixes.take(targetRarity.affixCount),
            upgradeLevel = maxOf(a.upgradeLevel, b.upgradeLevel) + 1
        )
    }
}
