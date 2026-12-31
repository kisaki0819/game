package com.example.game.catalog

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.ui.theme.RarityCommon
import com.example.ui.theme.RarityEpic
import com.example.ui.theme.RarityLegendary
import com.example.ui.theme.RarityMythic
import com.example.ui.theme.RarityRare

enum class SkinQuality(val label: String, val color: Color) {
    COMMON("普通", RarityCommon),
    RARE("精良", RarityRare),
    EPIC("史诗", RarityEpic),
    LEGENDARY("传说", RarityLegendary),
    MYTHIC("神话", RarityMythic)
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
    val quality: SkinQuality = SkinQuality.RARE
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
            skillDesc = "无敌瞬斩穿刺敌阵，迸发三道霜蓝剑气。",
            skillCooldown = 4.2f,
            skill2Name = "剑域裁决",
            skill2Desc = "八道霜蓝剑影环绕爆射穿透斩击，并开启3秒疾风移速。",
            skill2Cooldown = 9.5f,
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
            skillDesc = "5秒零耗蓝极速连射，齐射八枚追踪导弹。",
            skillCooldown = 5.8f,
            skill2Name = "轨道炮轰",
            skill2Desc = "向瞄准区域投掷三枚越障高爆空袭弹，大范围灼烧炸裂。",
            skill2Cooldown = 10.5f,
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
            skillDesc = "召唤秘术星阵降下连锁紫雷并冰缓敌群。",
            skillCooldown = 5.2f,
            skill2Name = "黑洞奇点",
            skill2Desc = "在前方展开星界奇点强力聚怪，并引爆连锁紫雷坍缩。",
            skill2Cooldown = 10.0f,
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
            skillDesc = "震碎周围弹幕、回满半管护盾并开启4秒吸血。",
            skillCooldown = 6.0f,
            skill2Name = "血月降临",
            skill2Desc = "360°绯红双环血镰横扫灼烧敌群，按命中数回复生命与能量。",
            skill2Cooldown = 10.5f,
            startingWeaponId = "wpn_shadow_scythe",
            unlockCostShards = 8_800L,
            accentColor = Color(0xFFFF2E63),
            portraitRes = R.drawable.sprite_hero_lilith
        )
    )

    val skins: List<HeroSkin> = listOf(
        // Iceya — 3 distinct unarmed 4-pose outfits
        HeroSkin(
            id = "iceya_default", heroId = "iceya", name = "零号斗篷", subtitle = "初始装扮",
            costShards = 0L, accentColor = Color(0xFF00F0FF),
            palette = SkinPalette(0xFFE6F0FF.toInt(), 0xFFFFFFFF.toInt(), 0xFF00F0FF.toInt(), 0xFF1F243D.toInt(), 0xFF00C2D1.toInt(), 0xFF00F0FF.toInt()),
            spriteRes = R.drawable.sprite_hero_iceya,
            animSheetRes = R.drawable.anim_iceya_default,
            isDefault = true
        ),
        HeroSkin(
            id = "iceya_crimson", heroId = "iceya", name = "鬼面猎手", subtitle = "红鬼面与暗红猎装",
            costShards = 2_400L, accentColor = Color(0xFFFF2E63),
            palette = SkinPalette(0xFFFFDCE5.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF2E63.toInt(), 0xFF2B111E.toInt(), 0xFFFF2E63.toInt(), 0xFFFF5C8A.toInt()),
            spriteRes = R.drawable.sprite_skin_iceya_crimson,
            animSheetRes = R.drawable.anim_iceya_crimson,
            quality = SkinQuality.RARE
        ),
        HeroSkin(
            id = "iceya_sakura", heroId = "iceya", name = "狐面樱巫", subtitle = "狐狸面具与绯樱和服",
            costShards = 5_200L, accentColor = Color(0xFFFF85D0),
            palette = SkinPalette(0xFFFFB7E5.toInt(), 0xFFFFE3F5.toInt(), 0xFFFF5EC4.toInt(), 0xFF281A3B.toInt(), 0xFFFF85D0.toInt(), 0xFFFFA6E2.toInt()),
            spriteRes = R.drawable.sprite_skin_iceya_sakura,
            animSheetRes = R.drawable.anim_iceya_sakura,
            quality = SkinQuality.EPIC
        ),
        // Lumina — 3 distinct unarmed 4-pose outfits
        HeroSkin(
            id = "lumina_default", heroId = "lumina", name = "绯红双马尾", subtitle = "初始装扮",
            costShards = 0L, accentColor = Color(0xFFFF4D6D),
            palette = SkinPalette(0xFFE62E3D.toInt(), 0xFFFF7A6B.toInt(), 0xFFFFD166.toInt(), 0xFF24222E.toInt(), 0xFFFF9F1C.toInt(), 0xFFFF4D6D.toInt()),
            spriteRes = R.drawable.sprite_hero_lumina,
            animSheetRes = R.drawable.anim_lumina_default,
            isDefault = true
        ),
        HeroSkin(
            id = "lumina_cyber", heroId = "lumina", name = "苍穹机娘", subtitle = "猫耳目镜与浮游推进翼",
            costShards = 2_800L, accentColor = Color(0xFF38BDF8),
            palette = SkinPalette(0xFF38BDF8.toInt(), 0xFFBAE6FD.toInt(), 0xFF00F0FF.toInt(), 0xFF16243A.toInt(), 0xFF38BDF8.toInt(), 0xFF7DD3FC.toInt()),
            spriteRes = R.drawable.sprite_skin_lumina_cyber,
            animSheetRes = R.drawable.anim_lumina_cyber,
            quality = SkinQuality.RARE
        ),
        HeroSkin(
            id = "lumina_gold", heroId = "lumina", name = "黑金女仆", subtitle = "皇冠蕾丝哥特女仆装",
            costShards = 5_800L, accentColor = Color(0xFFFFB830),
            palette = SkinPalette(0xFFFFD166.toInt(), 0xFFFFF3C4.toInt(), 0xFFFF5E5B.toInt(), 0xFF2D1E19.toInt(), 0xFFFFB830.toInt(), 0xFFFFD166.toInt()),
            spriteRes = R.drawable.sprite_skin_lumina_gold,
            animSheetRes = R.drawable.anim_lumina_gold,
            quality = SkinQuality.EPIC
        ),
        // Nova — 3 distinct unarmed 4-pose outfits
        HeroSkin(
            id = "nova_default", heroId = "nova", name = "星蝶礼袍", subtitle = "初始装扮",
            costShards = 0L, accentColor = Color(0xFFB366FF),
            palette = SkinPalette(0xFFA855F7.toInt(), 0xFFE9D5FF.toInt(), 0xFF00F0FF.toInt(), 0xFF22143B.toInt(), 0xFFC084FC.toInt(), 0xFFB366FF.toInt()),
            spriteRes = R.drawable.sprite_hero_nova,
            animSheetRes = R.drawable.anim_nova_default,
            isDefault = true
        ),
        HeroSkin(
            id = "nova_frost", heroId = "nova", name = "霜雪冬姬", subtitle = "冰晶发饰与毛领大衣",
            costShards = 3_200L, accentColor = Color(0xFF67E8F9),
            palette = SkinPalette(0xFFCFFAFE.toInt(), 0xFFFFFFFF.toInt(), 0xFF22D3EE.toInt(), 0xFF112A3E.toInt(), 0xFF67E8F9.toInt(), 0xFFA5F3FC.toInt()),
            spriteRes = R.drawable.sprite_skin_nova_frost,
            animSheetRes = R.drawable.anim_nova_frost,
            quality = SkinQuality.RARE
        ),
        HeroSkin(
            id = "nova_eclipse", heroId = "nova", name = "蚀月大魔女", subtitle = "新月尖帽与星空披风",
            costShards = 6_600L, accentColor = Color(0xFFFFB830),
            palette = SkinPalette(0xFF2A183B.toInt(), 0xFF7E22CE.toInt(), 0xFFFF2E63.toInt(), 0xFF150D21.toInt(), 0xFFFFB830.toInt(), 0xFFFFB830.toInt()),
            spriteRes = R.drawable.sprite_skin_nova_eclipse,
            animSheetRes = R.drawable.anim_nova_eclipse,
            quality = SkinQuality.EPIC
        ),
        // Lilith — 3 distinct unarmed 4-pose outfits
        HeroSkin(
            id = "lilith_default", heroId = "lilith", name = "血月蝙翼", subtitle = "初始装扮",
            costShards = 0L, accentColor = Color(0xFFFF2E63),
            palette = SkinPalette(0xFF2D1B2E.toInt(), 0xFF6B2D5C.toInt(), 0xFFFF2E63.toInt(), 0xFF331424.toInt(), 0xFFFF2E63.toInt(), 0xFFFF4D6D.toInt()),
            spriteRes = R.drawable.sprite_hero_lilith,
            animSheetRes = R.drawable.anim_lilith_default,
            isDefault = true
        ),
        HeroSkin(
            id = "lilith_valkyrie", heroId = "lilith", name = "炽天使圣甲", subtitle = "光环羽翼白银圣铠",
            costShards = 3_600L, accentColor = Color(0xFFE2E8F0),
            palette = SkinPalette(0xFFF1F5F9.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFB830.toInt(), 0xFF2C354A.toInt(), 0xFFFFD166.toInt(), 0xFFFFD166.toInt()),
            spriteRes = R.drawable.sprite_skin_lilith_valkyrie,
            animSheetRes = R.drawable.anim_lilith_valkyrie,
            quality = SkinQuality.RARE
        ),
        HeroSkin(
            id = "lilith_emerald", heroId = "lilith", name = "静默骨姬", subtitle = "兽骨面罩与翡翠披风",
            costShards = 6_800L, accentColor = Color(0xFF2EE59D),
            palette = SkinPalette(0xFF134E4A.toInt(), 0xFF2DD4BF.toInt(), 0xFF2EE59D.toInt(), 0xFF102A27.toInt(), 0xFF2EE59D.toInt(), 0xFF5EEAD4.toInt()),
            spriteRes = R.drawable.sprite_skin_lilith_emerald,
            animSheetRes = R.drawable.anim_lilith_emerald,
            quality = SkinQuality.EPIC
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
            passiveBonus = "每6秒格挡弹幕",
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

    fun heroById(id: String): HeroSpec = heroes.firstOrNull { it.id == id } ?: heroes.first()

    fun skinById(id: String): HeroSkin = skins.firstOrNull { it.id == id } ?: skins.first()

    fun skinsForHero(heroId: String): List<HeroSkin> = skins.filter { it.heroId == heroId }

    fun defaultSkinForHero(heroId: String): HeroSkin =
        skins.firstOrNull { it.heroId == heroId } ?: skins.first()

    fun petById(id: String): PetSpec = pets.firstOrNull { it.id == id } ?: pets.first()
}
