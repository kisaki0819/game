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

enum class SkillRoleTag(val label: String, val color: Color) {
    DAMAGE("伤害型", Color(0xFFFF4D6D)),
    BUFF("增益型", Color(0xFFFFB830)),
    SUPPORT("辅助型", Color(0xFF2EE59D))
}

enum class SkillUnlockSource(val label: String) {
    SIGNATURE("本命初始"),
    BOOK_DROP("技能书掉落"),
    TALENT_TREE("天赋树解锁")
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
    val energyCost: Int = 20,
    val roleTag: SkillRoleTag = SkillRoleTag.DAMAGE,
    val unlockSource: SkillUnlockSource = when {
        !isBookExclusive -> SkillUnlockSource.SIGNATURE
        else -> SkillUnlockSource.BOOK_DROP
    },
    val specSummary: String = "",
    val restoresMana: Boolean = false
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
 * Modular catalog of 48 active & ultimate skills:
 * - 8 Hero Signature Skills (4 active + 4 ultimate)
 * - 18 Universal Skill Books (6 original + 12 new across DAMAGE / BUFF / SUPPORT)
 * - 16 Hero-Exclusive Skill Books (8 original + 8 new: 2 per hero)
 * - 6 Talent Tree Milestone Exclusive Skills (unlocked via Branching Talent Tree)
 */
object SkillCatalog {
    val allSkills: List<SkillSpec> = listOf(
        // ==================== 8 Default Hero Signature Skills ====================
        SkillSpec(
            id = "sk_phantom_slash", name = "幻影闪斩",
            desc = "消耗22蓝量，冷却7.5秒。向前瞬斩无敌0.72秒，射出5道穿透霜蓝剑气（单发96基础伤害×攻击力倍率，必暴击）并对周围185px敌人造成96基础伤害与2.6秒35%减速。",
            cooldown = 7.5f, rarity = SkillRarity.SIGNATURE, accentColor = Color(0xFF00F0FF),
            slotType = SkillSlotType.ACTIVE, energyCost = 22, roleTag = SkillRoleTag.DAMAGE,
            specSummary = "5道穿透剑气 · 单发96伤 · 185px范围 · 减速35%(2.6秒) · 无敌0.72秒"
        ),
        SkillSpec(
            id = "sk_sword_domain", name = "剑域裁决",
            desc = "消耗38蓝量，冷却22.0秒。无敌0.90秒并清除360px敌方弹幕，向四周释放18道穿透霜蓝巨剑（单发192基础伤害，必暴击），对290px范围造成221基础伤害与2.6秒35%减速，5秒内攻击速度+28%。",
            cooldown = 22.0f, rarity = SkillRarity.SIGNATURE, accentColor = Color(0xFF38BDF8),
            slotType = SkillSlotType.ULTIMATE, energyCost = 38, roleTag = SkillRoleTag.DAMAGE,
            specSummary = "18道巨剑 · 单发192伤 · 清弹360px · 攻速+28%(5秒) · 无敌0.90秒"
        ),
        SkillSpec(
            id = "sk_bullet_storm", name = "火力倾泻",
            desc = "消耗20蓝量，冷却9.0秒。齐射12枚追踪导弹（单发56基础伤害，偶数发必暴击），并开启5.5秒超频状态：武器蓝量消耗归零、攻击速度+65%、每发额外+1弹体。",
            cooldown = 9.0f, rarity = SkillRarity.SIGNATURE, accentColor = Color(0xFFFF4D6D),
            slotType = SkillSlotType.ACTIVE, energyCost = 20, roleTag = SkillRoleTag.BUFF,
            specSummary = "12枚追踪弹 · 单发56伤 · 零耗蓝+攻速65%+弹体1(5.5秒)"
        ),
        SkillSpec(
            id = "sk_orbital_barrage", name = "轨道炮轰",
            desc = "消耗40蓝量，冷却24.0秒。呼叫9发越障高爆榴弹（单发210基础伤害，175px爆破半径，附带灼烧3.0秒）并齐射8枚追踪飞弹（单发122基础伤害），同时开启2.8秒武器零耗蓝超频。",
            cooldown = 24.0f, rarity = SkillRarity.SIGNATURE, accentColor = Color(0xFFFF6B35),
            slotType = SkillSlotType.ULTIMATE, energyCost = 40, roleTag = SkillRoleTag.DAMAGE,
            specSummary = "9发榴弹(210伤/175px) + 8发飞弹(122伤) · 零耗蓝超频2.8秒"
        ),
        SkillSpec(
            id = "sk_starfall_thunder", name = "星陨雷狱",
            desc = "消耗24蓝量，冷却8.5秒。对周围390px内所有敌人降下连锁紫雷（每名目标118基础伤害，必暴击，附带2.6秒35%冰缓与280击退），持续展开1.6秒雷域。",
            cooldown = 8.5f, rarity = SkillRarity.SIGNATURE, accentColor = Color(0xFFB366FF),
            slotType = SkillSlotType.ACTIVE, energyCost = 24, roleTag = SkillRoleTag.DAMAGE,
            specSummary = "范围390px · 目标118必暴伤 · 减速35%(2.6秒)"
        ),
        SkillSpec(
            id = "sk_blackhole_singularity", name = "黑洞奇点",
            desc = "消耗40蓝量，冷却23.0秒。于前方205px展开引力奇点牵引440px内非首领敌人，造成228基础伤害与冰缓，同时放射12道穿透星辉弹（单发148基础伤害，必暴击）。",
            cooldown = 23.0f, rarity = SkillRarity.SIGNATURE, accentColor = Color(0xFFE879F9),
            slotType = SkillSlotType.ULTIMATE, energyCost = 40, roleTag = SkillRoleTag.DAMAGE,
            specSummary = "聚怪440px · 奇点228伤 + 12发穿透弹(148伤) · 减速35%"
        ),
        SkillSpec(
            id = "sk_crimson_aegis", name = "猩红庇护",
            desc = "消耗22蓝量，冷却9.5秒。清除周围320px内全部敌方弹幕，立即回复70%护盾上限，对245px敌人造成84基础伤害，并在5.0秒内使所有攻击暴击时额外回复2点血量。",
            cooldown = 9.5f, rarity = SkillRarity.SIGNATURE, accentColor = Color(0xFFFF2E63),
            slotType = SkillSlotType.ACTIVE, energyCost = 22, roleTag = SkillRoleTag.SUPPORT,
            specSummary = "清弹320px · 回盾70% · 范围84伤 · 强效吸血(5.0秒)"
        ),
        SkillSpec(
            id = "sk_blood_moon", name = "血月降临",
            desc = "消耗38蓝量，冷却24.0秒。清除420px内敌方弹幕，对370px敌人造成205基础伤害并射出16道穿透吸血血月刃（单发160基础伤害，附带灼烧），回复32+14×命中数血量与50%护盾。",
            cooldown = 24.0f, rarity = SkillRarity.SIGNATURE, accentColor = Color(0xFFFF1E56),
            slotType = SkillSlotType.ULTIMATE, energyCost = 38, roleTag = SkillRoleTag.SUPPORT,
            specSummary = "16道血月刃(160伤) · 清弹420px · 回血(32+14/敌) · 回盾50%"
        ),
        SkillSpec(
            id = "sk_kuroha_shadow_step", name = "影袭雷闪",
            desc = "消耗20蓝量，冷却8.0秒。无敌瞬步0.65秒并向扇面齐射7枚穿透雷苦无（单发94基础伤害，附加雷印），对周围210px敌人降下紫雷（108基础伤害）。",
            cooldown = 8.0f, rarity = SkillRarity.SIGNATURE, accentColor = Color(0xFFC084FC),
            slotType = SkillSlotType.ACTIVE, energyCost = 20, roleTag = SkillRoleTag.DAMAGE,
            specSummary = "7枚穿透雷苦无(94伤) · 210px紫雷(108伤) · 无敌0.65秒"
        ),
        SkillSpec(
            id = "sk_kuroha_raijin_dance", name = "鸣神雷樱舞",
            desc = "消耗38蓝量，冷却23.0秒。无敌0.95秒并清除360px弹幕，向四周环射20枚弹墙雷樱苦无（单发178基础伤害，必暴击且叠加雷印），对320px敌群降下天雷（210基础伤害），5秒内攻击速度+30%。",
            cooldown = 23.0f, rarity = SkillRarity.SIGNATURE, accentColor = Color(0xFFE879F9),
            slotType = SkillSlotType.ULTIMATE, energyCost = 38, roleTag = SkillRoleTag.DAMAGE,
            specSummary = "20枚弹墙苦无(178伤) · 清弹360px · 320px天雷(210伤) · 攻击速度+30%(5秒)"
        ),
        SkillSpec(
            id = "sk_seraphina_hymn_barrier", name = "圣咏庇护曲",
            desc = "消耗20蓝量，冷却10.0秒。清除周围300px敌方弹幕，立即回复55%护盾上限与20%血量上限，放射8枚追踪圣光音符（单发88基础伤害），并在5.5秒内获得受击减伤+25%。",
            cooldown = 10.0f, rarity = SkillRarity.SIGNATURE, accentColor = Color(0xFFFFD166),
            slotType = SkillSlotType.ACTIVE, energyCost = 20, roleTag = SkillRoleTag.SUPPORT,
            specSummary = "清弹300px · 回复护盾55%+回复血量20% · 8枚音符(88伤) · 减伤25%(5.5秒)"
        ),
        SkillSpec(
            id = "sk_seraphina_heaven_judgment", name = "天堂审判乐章",
            desc = "消耗36蓝量，冷却25.0秒。清除全屏敌方弹幕，回满100%护盾并回复40%血量上限；令全屏敌人易伤+28%(5.5秒)并轰出12道贯穿审判光矛（单发192基础伤害，必暴击）。",
            cooldown = 25.0f, rarity = SkillRarity.SIGNATURE, accentColor = Color(0xFFFFE58F),
            slotType = SkillSlotType.ULTIMATE, energyCost = 36, roleTag = SkillRoleTag.SUPPORT,
            specSummary = "全屏清弹 · 满护盾+回复血量40% · 全屏易伤28% · 12道审判光矛(192伤)"
        ),

        // ==================== 6 Original Universal Skill Books ====================
        SkillSpec(
            id = "sk_astral_blades", name = "万剑归宗",
            desc = "消耗24蓝量，冷却10.0秒。向四周召唤14柄自动追踪且穿透的星界飞剑（单发92基础伤害，必暴击，附带2.6秒35%冰缓减速），适合清场与风筝走位。",
            cooldown = 10.0f, rarity = SkillRarity.EPIC, accentColor = Color(0xFF67E8F9),
            isBookExclusive = true, slotType = SkillSlotType.ACTIVE, energyCost = 24, roleTag = SkillRoleTag.DAMAGE,
            specSummary = "14柄穿透追踪剑 · 单发92必暴伤 · 减速35%(2.6秒)"
        ),
        SkillSpec(
            id = "sk_dragon_breath", name = "赤龙吐息",
            desc = "消耗26蓝量，冷却9.8秒。沿瞄准方向喷射11道穿透扇形龙炎波（单发108基础伤害，必暴击，附带3.0秒烈焰灼烧），覆盖前方中远距离敌阵。",
            cooldown = 9.8f, rarity = SkillRarity.EPIC, accentColor = Color(0xFFFF8C42),
            isBookExclusive = true, slotType = SkillSlotType.ACTIVE, energyCost = 26, roleTag = SkillRoleTag.DAMAGE,
            specSummary = "11道穿透龙炎 · 单发108必暴伤 · 灼烧3.0秒"
        ),
        SkillSpec(
            id = "sk_thunder_emperor", name = "九霄神雷",
            desc = "消耗25蓝量，冷却11.0秒。无视距离对全屏所有存活敌人降下雷帝天罚（每名目标146基础伤害，必暴击，附加240击退），打断密集推进。",
            cooldown = 11.0f, rarity = SkillRarity.EPIC, accentColor = Color(0xFFC084FC),
            isBookExclusive = true, slotType = SkillSlotType.ACTIVE, energyCost = 25, roleTag = SkillRoleTag.DAMAGE,
            specSummary = "全屏锁敌 · 每名146必暴伤 · 击退240"
        ),
        SkillSpec(
            id = "sk_time_fracture", name = "时停裂界",
            desc = "消耗28蓝量，冷却12.0秒。抹除全屏敌方弹幕，自身无敌1.1秒并立即回满100%护盾；对420px内敌人造成165基础伤害与4.0秒35%强力冰封减速。",
            cooldown = 12.0f, rarity = SkillRarity.LEGENDARY, accentColor = Color(0xFF00F0FF),
            isBookExclusive = true, slotType = SkillSlotType.ACTIVE, energyCost = 28, roleTag = SkillRoleTag.SUPPORT,
            specSummary = "全屏清弹 · 满盾100% · 无敌1.1秒 · 420px减速35%(4.0秒)+165伤"
        ),
        SkillSpec(
            id = "sk_phoenix_nova", name = "炽凰涅槃",
            desc = "消耗44蓝量，冷却26.0秒。清除全屏敌方弹幕并立即回复45%血量上限，发射24道交替穿透/追踪炽凰羽刃（单发210基础伤害，附带灼烧），对340px敌人造成231基础伤害。",
            cooldown = 26.0f, rarity = SkillRarity.LEGENDARY, accentColor = Color(0xFFFFB830),
            isBookExclusive = true, slotType = SkillSlotType.ULTIMATE, energyCost = 44, roleTag = SkillRoleTag.SUPPORT,
            specSummary = "全屏清弹 · 回血45% · 24道羽刃(210伤)+340px范围231伤"
        ),
        SkillSpec(
            id = "sk_void_cataclysm", name = "终焉星爆",
            desc = "消耗48蓝量，冷却30.0秒。无敌1.5秒并清除全屏弹幕，于前方160px强力牵引全场非首领敌人造成360基础伤害（附带冰霜/灼烧/吸血），并放射18道穿透星爆（单发234基础伤害）。",
            cooldown = 30.0f, rarity = SkillRarity.MYTHIC, accentColor = Color(0xFFFF2E63),
            isBookExclusive = true, slotType = SkillSlotType.ULTIMATE, energyCost = 48, roleTag = SkillRoleTag.DAMAGE,
            specSummary = "全屏清弹 · 无敌1.5秒 · 聚怪360伤 + 18道星爆(234伤)"
        ),

        // ==================== 12 NEW Universal Skill Books (Buff / Support / Damage) ====================
        SkillSpec(
            id = "sk_uni_battle_cry", name = "战吼沸腾",
            desc = "消耗18蓝量，冷却11.5秒。释放激昂战吼震退周围210px敌人（造成55基础伤害），在6.0秒内提升自身攻击力+28%、攻击速度+20%。",
            cooldown = 11.5f, rarity = SkillRarity.EPIC, accentColor = Color(0xFFFF7A45),
            isBookExclusive = true, slotType = SkillSlotType.ACTIVE, energyCost = 18, roleTag = SkillRoleTag.BUFF,
            specSummary = "攻击力+28% · 攻速+20%(6.0秒) · 范围55伤"
        ),
        SkillSpec(
            id = "sk_uni_wind_veil", name = "疾风迅影",
            desc = "消耗16蓝量，冷却10.5秒。清空周围220px弹幕并开启6.0秒疾风护佑：移动速度+32%、攻击速度+25%，同时重置闪避冷却时间。",
            cooldown = 10.5f, rarity = SkillRarity.EPIC, accentColor = Color(0xFF2EE59D),
            isBookExclusive = true, slotType = SkillSlotType.ACTIVE, energyCost = 16, roleTag = SkillRoleTag.BUFF,
            specSummary = "移速+32% · 攻速+25%(6.0秒) · 清弹220px · 重置闪避"
        ),
        SkillSpec(
            id = "sk_uni_mana_bloom", name = "星泉回涌",
            desc = "消耗0蓝量，冷却16.0秒。引导星泉能量立即回复75点蓝量与25%护盾上限，并使另一技能槽冷却时间立即缩减2.5秒。",
            cooldown = 16.0f, rarity = SkillRarity.EPIC, accentColor = Color(0xFF38BDF8),
            isBookExclusive = true, slotType = SkillSlotType.ACTIVE, energyCost = 0, roleTag = SkillRoleTag.SUPPORT,
            specSummary = "回蓝+75 · 回盾25% · 另槽冷却-2.5秒", restoresMana = true
        ),
        SkillSpec(
            id = "sk_uni_vital_spring", name = "生命祈愿",
            desc = "消耗24蓝量，冷却15.5秒。展开治愈圣环清除周围260px敌方弹幕，立即回复28%血量上限与35%护盾上限。",
            cooldown = 15.5f, rarity = SkillRarity.EPIC, accentColor = Color(0xFF34D399),
            isBookExclusive = true, slotType = SkillSlotType.ACTIVE, energyCost = 24, roleTag = SkillRoleTag.SUPPORT,
            specSummary = "回血28% · 回盾35% · 清弹260px"
        ),
        SkillSpec(
            id = "sk_uni_hawk_eye", name = "鹰眼超频",
            desc = "消耗22蓝量，冷却13.0秒。进入6.5秒精密锁定状态：暴击率+32%、暴击伤害+45%（暴击率超出100%自动转为超暴击加成）。",
            cooldown = 13.0f, rarity = SkillRarity.LEGENDARY, accentColor = Color(0xFFFFB830),
            isBookExclusive = true, slotType = SkillSlotType.ACTIVE, energyCost = 22, roleTag = SkillRoleTag.BUFF,
            specSummary = "暴击率+32% · 暴击伤害+45%(6.5秒) · 触发超暴击"
        ),
        SkillSpec(
            id = "sk_uni_vuln_mark", name = "裂甲标记",
            desc = "消耗22蓝量，冷却11.0秒。发射8道追踪破甲符文（单发88基础伤害），令周围420px内全部敌人陷入易伤状态6.0秒：受到伤害+32%。",
            cooldown = 11.0f, rarity = SkillRarity.LEGENDARY, accentColor = Color(0xFFE879F9),
            isBookExclusive = true, slotType = SkillSlotType.ACTIVE, energyCost = 22, roleTag = SkillRoleTag.SUPPORT,
            specSummary = "8道符文(88伤) · 420px敌方易伤+32%(6.0秒)"
        ),
        SkillSpec(
            id = "sk_uni_sanctuary_domain", name = "星辉圣域",
            desc = "消耗40蓝量，冷却27.0秒。清除全屏敌方弹幕，立即回复40%血量与100%护盾上限，并在8.0秒内获得受击减伤+35%与移动速度+22%。",
            cooldown = 27.0f, rarity = SkillRarity.LEGENDARY, accentColor = Color(0xFF38BDF8),
            isBookExclusive = true, slotType = SkillSlotType.ULTIMATE, energyCost = 40, roleTag = SkillRoleTag.SUPPORT,
            specSummary = "全屏清弹 · 回血40% · 满盾100% · 减伤35%+移速22%(8秒)"
        ),
        SkillSpec(
            id = "sk_uni_tri_element_aura", name = "三元圣歌",
            desc = "消耗42蓝量，冷却28.0秒。开启8.0秒三元附魔：所有武器攻击必定同时触发冰霜减速、烈焰灼烧与雷链跳跃，攻击力+25%，并放射12道元素星弹（单发135基础伤害）。",
            cooldown = 28.0f, rarity = SkillRarity.LEGENDARY, accentColor = Color(0xFFC084FC),
            isBookExclusive = true, slotType = SkillSlotType.ULTIMATE, energyCost = 42, roleTag = SkillRoleTag.BUFF,
            specSummary = "攻击附带冰/火/雷(8秒) · 攻击力+25% · 12道星弹(135伤)"
        ),
        SkillSpec(
            id = "sk_uni_god_mode_burst", name = "神格解放",
            desc = "消耗44蓝量，冷却30.0秒。清除360px弹幕并开启7.5秒巅峰爆发：攻击力+40%、暴击率+35%、暴击伤害+55%、攻击速度+35%且武器零蓝耗。",
            cooldown = 30.0f, rarity = SkillRarity.MYTHIC, accentColor = Color(0xFFFFD166),
            isBookExclusive = true, slotType = SkillSlotType.ULTIMATE, energyCost = 44, roleTag = SkillRoleTag.BUFF,
            specSummary = "攻击力+40% · 暴击+35% · 暴伤+55% · 攻速+35% · 零耗蓝(7.5秒)"
        ),
        SkillSpec(
            id = "sk_uni_genesis_pulse", name = "创世律动",
            desc = "消耗0蓝量，冷却28.0秒。清除全屏弹幕，立即回复100点蓝量、35%血量与70%护盾，重置技能槽1与闪避冷却，并令周围380px敌人易伤+25%(5.0秒)。",
            cooldown = 28.0f, rarity = SkillRarity.MYTHIC, accentColor = Color(0xFF2EE59D),
            isBookExclusive = true, slotType = SkillSlotType.ULTIMATE, energyCost = 0, roleTag = SkillRoleTag.SUPPORT,
            specSummary = "回蓝100 · 回血35% · 回盾70% · 重置槽1与闪避 · 易伤25%", restoresMana = true
        ),
        SkillSpec(
            id = "sk_uni_mirror_barrage", name = "万象弹幕",
            desc = "消耗46蓝量，冷却26.0秒。向四周连续释放28道穿透/追踪混合星弹（单发175基础伤害，必暴击，附带冰霜与烈焰），覆盖全屏制造元素融化。",
            cooldown = 26.0f, rarity = SkillRarity.MYTHIC, accentColor = Color(0xFFFF4D6D),
            isBookExclusive = true, slotType = SkillSlotType.ULTIMATE, energyCost = 46, roleTag = SkillRoleTag.DAMAGE,
            specSummary = "28道混合星弹 · 单发175必暴伤 · 冰霜+烈焰融化"
        ),
        SkillSpec(
            id = "sk_uni_aegis_reflect", name = "反伤星环",
            desc = "消耗36蓝量，冷却25.0秒。清除360px弹幕并回满护盾，开启7.0秒反震护盾：减伤+40%，每次受击向周围220px释放160基础伤害星环反击。",
            cooldown = 25.0f, rarity = SkillRarity.LEGENDARY, accentColor = Color(0xFF67E8F9),
            isBookExclusive = true, slotType = SkillSlotType.ULTIMATE, energyCost = 36, roleTag = SkillRoleTag.SUPPORT,
            specSummary = "满盾100% · 减伤40%(7秒) · 受击反震220px(160伤)"
        ),

        // ==================== 8 Original Hero-Exclusive Skill Books ====================
        SkillSpec(
            id = "sk_iceya_glacial_rift", name = "极冰次元斩",
            desc = "【艾希亚专属】消耗27蓝量，冷却10.8秒。无敌瞬斩0.90秒并放射9道穿透冰晶剑刃（单发145基础伤害，必暴击），对240px内敌人造成145伤与2.6秒35%减速。",
            cooldown = 10.8f, rarity = SkillRarity.LEGENDARY, accentColor = Color(0xFF38BDF8),
            isBookExclusive = true, slotType = SkillSlotType.ACTIVE, heroId = "iceya", energyCost = 27, roleTag = SkillRoleTag.DAMAGE,
            specSummary = "9道穿透冰刃 · 单发145必暴伤 · 无敌0.9秒 · 减速35%"
        ),
        SkillSpec(
            id = "sk_iceya_absolute_zero", name = "霜月零度绝界",
            desc = "【艾希亚专属】消耗46蓝量，冷却28.0秒。无敌1.6秒并清除全屏弹幕，冻结全屏敌人5.5秒（减速35%）造成330必暴基础伤害，同时释放20道穿透碎冰斩（单发231基础伤害）。",
            cooldown = 28.0f, rarity = SkillRarity.MYTHIC, accentColor = Color(0xFF67E8F9),
            isBookExclusive = true, slotType = SkillSlotType.ULTIMATE, heroId = "iceya", energyCost = 46, roleTag = SkillRoleTag.DAMAGE,
            specSummary = "全屏清弹 · 冰封5.5秒+330伤 · 20道碎冰(231伤) · 无敌1.6秒"
        ),
        SkillSpec(
            id = "sk_lumina_drone_array", name = "相位浮游炮阵",
            desc = "【露米娜专属】消耗26蓝量，冷却11.0秒。发射14发追踪导弹（单发96基础伤害，必暴击，偶数发灼烧），并开启6.0秒武器零蓝耗、攻速+65%、弹体+1超频状态。",
            cooldown = 11.0f, rarity = SkillRarity.LEGENDARY, accentColor = Color(0xFFFF7A45),
            isBookExclusive = true, slotType = SkillSlotType.ACTIVE, heroId = "lumina", energyCost = 26, roleTag = SkillRoleTag.BUFF,
            specSummary = "14发追踪弹(96伤) · 零耗蓝+攻速65%+弹体1(6秒)"
        ),
        SkillSpec(
            id = "sk_lumina_supernova_strike", name = "超新星轨道天罚",
            desc = "【露米娜专属】消耗48蓝量，冷却29.0秒。清除全屏弹幕并轰炸10发巨型越障核爆（单发310基础伤害，195px爆破半径，附带灼烧），开启6.0秒武器零蓝耗超频暴走。",
            cooldown = 29.0f, rarity = SkillRarity.MYTHIC, accentColor = Color(0xFFFFB830),
            isBookExclusive = true, slotType = SkillSlotType.ULTIMATE, heroId = "lumina", energyCost = 48, roleTag = SkillRoleTag.DAMAGE,
            specSummary = "全屏清弹 · 10发核爆(310伤/195px) · 零耗蓝超频6秒"
        ),
        SkillSpec(
            id = "sk_nova_astral_matrix", name = "星辰脉冲矩阵",
            desc = "【诺瓦专属】消耗28蓝量，冷却10.5秒。回复35%护盾上限，射出12道追踪雷枪（单发152基础伤害，必暴击，减速35%），并对420px内敌人降下连锁星雷（152基础伤害）。",
            cooldown = 10.5f, rarity = SkillRarity.LEGENDARY, accentColor = Color(0xFFC084FC),
            isBookExclusive = true, slotType = SkillSlotType.ACTIVE, heroId = "nova", energyCost = 28, roleTag = SkillRoleTag.DAMAGE,
            specSummary = "12道追踪雷枪(152伤) · 420px雷击(152伤) · 回盾35%"
        ),
        SkillSpec(
            id = "sk_nova_akashic_galaxy", name = "阿卡西终焉星河",
            desc = "【诺瓦专属】消耗48蓝量，冷却30.0秒。无敌1.5秒、清除全屏弹幕并回满100%护盾；牵引全场非首领敌人造成340基础伤害，释放22道穿透星辉弹（单发221基础伤害）。",
            cooldown = 30.0f, rarity = SkillRarity.MYTHIC, accentColor = Color(0xFFE879F9),
            isBookExclusive = true, slotType = SkillSlotType.ULTIMATE, heroId = "nova", energyCost = 48, roleTag = SkillRoleTag.DAMAGE,
            specSummary = "全屏清弹 · 满盾100% · 聚怪340伤 + 22道星弹(221伤)"
        ),
        SkillSpec(
            id = "sk_lilith_crimson_thorns", name = "绯红荆棘收割",
            desc = "【莉莉丝专属】消耗26蓝量，冷却11.2秒。清除350px弹幕并回复55%护盾，射出10道穿透吸血血刃（单发142基础伤害，必暴击，附带灼烧），开启4.5秒攻击暴击吸血。",
            cooldown = 11.2f, rarity = SkillRarity.LEGENDARY, accentColor = Color(0xFFFF2E63),
            isBookExclusive = true, slotType = SkillSlotType.ACTIVE, heroId = "lilith", energyCost = 26, roleTag = SkillRoleTag.SUPPORT,
            specSummary = "清弹350px · 回盾55% · 10道血刃(142伤) · 吸血4.5秒"
        ),
        SkillSpec(
            id = "sk_lilith_eternal_requiem", name = "永夜血月葬歌",
            desc = "【莉莉丝专属】消耗46蓝量，冷却29.0秒。无敌1.4秒、清除全屏弹幕，回复45%血量与100%护盾；对全屏敌人造成335基础伤害并射出20道吸血血刃（单发241基础伤害）。",
            cooldown = 29.0f, rarity = SkillRarity.MYTHIC, accentColor = Color(0xFFFF1E56),
            isBookExclusive = true, slotType = SkillSlotType.ULTIMATE, heroId = "lilith", energyCost = 46, roleTag = SkillRoleTag.SUPPORT,
            specSummary = "全屏清弹 · 回血45%+满盾100% · 335伤+20道血刃(241伤)"
        ),

        // ==================== 8 NEW Hero-Exclusive Skill Books (2 per hero: Buff/Support) ====================
        SkillSpec(
            id = "sk_iceya_frost_focus", name = "冰心剑意",
            desc = "【艾希亚专属】消耗20蓝量，冷却12.5秒。凝神聚剑开启6.5秒极寒专注：暴击率+38%、暴击伤害+40%、移动速度+22%，并清除240px敌方弹幕。",
            cooldown = 12.5f, rarity = SkillRarity.LEGENDARY, accentColor = Color(0xFF67E8F9),
            isBookExclusive = true, slotType = SkillSlotType.ACTIVE, heroId = "iceya", energyCost = 20, roleTag = SkillRoleTag.BUFF,
            specSummary = "暴击率+38% · 暴伤+40% · 移速+22%(6.5秒) · 清弹240px"
        ),
        SkillSpec(
            id = "sk_iceya_mirror_blossom", name = "镜花水月界",
            desc = "【艾希亚专属】消耗38蓝量，冷却26.0秒。清除全屏弹幕、回满100%护盾并无敌1.8秒；7.0秒内攻击力+32%、暴击率+30%，令周围420px敌人减速35%(4.5秒)。",
            cooldown = 26.0f, rarity = SkillRarity.MYTHIC, accentColor = Color(0xFF38BDF8),
            isBookExclusive = true, slotType = SkillSlotType.ULTIMATE, heroId = "iceya", energyCost = 38, roleTag = SkillRoleTag.BUFF,
            specSummary = "无敌1.8秒 · 满盾100% · 攻击力+32%+暴击30%(7秒) · 减速4.5秒"
        ),
        SkillSpec(
            id = "sk_lumina_ammo_overdrive", name = "弹药精炼炉",
            desc = "【露米娜专属】消耗0蓝量，冷却15.0秒。立即回复65点蓝量并开启6.0秒武器零蓝耗超频：攻击速度+45%、攻击力+20%、弹体+1。",
            cooldown = 15.0f, rarity = SkillRarity.LEGENDARY, accentColor = Color(0xFFFFB830),
            isBookExclusive = true, slotType = SkillSlotType.ACTIVE, heroId = "lumina", energyCost = 0, roleTag = SkillRoleTag.SUPPORT,
            specSummary = "回蓝+65 · 零耗蓝+攻速45%+攻击20%(6秒)", restoresMana = true
        ),
        SkillSpec(
            id = "sk_lumina_fortress_protocol", name = "天盾火力协议",
            desc = "【露米娜专属】消耗40蓝量，冷却27.0秒。立即回复85%护盾上限并清除380px弹幕，开启7.5秒铁壁炮台协议：受击减伤+30%、攻击速度+55%、武器零蓝耗。",
            cooldown = 27.0f, rarity = SkillRarity.MYTHIC, accentColor = Color(0xFFFF7A45),
            isBookExclusive = true, slotType = SkillSlotType.ULTIMATE, heroId = "lumina", energyCost = 40, roleTag = SkillRoleTag.SUPPORT,
            specSummary = "回盾85% · 减伤30%+攻速55%+零耗蓝(7.5秒) · 清弹380px"
        ),
        SkillSpec(
            id = "sk_nova_mana_well", name = "星界灵泉",
            desc = "【诺瓦专属】消耗0蓝量，冷却14.5秒。立即回复85点蓝量与35%护盾上限，缩减另一槽位冷却3.0秒，并对320px内敌人施加易伤+22%(5.0秒)。",
            cooldown = 14.5f, rarity = SkillRarity.LEGENDARY, accentColor = Color(0xFFC084FC),
            isBookExclusive = true, slotType = SkillSlotType.ACTIVE, heroId = "nova", energyCost = 0, roleTag = SkillRoleTag.SUPPORT,
            specSummary = "回蓝+85 · 回盾35% · 另槽冷却-3.0秒 · 易伤22%(5秒)", restoresMana = true
        ),
        SkillSpec(
            id = "sk_nova_star_blessing", name = "星穹加护",
            desc = "【诺瓦专属】消耗40蓝量，冷却28.0秒。回满100%护盾、回复35%血量并清除全屏弹幕；8.0秒内全攻击附带冰/火/雷三元效果且暴击伤害+50%。",
            cooldown = 28.0f, rarity = SkillRarity.MYTHIC, accentColor = Color(0xFFE879F9),
            isBookExclusive = true, slotType = SkillSlotType.ULTIMATE, heroId = "nova", energyCost = 40, roleTag = SkillRoleTag.BUFF,
            specSummary = "满盾+回血35% · 全屏清弹 · 三元附魔+暴伤50%(8秒)"
        ),
        SkillSpec(
            id = "sk_lilith_blood_pact", name = "血契狂热",
            desc = "【莉莉丝专属】消耗18蓝量，冷却12.0秒。开启6.5秒血契狂热：攻击力+35%、暴击率+25%、暴击附带强效吸血(+2血量)，同时回复20%护盾。",
            cooldown = 12.0f, rarity = SkillRarity.LEGENDARY, accentColor = Color(0xFFFF2E63),
            isBookExclusive = true, slotType = SkillSlotType.ACTIVE, heroId = "lilith", energyCost = 18, roleTag = SkillRoleTag.BUFF,
            specSummary = "攻击力+35% · 暴击+25% · 吸血(6.5秒) · 回盾20%"
        ),
        SkillSpec(
            id = "sk_lilith_crimson_sanctuary", name = "绯月挽歌界",
            desc = "【莉莉丝专属】消耗38蓝量，冷却27.0秒。清除全屏弹幕，立即回复50%血量与60%护盾；令全屏敌人陷入易伤+30%与灼烧(6.0秒)，并在7.0秒内减伤+30%。",
            cooldown = 27.0f, rarity = SkillRarity.MYTHIC, accentColor = Color(0xFFFF1E56),
            isBookExclusive = true, slotType = SkillSlotType.ULTIMATE, heroId = "lilith", energyCost = 38, roleTag = SkillRoleTag.SUPPORT,
            specSummary = "全屏清弹 · 回血50%+回盾60% · 全屏易伤30%+减伤30%"
        ),
        SkillSpec(
            id = "sk_kuroha_thunder_seal", name = "雷樱超频印",
            desc = "【黑羽专属】消耗22蓝量，冷却11.5秒。开启6.5秒雷樱超频：攻击速度+40%、暴击率+28%、移动速度+24%，并向周围释放6枚穿透雷苦无（单发106基础伤害，附加雷印与冰缓）。",
            cooldown = 11.5f, rarity = SkillRarity.LEGENDARY, accentColor = Color(0xFFC084FC),
            isBookExclusive = true, slotType = SkillSlotType.ACTIVE, heroId = "kuroha", energyCost = 22, roleTag = SkillRoleTag.BUFF,
            specSummary = "攻击速度+40% · 暴击率+28% · 移动速度+24%(6.5秒) · 6枚雷苦无(106伤)"
        ),
        SkillSpec(
            id = "sk_kuroha_storm_clone", name = "岚影分身阵",
            desc = "【黑羽专属】消耗44蓝量，冷却28.0秒。无敌1.3秒并清除全屏弹幕，召唤岚影分身环射24枚弹墙雷樱苦无（单发212基础伤害，必暴击且叠加雷印），对全屏敌降下紫雷（265基础伤害）。",
            cooldown = 28.0f, rarity = SkillRarity.MYTHIC, accentColor = Color(0xFF38BDF8),
            isBookExclusive = true, slotType = SkillSlotType.ULTIMATE, heroId = "kuroha", energyCost = 44, roleTag = SkillRoleTag.DAMAGE,
            specSummary = "全屏清弹 · 无敌1.3秒 · 24枚弹墙苦无(212伤) · 全屏紫雷(265伤)"
        ),
        SkillSpec(
            id = "sk_seraphina_angel_chorus", name = "圣翼颂歌",
            desc = "【赛拉菲娜专属】消耗0蓝量，冷却14.0秒。立即回复85点蓝量、35%护盾上限与20%血量上限，并使另一技能槽冷却缩减3.0秒，放射6枚追踪音符（单发96基础伤害）。",
            cooldown = 14.0f, rarity = SkillRarity.LEGENDARY, accentColor = Color(0xFF67E8F9),
            isBookExclusive = true, slotType = SkillSlotType.ACTIVE, heroId = "seraphina", energyCost = 0, roleTag = SkillRoleTag.SUPPORT,
            specSummary = "回复蓝量+85 · 回复护盾35%+回复血量20% · 另槽冷却缩减3.0秒 · 6枚音符(96伤)", restoresMana = true
        ),
        SkillSpec(
            id = "sk_seraphina_divine_cathedral", name = "晨曦圣殿降临",
            desc = "【赛拉菲娜专属】消耗42蓝量，冷却29.0秒。清除全屏弹幕，无敌1.4秒、回满100%护盾与55%血量上限；开启8.0秒减伤+35%与攻击力+25%，轰出16道贯穿晨曦光矛（单发224基础伤害）。",
            cooldown = 29.0f, rarity = SkillRarity.MYTHIC, accentColor = Color(0xFFFFD166),
            isBookExclusive = true, slotType = SkillSlotType.ULTIMATE, heroId = "seraphina", energyCost = 42, roleTag = SkillRoleTag.SUPPORT,
            specSummary = "全屏清弹 · 满护盾+回复血量55% · 减伤35%+攻击力25%(8秒) · 16道光矛(224伤)"
        ),

        // ==================== 6 Talent Tree Milestone Exclusive Skills ====================
        SkillSpec(
            id = "sk_tree_crimson_execution", name = "天谴绝杀斩",
            desc = "【天赋树·毁灭之枝解锁】消耗26蓝量，冷却10.5秒。放射8道穿透血红斩波（单发175基础伤害，必暴击）；对血量低于45%的敌人额外造成+50%斩杀伤害。",
            cooldown = 10.5f, rarity = SkillRarity.LEGENDARY, accentColor = Color(0xFFFF2E63),
            isBookExclusive = true, slotType = SkillSlotType.ACTIVE, energyCost = 26,
            roleTag = SkillRoleTag.DAMAGE, unlockSource = SkillUnlockSource.TALENT_TREE,
            specSummary = "8道穿透斩(175必暴伤) · 低血45%以下斩杀+50%"
        ),
        SkillSpec(
            id = "sk_tree_supercrit_annihilation", name = "极暴灭世炮",
            desc = "【天赋树·毁灭终极解锁】消耗46蓝量，冷却28.0秒。开启6.5秒暴击率+45%与暴伤+60%（高额超暴击），并立即沿前方射出6道贯穿光束（单发280基础伤害，必超暴击）。",
            cooldown = 28.0f, rarity = SkillRarity.MYTHIC, accentColor = Color(0xFFFFD166),
            isBookExclusive = true, slotType = SkillSlotType.ULTIMATE, energyCost = 46,
            roleTag = SkillRoleTag.BUFF, unlockSource = SkillUnlockSource.TALENT_TREE,
            specSummary = "6道贯穿光束(280伤) · 暴击+45%+暴伤+60%(6.5秒)"
        ),
        SkillSpec(
            id = "sk_tree_iron_bastion", name = "不朽壁垒波",
            desc = "【天赋树·不朽之枝解锁】消耗22蓝量，冷却12.0秒。回满100%护盾上限并清除340px弹幕，击退周围260px敌人（120基础伤害），并在5.5秒内获得受击减伤+35%。",
            cooldown = 12.0f, rarity = SkillRarity.LEGENDARY, accentColor = Color(0xFF2EE59D),
            isBookExclusive = true, slotType = SkillSlotType.ACTIVE, energyCost = 22,
            roleTag = SkillRoleTag.SUPPORT, unlockSource = SkillUnlockSource.TALENT_TREE,
            specSummary = "满盾100% · 清弹340px · 减伤35%(5.5秒) · 260px伤120"
        ),
        SkillSpec(
            id = "sk_tree_immortal_revival", name = "不灭圣魂降临",
            desc = "【天赋树·不朽终极解锁】消耗42蓝量，冷却30.0秒。无敌2.0秒、清除全屏弹幕，立即回复55%血量与100%护盾；8.0秒内减伤+40%且每次受击触发220px(180伤)圣辉反震。",
            cooldown = 30.0f, rarity = SkillRarity.MYTHIC, accentColor = Color(0xFF34D399),
            isBookExclusive = true, slotType = SkillSlotType.ULTIMATE, energyCost = 42,
            roleTag = SkillRoleTag.SUPPORT, unlockSource = SkillUnlockSource.TALENT_TREE,
            specSummary = "无敌2.0秒 · 回血55%+满盾 · 减伤40%+反震(8秒)"
        ),
        SkillSpec(
            id = "sk_tree_arcane_conduit", name = "星穹导能阵",
            desc = "【天赋树·奥术之枝解锁】消耗0蓝量，冷却14.0秒。立即回复80点蓝量并令另一技能槽冷却-4.0秒，展开法阵向380px内所有敌人发射12道追踪奥术星弹（单发132基础伤害）。",
            cooldown = 14.0f, rarity = SkillRarity.LEGENDARY, accentColor = Color(0xFFC084FC),
            isBookExclusive = true, slotType = SkillSlotType.ACTIVE, energyCost = 0,
            roleTag = SkillRoleTag.SUPPORT, unlockSource = SkillUnlockSource.TALENT_TREE,
            specSummary = "回蓝+80 · 另槽冷却-4.0秒 · 12道星弹(132伤)", restoresMana = true
        ),
        SkillSpec(
            id = "sk_tree_astral_omni_storm", name = "万象星穹风暴",
            desc = "【天赋树·奥术终极解锁】消耗44蓝量，冷却29.0秒。清除全屏弹幕并令全屏敌人易伤+30%(6秒)，释放24道三元星爆（单发220基础伤害，附带冰/火/雷），开启7.0秒攻击力+30%与零耗蓝。",
            cooldown = 29.0f, rarity = SkillRarity.MYTHIC, accentColor = Color(0xFFE879F9),
            isBookExclusive = true, slotType = SkillSlotType.ULTIMATE, energyCost = 44,
            roleTag = SkillRoleTag.DAMAGE, unlockSource = SkillUnlockSource.TALENT_TREE,
            specSummary = "24道三元星爆(220伤) · 全屏易伤30% · 攻击力+30%+零耗蓝(7秒)"
        )
    )

    /** Monster/merchant droppable Skill Books strictly exclude Signature & Talent Tree unlocks. */
    val bookExclusiveSkills: List<SkillSpec> =
        allSkills.filter { it.unlockSource == SkillUnlockSource.BOOK_DROP }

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
        "kuroha" -> byId("sk_kuroha_shadow_step")
        "seraphina" -> byId("sk_seraphina_hymn_barrier")
        else -> byId("sk_phantom_slash")
    }

    fun defaultSkill2ForHero(heroId: String): SkillSpec = when (heroId) {
        "iceya" -> byId("sk_sword_domain")
        "lumina" -> byId("sk_orbital_barrage")
        "nova" -> byId("sk_blackhole_singularity")
        "lilith" -> byId("sk_blood_moon")
        "kuroha" -> byId("sk_kuroha_raijin_dance")
        "seraphina" -> byId("sk_seraphina_heaven_judgment")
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

    fun generateInRunMerchantStock(
        floor: Int,
        rng: Random,
        currentHeroId: String = "",
        luckBonus: Float = 0f,
        previousOfferKinds: Set<MerchantOfferKind> = emptySet()
    ): List<InRunShopOffer> {
        val offers = mutableListOf<InRunShopOffer>()

        fun makeSupply(kind: MerchantOfferKind): InRunShopOffer {
            val uid = "${kind.name}_${rng.nextInt(1_000_000)}"
            return when (kind) {
                MerchantOfferKind.HEAL_POTION -> InRunShopOffer(
                    id = uid, title = "急救药剂", desc = "回复 22% 血量上限（35–110）",
                    goldPrice = 220 + floor * 70, accentColor = Color(0xFF2EE59D),
                    healPct = 0.22f, kind = kind
                )
                MerchantOfferKind.SHIELD_CELL -> InRunShopOffer(
                    id = uid, title = "护盾充能器", desc = "回复 45% 护盾上限与 35 蓝量",
                    goldPrice = 190 + floor * 65, accentColor = Color(0xFF00F0FF),
                    shieldPct = 0.45f, energyAmount = 35, kind = kind
                )
                MerchantOfferKind.ENERGY_ELIXIR -> InRunShopOffer(
                    id = uid, title = "蓝晶魔药", desc = "立即回复 65 点蓝量与 18% 护盾",
                    goldPrice = 175 + floor * 55, accentColor = Color(0xFF38BDF8),
                    energyAmount = 65, shieldPct = 0.18f, kind = kind
                )
                else -> InRunShopOffer(
                    id = uid, title = "战地补给箱", desc = "回复 18% 血量、35% 护盾与 60 蓝量",
                    goldPrice = 340 + floor * 105, accentColor = Color(0xFFFFB830),
                    healPct = 0.18f, shieldPct = 0.35f, energyAmount = 60, kind = MerchantOfferKind.FIELD_KIT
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
                goldPrice = price, accentColor = wpn.rarity.color,
                kind = MerchantOfferKind.WEAPON_SALE, weapon = wpn
            )
        }

        fun makeElixir(kind: MerchantOfferKind): InRunShopOffer {
            val uid = "${kind.name}_${rng.nextInt(1_000_000)}"
            return when (kind) {
                MerchantOfferKind.WEAPON_ENCHANT -> InRunShopOffer(
                    id = uid, title = "星炉磨刀石", desc = "当前手持武器强化等级立即 +1",
                    goldPrice = 320 + floor * 110, accentColor = Color(0xFFFFB830),
                    kind = kind, enchantPlus = 1
                )
                MerchantOfferKind.STAT_ATK_ELIXIR -> InRunShopOffer(
                    id = uid, title = "狂怒攻击药剂", desc = "本局全武器伤害永久 +10%",
                    goldPrice = 360 + floor * 125, accentColor = Color(0xFFFF4D6D),
                    kind = kind, bonusAtkPct = 0.10f
                )
                MerchantOfferKind.STAT_CRIT_ELIXIR -> InRunShopOffer(
                    id = uid, title = "鹰眼暴击药剂", desc = "本局暴击率永久 +8%",
                    goldPrice = 350 + floor * 115, accentColor = Color(0xFFF59E0B),
                    kind = kind, bonusCritPct = 0.08f
                )
                MerchantOfferKind.MAX_HP_TONIC -> InRunShopOffer(
                    id = uid, title = "生命原液", desc = "本局血量上限 +25 并立即回复 25 血量",
                    goldPrice = 310 + floor * 100, accentColor = Color(0xFF2EE59D),
                    kind = kind, bonusMaxHp = 25
                )
                else -> InRunShopOffer(
                    id = uid, title = "聚能魔晶", desc = "本局蓝量上限 +35 并回复一半蓝量",
                    goldPrice = 280 + floor * 90, accentColor = Color(0xFF38BDF8),
                    kind = MerchantOfferKind.MAX_ENERGY_TONIC, bonusMaxEnergy = 35
                )
            }
        }

        val supplyPool = listOf(
            MerchantOfferKind.HEAL_POTION, MerchantOfferKind.SHIELD_CELL,
            MerchantOfferKind.ENERGY_ELIXIR, MerchantOfferKind.FIELD_KIT
        )
        val freshSupplies = supplyPool.filter { it !in previousOfferKinds }.ifEmpty { supplyPool }
        val supply1Kind = freshSupplies[rng.nextInt(freshSupplies.size)]
        offers.add(makeSupply(supply1Kind))
        offers.add(makeWeaponOffer(1f))

        val elixirPool = listOf(
            MerchantOfferKind.WEAPON_ENCHANT, MerchantOfferKind.STAT_ATK_ELIXIR,
            MerchantOfferKind.STAT_CRIT_ELIXIR, MerchantOfferKind.MAX_HP_TONIC, MerchantOfferKind.MAX_ENERGY_TONIC
        )
        val freshElixirs = elixirPool.filter { it !in previousOfferKinds }.ifEmpty { elixirPool }
        val elixirKind = freshElixirs[rng.nextInt(freshElixirs.size)]
        offers.add(makeElixir(elixirKind))

        val pickShardPouch = (MerchantOfferKind.SHARD_POUCH !in previousOfferKinds && rng.nextFloat() < 0.38f) ||
            (MerchantOfferKind.RELIC_BUFF in previousOfferKinds && rng.nextFloat() < 0.65f)
        if (pickShardPouch) {
            val shards = 18 + floor * 4 + rng.nextInt(0, 14)
            offers.add(
                InRunShopOffer(
                    id = "m_shard_${rng.nextInt(1_000_000)}",
                    title = "魂晶锦囊 (+$shards)", desc = "获得 $shards 枚局外成长魂晶",
                    goldPrice = 240 + floor * 85, accentColor = Color(0xFFC084FC),
                    kind = MerchantOfferKind.SHARD_POUCH, shardAmount = shards
                )
            )
        } else {
            val relic = EventAndAchievementCatalog.relics[rng.nextInt(EventAndAchievementCatalog.relics.size)]
            offers.add(
                InRunShopOffer(
                    id = "m_relic_${relic.id}_${rng.nextInt(9999)}",
                    title = "【增益】${relic.name}", desc = "${relic.category} · ${relic.desc}",
                    goldPrice = 460 + floor * 150, accentColor = relic.accentColor,
                    kind = MerchantOfferKind.RELIC_BUFF, relic = relic
                )
            )
        }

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
                    accentColor = book.rarity.color, skillBook = book, kind = MerchantOfferKind.SKILL_BOOK
                )
            )
        } else {
            val bonusRoll = rng.nextFloat()
            when {
                bonusRoll < 0.36f -> offers.add(makeSupply(supplyPool.filter { it != supply1Kind }.random(rng)))
                bonusRoll < 0.68f -> offers.add(makeWeaponOffer(0.85f))
                else -> offers.add(makeElixir(elixirPool.filter { it != elixirKind }.random(rng)))
            }
        }
        return offers
    }
}
