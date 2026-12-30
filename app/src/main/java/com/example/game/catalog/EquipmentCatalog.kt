package com.example.game.catalog

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.RarityEpic
import com.example.ui.theme.RarityLegendary
import com.example.ui.theme.RarityMythic
import com.example.ui.theme.RarityRare
import kotlin.math.roundToInt
import kotlin.random.Random

enum class EquipSlot(val label: String, val primaryLabel: String, val primaryUnit: String) {
    HELMET("战盔", "生命上限", ""),
    ARMOR("战甲", "护盾上限", ""),
    RING("徽戒", "基础攻击", "%"),
    CORE("魂核", "暴击率", "%")
}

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
    RARE("精良", RarityRare, 1, 1.0f, 0.15f, 40L, 140L, 750L),
    EPIC("史诗", RarityEpic, 2, 1.38f, 0.30f, 95L, 240L, 1350L),
    LEGENDARY("传说", RarityLegendary, 3, 1.85f, 0.48f, 210L, 380L, 2400L),
    MYTHIC("神话", RarityMythic, 4, 2.45f, 0.65f, 420L, 580L, 4200L)
}

enum class EquipAffixType(
    val label: String,
    val isPercent: Boolean,
    val minVal: Float,
    val maxVal: Float
) {
    ATK_PCT("攻击力", true, 3f, 14f),
    CRIT_RATE("暴击率", true, 2f, 9f),
    CRIT_DMG("暴击伤害", true, 8f, 36f),
    FIRE_RATE("攻速", true, 3f, 12f),
    MAX_HP("生命上限", false, 12f, 56f),
    MAX_SHIELD("护盾上限", false, 8f, 38f),
    MOVE_SPEED("移速", true, 2f, 10f),
    SKILL_CDR("技能急速", true, 3f, 13f),
    ENERGY_REGEN("回蓝效率", true, 6f, 24f),
    VAMP_ON_KILL("击杀回血", false, 1f, 5f),
    SHARD_BONUS("魂晶掉率", true, 6f, 24f),
    LUCK("极品幸运", true, 3f, 14f);

    fun formatValue(value: Float): String = if (isPercent) {
        "+${String.format("%.1f", value)}%"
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
    val lockedAffixIndex: Int = -1
) {
    val effectivePrimary: Float
        get() = primaryValue * (1f + enhanceLevel * 0.10f)

    val displayName: String
        get() = if (enhanceLevel > 0) "+$enhanceLevel $name" else name

    fun primaryDisplayText(): String = when (slot) {
        EquipSlot.HELMET, EquipSlot.ARMOR -> "${slot.primaryLabel} +${effectivePrimary.roundToInt()}"
        EquipSlot.RING, EquipSlot.CORE -> "${slot.primaryLabel} +${String.format("%.1f", effectivePrimary)}%"
    }

    fun enhanceCost(): Long = 180L + enhanceLevel * 160L + enhanceLevel * enhanceLevel * 35L + rarity.ordinal * 140L

    fun rerollCost(): Long = rarity.rerollBaseCost + if (lockedAffixIndex in affixes.indices) 180L else 0L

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
    val luckPct: Float = 0f
)

object EquipmentCatalog {
    const val MYSTERY_BOX_PRICE = 680L
    const val SHOP_REFRESH_PRICE = 150L
    const val MAX_STASH_SIZE = 48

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

    /**
     * Ultra-rare in-run drop chance:
     * Normal enemy 0.8%, Elite 4.5%, Boss 18%, gently scaled by floor & luck.
     */
    fun tryRollInRunDrop(
        floor: Int,
        isElite: Boolean,
        isBoss: Boolean,
        luckBonus: Float,
        rng: Random
    ): EquipmentItem? {
        val baseChance = when {
            isBoss -> 0.18f
            isElite -> 0.045f
            else -> 0.008f
        }
        val effectiveChance = (baseChance * (1f + floor * 0.025f + luckBonus * 0.6f)).coerceAtMost(
            when {
                isBoss -> 0.32f
                isElite -> 0.09f
                else -> 0.018f
            }
        )
        if (rng.nextFloat() > effectiveChance) return null

        val rarityRoll = rng.nextFloat() + (if (isBoss) 0.16f else if (isElite) 0.06f else 0f) + floor * 0.008f
        val rarity = when {
            rarityRoll > 0.992f -> EquipRarity.MYTHIC
            rarityRoll > 0.895f -> EquipRarity.LEGENDARY
            rarityRoll > 0.60f -> EquipRarity.EPIC
            else -> EquipRarity.RARE
        }
        return generateEquipment(slot = EquipSlot.entries[rng.nextInt(EquipSlot.entries.size)], rarity = rarity, rng = rng)
    }

    fun rollMysteryBox(rng: Random = Random.Default): EquipmentItem {
        val r = rng.nextFloat()
        val rarity = when {
            r > 0.975f -> EquipRarity.MYTHIC
            r > 0.87f -> EquipRarity.LEGENDARY
            r > 0.54f -> EquipRarity.EPIC
            else -> EquipRarity.RARE
        }
        return generateEquipment(slot = EquipSlot.entries[rng.nextInt(EquipSlot.entries.size)], rarity = rarity, rng = rng)
    }

    fun generateBlackMarketStock(rng: Random = Random.Default): List<ShopEquipmentOffer> {
        val slots = EquipSlot.entries.shuffled(rng).take(3)
        return slots.mapIndexed { idx, slot ->
            val r = rng.nextFloat()
            val rarity = when {
                idx == 2 && r > 0.82f -> EquipRarity.MYTHIC
                idx == 2 || r > 0.55f -> EquipRarity.LEGENDARY
                else -> EquipRarity.EPIC
            }
            val item = generateEquipment(slot = slot, rarity = rarity, rng = rng)
            ShopEquipmentOffer(
                offerId = "shop_${System.nanoTime()}_$idx",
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
        return EquipmentItem(
            uid = "eq_${System.nanoTime()}_${rng.nextInt(10000, 99999)}",
            name = baseName,
            slot = slot,
            rarity = rarity,
            primaryValue = (primary * 10f).roundToInt() / 10f,
            enhanceLevel = 0,
            affixes = affixes,
            lockedAffixIndex = -1
        )
    }

    fun rerollAffixes(item: EquipmentItem, rng: Random = Random.Default): EquipmentItem {
        val lockIdx = item.lockedAffixIndex.takeIf { it in item.affixes.indices } ?: -1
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
        // Skew slightly toward mid-rolls so T4 god-rolls feel truly exciting to farm!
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

        for (item in equipped) {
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
            luckPct = luck
        )
    }
}
