package com.example.game.catalog

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.ui.theme.RarityCommon
import com.example.ui.theme.RarityEpic
import com.example.ui.theme.RarityLegendary
import com.example.ui.theme.RarityMythic
import com.example.ui.theme.RarityRare
import com.example.game.engine.BulletVisualKind
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

enum class WeaponRarity(
    val label: String,
    val color: Color,
    val damageMult: Float,
    val affixCount: Int,
    val masteryCap: Int,
    val masteryProvide: Int
) {
    COMMON("普通", RarityCommon, 1.00f, 1, 3, 1),
    RARE("精良", RarityRare, 1.24f, 1, 10, 3),
    EPIC("史诗", RarityEpic, 1.56f, 2, 50, 10),
    LEGENDARY("传说", RarityLegendary, 2.02f, 3, 200, 50),
    MYTHIC("神话", RarityMythic, 2.65f, 4, 1000, 200),
    SUPREME("太初", Color(0xFFFFE066), 3.60f, 5, 2000, 1000)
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
 * Distinct combat trajectory archetypes with matching live aim previews.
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

/** 24 weapon affixes spanning offense, sustain, control, and multi-hit synergies. */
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
    COLOSSAL("巨化", "伤害+18%弹体变大", Color(0xFFFBBF24)),
    RICOCHET("弹射", "弹体可在墙面反弹1次", Color(0xFF34D399)),
    ARMOR_SHRED("破甲", "命中附加易伤+15%", Color(0xFFFB7185)),
    SOUL_SIPHON("噬魂", "击杀回复 3 点蓝量", Color(0xFF818CF8)),
    EXPLOSIVE("爆裂", "命中引发小范围溅射", Color(0xFFF97316)),
    BOSS_SLAYER("弑神", "对精英与首领伤害+22%", Color(0xFFFACC15)),
    SHIELD_LEECH("汲盾", "暴击回复 3 点护盾", Color(0xFF60A5FA)),
    VENOM("剧毒", "附加持续中毒伤害", Color(0xFF4ADE80)),
    TEMPO_RAMP("连奏", "连续命中叠加攻速至+20%", Color(0xFF2DD4BF)),
    CRIT_SURGE("狂暴", "暴击伤害额外+28%", Color(0xFFE879F9)),
    SPLIT_BURST("裂爆", "命中分裂1枚追踪碎弹", Color(0xFFA78BFA)),
    GRAVITY_PULL("引力", "命中轻微聚拢附近敌人", Color(0xFF93C5FD)),
    FIRST_BLOOD("先攻", "对满血目标伤害+28%", Color(0xFFEF4444))
}

enum class WeaponOrnamentKind {
    NONE,
    EDGE_SPARK,
    RUNE_GLINT,
    GOLD_CROWN,
    MYTHIC_RING,
    COSMIC_HALO
}

data class WeaponVisualStyle(
    val tintHex: Int,
    val accentHex: Int,
    val glowHex: Int,
    val hueShiftDeg: Float,
    val ornament: WeaponOrnamentKind,
    val particleDensity: Int
)

/** 12 unique cosmic passives exclusive to the 12 SUPREME (太初) weapons. */
enum class SupremeWeaponPassive(val title: String, val shortDesc: String) {
    DIMENSIONAL_RIFT_SLASH("断界星痕", "斩击撕裂虚空，额外释出 2 道棱镜剑气并清弹"),
    CHRONO_MIRAGE_BLADE("时序幻刃", "每第3击降下时停幻影追斩，必定暴击并冰缓"),
    INFINITE_NOVA_VOLLEY("星穹倾泻", "齐射追加 2 枚追踪星弹，暴击返还蓝量并炸裂"),
    THUNDER_SAKURA_STORM("鸣神雷樱", "苦无穿透且每次暴击引爆雷樱落雷链"),
    DAWN_NOVA_BARRAGE("破晓星雨", "散射弹体命中炸裂为二次星芒破片"),
    CELESTIAL_COMET_FALL("彗星坠界", "投掷/回旋附加陨星引力漩涡与范围灼烧"),
    AKASHIC_PRISM_NOVA("阿卡西脉冲", "法弹命中叠加星印，3层引爆全向奥术新星"),
    VOID_SINGULARITY_ORB("虚空坍缩", "攻击牵引周围敌人并持续释放虚空电弧"),
    HEAVENLY_JUDGMENT_RAY("苍穹裁决", "射线/狙击贯穿全敌并施加圣光易伤+25%"),
    HYPERION_STARFIRE("超频耀斑", "暴击触发范围耀斑爆炸并瞬间回复 4 护盾"),
    ABYSSAL_ECLIPSE_REAP("永夜血食", "大范围挥斩回复生命与护盾，处决低血敌人"),
    TITAN_WORLD_BREAKER("灭世震域", "重击震碎敌方弹幕并触发双段裂地冲击波")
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
    val signatureTraitDesc: String = "",
    val signatureHeroId: String = "",
    val visualStyle: WeaponVisualStyle = WeaponVisualStyle(
        tintHex = colorHex,
        accentHex = 0xFFFFFFFF.toInt(),
        glowHex = colorHex,
        hueShiftDeg = 0f,
        ornament = when (baseRarity) {
            WeaponRarity.COMMON -> WeaponOrnamentKind.NONE
            WeaponRarity.RARE -> WeaponOrnamentKind.EDGE_SPARK
            WeaponRarity.EPIC -> WeaponOrnamentKind.RUNE_GLINT
            WeaponRarity.LEGENDARY -> WeaponOrnamentKind.GOLD_CROWN
            WeaponRarity.MYTHIC -> WeaponOrnamentKind.MYTHIC_RING
            WeaponRarity.SUPREME -> WeaponOrnamentKind.COSMIC_HALO
        },
        particleDensity = baseRarity.ordinal + 1
    ),
    val supremePassive: SupremeWeaponPassive? = null,
    val supremePassiveDesc: String = "",
    val bulletVisual: BulletVisualKind = BulletVisualKind.PLASMA_BOLT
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
    val rarity: WeaponRarity = template.baseRarity,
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

    val masteryCap: Int
        get() = rarity.masteryCap

    val stageDamageBonus: Float
        get() = if (upgradeLevel <= 15) {
            upgradeLevel * 0.24f
        } else {
            15 * 0.24f + (upgradeLevel - 15) * 0.08f
        }

    val stageFireRateBonus: Float
        get() = (upgradeLevel * 0.025f).coerceAtMost(0.35f)

    val stageCritRateBonus: Float
        get() = (upgradeLevel * 0.015f).coerceAtMost(0.22f)

    val effectiveDamage: Int
        get() {
            var mult = rarity.damageMult * (1f + stageDamageBonus)
            if (WeaponAffix.COLOSSAL in affixes) mult *= 1.18f
            return (template.baseDamage * mult).toInt().coerceAtLeast(1)
        }

    val effectiveFireInterval: Float
        get() {
            var interval = template.fireInterval / (1f + stageFireRateBonus)
            if (WeaponAffix.OVERCLOCK in affixes) interval *= 0.86f
            return interval.coerceAtLeast(0.085f)
        }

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
        probability >= 0.01f -> String.format(Locale.US, "%.1f%%", probability * 100f)
        probability >= 0.001f -> String.format(Locale.US, "%.2f%%", probability * 100f)
        else -> String.format(Locale.US, "%.3f%%", probability * 100f)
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
    val isGuaranteed: Boolean = false,
    val masteryCurrent: Int = 0,
    val masteryMax: Int = 3,
    val masteryGainOnFail: Int = 1,
    val stageDelta: Int = 0,
    val rarityGap: Int = 0,
    val resultTemplateId: String = ""
) {
    fun formattedTotalSuccess(): String = when {
        successChance >= 0.10f -> "${(successChance * 100f).roundToInt()}%"
        successChance >= 0.01f -> String.format(Locale.US, "%.1f%%", successChance * 100f)
        successChance >= 0.001f -> String.format(Locale.US, "%.2f%%", successChance * 100f)
        else -> String.format(Locale.US, "%.3f%%", successChance * 100f)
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

private data class FamilyNodeDef(
    val id: String,
    val name: String,
    val baseDamage: Int,
    val fireInterval: Float,
    val energyCost: Int,
    val projectileCount: Int,
    val spreadDeg: Float,
    val projectileSpeed: Float,
    val range: Float,
    val colorHex: Int,
    @DrawableRes val spriteRes: Int,
    val trajectory: WeaponTrajectory,
    val hueShiftDeg: Float,
    val accentHex: Int = 0xFFFFFFFF.toInt(),
    val signatureHeroId: String = "",
    val signatureTraitDesc: String = "",
    val supremePassive: SupremeWeaponPassive? = null,
    val bulletVisual: BulletVisualKind = BulletVisualKind.PLASMA_BOLT
)

object WeaponCatalog {
    private val rarityOrder = listOf(
        WeaponRarity.COMMON,
        WeaponRarity.RARE,
        WeaponRarity.EPIC,
        WeaponRarity.LEGENDARY,
        WeaponRarity.MYTHIC,
        WeaponRarity.SUPREME
    )

    private fun ornamentFor(rarity: WeaponRarity): WeaponOrnamentKind = when (rarity) {
        WeaponRarity.COMMON -> WeaponOrnamentKind.NONE
        WeaponRarity.RARE -> WeaponOrnamentKind.EDGE_SPARK
        WeaponRarity.EPIC -> WeaponOrnamentKind.RUNE_GLINT
        WeaponRarity.LEGENDARY -> WeaponOrnamentKind.GOLD_CROWN
        WeaponRarity.MYTHIC -> WeaponOrnamentKind.MYTHIC_RING
        WeaponRarity.SUPREME -> WeaponOrnamentKind.COSMIC_HALO
    }

    private fun buildFamily(
        type: WeaponType,
        c: List<FamilyNodeDef>,
        r: List<FamilyNodeDef>,
        e: List<FamilyNodeDef>,
        l: List<FamilyNodeDef>,
        m: List<FamilyNodeDef>,
        s: List<FamilyNodeDef>
    ): Pair<List<WeaponTemplate>, List<SynthesisRecipe>> {
        require(c.size == 5 && r.size == 4 && e.size == 3 && l.size == 3 && m.size == 3 && s.size == 2) {
            "Family ${type.name} must have 5C/4R/3E/3L/3M/2S = 20 weapons"
        }
        fun toTemplate(def: FamilyNodeDef, rarity: WeaponRarity): WeaponTemplate = WeaponTemplate(
            id = def.id,
            name = def.name,
            type = type,
            baseRarity = rarity,
            baseDamage = def.baseDamage,
            fireInterval = def.fireInterval,
            energyCost = def.energyCost,
            projectileCount = def.projectileCount,
            spreadDeg = def.spreadDeg,
            projectileSpeed = def.projectileSpeed,
            range = def.range,
            colorHex = def.colorHex,
            spriteRes = def.spriteRes,
            trajectory = def.trajectory,
            isSynthesizedOnly = rarity >= WeaponRarity.MYTHIC,
            signatureTraitDesc = def.signatureTraitDesc,
            signatureHeroId = def.signatureHeroId,
            visualStyle = WeaponVisualStyle(
                tintHex = def.colorHex,
                accentHex = def.accentHex,
                glowHex = if (rarity == WeaponRarity.SUPREME) 0xFFFFE066.toInt() else def.colorHex,
                hueShiftDeg = def.hueShiftDeg,
                ornament = ornamentFor(rarity),
                particleDensity = rarity.ordinal + 1
            ),
            supremePassive = def.supremePassive,
            supremePassiveDesc = def.supremePassive?.let { "【${it.title}】${it.shortDesc}" }.orEmpty(),
            bulletVisual = def.bulletVisual
        )
        val builtTemplates = buildList {
            c.forEach { add(toTemplate(it, WeaponRarity.COMMON)) }
            r.forEach { add(toTemplate(it, WeaponRarity.RARE)) }
            e.forEach { add(toTemplate(it, WeaponRarity.EPIC)) }
            l.forEach { add(toTemplate(it, WeaponRarity.LEGENDARY)) }
            m.forEach { add(toTemplate(it, WeaponRarity.MYTHIC)) }
            s.forEach { add(toTemplate(it, WeaponRarity.SUPREME)) }
        }
        // Strict inverted-tree deterministic crafting graph (15 recipes per family -> 90 total)
        val builtRecipes = listOf(
            SynthesisRecipe(c[0].id, c[1].id, r[0].id),
            SynthesisRecipe(c[1].id, c[2].id, r[1].id),
            SynthesisRecipe(c[2].id, c[3].id, r[2].id),
            SynthesisRecipe(c[3].id, c[4].id, r[3].id),

            SynthesisRecipe(r[0].id, r[1].id, e[0].id),
            SynthesisRecipe(r[1].id, r[2].id, e[1].id),
            SynthesisRecipe(r[2].id, r[3].id, e[2].id),

            SynthesisRecipe(e[0].id, e[1].id, l[0].id),
            SynthesisRecipe(e[1].id, e[2].id, l[1].id),
            SynthesisRecipe(e[0].id, e[2].id, l[2].id),

            SynthesisRecipe(l[0].id, l[1].id, m[0].id),
            SynthesisRecipe(l[1].id, l[2].id, m[1].id),
            SynthesisRecipe(l[0].id, l[2].id, m[2].id),

            SynthesisRecipe(m[0].id, m[1].id, s[0].id),
            SynthesisRecipe(m[1].id, m[2].id, s[1].id)
        )
        return builtTemplates to builtRecipes
    }

    private const val ICEYA_TRAIT = "【居合三连】连斩第3段瞬步居合，释出1.45×双交叉穿透霜蓝剑气并冰缓"
    private const val LUMINA_TRAIT = "【过热双膛】左右交替点射叠加攻速(最高+22%)，第6发轰出高爆追踪榴弹"
    private const val NOVA_TRAIT = "【天坠星陨】双螺旋星弹刻下星印，满3层降下无视掩体天坠星陨与紫雷链"
    private const val LILITH_TRAIT = "【回旋血镰】360°血环清弹并掷出穿透回旋巨镰往返双段收割，牵引敌群并吸血"
    private const val KUROHA_TRAIT = "【千鸟雷印】扇形齐射3枚穿透雷苦无叠雷印，满4层引爆千鸟雷莲并回复蓝量"
    private const val SERAPHINA_TRAIT = "【圣咏光矛】轻击穿透回复护盾，蓄满轰出2.15×贯穿审判光束并绽放圣光回响"

    private val bladeFamily = buildFamily(
        type = WeaponType.BLADE,
        c = listOf(
            FamilyNodeDef("wpn_pulse_katana", "苍蓝脉冲刃", 22, 0.30f, 0, 1, 8f, 640f, 340f, 0xFF00F0FF.toInt(), R.drawable.sprite_wpn_katana, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFF99F6FF.toInt(), "iceya", ICEYA_TRAIT, bulletVisual = BulletVisualKind.FROST_PETAL_WAVE),
            FamilyNodeDef("wpn_blade_c1", "霜钢短太刀", 21, 0.28f, 0, 1, 10f, 630f, 325f, 0xFF67E8F9.toInt(), R.drawable.sprite_wpn_blade_c1, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFFE0F2FE.toInt(), bulletVisual = BulletVisualKind.SWORD_WAVE),
            FamilyNodeDef("wpn_blade_c2", "赤铁斩刀", 25, 0.33f, 0, 1, 12f, 620f, 330f, 0xFFFB7185.toInt(), R.drawable.sprite_wpn_blade_c2, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFFFDA4AF.toInt(), bulletVisual = BulletVisualKind.FLAME_CRESCENT),
            FamilyNodeDef("wpn_blade_c3", "翠岚长剑", 23, 0.31f, 0, 1, 10f, 640f, 350f, 0xFF34D399.toInt(), R.drawable.sprite_wpn_blade_c3, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFFA7F3D0.toInt(), bulletVisual = BulletVisualKind.SWORD_WAVE),
            FamilyNodeDef("wpn_blade_c4", "铁骨大太刀", 27, 0.37f, 0, 1, 14f, 580f, 355f, 0xFF94A3B8.toInt(), R.drawable.sprite_wpn_blade_c4, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFFE2E8F0.toInt(), bulletVisual = BulletVisualKind.REAPER_SCYTHE_DISC)
        ),
        r = listOf(
            FamilyNodeDef("wpn_blade_r0", "冰脉居合刃", 25, 0.29f, 2, 1, 10f, 670f, 360f, 0xFF38BDF8.toInt(), R.drawable.sprite_wpn_blade_r0, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFFBAE6FD.toInt(), "iceya", ICEYA_TRAIT, bulletVisual = BulletVisualKind.FROST_PETAL_WAVE),
            FamilyNodeDef("wpn_thermal_blade", "炽焰太刀", 27, 0.30f, 3, 1, 12f, 660f, 360f, 0xFFFF7A45.toInt(), R.drawable.sprite_wpn_flameblade, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFFFFD166.toInt(), bulletVisual = BulletVisualKind.FLAME_CRESCENT),
            FamilyNodeDef("wpn_blade_r2", "青锋风灵剑", 24, 0.26f, 2, 1, 12f, 700f, 375f, 0xFF2EE59D.toInt(), R.drawable.sprite_wpn_blade_r2, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFFA7F3D0.toInt(), bulletVisual = BulletVisualKind.FROST_PETAL_WAVE),
            FamilyNodeDef("wpn_blade_r3", "暮铁断岳刃", 31, 0.35f, 3, 1, 16f, 620f, 370f, 0xFFF59E0B.toInt(), R.drawable.sprite_wpn_blade_r3, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFFFDE68A.toInt(), bulletVisual = BulletVisualKind.SHOCKWAVE_FIST_HAMMER)
        ),
        e = listOf(
            FamilyNodeDef("wpn_blade_e0", "霜炎双律刃", 29, 0.27f, 3, 2, 18f, 710f, 390f, 0xFF22D3EE.toInt(), R.drawable.sprite_wpn_blade_e0, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFFFF9F43.toInt(), "iceya", ICEYA_TRAIT, bulletVisual = BulletVisualKind.CROSS_SLASH_X),
            FamilyNodeDef("wpn_blood_greatsword", "血月大剑", 35, 0.44f, 4, 2, 24f, 600f, 365f, 0xFFFF2E63.toInt(), R.drawable.sprite_wpn_greatsword, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFFFFB4C8.toInt(), bulletVisual = BulletVisualKind.FLAME_CRESCENT),
            FamilyNodeDef("wpn_blade_e2", "翠星流光斩", 28, 0.26f, 4, 2, 16f, 740f, 405f, 0xFF10B981.toInt(), R.drawable.sprite_wpn_blade_e2, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFF67E8F9.toInt(), bulletVisual = BulletVisualKind.FROST_PETAL_WAVE)
        ),
        l = listOf(
            FamilyNodeDef("wpn_blade_l0", "极霜断空刀", 34, 0.25f, 4, 2, 18f, 760f, 425f, 0xFF0EA5E9.toInt(), R.drawable.sprite_wpn_blade_l0, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFFE0F7FF.toInt(), "iceya", ICEYA_TRAIT, bulletVisual = BulletVisualKind.FROST_PETAL_WAVE),
            FamilyNodeDef("wpn_blade_l1", "绯皇破阵剑", 40, 0.36f, 5, 2, 24f, 690f, 415f, 0xFFF43F5E.toInt(), R.drawable.sprite_wpn_blade_l1, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFFFFE066.toInt(), bulletVisual = BulletVisualKind.CROSS_SLASH_X),
            FamilyNodeDef("wpn_blade_l2", "时计裂影刃", 32, 0.24f, 5, 2, 14f, 790f, 435f, 0xFFA855F7.toInt(), R.drawable.sprite_wpn_blade_l2, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFFE9D5FF.toInt(), bulletVisual = BulletVisualKind.CROSS_SLASH_X)
        ),
        m = listOf(
            FamilyNodeDef("wpn_mythic_twin_icey", "双生幻刃", 38, 0.22f, 4, 2, 16f, 820f, 460f, 0xFF00F0FF.toInt(), R.drawable.sprite_wpn_mythic_twin_icey, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFFFFFFFF.toInt(), "iceya", ICEYA_TRAIT, bulletVisual = BulletVisualKind.CROSS_SLASH_X),
            FamilyNodeDef("wpn_blade_m1", "血穹斩神剑", 44, 0.28f, 5, 2, 22f, 760f, 450f, 0xFFFF2E63.toInt(), R.drawable.sprite_wpn_blade_m1, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFFFFD166.toInt(), bulletVisual = BulletVisualKind.FLAME_CRESCENT),
            FamilyNodeDef("wpn_blade_m2", "星澜时砂刃", 36, 0.21f, 5, 3, 22f, 840f, 470f, 0xFFC084FC.toInt(), R.drawable.sprite_wpn_blade_m2, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFF67E8F9.toInt(), bulletVisual = BulletVisualKind.CELESTIAL_GLYPH_RING)
        ),
        s = listOf(
            FamilyNodeDef("wpn_blade_s0", "太初·断界苍星刃", 46, 0.20f, 5, 3, 20f, 880f, 500f, 0xFF67E8F9.toInt(), R.drawable.sprite_wpn_blade_s0, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFFFFE066.toInt(), "iceya", ICEYA_TRAIT, SupremeWeaponPassive.DIMENSIONAL_RIFT_SLASH, BulletVisualKind.SUPREME_PRISM_BLADE),
            FamilyNodeDef("wpn_blade_s1", "太初·时序天羽剑", 49, 0.22f, 6, 3, 24f, 860f, 510f, 0xFFE879F9.toInt(), R.drawable.sprite_wpn_blade_s1, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFFFFE066.toInt(), supremePassive = SupremeWeaponPassive.CHRONO_MIRAGE_BLADE, bulletVisual = BulletVisualKind.CROSS_SLASH_X)
        )
    )

    private val pistolFamily = buildFamily(
        type = WeaponType.PISTOL,
        c = listOf(
            FamilyNodeDef("wpn_crimson_pistols", "绯红双枪", 10, 0.28f, 4, 2, 14f, 740f, 500f, 0xFFFF4D6D.toInt(), R.drawable.sprite_wpn_pistol, WeaponTrajectory.STRAIGHT_RAPID, 0f, 0xFFFFD166.toInt(), "lumina", LUMINA_TRAIT, bulletVisual = BulletVisualKind.TWIN_HELIX_DART),
            FamilyNodeDef("wpn_pistol_c1", "银弹左轮", 17, 0.34f, 4, 1, 6f, 780f, 520f, 0xFF94A3B8.toInt(), R.drawable.sprite_wpn_pistol_c1, WeaponTrajectory.STRAIGHT_RAPID, 0f, 0xFFE2E8F0.toInt(), bulletVisual = BulletVisualKind.REVOLVER_SLUG),
            FamilyNodeDef("wpn_pistol_c2", "脉冲冲锋铳", 9, 0.17f, 3, 1, 16f, 760f, 480f, 0xFF38BDF8.toInt(), R.drawable.sprite_wpn_pistol_c2, WeaponTrajectory.STRAIGHT_RAPID, 0f, 0xFFBAE6FD.toInt(), bulletVisual = BulletVisualKind.NEEDLE_BURST),
            FamilyNodeDef("wpn_pistol_c3", "青叶飞镖袋", 11, 0.28f, 3, 2, 20f, 760f, 510f, 0xFF34D399.toInt(), R.drawable.sprite_wpn_pistol_c3, WeaponTrajectory.HOMING_SEEKER, 0f, 0xFFA7F3D0.toInt(), bulletVisual = BulletVisualKind.KUNAI_BLADE),
            FamilyNodeDef("wpn_thunder_kunai", "雷樱苦无扇", 10, 0.30f, 3, 3, 24f, 800f, 520f, 0xFFC084FC.toInt(), R.drawable.sprite_wpn_kunai, WeaponTrajectory.SPREAD_FAN, 0f, 0xFFF5D0FE.toInt(), "kuroha", KUROHA_TRAIT, bulletVisual = BulletVisualKind.KUNAI_BLADE)
        ),
        r = listOf(
            FamilyNodeDef("wpn_pistol_r0", "赤焰连发枪", 12, 0.25f, 4, 2, 12f, 780f, 525f, 0xFFFF7A45.toInt(), R.drawable.sprite_wpn_pistol_r0, WeaponTrajectory.STRAIGHT_RAPID, 0f, 0xFFFDE68A.toInt(), "lumina", LUMINA_TRAIT, bulletVisual = BulletVisualKind.TWIN_HELIX_DART),
            FamilyNodeDef("wpn_void_smg", "虚空冲锋枪", 10, 0.145f, 3, 1, 16f, 820f, 510f, 0xFFC084FC.toInt(), R.drawable.sprite_wpn_smg, WeaponTrajectory.STRAIGHT_RAPID, 0f, 0xFFE9D5FF.toInt(), bulletVisual = BulletVisualKind.NEEDLE_BURST),
            FamilyNodeDef("wpn_shadow_shuriken", "影刃手里剑", 13, 0.28f, 5, 2, 22f, 760f, 540f, 0xFF22D3EE.toInt(), R.drawable.sprite_wpn_shuriken, WeaponTrajectory.HOMING_SEEKER, 0f, 0xFFCFFAFE.toInt(), bulletVisual = BulletVisualKind.SHURIKEN_STAR),
            FamilyNodeDef("wpn_pistol_r3", "紫电忍羽苦无", 12, 0.28f, 4, 3, 24f, 830f, 540f, 0xFFA855F7.toInt(), R.drawable.sprite_wpn_pistol_r3, WeaponTrajectory.SPREAD_FAN, 0f, 0xFF67E8F9.toInt(), "kuroha", KUROHA_TRAIT, bulletVisual = BulletVisualKind.KUNAI_BLADE)
        ),
        e = listOf(
            FamilyNodeDef("wpn_pistol_e0", "烈星双联铳", 14, 0.23f, 5, 2, 12f, 830f, 560f, 0xFFF43F5E.toInt(), R.drawable.sprite_wpn_pistol_e0, WeaponTrajectory.STRAIGHT_RAPID, 0f, 0xFF00F0FF.toInt(), "lumina", LUMINA_TRAIT, bulletVisual = BulletVisualKind.TWIN_HELIX_DART),
            FamilyNodeDef("wpn_starlight_crossbow", "星辉连弩", 16, 0.28f, 5, 2, 10f, 880f, 620f, 0xFFE879F9.toInt(), R.drawable.sprite_wpn_crossbow, WeaponTrajectory.STRAIGHT_RAPID, 0f, 0xFFFCE7F3.toInt(), bulletVisual = BulletVisualKind.BROADHEAD_BOLT),
            FamilyNodeDef("wpn_pistol_e2", "雷樱幻影扇", 14, 0.26f, 4, 3, 26f, 860f, 570f, 0xFFD946EF.toInt(), R.drawable.sprite_wpn_pistol_e2, WeaponTrajectory.SPREAD_FAN, 0f, 0xFFFDE68A.toInt(), "kuroha", KUROHA_TRAIT, bulletVisual = BulletVisualKind.SAKURA_FAN_NEEDLE)
        ),
        l = listOf(
            FamilyNodeDef("wpn_pistol_l0", "炽阳双子炮", 17, 0.21f, 5, 3, 16f, 880f, 595f, 0xFFFFB830.toInt(), R.drawable.sprite_wpn_pistol_l0, WeaponTrajectory.STRAIGHT_RAPID, 0f, 0xFFFF4D6D.toInt(), "lumina", LUMINA_TRAIT, bulletVisual = BulletVisualKind.REVOLVER_SLUG),
            FamilyNodeDef("wpn_pistol_l1", "星涡追猎弩", 18, 0.25f, 6, 3, 18f, 900f, 640f, 0xFF818CF8.toInt(), R.drawable.sprite_wpn_pistol_l1, WeaponTrajectory.HOMING_SEEKER, 0f, 0xFF67E8F9.toInt(), bulletVisual = BulletVisualKind.BROADHEAD_BOLT),
            FamilyNodeDef("wpn_pistol_l2", "千鸟雷纹刃", 16, 0.24f, 5, 4, 28f, 900f, 595f, 0xFFC084FC.toInt(), R.drawable.sprite_wpn_pistol_l2, WeaponTrajectory.SPREAD_FAN, 0f, 0xFF38BDF8.toInt(), "kuroha", KUROHA_TRAIT, bulletVisual = BulletVisualKind.SHURIKEN_STAR)
        ),
        m = listOf(
            FamilyNodeDef("wpn_pistol_m0", "穹顶暴风双铳", 20, 0.19f, 6, 3, 16f, 940f, 630f, 0xFFFF4D6D.toInt(), R.drawable.sprite_wpn_pistol_m0, WeaponTrajectory.STRAIGHT_RAPID, 0f, 0xFFFFE066.toInt(), "lumina", LUMINA_TRAIT, bulletVisual = BulletVisualKind.NEEDLE_BURST),
            FamilyNodeDef("wpn_pistol_m1", "幻影星界连弩", 21, 0.22f, 6, 3, 20f, 960f, 660f, 0xFF38BDF8.toInt(), R.drawable.sprite_wpn_pistol_m1, WeaponTrajectory.HOMING_SEEKER, 0f, 0xFFE879F9.toInt(), bulletVisual = BulletVisualKind.CRYSTAL_ARROW),
            FamilyNodeDef("wpn_pistol_m2", "鸣神十文字扇", 18, 0.22f, 5, 4, 30f, 940f, 620f, 0xFFE879F9.toInt(), R.drawable.sprite_wpn_pistol_m2, WeaponTrajectory.SPREAD_FAN, 0f, 0xFFFFE066.toInt(), "kuroha", KUROHA_TRAIT, bulletVisual = BulletVisualKind.SAKURA_FAN_NEEDLE)
        ),
        s = listOf(
            FamilyNodeDef("wpn_pistol_s0", "太初·星穹终律双枪", 24, 0.17f, 6, 4, 18f, 980f, 660f, 0xFFFF5E8A.toInt(), R.drawable.sprite_wpn_pistol_s0, WeaponTrajectory.STRAIGHT_RAPID, 0f, 0xFFFFE066.toInt(), "lumina", LUMINA_TRAIT, SupremeWeaponPassive.INFINITE_NOVA_VOLLEY, BulletVisualKind.TWIN_HELIX_DART),
            FamilyNodeDef("wpn_pistol_s1", "太初·鸣神雷樱神扇", 22, 0.20f, 5, 5, 34f, 980f, 645f, 0xFFC084FC.toInt(), R.drawable.sprite_wpn_pistol_s1, WeaponTrajectory.SPREAD_FAN, 0f, 0xFFFFE066.toInt(), "kuroha", KUROHA_TRAIT, SupremeWeaponPassive.THUNDER_SAKURA_STORM, BulletVisualKind.SAKURA_FAN_NEEDLE)
        )
    )

    private val shotgunFamily = buildFamily(
        type = WeaponType.SHOTGUN,
        c = listOf(
            FamilyNodeDef("wpn_shotgun_c0", "木纹短猎弓", 9, 0.56f, 6, 3, 28f, 620f, 440f, 0xFFF59E0B.toInt(), R.drawable.sprite_wpn_shotgun_c0, WeaponTrajectory.SPREAD_FAN, 0f, 0xFFFDE68A.toInt(), bulletVisual = BulletVisualKind.BROADHEAD_BOLT),
            FamilyNodeDef("wpn_shotgun_c1", "锈铁霰弹筒", 8, 0.60f, 7, 4, 34f, 580f, 400f, 0xFFFB923C.toInt(), R.drawable.sprite_wpn_shotgun_c1, WeaponTrajectory.SPREAD_FAN, 0f, 0xFFFFEDD5.toInt(), bulletVisual = BulletVisualKind.BUCKSHOT_PELLET),
            FamilyNodeDef("wpn_shotgun_c2", "双环铁轮刃", 14, 0.48f, 5, 2, 22f, 580f, 470f, 0xFF94A3B8.toInt(), R.drawable.sprite_wpn_shotgun_c2, WeaponTrajectory.CURVED_WAVE, 0f, 0xFFCBD5E1.toInt(), bulletVisual = BulletVisualKind.NEON_CHAKRAM),
            FamilyNodeDef("wpn_shotgun_c3", "火药小投筒", 28, 0.72f, 8, 1, 0f, 520f, 500f, 0xFFEF4444.toInt(), R.drawable.sprite_wpn_shotgun_c3, WeaponTrajectory.LOB_THROW, 0f, 0xFFFCA5A5.toInt(), bulletVisual = BulletVisualKind.MORTAR_SHELL),
            FamilyNodeDef("wpn_shotgun_c4", "青藤猎弩", 10, 0.50f, 6, 3, 24f, 660f, 460f, 0xFF34D399.toInt(), R.drawable.sprite_wpn_shotgun_c4, WeaponTrajectory.SPREAD_FAN, 0f, 0xFFA7F3D0.toInt(), bulletVisual = BulletVisualKind.BROADHEAD_BOLT)
        ),
        r = listOf(
            FamilyNodeDef("wpn_frost_shotgun", "霜蓝晶弓", 9, 0.52f, 8, 5, 34f, 680f, 460f, 0xFF67E8F9.toInt(), R.drawable.sprite_wpn_bow, WeaponTrajectory.SPREAD_FAN, 0f, 0xFFE0F2FE.toInt(), bulletVisual = BulletVisualKind.CRYSTAL_ARROW),
            FamilyNodeDef("wpn_blast_shotgun", "爆裂迫击炮", 32, 0.62f, 9, 1, 0f, 560f, 540f, 0xFFFF9F43.toInt(), R.drawable.sprite_wpn_shotgun, WeaponTrajectory.LOB_THROW, 0f, 0xFFFDE68A.toInt(), bulletVisual = BulletVisualKind.MORTAR_SHELL),
            FamilyNodeDef("wpn_shotgun_r2", "流火回旋轮", 17, 0.44f, 6, 2, 24f, 620f, 500f, 0xFFF97316.toInt(), R.drawable.sprite_wpn_shotgun_r2, WeaponTrajectory.CURVED_WAVE, 0f, 0xFFFDBA74.toInt(), bulletVisual = BulletVisualKind.SOLAR_SAW_WHEEL),
            FamilyNodeDef("wpn_shotgun_r3", "雷云轰击筒", 34, 0.64f, 10, 1, 0f, 580f, 560f, 0xFF38BDF8.toInt(), R.drawable.sprite_wpn_shotgun_r3, WeaponTrajectory.LOB_THROW, 0f, 0xFFBAE6FD.toInt(), bulletVisual = BulletVisualKind.MORTAR_SHELL)
        ),
        e = listOf(
            FamilyNodeDef("wpn_neon_chakram", "霓虹回旋轮", 18, 0.40f, 7, 2, 24f, 640f, 520f, 0xFF2EE59D.toInt(), R.drawable.sprite_wpn_chakram, WeaponTrajectory.CURVED_WAVE, 0f, 0xFF67E8F9.toInt(), bulletVisual = BulletVisualKind.NEON_CHAKRAM),
            FamilyNodeDef("wpn_shotgun_e1", "炽冰双弦弓", 12, 0.42f, 8, 5, 32f, 740f, 530f, 0xFF38BDF8.toInt(), R.drawable.sprite_wpn_shotgun_e1, WeaponTrajectory.SPREAD_FAN, 0f, 0xFFFF7A45.toInt(), bulletVisual = BulletVisualKind.CRYSTAL_ARROW),
            FamilyNodeDef("wpn_shotgun_e2", "星火集束炮", 38, 0.58f, 10, 2, 14f, 620f, 580f, 0xFFE879F9.toInt(), R.drawable.sprite_wpn_shotgun_e2, WeaponTrajectory.LOB_THROW, 0f, 0xFFF5D0FE.toInt(), bulletVisual = BulletVisualKind.METEOR_COMET)
        ),
        l = listOf(
            FamilyNodeDef("wpn_shotgun_l0", "极光暴风弓", 14, 0.36f, 8, 6, 36f, 790f, 550f, 0xFF00F0FF.toInt(), R.drawable.sprite_wpn_shotgun_l0, WeaponTrajectory.SPREAD_FAN, 0f, 0xFFE0F7FF.toInt(), bulletVisual = BulletVisualKind.CRYSTAL_ARROW),
            FamilyNodeDef("wpn_shotgun_l1", "日冕碎星轮", 22, 0.36f, 7, 3, 28f, 690f, 560f, 0xFFFFB830.toInt(), R.drawable.sprite_wpn_shotgun_l1, WeaponTrajectory.CURVED_WAVE, 0f, 0xFFFF7A45.toInt(), bulletVisual = BulletVisualKind.SOLAR_SAW_WHEEL),
            FamilyNodeDef("wpn_shotgun_l2", "苍雷天陨炮", 44, 0.52f, 11, 2, 16f, 660f, 610f, 0xFF818CF8.toInt(), R.drawable.sprite_wpn_shotgun_l2, WeaponTrajectory.LOB_THROW, 0f, 0xFF67E8F9.toInt(), bulletVisual = BulletVisualKind.METEOR_COMET)
        ),
        m = listOf(
            FamilyNodeDef("wpn_mythic_frost_storm", "极寒弹幕风暴", 16, 0.26f, 8, 6, 34f, 840f, 560f, 0xFF67E8F9.toInt(), R.drawable.sprite_wpn_mythic_frost_storm, WeaponTrajectory.SPREAD_FAN, 0f, 0xFFFFFFFF.toInt(), bulletVisual = BulletVisualKind.BUCKSHOT_PELLET),
            FamilyNodeDef("wpn_shotgun_m1", "星环双曜轮", 26, 0.30f, 8, 3, 30f, 740f, 590f, 0xFFF59E0B.toInt(), R.drawable.sprite_wpn_shotgun_m1, WeaponTrajectory.CURVED_WAVE, 0f, 0xFF00F0FF.toInt(), bulletVisual = BulletVisualKind.CELESTIAL_GLYPH_RING),
            FamilyNodeDef("wpn_shotgun_m2", "灭星彗雨炮", 48, 0.46f, 12, 2, 18f, 700f, 640f, 0xFFFF2E63.toInt(), R.drawable.sprite_wpn_shotgun_m2, WeaponTrajectory.LOB_THROW, 0f, 0xFFFFE066.toInt(), bulletVisual = BulletVisualKind.METEOR_COMET)
        ),
        s = listOf(
            FamilyNodeDef("wpn_shotgun_s0", "太初·寰宇破晓星弓", 19, 0.24f, 9, 7, 38f, 880f, 600f, 0xFF67E8F9.toInt(), R.drawable.sprite_wpn_shotgun_s0, WeaponTrajectory.SPREAD_FAN, 0f, 0xFFFFE066.toInt(), supremePassive = SupremeWeaponPassive.DAWN_NOVA_BARRAGE, bulletVisual = BulletVisualKind.CRYSTAL_ARROW),
            FamilyNodeDef("wpn_shotgun_s1", "太初·群星陨灭日轮", 32, 0.28f, 9, 4, 32f, 780f, 630f, 0xFFFF9F43.toInt(), R.drawable.sprite_wpn_shotgun_s1, WeaponTrajectory.CURVED_WAVE, 0f, 0xFFFFE066.toInt(), supremePassive = SupremeWeaponPassive.CELESTIAL_COMET_FALL, bulletVisual = BulletVisualKind.SOLAR_SAW_WHEEL)
        )
    )

    private val staffFamily = buildFamily(
        type = WeaponType.STAFF,
        c = listOf(
            FamilyNodeDef("wpn_astral_staff", "星陨法杖", 15, 0.42f, 6, 2, 22f, 560f, 560f, 0xFFB366FF.toInt(), R.drawable.sprite_wpn_staff, WeaponTrajectory.CURVED_WAVE, 0f, 0xFFE9D5FF.toInt(), "nova", NOVA_TRAIT, bulletVisual = BulletVisualKind.ARCANE_STAR),
            FamilyNodeDef("wpn_staff_c1", "微光橡木杖", 16, 0.46f, 6, 1, 10f, 580f, 540f, 0xFF67E8F9.toInt(), R.drawable.sprite_wpn_staff_c1, WeaponTrajectory.HOMING_SEEKER, 0f, 0xFFCFFAFE.toInt(), bulletVisual = BulletVisualKind.CRYSTAL_ORB),
            FamilyNodeDef("wpn_staff_c2", "见习符文书", 14, 0.40f, 6, 2, 26f, 560f, 530f, 0xFF34D399.toInt(), R.drawable.sprite_wpn_staff_c2, WeaponTrajectory.HOMING_SEEKER, 0f, 0xFFA7F3D0.toInt(), bulletVisual = BulletVisualKind.RUNE_SIGIL_HEX),
            FamilyNodeDef("wpn_staff_c3", "海潮短戟", 18, 0.44f, 6, 2, 16f, 620f, 550f, 0xFF38BDF8.toInt(), R.drawable.sprite_wpn_staff_c3, WeaponTrajectory.CURVED_WAVE, 0f, 0xFFBAE6FD.toInt(), bulletVisual = BulletVisualKind.LIGHTNING_SPEAR),
            FamilyNodeDef("wpn_staff_c4", "火种提灯杖", 19, 0.48f, 7, 2, 20f, 560f, 545f, 0xFFFF7A45.toInt(), R.drawable.sprite_wpn_staff_c4, WeaponTrajectory.LOB_THROW, 0f, 0xFFFDE68A.toInt(), bulletVisual = BulletVisualKind.SPIRIT_LANTERN_FLAME)
        ),
        r = listOf(
            FamilyNodeDef("wpn_staff_r0", "星夜双纹杖", 18, 0.40f, 7, 2, 22f, 600f, 580f, 0xFFC084FC.toInt(), R.drawable.sprite_wpn_staff_r0, WeaponTrajectory.CURVED_WAVE, 0f, 0xFF00F0FF.toInt(), "nova", NOVA_TRAIT, bulletVisual = BulletVisualKind.ARCANE_STAR),
            FamilyNodeDef("wpn_thunder_scepter", "雷霆三叉戟", 19, 0.38f, 7, 2, 14f, 680f, 580f, 0xFF38BDF8.toInt(), R.drawable.sprite_wpn_trident, WeaponTrajectory.CURVED_WAVE, 0f, 0xFFBAE6FD.toInt(), bulletVisual = BulletVisualKind.LIGHTNING_SPEAR),
            FamilyNodeDef("wpn_staff_r2", "翡翠唤星典", 16, 0.36f, 7, 3, 28f, 600f, 575f, 0xFF2EE59D.toInt(), R.drawable.sprite_wpn_staff_r2, WeaponTrajectory.HOMING_SEEKER, 0f, 0xFFA7F3D0.toInt(), bulletVisual = BulletVisualKind.RUNE_SIGIL_HEX),
            FamilyNodeDef("wpn_staff_r3", "赤晶陨石杖", 22, 0.42f, 8, 2, 20f, 610f, 590f, 0xFFF97316.toInt(), R.drawable.sprite_wpn_staff_r3, WeaponTrajectory.LOB_THROW, 0f, 0xFFFED7AA.toInt(), bulletVisual = BulletVisualKind.METEOR_COMET)
        ),
        e = listOf(
            FamilyNodeDef("wpn_staff_e0", "紫穹星轨杖", 22, 0.35f, 8, 3, 26f, 650f, 610f, 0xFFA855F7.toInt(), R.drawable.sprite_wpn_staff_e0, WeaponTrajectory.CURVED_WAVE, 0f, 0xFFF5D0FE.toInt(), "nova", NOVA_TRAIT, bulletVisual = BulletVisualKind.CELESTIAL_GLYPH_RING),
            FamilyNodeDef("wpn_staff_e1", "风暴唤雷戟", 23, 0.34f, 8, 3, 20f, 720f, 620f, 0xFF0EA5E9.toInt(), R.drawable.sprite_wpn_staff_e1, WeaponTrajectory.CURVED_WAVE, 0f, 0xFF67E8F9.toInt(), bulletVisual = BulletVisualKind.LIGHTNING_SPEAR),
            FamilyNodeDef("wpn_staff_e2", "霓虹秘法典", 19, 0.32f, 9, 3, 30f, 660f, 615f, 0xFFE879F9.toInt(), R.drawable.sprite_wpn_staff_e2, WeaponTrajectory.HOMING_SEEKER, 0f, 0xFFFCE7F3.toInt(), bulletVisual = BulletVisualKind.RUNE_SIGIL_HEX)
        ),
        l = listOf(
            FamilyNodeDef("wpn_staff_l0", "银河咏星杖", 26, 0.32f, 9, 3, 30f, 690f, 635f, 0xFF9333EA.toInt(), R.drawable.sprite_wpn_staff_l0, WeaponTrajectory.HOMING_SEEKER, 0f, 0xFF00F0FF.toInt(), "nova", NOVA_TRAIT, bulletVisual = BulletVisualKind.CELESTIAL_GLYPH_RING),
            FamilyNodeDef("wpn_staff_l1", "沧溟怒雷戟", 28, 0.31f, 9, 3, 24f, 760f, 645f, 0xFF22D3EE.toInt(), R.drawable.sprite_wpn_staff_l1, WeaponTrajectory.CURVED_WAVE, 0f, 0xFFFFE066.toInt(), bulletVisual = BulletVisualKind.LIGHTNING_SPEAR),
            FamilyNodeDef("wpn_staff_l2", "虚无禁咒书", 24, 0.30f, 10, 4, 34f, 690f, 635f, 0xFFD946EF.toInt(), R.drawable.sprite_wpn_staff_l2, WeaponTrajectory.HOMING_SEEKER, 0f, 0xFFC084FC.toInt(), bulletVisual = BulletVisualKind.VOID_SINGULARITY_CORE)
        ),
        m = listOf(
            FamilyNodeDef("wpn_mythic_spire_tome", "尖塔灭世星书", 30, 0.28f, 10, 4, 38f, 720f, 650f, 0xFFB366FF.toInt(), R.drawable.sprite_wpn_grimoire, WeaponTrajectory.HOMING_SEEKER, 0f, 0xFFFFE066.toInt(), "nova", NOVA_TRAIT, bulletVisual = BulletVisualKind.RUNE_SIGIL_HEX),
            FamilyNodeDef("wpn_staff_m1", "星海权杖", 32, 0.27f, 10, 4, 30f, 780f, 665f, 0xFF38BDF8.toInt(), R.drawable.sprite_wpn_staff_m1, WeaponTrajectory.CURVED_WAVE, 0f, 0xFFFFFFFF.toInt(), bulletVisual = BulletVisualKind.CELESTIAL_GLYPH_RING),
            FamilyNodeDef("wpn_staff_m2", "奇点渊狱书", 31, 0.29f, 11, 4, 36f, 740f, 655f, 0xFFE879F9.toInt(), R.drawable.sprite_wpn_staff_m2, WeaponTrajectory.HOMING_SEEKER, 0f, 0xFF67E8F9.toInt(), bulletVisual = BulletVisualKind.VOID_SINGULARITY_CORE)
        ),
        s = listOf(
            FamilyNodeDef("wpn_staff_s0", "太初·阿卡西创世典", 36, 0.25f, 10, 5, 38f, 800f, 690f, 0xFFC084FC.toInt(), R.drawable.sprite_wpn_staff_s0, WeaponTrajectory.HOMING_SEEKER, 0f, 0xFFFFE066.toInt(), "nova", NOVA_TRAIT, SupremeWeaponPassive.AKASHIC_PRISM_NOVA, BulletVisualKind.CELESTIAL_GLYPH_RING),
            FamilyNodeDef("wpn_staff_s1", "太初·永劫奇点神杖", 39, 0.27f, 11, 4, 34f, 820f, 700f, 0xFF38BDF8.toInt(), R.drawable.sprite_wpn_staff_s1, WeaponTrajectory.CURVED_WAVE, 0f, 0xFFFFE066.toInt(), supremePassive = SupremeWeaponPassive.VOID_SINGULARITY_ORB, bulletVisual = BulletVisualKind.VOID_SINGULARITY_CORE)
        )
    )

    private val laserFamily = buildFamily(
        type = WeaponType.LASER,
        c = listOf(
            FamilyNodeDef("wpn_seraph_harp_lance", "圣咏光矛琴", 26, 0.44f, 6, 1, 0f, 1140f, 760f, 0xFFFFD166.toInt(), R.drawable.sprite_wpn_harp_lance, WeaponTrajectory.CHARGE_BEAM, 0f, 0xFFFFF5CC.toInt(), "seraphina", SERAPHINA_TRAIT, bulletVisual = BulletVisualKind.HARP_NOTE_LANCE),
            FamilyNodeDef("wpn_laser_c1", "黄铜光学枪", 28, 0.54f, 8, 1, 0f, 1080f, 720f, 0xFFF59E0B.toInt(), R.drawable.sprite_wpn_laser_c1, WeaponTrajectory.CHARGE_BEAM, 0f, 0xFFFDE68A.toInt(), bulletVisual = BulletVisualKind.PRISM_DIAMOND_BEAM),
            FamilyNodeDef("wpn_laser_c2", "旧式磁轨步枪", 30, 0.58f, 9, 1, 0f, 1120f, 740f, 0xFF94A3B8.toInt(), R.drawable.sprite_wpn_laser_c2, WeaponTrajectory.CHARGE_BEAM, 0f, 0xFFE2E8F0.toInt(), bulletVisual = BulletVisualKind.RAIL_LANCE),
            FamilyNodeDef("wpn_laser_c3", "炽红脉冲炮", 26, 0.56f, 9, 1, 0f, 600f, 580f, 0xFFFB7185.toInt(), R.drawable.sprite_wpn_laser_c3, WeaponTrajectory.LOB_THROW, 0f, 0xFFFDA4AF.toInt(), bulletVisual = BulletVisualKind.MORTAR_SHELL),
            FamilyNodeDef("wpn_laser_c4", "青晶聚焦矛", 29, 0.52f, 8, 1, 0f, 1140f, 760f, 0xFF67E8F9.toInt(), R.drawable.sprite_wpn_laser_c4, WeaponTrajectory.CHARGE_BEAM, 0f, 0xFFCFFAFE.toInt(), bulletVisual = BulletVisualKind.PRISM_DIAMOND_BEAM)
        ),
        r = listOf(
            FamilyNodeDef("wpn_laser_r0", "晨曦咏唱矛", 33, 0.44f, 8, 1, 0f, 1180f, 780f, 0xFFFFD166.toInt(), R.drawable.sprite_wpn_laser_r0, WeaponTrajectory.CHARGE_BEAM, 0f, 0xFF67E8F9.toInt(), "seraphina", SERAPHINA_TRAIT, bulletVisual = BulletVisualKind.HARP_NOTE_LANCE),
            FamilyNodeDef("wpn_laser_r1", "霓虹离子炮", 38, 0.54f, 10, 1, 0f, 1160f, 770f, 0xFF22D3EE.toInt(), R.drawable.sprite_wpn_laser_r1, WeaponTrajectory.CHARGE_BEAM, 0f, 0xFFE0F7FF.toInt(), bulletVisual = BulletVisualKind.RAIL_LANCE),
            FamilyNodeDef("wpn_laser_r2", "苍鹰穿甲狙", 46, 0.64f, 11, 1, 0f, 1280f, 840f, 0xFF38BDF8.toInt(), R.drawable.sprite_wpn_laser_r2, WeaponTrajectory.CHARGE_BEAM, 0f, 0xFFBAE6FD.toInt(), bulletVisual = BulletVisualKind.SNIPER_AP_NEEDLE),
            FamilyNodeDef("wpn_laser_r3", "焰星炮击筒", 40, 0.60f, 11, 1, 0f, 600f, 600f, 0xFFF97316.toInt(), R.drawable.sprite_wpn_laser_r3, WeaponTrajectory.LOB_THROW, 0f, 0xFFFDE68A.toInt(), bulletVisual = BulletVisualKind.METEOR_COMET)
        ),
        e = listOf(
            FamilyNodeDef("wpn_laser_e0", "圣辉共振矛", 42, 0.42f, 9, 1, 0f, 1220f, 810f, 0xFFFFC857.toInt(), R.drawable.sprite_wpn_laser_e0, WeaponTrajectory.CHARGE_BEAM, 0f, 0xFFFFFFFF.toInt(), "seraphina", SERAPHINA_TRAIT, bulletVisual = BulletVisualKind.HARP_NOTE_LANCE),
            FamilyNodeDef("wpn_prism_railgun", "棱镜轨道炮", 48, 0.54f, 12, 1, 0f, 1180f, 780f, 0xFF00F0FF.toInt(), R.drawable.sprite_wpn_railgun, WeaponTrajectory.CHARGE_BEAM, 0f, 0xFFE879F9.toInt(), bulletVisual = BulletVisualKind.PRISM_DIAMOND_BEAM),
            FamilyNodeDef("wpn_laser_e2", "猎星震荡炮", 48, 0.58f, 12, 1, 0f, 640f, 620f, 0xFFA855F7.toInt(), R.drawable.sprite_wpn_laser_e2, WeaponTrajectory.LOB_THROW, 0f, 0xFFF5D0FE.toInt(), bulletVisual = BulletVisualKind.VOID_SINGULARITY_CORE)
        ),
        l = listOf(
            FamilyNodeDef("wpn_laser_l0", "天堂裁光矛", 52, 0.40f, 10, 2, 8f, 1260f, 840f, 0xFFFFD166.toInt(), R.drawable.sprite_wpn_laser_l0, WeaponTrajectory.CHARGE_BEAM, 0f, 0xFF67E8F9.toInt(), "seraphina", SERAPHINA_TRAIT, bulletVisual = BulletVisualKind.HARP_NOTE_LANCE),
            FamilyNodeDef("wpn_phantom_sniper", "幽影狙击枪", 68, 0.62f, 14, 1, 0f, 1360f, 900f, 0xFFFFB830.toInt(), R.drawable.sprite_wpn_sniper, WeaponTrajectory.CHARGE_BEAM, 0f, 0xFF00F0FF.toInt(), bulletVisual = BulletVisualKind.SNIPER_AP_NEEDLE),
            FamilyNodeDef("wpn_valkyrie_lance", "女武神天降炮", 56, 0.58f, 13, 1, 0f, 650f, 650f, 0xFFFFB830.toInt(), R.drawable.sprite_wpn_cannon, WeaponTrajectory.LOB_THROW, 0f, 0xFFFF7A45.toInt(), bulletVisual = BulletVisualKind.METEOR_COMET)
        ),
        m = listOf(
            FamilyNodeDef("wpn_mythic_hyperion_beam", "终焉超频圣光炮", 60, 0.36f, 14, 2, 10f, 1240f, 860f, 0xFFFFB830.toInt(), R.drawable.sprite_wpn_mythic_hyperion_beam, WeaponTrajectory.CHARGE_BEAM, 0f, 0xFFFFFFFF.toInt(), "seraphina", SERAPHINA_TRAIT, bulletVisual = BulletVisualKind.SUPREME_SOLAR_FLARE),
            FamilyNodeDef("wpn_laser_m1", "星芒双极轨炮", 64, 0.40f, 14, 2, 12f, 1320f, 880f, 0xFF00F0FF.toInt(), R.drawable.sprite_wpn_laser_m1, WeaponTrajectory.CHARGE_BEAM, 0f, 0xFFFFE066.toInt(), bulletVisual = BulletVisualKind.PRISM_DIAMOND_BEAM),
            FamilyNodeDef("wpn_laser_m2", "炽天使轨道星炮", 62, 0.42f, 14, 2, 14f, 700f, 680f, 0xFFFF5E8A.toInt(), R.drawable.sprite_wpn_laser_m2, WeaponTrajectory.LOB_THROW, 0f, 0xFFFFD166.toInt(), bulletVisual = BulletVisualKind.METEOR_COMET)
        ),
        s = listOf(
            FamilyNodeDef("wpn_laser_s0", "太初·苍穹裁决神矛", 74, 0.34f, 14, 2, 10f, 1380f, 920f, 0xFFFFE066.toInt(), R.drawable.sprite_wpn_laser_s0, WeaponTrajectory.CHARGE_BEAM, 0f, 0xFF67E8F9.toInt(), "seraphina", SERAPHINA_TRAIT, SupremeWeaponPassive.HEAVENLY_JUDGMENT_RAY, BulletVisualKind.HARP_NOTE_LANCE),
            FamilyNodeDef("wpn_laser_s1", "太初·超频耀斑主炮", 78, 0.36f, 15, 3, 12f, 1340f, 920f, 0xFF00F0FF.toInt(), R.drawable.sprite_wpn_laser_s1, WeaponTrajectory.CHARGE_BEAM, 0f, 0xFFFFE066.toInt(), supremePassive = SupremeWeaponPassive.HYPERION_STARFIRE, bulletVisual = BulletVisualKind.SUPREME_SOLAR_FLARE)
        )
    )

    private val scytheFamily = buildFamily(
        type = WeaponType.SCYTHE,
        c = listOf(
            FamilyNodeDef("wpn_shadow_scythe", "暗影巨镰", 30, 0.44f, 0, 1, 0f, 520f, 290f, 0xFFFF2E63.toInt(), R.drawable.sprite_wpn_scythe, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFFFFB4C8.toInt(), "lilith", LILITH_TRAIT, bulletVisual = BulletVisualKind.REAPER_SCYTHE_DISC),
            FamilyNodeDef("wpn_scythe_c1", "锈铁矿工锤", 32, 0.62f, 3, 1, 0f, 480f, 420f, 0xFF94A3B8.toInt(), R.drawable.sprite_wpn_scythe_c1, WeaponTrajectory.TERRAIN_SHAPER, 0f, 0xFFCBD5E1.toInt(), bulletVisual = BulletVisualKind.SHOCKWAVE_FIST_HAMMER),
            FamilyNodeDef("wpn_scythe_c2", "骨刃断头镰", 31, 0.48f, 0, 1, 10f, 510f, 300f, 0xFFE2E8F0.toInt(), R.drawable.sprite_wpn_scythe_c2, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFFFCA5A5.toInt(), bulletVisual = BulletVisualKind.REAPER_SCYTHE_DISC),
            FamilyNodeDef("wpn_scythe_c3", "翠毒长镰", 28, 0.45f, 2, 1, 8f, 540f, 315f, 0xFF2EE59D.toInt(), R.drawable.sprite_wpn_scythe_c3, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFFA7F3D0.toInt(), bulletVisual = BulletVisualKind.REAPER_SCYTHE_DISC),
            FamilyNodeDef("wpn_scythe_c4", "熔渣战锤", 35, 0.64f, 4, 1, 0f, 500f, 435f, 0xFFFF7A45.toInt(), R.drawable.sprite_wpn_scythe_c4, WeaponTrajectory.TERRAIN_SHAPER, 0f, 0xFFFDBA74.toInt(), bulletVisual = BulletVisualKind.SHOCKWAVE_FIST_HAMMER)
        ),
        r = listOf(
            FamilyNodeDef("wpn_scythe_r0", "猩红裂魂镰", 34, 0.42f, 2, 1, 8f, 550f, 320f, 0xFFF43F5E.toInt(), R.drawable.sprite_wpn_scythe_r0, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFFFFD166.toInt(), "lilith", LILITH_TRAIT, bulletVisual = BulletVisualKind.REAPER_SCYTHE_DISC),
            FamilyNodeDef("wpn_scythe_r1", "晶石破城锤", 38, 0.60f, 6, 1, 0f, 520f, 455f, 0xFF67E8F9.toInt(), R.drawable.sprite_wpn_scythe_r1, WeaponTrajectory.TERRAIN_SHAPER, 0f, 0xFFE0F2FE.toInt(), bulletVisual = BulletVisualKind.CRYSTAL_ORB),
            FamilyNodeDef("wpn_scythe_r2", "蚀夜白骨镰", 36, 0.43f, 3, 1, 14f, 560f, 330f, 0xFFC084FC.toInt(), R.drawable.sprite_wpn_scythe_r2, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFFE9D5FF.toInt(), bulletVisual = BulletVisualKind.REAPER_SCYTHE_DISC),
            FamilyNodeDef("wpn_scythe_r3", "炽核巨震锤", 42, 0.62f, 8, 1, 0f, 520f, 465f, 0xFFF97316.toInt(), R.drawable.sprite_wpn_scythe_r3, WeaponTrajectory.TERRAIN_SHAPER, 0f, 0xFFFDE68A.toInt(), bulletVisual = BulletVisualKind.SHOCKWAVE_FIST_HAMMER)
        ),
        e = listOf(
            FamilyNodeDef("wpn_scythe_e0", "血潮月蚀镰", 40, 0.40f, 4, 2, 20f, 590f, 355f, 0xFFFF2E63.toInt(), R.drawable.sprite_wpn_scythe_e0, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFFE879F9.toInt(), "lilith", LILITH_TRAIT, bulletVisual = BulletVisualKind.REAPER_SCYTHE_DISC),
            FamilyNodeDef("wpn_thunder_hammer", "裂地构筑锤", 44, 0.60f, 9, 1, 0f, 520f, 480f, 0xFF38BDF8.toInt(), R.drawable.sprite_wpn_hammer, WeaponTrajectory.TERRAIN_SHAPER, 0f, 0xFFBAE6FD.toInt(), bulletVisual = BulletVisualKind.CRYSTAL_ORB),
            FamilyNodeDef("wpn_scythe_e2", "幽翠噬魂镰", 38, 0.39f, 5, 2, 24f, 610f, 370f, 0xFF10B981.toInt(), R.drawable.sprite_wpn_scythe_e2, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFF67E8F9.toInt(), bulletVisual = BulletVisualKind.SPIRIT_LANTERN_FLAME)
        ),
        l = listOf(
            FamilyNodeDef("wpn_scythe_l0", "冥月血宴镰", 47, 0.37f, 5, 2, 26f, 640f, 390f, 0xFFFF1E56.toInt(), R.drawable.sprite_wpn_scythe_l0, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFFFFE066.toInt(), "lilith", LILITH_TRAIT, bulletVisual = BulletVisualKind.REAPER_SCYTHE_DISC),
            FamilyNodeDef("wpn_scythe_l1", "星崩重构锤", 52, 0.54f, 10, 1, 0f, 560f, 515f, 0xFF818CF8.toInt(), R.drawable.sprite_wpn_scythe_l1, WeaponTrajectory.TERRAIN_SHAPER, 0f, 0xFF00F0FF.toInt(), bulletVisual = BulletVisualKind.CRYSTAL_ORB),
            FamilyNodeDef("wpn_scythe_l2", "紫渊审判镰", 46, 0.36f, 6, 3, 28f, 660f, 405f, 0xFFA855F7.toInt(), R.drawable.sprite_wpn_scythe_l2, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFFFF4D6D.toInt(), bulletVisual = BulletVisualKind.CROSS_SLASH_X)
        ),
        m = listOf(
            FamilyNodeDef("wpn_mythic_crimson_reaper", "猩红血月收割者", 54, 0.34f, 6, 3, 32f, 700f, 440f, 0xFFFF2E63.toInt(), R.drawable.sprite_wpn_mythic_crimson_reaper, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFFFFE066.toInt(), "lilith", LILITH_TRAIT, bulletVisual = BulletVisualKind.SUPREME_PRISM_BLADE),
            FamilyNodeDef("wpn_scythe_m1", "震界泰坦神锤", 60, 0.48f, 11, 2, 18f, 600f, 540f, 0xFFFFB830.toInt(), R.drawable.sprite_wpn_scythe_m1, WeaponTrajectory.TERRAIN_SHAPER, 0f, 0xFF38BDF8.toInt(), bulletVisual = BulletVisualKind.SHOCKWAVE_FIST_HAMMER),
            FamilyNodeDef("wpn_scythe_m2", "夜幕蚀心大镰", 53, 0.33f, 7, 3, 34f, 720f, 455f, 0xFFE879F9.toInt(), R.drawable.sprite_wpn_scythe_m2, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFF67E8F9.toInt(), bulletVisual = BulletVisualKind.REAPER_SCYTHE_DISC)
        ),
        s = listOf(
            FamilyNodeDef("wpn_scythe_s0", "太初·永夜灭世血镰", 66, 0.31f, 7, 4, 34f, 760f, 485f, 0xFFFF2E63.toInt(), R.drawable.sprite_wpn_scythe_s0, WeaponTrajectory.MELEE_CLEAVE, 0f, 0xFFFFE066.toInt(), "lilith", LILITH_TRAIT, SupremeWeaponPassive.ABYSSAL_ECLIPSE_REAP, BulletVisualKind.SUPREME_PRISM_BLADE),
            FamilyNodeDef("wpn_scythe_s1", "太初·震界泰坦圣锤", 72, 0.42f, 11, 2, 22f, 660f, 560f, 0xFF38BDF8.toInt(), R.drawable.sprite_wpn_scythe_s1, WeaponTrajectory.TERRAIN_SHAPER, 0f, 0xFFFFE066.toInt(), supremePassive = SupremeWeaponPassive.TITAN_WORLD_BREAKER, bulletVisual = BulletVisualKind.SHOCKWAVE_FIST_HAMMER)
        )
    )

    private val allFamilies = listOf(bladeFamily, pistolFamily, shotgunFamily, staffFamily, laserFamily, scytheFamily)

    /** 120 strictly per-rarity independent weapons (6 families × [5C, 4R, 3E, 3L, 3M, 2S]). */
    val templates: List<WeaponTemplate> = allFamilies.flatMap { it.first }

    /** 90 strict intra-family inverted-tree deterministic crafting recipes. */
    val recipes: List<SynthesisRecipe> = allFamilies.flatMap { it.second }

    private val templateMap: Map<String, WeaponTemplate> = templates.associateBy { it.id }

    fun templatesByFamily(type: WeaponType): List<WeaponTemplate> =
        templates.filter { it.type == type }

    fun recipesProducing(weaponId: String): List<SynthesisRecipe> =
        recipes.filter { it.resultWeaponId == weaponId }

    fun recipesUsing(weaponId: String): List<SynthesisRecipe> =
        recipes.filter { it.ingredientA == weaponId || it.ingredientB == weaponId }

    fun evolutionTargetFor(template: WeaponTemplate): WeaponTemplate? {
        val nextIdx = rarityOrder.indexOf(template.baseRarity) + 1
        if (nextIdx !in rarityOrder.indices) return null
        val nextRarity = rarityOrder[nextIdx]
        val sameHero = if (template.signatureHeroId.isNotEmpty()) {
            templates.firstOrNull {
                it.type == template.type &&
                    it.baseRarity == nextRarity &&
                    it.signatureHeroId == template.signatureHeroId
            }
        } else null
        if (sameHero != null) return sameHero
        val viaRecipe = recipesUsing(template.id)
            .mapNotNull { templateMap[it.resultWeaponId] }
            .firstOrNull { it.baseRarity == nextRarity }
        return viaRecipe ?: templates.firstOrNull { it.type == template.type && it.baseRarity == nextRarity }
    }

    fun templateById(id: String): WeaponTemplate =
        templateMap[id] ?: templates.first()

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
            rarity = tpl.baseRarity,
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
        val heroId = templateMap[weaponTemplateId]?.signatureHeroId.orEmpty()
        return if (heroId.isNotEmpty()) {
            signatureAwakeningOptionsFor(heroId).firstOrNull { it.branch == branch }?.title
        } else null
    }

    /**
     * Rolls a weapon strictly matching its rarity tier (`weapon.rarity == template.baseRarity`).
     * Only COMMON..LEGENDARY drop naturally; MYTHIC & SUPREME are forge-exclusive.
     */
    fun rollWeaponDrop(
        floor: Int,
        luckBonus: Float,
        rng: Random,
        minRarity: WeaponRarity = WeaponRarity.COMMON
    ): WeaponInstance {
        val luckTilt = (luckBonus * 0.06f).coerceIn(0f, 0.04f)
        val (legW, epicW, rareW) = when {
            floor <= 2 -> Triple(0.0f, 0.012f + luckTilt * 0.2f, 0.12f + luckTilt * 0.7f)
            floor <= 4 -> Triple(0.004f + luckTilt * 0.1f, 0.060f + luckTilt * 0.4f, 0.24f + luckTilt * 0.5f)
            floor <= 6 -> Triple(0.025f + luckTilt * 0.25f, 0.14f + luckTilt * 0.45f, 0.34f)
            floor <= 8 -> Triple(0.075f + luckTilt * 0.4f, 0.24f + luckTilt * 0.3f, 0.36f)
            else -> {
                val leg = (0.14f + ((floor - 9) * 0.010f).coerceAtMost(0.09f) + luckTilt * 0.4f).coerceAtMost(0.24f)
                Triple(leg, 0.32f, 0.32f)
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
        val effectiveRarity = rarity.coerceAtMost(WeaponRarity.LEGENDARY)
        val pool = templates.filter { !it.isSynthesizedOnly && it.baseRarity == effectiveRarity }
            .ifEmpty { templates.filter { !it.isSynthesizedOnly } }
        val template = pool[rng.nextInt(pool.size)]
        val affixes = WeaponAffix.entries.shuffled(rng).take(template.baseRarity.affixCount)
        return WeaponInstance(
            uid = "drop_${System.nanoTime()}_${rng.nextInt(9999)}",
            template = template,
            rarity = template.baseRarity,
            affixes = affixes,
            upgradeLevel = (floor / 6).coerceAtMost(3)
        )
    }

    /** Stricter floor-tiered weapon rewards for Blood Altar & Cursed Vault random events. */
    fun rollEventWeaponDrop(
        floor: Int,
        isCursedVault: Boolean,
        rng: Random
    ): WeaponInstance {
        val (legW, epicW, rareW) = if (!isCursedVault) {
            when {
                floor <= 2 -> Triple(0.0f, 0.03f, 0.32f)
                floor <= 4 -> Triple(0.01f, 0.16f, 0.56f)
                floor <= 6 -> Triple(0.07f, 0.45f, 0.42f)
                else -> Triple(0.20f, 0.58f, 0.22f)
            }
        } else {
            when {
                floor <= 2 -> Triple(0.0f, 0.04f, 0.35f)
                floor <= 5 -> Triple(0.03f, 0.24f, 0.55f)
                else -> Triple(0.18f, 0.54f, 0.28f)
            }
        }
        val r = rng.nextFloat()
        val rarity = when {
            r < legW -> WeaponRarity.LEGENDARY
            r < legW + epicW -> WeaponRarity.EPIC
            r < legW + epicW + rareW -> WeaponRarity.RARE
            else -> WeaponRarity.COMMON
        }
        val pool = templates.filter { !it.isSynthesizedOnly && it.baseRarity == rarity }
            .ifEmpty { templates.filter { !it.isSynthesizedOnly } }
        val template = pool[rng.nextInt(pool.size)]
        val affixes = WeaponAffix.entries.shuffled(rng).take(template.baseRarity.affixCount)
        return WeaponInstance(
            uid = "evt_${System.nanoTime()}_${rng.nextInt(9999)}",
            template = template,
            rarity = template.baseRarity,
            affixes = affixes,
            upgradeLevel = (floor / 6).coerceAtMost(3)
        )
    }

    fun findRecipe(a: WeaponInstance, b: WeaponInstance): SynthesisRecipe? =
        findRecipeById(a.template.id, b.template.id)

    fun findRecipeById(idA: String, idB: String): SynthesisRecipe? {
        return recipes.firstOrNull {
            (it.ingredientA == idA && it.ingredientB == idB) ||
                (it.ingredientA == idB && it.ingredientB == idA)
        }
    }

    private fun resolveTargetTemplate(
        primary: WeaponInstance,
        catalysts: List<WeaponInstance>,
        matchedRecipe: SynthesisRecipe?
    ): WeaponTemplate {
        if (primary.rarity == WeaponRarity.SUPREME) return primary.template
        if (matchedRecipe != null) {
            val res = templateById(matchedRecipe.resultWeaponId)
            if (primary.isSignature && primary.template.signatureHeroId.isNotEmpty() &&
                res.signatureHeroId != primary.template.signatureHeroId
            ) {
                return evolutionTargetFor(primary.template) ?: res
            }
            return res
        }
        return evolutionTargetFor(primary.template) ?: primary.template
    }

    fun previewForge(primary: WeaponInstance, catalyst: WeaponInstance, masteryStepBonus: Float = 0f): ForgePreview =
        previewForge(primary, listOf(catalyst), masteryStepBonus)

    /**
     * v1.5.0 Reworked Forging Formula:
     * - Mastery caps: C=3, R=10, E=50, L=200, M=1000, S=2000.
     * - Failed catalyst provides mastery points: C=1, R=3, E=10, L=50, M=200, S=1000.
     * - Full mastery (`>= masteryCap`) OR triple-mythic pity guarantees 100% success.
     * - Stage delta: `maxCatalystUpgrade - primaryUpgrade`, ±5% per stage before gap halving.
     * - Rarity gap halving: each rarity tier the best catalyst is below primary halves odds (`0.5^gap`).
     *   Each tier above primary grants `+30%` multiplier.
     * - Inverted-tree recipe resonance grants `+16%` base odds and deterministically crafts the recipe weapon.
     */
    fun previewForge(
        primary: WeaponInstance,
        rawCatalysts: List<WeaponInstance>,
        masteryStepBonus: Float = 0f
    ): ForgePreview {
        val catalysts = rawCatalysts.take(2)
        if (catalysts.isEmpty()) {
            return ForgePreview(
                targetRarity = primary.rarity,
                successChance = 0f,
                matchedRecipe = null,
                breakdown = listOf("请至少放入 1 把祭品武器"),
                resultNamePreview = primary.template.name,
                outcomes = emptyList(),
                masteryCurrent = primary.forgeMastery,
                masteryMax = primary.rarity.masteryCap,
                masteryGainOnFail = 0,
                resultTemplateId = primary.template.id
            )
        }
        val pTier = primary.rarity.ordinal
        val maxCatTier = catalysts.maxOf { it.rarity.ordinal }
        val highestCatUpgrade = catalysts.maxOf { it.upgradeLevel }
        val stageDelta = highestCatUpgrade - primary.upgradeLevel
        val rarityGap = pTier - maxCatTier
        val matchedRecipe = catalysts.firstNotNullOfOrNull { findRecipe(primary, it) }
        val isTripleMythic = primary.rarity == WeaponRarity.MYTHIC &&
            catalysts.size == 2 &&
            catalysts.all { it.rarity == WeaponRarity.MYTHIC }
        val masteryCap = primary.rarity.masteryCap
        val masteryGainOnFail = catalysts.sumOf { it.rarity.masteryProvide }
        val inheritedUpgradeLevel = if (primary.rarity == WeaponRarity.SUPREME) {
            primary.upgradeLevel + 1
        } else {
            (primary.upgradeLevel + 1 + (catalysts.sumOf { it.upgradeLevel } / 3).coerceAtMost(3))
        }
        val targetTemplate = resolveTargetTemplate(primary, catalysts, matchedRecipe)
        val targetRarity = if (primary.rarity == WeaponRarity.SUPREME) WeaponRarity.SUPREME else targetTemplate.baseRarity
        val breakdown = mutableListOf<String>()

        if (primary.forgeMastery >= masteryCap || (isTripleMythic && primary.guaranteedSupremeNext)) {
            val label = if (isTripleMythic && primary.guaranteedSupremeNext) {
                "三神话保底已激活"
            } else {
                "熟练度已满 (${primary.forgeMastery}/${masteryCap})"
            }
            breakdown.add("★ ${label}：本次锻造必定成功 (100%)！")
            breakdown.add("目标产物：【${targetRarity.label}】${targetTemplate.name}（强化+${inheritedUpgradeLevel}）")
            return ForgePreview(
                targetRarity = targetRarity,
                successChance = 1.0f,
                matchedRecipe = matchedRecipe,
                breakdown = breakdown,
                resultNamePreview = targetTemplate.name,
                outcomes = listOf(
                    ForgeTierOutcome(
                        targetRarity = targetRarity,
                        tierGain = (targetRarity.ordinal - pTier).coerceAtLeast(1),
                        probability = 1.0f
                    )
                ),
                stageBonus = (stageDelta * 0.05f).coerceIn(-0.90f, 0.90f),
                masteryBonus = 1.0f,
                inheritedUpgradeLevel = inheritedUpgradeLevel,
                isGuaranteed = true,
                masteryCurrent = primary.forgeMastery,
                masteryMax = masteryCap,
                masteryGainOnFail = masteryGainOnFail,
                stageDelta = stageDelta,
                rarityGap = rarityGap,
                resultTemplateId = targetTemplate.id
            )
        }

        val baseTable = floatArrayOf(0.56f, 0.44f, 0.32f, 0.22f, 0.16f, 0.35f)
        var base = baseTable[pTier.coerceIn(0, baseTable.lastIndex)]
        breakdown.add("基础升阶率（${primary.rarity.label}）：${(base * 100f).roundToInt()}%")

        if (matchedRecipe != null) {
            base += 0.16f
            breakdown.add("配方共鸣（${matchedRecipe.resultWeaponId.let { templateById(it).name }}）：+16%")
        }
        if (catalysts.size == 2 && catalysts.all { it.rarity.ordinal >= pTier }) {
            base += 0.14f
            breakdown.add("双同/高阶祭品共振：+14%")
        }
        if (isTripleMythic) {
            base += 0.08f
            breakdown.add("三神话终极共鸣：+8%（失败保底强化+2且下次必成）")
        }

        val stageAdj = stageDelta * 0.05f
        val afterStage = (base + stageAdj).coerceIn(0.002f, 0.96f)
        if (stageDelta != 0) {
            val sign = if (stageDelta > 0) "+" else ""
            breakdown.add("阶数差（${sign}${stageDelta}阶 × 5%）：${sign}${(stageAdj * 100f).roundToInt()}%")
        }

        val afterGap = when {
            rarityGap > 0 -> {
                val factor = 0.5f.pow(rarityGap)
                breakdown.add("低阶祭品惩罚（低${rarityGap}阶）：成功率 ×${String.format(Locale.US, "%.4f", factor)}")
                (afterStage * factor).coerceAtLeast(0.00005f)
            }
            rarityGap < 0 -> {
                val higherGap = -rarityGap
                val factor = 1f + 0.30f * higherGap
                breakdown.add("高阶祭品增益（高${higherGap}阶）：成功率 ×${String.format(Locale.US, "%.2f", factor)}")
                (afterStage * factor).coerceAtMost(0.95f)
            }
            else -> afterStage
        }

        val masteryBonus = (primary.forgeMastery.toFloat() / masteryCap.toFloat()) *
            0.45f * (1f + masteryStepBonus.coerceAtLeast(0f))
        if (primary.forgeMastery > 0) {
            breakdown.add(
                "熟练度加成（${primary.forgeMastery}/${masteryCap}）：+${String.format(Locale.US, "%.2f", masteryBonus * 100f)}%"
            )
        } else {
            breakdown.add("当前熟练度：0/${masteryCap}（失败将获得 +${masteryGainOnFail}）")
        }

        val finalChance = (afterGap + masteryBonus).coerceIn(0.0002f, 0.99f)
        val tierGain = (targetRarity.ordinal - pTier).coerceAtLeast(1)
        val outcomes = listOf(
            ForgeTierOutcome(primary.rarity, 0, (1f - finalChance).coerceAtLeast(0f)),
            ForgeTierOutcome(targetRarity, tierGain, finalChance)
        )
        return ForgePreview(
            targetRarity = targetRarity,
            successChance = finalChance,
            matchedRecipe = matchedRecipe,
            breakdown = breakdown,
            resultNamePreview = if (primary.rarity == WeaponRarity.SUPREME) {
                "+${inheritedUpgradeLevel} ${primary.template.name}"
            } else {
                targetTemplate.name
            },
            outcomes = outcomes,
            stageBonus = stageAdj,
            masteryBonus = masteryBonus,
            inheritedUpgradeLevel = inheritedUpgradeLevel,
            isGuaranteed = false,
            masteryCurrent = primary.forgeMastery,
            masteryMax = masteryCap,
            masteryGainOnFail = masteryGainOnFail,
            stageDelta = stageDelta,
            rarityGap = rarityGap,
            resultTemplateId = targetTemplate.id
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
        val succeeded = preview.isGuaranteed || rolled <= preview.successChance

        if (!succeeded) {
            val refundGold = catalysts.sumOf { 35 + it.rarity.ordinal * 28 }
            val refundShards = catalysts.sumOf { 12 + it.rarity.ordinal * 14 }
            val gain = catalysts.sumOf { it.rarity.masteryProvide }
            val nextMastery = (primary.forgeMastery + gain).coerceAtMost(primary.rarity.masteryCap)
            if (isTripleMythic) {
                val pityPrimary = primary.copy(
                    upgradeLevel = primary.upgradeLevel + 2,
                    forgeMastery = nextMastery,
                    guaranteedSupremeNext = true
                )
                return ForgeOutcome(
                    success = false,
                    forgedWeapon = pityPrimary,
                    refundGold = refundGold,
                    refundShards = refundShards,
                    primaryUpgradeBonus = 2,
                    message = "三神话未突破太初！主武强化 +2（现+${pityPrimary.upgradeLevel}），熟练度 ${nextMastery}/${primary.rarity.masteryCap}，下次三神话必成！返还 ${refundGold}金/${refundShards}魂晶。"
                )
            }
            val masteryPrimary = primary.copy(forgeMastery = nextMastery)
            val fullTip = if (nextMastery >= primary.rarity.masteryCap) "（已满额，下次必成！）" else ""
            val names = catalysts.joinToString("、") { "「${it.template.name}」" }
            return ForgeOutcome(
                success = false,
                forgedWeapon = masteryPrimary,
                refundGold = refundGold,
                refundShards = refundShards,
                message = "星炉未晋阶！祭品 ${names} 化烬返还 ${refundGold}金/${refundShards}魂晶；主武熟练度 +${gain} → ${nextMastery}/${primary.rarity.masteryCap}${fullTip}"
            )
        }

        val targetTemplate = templateById(preview.resultTemplateId.ifEmpty { primary.template.id })
        val targetRarity = if (primary.rarity == WeaponRarity.SUPREME) WeaponRarity.SUPREME else targetTemplate.baseRarity
        val desiredAffixCount = targetRarity.affixCount.coerceAtLeast(1)
        val mergedAffixes = (primary.affixes + catalysts.flatMap { it.affixes }).distinct().toMutableList()
        if (mergedAffixes.size < desiredAffixCount) {
            val extra = WeaponAffix.entries.filter { it !in mergedAffixes }.shuffled(rng)
            mergedAffixes.addAll(extra.take(desiredAffixCount - mergedAffixes.size))
        }
        val finalAffixes = mergedAffixes.take(desiredAffixCount)
        val forged = WeaponInstance(
            uid = if (primary.isSignature) primary.uid else "forge_${System.nanoTime()}_${rng.nextInt(999)}",
            template = targetTemplate,
            rarity = targetRarity,
            affixes = finalAffixes,
            upgradeLevel = preview.inheritedUpgradeLevel,
            isSignature = primary.isSignature,
            awakeningBranch = if (primary.isSignature) primary.awakeningBranch else 0,
            forgeMastery = 0,
            guaranteedSupremeNext = false
        )
        val label = forged.rarityDisplayLabel
        val msg = when {
            primary.rarity == WeaponRarity.SUPREME ->
                "✦ 太初神兵淬炼升阶！现为【${label}】${forged.displayName}（熟练度已清零）"
            targetRarity == WeaponRarity.SUPREME ->
                "✦ 太初诞世！锻造出【${label}】${forged.displayName}（熟练度已清零）"
            preview.matchedRecipe != null ->
                "✦ 配方合成成功！晋阶为【${label}】${forged.displayName}（熟练度已清零）"
            forged.isSignature ->
                "专属淬炼成功！进阶为【${label}】${forged.displayName}（熟练度已清零）"
            else ->
                "锻造成功！晋阶为【${label}】${forged.displayName}（熟练度已清零）"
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
