package com.example.game.catalog

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.RarityEpic
import com.example.ui.theme.RarityLegendary
import com.example.ui.theme.RarityMythic
import com.example.ui.theme.RarityRare
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.random.Random

enum class EquipSlot(val label: String, val primaryLabel: String) {
    HELMET("战盔", "血量上限"),
    ARMOR("战甲", "护盾上限"),
    RING("徽戒", "基础攻击"),
    CORE("魂核", "暴击率")
}

enum class EquipSetKind(
    val id: String,
    val label: String,
    val twoPieceDesc: String,
    val fourPieceDesc: String,
    val accentColor: Color
) {
    NONE("none", "散件", "", "", Color(0xFF94A3B8)),
    BLOOD_MOON("blood_moon", "血月狂澜", "2件：攻击力 +12%，血量上限 +30", "4件：击杀回复血量 +3；血量低于50%时攻击力额外 +20%", Color(0xFFFF2E63)),
    FROST_STAR("frost_star", "极寒星轨", "2件：护盾上限 +25，暴击率 +5%", "4件：普攻额外 +20% 冰霜减速触发率，融化反应伤害额外 +25%", Color(0xFF67E8F9)),
    THUNDER_CORE("thunder_core", "雷鸣过载", "2件：攻击速度 +10%，暴击伤害 +18%", "4件：暴击额外 +25% 雷链触发率，超导冲击范围扩大", Color(0xFFC084FC)),
    ASTRAL_SOVEREIGN("astral_sovereign", "星界主宰", "2件：技能冷却缩减 +8%，蓝量回复速度 +12%", "4件：技能释放后回复 15% 护盾并提升 15% 移动速度(3秒)", Color(0xFFFFB830))
}

data class ActiveEquipSetBonus(
    val setKind: EquipSetKind,
    val count: Int,
    val has2pc: Boolean,
    val has4pc: Boolean
)

enum class EquipRarity(
    val label: String,
    val color: Color,
    val affixCount: Int,
    val primaryMult: Float,
    val affixRollFloor: Float,
    val dismantleShards: Long,
    val rerollBaseCost: Long,
    val shopPrice: Long
) {
    RARE("精良", RarityRare, 1, 1.0f, 0.15f, 60L, 220L, 320L),
    EPIC("史诗", RarityEpic, 2, 1.38f, 0.30f, 180L, 420L, 1_800L),
    LEGENDARY("传说", RarityLegendary, 3, 1.85f, 0.48f, 900L, 950L, 8_800L),
    MYTHIC("神话", RarityMythic, 4, 2.45f, 0.65f, 4_500L, 2_400L, 36_000L)
}

/** 20 equipment affixes covering offense, survivability, utility, and elemental builds. */
enum class EquipAffixType(
    val label: String,
    val isPercent: Boolean,
    val minVal: Float,
    val maxVal: Float
) {
    ATK_PCT("攻击力", true, 3f, 14f),
    CRIT_RATE("暴击率", true, 2f, 9f),
    CRIT_DMG("暴击伤害", true, 8f, 36f),
    FIRE_RATE("攻击速度", true, 3f, 12f),
    MAX_HP("血量上限", false, 12f, 56f),
    MAX_SHIELD("护盾上限", false, 8f, 38f),
    MOVE_SPEED("移动速度", true, 2f, 10f),
    SKILL_CDR("技能冷却缩减", true, 3f, 13f),
    ENERGY_REGEN("蓝量回复速度", true, 4f, 18f),
    VAMP_ON_KILL("击杀回复血量", false, 1f, 5f),
    SHARD_BONUS("魂晶掉率", true, 6f, 24f),
    LUCK("极品幸运", true, 3f, 14f),
    // v1.5.0 +8 new equipment affixes
    DAMAGE_REDUCTION("伤害减免", true, 2f, 8f),
    SKILL_DMG_PCT("技能伤害", true, 5f, 20f),
    BOSS_DMG_PCT("首领伤害", true, 4f, 18f),
    DASH_CDR_PCT("闪避冷却缩减", true, 3f, 12f),
    GOLD_GAIN_PCT("金币收益", true, 6f, 25f),
    MAX_ENERGY("蓝量上限", false, 10f, 45f),
    SHIELD_REGEN_PCT("回盾速度", true, 5f, 20f),
    ELEMENTAL_DMG_PCT("元素伤害", true, 4f, 16f);

    fun formatValue(value: Float): String = if (isPercent) {
        "+${String.format(Locale.US, "%.1f", value)}%"
    } else {
        "+${value.roundToInt()}"
    }
}

data class EquipAffixRoll(
    val type: EquipAffixType,
    val value: Float,
    val tier: Int // 1..4 (T4 = golden god-roll)
) {
    fun displayText(): String = "${type.label} ${type.formatValue(value)}"
}

data class EquipmentItem(
    val uid: String,
    val name: String,
    val slot: EquipSlot,
    val rarity: EquipRarity,
    val primaryValue: Float,
    val enhanceLevel: Int = 0,
    val affixes: List<EquipAffixRoll>,
    val lockedAffixIndex: Int = -1,
    val setKind: EquipSetKind = EquipSetKind.NONE
) {
    val effectivePrimary: Float
        get() = primaryAtLevel(enhanceLevel)

    fun primaryAtLevel(level: Int): Float = primaryValue * (1f + level.coerceAtLeast(0) * 0.10f)

    fun nextEnhancePrimaryValue(): Float = primaryAtLevel((enhanceLevel + 1).coerceAtMost(MAX_ENHANCE_LEVEL))

    val displayName: String
        get() = if (enhanceLevel > 0) "+${enhanceLevel} ${name}" else name

    fun primaryValueText(value: Float = effectivePrimary): String = when (slot) {
        EquipSlot.HELMET, EquipSlot.ARMOR -> "+${value.roundToInt()}"
        EquipSlot.RING, EquipSlot.CORE -> "+${String.format(Locale.US, "%.1f", value)}%"
    }

    fun primaryDisplayText(): String = "${slot.primaryLabel} ${primaryValueText()}"

    fun enhanceCost(): Long {
        val lv = enhanceLevel.coerceAtLeast(0).toDouble()
        val base = 90.0 + rarity.ordinal * 65.0
        val raw = base * (lv + 1.0).pow(1.40) * 1.24.pow(lv)
        return ((raw / 10.0).roundToLong() * 10L).coerceAtLeast(90L)
    }

    fun rerollCost(): Long = rarity.rerollBaseCost + if (affixes.size > 1 && lockedAffixIndex in affixes.indices) 180L else 0L

    fun powerScore(): Int {
        val base = (rarity.ordinal + 1) * 120 + enhanceLevel * 28
        val affixSum = affixes.sumOf { it.tier * 32 }
        return base + affixSum
    }

    companion object {
        const val MAX_ENHANCE_LEVEL = 10
    }
}

data class ShopEquipmentOffer(
    val offerId: String,
    val item: EquipmentItem,
    val priceShards: Long,
    val sold: Boolean = false
)

data class EquipmentStatTotals(
    val atkPct: Float = 0f,
    val critRatePct: Float = 0f,
    val critDmgPct: Float = 0f,
    val fireRatePct: Float = 0f,
    val bonusHp: Int = 0,
    val bonusShield: Int = 0,
    val moveSpeedPct: Float = 0f,
    val skillCdrPct: Float = 0f,
    val energyRegenPct: Float = 0f,
    val vampOnKill: Int = 0,
    val shardBonusPct: Float = 0f,
    val luckPct: Float = 0f,
    val damageReductionPct: Float = 0f,
    val skillDmgPct: Float = 0f,
    val bossDmgPct: Float = 0f,
    val dashCdrPct: Float = 0f,
    val goldGainPct: Float = 0f,
    val bonusEnergy: Int = 0,
    val shieldRegenPct: Float = 0f,
    val elementalDmgPct: Float = 0f,
    val activeSets: List<ActiveEquipSetBonus> = emptyList(),
    val activeSetFourPieceIds: Set<String> = emptySet()
)

object EquipmentCatalog {
    const val MYSTERY_BOX_PRICE = 180L
    const val SHOP_REFRESH_PRICE = 60L
    const val MAX_STASH_SIZE = 48

    const val MYSTERY_MYTHIC_RATE = 0.0006f
    const val MYSTERY_LEGENDARY_RATE = 0.0060f
    const val SHOP_MYTHIC_RATE = 0.0008f
    const val SHOP_LEGENDARY_RATE = 0.0080f

    private val namesBySlot: Map<EquipSlot, List<String>> = mapOf(
        EquipSlot.HELMET to listOf("苍穹视界盔", "血月铁冠", "星骸角盔", "零号战术镜", "永夜王冠"),
        EquipSlot.ARMOR to listOf("幻刃轻甲", "虚空织纹披风", "猩红圣殿重铠", "星界光盾外骨骼", "终焉龙鳞甲"),
        EquipSlot.RING to listOf("裂隙印戒", "嗜血伯爵指环", "超频线圈徽戒", "命运双星环", "尖塔主宰之戒"),
        EquipSlot.CORE to listOf("极寒反应核", "深渊心跳魂核", "星陨奇点核心", "雷霆过载结晶", "永恒尖塔原核")
    )

    private fun basePrimaryForSlot(slot: EquipSlot): Float = when (slot) {
        EquipSlot.HELMET -> 18f
        EquipSlot.ARMOR -> 14f
        EquipSlot.RING -> 5.5f
        EquipSlot.CORE -> 3.2f
    }

    fun tryRollInRunDrop(
        floor: Int,
        isElite: Boolean,
        isBoss: Boolean,
        luckBonus: Float,
        rng: Random,
        isOverlord: Boolean = false
    ): EquipmentItem? {
        val baseChance = when {
            isOverlord -> 0.40f
            isBoss -> 0.15f
            isElite -> 0.035f
            else -> 0.006f
        }
        val effectiveChance = (baseChance * (1f + floor * 0.02f + luckBonus * 0.45f)).coerceAtMost(
            when {
                isOverlord -> 0.55f
                isBoss -> 0.25f
                isElite -> 0.065f
                else -> 0.012f
            }
        )
        if (rng.nextFloat() > effectiveChance) return null

        val r = rng.nextFloat()
        val mythicChance = when {
            isOverlord -> 0.0020f
            isBoss -> 0.0009f
            isElite -> 0.0006f
            else -> 0.0004f
        }
        val legendaryChance = when {
            isOverlord -> 0.0200f
            isBoss -> 0.0090f
            isElite -> 0.0065f
            else -> 0.0040f
        }
        val epicChance = when {
            isOverlord -> 0.32f
            isBoss -> 0.22f
            isElite -> 0.16f
            else -> 0.12f
        }
        val rarity = when {
            r < mythicChance -> EquipRarity.MYTHIC
            r < mythicChance + legendaryChance -> EquipRarity.LEGENDARY
            r < mythicChance + legendaryChance + epicChance -> EquipRarity.EPIC
            else -> EquipRarity.RARE
        }
        return generateEquipment(slot = EquipSlot.entries[rng.nextInt(EquipSlot.entries.size)], rarity = rarity, rng = rng)
    }

    fun rollMysteryBox(rng: Random = Random.Default): EquipmentItem {
        val r = rng.nextFloat()
        val rarity = when {
            r < MYSTERY_MYTHIC_RATE -> EquipRarity.MYTHIC
            r < MYSTERY_MYTHIC_RATE + MYSTERY_LEGENDARY_RATE -> EquipRarity.LEGENDARY
            r < MYSTERY_MYTHIC_RATE + MYSTERY_LEGENDARY_RATE + 0.16f -> EquipRarity.EPIC
            else -> EquipRarity.RARE
        }
        return generateEquipment(slot = EquipSlot.entries[rng.nextInt(EquipSlot.entries.size)], rarity = rarity, rng = rng)
    }

    fun generateBlackMarketStock(rng: Random = Random.Default): List<ShopEquipmentOffer> {
        val slots = EquipSlot.entries.shuffled(rng).take(3)
        return slots.mapIndexed { idx, slot ->
            val r = rng.nextFloat()
            val rarity = when {
                r < SHOP_MYTHIC_RATE -> EquipRarity.MYTHIC
                r < SHOP_MYTHIC_RATE + SHOP_LEGENDARY_RATE -> EquipRarity.LEGENDARY
                r < SHOP_MYTHIC_RATE + SHOP_LEGENDARY_RATE + 0.22f -> EquipRarity.EPIC
                else -> EquipRarity.RARE
            }
            val item = generateEquipment(slot = slot, rarity = rarity, rng = rng)
            ShopEquipmentOffer(
                offerId = "shop_${System.nanoTime()}_${idx}",
                item = item,
                priceShards = rarity.shopPrice,
                sold = false
            )
        }
    }

    fun generateEquipment(
        slot: EquipSlot,
        rarity: EquipRarity,
        rng: Random = Random.Default
    ): EquipmentItem {
        val names = namesBySlot[slot].orEmpty()
        val baseName = names[rng.nextInt(names.size)]
        val primary = basePrimaryForSlot(slot) * rarity.primaryMult * (0.94f + rng.nextFloat() * 0.14f)
        val affixTypes = EquipAffixType.entries.shuffled(rng).take(rarity.affixCount)
        val affixes = affixTypes.map { rollAffix(it, rarity, rng) }
        val nonNoneSets = EquipSetKind.entries.filter { it != EquipSetKind.NONE }
        val setChance = when (rarity) {
            EquipRarity.RARE -> 0.55f
            EquipRarity.EPIC -> 0.75f
            EquipRarity.LEGENDARY, EquipRarity.MYTHIC -> 1.0f
        }
        val setKind = if (rng.nextFloat() < setChance) nonNoneSets[rng.nextInt(nonNoneSets.size)] else EquipSetKind.NONE
        return EquipmentItem(
            uid = "eq_${System.nanoTime()}_${rng.nextInt(10000, 99999)}",
            name = baseName,
            slot = slot,
            rarity = rarity,
            primaryValue = (primary * 10f).roundToInt() / 10f,
            enhanceLevel = 0,
            affixes = affixes,
            lockedAffixIndex = -1,
            setKind = setKind
        )
    }

    fun rerollAffixes(item: EquipmentItem, rng: Random = Random.Default): EquipmentItem {
        val lockIdx = if (item.rarity.affixCount > 1 && item.lockedAffixIndex in item.affixes.indices) {
            item.lockedAffixIndex
        } else -1
        val lockedRoll = if (lockIdx >= 0) item.affixes[lockIdx] else null
        val availableTypes = EquipAffixType.entries
            .filter { lockedRoll == null || it != lockedRoll.type }
            .shuffled(rng)
            .toMutableList()
        val newAffixes = List(item.rarity.affixCount) { idx ->
            if (idx == lockIdx && lockedRoll != null) {
                lockedRoll
            } else {
                val nextType = if (availableTypes.isNotEmpty()) availableTypes.removeAt(0) else EquipAffixType.ATK_PCT
                rollAffix(nextType, item.rarity, rng)
            }
        }
        return item.copy(affixes = newAffixes)
    }

    private fun rollAffix(type: EquipAffixType, rarity: EquipRarity, rng: Random): EquipAffixRoll {
        val raw = rng.nextFloat()
        val curved = raw * raw * 0.45f + raw * 0.55f
        val norm = (rarity.affixRollFloor + curved * (1f - rarity.affixRollFloor)).coerceIn(0.05f, 1f)
        val value = type.minVal + (type.maxVal - type.minVal) * norm
        val rounded = if (type.isPercent) (value * 10f).roundToInt() / 10f else value.roundToInt().toFloat().coerceAtLeast(1f)
        val tier = when {
            norm >= 0.84f -> 4
            norm >= 0.62f -> 3
            norm >= 0.38f -> 2
            else -> 1
        }
        return EquipAffixRoll(type = type, value = rounded, tier = tier)
    }

    fun aggregateTotals(equipped: Collection<EquipmentItem>): EquipmentStatTotals {
        var atkPct = 0f
        var critRate = 0f
        var critDmg = 0f
        var fireRate = 0f
        var hp = 0f
        var shield = 0f
        var moveSpeed = 0f
        var skillCdr = 0f
        var energyRegen = 0f
        var vamp = 0f
        var shard = 0f
        var luck = 0f
        var dr = 0f
        var skillDmg = 0f
        var bossDmg = 0f
        var dashCdr = 0f
        var goldGain = 0f
        var bonusEnergy = 0f
        var shieldRegen = 0f
        var elementalDmg = 0f

        val setCounts = mutableMapOf<EquipSetKind, Int>()
        for (item in equipped) {
            if (item.setKind != EquipSetKind.NONE) {
                setCounts[item.setKind] = (setCounts[item.setKind] ?: 0) + 1
            }
            when (item.slot) {
                EquipSlot.HELMET -> hp += item.effectivePrimary
                EquipSlot.ARMOR -> shield += item.effectivePrimary
                EquipSlot.RING -> atkPct += item.effectivePrimary
                EquipSlot.CORE -> critRate += item.effectivePrimary
            }
            for (af in item.affixes) {
                when (af.type) {
                    EquipAffixType.ATK_PCT -> atkPct += af.value
                    EquipAffixType.CRIT_RATE -> critRate += af.value
                    EquipAffixType.CRIT_DMG -> critDmg += af.value
                    EquipAffixType.FIRE_RATE -> fireRate += af.value
                    EquipAffixType.MAX_HP -> hp += af.value
                    EquipAffixType.MAX_SHIELD -> shield += af.value
                    EquipAffixType.MOVE_SPEED -> moveSpeed += af.value
                    EquipAffixType.SKILL_CDR -> skillCdr += af.value
                    EquipAffixType.ENERGY_REGEN -> energyRegen += af.value
                    EquipAffixType.VAMP_ON_KILL -> vamp += af.value
                    EquipAffixType.SHARD_BONUS -> shard += af.value
                    EquipAffixType.LUCK -> luck += af.value
                    EquipAffixType.DAMAGE_REDUCTION -> dr += af.value
                    EquipAffixType.SKILL_DMG_PCT -> skillDmg += af.value
                    EquipAffixType.BOSS_DMG_PCT -> bossDmg += af.value
                    EquipAffixType.DASH_CDR_PCT -> dashCdr += af.value
                    EquipAffixType.GOLD_GAIN_PCT -> goldGain += af.value
                    EquipAffixType.MAX_ENERGY -> bonusEnergy += af.value
                    EquipAffixType.SHIELD_REGEN_PCT -> shieldRegen += af.value
                    EquipAffixType.ELEMENTAL_DMG_PCT -> elementalDmg += af.value
                }
            }
        }
        val activeSets = mutableListOf<ActiveEquipSetBonus>()
        val fourPieceIds = mutableSetOf<String>()
        for ((setKind, count) in setCounts) {
            if (count >= 2) {
                val has4 = count >= 4
                activeSets.add(ActiveEquipSetBonus(setKind, count, has2pc = true, has4pc = has4))
                when (setKind) {
                    EquipSetKind.BLOOD_MOON -> {
                        atkPct += 12f
                        hp += 30f
                        if (has4) {
                            vamp += 3f
                            fourPieceIds.add(setKind.id)
                        }
                    }
                    EquipSetKind.FROST_STAR -> {
                        shield += 25f
                        critRate += 5f
                        if (has4) fourPieceIds.add(setKind.id)
                    }
                    EquipSetKind.THUNDER_CORE -> {
                        fireRate += 10f
                        critDmg += 18f
                        if (has4) fourPieceIds.add(setKind.id)
                    }
                    EquipSetKind.ASTRAL_SOVEREIGN -> {
                        skillCdr += 8f
                        energyRegen += 12f
                        if (has4) fourPieceIds.add(setKind.id)
                    }
                    EquipSetKind.NONE -> Unit
                }
            }
        }
        return EquipmentStatTotals(
            atkPct = atkPct,
            critRatePct = critRate,
            critDmgPct = critDmg,
            fireRatePct = fireRate,
            bonusHp = hp.roundToInt(),
            bonusShield = shield.roundToInt(),
            moveSpeedPct = moveSpeed,
            skillCdrPct = skillCdr.coerceAtMost(45f),
            energyRegenPct = energyRegen,
            vampOnKill = vamp.roundToInt(),
            shardBonusPct = shard,
            luckPct = luck,
            damageReductionPct = dr.coerceAtMost(24f),
            skillDmgPct = skillDmg,
            bossDmgPct = bossDmg,
            dashCdrPct = dashCdr.coerceAtMost(24f),
            goldGainPct = goldGain,
            bonusEnergy = bonusEnergy.roundToInt(),
            shieldRegenPct = shieldRegen,
            elementalDmgPct = elementalDmg,
            activeSets = activeSets,
            activeSetFourPieceIds = fourPieceIds
        )
    }
}
