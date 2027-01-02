package com.example.game.catalog

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.RarityEpic
import com.example.ui.theme.RarityLegendary
import com.example.ui.theme.RarityMythic
import com.example.ui.theme.RarityRare
import kotlin.random.Random

enum class SkillSlotType(val label: String) {
    ACTIVE("技能"),
    ULTIMATE("奥义")
}

enum class SkillRarity(val label: String, val color: Color, val goldPrice: Int) {
    SIGNATURE("本命", RarityRare, 1600),
    EPIC("史诗秘籍", RarityEpic, 1600),
    LEGENDARY("传说秘籍", RarityLegendary, 3200),
    MYTHIC("神话秘籍", RarityMythic, 5800)
}

data class SkillSpec(
    val id: String,
    val name: String,
    val desc: String,
    val cooldown: Float,
    val rarity: SkillRarity,
    val accentColor: Color,
    val isBookExclusive: Boolean = false,
    val slotType: SkillSlotType = SkillSlotType.ACTIVE,
    val heroId: String? = null,
    val energyCost: Int = 20
)

enum class MerchantOfferKind {
    HEAL_POTION,
    SHIELD_CELL,
    ENERGY_ELIXIR,
    FIELD_KIT,
    WEAPON_SALE,
    RELIC_BUFF,
    WEAPON_ENCHANT,
    STAT_ATK_ELIXIR,
    STAT_CRIT_ELIXIR,
    MAX_HP_TONIC,
    MAX_ENERGY_TONIC,
    SHARD_POUCH,
    SKILL_BOOK
}

data class InRunShopOffer(
    val id: String,
    val title: String,
    val desc: String,
    val goldPrice: Int,
    val accentColor: Color,
    val skillBook: SkillSpec? = null,
    val healAmount: Int = 0,
    val energyAmount: Int = 0,
    val shieldAmount: Int = 0,
    val healPct: Float = 0f,
    val shieldPct: Float = 0f,
    val sold: Boolean = false,
    val kind: MerchantOfferKind = MerchantOfferKind.HEAL_POTION,
    val weapon: WeaponInstance? = null,
    val relic: RoguelikeRelic? = null,
    val bonusMaxHp: Int = 0,
    val bonusMaxEnergy: Int = 0,
    val bonusAtkPct: Float = 0f,
    val bonusCritPct: Float = 0f,
    val enchantPlus: Int = 0,
    val shardAmount: Int = 0
)

/**
 * Modular catalog of 22 active & ultimate skills:
 * - 8 default hero signature skills (1 active + 1 ultimate per hero)
 * - 6 universal Skill Book skills (4 active + 2 ultimate)
 * - 8 hero-exclusive Skill Book skills (1 legendary active + 1 mythic ultimate per hero)
 */
object SkillCatalog {
    val allSkills: List<SkillSpec> = listOf(
        // --- 8 Default Hero Signature Skills ---
        SkillSpec(
            id = "sk_phantom_slash",
            name = "幻影闪斩",
            desc = "无敌瞬斩穿刺敌阵，迸发5道高暴击穿透霜蓝剑气并冰缓敌群。",
            cooldown = 7.5f,
            rarity = SkillRarity.SIGNATURE,
            accentColor = Color(0xFF00F0FF),
            slotType = SkillSlotType.ACTIVE,
            energyCost = 22
        ),
        SkillSpec(
            id = "sk_sword_domain",
            name = "剑域裁决",
            desc = "【奥义】18道霜蓝巨剑环绕爆射并降下两轮冰刃风暴，开启5秒疾风与攻速超频！",
            cooldown = 22.0f,
            rarity = SkillRarity.SIGNATURE,
            accentColor = Color(0xFF38BDF8),
            slotType = SkillSlotType.ULTIMATE,
            energyCost = 38
        ),
        SkillSpec(
            id = "sk_bullet_storm",
            name = "火力倾泻",
            desc = "5.5秒零耗蓝超频连射，同步齐射12枚高爆追踪导弹轰击敌阵。",
            cooldown = 9.0f,
            rarity = SkillRarity.SIGNATURE,
            accentColor = Color(0xFFFF4D6D),
            slotType = SkillSlotType.ACTIVE,
            energyCost = 20
        ),
        SkillSpec(
            id = "sk_orbital_barrage",
            name = "轨道炮轰",
            desc = "【奥义】呼叫9发越障高爆空袭榴弹覆盖轰炸，同时倾泻8枚追踪微型飞弹焚灭战场！",
            cooldown = 24.0f,
            rarity = SkillRarity.SIGNATURE,
            accentColor = Color(0xFFFF6B35),
            slotType = SkillSlotType.ULTIMATE,
            energyCost = 40
        ),
        SkillSpec(
            id = "sk_starfall_thunder",
            name = "星陨雷狱",
            desc = "展开秘术星阵对大范围敌群降下双段连锁紫雷，冰冻减速并重创目标。",
            cooldown = 8.5f,
            rarity = SkillRarity.SIGNATURE,
            accentColor = Color(0xFFB366FF),
            slotType = SkillSlotType.ACTIVE,
            energyCost = 24
        ),
        SkillSpec(
            id = "sk_blackhole_singularity",
            name = "黑洞奇点",
            desc = "【奥义】引爆超大范围星界引力奇点，强力聚怪并释放紫雷坍缩与12道星辉震波！",
            cooldown = 23.0f,
            rarity = SkillRarity.SIGNATURE,
            accentColor = Color(0xFFE879F9),
            slotType = SkillSlotType.ULTIMATE,
            energyCost = 40
        ),
        SkillSpec(
            id = "sk_crimson_aegis",
            name = "猩红庇护",
            desc = "震碎周围320px内全部敌方弹幕、回复70%护盾并开启5秒强效吸血。",
            cooldown = 9.5f,
            rarity = SkillRarity.SIGNATURE,
            accentColor = Color(0xFFFF2E63),
            slotType = SkillSlotType.ACTIVE,
            energyCost = 22
        ),
        SkillSpec(
            id = "sk_blood_moon",
            name = "血月降临",
            desc = "【奥义】双层360°血镰灭世横扫并射出16道穿透血月刃，清弹回血并开启4秒强效吸血！",
            cooldown = 24.0f,
            rarity = SkillRarity.SIGNATURE,
            accentColor = Color(0xFFFF1E56),
            slotType = SkillSlotType.ULTIMATE,
            energyCost = 38
        ),

        // --- 6 Universal Skill Book Exclusive Skills ---
        SkillSpec(
            id = "sk_astral_blades",
            name = "万剑归宗",
            desc = "召唤14柄星界飞剑自动锁敌穿刺斩杀，附带冰霜减速与高额暴击！",
            cooldown = 10.0f,
            rarity = SkillRarity.EPIC,
            accentColor = Color(0xFF67E8F9),
            isBookExclusive = true,
            slotType = SkillSlotType.ACTIVE,
            energyCost = 24
        ),
        SkillSpec(
            id = "sk_dragon_breath",
            name = "赤龙吐息",
            desc = "沿瞄准方向喷射贯穿整张战场的毁灭龙炎扇形洪流，持续灼烧融化敌阵！",
            cooldown = 9.8f,
            rarity = SkillRarity.EPIC,
            accentColor = Color(0xFFFF8C42),
            isBookExclusive = true,
            slotType = SkillSlotType.ACTIVE,
            energyCost = 26
        ),
        SkillSpec(
            id = "sk_thunder_emperor",
            name = "九霄神雷",
            desc = "召唤雷帝天罚轰击全屏所有敌人，触发连锁电弧并造成高额雷击伤害！",
            cooldown = 11.0f,
            rarity = SkillRarity.EPIC,
            accentColor = Color(0xFFC084FC),
            isBookExclusive = true,
            slotType = SkillSlotType.ACTIVE,
            energyCost = 25
        ),
        SkillSpec(
            id = "sk_time_fracture",
            name = "时停裂界",
            desc = "抹除全屏敌方弹幕并冰封400px内敌群，降下6道次元斩击同时回满护盾！",
            cooldown = 12.0f,
            rarity = SkillRarity.LEGENDARY,
            accentColor = Color(0xFF00F0FF),
            isBookExclusive = true,
            slotType = SkillSlotType.ACTIVE,
            energyCost = 28
        ),
        SkillSpec(
            id = "sk_phoenix_nova",
            name = "炽凰涅槃",
            desc = "【奥义】绽放24道炽凰烈羽与全屏火浪清弹，灼烧全场并回复45%最大生命！",
            cooldown = 26.0f,
            rarity = SkillRarity.LEGENDARY,
            accentColor = Color(0xFFFFB830),
            isBookExclusive = true,
            slotType = SkillSlotType.ULTIMATE,
            energyCost = 44
        ),
        SkillSpec(
            id = "sk_void_cataclysm",
            name = "终焉星爆",
            desc = "【神话奥义】抹除全屏弹幕，超强引力坍缩聚怪并引爆毁天灭地的星界大爆炸！",
            cooldown = 30.0f,
            rarity = SkillRarity.MYTHIC,
            accentColor = Color(0xFFFF2E63),
            isBookExclusive = true,
            slotType = SkillSlotType.ULTIMATE,
            energyCost = 48
        ),

        // --- 8 Hero-Exclusive Skill Books (1 Legendary Active + 1 Mythic Ultimate per Hero) ---
        SkillSpec(
            id = "sk_iceya_glacial_rift",
            name = "极冰次元斩",
            desc = "【艾希亚专属】极寒瞬身三连弧斩，迸发9道穿透冰晶剑刃并冻结周围敌群。",
            cooldown = 10.8f,
            rarity = SkillRarity.LEGENDARY,
            accentColor = Color(0xFF38BDF8),
            isBookExclusive = true,
            slotType = SkillSlotType.ACTIVE,
            heroId = "iceya",
            energyCost = 27
        ),
        SkillSpec(
            id = "sk_iceya_absolute_zero",
            name = "霜月零度绝界",
            desc = "【艾希亚神话奥义】展开绝对零度结界抹除弹幕、冻结全屏敌人并降下20道碎冰终斩！",
            cooldown = 28.0f,
            rarity = SkillRarity.MYTHIC,
            accentColor = Color(0xFF67E8F9),
            isBookExclusive = true,
            slotType = SkillSlotType.ULTIMATE,
            heroId = "iceya",
            energyCost = 46
        ),
        SkillSpec(
            id = "sk_lumina_drone_array",
            name = "相位浮游炮阵",
            desc = "【露米娜专属】展开6秒超频火力并部署14发追踪激光飞弹撕碎防线。",
            cooldown = 11.0f,
            rarity = SkillRarity.LEGENDARY,
            accentColor = Color(0xFFFF7A45),
            isBookExclusive = true,
            slotType = SkillSlotType.ACTIVE,
            heroId = "lumina",
            energyCost = 26
        ),
        SkillSpec(
            id = "sk_lumina_supernova_strike",
            name = "超新星轨道天罚",
            desc = "【露米娜神话奥义】清空敌方弹幕，倾泻10发巨型越障超新星核爆并开启6秒武器零蓝耗超频暴走！",
            cooldown = 29.0f,
            rarity = SkillRarity.MYTHIC,
            accentColor = Color(0xFFFFB830),
            isBookExclusive = true,
            slotType = SkillSlotType.ULTIMATE,
            heroId = "lumina",
            energyCost = 48
        ),
        SkillSpec(
            id = "sk_nova_astral_matrix",
            name = "星辰脉冲矩阵",
            desc = "【诺瓦专属】引爆12道环绕奥术星芒并降下雷电链轰击，同时回复35%护盾。",
            cooldown = 10.5f,
            rarity = SkillRarity.LEGENDARY,
            accentColor = Color(0xFFC084FC),
            isBookExclusive = true,
            slotType = SkillSlotType.ACTIVE,
            heroId = "nova",
            energyCost = 28
        ),
        SkillSpec(
            id = "sk_nova_akashic_galaxy",
            name = "阿卡西终焉星河",
            desc = "【诺瓦神话奥义】抹除弹幕并展开星河矩阵，全屏紫雷连锁轰炸、聚怪坍缩并回满护盾！",
            cooldown = 30.0f,
            rarity = SkillRarity.MYTHIC,
            accentColor = Color(0xFFE879F9),
            isBookExclusive = true,
            slotType = SkillSlotType.ULTIMATE,
            heroId = "nova",
            energyCost = 48
        ),
        SkillSpec(
            id = "sk_lilith_crimson_thorns",
            name = "绯红荆棘收割",
            desc = "【莉莉丝专属】震碎弹幕、回复55%护盾并释放10道吸血猩红荆棘斩穿刺敌阵。",
            cooldown = 11.2f,
            rarity = SkillRarity.LEGENDARY,
            accentColor = Color(0xFFFF2E63),
            isBookExclusive = true,
            slotType = SkillSlotType.ACTIVE,
            heroId = "lilith",
            energyCost = 26
        ),
        SkillSpec(
            id = "sk_lilith_eternal_requiem",
            name = "永夜血月葬歌",
            desc = "【莉莉丝神话奥义】献祭震碎全场弹幕，双环灭世血刃与全屏吸血镰影回复45%生命与全部护盾！",
            cooldown = 29.0f,
            rarity = SkillRarity.MYTHIC,
            accentColor = Color(0xFFFF1E56),
            isBookExclusive = true,
            slotType = SkillSlotType.ULTIMATE,
            heroId = "lilith",
            energyCost = 46
        )
    )

    val bookExclusiveSkills: List<SkillSpec> = allSkills.filter { it.isBookExclusive }

    fun byId(id: String): SkillSpec = allSkills.firstOrNull { it.id == id } ?: allSkills.first()

    fun canHeroEquip(skill: SkillSpec, heroId: String): Boolean =
        skill.heroId == null || skill.heroId == heroId

    fun duplicateRefundShards(rarity: SkillRarity): Int = when (rarity) {
        SkillRarity.EPIC -> 60
        SkillRarity.LEGENDARY -> 150
        SkillRarity.MYTHIC -> 350
        else -> 40
    }

    fun defaultSkill1ForHero(heroId: String): SkillSpec = when (heroId) {
        "iceya" -> byId("sk_phantom_slash")
        "lumina" -> byId("sk_bullet_storm")
        "nova" -> byId("sk_starfall_thunder")
        "lilith" -> byId("sk_crimson_aegis")
        else -> byId("sk_phantom_slash")
    }

    fun defaultSkill2ForHero(heroId: String): SkillSpec = when (heroId) {
        "iceya" -> byId("sk_sword_domain")
        "lumina" -> byId("sk_orbital_barrage")
        "nova" -> byId("sk_blackhole_singularity")
        "lilith" -> byId("sk_blood_moon")
        else -> byId("sk_sword_domain")
    }

    /**
     * Two-tier monster Skill Book drop honoring ultra-rare Legendary/Mythic & 2-3x higher Epic rates:
     * - High tier (Legendary / Mythic): Normal 0.012%, Elite 0.10%, Boss 0.50%
     * - Low tier (Epic): Normal 0.050%, Elite 0.42%, Boss 2.00%
     */
    fun tryRollMonsterSkillBook(
        floor: Int,
        isElite: Boolean,
        isBoss: Boolean,
        luckBonus: Float,
        rng: Random,
        currentHeroId: String = "",
        isOverlord: Boolean = false
    ): SkillSpec? {
        val overlordMult = if (isOverlord) 2.5f else 1.0f
        val scale = (1f + (floor - 1).coerceAtLeast(0) * 0.04f + luckBonus * 0.5f) * overlordMult
        val highChance = (when {
            isBoss -> 0.0050f
            isElite -> 0.0010f
            else -> 0.00012f
        } * scale).coerceAtMost(
            when {
                isOverlord -> 0.0320f
                isBoss -> 0.0110f
                isElite -> 0.0022f
                else -> 0.00025f
            }
        )
        if (rng.nextFloat() < highChance) {
            val targetRarity = if (rng.nextFloat() < 0.22f) SkillRarity.MYTHIC else SkillRarity.LEGENDARY
            return rollBookOfRarity(targetRarity, currentHeroId, rng)
        }

        val lowChance = (when {
            isBoss -> 0.0200f
            isElite -> 0.0042f
            else -> 0.00050f
        } * scale).coerceAtMost(
            when {
                isOverlord -> 0.0950f
                isBoss -> 0.0380f
                isElite -> 0.0085f
                else -> 0.0010f
            }
        )
        if (rng.nextFloat() < lowChance) {
            return rollBookOfRarity(SkillRarity.EPIC, currentHeroId, rng)
        }
        return null
    }

    fun rollBookByRarity(rng: Random, currentHeroId: String = ""): SkillSpec {
        val r = rng.nextFloat()
        val targetRarity = when {
            r < 0.08f -> SkillRarity.MYTHIC
            r < 0.35f -> SkillRarity.LEGENDARY
            else -> SkillRarity.EPIC
        }
        return rollBookOfRarity(targetRarity, currentHeroId, rng)
    }

    private fun rollBookOfRarity(targetRarity: SkillRarity, currentHeroId: String, rng: Random): SkillSpec {
        val ofRarity = bookExclusiveSkills.filter { it.rarity == targetRarity }.ifEmpty { bookExclusiveSkills }
        val universal = ofRarity.filter { it.heroId == null }
        val exclusive = ofRarity.filter { it.heroId != null }
        if (universal.isNotEmpty() && exclusive.isNotEmpty()) {
            return if (rng.nextFloat() < 0.50f) {
                universal[rng.nextInt(universal.size)]
            } else {
                val mine = exclusive.filter { it.heroId == currentHeroId }
                if (mine.isNotEmpty() && rng.nextFloat() < 0.50f) {
                    mine[rng.nextInt(mine.size)]
                } else {
                    exclusive[rng.nextInt(exclusive.size)]
                }
            }
        }
        return ofRarity[rng.nextInt(ofRarity.size)]
    }

    /**
     * Generates 5 varied wandering merchant offers per stock:
     * 1. Recovery item (rotating across Heal Potion / Shield Cell / Energy Elixir / Field Kit)
     * 2. Weapon for sale (floor-scaled rarity drop)
     * 3. Combat Upgrade / Stat Elixir (Enchant +1 / ATK+10% / Crit+8% / MaxHP+25 / MaxMP+35)
     * 4. Tactical Buff Relic or Soul Shard Pouch
     * 5. Ultra-rare Skill Book at F3+ (0.75%), otherwise a fresh alternate supply/weapon/elixir
     */
    fun generateInRunMerchantStock(
        floor: Int,
        rng: Random,
        currentHeroId: String = "",
        luckBonus: Float = 0f,
        previousOfferKinds: Set<MerchantOfferKind> = emptySet()
    ): List<InRunShopOffer> {
        val offers = mutableListOf<InRunShopOffer>()
        val usedIds = mutableSetOf<String>()

        fun makeSupply(kind: MerchantOfferKind): InRunShopOffer {
            val uid = "${kind.name}_${rng.nextInt(1_000_000)}"
            return when (kind) {
                MerchantOfferKind.HEAL_POTION -> InRunShopOffer(
                    id = uid,
                    title = "急救药剂",
                    desc = "回复 22% 血量上限（35–110）",
                    goldPrice = 220 + floor * 70,
                    accentColor = Color(0xFF2EE59D),
                    healPct = 0.22f,
                    kind = kind
                )
                MerchantOfferKind.SHIELD_CELL -> InRunShopOffer(
                    id = uid,
                    title = "护盾充能器",
                    desc = "回复 45% 护盾上限与 35 蓝量",
                    goldPrice = 190 + floor * 65,
                    accentColor = Color(0xFF00F0FF),
                    shieldPct = 0.45f,
                    energyAmount = 35,
                    kind = kind
                )
                MerchantOfferKind.ENERGY_ELIXIR -> InRunShopOffer(
                    id = uid,
                    title = "蓝晶魔药",
                    desc = "立即回复 95 点蓝量与 20% 护盾",
                    goldPrice = 175 + floor * 55,
                    accentColor = Color(0xFF38BDF8),
                    energyAmount = 95,
                    shieldPct = 0.20f,
                    kind = kind
                )
                else -> InRunShopOffer(
                    id = uid,
                    title = "战地补给箱",
                    desc = "回复 18% 血量、35% 护盾与 60 蓝量",
                    goldPrice = 340 + floor * 105,
                    accentColor = Color(0xFFFFB830),
                    healPct = 0.18f,
                    shieldPct = 0.35f,
                    energyAmount = 60,
                    kind = MerchantOfferKind.FIELD_KIT
                )
            }
        }

        fun makeWeaponOffer(discount: Float = 1f): InRunShopOffer {
            val wpn = WeaponCatalog.rollWeaponDrop(floor, luckBonus, rng)
            val basePrice = when (wpn.rarity) {
                WeaponRarity.COMMON -> 260 + floor * 80
                WeaponRarity.RARE -> 420 + floor * 110
                WeaponRarity.EPIC -> 720 + floor * 160
                WeaponRarity.LEGENDARY -> 1250 + floor * 240
                WeaponRarity.MYTHIC -> 2100 + floor * 320
                WeaponRarity.SUPREME -> 3600 + floor * 450
            }
            val price = (basePrice * discount).toInt().coerceAtLeast(180)
            val tag = if (discount < 0.99f) "特惠 · " else ""
            return InRunShopOffer(
                id = "m_wpn_${wpn.uid}_${rng.nextInt(9999)}",
                title = "$tag[${wpn.rarityDisplayLabel}] ${wpn.displayName}",
                desc = "${wpn.template.type.label} · 攻击 ${wpn.effectiveDamage} · ${wpn.template.trajectory.label}",
                goldPrice = price,
                accentColor = wpn.rarity.color,
                kind = MerchantOfferKind.WEAPON_SALE,
                weapon = wpn
            )
        }

        fun makeElixir(kind: MerchantOfferKind): InRunShopOffer {
            val uid = "${kind.name}_${rng.nextInt(1_000_000)}"
            return when (kind) {
                MerchantOfferKind.WEAPON_ENCHANT -> InRunShopOffer(
                    id = uid,
                    title = "星炉磨刀石",
                    desc = "当前手持武器强化等级立即 +1",
                    goldPrice = 320 + floor * 120,
                    accentColor = Color(0xFFFFB830),
                    kind = kind,
                    enchantPlus = 1
                )
                MerchantOfferKind.STAT_ATK_ELIXIR -> InRunShopOffer(
                    id = uid,
                    title = "狂怒攻击药剂",
                    desc = "本局全武器伤害永久 +10%",
                    goldPrice = 360 + floor * 125,
                    accentColor = Color(0xFFFF4D6D),
                    kind = kind,
                    bonusAtkPct = 0.10f
                )
                MerchantOfferKind.STAT_CRIT_ELIXIR -> InRunShopOffer(
                    id = uid,
                    title = "鹰眼暴击药剂",
                    desc = "本局暴击率永久 +8%",
                    goldPrice = 350 + floor * 115,
                    accentColor = Color(0xFFF59E0B),
                    kind = kind,
                    bonusCritPct = 0.08f
                )
                MerchantOfferKind.MAX_HP_TONIC -> InRunShopOffer(
                    id = uid,
                    title = "生命原液",
                    desc = "本局血量上限 +25 并立即回复 25 血量",
                    goldPrice = 310 + floor * 100,
                    accentColor = Color(0xFF2EE59D),
                    kind = kind,
                    bonusMaxHp = 25
                )
                else -> InRunShopOffer(
                    id = uid,
                    title = "聚能魔晶",
                    desc = "本局蓝量上限 +35 并回复一半蓝量",
                    goldPrice = 280 + floor * 90,
                    accentColor = Color(0xFF38BDF8),
                    kind = MerchantOfferKind.MAX_ENERGY_TONIC,
                    bonusMaxEnergy = 35
                )
            }
        }

        // Slot 1: Rotating recovery item (prefer one not on previous shelf)
        val supplyPool = listOf(
            MerchantOfferKind.HEAL_POTION,
            MerchantOfferKind.SHIELD_CELL,
            MerchantOfferKind.ENERGY_ELIXIR,
            MerchantOfferKind.FIELD_KIT
        )
        val freshSupplies = supplyPool.filter { it !in previousOfferKinds }.ifEmpty { supplyPool }
        val supply1Kind = freshSupplies[rng.nextInt(freshSupplies.size)]
        val s1 = makeSupply(supply1Kind)
        offers.add(s1)
        usedIds.add(s1.id)

        // Slot 2: Fresh rolled Weapon for sale
        offers.add(makeWeaponOffer(1f))

        // Slot 3: Combat Upgrade / Stat Elixir (prefer one not on previous shelf)
        val elixirPool = listOf(
            MerchantOfferKind.WEAPON_ENCHANT,
            MerchantOfferKind.STAT_ATK_ELIXIR,
            MerchantOfferKind.STAT_CRIT_ELIXIR,
            MerchantOfferKind.MAX_HP_TONIC,
            MerchantOfferKind.MAX_ENERGY_TONIC
        )
        val freshElixirs = elixirPool.filter { it !in previousOfferKinds }.ifEmpty { elixirPool }
        val elixirKind = freshElixirs[rng.nextInt(freshElixirs.size)]
        offers.add(makeElixir(elixirKind))

        // Slot 4: Random Tactical Relic/Buff OR Soul Shard Pouch
        val pickShardPouch = (MerchantOfferKind.SHARD_POUCH !in previousOfferKinds && rng.nextFloat() < 0.38f) ||
            (MerchantOfferKind.RELIC_BUFF in previousOfferKinds && rng.nextFloat() < 0.65f)
        if (pickShardPouch) {
            val shards = 18 + floor * 4 + rng.nextInt(0, 14)
            offers.add(
                InRunShopOffer(
                    id = "m_shard_${rng.nextInt(1_000_000)}",
                    title = "魂晶锦囊 (+$shards)",
                    desc = "获得 $shards 枚局外成长魂晶",
                    goldPrice = 240 + floor * 85,
                    accentColor = Color(0xFFC084FC),
                    kind = MerchantOfferKind.SHARD_POUCH,
                    shardAmount = shards
                )
            )
        } else {
            val relic = EventAndAchievementCatalog.relics[rng.nextInt(EventAndAchievementCatalog.relics.size)]
            offers.add(
                InRunShopOffer(
                    id = "m_relic_${relic.id}_${rng.nextInt(9999)}",
                    title = "【增益】${relic.name}",
                    desc = "${relic.category} · ${relic.desc}",
                    goldPrice = 460 + floor * 150,
                    accentColor = relic.accentColor,
                    kind = MerchantOfferKind.RELIC_BUFF,
                    relic = relic
                )
            )
        }

        // Slot 5: Ultra-rare Skill Book at F3+ (0.75%), otherwise rotating distinct supply / discount weapon / elixir
        if (floor >= 3 && rng.nextFloat() < 0.0075f) {
            val book = rollBookByRarity(rng, currentHeroId)
            val floorMult = when (book.rarity) {
                SkillRarity.EPIC -> 150
                SkillRarity.LEGENDARY -> 250
                else -> 400
            }
            val heroPrefix = book.heroId?.let { HeroCatalog.heroById(it).name + "专属 · " } ?: "通用 · "
            offers.add(
                InRunShopOffer(
                    id = "m_book_${rng.nextInt(1_000_000)}",
                    title = "【技能书】${book.name}",
                    desc = "[$heroPrefix${book.rarity.label}·${book.slotType.label}] ${book.desc}",
                    goldPrice = book.rarity.goldPrice + floor * floorMult,
                    accentColor = book.rarity.color,
                    skillBook = book,
                    kind = MerchantOfferKind.SKILL_BOOK
                )
            )
        } else {
            val bonusRoll = rng.nextFloat()
            when {
                bonusRoll < 0.36f -> {
                    val altSupply = supplyPool.filter { it != supply1Kind }.random(rng)
                    offers.add(makeSupply(altSupply))
                }
                bonusRoll < 0.68f -> {
                    offers.add(makeWeaponOffer(0.85f))
                }
                else -> {
                    val altElixir = elixirPool.filter { it != elixirKind }.random(rng)
                    offers.add(makeElixir(altElixir))
                }
            }
        }
        return offers
    }
}
