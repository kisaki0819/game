package com.example.game.catalog

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R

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
    val isDefault: Boolean = false
)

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
            name = "苍刃·艾希亚",
            title = "数据裂隙剑姬",
            lore = "斩断旁白枷锁的银发赛博女剑士，身披薄荷裂隙斗篷，擅长高速拔刀与幻影突袭。",
            baseHp = 110,
            baseShield = 65,
            baseEnergy = 180,
            moveSpeed = 330f,
            baseCritRate = 0.18f,
            skillName = "幻影闪斩",
            skillDesc = "无敌冲刺并斩穿路径上的敌人，释放三道冰蓝剑气余波。",
            skillCooldown = 4.2f,
            startingWeaponId = "wpn_pulse_katana",
            unlockCostShards = 0L,
            accentColor = Color(0xFF00F0FF),
            portraitRes = R.drawable.sprite_hero_iceya
        ),
        HeroSpec(
            id = "lumina",
            name = "绯枪·露米娜",
            title = "双枪火网少女",
            lore = "绯红双马尾哥特武装少女，操控双持脉冲手枪与自律浮游机炮编织密集弹幕。",
            baseHp = 95,
            baseShield = 60,
            baseEnergy = 220,
            moveSpeed = 315f,
            baseCritRate = 0.15f,
            skillName = "浮游火网",
            skillDesc = "展开双翼超频炮台，5秒内弹幕射速提升80%且零能耗连射。",
            skillCooldown = 5.8f,
            startingWeaponId = "wpn_crimson_pistols",
            unlockCostShards = 180L,
            accentColor = Color(0xFFFF4D6D),
            portraitRes = R.drawable.sprite_hero_lumina
        ),
        HeroSpec(
            id = "nova",
            name = "星咏·诺瓦",
            title = "源流秘术魔女",
            lore = "银紫长发配星蝶斗篷的尖塔魔女，挥动星辉法杖召唤符文链锁雷火毁灭敌群。",
            baseHp = 90,
            baseShield = 85,
            baseEnergy = 260,
            moveSpeed = 300f,
            baseCritRate = 0.22f,
            skillName = "尖塔星陨",
            skillDesc = "降下秘术星界法阵，触发连锁紫雷并对范围内敌人施加缓速。",
            skillCooldown = 5.2f,
            startingWeaponId = "wpn_astral_staff",
            unlockCostShards = 260L,
            accentColor = Color(0xFFB366FF),
            portraitRes = R.drawable.sprite_hero_nova
        ),
        HeroSpec(
            id = "lilith",
            name = "铁壁·莉莉丝",
            title = "猩红巨镰女武神",
            lore = "守望血月尖塔的暗影蝙翼女武神，以巨镰横扫与血盾反震立于不败之地。",
            baseHp = 145,
            baseShield = 95,
            baseEnergy = 160,
            moveSpeed = 285f,
            baseCritRate = 0.14f,
            skillName = "猩红庇护",
            skillDesc = "震碎周围敌方弹幕，瞬间恢复50%护盾并开启4秒吸血狂潮。",
            skillCooldown = 6.0f,
            startingWeaponId = "wpn_shadow_scythe",
            unlockCostShards = 340L,
            accentColor = Color(0xFFFF2E63),
            portraitRes = R.drawable.sprite_hero_lilith
        )
    )

    val skins: List<HeroSkin> = listOf(
        // Iceya skins
        HeroSkin(
            id = "iceya_default", heroId = "iceya", name = "零号协议", subtitle = "经典冰蓝斗篷",
            costShards = 0L, accentColor = Color(0xFF00F0FF),
            palette = SkinPalette(0xFFE6F0FF.toInt(), 0xFFFFFFFF.toInt(), 0xFF00F0FF.toInt(), 0xFF1F243D.toInt(), 0xFF00C2D1.toInt(), 0xFF00F0FF.toInt()),
            isDefault = true
        ),
        HeroSkin(
            id = "iceya_crimson", heroId = "iceya", name = "血月叛逆", subtitle = "猩红故障涂装",
            costShards = 160L, accentColor = Color(0xFFFF2E63),
            palette = SkinPalette(0xFFFFDCE5.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF2E63.toInt(), 0xFF2B111E.toInt(), 0xFFFF2E63.toInt(), 0xFFFF5C8A.toInt())
        ),
        HeroSkin(
            id = "iceya_sakura", heroId = "iceya", name = "樱刃霓虹", subtitle = "幻樱紫夜限定",
            costShards = 240L, accentColor = Color(0xFFFF85D0),
            palette = SkinPalette(0xFFFFB7E5.toInt(), 0xFFFFE3F5.toInt(), 0xFFFF5EC4.toInt(), 0xFF281A3B.toInt(), 0xFFFF85D0.toInt(), 0xFFFFA6E2.toInt())
        ),
        // Lumina skins
        HeroSkin(
            id = "lumina_default", heroId = "lumina", name = "绯红火力", subtitle = "经典双马尾礼装",
            costShards = 0L, accentColor = Color(0xFFFF4D6D),
            palette = SkinPalette(0xFFE62E3D.toInt(), 0xFFFF7A6B.toInt(), 0xFFFFD166.toInt(), 0xFF24222E.toInt(), 0xFFFF9F1C.toInt(), 0xFFFF4D6D.toInt()),
            isDefault = true
        ),
        HeroSkin(
            id = "lumina_cyber", heroId = "lumina", name = "苍穹机娘", subtitle = "极光战术外壳",
            costShards = 180L, accentColor = Color(0xFF38BDF8),
            palette = SkinPalette(0xFF38BDF8.toInt(), 0xFFBAE6FD.toInt(), 0xFF00F0FF.toInt(), 0xFF16243A.toInt(), 0xFF38BDF8.toInt(), 0xFF7DD3FC.toInt())
        ),
        HeroSkin(
            id = "lumina_gold", heroId = "lumina", name = "炽金皇女", subtitle = "皇家鎏金礼装",
            costShards = 260L, accentColor = Color(0xFFFFB830),
            palette = SkinPalette(0xFFFFD166.toInt(), 0xFFFFF3C4.toInt(), 0xFFFF5E5B.toInt(), 0xFF2D1E19.toInt(), 0xFFFFB830.toInt(), 0xFFFFD166.toInt())
        ),
        // Nova skins
        HeroSkin(
            id = "nova_default", heroId = "nova", name = "源流蝶影", subtitle = "经典星蝶魔女",
            costShards = 0L, accentColor = Color(0xFFB366FF),
            palette = SkinPalette(0xFFA855F7.toInt(), 0xFFE9D5FF.toInt(), 0xFF00F0FF.toInt(), 0xFF22143B.toInt(), 0xFFC084FC.toInt(), 0xFFB366FF.toInt()),
            isDefault = true
        ),
        HeroSkin(
            id = "nova_frost", heroId = "nova", name = "永冬星灵", subtitle = "冰晶圣咏长袍",
            costShards = 190L, accentColor = Color(0xFF67E8F9),
            palette = SkinPalette(0xFFCFFAFE.toInt(), 0xFFFFFFFF.toInt(), 0xFF22D3EE.toInt(), 0xFF112A3E.toInt(), 0xFF67E8F9.toInt(), 0xFFA5F3FC.toInt())
        ),
        HeroSkin(
            id = "nova_eclipse", heroId = "nova", name = "蚀月黑莲", subtitle = "终焉暗金法袍",
            costShards = 280L, accentColor = Color(0xFFFF52A2),
            palette = SkinPalette(0xFF2A183B.toInt(), 0xFF7E22CE.toInt(), 0xFFFF2E63.toInt(), 0xFF150D21.toInt(), 0xFFFFB830.toInt(), 0xFFFF2E63.toInt())
        ),
        // Lilith skins
        HeroSkin(
            id = "lilith_default", heroId = "lilith", name = "血月铁壁", subtitle = "经典猩红女武神",
            costShards = 0L, accentColor = Color(0xFFFF2E63),
            palette = SkinPalette(0xFF2D1B2E.toInt(), 0xFF6B2D5C.toInt(), 0xFFFF2E63.toInt(), 0xFF331424.toInt(), 0xFFFF2E63.toInt(), 0xFFFF4D6D.toInt()),
            isDefault = true
        ),
        HeroSkin(
            id = "lilith_valkyrie", heroId = "lilith", name = "白银圣裁", subtitle = "炽天使银甲",
            costShards = 220L, accentColor = Color(0xFFE2E8F0),
            palette = SkinPalette(0xFFF1F5F9.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFB830.toInt(), 0xFF2C354A.toInt(), 0xFFFFD166.toInt(), 0xFFE2E8F0.toInt())
        ),
        HeroSkin(
            id = "lilith_emerald", heroId = "lilith", name = "幽冥翠镰", subtitle = "深渊毒翠涂装",
            costShards = 260L, accentColor = Color(0xFF2EE59D),
            palette = SkinPalette(0xFF134E4A.toInt(), 0xFF2DD4BF.toInt(), 0xFF2EE59D.toInt(), 0xFF102A27.toInt(), 0xFF2EE59D.toInt(), 0xFF5EEAD4.toInt())
        )
    )

    val pets: List<PetSpec> = listOf(
        PetSpec(
            id = "pet_wisp",
            name = "星灵少女·露娜",
            title = "蝶翼提灯灵姬",
            desc = "银蓝双丸子头蝶翼小仙女，发射追踪星尘光弹，并自动吸附更大范围的金币与能量球。",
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
            name = "浮游机娘·零号",
            title = "武装女仆机娘",
            desc = "天蓝短发赛博女仆小机娘，高频激光点射并周期性展开护盾脉冲拦截敌方弹幕。",
            passiveBonus = "每6秒抵挡1次弹幕",
            abilityType = PetAbilityType.INTERCEPT_LASER,
            baseDamage = 18,
            fireInterval = 0.65f,
            unlockCostShards = 150L,
            primaryColor = 0xFF38BDF8.toInt(),
            glowColor = 0xFFFFB830.toInt(),
            accentColor = Color(0xFF38BDF8),
            spriteRes = R.drawable.sprite_pet_drone
        ),
        PetSpec(
            id = "pet_cat",
            name = "暗影猫娘·夜瞳",
            title = "哥特黑猫少女",
            desc = "戴着金色铃铛的哥特小猫娘，高速突袭挥出暗影猫爪撕裂敌人，强化主角暴击率。",
            passiveBonus = "暴击率 +8%",
            abilityType = PetAbilityType.SHADOW_CLAW,
            baseDamage = 26,
            fireInterval = 1.05f,
            unlockCostShards = 220L,
            primaryColor = 0xFFB366FF.toInt(),
            glowColor = 0xFFFF2E63.toInt(),
            accentColor = Color(0xFFB366FF),
            spriteRes = R.drawable.sprite_pet_cat
        ),
        PetSpec(
            id = "pet_dragon",
            name = "绯红龙娘·伊格",
            title = "炎翼幼龙少女",
            desc = "红发龙角的小龙女伴侣，掌中凝聚贯穿炎球焚烧整排敌人，永久提升本局武器攻击力。",
            passiveBonus = "攻击力 +12%",
            abilityType = PetAbilityType.CRIMSON_BREATH,
            baseDamage = 32,
            fireInterval = 1.25f,
            unlockCostShards = 320L,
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
