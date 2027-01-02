package com.example.game.catalog

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.ui.theme.RarityCommon
import com.example.ui.theme.RarityEpic
import com.example.ui.theme.RarityLegendary
import com.example.ui.theme.RarityMythic
import com.example.ui.theme.RarityRare

import kotlin.math.pow
import kotlin.math.roundToLong

enum class SkinQuality(val label: String, val color: Color) {
    COMMON("普通", RarityCommon),
    RARE("精良", RarityRare),
    EPIC("史诗", RarityEpic),
    LEGENDARY("传说", RarityLegendary),
    MYTHIC("神话", RarityMythic)
}

enum class SkinFxStyle(val label: String) {
    NONE("基础换装"),
    SAKURA_BLOSSOM("樱瓣旋舞 · 附加动作"),
    GLACIAL_CROWN("永冻圣环 · 附加动作"),
    CYBER_STARLIGHT("极光浮翼 · 附加动作"),
    SOLAR_SERAPH("炽阳羽环 · 附加动作"),
    AURORA_CRYSTAL("极光晶蝶 · 附加动作"),
    CELESTIAL_GALAXY("星神法阵 · 附加动作"),
    SACRED_ROSE("圣光蔷薇 · 附加动作"),
    BLOOD_MOON_ECLIPSE("血月蚀环 · 附加动作"),
    PET_SAKURA("樱瓣流光"),
    PET_CELESTIAL("星辰环绕"),
    PET_CYBER("极光星芒"),
    PET_SERAPH("炽金圣羽"),
    PET_ARCANE("星夜符文"),
    PET_ECLIPSE("绯月玫瑰"),
    PET_FROST("冰晶雪华"),
    PET_IMPERIAL("炽金龙炎"),
    THUNDER_PETAL("雷樱落电 · 附加动作"),
    THUNDER_SOVEREIGN("鸣神雷环 · 附加动作"),
    SACRED_CHORUS("星咏圣羽 · 附加动作"),
    DAWN_CATHEDRAL("晨曦圣殿 · 附加动作"),
    NEON_BLADE("霓虹残影 · 附加动作"),
    PHANTOM_CARDS("幻影蔷薇 · 附加动作"),
    DREAM_STAR("梦境星芒 · 附加动作"),
    PHANTOM_VEIL("幽夜绯纱 · 附加动作"),
    PET_OCEAN("深海潮汐"),
    PET_VALKYRIE("圣光羽翼"),
    PET_FOX_ICE("霜华狐火"),
    PET_FOX_SHRINE("绯樱神铃"),
    PET_FOX_STAR("星穹九尾"),
    PET_ANGEL_HOLY("圣咏光晕"),
    PET_ANGEL_STAR("星辉音符"),
    PET_ANGEL_SERAPH("炽金圣冕"),
    PET_CAT_CYBER("霓虹猫灵"),
    PET_DRAGON_VOID("虚空龙影")
}

data class SkinPalette(
    val hair: Int,
    val hairHighlight: Int,
    val eye: Int,
    val outfitMain: Int,
    val outfitTrim: Int,
    val glow: Int
)

data class HeroSkin(
    val id: String,
    val heroId: String,
    val name: String,
    val subtitle: String,
    val costShards: Long,
    val accentColor: Color,
    val palette: SkinPalette,
    @DrawableRes val spriteRes: Int,
    @DrawableRes val animSheetRes: Int,
    val isDefault: Boolean = false,
    val quality: SkinQuality = SkinQuality.COMMON,
    val fxStyle: SkinFxStyle = SkinFxStyle.NONE
) {
    val displayName: String
        get() = "[${quality.label}] $name"
}

data class PetSkin(
    val id: String,
    val petId: String,
    val name: String,
    val subtitle: String,
    val costShards: Long,
    val accentColor: Color,
    val primaryColorHex: Int,
    val glowColorHex: Int,
    @DrawableRes val spriteRes: Int,
    val isDefault: Boolean = false,
    val quality: SkinQuality = SkinQuality.COMMON,
    val fxStyle: SkinFxStyle = SkinFxStyle.NONE
) {
    val displayName: String
        get() = "[${quality.label}] $name"
}

data class HeroSpec(
    val id: String,
    val name: String,
    val title: String,
    val lore: String,
    val baseHp: Int,
    val baseShield: Int,
    val baseEnergy: Int,
    val moveSpeed: Float,
    val baseCritRate: Float,
    val skillName: String,
    val skillDesc: String,
    val skillCooldown: Float,
    val skill2Name: String,
    val skill2Desc: String,
    val skill2Cooldown: Float,
    val startingWeaponId: String,
    val unlockCostShards: Long,
    val accentColor: Color,
    @DrawableRes val portraitRes: Int
)

enum class PetAbilityType {
    ARCANE_BOLT,
    INTERCEPT_LASER,
    SHADOW_CLAW,
    CRIMSON_BREATH,
    FROST_FOXFIRE,
    HOLY_HEAL_HYMN
}

data class PetSpec(
    val id: String,
    val name: String,
    val title: String,
    val desc: String,
    val passiveBonus: String,
    val abilityType: PetAbilityType,
    val baseDamage: Int,
    val fireInterval: Float,
    val unlockCostShards: Long,
    val primaryColor: Int,
    val glowColor: Int,
    val accentColor: Color,
    @DrawableRes val spriteRes: Int
)

object HeroCatalog {
    val heroes: List<HeroSpec> = listOf(
        HeroSpec(
            id = "iceya",
            name = "艾希亚",
            title = "裂隙剑姬",
            lore = "「别听旁白的，直接拔刀。」",
            baseHp = 110,
            baseShield = 65,
            baseEnergy = 180,
            moveSpeed = 258f,
            baseCritRate = 0.18f,
            skillName = "幻影闪斩",
            skillDesc = "无敌瞬斩穿刺敌阵，迸发5道高暴击穿透霜蓝剑气并冰缓敌群。",
            skillCooldown = 7.5f,
            skill2Name = "剑域裁决",
            skill2Desc = "【奥义】18道霜蓝巨剑环绕爆射并降下两轮冰刃风暴，开启5秒疾风与攻速超频！",
            skill2Cooldown = 22.0f,
            startingWeaponId = "wpn_pulse_katana",
            unlockCostShards = 0L,
            accentColor = Color(0xFF00F0FF),
            portraitRes = R.drawable.sprite_hero_iceya
        ),
        HeroSpec(
            id = "lumina",
            name = "露米娜",
            title = "绯红枪手",
            lore = "「弹匣管够，火力就是正义。」",
            baseHp = 95,
            baseShield = 60,
            baseEnergy = 220,
            moveSpeed = 224f,
            baseCritRate = 0.15f,
            skillName = "火力倾泻",
            skillDesc = "5.5秒零耗蓝超频连射，同步齐射12枚高爆追踪导弹轰击敌阵。",
            skillCooldown = 9.0f,
            skill2Name = "轨道炮轰",
            skill2Desc = "【奥义】呼叫9发越障高爆空袭榴弹覆盖轰炸，同时倾泻8枚追踪微型飞弹焚灭战场！",
            skill2Cooldown = 24.0f,
            startingWeaponId = "wpn_crimson_pistols",
            unlockCostShards = 1_800L,
            accentColor = Color(0xFFFF4D6D),
            portraitRes = R.drawable.sprite_hero_lumina
        ),
        HeroSpec(
            id = "nova",
            name = "诺瓦",
            title = "星界魔女",
            lore = "「群星垂眸之时，万法皆成灰烬。」",
            baseHp = 90,
            baseShield = 85,
            baseEnergy = 260,
            moveSpeed = 208f,
            baseCritRate = 0.22f,
            skillName = "星陨雷狱",
            skillDesc = "展开秘术星阵对大范围敌群降下双段连锁紫雷，冰冻减速并重创目标。",
            skillCooldown = 8.5f,
            skill2Name = "黑洞奇点",
            skill2Desc = "【奥义】引爆超大范围星界引力奇点，强力聚怪并释放紫雷坍缩与12道星辉震波！",
            skill2Cooldown = 23.0f,
            startingWeaponId = "wpn_astral_staff",
            unlockCostShards = 4_200L,
            accentColor = Color(0xFFB366FF),
            portraitRes = R.drawable.sprite_hero_nova
        ),
        HeroSpec(
            id = "lilith",
            name = "莉莉丝",
            title = "血月死神",
            lore = "「刀尖舔血，护盾越碎我越强。」",
            baseHp = 145,
            baseShield = 95,
            baseEnergy = 160,
            moveSpeed = 242f,
            baseCritRate = 0.14f,
            skillName = "猩红庇护",
            skillDesc = "震碎周围320px内全部敌方弹幕、回复70%护盾并开启5秒强效吸血。",
            skillCooldown = 9.5f,
            skill2Name = "血月降临",
            skill2Desc = "【奥义】双层360°血镰灭世横扫并射出16道穿透血月刃，清弹回血并暴充能量！",
            skill2Cooldown = 24.0f,
            startingWeaponId = "wpn_shadow_scythe",
            unlockCostShards = 8_800L,
            accentColor = Color(0xFFFF2E63),
            portraitRes = R.drawable.sprite_hero_lilith
        ),
        HeroSpec(
            id = "kuroha",
            name = "黑羽",
            title = "雷樱忍姬",
            lore = "「雷光一瞬，樱落无痕。」",
            baseHp = 102,
            baseShield = 60,
            baseEnergy = 200,
            moveSpeed = 264f,
            baseCritRate = 0.21f,
            skillName = "影袭雷闪",
            skillDesc = "无敌瞬步闪击并呈扇面齐射7枚穿透雷苦无叠雷印，引动紫雷重创近敌。",
            skillCooldown = 8.0f,
            skill2Name = "鸣神雷樱舞",
            skill2Desc = "【奥义】清弹并环射20枚弹墙雷樱苦无，引动落雷重创全场敌群并提升攻击速度。",
            skill2Cooldown = 23.0f,
            startingWeaponId = "wpn_thunder_kunai",
            unlockCostShards = 5_600L,
            accentColor = Color(0xFFC084FC),
            portraitRes = R.drawable.sprite_hero_kuroha
        ),
        HeroSpec(
            id = "seraphina",
            name = "赛拉菲娜",
            title = "圣辉奏者",
            lore = "「以圣歌为矛，裁决永夜。」",
            baseHp = 108,
            baseShield = 95,
            baseEnergy = 250,
            moveSpeed = 216f,
            baseCritRate = 0.17f,
            skillName = "圣咏庇护曲",
            skillDesc = "清除300px弹幕，回复55%护盾与20%血量并放射8枚圣光音符，开启减伤护佑。",
            skillCooldown = 10.0f,
            skill2Name = "天堂审判乐章",
            skill2Desc = "【奥义】清屏并回复全部护盾与40%血量，对全屏敌施易伤并轰出12道审判光矛。",
            skill2Cooldown = 25.0f,
            startingWeaponId = "wpn_seraph_harp_lance",
            unlockCostShards = 9_600L,
            accentColor = Color(0xFFFFD166),
            portraitRes = R.drawable.sprite_hero_seraphina
        )
    )

    // 30 total hero skins (<= 30 Firestore unlockedSkinIds limit)
    val skins: List<HeroSkin> = listOf(
        // Iceya
        HeroSkin(
            id = "iceya_default", heroId = "iceya", name = "霜华星誓", subtitle = "新版华丽初始装扮",
            costShards = 0L, accentColor = Color(0xFF00F0FF),
            palette = SkinPalette(0xFFE6F0FF.toInt(), 0xFFFFFFFF.toInt(), 0xFF00F0FF.toInt(), 0xFF1F243D.toInt(), 0xFF00C2D1.toInt(), 0xFF00F0FF.toInt()),
            spriteRes = R.drawable.sprite_hero_iceya,
            animSheetRes = R.drawable.anim_iceya_default,
            isDefault = true,
            quality = SkinQuality.COMMON
        ),
        HeroSkin(
            id = "iceya_crimson", heroId = "iceya", name = "鬼面猎手", subtitle = "基础换装 · 无额外特效",
            costShards = 1_200L, accentColor = Color(0xFFFF2E63),
            palette = SkinPalette(0xFFFFDCE5.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF2E63.toInt(), 0xFF2B111E.toInt(), 0xFFFF2E63.toInt(), 0xFFFF5C8A.toInt()),
            spriteRes = R.drawable.sprite_skin_iceya_crimson,
            animSheetRes = R.drawable.anim_iceya_crimson,
            quality = SkinQuality.COMMON
        ),
        HeroSkin(
            id = "iceya_sakura", heroId = "iceya", name = "狐面樱巫", subtitle = "基础换装 · 无额外特效",
            costShards = 2_000L, accentColor = Color(0xFFFF85D0),
            palette = SkinPalette(0xFFFFB7E5.toInt(), 0xFFFFE3F5.toInt(), 0xFFFF5EC4.toInt(), 0xFF281A3B.toInt(), 0xFFFF85D0.toInt(), 0xFFFFA6E2.toInt()),
            spriteRes = R.drawable.sprite_skin_iceya_sakura,
            animSheetRes = R.drawable.anim_iceya_sakura,
            quality = SkinQuality.RARE
        ),
        HeroSkin(
            id = "iceya_celestial_sakura", heroId = "iceya", name = "绯樱剑舞姬", subtitle = "全新立绘 · 樱瓣旋舞与漂浮光环",
            costShards = 12_800L, accentColor = Color(0xFFFF88B8),
            palette = SkinPalette(0xFFFFE4F0.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF70A6.toInt(), 0xFF4A1525.toInt(), 0xFFFFC857.toInt(), 0xFFFF88B8.toInt()),
            spriteRes = R.drawable.sprite_skin_iceya_celestial_sakura,
            animSheetRes = R.drawable.anim_iceya_celestial_sakura,
            quality = SkinQuality.LEGENDARY,
            fxStyle = SkinFxStyle.SAKURA_BLOSSOM
        ),
        HeroSkin(
            id = "iceya_frost_empress", heroId = "iceya", name = "永冻神域女皇", subtitle = "圣环典藏 · 冰晶曼陀罗与浮空动作",
            costShards = 28_000L, accentColor = Color(0xFF67E8F9),
            palette = SkinPalette(0xFFE0F7FF.toInt(), 0xFFFFFFFF.toInt(), 0xFF38BDF8.toInt(), 0xFF0F2744.toInt(), 0xFFBAE6FD.toInt(), 0xFF67E8F9.toInt()),
            spriteRes = R.drawable.sprite_skin_iceya_frost_empress,
            animSheetRes = R.drawable.anim_iceya_frost_empress,
            quality = SkinQuality.MYTHIC,
            fxStyle = SkinFxStyle.GLACIAL_CROWN
        ),
        // Lumina
        HeroSkin(
            id = "lumina_default", heroId = "lumina", name = "绯红礼装", subtitle = "新版华丽初始装扮",
            costShards = 0L, accentColor = Color(0xFFFF4D6D),
            palette = SkinPalette(0xFFE62E3D.toInt(), 0xFFFF7A6B.toInt(), 0xFFFFD166.toInt(), 0xFF24222E.toInt(), 0xFFFF9F1C.toInt(), 0xFFFF4D6D.toInt()),
            spriteRes = R.drawable.sprite_hero_lumina,
            animSheetRes = R.drawable.anim_lumina_default,
            isDefault = true,
            quality = SkinQuality.COMMON
        ),
        HeroSkin(
            id = "lumina_cyber", heroId = "lumina", name = "苍穹机娘", subtitle = "基础换装 · 无额外特效",
            costShards = 1_300L, accentColor = Color(0xFF38BDF8),
            palette = SkinPalette(0xFF38BDF8.toInt(), 0xFFBAE6FD.toInt(), 0xFF00F0FF.toInt(), 0xFF16243A.toInt(), 0xFF38BDF8.toInt(), 0xFF7DD3FC.toInt()),
            spriteRes = R.drawable.sprite_skin_lumina_cyber,
            animSheetRes = R.drawable.anim_lumina_cyber,
            quality = SkinQuality.COMMON
        ),
        HeroSkin(
            id = "lumina_gold", heroId = "lumina", name = "黑金女仆", subtitle = "基础换装 · 无额外特效",
            costShards = 2_100L, accentColor = Color(0xFFFFB830),
            palette = SkinPalette(0xFFFFD166.toInt(), 0xFFFFF3C4.toInt(), 0xFFFF5E5B.toInt(), 0xFF2D1E19.toInt(), 0xFFFFB830.toInt(), 0xFFFFD166.toInt()),
            spriteRes = R.drawable.sprite_skin_lumina_gold,
            animSheetRes = R.drawable.anim_lumina_gold,
            quality = SkinQuality.RARE
        ),
        HeroSkin(
            id = "lumina_starlight_idol", heroId = "lumina", name = "星海极光歌姬", subtitle = "全新立绘 · 全息浮翼与星光拖尾",
            costShards = 13_800L, accentColor = Color(0xFF67E8F9),
            palette = SkinPalette(0xFFFF9BB3.toInt(), 0xFFE0F7FF.toInt(), 0xFFFFD166.toInt(), 0xFF1B2B4F.toInt(), 0xFF7DD3FC.toInt(), 0xFFFF9BB3.toInt()),
            spriteRes = R.drawable.sprite_skin_lumina_starlight_idol,
            animSheetRes = R.drawable.anim_lumina_starlight_idol,
            quality = SkinQuality.LEGENDARY,
            fxStyle = SkinFxStyle.CYBER_STARLIGHT
        ),
        HeroSkin(
            id = "lumina_solar_seraph", heroId = "lumina", name = "炽阳圣翼炽天使", subtitle = "圣环典藏 · 炽金羽环与浮空圣辉",
            costShards = 32_000L, accentColor = Color(0xFFFFC857),
            palette = SkinPalette(0xFFFFB86C.toInt(), 0xFFFFF5CC.toInt(), 0xFFFF8800.toInt(), 0xFF4F2810.toInt(), 0xFFFFD166.toInt(), 0xFFFFC857.toInt()),
            spriteRes = R.drawable.sprite_skin_lumina_solar_seraph,
            animSheetRes = R.drawable.anim_lumina_solar_seraph,
            quality = SkinQuality.MYTHIC,
            fxStyle = SkinFxStyle.SOLAR_SERAPH
        ),
        // Nova
        HeroSkin(
            id = "nova_default", heroId = "nova", name = "星蝶礼袍", subtitle = "新版华丽初始装扮",
            costShards = 0L, accentColor = Color(0xFFB366FF),
            palette = SkinPalette(0xFFA855F7.toInt(), 0xFFE9D5FF.toInt(), 0xFF00F0FF.toInt(), 0xFF22143B.toInt(), 0xFFC084FC.toInt(), 0xFFB366FF.toInt()),
            spriteRes = R.drawable.sprite_hero_nova,
            animSheetRes = R.drawable.anim_nova_default,
            isDefault = true,
            quality = SkinQuality.COMMON
        ),
        HeroSkin(
            id = "nova_frost", heroId = "nova", name = "霜雪冬姬", subtitle = "基础换装 · 无额外特效",
            costShards = 1_350L, accentColor = Color(0xFF67E8F9),
            palette = SkinPalette(0xFFCFFAFE.toInt(), 0xFFFFFFFF.toInt(), 0xFF22D3EE.toInt(), 0xFF112A3E.toInt(), 0xFF67E8F9.toInt(), 0xFFA5F3FC.toInt()),
            spriteRes = R.drawable.sprite_skin_nova_frost,
            animSheetRes = R.drawable.anim_nova_frost,
            quality = SkinQuality.COMMON
        ),
        HeroSkin(
            id = "nova_eclipse", heroId = "nova", name = "蚀月大魔女", subtitle = "基础换装 · 无额外特效",
            costShards = 2_200L, accentColor = Color(0xFFFFB830),
            palette = SkinPalette(0xFF2A183B.toInt(), 0xFF7E22CE.toInt(), 0xFFFF2E63.toInt(), 0xFF150D21.toInt(), 0xFFFFB830.toInt(), 0xFFFFB830.toInt()),
            spriteRes = R.drawable.sprite_skin_nova_eclipse,
            animSheetRes = R.drawable.anim_nova_eclipse,
            quality = SkinQuality.RARE
        ),
        HeroSkin(
            id = "nova_aurora_saint", heroId = "nova", name = "极光圣咏冰姬", subtitle = "光环典藏 · 极光晶蝶与星轨律动",
            costShards = 14_800L, accentColor = Color(0xFF7DD3FC),
            palette = SkinPalette(0xFF93C5FD.toInt(), 0xFFE0F2FE.toInt(), 0xFF38BDF8.toInt(), 0xFF142B50.toInt(), 0xFFBAE6FD.toInt(), 0xFF7DD3FC.toInt()),
            spriteRes = R.drawable.sprite_skin_nova_aurora_saint,
            animSheetRes = R.drawable.anim_nova_aurora_saint,
            quality = SkinQuality.LEGENDARY,
            fxStyle = SkinFxStyle.AURORA_CRYSTAL
        ),
        HeroSkin(
            id = "nova_celestial_sovereign", heroId = "nova", name = "苍穹星神女帝", subtitle = "圣环典藏 · 十二星宫法阵与浮空动作",
            costShards = 36_000L, accentColor = Color(0xFFFFD166),
            palette = SkinPalette(0xFFC084FC.toInt(), 0xFFF3E8FF.toInt(), 0xFFFFD166.toInt(), 0xFF2A1048.toInt(), 0xFFFFD166.toInt(), 0xFFFFD166.toInt()),
            spriteRes = R.drawable.sprite_skin_nova_celestial_sovereign,
            animSheetRes = R.drawable.anim_nova_celestial_sovereign,
            quality = SkinQuality.MYTHIC,
            fxStyle = SkinFxStyle.CELESTIAL_GALAXY
        ),
        // Lilith
        HeroSkin(
            id = "lilith_default", heroId = "lilith", name = "绯蔷蝠翼", subtitle = "新版华丽初始装扮",
            costShards = 0L, accentColor = Color(0xFFFF2E63),
            palette = SkinPalette(0xFF2D1B2E.toInt(), 0xFF6B2D5C.toInt(), 0xFFFF2E63.toInt(), 0xFF331424.toInt(), 0xFFFF2E63.toInt(), 0xFFFF4D6D.toInt()),
            spriteRes = R.drawable.sprite_hero_lilith,
            animSheetRes = R.drawable.anim_lilith_default,
            isDefault = true,
            quality = SkinQuality.COMMON
        ),
        HeroSkin(
            id = "lilith_valkyrie", heroId = "lilith", name = "炽天使圣甲", subtitle = "基础换装 · 无额外特效",
            costShards = 1_400L, accentColor = Color(0xFFE2E8F0),
            palette = SkinPalette(0xFFF1F5F9.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFB830.toInt(), 0xFF2C354A.toInt(), 0xFFFFD166.toInt(), 0xFFFFD166.toInt()),
            spriteRes = R.drawable.sprite_skin_lilith_valkyrie,
            animSheetRes = R.drawable.anim_lilith_valkyrie,
            quality = SkinQuality.COMMON
        ),
        HeroSkin(
            id = "lilith_emerald", heroId = "lilith", name = "静默骨姬", subtitle = "基础换装 · 无额外特效",
            costShards = 2_200L, accentColor = Color(0xFF2EE59D),
            palette = SkinPalette(0xFF134E4A.toInt(), 0xFF2DD4BF.toInt(), 0xFF2EE59D.toInt(), 0xFF102A27.toInt(), 0xFF2EE59D.toInt(), 0xFF5EEAD4.toInt()),
            spriteRes = R.drawable.sprite_skin_lilith_emerald,
            animSheetRes = R.drawable.anim_lilith_emerald,
            quality = SkinQuality.RARE
        ),
        HeroSkin(
            id = "lilith_seraph_rose", heroId = "lilith", name = "圣光蔷薇炽姬", subtitle = "光环典藏 · 圣光玫瑰瓣与羽辉",
            costShards = 15_800L, accentColor = Color(0xFFFFB3C6),
            palette = SkinPalette(0xFFFFDDE6.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF8FAB.toInt(), 0xFF4A2535.toInt(), 0xFFFFE599.toInt(), 0xFFFFB3C6.toInt()),
            spriteRes = R.drawable.sprite_skin_lilith_seraph_rose,
            animSheetRes = R.drawable.anim_lilith_seraph_rose,
            quality = SkinQuality.LEGENDARY,
            fxStyle = SkinFxStyle.SACRED_ROSE
        ),
        HeroSkin(
            id = "lilith_crimson_empress", heroId = "lilith", name = "猩红月神女王", subtitle = "圣环典藏 · 绯月蚀环与浮空血羽",
            costShards = 42_000L, accentColor = Color(0xFFFF2448),
            palette = SkinPalette(0xFF2B0F1A.toInt(), 0xFF9E1B32.toInt(), 0xFFFF2448.toInt(), 0xFF240812.toInt(), 0xFFFFD166.toInt(), 0xFFFF2448.toInt()),
            spriteRes = R.drawable.sprite_skin_lilith_crimson_empress,
            animSheetRes = R.drawable.anim_lilith_crimson_empress,
            quality = SkinQuality.MYTHIC,
            fxStyle = SkinFxStyle.BLOOD_MOON_ECLIPSE
        ),
        // 4 New Epic Skins for original heroes
        HeroSkin(
            id = "iceya_cyber_ronin", heroId = "iceya", name = "霓虹赛博浪客", subtitle = "全新立绘 · 霓虹残影与流光刀芒",
            costShards = 6_800L, accentColor = Color(0xFF00F0FF),
            palette = SkinPalette(0xFFBAE6FD.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF2E63.toInt(), 0xFF101935.toInt(), 0xFF00F0FF.toInt(), 0xFFFF2E63.toInt()),
            spriteRes = R.drawable.sprite_skin_iceya_cyber_ronin,
            animSheetRes = R.drawable.anim_iceya_cyber_ronin,
            quality = SkinQuality.EPIC,
            fxStyle = SkinFxStyle.NEON_BLADE
        ),
        HeroSkin(
            id = "lumina_phantom_rose", heroId = "lumina", name = "怪盗绯薇", subtitle = "全新立绘 · 幻影蔷薇与飞牌星轨",
            costShards = 7_200L, accentColor = Color(0xFFFF4D6D),
            palette = SkinPalette(0xFFFFE4E6.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF2E63.toInt(), 0xFF2B1020.toInt(), 0xFFE9D5FF.toInt(), 0xFFFF4D6D.toInt()),
            spriteRes = R.drawable.sprite_skin_lumina_phantom_rose,
            animSheetRes = R.drawable.anim_lumina_phantom_rose,
            quality = SkinQuality.EPIC,
            fxStyle = SkinFxStyle.PHANTOM_CARDS
        ),
        HeroSkin(
            id = "nova_dream_witch", heroId = "nova", name = "星梦睡衣魔女", subtitle = "全新立绘 · 梦境星芒与云眠星环",
            costShards = 7_600L, accentColor = Color(0xFFC084FC),
            palette = SkinPalette(0xFFE9D5FF.toInt(), 0xFFFFFFFF.toInt(), 0xFF67E8F9.toInt(), 0xFF231848.toInt(), 0xFFFDE68A.toInt(), 0xFFC084FC.toInt()),
            spriteRes = R.drawable.sprite_skin_nova_dream_witch,
            animSheetRes = R.drawable.anim_nova_dream_witch,
            quality = SkinQuality.EPIC,
            fxStyle = SkinFxStyle.DREAM_STAR
        ),
        HeroSkin(
            id = "lilith_abyss_bride", heroId = "lilith", name = "幽夜绯纱新娘", subtitle = "全新立绘 · 幽夜绯纱与暗月蕾丝",
            costShards = 8_200L, accentColor = Color(0xFFFF2E63),
            palette = SkinPalette(0xFFF3E8FF.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF2E63.toInt(), 0xFF1F0A1B.toInt(), 0xFFFF4D6D.toInt(), 0xFFB366FF.toInt()),
            spriteRes = R.drawable.sprite_skin_lilith_abyss_bride,
            animSheetRes = R.drawable.anim_lilith_abyss_bride,
            quality = SkinQuality.EPIC,
            fxStyle = SkinFxStyle.PHANTOM_VEIL
        ),
        // Kuroha (黑羽)
        HeroSkin(
            id = "kuroha_default", heroId = "kuroha", name = "雷樱忍装", subtitle = "新版华丽初始装扮",
            costShards = 0L, accentColor = Color(0xFFC084FC),
            palette = SkinPalette(0xFF2E1A47.toInt(), 0xFFA855F7.toInt(), 0xFF67E8F9.toInt(), 0xFF1A102E.toInt(), 0xFFC084FC.toInt(), 0xFFC084FC.toInt()),
            spriteRes = R.drawable.sprite_hero_kuroha,
            animSheetRes = R.drawable.anim_kuroha_default,
            isDefault = true,
            quality = SkinQuality.COMMON
        ),
        HeroSkin(
            id = "kuroha_neon_fox", heroId = "kuroha", name = "霓樱幻狐", subtitle = "全新立绘 · 雷樱落电与狐影光环",
            costShards = 13_800L, accentColor = Color(0xFFFF88B8),
            palette = SkinPalette(0xFFFFE4F0.toInt(), 0xFFFFFFFF.toInt(), 0xFFC084FC.toInt(), 0xFF2B133D.toInt(), 0xFFFF88B8.toInt(), 0xFFC084FC.toInt()),
            spriteRes = R.drawable.sprite_skin_kuroha_neon_fox,
            animSheetRes = R.drawable.anim_kuroha_neon_fox,
            quality = SkinQuality.LEGENDARY,
            fxStyle = SkinFxStyle.THUNDER_PETAL
        ),
        HeroSkin(
            id = "kuroha_thunder_empress", heroId = "kuroha", name = "鸣神天雷女帝", subtitle = "圣环典藏 · 鸣神雷环与浮空电弧",
            costShards = 34_000L, accentColor = Color(0xFFA855F7),
            palette = SkinPalette(0xFFE9D5FF.toInt(), 0xFFFFFFFF.toInt(), 0xFF38BDF8.toInt(), 0xFF1C0E38.toInt(), 0xFFFFD166.toInt(), 0xFFA855F7.toInt()),
            spriteRes = R.drawable.sprite_skin_kuroha_thunder_empress,
            animSheetRes = R.drawable.anim_kuroha_thunder_empress,
            quality = SkinQuality.MYTHIC,
            fxStyle = SkinFxStyle.THUNDER_SOVEREIGN
        ),
        // Seraphina (赛拉菲娜)
        HeroSkin(
            id = "seraphina_default", heroId = "seraphina", name = "圣辉礼服", subtitle = "新版华丽初始装扮",
            costShards = 0L, accentColor = Color(0xFFFFD166),
            palette = SkinPalette(0xFFFFF3C4.toInt(), 0xFFFFFFFF.toInt(), 0xFF38BDF8.toInt(), 0xFF282040.toInt(), 0xFFFFD166.toInt(), 0xFFFFD166.toInt()),
            spriteRes = R.drawable.sprite_hero_seraphina,
            animSheetRes = R.drawable.anim_seraphina_default,
            isDefault = true,
            quality = SkinQuality.COMMON
        ),
        HeroSkin(
            id = "seraphina_star_choir", heroId = "seraphina", name = "星咏圣歌姬", subtitle = "全新立绘 · 星咏圣羽与乐章光环",
            costShards = 15_200L, accentColor = Color(0xFF7DD3FC),
            palette = SkinPalette(0xFFE0F2FE.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFD166.toInt(), 0xFF16254A.toInt(), 0xFFFFE58F.toInt(), 0xFF7DD3FC.toInt()),
            spriteRes = R.drawable.sprite_skin_seraphina_star_choir,
            animSheetRes = R.drawable.anim_seraphina_star_choir,
            quality = SkinQuality.LEGENDARY,
            fxStyle = SkinFxStyle.SACRED_CHORUS
        ),
        HeroSkin(
            id = "seraphina_dawn_valkyrie", heroId = "seraphina", name = "晨曦圣殿女武神", subtitle = "圣环典藏 · 晨曦圣殿与炽金双翼",
            costShards = 38_000L, accentColor = Color(0xFFFFE066),
            palette = SkinPalette(0xFFFFF8DC.toInt(), 0xFFFFFFFF.toInt(), 0xFF67E8F9.toInt(), 0xFF3D220A.toInt(), 0xFFFFD166.toInt(), 0xFFFFE066.toInt()),
            spriteRes = R.drawable.sprite_skin_seraphina_dawn_valkyrie,
            animSheetRes = R.drawable.anim_seraphina_dawn_valkyrie,
            quality = SkinQuality.MYTHIC,
            fxStyle = SkinFxStyle.DAWN_CATHEDRAL
        )
    )

    val pets: List<PetSpec> = listOf(
        PetSpec(
            id = "pet_wisp",
            name = "露娜",
            title = "星灯灵姬",
            desc = "发射追踪星弹，帮你顺手吸走满地金币与蓝球。",
            passiveBonus = "拾取范围 +45%",
            abilityType = PetAbilityType.ARCANE_BOLT,
            baseDamage = 14,
            fireInterval = 0.85f,
            unlockCostShards = 0L,
            primaryColor = 0xFF00F0FF.toInt(),
            glowColor = 0xFFA5F3FC.toInt(),
            accentColor = Color(0xFF00F0FF),
            spriteRes = R.drawable.sprite_pet_wisp
        ),
        PetSpec(
            id = "pet_drone",
            name = "零号机娘",
            title = "女仆浮游炮",
            desc = "高频激光点射，顺带替你拦下致命弹幕。",
            passiveBonus = "每6.0秒格挡弹幕",
            abilityType = PetAbilityType.INTERCEPT_LASER,
            baseDamage = 18,
            fireInterval = 0.65f,
            unlockCostShards = 1_600L,
            primaryColor = 0xFF38BDF8.toInt(),
            glowColor = 0xFFFFB830.toInt(),
            accentColor = Color(0xFF38BDF8),
            spriteRes = R.drawable.sprite_pet_drone
        ),
        PetSpec(
            id = "pet_cat",
            name = "夜瞳",
            title = "哥特猫娘",
            desc = "挥出暗影猫爪撕裂敌阵，暴击手感直接拉满。",
            passiveBonus = "暴击率 +8%",
            abilityType = PetAbilityType.SHADOW_CLAW,
            baseDamage = 26,
            fireInterval = 1.05f,
            unlockCostShards = 3_800L,
            primaryColor = 0xFFB366FF.toInt(),
            glowColor = 0xFFFF2E63.toInt(),
            accentColor = Color(0xFFB366FF),
            spriteRes = R.drawable.sprite_pet_cat
        ),
        PetSpec(
            id = "pet_dragon",
            name = "伊格",
            title = "绯红龙娘",
            desc = "喷吐贯穿灼炎烧穿整排敌人，自带常驻增伤光环。",
            passiveBonus = "攻击力 +12%",
            abilityType = PetAbilityType.CRIMSON_BREATH,
            baseDamage = 32,
            fireInterval = 1.25f,
            unlockCostShards = 7_600L,
            primaryColor = 0xFFFF4D6D.toInt(),
            glowColor = 0xFFFFB830.toInt(),
            accentColor = Color(0xFFFFB830),
            spriteRes = R.drawable.sprite_pet_dragon
        ),
        PetSpec(
            id = "pet_fox",
            name = "玉藻",
            title = "雪灵狐姬",
            desc = "发射追踪冰蓝狐火减速敌人，常驻缩减全部技能冷却。",
            passiveBonus = "冷却缩减 +8%",
            abilityType = PetAbilityType.FROST_FOXFIRE,
            baseDamage = 18,
            fireInterval = 0.88f,
            unlockCostShards = 5_200L,
            primaryColor = 0xFF67E8F9.toInt(),
            glowColor = 0xFFC084FC.toInt(),
            accentColor = Color(0xFF67E8F9),
            spriteRes = R.drawable.sprite_pet_fox
        ),
        PetSpec(
            id = "pet_angel",
            name = "希露",
            title = "圣咏天使",
            desc = "定期奏响圣歌回复护盾与蓝量，并发射穿透金羽。",
            passiveBonus = "蓝量恢复+18% · 护盾+12",
            abilityType = PetAbilityType.HOLY_HEAL_HYMN,
            baseDamage = 20,
            fireInterval = 0.92f,
            unlockCostShards = 9_200L,
            primaryColor = 0xFFFFD166.toInt(),
            glowColor = 0xFFFFF3B0.toInt(),
            accentColor = Color(0xFFFFD166),
            spriteRes = R.drawable.sprite_pet_angel
        )
    )

    // 22 exclusive pet skins
    val petSkins: List<PetSkin> = listOf(
        // Wisp (露娜)
        PetSkin(
            id = "pet_wisp_default", petId = "pet_wisp", name = "星灯灵羽", subtitle = "新版初始造型",
            costShards = 0L, accentColor = Color(0xFF00F0FF),
            primaryColorHex = 0xFF00F0FF.toInt(), glowColorHex = 0xFFA5F3FC.toInt(),
            spriteRes = R.drawable.sprite_pet_wisp, isDefault = true, quality = SkinQuality.COMMON
        ),
        PetSkin(
            id = "pet_wisp_sakura", petId = "pet_wisp", name = "樱灯花仙", subtitle = "樱花光环与流光花瓣",
            costShards = 4_800L, accentColor = Color(0xFFFF9EC7),
            primaryColorHex = 0xFFFF88B8.toInt(), glowColorHex = 0xFFFFD6E8.toInt(),
            spriteRes = R.drawable.sprite_pet_wisp_sakura, quality = SkinQuality.EPIC, fxStyle = SkinFxStyle.PET_SAKURA
        ),
        PetSkin(
            id = "pet_wisp_celestial", petId = "pet_wisp", name = "穹顶星灵女王", subtitle = "十二星环与金辉星芒",
            costShards = 14_000L, accentColor = Color(0xFFC084FC),
            primaryColorHex = 0xFFC084FC.toInt(), glowColorHex = 0xFFFFD166.toInt(),
            spriteRes = R.drawable.sprite_pet_wisp_celestial, quality = SkinQuality.MYTHIC, fxStyle = SkinFxStyle.PET_CELESTIAL
        ),
        // Drone (零号机娘)
        PetSkin(
            id = "pet_drone_default", petId = "pet_drone", name = "天蓝女仆", subtitle = "新版初始造型",
            costShards = 0L, accentColor = Color(0xFF38BDF8),
            primaryColorHex = 0xFF38BDF8.toInt(), glowColorHex = 0xFFFFB830.toInt(),
            spriteRes = R.drawable.sprite_pet_drone, isDefault = true, quality = SkinQuality.COMMON
        ),
        PetSkin(
            id = "pet_drone_idol", petId = "pet_drone", name = "极光星咏机娘", subtitle = "全息星芒与粉青光环",
            costShards = 5_400L, accentColor = Color(0xFFF472B6),
            primaryColorHex = 0xFFF472B6.toInt(), glowColorHex = 0xFF67E8F9.toInt(),
            spriteRes = R.drawable.sprite_pet_drone_idol, quality = SkinQuality.EPIC, fxStyle = SkinFxStyle.PET_CYBER
        ),
        PetSkin(
            id = "pet_drone_seraph", petId = "pet_drone", name = "圣翼炽金女仆", subtitle = "炽金圣环与浮游圣羽",
            costShards = 16_000L, accentColor = Color(0xFFFFD166),
            primaryColorHex = 0xFFFFC857.toInt(), glowColorHex = 0xFFFFF3B0.toInt(),
            spriteRes = R.drawable.sprite_pet_drone_seraph, quality = SkinQuality.MYTHIC, fxStyle = SkinFxStyle.PET_SERAPH
        ),
        // Cat (夜瞳)
        PetSkin(
            id = "pet_cat_default", petId = "pet_cat", name = "紫苑哥特", subtitle = "新版初始造型",
            costShards = 0L, accentColor = Color(0xFFB366FF),
            primaryColorHex = 0xFFB366FF.toInt(), glowColorHex = 0xFFFF2E63.toInt(),
            spriteRes = R.drawable.sprite_pet_cat, isDefault = true, quality = SkinQuality.COMMON
        ),
        PetSkin(
            id = "pet_cat_witch", petId = "pet_cat", name = "星夜符文猫娘", subtitle = "六芒法阵与星蓝魔辉",
            costShards = 6_000L, accentColor = Color(0xFF818CF8),
            primaryColorHex = 0xFF818CF8.toInt(), glowColorHex = 0xFFFFD166.toInt(),
            spriteRes = R.drawable.sprite_pet_cat_witch, quality = SkinQuality.EPIC, fxStyle = SkinFxStyle.PET_ARCANE
        ),
        PetSkin(
            id = "pet_cat_eclipse", petId = "pet_cat", name = "绯月圣女猫姬", subtitle = "血月新月与落樱红瓣",
            costShards = 18_500L, accentColor = Color(0xFFFF2E63),
            primaryColorHex = 0xFFFF2E63.toInt(), glowColorHex = 0xFFFFB3C6.toInt(),
            spriteRes = R.drawable.sprite_pet_cat_eclipse, quality = SkinQuality.MYTHIC, fxStyle = SkinFxStyle.PET_ECLIPSE
        ),
        // Dragon (伊格)
        PetSkin(
            id = "pet_dragon_default", petId = "pet_dragon", name = "绯炎龙姬", subtitle = "新版初始造型",
            costShards = 0L, accentColor = Color(0xFFFF4D6D),
            primaryColorHex = 0xFFFF4D6D.toInt(), glowColorHex = 0xFFFFB830.toInt(),
            spriteRes = R.drawable.sprite_pet_dragon, isDefault = true, quality = SkinQuality.COMMON
        ),
        PetSkin(
            id = "pet_dragon_frost", petId = "pet_dragon", name = "冰晶琉璃龙姬", subtitle = "冰晶曼陀罗与雪华环绕",
            costShards = 6_800L, accentColor = Color(0xFF38BDF8),
            primaryColorHex = 0xFF38BDF8.toInt(), glowColorHex = 0xFFBAE6FD.toInt(),
            spriteRes = R.drawable.sprite_pet_dragon_frost, quality = SkinQuality.EPIC, fxStyle = SkinFxStyle.PET_FROST
        ),
        PetSkin(
            id = "pet_dragon_imperial", petId = "pet_dragon", name = "炽金神龙圣皇", subtitle = "耀日圣环与金焰龙辉",
            costShards = 22_000L, accentColor = Color(0xFFFBBF24),
            primaryColorHex = 0xFFF59E0B.toInt(), glowColorHex = 0xFFFEF08A.toInt(),
            spriteRes = R.drawable.sprite_pet_dragon_imperial, quality = SkinQuality.MYTHIC, fxStyle = SkinFxStyle.PET_IMPERIAL
        ),
        // 4 New Legendary Pet Skins for original pets
        PetSkin(
            id = "pet_wisp_ocean", petId = "pet_wisp", name = "潮汐星海灵姬", subtitle = "深海潮汐与晶莹水波",
            costShards = 9_600L, accentColor = Color(0xFF38BDF8),
            primaryColorHex = 0xFF0EA5E9.toInt(), glowColorHex = 0xFFBAE6FD.toInt(),
            spriteRes = R.drawable.sprite_pet_wisp_ocean, quality = SkinQuality.LEGENDARY, fxStyle = SkinFxStyle.PET_OCEAN
        ),
        PetSkin(
            id = "pet_drone_valkyrie", petId = "pet_drone", name = "女武神护航姬", subtitle = "圣光羽翼与苍穹光环",
            costShards = 10_200L, accentColor = Color(0xFFFFE58F),
            primaryColorHex = 0xFF67E8F9.toInt(), glowColorHex = 0xFFFFE58F.toInt(),
            spriteRes = R.drawable.sprite_pet_drone_valkyrie, quality = SkinQuality.LEGENDARY, fxStyle = SkinFxStyle.PET_VALKYRIE
        ),
        PetSkin(
            id = "pet_cat_cyber", petId = "pet_cat", name = "赛博霓虹猫姬", subtitle = "霓虹猫灵与全息爪芒",
            costShards = 11_000L, accentColor = Color(0xFF22D3EE),
            primaryColorHex = 0xFFFF2E63.toInt(), glowColorHex = 0xFF22D3EE.toInt(),
            spriteRes = R.drawable.sprite_pet_cat_cyber, quality = SkinQuality.LEGENDARY, fxStyle = SkinFxStyle.PET_CAT_CYBER
        ),
        PetSkin(
            id = "pet_dragon_void", petId = "pet_dragon", name = "虚空星蚀龙姬", subtitle = "虚空龙影与紫金裂隙",
            costShards = 12_800L, accentColor = Color(0xFFC084FC),
            primaryColorHex = 0xFF9333EA.toInt(), glowColorHex = 0xFF67E8F9.toInt(),
            spriteRes = R.drawable.sprite_pet_dragon_void, quality = SkinQuality.LEGENDARY, fxStyle = SkinFxStyle.PET_DRAGON_VOID
        ),
        // Fox (玉藻)
        PetSkin(
            id = "pet_fox_default", petId = "pet_fox", name = "雪灵狐影", subtitle = "新版初始造型",
            costShards = 0L, accentColor = Color(0xFF67E8F9),
            primaryColorHex = 0xFF67E8F9.toInt(), glowColorHex = 0xFFC084FC.toInt(),
            spriteRes = R.drawable.sprite_pet_fox, isDefault = true, quality = SkinQuality.COMMON, fxStyle = SkinFxStyle.PET_FOX_ICE
        ),
        PetSkin(
            id = "pet_fox_shrine", petId = "pet_fox", name = "绯樱巫女狐", subtitle = "绯樱神铃与御币灵光",
            costShards = 6_200L, accentColor = Color(0xFFFF88B8),
            primaryColorHex = 0xFFFF70A6.toInt(), glowColorHex = 0xFFFFE4F0.toInt(),
            spriteRes = R.drawable.sprite_pet_fox_shrine, quality = SkinQuality.EPIC, fxStyle = SkinFxStyle.PET_FOX_SHRINE
        ),
        PetSkin(
            id = "pet_fox_celestial", petId = "pet_fox", name = "星穹九尾狐皇", subtitle = "星穹九尾与霜雷光冕",
            costShards = 19_500L, accentColor = Color(0xFFC084FC),
            primaryColorHex = 0xFFC084FC.toInt(), glowColorHex = 0xFF67E8F9.toInt(),
            spriteRes = R.drawable.sprite_pet_fox_celestial, quality = SkinQuality.MYTHIC, fxStyle = SkinFxStyle.PET_FOX_STAR
        ),
        // Angel (希露)
        PetSkin(
            id = "pet_angel_default", petId = "pet_angel", name = "圣咏光羽", subtitle = "新版初始造型",
            costShards = 0L, accentColor = Color(0xFFFFD166),
            primaryColorHex = 0xFFFFD166.toInt(), glowColorHex = 0xFFFFF3B0.toInt(),
            spriteRes = R.drawable.sprite_pet_angel, isDefault = true, quality = SkinQuality.COMMON, fxStyle = SkinFxStyle.PET_ANGEL_HOLY
        ),
        PetSkin(
            id = "pet_angel_starlight", petId = "pet_angel", name = "星辉乐师天使", subtitle = "星辉音符与天蓝羽翼",
            costShards = 7_200L, accentColor = Color(0xFF7DD3FC),
            primaryColorHex = 0xFF38BDF8.toInt(), glowColorHex = 0xFFFFE58F.toInt(),
            spriteRes = R.drawable.sprite_pet_angel_starlight, quality = SkinQuality.EPIC, fxStyle = SkinFxStyle.PET_ANGEL_STAR
        ),
        PetSkin(
            id = "pet_angel_archangel", petId = "pet_angel", name = "炽金大天使长", subtitle = "炽金圣冕与晨曦六翼",
            costShards = 24_000L, accentColor = Color(0xFFFFE066),
            primaryColorHex = 0xFFFFB830.toInt(), glowColorHex = 0xFFFFFFFF.toInt(),
            spriteRes = R.drawable.sprite_pet_angel_archangel, quality = SkinQuality.MYTHIC, fxStyle = SkinFxStyle.PET_ANGEL_SERAPH
        )
    )

    fun heroById(id: String): HeroSpec = heroes.firstOrNull { it.id == id } ?: heroes.first()

    fun skinById(id: String): HeroSkin = skins.firstOrNull { it.id == id } ?: skins.first()

    fun skinsForHero(heroId: String): List<HeroSkin> = skins.filter { it.heroId == heroId }

    fun defaultSkinForHero(heroId: String): HeroSkin =
        skins.firstOrNull { it.heroId == heroId && it.isDefault }
            ?: skins.firstOrNull { it.heroId == heroId }
            ?: skins.first()

    fun petById(id: String): PetSpec = pets.firstOrNull { it.id == id } ?: pets.first()

    fun petSkinById(id: String): PetSkin = petSkins.firstOrNull { it.id == id } ?: petSkins.first()

    fun petSkinsForPet(petId: String): List<PetSkin> = petSkins.filter { it.petId == petId }

    fun defaultPetSkinFor(petId: String): PetSkin =
        petSkins.firstOrNull { it.petId == petId && it.isDefault }
            ?: petSkins.firstOrNull { it.petId == petId }
            ?: petSkins.first()

    fun petScaledDamage(pet: PetSpec, level: Int): Int {
        val lv = level.coerceIn(1, 15)
        return (pet.baseDamage * (1f + (lv - 1) * 0.14f)).toInt().coerceAtLeast(pet.baseDamage)
    }

    fun petScaledFireInterval(pet: PetSpec, level: Int): Float {
        val lv = level.coerceIn(1, 15)
        return (pet.fireInterval * (1f - (lv - 1) * 0.022f)).coerceAtLeast(pet.fireInterval * 0.68f)
    }

    fun petInterceptCooldown(level: Int): Float {
        val lv = level.coerceIn(1, 15)
        return (6.0f - (lv - 1) * 0.20f).coerceAtLeast(3.2f)
    }

    fun petPassiveSummary(pet: PetSpec, level: Int): String {
        val lv = level.coerceIn(1, 15)
        return when (pet.abilityType) {
            PetAbilityType.ARCANE_BOLT -> "拾取范围 +${45 + (lv - 1) * 5}%"
            PetAbilityType.INTERCEPT_LASER -> {
                val cd = String.format(java.util.Locale.US, "%.1f", petInterceptCooldown(lv))
                val bonusShield = (lv - 1) * 3
                if (bonusShield > 0) "每${cd}s格挡 · 护盾+$bonusShield" else "每${cd}s格挡弹幕"
            }
            PetAbilityType.SHADOW_CLAW -> {
                val pct = String.format(java.util.Locale.US, "%.1f", 8.0 + (lv - 1) * 0.7)
                "暴击率 +$pct%"
            }
            PetAbilityType.CRIMSON_BREATH -> {
                val pct = String.format(java.util.Locale.US, "%.1f", 12.0 + (lv - 1) * 1.1)
                "攻击力 +$pct%"
            }
            PetAbilityType.FROST_FOXFIRE -> {
                val cdr = String.format(java.util.Locale.US, "%.1f", 8.0 + (lv - 1) * 0.8)
                "冷却缩减 +$cdr%"
            }
            PetAbilityType.HOLY_HEAL_HYMN -> {
                val regen = String.format(java.util.Locale.US, "%.1f", 18.0 + (lv - 1) * 1.5)
                val shieldBonus = 12 + (lv - 1) * 2
                "蓝量恢复 +$regen% · 护盾+$shieldBonus"
            }
        }
    }

    fun petUpgradeCost(currentLevel: Int): Long {
        val lv = (currentLevel - 1).coerceAtLeast(0).toDouble()
        val raw = 90.0 * (lv + 1.0).pow(1.42) * 1.24.pow(lv)
        return ((raw / 10.0).roundToLong() * 10L).coerceAtLeast(90L)
    }

    fun petMilestoneSummary(pet: PetSpec, level: Int): List<Triple<Int, String, Boolean>> {
        val lv = level.coerceIn(1, 15)
        val m5 = when (pet.abilityType) {
            PetAbilityType.ARCANE_BOLT -> "强化普攻：双发追踪星弹"
            PetAbilityType.INTERCEPT_LASER -> "强化普攻：双联拦截激光"
            PetAbilityType.SHADOW_CLAW -> "强化普攻：双连暗影月刃"
            PetAbilityType.CRIMSON_BREATH -> "强化普攻：三向宽幅灼炎吐息"
            PetAbilityType.FROST_FOXFIRE -> "强化普攻：三发追踪冰蓝狐火"
            PetAbilityType.HOLY_HEAL_HYMN -> "强化普攻：双发穿透金羽，圣歌回复蓝量提升至8点"
        }
        val m10 = when (pet.abilityType) {
            PetAbilityType.ARCANE_BOLT -> "奥义协同：同步发射8发追踪星雨并回蓝15"
            PetAbilityType.INTERCEPT_LASER -> "奥义协同：展开340px清弹力场并回盾25"
            PetAbilityType.SHADOW_CLAW -> "奥义协同：发动6连高暴击暗影爪突袭"
            PetAbilityType.CRIMSON_BREATH -> "奥义协同：喷射三叉穿透灼烧龙炎"
            PetAbilityType.FROST_FOXFIRE -> "奥义协同：释放10枚冰华狐火环并减速敌群3秒"
            PetAbilityType.HOLY_HEAL_HYMN -> "奥义协同：清弹260px、回复血量18%、回复护盾40%并射出6枚金羽"
        }
        val m15 = "金色进化光环：伙伴伤害与协同威力 +25%"
        return listOf(
            Triple(5, m5, lv >= 5),
            Triple(10, m10, lv >= 10),
            Triple(15, m15, lv >= 15)
        )
    }

    fun heroRoleLabel(heroId: String): String = when (heroId) {
        "iceya", "lilith" -> "近战"
        "kuroha" -> "刺客"
        "seraphina" -> "辅助"
        else -> "远程"
    }

    fun heroPositioning(heroId: String): String = when (heroId) {
        "iceya" -> "近战高速 / 冰霜穿透"
        "lumina" -> "远程倾泻 / 追踪爆破"
        "nova" -> "远程法术 / 范围控场"
        "lilith" -> "近战续航 / 护盾反击"
        "kuroha" -> "高速刺客 / 雷印引爆"
        "seraphina" -> "远程辅助 / 护盾蓄力"
        else -> "全能战士"
    }

    fun heroBio(heroId: String): String = when (heroId) {
        "iceya" -> "来自裂隙边缘的冷冽剑姬，习惯以极致拔刀术撕碎弹幕。擅长高速切入与冰霜减速，在刀锋游走之间瞬间瓦解强敌。"
        "lumina" -> "隶属尖塔军工部的绯红双枪手，信奉「口径即是真理」。依托超频火力与追踪导弹覆盖战场，擅长持续压制与清场。"
        "nova" -> "守望古星轨的魔女导师，能够引动紫雷与引力奇点吞噬整片区域。虽然身板纤弱，但拥有冠绝小队的群体毁灭法术。"
        "lilith" -> "游走于绯月与影幕之间的死神使者，以血月巨镰收割生灵。凭借厚实护盾与强效吸血，在密不透风的弹幕中愈战愈勇。"
        "kuroha" -> "隐没于雷樱之夜的迅捷忍姬，擅长扇形齐射雷樱苦无刻下雷印并瞬间引爆千鸟雷莲，游刃有余地穿梭敌阵。"
        "seraphina" -> "执掌晨曦竖琴光矛的圣辉奏者，以乐章治愈并强化护盾，蓄满审判光束即可洞穿强敌阵线并绽放圣光回响。"
        else -> "踏入未知尖塔的旅人，凭手中兵刃开辟生路。"
    }

    fun heroSkinDescription(skin: HeroSkin): String = when (skin.id) {
        "iceya_default" -> "霜蓝织带与轻甲融合的初始剑装，利落飘逸的裙摆专为高频闪斩设计。"
        "iceya_crimson" -> "猩红鬼面配暗夜修身猎衣，锋芒内敛，为狩猎精英而生。"
        "iceya_sakura" -> "狐面与樱粉巫女袖摆交织，洋溢东方祭典气息。"
        "iceya_celestial_sakura" -> "绯樱层叠舞裙与漂浮花环辉映，挥刀间似有落樱旋舞。"
        "iceya_frost_empress" -> "永冻冰晶皇冠与玄冰长袍加身，举手投足皆带冰晶曼陀罗寒芒。"
        "iceya_cyber_ronin" -> "荧光青绯机能斗篷配赛博武士饰带，疾行间拖拽绚丽霓虹残影。"
        "lumina_default" -> "绯红礼装搭配黄铜弹链，兼顾战场机动与仪式感。"
        "lumina_cyber" -> "天蓝战术装甲与全息瞄具，展现冷峻精密的机能美学。"
        "lumina_gold" -> "黑金镶边战斗女仆装，俏皮利落中藏着惊人火力。"
        "lumina_starlight_idol" -> "极光渐变舞台歌姬礼裙，全息浮翼随奔跑洒落星光拖尾。"
        "lumina_solar_seraph" -> "炽阳圣翼与鎏金冠冕交辉，宛如降临炮火之巅的光辉炽天使。"
        "lumina_phantom_rose" -> "丝绒斗篷配绯红蔷薇礼帽，枪火与飞牌幻影在夜色中翩然绽放。"
        "nova_default" -> "深紫星蝶长袍绣满银色星图，流露沉静优雅的占星师气质。"
        "nova_frost" -> "清冽雪白冬装与冰晶披肩，如冬夜静谧降雪般轻盈。"
        "nova_eclipse" -> "蚀月黑紫礼帽与暗金星纹，散发危险而迷人的大魔女威压。"
        "nova_aurora_saint" -> "极光纱衣缀以冰蓝晶蝶，周身星轨律动生辉。"
        "nova_celestial_sovereign" -> "十二星宫金环环绕帝袍，执掌浩瀚星穹至高法权。"
        "nova_dream_witch" -> "云绒星月睡袍配软萌星枕发饰，周身浮动梦境星芒与轻盈星环。"
        "lilith_default" -> "暗夜哥特裙裾衬以绯红蝠翼与蕾丝镶边，尽显血月死神的华美与威慑。"
        "lilith_valkyrie" -> "银白羽甲与鎏金圣纹铸就的炽天使战铠，庄严而凌厉。"
        "lilith_emerald" -> "幽碧森冷骨纹长裙，沉寂中蕴含致命剧毒寒意。"
        "lilith_seraph_rose" -> "纯白与柔粉交织的蔷薇礼装，飘洒圣光玫瑰花瓣。"
        "lilith_crimson_empress" -> "血月蚀环悬于身后，绯红羽翼与王座长裙尽显月神女王气度。"
        "lilith_abyss_bride" -> "暗紫长拖尾蕾丝头纱配绯红玫瑰捧饰，在幽夜礼赞中散落绯纱光点。"
        "kuroha_default" -> "紫绯忍装搭配雷纹护臂与轻灵腰带，专为高速闪击与苦无连投打造。"
        "kuroha_neon_fox" -> "霓虹狐耳发冠配樱粉振袖，踏步间雷樱花瓣与狐火电弧共舞。"
        "kuroha_thunder_empress" -> "鸣神金雷鼓环浮于身后，紫电天衣加身，尽显雷樱女帝的无上威仪。"
        "seraphina_default" -> "鎏金饰边圣洁长裙配晨曦竖琴纹章，散发温暖而庄严的光辉。"
        "seraphina_star_choir" -> "星蓝圣咏纱裙与浮游音符光环交融，吟唱间圣羽纷纷飘落。"
        "seraphina_dawn_valkyrie" -> "炽金六翼与晨曦圣殿光环并耀，宛如降临终末战场的圣辉女武神。"
        else -> skin.subtitle
    }

    fun petBio(petId: String): String = when (petId) {
        "pet_wisp" -> "栖息于星灯之间的灵体妖精，性格温柔粘人。发射追踪星弹辅助清怪，并能大幅扩大战场掉落物的磁吸拾取范围。"
        "pet_drone" -> "尖塔工坊改制的女仆型浮游自律机娘，反应敏锐精准。以高频激光点射压制目标，并定时展开力场替你格挡敌方弹幕。"
        "pet_cat" -> "带着几分傲娇气质的哥特猫娘，擅长潜伏于暗影中挥出凌厉猫爪。伴随出战期间可持续为角色提供可观的暴击率加成。"
        "pet_dragon" -> "体内蕴含炽烈古龙之火的绯红龙娘，斗志高昂。吐出穿透灼炎焚烧整排敌人，并为宿主常驻提升攻击力。"
        "pet_fox" -> "来自霜樱神社的雪灵狐姬，慧黠灵动。释放冰蓝狐火自动追踪并减速敌人，常驻为宿主提供宝贵的冷却缩减。"
        "pet_angel" -> "吟唱晨曦赞美诗的圣咏天使，温柔而坚定。常驻提升蓝量恢复与护盾上限，定期奏响圣歌回复护盾与蓝量。"
        else -> "与你缔结契约的可靠伙伴，在尖塔旅途中并肩作战。"
    }

    fun petSkinDescription(skin: PetSkin): String = when (skin.id) {
        "pet_wisp_default" -> "流光溢彩的星灯羽翼，在幽暗回廊中温柔指引前路。"
        "pet_wisp_sakura" -> "樱粉花瓣编织而成的花仙礼裙，伴随漫天流光花雨。"
        "pet_wisp_celestial" -> "头戴星冕、周身环绕十二星环的穹顶星灵女王装扮。"
        "pet_wisp_ocean" -> "深海珊瑚与晶莹水波交织的潮汐灵装，泛起梦幻蔚蓝气泡。"
        "pet_drone_default" -> "清爽天蓝女仆围裙搭配自律浮游炮，精致又可靠。"
        "pet_drone_idol" -> "全息星芒与粉青霓虹音浪环绕的极光歌姬机型。"
        "pet_drone_seraph" -> "炽金圣环与洁白圣羽加护，宛如天界降临的守卫机娘。"
        "pet_drone_valkyrie" -> "银蓝羽翼与圣光推进环构筑的女武神护航涂装，凛冽而华丽。"
        "pet_cat_default" -> "紫苑蕾丝与蝙蝠发饰点缀的经典哥特猫娘装束。"
        "pet_cat_witch" -> "戴着尖顶星纹巫师帽、脚踏六芒符文阵的星夜猫娘。"
        "pet_cat_eclipse" -> "血月新月悬顶、红瓣翩飞的绯月圣女猫姬华服。"
        "pet_cat_cyber" -> "荧光猫耳耳机与霓虹机能夹克搭配，全息爪痕闪耀赛博街区。"
        "pet_dragon_default" -> "热情洋溢的绯红龙鳞短裙，龙角与火焰翼彰显活力。"
        "pet_dragon_frost" -> "剔透冰晶雕琢的琉璃龙铠，雪华于身畔晶莹流转。"
        "pet_dragon_imperial" -> "耀日圣环与炽金龙炎萦绕的神龙圣皇至高礼装。"
        "pet_dragon_void" -> "紫金裂隙能量缠绕的虚空龙翼，散发神秘而强悍的星蚀气息。"
        "pet_fox_default" -> "素白狐尾与冰蓝灵符相伴，轻盈优雅的雪灵狐姬造型。"
        "pet_fox_shrine" -> "绯樱巫女服缀以金色神铃，摇曳间洒下温婉樱瓣。"
        "pet_fox_celestial" -> "九尾星穹光冕悬于身后，冰蓝与紫雷辉映至高灵狐气度。"
        "pet_angel_default" -> "洁白短裙与柔和金环光晕，守护旅途的圣咏天使装束。"
        "pet_angel_starlight" -> "星蓝乐师礼裙搭配飘浮音符光环，奏响澄澈星辉乐章。"
        "pet_angel_archangel" -> "晨曦六翼与炽金圣冕加护，散发出耀眼无暇的大天使神辉。"
        else -> skin.subtitle
    }
}
