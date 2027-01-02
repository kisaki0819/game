package com.example.game.catalog

import androidx.compose.ui.graphics.Color

data class BiomeTheme(
    val id: String,
    val name: String,
    val floorBgHex: Long,
    val tileDarkHex: Long,
    val tileLightHex: Long,
    val wallHex: Long,
    val accentHex: Long
)

enum class EventOutcomeType {
    HEAL_FULL,
    SACRIFICE_FOR_LEGENDARY,
    GLITCH_OVERCLOCK,
    REFORGE_WEAPON,
    BUY_RELIC_BOOST,
    CURSED_TREASURE,
    SPAWN_ELITE_BOUNTY,
    GAIN_GOLD_AND_SHARDS,
    GAMBLE_DICE,
    TEMPER_SIGNATURE,
    SCHOLAR_STUDY,
    MANA_WELLSPRING,
    SHADOW_CONTRACT,
    MIRROR_RELIC
}

data class EventOption(
    val title: String,
    val desc: String,
    val accentColor: Color,
    val outcome: EventOutcomeType
)

data class SpireRandomEvent(
    val id: String,
    val title: String,
    val tag: String,
    val narrative: String,
    val options: List<EventOption>
)

enum class RelicEffectType {
    ATK_UP,
    CRIT_UP,
    CRIT_DMG_UP,
    FIRE_RATE_UP,
    MAX_HP_UP,
    SHIELD_REGEN_UP,
    MOVE_SPEED_UP,
    SKILL_CDR_UP,
    ENERGY_POOL_UP,
    DASH_CDR_UP,
    FROST_PROC,
    BURN_PROC,
    LIGHTNING_CRIT_PROC,
    VAMP_KILL,
    FIRST_STRIKE_DMG,
    EXECUTE_DMG,
    BULLET_VELOCITY_UP,
    GOLD_MAGNET,
    SHIELD_SHOCKWAVE,
    PERIODIC_HOMING_MISSILE
}

data class RoguelikeRelic(
    val id: String,
    val name: String,
    val desc: String,
    val category: String,
    val effect: RelicEffectType,
    val value: Float,
    val accentColor: Color
)

data class AchievementSpec(
    val id: String,
    val title: String,
    val desc: String,
    val category: String,
    val rewardShards: Long,
    val rewardTitle: String = "",
    val checkUnlocked: (
        bestFloor: Long,
        bestScore: Long,
        totalKills: Long,
        totalRuns: Long,
        totalSynth: Long,
        unlockedSkins: Int,
        playedCoop: Boolean,
        maxTalent: Long,
        unlockedHeroes: Int,
        unlockedPets: Int,
        equipmentCount: Int,
        bagLevel: Int
    ) -> Boolean
)

object EventAndAchievementCatalog {
    val biomes: List<BiomeTheme> = listOf(
        BiomeTheme(
            id = "neon_ruins",
            name = "霓虹废墟",
            floorBgHex = 0xFF0B0A18,
            tileDarkHex = 0xFF121126,
            tileLightHex = 0xFF1A1836,
            wallHex = 0xFF232048,
            accentHex = 0xFF00F0FF
        ),
        BiomeTheme(
            id = "crimson_spire",
            name = "猩红回廊",
            floorBgHex = 0xFF140912,
            tileDarkHex = 0xFF1F0E1B,
            tileLightHex = 0xFF2B1325,
            wallHex = 0xFF421831,
            accentHex = 0xFFFF2E63
        ),
        BiomeTheme(
            id = "void_foundry",
            name = "熔炉工坊",
            floorBgHex = 0xFF120F0A,
            tileDarkHex = 0xFF1D1811,
            tileLightHex = 0xFF292117,
            wallHex = 0xFF3E3120,
            accentHex = 0xFFFFB830
        ),
        BiomeTheme(
            id = "frost_sanctum",
            name = "霜冻密室",
            floorBgHex = 0xFF07131C,
            tileDarkHex = 0xFF0D202F,
            tileLightHex = 0xFF142E42,
            wallHex = 0xFF1D435E,
            accentHex = 0xFF67E8F9
        ),
        BiomeTheme(
            id = "venom_crypt",
            name = "翠毒地穴",
            floorBgHex = 0xFF08140E,
            tileDarkHex = 0xFF0F241A,
            tileLightHex = 0xFF173325,
            wallHex = 0xFF224B36,
            accentHex = 0xFF2EE59D
        ),
        BiomeTheme(
            id = "astral_core",
            name = "星界王座",
            floorBgHex = 0xFF0E081F,
            tileDarkHex = 0xFF170E33,
            tileLightHex = 0xFF221547,
            wallHex = 0xFF342069,
            accentHex = 0xFFB366FF
        )
    )

    fun biomeForFloor(floor: Int, biomeOffset: Int = 0): BiomeTheme {
        val index = ((floor - 1).coerceAtLeast(0) + biomeOffset.coerceAtLeast(0)) % biomes.size
        return biomes[index]
    }

    val randomEvents: List<SpireRandomEvent> = listOf(
        SpireRandomEvent(
            id = "evt_narrator_terminal",
            title = "冒烟的红色终端",
            tag = "奇遇",
            narrative = "「请沿着箭头走，别碰那台快炸了的终端。」\n耳机里传来极其嫌弃的催促声——但屏幕里好像卡着一堆极品代码。",
            options = listOf(
                EventOption("[砸开终端]", "暴击率 +7%、攻击速度 +8%、魂晶 +12", Color(0xFF00F0FF), EventOutcomeType.GLITCH_OVERCLOCK),
                EventOption("[乖乖听话]", "血量、护盾、蓝量全回满", Color(0xFF2EE59D), EventOutcomeType.HEAL_FULL)
            )
        ),
        SpireRandomEvent(
            id = "evt_blood_altar",
            title = "血月石台",
            tag = "献祭",
            narrative = "石台上刻着一行斑驳的小字：「想要好家伙？拿点血来换，别小气。」",
            options = listOf(
                EventOption("[割破掌心] 失去 30% 当前血量", "按当前层数概率换取随机武器", Color(0xFFFF2E63), EventOutcomeType.SACRIFICE_FOR_LEGENDARY),
                EventOption("[拜一拜就走]", "回复血量 +25、金币 +80、魂晶 +10", Color(0xFFFFB830), EventOutcomeType.GAIN_GOLD_AND_SHARDS)
            )
        ),
        SpireRandomEvent(
            id = "evt_mystic_anvil",
            title = "流浪铁匠",
            tag = "工坊",
            narrative = "一个戴着歪铁桶头盔的怪人正对着火星发呆：「把手里的家伙递过来，我给你敲两锤。」",
            options = listOf(
                EventOption("[给他敲两锤]", "主武器强化 +1，额外觉醒一条词缀", Color(0xFFB366FF), EventOutcomeType.REFORGE_WEAPON),
                EventOption("[只要补给]", "金币 +80、魂晶 +10", Color(0xFFFFB830), EventOutcomeType.GAIN_GOLD_AND_SHARDS)
            )
        ),
        SpireRandomEvent(
            id = "evt_cursed_vault",
            title = "上锁的暗金棺椁",
            tag = "高危",
            narrative = "缝隙里透出刺眼的微光，但里面明显有东西在挠棺材板。",
            options = listOf(
                EventOption("[一脚踹开]", "按层数概率掉落武器 + 魂晶，惊动 2 名精英怪", Color(0xFFFF2E63), EventOutcomeType.CURSED_TREASURE),
                EventOption("[接下悬赏]", "召唤悬赏精英，击败赚双倍积分与武器", Color(0xFF00F0FF), EventOutcomeType.SPAWN_ELITE_BOUNTY),
                EventOption("[稳妥离开]", "攻击力 +8%、血量上限 +12", Color(0xFF2EE59D), EventOutcomeType.BUY_RELIC_BOOST)
            )
        ),
        SpireRandomEvent(
            id = "evt_gambler_dice",
            title = "霓虹赌徒的骰桌",
            tag = "博弈",
            narrative = "戴着像素狐面的庄家摇晃着两颗发光骰子：「压一次大的吗？赢了满载而归，输了留点彩头。」",
            options = listOf(
                EventOption("[孤注一掷]", "50%概率获 180金币、25魂晶与精良+武器；50%损失20%当前血量并获50金币", Color(0xFFFFB830), EventOutcomeType.GAMBLE_DICE),
                EventOption("[礼貌谢绝]", "回复血量 +25、金币 +80、魂晶 +10", Color(0xFF2EE59D), EventOutcomeType.GAIN_GOLD_AND_SHARDS)
            )
        ),
        SpireRandomEvent(
            id = "evt_weapon_temper",
            title = "星陨古炉遗迹",
            tag = "淬炼",
            narrative = "半截埋在星尘里的古炉仍残留着炽蓝余烬，恰好能淬炼你随身的专属武装。",
            options = listOf(
                EventOption("[淬炼专属武装]", "花费120金币(不足则免费)使专属武器强化 +2 并觉醒新词缀", Color(0xFF00F0FF), EventOutcomeType.TEMPER_SIGNATURE),
                EventOption("[收集星尘]", "攻击力 +8%、血量上限 +12", Color(0xFFFFB830), EventOutcomeType.BUY_RELIC_BOOST)
            )
        ),
        SpireRandomEvent(
            id = "evt_wandering_scholar",
            title = "漂流秘典学者",
            tag = "秘典",
            narrative = "抱着厚厚古书的少女推了推圆框眼镜：「要借阅我的残本吗？或许能悟出新的招式。」",
            options = listOf(
                EventOption("[研习秘典残卷]", "35%概率掉落适配技能书；否则蓝量上限 +30 且蓝量回复速度 +15%", Color(0xFFC084FC), EventOutcomeType.SCHOLAR_STUDY),
                EventOption("[打听宝藏线索]", "金币 +80、魂晶 +10、回复血量 +25", Color(0xFFFFB830), EventOutcomeType.GAIN_GOLD_AND_SHARDS)
            )
        ),
        SpireRandomEvent(
            id = "evt_mana_wellspring",
            title = "星能灵泉",
            tag = "祝福",
            narrative = "地脉裂隙中涌出澄澈的青蓝星泉，空气里弥漫着令人精神一振的魔力微光。",
            options = listOf(
                EventOption("[畅饮星泉]", "蓝量回满、蓝量上限 +35 并立即重置全部技能冷却", Color(0xFF38BDF8), EventOutcomeType.MANA_WELLSPRING),
                EventOption("[静心调息]", "血量、护盾、蓝量全回满", Color(0xFF2EE59D), EventOutcomeType.HEAL_FULL)
            )
        ),
        SpireRandomEvent(
            id = "evt_shadow_broker",
            title = "暗影契约使者",
            tag = "契约",
            narrative = "「我能让你手中的兵刃锋芒倍增，代价只是让接下来的猎物……稍微狂躁一点。」",
            options = listOf(
                EventOption("[签署契约]", "本局永久攻击力 +22%、暴击率 +12%；后续怪物进入狂暴强化", Color(0xFFFF2E63), EventOutcomeType.SHADOW_CONTRACT),
                EventOption("[拒绝诱惑]", "攻击力 +8%、血量上限 +12", Color(0xFF2EE59D), EventOutcomeType.BUY_RELIC_BOOST)
            )
        ),
        SpireRandomEvent(
            id = "evt_relic_mirror",
            title = "幻影双生之镜",
            tag = "镜像",
            narrative = "水银般的镜面映出你携带的战利品，微光晃动间仿佛能复制出第二份力量。",
            options = listOf(
                EventOption("[映照增益]", "随机复制 1 个已有增益效果（若无增益则直接赐予 1 个随机增益）", Color(0xFFE879F9), EventOutcomeType.MIRROR_RELIC),
                EventOption("[击碎镜面]", "暴击率 +7%、攻击速度 +8%、魂晶 +12", Color(0xFF00F0FF), EventOutcomeType.GLITCH_OVERCLOCK)
            )
        )
    )

    fun describeEventWeaponOdds(floor: Int, isCursedVault: Boolean): String = if (!isCursedVault) {
        when {
            floor <= 2 -> "当前F$floor 概率：普通60% / 精良36% / 史诗4% / 传说0%"
            floor <= 4 -> "当前F$floor 概率：普通20% / 精良58% / 史诗20% / 传说2%"
            floor <= 6 -> "当前F$floor 概率：精良35% / 史诗55% / 传说10%"
            else -> "当前F$floor 概率：精良10% / 史诗62% / 传说28%"
        }
    } else {
        when {
            floor <= 2 -> "当前F$floor 概率：普通55% / 精良40% / 史诗5% / 传说0%"
            floor <= 5 -> "当前F$floor 概率：普通15% / 精良53% / 史诗27% / 传说5%"
            else -> "当前F$floor 概率：精良20% / 史诗55% / 传说25%"
        }
    }

    /**
     * 20 balanced, tactical Roguelike buffs across 4 archetypes (攻击 / 生存 / 机动 / 元素).
     * Individual gains are intentionally disciplined so players assemble synergies over multiple floors
     * rather than becoming invincible on Floor 2.
     */
    val relics: List<RoguelikeRelic> = listOf(
        // 攻击类 (Offense)
        RoguelikeRelic("rel_atk", "磨刃油石", "全武器基础伤害 +9%", "攻击", RelicEffectType.ATK_UP, 0.09f, Color(0xFFFF2E63)),
        RoguelikeRelic("rel_crit", "精准准星", "暴击率 +6%", "攻击", RelicEffectType.CRIT_UP, 0.06f, Color(0xFFFFB830)),
        RoguelikeRelic("rel_crit_dmg", "致命弱点", "暴击伤害 +22%", "攻击", RelicEffectType.CRIT_DMG_UP, 0.22f, Color(0xFFFF7A45)),
        RoguelikeRelic("rel_rate", "轻量化扳机", "攻击速度 +9%", "攻击", RelicEffectType.FIRE_RATE_UP, 0.09f, Color(0xFF00F0FF)),
        RoguelikeRelic("rel_first_strike", "破甲尖刺", "对满血目标首击伤害 +24%", "攻击", RelicEffectType.FIRST_STRIKE_DMG, 0.24f, Color(0xFFF43F5E)),
        RoguelikeRelic("rel_execute", "处决本能", "对低血量(<35%)敌人伤害 +22%", "攻击", RelicEffectType.EXECUTE_DMG, 0.22f, Color(0xFFFB7185)),

        // 生存类 (Defense)
        RoguelikeRelic("rel_hp", "生命嫩芽", "血量上限 +18，回复 20 血量", "生存", RelicEffectType.MAX_HP_UP, 18f, Color(0xFF2EE59D)),
        RoguelikeRelic("rel_shield", "稳固力场", "护盾上限 +14，回盾速度略增", "生存", RelicEffectType.SHIELD_REGEN_UP, 14f, Color(0xFF38BDF8)),
        RoguelikeRelic("rel_vamp", "嗜血獠牙", "每击杀 6 名敌人回复 4 血量", "生存", RelicEffectType.VAMP_KILL, 4f, Color(0xFFFF4D6D)),
        RoguelikeRelic("rel_shockwave", "反震护甲", "破盾时震退周围敌人，受伤无敌 +0.2s", "生存", RelicEffectType.SHIELD_SHOCKWAVE, 0.20f, Color(0xFF60A5FA)),

        // 机动与功能类 (Utility & Mobility)
        RoguelikeRelic("rel_speed", "疾风护腿", "移动速度 +10%", "机动", RelicEffectType.MOVE_SPEED_UP, 0.10f, Color(0xFF34D399)),
        RoguelikeRelic("rel_cdr", "精密发条", "主动技能冷却 -10%", "机动", RelicEffectType.SKILL_CDR_UP, 0.10f, Color(0xFFB366FF)),
        RoguelikeRelic("rel_energy", "蓄能电池", "蓝量上限 +25，蓝量回复速度 +18%", "机动", RelicEffectType.ENERGY_POOL_UP, 25f, Color(0xFFFBBF24)),
        RoguelikeRelic("rel_dash", "幻影推进器", "闪避冷却 -18%", "机动", RelicEffectType.DASH_CDR_UP, 0.18f, Color(0xFF2DD4BF)),
        RoguelikeRelic("rel_velocity", "磁轨加速管", "弹道速度与射程 +18%", "机动", RelicEffectType.BULLET_VELOCITY_UP, 0.18f, Color(0xFF22D3EE)),
        RoguelikeRelic("rel_magnet", "战利品磁铁", "金币收益 +25%，自动拾取范围扩大", "机动", RelicEffectType.GOLD_MAGNET, 0.25f, Color(0xFFFFD166)),

        // 元素与触发类 (Elemental & Procs)
        RoguelikeRelic("rel_frost", "寒霜附魔", "普攻 22% 概率减速敌人", "元素", RelicEffectType.FROST_PROC, 0.22f, Color(0xFF67E8F9)),
        RoguelikeRelic("rel_burn", "余烬火种", "普攻 22% 概率附加灼烧", "元素", RelicEffectType.BURN_PROC, 0.22f, Color(0xFFFF8C42)),
        RoguelikeRelic("rel_lightning", "静电线圈", "暴击时 35% 概率触发雷电链", "元素", RelicEffectType.LIGHTNING_CRIT_PROC, 0.35f, Color(0xFFC084FC)),
        RoguelikeRelic("rel_homing", "微型追踪匣", "每 3 次攻击额外发射 1 发追踪微弹", "元素", RelicEffectType.PERIODIC_HOMING_MISSILE, 1f, Color(0xFFE879F9))
    )

    fun relicById(id: String): RoguelikeRelic? = relics.firstOrNull { it.id == id }

    val achievements: List<AchievementSpec> = listOf(
        // 冒险深度 (Exploration)
        AchievementSpec("ach_first_run", "初入地牢", "完成首场尖塔冒险", "冒险", 150L, "见习猎刃") { _, _, _, runs, _, _, _, _, _, _, _, _ -> runs >= 1 },
        AchievementSpec("ach_runs_10", "身经百战", "累计完成 10 场尖塔出征", "冒险", 450L, "尖塔老兵") { _, _, _, runs, _, _, _, _, _, _, _, _ -> runs >= 10 },
        AchievementSpec("ach_floor_3", "血月破门", "单局杀入第 3 层", "冒险", 240L, "破门先锋") { floor, _, _, _, _, _, _, _, _, _, _, _ -> floor >= 3 },
        AchievementSpec("ach_floor_5", "深层突破", "单局杀入第 5 层", "冒险", 480L, "深层勇者") { floor, _, _, _, _, _, _, _, _, _, _, _ -> floor >= 5 },
        AchievementSpec("ach_floor_8", "尖塔登顶", "通关第 8 层星界王座", "冒险", 1_200L, "星界征服者") { floor, _, _, _, _, _, _, _, _, _, _, _ -> floor >= 8 },
        AchievementSpec("ach_endless_15", "深渊常客", "无尽模式抵达第 15 层", "冒险", 2_800L, "深渊行者") { floor, _, _, _, _, _, _, _, _, _, _, _ -> floor >= 15 },
        AchievementSpec("ach_endless_25", "无尽传奇", "无尽模式抵达第 25 层", "冒险", 6_800L, "永恒主宰") { floor, _, _, _, _, _, _, _, _, _, _, _ -> floor >= 25 },

        // 战斗杀敌 (Combat)
        AchievementSpec("ach_kills_50", "热身完毕", "累计击败 50 只怪物", "战斗", 180L, "初露锋芒") { _, _, kills, _, _, _, _, _, _, _, _, _ -> kills >= 50 },
        AchievementSpec("ach_kills_300", "无双割草", "累计击败 300 只怪物", "战斗", 520L, "弹幕清道夫") { _, _, kills, _, _, _, _, _, _, _, _, _ -> kills >= 300 },
        AchievementSpec("ach_kills_1000", "千人斩", "累计击败 1,000 只怪物", "战斗", 1_600L, "血月修罗") { _, _, kills, _, _, _, _, _, _, _, _, _ -> kills >= 1000 },
        AchievementSpec("ach_kills_3000", "魔物天敌", "累计击败 3,000 只怪物", "战斗", 4_200L, "灭世剑圣") { _, _, kills, _, _, _, _, _, _, _, _, _ -> kills >= 3000 },
        AchievementSpec("ach_score_20k", "积分狂人", "单局得分突破 20,000", "战斗", 420L, "战局新星") { _, score, _, _, _, _, _, _, _, _, _, _ -> score >= 20_000 },
        AchievementSpec("ach_score_80k", "殿堂高分", "单局得分突破 80,000", "战斗", 1_500L, "高分收割机") { _, score, _, _, _, _, _, _, _, _, _, _ -> score >= 80_000 },
        AchievementSpec("ach_score_250k", "尖塔神话", "单局得分突破 250,000", "战斗", 5_000L, "霓虹传说") { _, score, _, _, _, _, _, _, _, _, _, _ -> score >= 250_000 },

        // 锻造与养成 (Growth)
        AchievementSpec("ach_synth_1", "首次熔铸", "局内成功锻造 1 把高阶武器", "养成", 220L, "星炉学徒") { _, _, _, _, synth, _, _, _, _, _, _, _ -> synth >= 1 },
        AchievementSpec("ach_synth_5", "神兵大师", "累计成功锻造 5 把武器", "养成", 760L, "铁砧大师") { _, _, _, _, synth, _, _, _, _, _, _, _ -> synth >= 5 },
        AchievementSpec("ach_synth_15", "传说铁匠", "累计成功锻造 15 把武器", "养成", 2_400L, "神话铸造师") { _, _, _, _, synth, _, _, _, _, _, _, _ -> synth >= 15 },
        AchievementSpec("ach_talent_5", "天赋觉醒", "任意局外天赋升至 Lv.5", "养成", 420L, "潜能唤醒") { _, _, _, _, _, _, _, maxT, _, _, _, _ -> maxT >= 5 },
        AchievementSpec("ach_talent_10", "满级潜能", "任意局外天赋升至 Lv.10", "养成", 1_800L, "极限突破者") { _, _, _, _, _, _, _, maxT, _, _, _, _ -> maxT >= 10 },
        AchievementSpec("ach_bag_expand", "行囊扩容", "永久扩容至少 2 格武器背包", "养成", 460L, "次元行者") { _, _, _, _, _, _, _, _, _, _, _, bagLvl -> bagLvl >= 2 },

        // 收藏与社交 (Collection)
        AchievementSpec("ach_heroes_3", "小队集结", "解锁 3 名以上出战角色", "收藏", 900L, "剑姬指挥官") { _, _, _, _, _, _, _, _, heroes, _, _, _ -> heroes >= 3 },
        AchievementSpec("ach_skins_3", "换装达人", "收藏 3 套以上角色时装", "收藏", 640L, "时尚潮人") { _, _, _, _, _, skins, _, _, _, _, _, _ -> skins >= 3 },
        AchievementSpec("ach_pets_3", "萌宠成群", "解锁 3 位以上二次元宠物伙伴", "收藏", 960L, "星灵契约师") { _, _, _, _, _, _, _, _, _, pets, _, _ -> pets >= 3 },
        AchievementSpec("ach_coop_ally", "并肩刷图", "体验一次联机或局域网合作", "社交", 380L, "默契拍档") { _, _, _, _, _, _, coop, _, _, _, _, _ -> coop }
    )
}
