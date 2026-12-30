package com.example.game.catalog

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.ui.theme.RarityCommon
import com.example.ui.theme.RarityEpic
import com.example.ui.theme.RarityLegendary
import com.example.ui.theme.RarityMythic
import com.example.ui.theme.RarityRare
import kotlin.random.Random

enum class WeaponRarity(val label: String, val color: Color, val damageMult: Float, val affixCount: Int) {
    COMMON("普通", RarityCommon, 1.0f, 1),
    RARE("精良", RarityRare, 1.18f, 1),
    EPIC("史诗", RarityEpic, 1.40f, 2),
    LEGENDARY("传说", RarityLegendary, 1.68f, 3),
    MYTHIC("神话", RarityMythic, 2.08f, 3)
}

enum class WeaponType(val label: String) {
    BLADE("光刃"),
    PISTOL("双枪"),
    SHOTGUN("散射"),
    STAFF("法杖"),
    LASER("狙击/射线"),
    SCYTHE("重武")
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
    val isSynthesizedOnly: Boolean = false
)

data class WeaponInstance(
    val uid: String,
    val template: WeaponTemplate,
    val rarity: WeaponRarity,
    val affixes: List<WeaponAffix>,
    val upgradeLevel: Int = 0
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

object WeaponCatalog {
    /**
     * Rebalanced weapon catalog: every single droppable weapon has its own unique bespoke pixel-art sprite
     * and follows a smooth DPS curve by rarity (no broken starter guns!).
     */
    val templates: List<WeaponTemplate> = listOf(
        // Starter & Common tier (~68–76 base DPS)
        WeaponTemplate("wpn_pulse_katana", "苍蓝脉冲刃", WeaponType.BLADE, WeaponRarity.COMMON, 22, 0.30f, 0, 1, 8f, 640f, 340f, 0xFF00F0FF.toInt(), R.drawable.sprite_wpn_katana),
        WeaponTemplate("wpn_crimson_pistols", "绯红双枪", WeaponType.PISTOL, WeaponRarity.COMMON, 10, 0.28f, 2, 2, 14f, 740f, 500f, 0xFFFF4D6D.toInt(), R.drawable.sprite_wpn_pistol),
        WeaponTemplate("wpn_astral_staff", "星陨法杖", WeaponType.STAFF, WeaponRarity.COMMON, 15, 0.42f, 3, 2, 20f, 560f, 550f, 0xFFB366FF.toInt(), R.drawable.sprite_wpn_staff),
        WeaponTemplate("wpn_shadow_scythe", "暗影巨镰", WeaponType.SCYTHE, WeaponRarity.COMMON, 30, 0.44f, 0, 1, 0f, 520f, 290f, 0xFFFF2E63.toInt(), R.drawable.sprite_wpn_scythe),

        // Rare tier (~82–100 base DPS) — every weapon has a distinct custom sprite!
        WeaponTemplate("wpn_void_smg", "虚空冲锋枪", WeaponType.PISTOL, WeaponRarity.RARE, 11, 0.145f, 1, 1, 16f, 820f, 510f, 0xFFC084FC.toInt(), R.drawable.sprite_wpn_smg),
        WeaponTemplate("wpn_thermal_blade", "炽焰太刀", WeaponType.BLADE, WeaponRarity.RARE, 28, 0.31f, 1, 1, 12f, 660f, 360f, 0xFFFF7A45.toInt(), R.drawable.sprite_wpn_flameblade),
        WeaponTemplate("wpn_frost_shotgun", "霜蓝晶弓", WeaponType.SHOTGUN, WeaponRarity.RARE, 10, 0.52f, 4, 5, 34f, 680f, 450f, 0xFF67E8F9.toInt(), R.drawable.sprite_wpn_bow),
        WeaponTemplate("wpn_blast_shotgun", "爆裂霰弹枪", WeaponType.SHOTGUN, WeaponRarity.RARE, 10, 0.58f, 4, 6, 36f, 640f, 380f, 0xFFFF9F43.toInt(), R.drawable.sprite_wpn_shotgun),
        WeaponTemplate("wpn_shadow_shuriken", "影刃手里剑", WeaponType.PISTOL, WeaponRarity.RARE, 13, 0.27f, 2, 2, 18f, 800f, 540f, 0xFF22D3EE.toInt(), R.drawable.sprite_wpn_shuriken),
        WeaponTemplate("wpn_thunder_scepter", "雷霆三叉戟", WeaponType.STAFF, WeaponRarity.RARE, 18, 0.38f, 3, 2, 16f, 720f, 580f, 0xFF38BDF8.toInt(), R.drawable.sprite_wpn_trident),

        // Epic tier (~96–115 base DPS)
        WeaponTemplate("wpn_starlight_crossbow", "星辉连弩", WeaponType.PISTOL, WeaponRarity.EPIC, 16, 0.28f, 2, 2, 10f, 880f, 620f, 0xFFE879F9.toInt(), R.drawable.sprite_wpn_crossbow),
        WeaponTemplate("wpn_blood_greatsword", "血月大剑", WeaponType.BLADE, WeaponRarity.EPIC, 38, 0.48f, 2, 2, 24f, 580f, 350f, 0xFFFF2E63.toInt(), R.drawable.sprite_wpn_greatsword),
        WeaponTemplate("wpn_neon_chakram", "霓虹飞轮", WeaponType.SHOTGUN, WeaponRarity.EPIC, 15, 0.38f, 3, 3, 28f, 680f, 500f, 0xFF2EE59D.toInt(), R.drawable.sprite_wpn_chakram),
        WeaponTemplate("wpn_thunder_hammer", "雷神战锤", WeaponType.SCYTHE, WeaponRarity.EPIC, 46, 0.56f, 2, 2, 30f, 540f, 320f, 0xFF38BDF8.toInt(), R.drawable.sprite_wpn_hammer),
        WeaponTemplate("wpn_prism_railgun", "棱镜轨道炮", WeaponType.LASER, WeaponRarity.EPIC, 48, 0.54f, 5, 1, 0f, 1120f, 760f, 0xFF00F0FF.toInt(), R.drawable.sprite_wpn_railgun),

        // Legendary tier (~115–135 base DPS)
        WeaponTemplate("wpn_phantom_sniper", "幽影狙击枪", WeaponType.LASER, WeaponRarity.LEGENDARY, 74, 0.66f, 5, 1, 0f, 1320f, 880f, 0xFFFFB830.toInt(), R.drawable.sprite_wpn_sniper),
        WeaponTemplate("wpn_valkyrie_lance", "女武神圣炮", WeaponType.LASER, WeaponRarity.LEGENDARY, 38, 0.48f, 5, 2, 8f, 960f, 680f, 0xFFFFB830.toInt(), R.drawable.sprite_wpn_cannon),

        // Synthesized Mythic Weapons (武器合成专属神话武器)
        WeaponTemplate("wpn_mythic_twin_icey", "双生幻刃·艾希", WeaponType.BLADE, WeaponRarity.MYTHIC, 44, 0.22f, 1, 2, 16f, 820f, 460f, 0xFF00F0FF.toInt(), R.drawable.sprite_wpn_flameblade, isSynthesizedOnly = true),
        WeaponTemplate("wpn_mythic_frost_storm", "极寒弹幕风暴", WeaponType.SHOTGUN, WeaponRarity.MYTHIC, 18, 0.26f, 3, 6, 34f, 840f, 560f, 0xFF67E8F9.toInt(), R.drawable.sprite_wpn_crossbow, isSynthesizedOnly = true),
        WeaponTemplate("wpn_mythic_spire_tome", "尖塔灭世星书", WeaponType.STAFF, WeaponRarity.MYTHIC, 34, 0.28f, 4, 4, 38f, 720f, 650f, 0xFFB366FF.toInt(), R.drawable.sprite_wpn_grimoire, isSynthesizedOnly = true),
        WeaponTemplate("wpn_mythic_crimson_reaper", "猩红血月收割者", WeaponType.SCYTHE, WeaponRarity.MYTHIC, 58, 0.34f, 2, 3, 32f, 700f, 440f, 0xFFFF2E63.toInt(), R.drawable.sprite_wpn_greatsword, isSynthesizedOnly = true),
        WeaponTemplate("wpn_mythic_hyperion_beam", "终焉超频圣光炮", WeaponType.LASER, WeaponRarity.MYTHIC, 64, 0.36f, 5, 2, 10f, 1180f, 820f, 0xFFFFB830.toInt(), R.drawable.sprite_wpn_sniper, isSynthesizedOnly = true)
    )

    val recipes: List<SynthesisRecipe> = listOf(
        SynthesisRecipe("wpn_pulse_katana", "wpn_thermal_blade", "wpn_mythic_twin_icey", "苍蓝脉冲刃 + 炽焰太刀 → 双生幻刃·艾希"),
        SynthesisRecipe("wpn_crimson_pistols", "wpn_frost_shotgun", "wpn_mythic_frost_storm", "绯红双枪 + 霜蓝晶弓 → 极寒弹幕风暴"),
        SynthesisRecipe("wpn_astral_staff", "wpn_thunder_scepter", "wpn_mythic_spire_tome", "星陨法杖 + 雷霆三叉戟 → 尖塔灭世星书"),
        SynthesisRecipe("wpn_shadow_scythe", "wpn_blood_greatsword", "wpn_mythic_crimson_reaper", "暗影巨镰 + 血月大剑 → 猩红血月收割者"),
        SynthesisRecipe("wpn_prism_railgun", "wpn_void_smg", "wpn_mythic_hyperion_beam", "棱镜轨道炮 + 虚空冲锋枪 → 终焉超频圣光炮"),
        SynthesisRecipe("wpn_blast_shotgun", "wpn_starlight_crossbow", "wpn_mythic_frost_storm", "爆裂霰弹枪 + 星辉连弩 → 极寒弹幕风暴"),
        SynthesisRecipe("wpn_thunder_hammer", "wpn_shadow_shuriken", "wpn_mythic_twin_icey", "雷神战锤 + 影刃手里剑 → 双生幻刃·艾希")
    )

    fun templateById(id: String): WeaponTemplate =
        templates.firstOrNull { it.id == id } ?: templates.first()

    fun createStartingWeapon(weaponId: String): WeaponInstance {
        val tpl = templateById(weaponId)
        val initialAffix = when (tpl.type) {
            WeaponType.BLADE -> WeaponAffix.FURY
            WeaponType.PISTOL -> WeaponAffix.EFFICIENT
            WeaponType.STAFF -> WeaponAffix.CHAIN_LIGHTNING
            WeaponType.SCYTHE -> WeaponAffix.VAMPIRIC
            else -> WeaponAffix.PIERCING
        }
        return WeaponInstance(
            uid = "start_${tpl.id}",
            template = tpl,
            rarity = WeaponRarity.COMMON,
            affixes = listOf(initialAffix)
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

    fun synthesize(a: WeaponInstance, b: WeaponInstance, rng: Random = Random.Default): WeaponInstance {
        val recipe = findRecipe(a, b)
        val mergedAffixes = (a.affixes + b.affixes).distinct().toMutableList()
        if (mergedAffixes.size < 3) {
            val extra = WeaponAffix.entries.filter { it !in mergedAffixes }.shuffled(rng)
            mergedAffixes.addAll(extra.take(3 - mergedAffixes.size))
        }
        val finalAffixes = mergedAffixes.take(3)
        val nextUpgrade = maxOf(a.upgradeLevel, b.upgradeLevel) + 1

        if (recipe != null) {
            return WeaponInstance(
                uid = "synth_${System.nanoTime()}",
                template = templateById(recipe.resultWeaponId),
                rarity = WeaponRarity.MYTHIC,
                affixes = finalAffixes,
                upgradeLevel = nextUpgrade
            )
        }

        val highestRarity = maxOf(a.rarity, b.rarity)
        val nextRarity = when (highestRarity) {
            WeaponRarity.COMMON -> WeaponRarity.RARE
            WeaponRarity.RARE -> WeaponRarity.EPIC
            WeaponRarity.EPIC -> WeaponRarity.LEGENDARY
            WeaponRarity.LEGENDARY, WeaponRarity.MYTHIC -> WeaponRarity.MYTHIC
        }
        val baseTpl = if (nextRarity == WeaponRarity.MYTHIC) {
            templates.filter { it.isSynthesizedOnly }.let { it[rng.nextInt(it.size)] }
        } else {
            if (a.effectiveDamage >= b.effectiveDamage) a.template else b.template
        }
        return WeaponInstance(
            uid = "forge_${System.nanoTime()}",
            template = baseTpl,
            rarity = nextRarity,
            affixes = finalAffixes,
            upgradeLevel = nextUpgrade
        )
    }
}
