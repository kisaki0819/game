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
    PET_IMPERIAL("炽金龙炎")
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
    CRIMSON_BREATH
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
        )
    )

    // 20 total hero skins (<= 30 Firestore unlockedSkinIds limit): 5 per hero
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
        )
    )

    // 12 exclusive pet skins (3 per pet)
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
        }
    }

    fun petUpgradeCost(currentLevel: Int): Long {
        val lv = (currentLevel - 1).coerceAtLeast(0).toDouble()
        val raw = 90.0 * (lv + 1.0).pow(1.42) * 1.24.pow(lv)
        return ((raw / 10.0).roundToLong() * 10L).coerceAtLeast(90L)
    }
}
