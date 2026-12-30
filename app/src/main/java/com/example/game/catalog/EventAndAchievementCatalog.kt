package com.example.game.catalog

import androidx.compose.ui.graphics.Color

data class BiomeTheme(
    val id: String,
    val name: String,
    val subtitle: String,
    val floorBgHex: Long,
    val tileDarkHex: Long,
    val tileLightHex: Long,
    val wallHex: Long,
    val accentHex: Long,
    val hazardLabel: String
)

enum class EventOutcomeType {
    HEAL_FULL,
    SACRIFICE_FOR_LEGENDARY,
    GLITCH_OVERCLOCK,
    REFORGE_WEAPON,
    BUY_RELIC_BOOST,
    CURSED_TREASURE,
    SPAWN_ELITE_BOUNTY,
    GAIN_GOLD_AND_SHARDS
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
    FIRE_RATE_UP,
    MAX_HP_UP,
    SHIELD_REGEN_UP,
    SKILL_CDR_UP,
    EXTRA_BULLET,
    VAMP_KILL
}

data class RoguelikeRelic(
    val id: String,
    val name: String,
    val desc: String,
    val effect: RelicEffectType,
    val value: Float,
    val accentColor: Color
)

data class AchievementSpec(
    val id: String,
    val title: String,
    val desc: String,
    val rewardShards: Long,
    val checkUnlocked: (bestFloor: Long, bestScore: Long, totalKills: Long, totalRuns: Long, totalSynth: Long, unlockedSkins: Int, playedCoop: Boolean, maxTalent: Long) -> Boolean
)

object EventAndAchievementCatalog {
    val biomes: List<BiomeTheme> = listOf(
        BiomeTheme(
            id = "neon_ruins",
            name = "霓虹废墟",
            subtitle = "1-X · 断电街区",
            floorBgHex = 0xFF0B0A18,
            tileDarkHex = 0xFF121126,
            tileLightHex = 0xFF1A1836,
            wallHex = 0xFF232048,
            accentHex = 0xFF00F0FF,
            hazardLabel = "故障光流"
        ),
        BiomeTheme(
            id = "crimson_spire",
            name = "猩红回廊",
            subtitle = "2-X · 血月地牢",
            floorBgHex = 0xFF140912,
            tileDarkHex = 0xFF1F0E1B,
            tileLightHex = 0xFF2B1325,
            wallHex = 0xFF421831,
            accentHex = 0xFFFF2E63,
            hazardLabel = "猩红符文"
        ),
        BiomeTheme(
            id = "void_foundry",
            name = "熔炉工坊",
            subtitle = "3-X · 失控锻炉",
            floorBgHex = 0xFF120F0A,
            tileDarkHex = 0xFF1D1811,
            tileLightHex = 0xFF292117,
            wallHex = 0xFF3E3120,
            accentHex = 0xFFFFB830,
            hazardLabel = "超频电弧"
        ),
        BiomeTheme(
            id = "astral_core",
            name = "星界王座",
            subtitle = "4-X · 尖塔之巅",
            floorBgHex = 0xFF0E081F,
            tileDarkHex = 0xFF170E33,
            tileLightHex = 0xFF221547,
            wallHex = 0xFF342069,
            accentHex = 0xFFB366FF,
            hazardLabel = "星界裂隙"
        )
    )

    fun biomeForFloor(floor: Int): BiomeTheme {
        val index = ((floor - 1) / 2) % biomes.size
        return biomes[index]
    }

    val randomEvents: List<SpireRandomEvent> = listOf(
        SpireRandomEvent(
            id = "evt_narrator_terminal",
            title = "冒烟的红色终端",
            tag = "奇遇",
            narrative = "「请沿着箭头走，别碰那台快炸了的终端。」\n耳机里传来极其嫌弃的催促声——但屏幕里好像卡着一堆极品代码。",
            options = listOf(
                EventOption("[砸开终端]", "暴击 +15%、攻速 +18%、魂晶 +35", Color(0xFF00F0FF), EventOutcomeType.GLITCH_OVERCLOCK),
                EventOption("[乖乖听话]", "生命、护盾、蓝量全回满", Color(0xFF2EE59D), EventOutcomeType.HEAL_FULL)
            )
        ),
        SpireRandomEvent(
            id = "evt_blood_altar",
            title = "血月石台",
            tag = "献祭",
            narrative = "石台上刻着一行斑驳的小字：「想要好家伙？拿点血来换，别小气。」",
            options = listOf(
                EventOption("[割破掌心] 失去 25% 生命", "随机掉落一把橙色传说双词缀武器", Color(0xFFFF2E63), EventOutcomeType.SACRIFICE_FOR_LEGENDARY),
                EventOption("[拜一拜就走]", "回血 +30、金币 +90、魂晶 +30", Color(0xFFFFB830), EventOutcomeType.GAIN_GOLD_AND_SHARDS)
            )
        ),
        SpireRandomEvent(
            id = "evt_mystic_anvil",
            title = "流浪铁匠",
            tag = "工坊",
            narrative = "一个戴着歪铁桶头盔的怪人正对着火星发呆：「把手里的家伙递过来，我给你敲两锤。」",
            options = listOf(
                EventOption("[给他敲两锤]", "主武器强化 +2，额外觉醒一条词缀", Color(0xFFB366FF), EventOutcomeType.REFORGE_WEAPON),
                EventOption("[只要补给]", "金币 +90、魂晶 +30", Color(0xFFFFB830), EventOutcomeType.GAIN_GOLD_AND_SHARDS)
            )
        ),
        SpireRandomEvent(
            id = "evt_cursed_vault",
            title = "上锁的暗金棺椁",
            tag = "高危",
            narrative = "缝隙里透出刺眼的橙光，但里面明显有东西在挠棺材板。",
            options = listOf(
                EventOption("[一脚踹开]", "掉落传说武器 + 50 魂晶，惊动 2 名精英怪", Color(0xFFFF2E63), EventOutcomeType.CURSED_TREASURE),
                EventOption("[接下悬赏]", "召唤悬赏精英，击败赚双倍积分与武器", Color(0xFF00F0FF), EventOutcomeType.SPAWN_ELITE_BOUNTY),
                EventOption("[稳妥离开]", "攻击 +12%、生命上限 +15", Color(0xFF2EE59D), EventOutcomeType.BUY_RELIC_BOOST)
            )
        )
    )

    val relics: List<RoguelikeRelic> = listOf(
        RoguelikeRelic("rel_atk", "染血战徽", "全武器伤害 +22%", RelicEffectType.ATK_UP, 0.22f, Color(0xFFFF2E63)),
        RoguelikeRelic("rel_crit", "红眼瞄准镜", "暴击率 +14%，刀刀见血", RelicEffectType.CRIT_UP, 0.14f, Color(0xFFFFB830)),
        RoguelikeRelic("rel_rate", "咖啡因注射器", "攻速 +20%，停不下来", RelicEffectType.FIRE_RATE_UP, 0.20f, Color(0xFF00F0FF)),
        RoguelikeRelic("rel_hp", "鲜血圣杯", "生命上限 +35，立回 40 HP", RelicEffectType.MAX_HP_UP, 35f, Color(0xFF2EE59D)),
        RoguelikeRelic("rel_shield", "折光盾核", "护盾 +30，回盾大幅加速", RelicEffectType.SHIELD_REGEN_UP, 30f, Color(0xFF38BDF8)),
        RoguelikeRelic("rel_cdr", "裂纹怀表", "主动技能冷却 -22%", RelicEffectType.SKILL_CDR_UP, 0.22f, Color(0xFFB366FF)),
        RoguelikeRelic("rel_bullet", "分裂棱镜", "所有攻击额外 +1 发弹体", RelicEffectType.EXTRA_BULLET, 1f, Color(0xFFFF7A45)),
        RoguelikeRelic("rel_vamp", "夜姬虎牙", "每斩 4 敌回 5 血与 15 蓝", RelicEffectType.VAMP_KILL, 5f, Color(0xFFFF4D6D))
    )

    val achievements: List<AchievementSpec> = listOf(
        AchievementSpec("ach_first_run", "初入地牢", "完成首场尖塔冒险", 80L) { _, _, _, runs, _, _, _, _ -> runs >= 1 },
        AchievementSpec("ach_floor_3", "血月破门", "杀入第 3 层猩红回廊", 120L) { floor, _, _, _, _, _, _, _ -> floor >= 3 },
        AchievementSpec("ach_floor_8", "尖塔登顶", "通关第 8 层星界王座", 250L) { floor, _, _, _, _, _, _, _ -> floor >= 8 },
        AchievementSpec("ach_endless_15", "深渊常客", "无尽模式抵达第 15 层", 400L) { floor, _, _, _, _, _, _, _ -> floor >= 15 },
        AchievementSpec("ach_kills_50", "热身完毕", "累计击败 50 只怪物", 100L) { _, _, kills, _, _, _, _, _ -> kills >= 50 },
        AchievementSpec("ach_kills_300", "无双割草", "累计击败 300 只怪物", 260L) { _, _, kills, _, _, _, _, _ -> kills >= 300 },
        AchievementSpec("ach_synth_1", "首次熔铸", "合成 1 把高阶武器", 120L) { _, _, _, _, synth, _, _, _ -> synth >= 1 },
        AchievementSpec("ach_synth_5", "神兵大师", "累计合成 5 把武器", 280L) { _, _, _, _, synth, _, _, _ -> synth >= 5 },
        AchievementSpec("ach_score_20k", "积分狂人", "单局得分突破 20,000", 180L) { _, score, _, _, _, _, _, _ -> score >= 20000 },
        AchievementSpec("ach_skins_3", "换装达人", "收藏 3 套角色时装", 200L) { _, _, _, _, _, skins, _, _ -> skins >= 3 },
        AchievementSpec("ach_talent_5", "天赋觉醒", "任意天赋升至 Lv.5", 180L) { _, _, _, _, _, _, _, maxT -> maxT >= 5 },
        AchievementSpec("ach_coop_ally", "并肩刷图", "体验一次联机合作", 160L) { _, _, _, _, _, _, coop, _ -> coop }
    )
}
