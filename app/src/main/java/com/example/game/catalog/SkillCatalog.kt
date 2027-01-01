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
    val heroId: String? = null
)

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
    val sold: Boolean = false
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
            slotType = SkillSlotType.ACTIVE
        ),
        SkillSpec(
            id = "sk_sword_domain",
            name = "剑域裁决",
            desc = "【奥义】18道霜蓝巨剑环绕爆射并降下两轮冰刃风暴，开启5秒疾风与攻速超频！",
            cooldown = 22.0f,
            rarity = SkillRarity.SIGNATURE,
            accentColor = Color(0xFF38BDF8),
            slotType = SkillSlotType.ULTIMATE
        ),
        SkillSpec(
            id = "sk_bullet_storm",
            name = "火力倾泻",
            desc = "5.5秒零耗蓝超频连射，同步齐射12枚高爆追踪导弹轰击敌阵。",
            cooldown = 9.0f,
            rarity = SkillRarity.SIGNATURE,
            accentColor = Color(0xFFFF4D6D),
            slotType = SkillSlotType.ACTIVE
        ),
        SkillSpec(
            id = "sk_orbital_barrage",
            name = "轨道炮轰",
            desc = "【奥义】呼叫9发越障高爆空袭榴弹覆盖轰炸，同时倾泻8枚追踪微型飞弹焚灭战场！",
            cooldown = 24.0f,
            rarity = SkillRarity.SIGNATURE,
            accentColor = Color(0xFFFF6B35),
            slotType = SkillSlotType.ULTIMATE
        ),
        SkillSpec(
            id = "sk_starfall_thunder",
            name = "星陨雷狱",
            desc = "展开秘术星阵对大范围敌群降下双段连锁紫雷，冰冻减速并重创目标。",
            cooldown = 8.5f,
            rarity = SkillRarity.SIGNATURE,
            accentColor = Color(0xFFB366FF),
            slotType = SkillSlotType.ACTIVE
        ),
        SkillSpec(
            id = "sk_blackhole_singularity",
            name = "黑洞奇点",
            desc = "【奥义】引爆超大范围星界引力奇点，强力聚怪并释放紫雷坍缩与12道星辉震波！",
            cooldown = 23.0f,
            rarity = SkillRarity.SIGNATURE,
            accentColor = Color(0xFFE879F9),
            slotType = SkillSlotType.ULTIMATE
        ),
        SkillSpec(
            id = "sk_crimson_aegis",
            name = "猩红庇护",
            desc = "震碎周围320px内全部敌方弹幕、回复70%护盾并开启5秒强效吸血。",
            cooldown = 9.5f,
            rarity = SkillRarity.SIGNATURE,
            accentColor = Color(0xFFFF2E63),
            slotType = SkillSlotType.ACTIVE
        ),
        SkillSpec(
            id = "sk_blood_moon",
            name = "血月降临",
            desc = "【奥义】双层360°血镰灭世横扫并射出16道穿透血月刃，清弹回血并暴充能量！",
            cooldown = 24.0f,
            rarity = SkillRarity.SIGNATURE,
            accentColor = Color(0xFFFF1E56),
            slotType = SkillSlotType.ULTIMATE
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
            slotType = SkillSlotType.ACTIVE
        ),
        SkillSpec(
            id = "sk_dragon_breath",
            name = "赤龙吐息",
            desc = "沿瞄准方向喷射贯穿整张战场的毁灭龙炎扇形洪流，持续灼烧融化敌阵！",
            cooldown = 9.8f,
            rarity = SkillRarity.EPIC,
            accentColor = Color(0xFFFF8C42),
            isBookExclusive = true,
            slotType = SkillSlotType.ACTIVE
        ),
        SkillSpec(
            id = "sk_thunder_emperor",
            name = "九霄神雷",
            desc = "召唤雷帝天罚轰击全屏所有敌人，触发连锁电弧并大幅恢复能量！",
            cooldown = 11.0f,
            rarity = SkillRarity.EPIC,
            accentColor = Color(0xFFC084FC),
            isBookExclusive = true,
            slotType = SkillSlotType.ACTIVE
        ),
        SkillSpec(
            id = "sk_time_fracture",
            name = "时停裂界",
            desc = "抹除全屏敌方弹幕并冰封400px内敌群，降下6道次元斩击同时回满护盾！",
            cooldown = 12.0f,
            rarity = SkillRarity.LEGENDARY,
            accentColor = Color(0xFF00F0FF),
            isBookExclusive = true,
            slotType = SkillSlotType.ACTIVE
        ),
        SkillSpec(
            id = "sk_phoenix_nova",
            name = "炽凰涅槃",
            desc = "【奥义】绽放24道炽凰烈羽与全屏火浪清弹，灼烧全场并回复45%最大生命！",
            cooldown = 26.0f,
            rarity = SkillRarity.LEGENDARY,
            accentColor = Color(0xFFFFB830),
            isBookExclusive = true,
            slotType = SkillSlotType.ULTIMATE
        ),
        SkillSpec(
            id = "sk_void_cataclysm",
            name = "终焉星爆",
            desc = "【神话奥义】抹除全屏弹幕，超强引力坍缩聚怪并引爆毁天灭地的星界大爆炸！",
            cooldown = 30.0f,
            rarity = SkillRarity.MYTHIC,
            accentColor = Color(0xFFFF2E63),
            isBookExclusive = true,
            slotType = SkillSlotType.ULTIMATE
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
            heroId = "iceya"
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
            heroId = "iceya"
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
            heroId = "lumina"
        ),
        SkillSpec(
            id = "sk_lumina_supernova_strike",
            name = "超新星轨道天罚",
            desc = "【露米娜神话奥义】清空敌方弹幕，倾泻10发巨型越障超新星核爆并开启6秒零耗蓝暴走！",
            cooldown = 29.0f,
            rarity = SkillRarity.MYTHIC,
            accentColor = Color(0xFFFFB830),
            isBookExclusive = true,
            slotType = SkillSlotType.ULTIMATE,
            heroId = "lumina"
        ),
        SkillSpec(
            id = "sk_nova_astral_matrix",
            name = "星辰脉冲矩阵",
            desc = "【诺瓦专属】引爆12道环绕奥术星芒并降下雷电链轰击，大幅回复星能。",
            cooldown = 10.5f,
            rarity = SkillRarity.LEGENDARY,
            accentColor = Color(0xFFC084FC),
            isBookExclusive = true,
            slotType = SkillSlotType.ACTIVE,
            heroId = "nova"
        ),
        SkillSpec(
            id = "sk_nova_akashic_galaxy",
            name = "阿卡西终焉星河",
            desc = "【诺瓦神话奥义】抹除弹幕并展开星河矩阵，全屏紫雷连锁轰炸、聚怪坍缩并回满能量与护盾！",
            cooldown = 30.0f,
            rarity = SkillRarity.MYTHIC,
            accentColor = Color(0xFFE879F9),
            isBookExclusive = true,
            slotType = SkillSlotType.ULTIMATE,
            heroId = "nova"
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
            heroId = "lilith"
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
            heroId = "lilith"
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
        currentHeroId: String = ""
    ): SkillSpec? {
        val scale = 1f + (floor - 1).coerceAtLeast(0) * 0.04f + luckBonus * 0.5f
        val highChance = (when {
            isBoss -> 0.0050f
            isElite -> 0.0010f
            else -> 0.00012f
        } * scale).coerceAtMost(
            when {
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
     * Generates 3 rebalanced wandering merchant offers for the in-run Gold Shop.
     * Skill Books only appear at F3+ with an ultra-rare 0.75% chance and realistic high gold pricing.
     */
    fun generateInRunMerchantStock(
        floor: Int,
        rng: Random,
        currentHeroId: String = ""
    ): List<InRunShopOffer> {
        val offers = mutableListOf<InRunShopOffer>()
        offers.add(
            InRunShopOffer(
                id = "m_heal_${rng.nextInt(100000)}",
                title = "急救药剂",
                desc = "回复 18% 最大生命（35–95）",
                goldPrice = 220 + floor * 75,
                accentColor = Color(0xFF2EE59D),
                healPct = 0.18f
            )
        )
        offers.add(
            InRunShopOffer(
                id = "m_shield_${rng.nextInt(100000)}",
                title = "护盾充能器",
                desc = "回复 35% 最大护盾与 45 能量",
                goldPrice = 190 + floor * 65,
                accentColor = Color(0xFF00F0FF),
                shieldPct = 0.35f,
                energyAmount = 45
            )
        )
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
                    id = "m_book_${rng.nextInt(100000)}",
                    title = "【技能书】${book.name}",
                    desc = "[$heroPrefix${book.rarity.label}·${book.slotType.label}] ${book.desc}",
                    goldPrice = book.rarity.goldPrice + floor * floorMult,
                    accentColor = book.rarity.color,
                    skillBook = book
                )
            )
        } else {
            offers.add(
                InRunShopOffer(
                    id = "m_tonic_${rng.nextInt(100000)}",
                    title = "战地补给箱",
                    desc = "回复 15% 生命、30% 护盾与 40 能量",
                    goldPrice = 340 + floor * 110,
                    accentColor = Color(0xFFFFB830),
                    healPct = 0.15f,
                    shieldPct = 0.30f,
                    energyAmount = 40
                )
            )
        }
        return offers
    }
}
