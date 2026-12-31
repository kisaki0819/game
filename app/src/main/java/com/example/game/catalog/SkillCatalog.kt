package com.example.game.catalog

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.RarityEpic
import com.example.ui.theme.RarityLegendary
import com.example.ui.theme.RarityMythic
import com.example.ui.theme.RarityRare
import kotlin.random.Random

enum class SkillRarity(val label: String, val color: Color, val goldPrice: Int) {
    SIGNATURE("本命", RarityRare, 180),
    EPIC("史诗秘籍", RarityEpic, 260),
    LEGENDARY("传说秘籍", RarityLegendary, 420),
    MYTHIC("神话秘籍", RarityMythic, 680)
}

data class SkillSpec(
    val id: String,
    val name: String,
    val desc: String,
    val cooldown: Float,
    val rarity: SkillRarity,
    val accentColor: Color,
    val isBookExclusive: Boolean = false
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
    val sold: Boolean = false
)

/**
 * Modular catalog of 14 boosted active & ultimate skills:
 * - 8 strengthened hero signature skills (2 per hero)
 * - 6 ultra-rare Skill Book exclusive skills discoverable via monster drops & in-run shop refreshes
 */
object SkillCatalog {
    val allSkills: List<SkillSpec> = listOf(
        // --- Boosted Hero Signature Skills (8) ---
        SkillSpec(
            id = "sk_phantom_slash",
            name = "幻影闪斩",
            desc = "无敌瞬斩穿刺敌阵，迸发5道高暴击穿透霜蓝剑气并冰缓敌群。",
            cooldown = 4.0f,
            rarity = SkillRarity.SIGNATURE,
            accentColor = Color(0xFF00F0FF)
        ),
        SkillSpec(
            id = "sk_sword_domain",
            name = "剑域裁决",
            desc = "12道环绕霜蓝剑影向外爆射穿透斩击，并开启4秒疾风移速与攻速强化。",
            cooldown = 8.8f,
            rarity = SkillRarity.SIGNATURE,
            accentColor = Color(0xFF38BDF8)
        ),
        SkillSpec(
            id = "sk_bullet_storm",
            name = "火力倾泻",
            desc = "5.5秒零耗蓝超频连射，同步齐射12枚高爆追踪导弹轰击敌阵。",
            cooldown = 5.4f,
            rarity = SkillRarity.SIGNATURE,
            accentColor = Color(0xFFFF4D6D)
        ),
        SkillSpec(
            id = "sk_orbital_barrage",
            name = "轨道炮轰",
            desc = "向瞄准区域投掷5枚越障高爆空袭榴弹，大范围灼烧炸裂并震退敌人。",
            cooldown = 9.5f,
            rarity = SkillRarity.SIGNATURE,
            accentColor = Color(0xFFFF6B35)
        ),
        SkillSpec(
            id = "sk_starfall_thunder",
            name = "星陨雷狱",
            desc = "展开秘术星阵对大范围敌群降下双段连锁紫雷，冰冻减速并重创目标。",
            cooldown = 4.8f,
            rarity = SkillRarity.SIGNATURE,
            accentColor = Color(0xFFB366FF)
        ),
        SkillSpec(
            id = "sk_blackhole_singularity",
            name = "黑洞奇点",
            desc = "在瞄准方向引爆星界引力奇点，强力聚怪并释放毁灭性紫雷坍缩。",
            cooldown = 9.2f,
            rarity = SkillRarity.SIGNATURE,
            accentColor = Color(0xFFE879F9)
        ),
        SkillSpec(
            id = "sk_crimson_aegis",
            name = "猩红庇护",
            desc = "震碎周围320px内全部敌方弹幕、回复70%护盾并开启5秒强效吸血。",
            cooldown = 5.6f,
            rarity = SkillRarity.SIGNATURE,
            accentColor = Color(0xFFFF2E63)
        ),
        SkillSpec(
            id = "sk_blood_moon",
            name = "血月降临",
            desc = "360°绯红双环血镰横扫并射出8道穿透血月刃，按命中数回复大量生命与能量。",
            cooldown = 9.5f,
            rarity = SkillRarity.SIGNATURE,
            accentColor = Color(0xFFFF1E56)
        ),

        // --- 6 Ultra-Rare Skill Book Exclusive Skills ---
        SkillSpec(
            id = "sk_astral_blades",
            name = "万剑归宗",
            desc = "召唤14柄星界飞剑自动锁敌穿刺斩杀，附带冰霜减速与高额暴击！",
            cooldown = 7.5f,
            rarity = SkillRarity.EPIC,
            accentColor = Color(0xFF67E8F9),
            isBookExclusive = true
        ),
        SkillSpec(
            id = "sk_dragon_breath",
            name = "赤龙吐息",
            desc = "沿瞄准方向喷射贯穿整张战场的毁灭龙炎扇形洪流，持续灼烧融化敌阵！",
            cooldown = 7.2f,
            rarity = SkillRarity.EPIC,
            accentColor = Color(0xFFFF8C42),
            isBookExclusive = true
        ),
        SkillSpec(
            id = "sk_thunder_emperor",
            name = "九霄神雷",
            desc = "召唤雷帝天罚轰击全屏所有敌人，触发连锁电弧并大幅恢复能量！",
            cooldown = 8.4f,
            rarity = SkillRarity.EPIC,
            accentColor = Color(0xFFC084FC),
            isBookExclusive = true
        ),
        SkillSpec(
            id = "sk_time_fracture",
            name = "时停裂界",
            desc = "抹除全屏敌方弹幕并冰封400px内敌群，降下6道次元斩击同时回满护盾！",
            cooldown = 9.6f,
            rarity = SkillRarity.LEGENDARY,
            accentColor = Color(0xFF00F0FF),
            isBookExclusive = true
        ),
        SkillSpec(
            id = "sk_phoenix_nova",
            name = "炽凰涅槃",
            desc = "绽放16道烈焰凤羽与8发追踪炎弹，灼烧全场并立即回复35%最大生命！",
            cooldown = 10.2f,
            rarity = SkillRarity.LEGENDARY,
            accentColor = Color(0xFFFFB830),
            isBookExclusive = true
        ),
        SkillSpec(
            id = "sk_void_cataclysm",
            name = "终焉星爆",
            desc = "【神话秘传】清空全场弹幕，引力坍缩聚怪并引爆毁天灭地的星界大爆炸！",
            cooldown = 11.5f,
            rarity = SkillRarity.MYTHIC,
            accentColor = Color(0xFFFF2E63),
            isBookExclusive = true
        )
    )

    val bookExclusiveSkills: List<SkillSpec> = allSkills.filter { it.isBookExclusive }

    fun byId(id: String): SkillSpec = allSkills.firstOrNull { it.id == id } ?: allSkills.first()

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
     * Ultra-rare monster Skill Book drop:
     * Normal 0.25%, Elite 1.8%, Boss 6.5%.
     * Inside book rarity: Mythic 4%, Legendary 22%, Epic 74%.
     */
    fun tryRollMonsterSkillBook(
        floor: Int,
        isElite: Boolean,
        isBoss: Boolean,
        luckBonus: Float,
        rng: Random
    ): SkillSpec? {
        val base = when {
            isBoss -> 0.065f
            isElite -> 0.018f
            else -> 0.0025f
        }
        val chance = (base * (1f + floor * 0.03f + luckBonus * 0.5f)).coerceAtMost(
            when {
                isBoss -> 0.14f
                isElite -> 0.04f
                else -> 0.006f
            }
        )
        if (rng.nextFloat() > chance) return null
        return rollBookByRarity(rng)
    }

    fun rollBookByRarity(rng: Random): SkillSpec {
        val r = rng.nextFloat()
        val targetRarity = when {
            r < 0.04f -> SkillRarity.MYTHIC
            r < 0.26f -> SkillRarity.LEGENDARY
            else -> SkillRarity.EPIC
        }
        val pool = bookExclusiveSkills.filter { it.rarity == targetRarity }.ifEmpty { bookExclusiveSkills }
        return pool[rng.nextInt(pool.size)]
    }

    /**
     * Generates 3 wandering merchant offers for the in-run Gold Shop.
     * Slot 3 has a very small chance (9% base) to roll an ultra-rare Skill Book!
     */
    fun generateInRunMerchantStock(floor: Int, rng: Random): List<InRunShopOffer> {
        val offers = mutableListOf<InRunShopOffer>()
        offers.add(
            InRunShopOffer(
                id = "m_heal_${rng.nextInt(100000)}",
                title = "绯红秘药",
                desc = "立即回复 45 点生命值",
                goldPrice = 55 + floor * 12,
                accentColor = Color(0xFF2EE59D),
                healAmount = 45
            )
        )
        offers.add(
            InRunShopOffer(
                id = "m_shield_${rng.nextInt(100000)}",
                title = "星辉蓄能电池",
                desc = "立即回满护盾并回复 90 能量",
                goldPrice = 50 + floor * 10,
                accentColor = Color(0xFF00F0FF),
                shieldAmount = 999,
                energyAmount = 90
            )
        )
        // Very small chance (9%) to stock a rare Skill Book!
        if (rng.nextFloat() < 0.09f) {
            val book = rollBookByRarity(rng)
            offers.add(
                InRunShopOffer(
                    id = "m_book_${rng.nextInt(100000)}",
                    title = "【技能书】${book.name}",
                    desc = "[${book.rarity.label}] ${book.desc}",
                    goldPrice = book.rarity.goldPrice + floor * 20,
                    accentColor = book.rarity.color,
                    skillBook = book
                )
            )
        } else {
            offers.add(
                InRunShopOffer(
                    id = "m_tonic_${rng.nextInt(100000)}",
                    title = "全能补给箱",
                    desc = "回复 30 生命、回满护盾并回复 60 能量",
                    goldPrice = 85 + floor * 15,
                    accentColor = Color(0xFFFFB830),
                    healAmount = 30,
                    shieldAmount = 999,
                    energyAmount = 60
                )
            )
        }
        return offers
    }
}
