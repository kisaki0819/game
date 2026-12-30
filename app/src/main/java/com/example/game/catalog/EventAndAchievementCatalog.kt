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
            name = "霓虹数据废墟",
            subtitle = "SECTOR 01 · 失控协议区",
            floorBgHex = 0xFF0B0A18,
            tileDarkHex = 0xFF121126,
            tileLightHex = 0xFF1A1836,
            wallHex = 0xFF232048,
            accentHex = 0xFF00F0FF,
            hazardLabel = "故障光流"
        ),
        BiomeTheme(
            id = "crimson_spire",
            name = "猩红尖塔回廊",
            subtitle = "SECTOR 02 · 血月祭坛层",
            floorBgHex = 0xFF140912,
            tileDarkHex = 0xFF1F0E1B,
            tileLightHex = 0xFF2B1325,
            wallHex = 0xFF421831,
            accentHex = 0xFFFF2E63,
            hazardLabel = "猩红符文"
        ),
        BiomeTheme(
            id = "void_foundry",
            name = "虚空齿轮工坊",
            subtitle = "SECTOR 03 · 暗金锻造炉",
            floorBgHex = 0xFF120F0A,
            tileDarkHex = 0xFF1D1811,
            tileLightHex = 0xFF292117,
            wallHex = 0xFF3E3120,
            accentHex = 0xFFFFB830,
            hazardLabel = "超频电弧"
        ),
        BiomeTheme(
            id = "astral_core",
            name = "终焉星界核心",
            subtitle = "SECTOR 04 · 尖塔苍穹顶",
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
            title = "故障终端 · 旁白协议",
            tag = "致敬《艾希》",
            narrative = "「请沿着箭头前进，不要触碰那台正在冒电火花的红色终端……」\n冰冷的旁白在你耳边响起，但终端屏幕正闪烁着溢出的数据流。",
            options = listOf(
                EventOption("违抗旁白 · 强行超频", "暴击率 +15%、攻速 +18%，并获得 35 魂晶", Color(0xFF00F0FF), EventOutcomeType.GLITCH_OVERCLOCK),
                EventOption("听从指引 · 安全校准", "回复 100% 生命与护盾，补满能量", Color(0xFF2EE59D), EventOutcomeType.HEAL_FULL)
            )
        ),
        SpireRandomEvent(
            id = "evt_blood_altar",
            title = "血月尖塔祭坛",
            tag = "致敬《杀戮尖塔》",
            narrative = "古老的黑曜石祭坛上流淌着绯红光辉。铭文写着：『以血肉献祭，换取尖塔深处的禁忌兵装。』",
            options = listOf(
                EventOption("献祭 25% 当前生命", "立即锻造并获得一把随机传说级双词缀武器", Color(0xFFFF2E63), EventOutcomeType.SACRIFICE_FOR_LEGENDARY),
                EventOption("汲取余烬祈祷", "回复全部生命与护盾，并获得 60 金币", Color(0xFFFFB830), EventOutcomeType.GAIN_GOLD_AND_SHARDS)
            )
        ),
        SpireRandomEvent(
            id = "evt_mystic_anvil",
            title = "虚空铁匠的秘炉",
            tag = "锻造奇遇",
            narrative = "一位戴着像素铁面的神秘锻造师正敲打着星陨铁砧：『把你手里的武器交给我，让它的词缀觉醒吧。』",
            options = listOf(
                EventOption("淬炼当前主武器", "当前武器强化 +2 并额外觉醒一条稀有词缀", Color(0xFFB366FF), EventOutcomeType.REFORGE_WEAPON),
                EventOption("收下铁匠补给箱", "获得 90 金币与 30 局外魂晶", Color(0xFFFFB830), EventOutcomeType.GAIN_GOLD_AND_SHARDS)
            )
        ),
        SpireRandomEvent(
            id = "evt_cursed_vault",
            title = "被诅咒的星界密匣",
            tag = "高风险收益",
            narrative = "密匣锁孔中溢出的星尘闪烁诱人光芒，但周围暗影正在躁动。打开它或许会惊动尖塔守卫。",
            options = listOf(
                EventOption("强行撬开密匣", "立即获得传说武器 + 50 魂晶，但本层追加一波精英突袭", Color(0xFFFF2E63), EventOutcomeType.CURSED_TREASURE),
                EventOption("触发悬赏石碑", "召唤悬赏精英怪，击败掉落高额积分与武器", Color(0xFF00F0FF), EventOutcomeType.SPAWN_ELITE_BOUNTY),
                EventOption("稳妥休整离开", "强化本局全属性小幅提升", Color(0xFF2EE59D), EventOutcomeType.BUY_RELIC_BOOST)
            )
        )
    )

    val relics: List<RoguelikeRelic> = listOf(
        RoguelikeRelic("rel_atk", "猩红尖塔徽章", "本局所有武器伤害 +22%", RelicEffectType.ATK_UP, 0.22f, Color(0xFFFF2E63)),
        RoguelikeRelic("rel_crit", "幻影核心芯片", "暴击率 +14%，暴击倍率提升", RelicEffectType.CRIT_UP, 0.14f, Color(0xFFFFB830)),
        RoguelikeRelic("rel_rate", "超频突触回路", "攻击速度 +20%，换弹更流畅", RelicEffectType.FIRE_RATE_UP, 0.20f, Color(0xFF00F0FF)),
        RoguelikeRelic("rel_hp", "血月生命圣杯", "最大生命 +35 并立即回复 40 生命", RelicEffectType.MAX_HP_UP, 35f, Color(0xFF2EE59D)),
        RoguelikeRelic("rel_shield", "星界折光护盾", "护盾上限 +30，护盾回复加快", RelicEffectType.SHIELD_REGEN_UP, 30f, Color(0xFF38BDF8)),
        RoguelikeRelic("rel_cdr", "时空怀表碎片", "主动技能冷却时间 -22%", RelicEffectType.SKILL_CDR_UP, 0.22f, Color(0xFFB366FF)),
        RoguelikeRelic("rel_bullet", "分裂棱镜魔方", "所有远程/剑气攻击额外 +1 发弹体", RelicEffectType.EXTRA_BULLET, 1f, Color(0xFFFF7A45)),
        RoguelikeRelic("rel_vamp", "夜姬吸血牙饰", "每击杀 4 个敌人回复 5 生命与 15 能量", RelicEffectType.VAMP_KILL, 5f, Color(0xFFFF4D6D))
    )

    val achievements: List<AchievementSpec> = listOf(
        AchievementSpec("ach_first_run", "初入尖塔", "完成你的第 1 场尖塔远征", 80L) { _, _, _, runs, _, _, _, _ -> runs >= 1 },
        AchievementSpec("ach_floor_3", "霓虹破局者", "抵达第 3 层猩红回廊", 120L) { floor, _, _, _, _, _, _, _ -> floor >= 3 },
        AchievementSpec("ach_floor_8", "尖塔征服者", "突破第 8 层终焉星界核心", 250L) { floor, _, _, _, _, _, _, _ -> floor >= 8 },
        AchievementSpec("ach_endless_15", "无尽深渊行者", "在无尽模式达到第 15 层", 400L) { floor, _, _, _, _, _, _, _ -> floor >= 15 },
        AchievementSpec("ach_kills_50", "弹幕圆舞曲", "累计击败 50 名尖塔敌人", 100L) { _, _, kills, _, _, _, _, _ -> kills >= 50 },
        AchievementSpec("ach_kills_300", "千斩少女", "累计击败 300 名尖塔敌人", 260L) { _, _, kills, _, _, _, _, _ -> kills >= 300 },
        AchievementSpec("ach_synth_1", "星炉锻造师", "成功完成 1 次武器合成", 120L) { _, _, _, _, synth, _, _, _ -> synth >= 1 },
        AchievementSpec("ach_synth_5", "神话铸造宗师", "累计完成 5 次武器合成", 280L) { _, _, _, _, synth, _, _, _ -> synth >= 5 },
        AchievementSpec("ach_score_20k", "超频连击", "单局积分突破 20,000 分", 180L) { _, score, _, _, _, _, _, _ -> score >= 20000 },
        AchievementSpec("ach_skins_3", "衣橱收藏家", "解锁至少 3 款少女角色皮肤", 200L) { _, _, _, _, _, skins, _, _ -> skins >= 3 },
        AchievementSpec("ach_talent_5", "永久觉醒", "任意局外永久天赋升至 5 级", 180L) { _, _, _, _, _, _, _, maxT -> maxT >= 5 },
        AchievementSpec("ach_coop_ally", "并肩作战", "创建或加入一次联机合作房间", 160L) { _, _, _, _, _, _, coop, _ -> coop }
    )
}
