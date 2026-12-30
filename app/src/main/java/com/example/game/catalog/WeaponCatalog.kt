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
    RARE("精良", RarityRare, 1.22f, 1),
    EPIC("史诗", RarityEpic, 1.48f, 2),
    LEGENDARY("传说", RarityLegendary, 1.82f, 3),
    MYTHIC("神话", RarityMythic, 2.35f, 3)
}

enum class WeaponType(val label: String) {
    BLADE("光刃"),
    PISTOL("双枪"),
    SHOTGUN("霰弹"),
    STAFF("法杖"),
    LASER("射线"),
    SCYTHE("巨镰")
}

enum class WeaponAffix(val label: String, val shortDesc: String, val color: Color) {
    VAMPIRIC("吸血", "暴击回复2生命", Color(0xFFFF4D6D)),
    FURY("暴怒", "暴击率+16%", Color(0xFFFFB830)),
    PIERCING("穿透", "子弹穿透目标", Color(0xFF00F0FF)),
    FROSTBITE("冰霜", "命中减速40%", Color(0xFF67E8F9)),
    IGNITE("烈焰", "附加灼烧伤害", Color(0xFFFF7A45)),
    CHAIN_LIGHTNING("雷链", "命中跳跃电弧", Color(0xFFB366FF)),
    MULTISHOT("分裂", "额外+2发弹幕", Color(0xFF2EE59D)),
    OVERCLOCK("极速", "射速+28%", Color(0xFF38BDF8)),
    EXECUTIONER("斩杀", "低血目标+45%伤", Color(0xFFFF2E63)),
    HOMING("追踪", "子弹自动索敌", Color(0xFFC084FC)),
    EFFICIENT("聚能", "能量消耗减半", Color(0xFF5EEAD4)),
    COLOSSAL("巨化", "伤害+25%弹体变大", Color(0xFFFBBF24))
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
            var mult = rarity.damageMult * (1f + upgradeLevel * 0.14f)
            if (WeaponAffix.COLOSSAL in affixes) mult *= 1.25f
            return (template.baseDamage * mult).toInt().coerceAtLeast(1)
        }

    val effectiveFireInterval: Float
        get() = if (WeaponAffix.OVERCLOCK in affixes) {
            (template.fireInterval * 0.72f).coerceAtLeast(0.06f)
        } else template.fireInterval

    val effectiveEnergyCost: Int
        get() = if (WeaponAffix.EFFICIENT in affixes) (template.energyCost / 2) else template.energyCost

    val effectiveProjectileCount: Int
        get() = template.projectileCount + if (WeaponAffix.MULTISHOT in affixes) 2 else 0
}

data class SynthesisRecipe(
    val ingredientA: String,
    val ingredientB: String,
    val resultWeaponId: String,
    val recipeName: String
)

object WeaponCatalog {
    val templates: List<WeaponTemplate> = listOf(
        // Base & droppable weapons
        WeaponTemplate("wpn_pulse_katana", "苍蓝脉冲刃", WeaponType.BLADE, WeaponRarity.COMMON, 26, 0.28f, 0, 1, 8f, 640f, 340f, 0xFF00F0FF.toInt(), R.drawable.sprite_wpn_katana),
        WeaponTemplate("wpn_crimson_pistols", "绯红双枪", WeaponType.PISTOL, WeaponRarity.COMMON, 15, 0.15f, 1, 2, 10f, 760f, 520f, 0xFFFF4D6D.toInt(), R.drawable.sprite_wpn_pistol),
        WeaponTemplate("wpn_astral_staff", "星陨法杖", WeaponType.STAFF, WeaponRarity.COMMON, 22, 0.34f, 3, 3, 24f, 560f, 560f, 0xFFB366FF.toInt(), R.drawable.sprite_wpn_staff),
        WeaponTemplate("wpn_shadow_scythe", "暗影巨镰", WeaponType.SCYTHE, WeaponRarity.COMMON, 34, 0.42f, 0, 1, 0f, 520f, 290f, 0xFFFF2E63.toInt(), R.drawable.sprite_wpn_scythe),
        WeaponTemplate("wpn_thermal_blade", "赤红热能刀", WeaponType.BLADE, WeaponRarity.RARE, 32, 0.26f, 1, 2, 14f, 660f, 360f, 0xFFFF7A45.toInt(), R.drawable.sprite_wpn_katana),
        WeaponTemplate("wpn_frost_shotgun", "霜蓝晶弓", WeaponType.SHOTGUN, WeaponRarity.RARE, 14, 0.48f, 4, 6, 36f, 680f, 420f, 0xFF67E8F9.toInt(), R.drawable.sprite_wpn_bow),
        WeaponTemplate("wpn_thunder_scepter", "雷霆权杖", WeaponType.STAFF, WeaponRarity.RARE, 28, 0.32f, 4, 2, 16f, 720f, 580f, 0xFF38BDF8.toInt(), R.drawable.sprite_wpn_staff),
        WeaponTemplate("wpn_blood_greatsword", "血月大剑", WeaponType.BLADE, WeaponRarity.EPIC, 46, 0.46f, 2, 3, 28f, 580f, 350f, 0xFFFF2E63.toInt(), R.drawable.sprite_wpn_scythe),
        WeaponTemplate("wpn_prism_railgun", "棱镜轨道炮", WeaponType.LASER, WeaponRarity.EPIC, 52, 0.52f, 6, 1, 0f, 1100f, 760f, 0xFF00F0FF.toInt(), R.drawable.sprite_wpn_railgun),
        WeaponTemplate("wpn_void_smg", "虚空冲锋枪", WeaponType.PISTOL, WeaponRarity.RARE, 13, 0.10f, 1, 1, 14f, 820f, 520f, 0xFFC084FC.toInt(), R.drawable.sprite_wpn_pistol),
        WeaponTemplate("wpn_neon_chakram", "霓虹霜晶弓", WeaponType.SHOTGUN, WeaponRarity.EPIC, 24, 0.36f, 3, 4, 30f, 640f, 480f, 0xFF2EE59D.toInt(), R.drawable.sprite_wpn_bow),
        WeaponTemplate("wpn_valkyrie_lance", "女武神圣炮", WeaponType.LASER, WeaponRarity.LEGENDARY, 62, 0.38f, 5, 2, 8f, 960f, 680f, 0xFFFFB830.toInt(), R.drawable.sprite_wpn_cannon),

        // Synthesized Mythic Weapons (武器合成专属神话武器)
        WeaponTemplate("wpn_mythic_twin_icey", "双生幻刃·艾希", WeaponType.BLADE, WeaponRarity.MYTHIC, 54, 0.18f, 1, 3, 18f, 820f, 460f, 0xFF00F0FF.toInt(), R.drawable.sprite_wpn_katana, isSynthesizedOnly = true),
        WeaponTemplate("wpn_mythic_frost_storm", "极寒弹幕风暴", WeaponType.SHOTGUN, WeaponRarity.MYTHIC, 24, 0.20f, 3, 7, 34f, 840f, 560f, 0xFF67E8F9.toInt(), R.drawable.sprite_wpn_bow, isSynthesizedOnly = true),
        WeaponTemplate("wpn_mythic_spire_tome", "尖塔灭世星书", WeaponType.STAFF, WeaponRarity.MYTHIC, 44, 0.24f, 4, 5, 40f, 720f, 650f, 0xFFB366FF.toInt(), R.drawable.sprite_wpn_grimoire, isSynthesizedOnly = true),
        WeaponTemplate("wpn_mythic_crimson_reaper", "猩红血月收割者", WeaponType.SCYTHE, WeaponRarity.MYTHIC, 68, 0.30f, 2, 4, 36f, 700f, 440f, 0xFFFF2E63.toInt(), R.drawable.sprite_wpn_scythe, isSynthesizedOnly = true),
        WeaponTemplate("wpn_mythic_hyperion_beam", "终焉超频圣光炮", WeaponType.LASER, WeaponRarity.MYTHIC, 78, 0.32f, 5, 3, 12f, 1180f, 820f, 0xFFFFB830.toInt(), R.drawable.sprite_wpn_cannon, isSynthesizedOnly = true)
    )

    val recipes: List<SynthesisRecipe> = listOf(
        SynthesisRecipe("wpn_pulse_katana", "wpn_thermal_blade", "wpn_mythic_twin_icey", "苍蓝脉冲刃 + 赤红热能刀 → 双生幻刃·艾希"),
        SynthesisRecipe("wpn_crimson_pistols", "wpn_frost_shotgun", "wpn_mythic_frost_storm", "绯红双枪 + 霜蓝散弹枪 → 极寒弹幕风暴"),
        SynthesisRecipe("wpn_astral_staff", "wpn_thunder_scepter", "wpn_mythic_spire_tome", "星陨法杖 + 雷霆权杖 → 尖塔灭世星书"),
        SynthesisRecipe("wpn_shadow_scythe", "wpn_blood_greatsword", "wpn_mythic_crimson_reaper", "暗影巨镰 + 血月大剑 → 猩红血月收割者"),
        SynthesisRecipe("wpn_prism_railgun", "wpn_void_smg", "wpn_mythic_hyperion_beam", "棱镜轨道炮 + 虚空冲锋枪 → 终焉超频圣光炮")
    )

    fun templateById(id: String): WeaponTemplate =
        templates.firstOrNull { it.id == id } ?: templates.first()

    fun createStartingWeapon(weaponId: String): WeaponInstance {
        val tpl = templateById(weaponId)
        val initialAffix = when (tpl.type) {
            WeaponType.BLADE -> WeaponAffix.FURY
            WeaponType.PISTOL -> WeaponAffix.OVERCLOCK
            WeaponType.STAFF -> WeaponAffix.CHAIN_LIGHTNING
            WeaponType.SCYTHE -> WeaponAffix.VAMPIRIC
            else -> WeaponAffix.PIERCING
        }
        return WeaponInstance(
            uid = "start_${tpl.id}",
            template = tpl,
            rarity = WeaponRarity.RARE,
            affixes = listOf(initialAffix)
        )
    }

    fun rollWeaponDrop(floor: Int, luckBonus: Float, rng: Random): WeaponInstance {
        val pool = templates.filter { !it.isSynthesizedOnly }
        val template = pool[rng.nextInt(pool.size)]
        val roll = rng.nextFloat() + floor * 0.035f + luckBonus
        val rarity = when {
            roll > 1.25f -> WeaponRarity.LEGENDARY
            roll > 0.85f -> WeaponRarity.EPIC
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
     * Synthesizes two weapons: uses signature Mythic recipe if matched, otherwise performs
     * Universal Spire Forging into an upgraded higher-rarity weapon inheriting merged affixes.
     */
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

        // Universal synthesis upgrades rarity by one tier (up to MYTHIC) and selects stronger template or mythic pool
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
