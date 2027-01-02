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
    MIRROR_RELIC,
    UNLOCK_TEMP_BAG_SLOT_1,
    UNLOCK_TEMP_BAG_SLOT_2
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
    // Original 20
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
    PERIODIC_HOMING_MISSILE,
    // v1.5.0 +16 new effects
    DAMAGE_REDUCTION_UP,
    BOSS_DMG_UP,
    SKILL_DMG_UP,
    MULTISHOT_CHANCE,
    PIERCE_ALL_CHANCE,
    CRIT_SHIELD_REGEN,
    CRIT_MANA_REGEN,
    KILL_SPEED_BURST,
    LOW_HP_BERSERK,
    SHIELD_OVERCHARGE_DMG,
    ELEMENTAL_DMG_UP,
    VENOM_PROC,
    DASH_BOMB,
    REVIVE_WARD,
    ENERGY_COST_REDUCTION,
    ELITE_SHARD_BONUS
}

data class RoguelikeRelic(
    val id: String,
    val name: String,
    val desc: String,
    val category: String,
    val effect: RelicEffectType,
    val value: Float,
    val accentColor: Color,
    val isOverlordBuff: Boolean = false,
    val secondaryEffect: RelicEffectType? = null,
    val secondaryValue: Float = 0f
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
        BiomeTheme("neon_ruins", "霓虹废墟", 0xFF0B0A18, 0xFF121126, 0xFF1A1836, 0xFF232048, 0xFF00F0FF),
        BiomeTheme("crimson_spire", "猩红回廊", 0xFF140912, 0xFF1F0E1B, 0xFF2B1325, 0xFF421831, 0xFFFF2E63),
        BiomeTheme("void_foundry", "熔炉工坊", 0xFF120F0A, 0xFF1D1811, 0xFF292117, 0xFF3E3120, 0xFFFFB830),
        BiomeTheme("frost_sanctum", "霜冻密室", 0xFF07131C, 0xFF0D202F, 0xFF142E42, 0xFF1D435E, 0xFF67E8F9),
        BiomeTheme("venom_crypt", "翠毒地穴", 0xFF08140E, 0xFF0F241A, 0xFF173325, 0xFF224B36, 0xFF2EE59D),
        BiomeTheme("astral_core", "星界王座", 0xFF0E081F, 0xFF170E33, 0xFF221547, 0xFF342069, 0xFFB366FF)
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
            narrative = "一个戴着歪铁桶头盔的怪人正对着火星发呆：「递点材料费，我给你精细敲打一锤。」",
            options = listOf(
                EventOption("[请他锻打]", "消耗 120 金币(不足扣 18% 血量)，主武器强化 +1", Color(0xFFB366FF), EventOutcomeType.REFORGE_WEAPON),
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
            narrative = "半截埋在星尘里的古炉仍残留着炽蓝余烬，恰好能温和淬炼你随身的专属武装。",
            options = listOf(
                EventOption("[淬炼专属武装]", "花费 240 金币(不足扣 25% 血量)，专属武器强化 +1 并增加 30% 熟练度", Color(0xFF00F0FF), EventOutcomeType.TEMPER_SIGNATURE),
                EventOption("[收集星尘]", "攻击力 +8%、血量上限 +12", Color(0xFFFFB830), EventOutcomeType.BUY_RELIC_BOOST)
            )
        ),
        SpireRandomEvent(
            id = "evt_wandering_scholar",
            title = "漂流秘典学者",
            tag = "秘典",
            narrative = "抱着厚厚古书的少女推了推圆框眼镜：「要借阅我的残本吗？或许能悟出新的招式。」",
            options = listOf(
                EventOption("[研习秘典残卷]", "35%概率掉落适配技能书；否则蓝量上限 +30 且蓝量回复速度 +12%", Color(0xFFC084FC), EventOutcomeType.SCHOLAR_STUDY),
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
                EventOption("[签署契约]", "本局永久攻击力 +16%、暴击率 +8%；后续怪物进入狂暴强化", Color(0xFFFF2E63), EventOutcomeType.SHADOW_CONTRACT),
                EventOption("[拒绝诱惑]", "攻击力 +8%、血量上限 +12", Color(0xFF2EE59D), EventOutcomeType.BUY_RELIC_BOOST)
            )
        ),
        SpireRandomEvent(
            id = "evt_relic_mirror",
            title = "幻影双生之镜",
            tag = "镜像",
            narrative = "水银般的镜面映出你携带的战利品，微光晃动间仿佛能复制出第二份力量。",
            options = listOf(
                EventOption("[映照增益]", "随机复制 1 个已有普通增益（若无增益则赐予 1 个随机增益）", Color(0xFFE879F9), EventOutcomeType.MIRROR_RELIC),
                EventOption("[击碎镜面]", "暴击率 +7%、攻击速度 +8%、魂晶 +12", Color(0xFF00F0FF), EventOutcomeType.GLITCH_OVERCLOCK)
            )
        ),
        SpireRandomEvent(
            id = "evt_pocket_dimension",
            title = "次元折叠行囊",
            tag = "扩容",
            narrative = "半空漂浮着一只缝满星辰补丁的虚空囊袋，低语声响起：「本局借你多背几把神兵，出塔可要归还。」",
            options = listOf(
                EventOption("[租赁临时格 +1]", "仅本局临时解锁 1 个背包格（最多+2，不带回局外）", Color(0xFF38BDF8), EventOutcomeType.UNLOCK_TEMP_BAG_SLOT_1),
                EventOption("[极限扩容 +2]", "消耗 25% 当前血量，本局直接解锁最多 2 个临时背包格", Color(0xFFC084FC), EventOutcomeType.UNLOCK_TEMP_BAG_SLOT_2),
                EventOption("[只要补给]", "金币 +80、魂晶 +10、回复血量 +25", Color(0xFFFFB830), EventOutcomeType.GAIN_GOLD_AND_SHARDS)
            )
        )
    )

    fun describeEventWeaponOdds(floor: Int, isCursedVault: Boolean): String = if (!isCursedVault) {
        when {
            floor <= 2 -> "当前F${floor} 概率：普通65% / 精良32% / 史诗3% / 传说0%"
            floor <= 4 -> "当前F${floor} 概率：普通27% / 精良56% / 史诗16% / 传说1%"
            floor <= 6 -> "当前F${floor} 概率：普通6% / 精良42% / 史诗45% / 传说7%"
            else -> "当前F${floor} 概率：精良22% / 史诗58% / 传说20%"
        }
    } else {
        when {
            floor <= 2 -> "当前F${floor} 概率：普通61% / 精良35% / 史诗4% / 传说0%"
            floor <= 5 -> "当前F${floor} 概率：普通18% / 精良55% / 史诗24% / 传说3%"
            else -> "当前F${floor} 概率：精良28% / 史诗54% / 传说18%"
        }
    }

    /** 36 balanced ordinary Roguelike buffs across 4 archetypes (9 per category). */
    val relics: List<RoguelikeRelic> = listOf(
        // 攻击类 (9)
        RoguelikeRelic("rel_atk", "磨刃油石", "全武器基础伤害 +9%", "攻击", RelicEffectType.ATK_UP, 0.09f, Color(0xFFFF2E63)),
        RoguelikeRelic("rel_crit", "精准准星", "暴击率 +6%", "攻击", RelicEffectType.CRIT_UP, 0.06f, Color(0xFFFFB830)),
        RoguelikeRelic("rel_crit_dmg", "致命弱点", "暴击伤害 +20%", "攻击", RelicEffectType.CRIT_DMG_UP, 0.20f, Color(0xFFFF7A45)),
        RoguelikeRelic("rel_rate", "轻量化扳机", "攻击速度 +9%", "攻击", RelicEffectType.FIRE_RATE_UP, 0.09f, Color(0xFF00F0FF)),
        RoguelikeRelic("rel_first_strike", "破甲尖刺", "对满血目标首击伤害 +24%", "攻击", RelicEffectType.FIRST_STRIKE_DMG, 0.24f, Color(0xFFF43F5E)),
        RoguelikeRelic("rel_execute", "处决本能", "对低血量(<35%)敌人伤害 +22%", "攻击", RelicEffectType.EXECUTE_DMG, 0.22f, Color(0xFFFB7185)),
        RoguelikeRelic("rel_boss_slayer", "猎王徽章", "对精英与首领伤害 +16%", "攻击", RelicEffectType.BOSS_DMG_UP, 0.16f, Color(0xFFFACC15)),
        RoguelikeRelic("rel_skill_dmg", "奥能增幅器", "主动技能与奥义伤害 +18%", "攻击", RelicEffectType.SKILL_DMG_UP, 0.18f, Color(0xFFA855F7)),
        RoguelikeRelic("rel_shield_overcharge", "超载棱镜", "护盾满值时全伤害 +14%", "攻击", RelicEffectType.SHIELD_OVERCHARGE_DMG, 0.14f, Color(0xFF60A5FA)),

        // 生存类 (9)
        RoguelikeRelic("rel_hp", "生命嫩芽", "血量上限 +18，回复 20 血量", "生存", RelicEffectType.MAX_HP_UP, 18f, Color(0xFF2EE59D)),
        RoguelikeRelic("rel_shield", "稳固力场", "护盾上限 +14，回盾速度略增", "生存", RelicEffectType.SHIELD_REGEN_UP, 14f, Color(0xFF38BDF8)),
        RoguelikeRelic("rel_vamp", "嗜血獠牙", "每击杀 6 名敌人回复 4 血量", "生存", RelicEffectType.VAMP_KILL, 4f, Color(0xFFFF4D6D)),
        RoguelikeRelic("rel_shockwave", "反震护甲", "破盾时震退敌人并清弹，受伤无敌 +0.2s", "生存", RelicEffectType.SHIELD_SHOCKWAVE, 0.20f, Color(0xFF60A5FA)),
        RoguelikeRelic("rel_dr", "玄铁护心", "受到的全部伤害 -8%（上限 65%）", "生存", RelicEffectType.DAMAGE_REDUCTION_UP, 0.08f, Color(0xFF94A3B8)),
        RoguelikeRelic("rel_crit_shield", "圣光回响", "暴击回复 2 点护盾", "生存", RelicEffectType.CRIT_SHIELD_REGEN, 2f, Color(0xFF7DD3FC)),
        RoguelikeRelic("rel_low_hp", "背水一战", "血量低于 45% 时伤害 +20%", "生存", RelicEffectType.LOW_HP_BERSERK, 0.20f, Color(0xFFEF4444)),
        RoguelikeRelic("rel_revive_ward", "替死星符", "每层抵挡 1 次致命伤害并回复 35% 血量", "生存", RelicEffectType.REVIVE_WARD, 1f, Color(0xFFFDE047)),
        RoguelikeRelic("rel_dash_bomb", "残影爆破", "闪避起手在原地引爆微型冲击震波", "生存", RelicEffectType.DASH_BOMB, 1f, Color(0xFF2DD4BF)),

        // 机动与功能类 (9)
        RoguelikeRelic("rel_speed", "疾风护腿", "移动速度 +10%", "机动", RelicEffectType.MOVE_SPEED_UP, 0.10f, Color(0xFF34D399)),
        RoguelikeRelic("rel_cdr", "精密发条", "主动技能冷却 -10%", "机动", RelicEffectType.SKILL_CDR_UP, 0.10f, Color(0xFFB366FF)),
        RoguelikeRelic("rel_energy", "蓄能电池", "蓝量上限 +25，蓝量回复速度 +12%", "机动", RelicEffectType.ENERGY_POOL_UP, 25f, Color(0xFFFBBF24)),
        RoguelikeRelic("rel_dash", "幻影推进器", "闪避冷却 -16%", "机动", RelicEffectType.DASH_CDR_UP, 0.16f, Color(0xFF2DD4BF)),
        RoguelikeRelic("rel_velocity", "磁轨加速管", "弹道速度与射程 +18%", "机动", RelicEffectType.BULLET_VELOCITY_UP, 0.18f, Color(0xFF22D3EE)),
        RoguelikeRelic("rel_magnet", "战利品磁铁", "金币收益 +25%，自动拾取范围扩大", "机动", RelicEffectType.GOLD_MAGNET, 0.25f, Color(0xFFFFD166)),
        RoguelikeRelic("rel_crit_mana", "秘能导流", "暴击回复 2 点蓝量", "机动", RelicEffectType.CRIT_MANA_REGEN, 2f, Color(0xFF818CF8)),
        RoguelikeRelic("rel_kill_haste", "猎杀疾步", "击杀敌人后 2.5s 移速 +15%", "机动", RelicEffectType.KILL_SPEED_BURST, 0.15f, Color(0xFF4ADE80)),
        RoguelikeRelic("rel_energy_cost", "节流核心", "武器与技能蓝量消耗 -12%", "机动", RelicEffectType.ENERGY_COST_REDUCTION, 0.12f, Color(0xFF5EEAD4)),

        // 元素与触发类 (9)
        RoguelikeRelic("rel_frost", "寒霜附魔", "普攻 22% 概率减速敌人", "元素", RelicEffectType.FROST_PROC, 0.22f, Color(0xFF67E8F9)),
        RoguelikeRelic("rel_burn", "余烬火种", "普攻 22% 概率附加灼烧", "元素", RelicEffectType.BURN_PROC, 0.22f, Color(0xFFFF8C42)),
        RoguelikeRelic("rel_lightning", "静电线圈", "暴击时 35% 概率触发雷电链", "元素", RelicEffectType.LIGHTNING_CRIT_PROC, 0.35f, Color(0xFFC084FC)),
        RoguelikeRelic("rel_homing", "微型追踪匣", "每 3 次攻击额外发射 1 发追踪微弹", "元素", RelicEffectType.PERIODIC_HOMING_MISSILE, 1f, Color(0xFFE879F9)),
        RoguelikeRelic("rel_elem_dmg", "元素棱镜", "冰火雷毒与元素反应伤害 +20%", "元素", RelicEffectType.ELEMENTAL_DMG_UP, 0.20f, Color(0xFF38BDF8)),
        RoguelikeRelic("rel_venom", "淬毒囊袋", "普攻 24% 概率附加持续剧毒", "元素", RelicEffectType.VENOM_PROC, 0.24f, Color(0xFF4ADE80)),
        RoguelikeRelic("rel_multishot", "裂变弹夹", "普攻 20% 概率额外射出 1 发弹体", "元素", RelicEffectType.MULTISHOT_CHANCE, 0.20f, Color(0xFFFB923C)),
        RoguelikeRelic("rel_pierce", "幽魂矢锋", "普攻 25% 概率获得穿透效果", "元素", RelicEffectType.PIERCE_ALL_CHANCE, 0.25f, Color(0xFFA78BFA)),
        RoguelikeRelic("rel_elite_shard", "赏金契石", "精英与首领魂晶掉落 +25%", "元素", RelicEffectType.ELITE_SHARD_BONUS, 0.25f, Color(0xFFFDE047))
    )

    /** 12 exclusive powerful Overlord Boss Blessings (replacing ordinary buffs on Sovereign Overlord clear). */
    val overlordRelics: List<RoguelikeRelic> = listOf(
        RoguelikeRelic(
            "ovl_crimson_dominion", "王座·猩红统治", "全武器伤害 +28%，暴击伤害 +35%",
            "王座赐福", RelicEffectType.ATK_UP, 0.28f, Color(0xFFFF2E63),
            isOverlordBuff = true, secondaryEffect = RelicEffectType.CRIT_DMG_UP, secondaryValue = 0.35f
        ),
        RoguelikeRelic(
            "ovl_astral_crown", "王座·星穹冠冕", "主动与奥义伤害 +38%，技能冷却 -16%",
            "王座赐福", RelicEffectType.SKILL_DMG_UP, 0.38f, Color(0xFFFFD166),
            isOverlordBuff = true, secondaryEffect = RelicEffectType.SKILL_CDR_UP, secondaryValue = 0.16f
        ),
        RoguelikeRelic(
            "ovl_eternal_aegis", "王座·永恒神盾", "护盾上限 +55，伤害减免 +12%",
            "王座赐福", RelicEffectType.SHIELD_REGEN_UP, 55f, Color(0xFF38BDF8),
            isOverlordBuff = true, secondaryEffect = RelicEffectType.DAMAGE_REDUCTION_UP, secondaryValue = 0.12f
        ),
        RoguelikeRelic(
            "ovl_storm_sovereign", "王座·雷暴君王", "攻击速度 +24%，暴击触发雷链概率 +45%",
            "王座赐福", RelicEffectType.FIRE_RATE_UP, 0.24f, Color(0xFFC084FC),
            isOverlordBuff = true, secondaryEffect = RelicEffectType.LIGHTNING_CRIT_PROC, secondaryValue = 0.45f
        ),
        RoguelikeRelic(
            "ovl_phoenix_heart", "王座·涅槃圣心", "替死星符 +1 层，血量上限 +65 并满血回复",
            "王座赐福", RelicEffectType.REVIVE_WARD, 1f, Color(0xFFFDE047),
            isOverlordBuff = true, secondaryEffect = RelicEffectType.MAX_HP_UP, secondaryValue = 65f
        ),
        RoguelikeRelic(
            "ovl_void_hunter", "王座·虚空猎神", "对精英与首领伤害 +35%，暴击率 +14%",
            "王座赐福", RelicEffectType.BOSS_DMG_UP, 0.35f, Color(0xFFE879F9),
            isOverlordBuff = true, secondaryEffect = RelicEffectType.CRIT_UP, secondaryValue = 0.14f
        ),
        RoguelikeRelic(
            "ovl_prism_split", "王座·棱镜裂变", "额外裂变弹概率 +45%，穿透概率 +40%",
            "王座赐福", RelicEffectType.MULTISHOT_CHANCE, 0.45f, Color(0xFF00F0FF),
            isOverlordBuff = true, secondaryEffect = RelicEffectType.PIERCE_ALL_CHANCE, secondaryValue = 0.40f
        ),
        RoguelikeRelic(
            "ovl_mana_dynasty", "王座·源泉圣典", "蓝量上限 +70 且回蓝 +25%，消耗 -22%",
            "王座赐福", RelicEffectType.ENERGY_POOL_UP, 70f, Color(0xFF60A5FA),
            isOverlordBuff = true, secondaryEffect = RelicEffectType.ENERGY_COST_REDUCTION, secondaryValue = 0.22f
        ),
        RoguelikeRelic(
            "ovl_element_cataclysm", "王座·元素终灾", "元素与反应伤害 +42%，普攻附带冰缓 +35%",
            "王座赐福", RelicEffectType.ELEMENTAL_DMG_UP, 0.42f, Color(0xFF67E8F9),
            isOverlordBuff = true, secondaryEffect = RelicEffectType.FROST_PROC, secondaryValue = 0.35f
        ),
        RoguelikeRelic(
            "ovl_blood_chalice", "王座·猩红圣杯", "每击杀回复 8 血量，暴击回复 4 护盾",
            "王座赐福", RelicEffectType.VAMP_KILL, 8f, Color(0xFFFF4D6D),
            isOverlordBuff = true, secondaryEffect = RelicEffectType.CRIT_SHIELD_REGEN, secondaryValue = 4f
        ),
        RoguelikeRelic(
            "ovl_time_breaker", "王座·破晓时轮", "移动速度 +20%，闪避冷却 -28%",
            "王座赐福", RelicEffectType.MOVE_SPEED_UP, 0.20f, Color(0xFF2EE59D),
            isOverlordBuff = true, secondaryEffect = RelicEffectType.DASH_CDR_UP, secondaryValue = 0.28f
        ),
        RoguelikeRelic(
            "ovl_golden_decree", "王座·黄金律法", "精英魂晶掉落 +55%，金币收益 +50%",
            "王座赐福", RelicEffectType.ELITE_SHARD_BONUS, 0.55f, Color(0xFFFFB830),
            isOverlordBuff = true, secondaryEffect = RelicEffectType.GOLD_MAGNET, secondaryValue = 0.50f
        )
    )

    fun relicById(id: String): RoguelikeRelic? =
        relics.firstOrNull { it.id == id } ?: overlordRelics.firstOrNull { it.id == id }

    val achievements: List<AchievementSpec> = listOf(
        AchievementSpec("ach_first_run", "初入地牢", "完成首场尖塔冒险", "冒险", 150L, "见习猎刃") { _, _, _, runs, _, _, _, _, _, _, _, _ -> runs >= 1 },
        AchievementSpec("ach_runs_10", "身经百战", "累计完成 10 场尖塔出征", "冒险", 450L, "尖塔老兵") { _, _, _, runs, _, _, _, _, _, _, _, _ -> runs >= 10 },
        AchievementSpec("ach_floor_3", "血月破门", "单局杀入第 3 层", "冒险", 240L, "破门先锋") { floor, _, _, _, _, _, _, _, _, _, _, _ -> floor >= 3 },
        AchievementSpec("ach_floor_5", "深层突破", "单局杀入第 5 层", "冒险", 480L, "深层勇者") { floor, _, _, _, _, _, _, _, _, _, _, _ -> floor >= 5 },
        AchievementSpec("ach_floor_8", "尖塔登顶", "通关第 8 层星界王座", "冒险", 1_200L, "星界征服者") { floor, _, _, _, _, _, _, _, _, _, _, _ -> floor >= 8 },
        AchievementSpec("ach_endless_15", "深渊常客", "无尽模式抵达第 15 层", "冒险", 2_800L, "深渊行者") { floor, _, _, _, _, _, _, _, _, _, _, _ -> floor >= 15 },
        AchievementSpec("ach_endless_25", "无尽传奇", "无尽模式抵达第 25 层", "冒险", 6_800L, "永恒主宰") { floor, _, _, _, _, _, _, _, _, _, _, _ -> floor >= 25 },

        AchievementSpec("ach_kills_50", "热身完毕", "累计击败 50 只怪物", "战斗", 180L, "初露锋芒") { _, _, kills, _, _, _, _, _, _, _, _, _ -> kills >= 50 },
        AchievementSpec("ach_kills_300", "无双割草", "累计击败 300 只怪物", "战斗", 520L, "弹幕清道夫") { _, _, kills, _, _, _, _, _, _, _, _, _ -> kills >= 300 },
        AchievementSpec("ach_kills_1000", "千人斩", "累计击败 1,000 只怪物", "战斗", 1_600L, "血月修罗") { _, _, kills, _, _, _, _, _, _, _, _, _ -> kills >= 1000 },
        AchievementSpec("ach_kills_3000", "魔物天敌", "累计击败 3,000 只怪物", "战斗", 4_200L, "灭世剑圣") { _, _, kills, _, _, _, _, _, _, _, _, _ -> kills >= 3000 },
        AchievementSpec("ach_score_20k", "积分狂人", "单局得分突破 20,000", "战斗", 420L, "战局新星") { _, score, _, _, _, _, _, _, _, _, _, _ -> score >= 20_000 },
        AchievementSpec("ach_score_80k", "殿堂高分", "单局得分突破 80,000", "战斗", 1_500L, "高分收割机") { _, score, _, _, _, _, _, _, _, _, _, _ -> score >= 80_000 },
        AchievementSpec("ach_score_250k", "尖塔神话", "单局得分突破 250,000", "战斗", 5_000L, "霓虹传说") { _, score, _, _, _, _, _, _, _, _, _, _ -> score >= 250_000 },

        AchievementSpec("ach_synth_1", "首次熔铸", "局内成功锻造 1 把高阶武器", "养成", 220L, "星炉学徒") { _, _, _, _, synth, _, _, _, _, _, _, _ -> synth >= 1 },
        AchievementSpec("ach_synth_5", "神兵大师", "累计成功锻造 5 把武器", "养成", 760L, "铁砧大师") { _, _, _, _, synth, _, _, _, _, _, _, _ -> synth >= 5 },
        AchievementSpec("ach_synth_15", "传说铁匠", "累计成功锻造 15 把武器", "养成", 2_400L, "神话铸造师") { _, _, _, _, synth, _, _, _, _, _, _, _ -> synth >= 15 },
        AchievementSpec("ach_talent_5", "天赋觉醒", "任意局外天赋升至 Lv.5", "养成", 420L, "潜能唤醒") { _, _, _, _, _, _, _, maxT, _, _, _, _ -> maxT >= 5 },
        AchievementSpec("ach_talent_10", "满级潜能", "任意局外天赋升至 Lv.10", "养成", 1_800L, "极限突破者") { _, _, _, _, _, _, _, maxT, _, _, _, _ -> maxT >= 10 },
        AchievementSpec("ach_bag_expand", "行囊扩容", "永久扩容至少 2 格武器背包", "养成", 460L, "次元行者") { _, _, _, _, _, _, _, _, _, _, _, bagLvl -> bagLvl >= 2 },

        AchievementSpec("ach_heroes_3", "小队集结", "解锁 3 名以上出战角色", "收藏", 900L, "剑姬指挥官") { _, _, _, _, _, _, _, _, heroes, _, _, _ -> heroes >= 3 },
        AchievementSpec("ach_skins_3", "换装达人", "收藏 3 套以上角色时装", "收藏", 640L, "时尚潮人") { _, _, _, _, _, skins, _, _, _, _, _, _ -> skins >= 3 },
        AchievementSpec("ach_pets_3", "萌宠成群", "解锁 3 位以上二次元宠物伙伴", "收藏", 960L, "星灵契约师") { _, _, _, _, _, _, _, _, _, pets, _, _ -> pets >= 3 },
        AchievementSpec("ach_coop_ally", "并肩刷图", "体验一次联机或局域网合作", "社交", 380L, "默契拍档") { _, _, _, _, _, _, coop, _, _, _, _, _ -> coop }
    )
}
