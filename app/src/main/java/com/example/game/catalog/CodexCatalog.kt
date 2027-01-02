package com.example.game.catalog

import androidx.compose.ui.graphics.Color
import com.example.game.render.EnemyKind

enum class MonsterTier(val label: String, val color: Color) {
    NORMAL("普通", Color(0xFF94A3B8)),
    ELITE("精英", Color(0xFFC084FC)),
    OVERLORD("首领", Color(0xFFFFB830))
}

data class MonsterCodexEntry(
    val kind: EnemyKind,
    val name: String,
    val tier: MonsterTier,
    val trait: String,
    val attackDesc: String,
    val firstFloorHint: String
)

data class WeaponTreeNode(
    val template: WeaponTemplate,
    val tierRow: Int, // 0 = SUPREME (top) ... 5 = COMMON (bottom)
    val colNorm: Float // 0f..1f horizontal position inside inverted-tree canvas
)

data class WeaponTreeEdge(
    val fromWeaponId: String,
    val toWeaponId: String
)

data class WeaponTreeLayout(
    val family: WeaponType,
    val nodes: List<WeaponTreeNode>,
    val edges: List<WeaponTreeEdge>
)

/**
 * Complete out-of-run Codex catalog for all 38 EnemyKinds and the 6 inverted-tree
 * weapon crafting graphs (SUPREME at top row 0 -> COMMON at bottom row 5).
 */
object CodexCatalog {
    val monsters: List<MonsterCodexEntry> = listOf(
        // Normal monsters (19)
        MonsterCodexEntry(EnemyKind.CYBER_DRONE, "巡航无人机", MonsterTier.NORMAL, "轻型浮游单位", "单发激光点射，成群骚扰", "F1+"),
        MonsterCodexEntry(EnemyKind.SPIRE_CULTIST, "尖塔侍僧", MonsterTier.NORMAL, "法术信徒", "扇形发射紫红暗能弹幕", "F1+"),
        MonsterCodexEntry(EnemyKind.CRIMSON_SLIME, "猩红史莱姆", MonsterTier.NORMAL, "低阶魔物", "短距扑击并向四周溅射血滴", "F1+"),
        MonsterCodexEntry(EnemyKind.RAIL_SNIPER, "磁轨狙击兵", MonsterTier.NORMAL, "远程狙击", "红色激光锁定后高速贯穿射击", "F1+"),
        MonsterCodexEntry(EnemyKind.VOID_KNIGHT, "虚空卫士", MonsterTier.NORMAL, "近战盾卫", "稳步逼近并释放弧形剑压", "F2+"),
        MonsterCodexEntry(EnemyKind.FROST_ELEMENTAL, "霜晶元素", MonsterTier.NORMAL, "寒冰灵体", "播撒附带减速效果的霜蓝冰弹", "F2+"),
        MonsterCodexEntry(EnemyKind.VENOM_SPIDER, "剧毒织蛛", MonsterTier.NORMAL, "敏捷虫魔", "快速游走并在落点留存毒雾区域", "F2+"),
        MonsterCodexEntry(EnemyKind.MECHA_TURRET, "自律炮台", MonsterTier.NORMAL, "定点堡垒", "固定位置发射节奏型交叉火力", "F2+"),
        MonsterCodexEntry(EnemyKind.SHADOW_ASSASSIN, "影刃刺客", MonsterTier.NORMAL, "高速突袭", "高速切入并挥出三连暗影飞刃", "F3+"),
        MonsterCodexEntry(EnemyKind.GOBLIN_BOMBER, "爆裂炸弹魔", MonsterTier.NORMAL, "范围爆破", "抛投越障炸弹并引爆火焰区域", "F3+"),
        MonsterCodexEntry(EnemyKind.ABYSS_NECROMANCER, "深渊术师", MonsterTier.NORMAL, "召唤施法", "召唤辅助魔物并释放追踪暗球", "F3+"),
        MonsterCodexEntry(EnemyKind.SHIELD_JUGGERNAUT, "重盾铁卫", MonsterTier.NORMAL, "重装前排", "正面高耐久并震荡释放扇形弹波", "F3+"),
        MonsterCodexEntry(EnemyKind.MAGMA_GEOMANCER, "熔岩地术士", MonsterTier.NORMAL, "区域制造", "在地面制造灼烧熔岩带限制走位", "F3+"),
        MonsterCodexEntry(EnemyKind.FROST_WEAVER, "织霜术娘", MonsterTier.NORMAL, "区域制造", "编织寒冰阵域并齐射棱形冰刺", "F3+"),
        MonsterCodexEntry(EnemyKind.TENTACLE_HORROR, "触须幼体", MonsterTier.NORMAL, "低阶异形", "蜿蜒逼近释放扭曲波浪毒弹", "F1+"),
        MonsterCodexEntry(EnemyKind.CRYSTAL_MIMIC, "晶簇拟态怪", MonsterTier.NORMAL, "高赏魔物", "高速闪转，击败掉落较多金币与装备", "F2+"),
        MonsterCodexEntry(EnemyKind.PLASMA_JELLYFISH, "等离子水母", MonsterTier.NORMAL, "漂浮电灵", "周期释放环形扩散电流弹幕", "F2+"),
        MonsterCodexEntry(EnemyKind.CLOCKWORK_SCARAB, "发条甲虫", MonsterTier.NORMAL, "高速冲锋", "直线冲撞并在沿途撒下追踪火星", "F2+"),
        MonsterCodexEntry(EnemyKind.PHANTOM_LANTERN, "幽影灯灵", MonsterTier.NORMAL, "诡道游灵", "释放螺旋曲轨鬼火弹扰乱走位", "F3+"),

        // Elite Bosses (12 + 3 former Boss-tier promoted to Elite)
        MonsterCodexEntry(EnemyKind.ELITE_VALKYRIE, "霓虹女武神", MonsterTier.ELITE, "高速精英", "交叉光刃冲刺与旋转星辉弹环", "精英门 / F4+"),
        MonsterCodexEntry(EnemyKind.BOSS_OVERLORD, "星界统领", MonsterTier.ELITE, "旧王级精英", "高频螺旋星弹与定向激光扫射", "精英门 / F5+"),
        MonsterCodexEntry(EnemyKind.BOSS_CRIMSON_EMPRESS, "绯红女皇", MonsterTier.ELITE, "旧王级精英", "猩红玫瑰绽放弹幕与扇形血刃", "精英门 / F5+"),
        MonsterCodexEntry(EnemyKind.BOSS_VOID_ARCHITECT, "虚空架构师", MonsterTier.ELITE, "旧王级精英", "晶格激光阵与追踪虚空裂隙球", "精英门 / F5+"),
        MonsterCodexEntry(EnemyKind.ELITE_LEGACY_VOID_KNIGHT, "暗虚圣骑·旧影", MonsterTier.ELITE, "典藏精英", "重型剑波连斩与环形暗影震荡", "精英门 / F4+"),
        MonsterCodexEntry(EnemyKind.ELITE_LEGACY_FROST_LORD, "永冻领主·旧影", MonsterTier.ELITE, "典藏精英", "极寒漩涡冰环与多向冰枪齐射", "精英门 / F4+"),
        MonsterCodexEntry(EnemyKind.ELITE_LEGACY_MECHA_TITAN, "机甲泰坦·旧影", MonsterTier.ELITE, "典藏精英", "全弹齐发榴弹雨与横扫光束", "精英门 / F4+"),
        MonsterCodexEntry(EnemyKind.ELITE_LEGACY_SHADOW_REAPER, "幽冥死神·旧影", MonsterTier.ELITE, "典藏精英", "瞬移血镰双斩与回旋收割刃", "精英门 / F4+"),
        MonsterCodexEntry(EnemyKind.ELITE_LEGACY_ABYSS_LICH, "深渊巫妖·旧影", MonsterTier.ELITE, "典藏精英", "召唤亡灵弹阵与交错紫雷法阵", "精英门 / F4+"),
        MonsterCodexEntry(EnemyKind.ELITE_LEGACY_IRON_JUGGERNAUT, "钢铁巨像·旧影", MonsterTier.ELITE, "典藏精英", "重装冲撞与八向震地岩裂弹", "精英门 / F4+"),
        MonsterCodexEntry(EnemyKind.ELITE_VENOM_MATRIARCH, "翡翠蛛后", MonsterTier.ELITE, "新锐精英", "大范围剧毒沼泽与扩散毒丝网", "精英门 / F4+"),
        MonsterCodexEntry(EnemyKind.ELITE_SOLAR_INQUISITOR, "曜阳审判官", MonsterTier.ELITE, "新锐精英", "十字炽焰射线与追踪光球连射", "精英门 / F5+"),
        MonsterCodexEntry(EnemyKind.ELITE_STORM_VALKYRIE, "雷暴女武神", MonsterTier.ELITE, "新锐精英", "高速瞬闪折线雷刃与闪电风暴", "精英门 / F5+"),
        MonsterCodexEntry(EnemyKind.ELITE_CRYSTAL_DUCHESS, "棱镜公爵夫人", MonsterTier.ELITE, "新锐精英", "折射棱镜弹幕与环形晶壁封锁", "精英门 / F4+"),
        MonsterCodexEntry(EnemyKind.ELITE_BLOOD_ALCHEMIST, "绯血炼金师", MonsterTier.ELITE, "新锐精英", "投掷沸血药瓶制造连环爆燃区", "精英门 / F4+"),

        // Sovereign Overlord Bosses (4)
        MonsterCodexEntry(EnemyKind.OVERLORD_SERAPH_AURELIA, "炽穹圣冕·奥瑞莉亚", MonsterTier.OVERLORD, "终极首领", "多阶段圣光羽轮、交叉审判光矛与天罚光雨", "闯关 F8 / 无尽 F10+"),
        MonsterCodexEntry(EnemyKind.OVERLORD_ABYSS_SELENE, "永夜血皇·塞勒涅", MonsterTier.OVERLORD, "终极首领", "血月蚀环、瞬移双镰斩与追踪绯蝶弹幕", "闯关 F8 / 无尽 F10+"),
        MonsterCodexEntry(EnemyKind.OVERLORD_ASTRAL_CHRONOS, "星时律主·克洛诺斯", MonsterTier.OVERLORD, "终极首领", "时计指针射线、空间折返弹幕与星轨奇点", "闯关 F8 / 无尽 F10+"),
        MonsterCodexEntry(EnemyKind.OVERLORD_PHANTOM_NYX, "幻夜星姬·妮克斯", MonsterTier.OVERLORD, "终极首领", "幻影分身围攻、双螺旋霓虹弹幕与幕夜陨雷", "闯关 F8 / 无尽 F10+")
    )

    private val entryByKind: Map<EnemyKind, MonsterCodexEntry> = monsters.associateBy { it.kind }

    fun monsterEntry(kind: EnemyKind): MonsterCodexEntry? = entryByKind[kind]

    fun totalWeaponCount(): Int = WeaponCatalog.templates.size
    fun totalMonsterCount(): Int = EnemyKind.entries.size

    /**
     * Inverted tree layout for a weapon family:
     * Row 0 (top): 2 SUPREME
     * Row 1: 3 MYTHIC
     * Row 2: 3 LEGENDARY
     * Row 3: 3 EPIC
     * Row 4: 4 RARE
     * Row 5 (bottom): 5 COMMON
     */
    fun buildWeaponTree(family: WeaponType): WeaponTreeLayout {
        val familyWeapons = WeaponCatalog.templatesByFamily(family)
        val rows = listOf(
            WeaponRarity.SUPREME,
            WeaponRarity.MYTHIC,
            WeaponRarity.LEGENDARY,
            WeaponRarity.EPIC,
            WeaponRarity.RARE,
            WeaponRarity.COMMON
        )
        val nodes = mutableListOf<WeaponTreeNode>()
        val nodeIds = familyWeapons.map { it.id }.toSet()
        rows.forEachIndexed { rowIdx, rarity ->
            val inRow = familyWeapons.filter { it.baseRarity == rarity }
            val count = inRow.size
            inRow.forEachIndexed { i, tpl ->
                val colNorm = when (count) {
                    1 -> 0.50f
                    2 -> if (i == 0) 0.30f else 0.70f
                    3 -> listOf(0.20f, 0.50f, 0.80f)[i]
                    4 -> listOf(0.14f, 0.38f, 0.62f, 0.86f)[i]
                    else -> if (count <= 1) 0.5f else 0.10f + 0.80f * i / (count - 1)
                }
                nodes.add(WeaponTreeNode(template = tpl, tierRow = rowIdx, colNorm = colNorm))
            }
        }
        val edges = WeaponCatalog.recipes
            .filter { it.resultWeaponId in nodeIds }
            .flatMap { recipe ->
                listOf(
                    WeaponTreeEdge(fromWeaponId = recipe.ingredientA, toWeaponId = recipe.resultWeaponId),
                    WeaponTreeEdge(fromWeaponId = recipe.ingredientB, toWeaponId = recipe.resultWeaponId)
                )
            }
            .distinct()
        return WeaponTreeLayout(family = family, nodes = nodes, edges = edges)
    }
}
