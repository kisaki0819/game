package com.example.game.engine

import com.example.game.catalog.HeroCatalog
import com.example.game.catalog.HeroSpec
import com.example.game.catalog.InRunShopOffer
import com.example.game.catalog.PetSpec
import com.example.game.catalog.RoguelikeRelic
import com.example.game.catalog.SkillCatalog
import com.example.game.catalog.SkillSpec
import com.example.game.catalog.SpireRandomEvent
import com.example.game.catalog.WeaponInstance
import com.example.game.render.EnemyKind

enum class GameMode(val label: String, val cloudValue: String) {
    CAMPAIGN("尖塔闯关", "CAMPAIGN"),
    ENDLESS("无尽深渊", "ENDLESS"),
    COOP("联机合作", "COOP")
}

enum class GameDifficulty(
    val label: String,
    val desc: String,
    val enemyHpMult: Float,
    val enemyDmgMult: Float,
    val shardMult: Float,
    val luckBonus: Float,
    val accentHex: Int
) {
    NORMAL("普通", "标准尖塔难度", 1.0f, 1.0f, 1.0f, 0f, 0xFF2EE59D.toInt()),
    HARD("困难", "敌方血量+35% 伤害+20% · 魂晶×1.4 幸运+10%", 1.35f, 1.20f, 1.40f, 0.10f, 0xFFFFB830.toInt()),
    NIGHTMARE("噩梦", "敌方血量+80% 伤害+45% · 魂晶×2.0 幸运+22%", 1.80f, 1.45f, 2.00f, 0.22f, 0xFFFF2E63.toInt())
}

enum class RoomRouteKind(
    val label: String,
    val shortTag: String,
    val desc: String,
    val accentHex: Int,
    val floorSummary: String = "",
    val isUnknown: Boolean = false,
    val isBossLair: Boolean = false
) {
    STANDARD(
        label = "常规前哨",
        shortTag = "常规门",
        desc = "标准波次常规怪群 · 均衡金币与随机掉落",
        accentHex = 0xFF00F0FF.toInt(),
        floorSummary = "标准怪群 | 均衡掉落"
    ),
    ELITE_TRIAL(
        label = "精英试炼",
        shortTag = "精英门",
        desc = "下一层全员精英怪！魂晶×2 · 高阶武器与装备掉率大增，通关双宝箱",
        accentHex = 0xFFFF2E63.toInt(),
        floorSummary = "全员精英怪 | 魂晶×2"
    ),
    WORKSHOP(
        label = "星炉工坊",
        shortTag = "工坊门",
        desc = "仅1波工坊守卫 · 进门赠+120金币，通关必出满次星炉(3次)+行商+宝箱",
        accentHex = 0xFFFFB830.toInt(),
        floorSummary = "1波守卫 | 3次星炉+行商"
    ),
    MYSTERY_SHRINE(
        label = "异界奇遇",
        shortTag = "奇遇门",
        desc = "仅1波祭坛守卫 · 通关必出双重奇遇祭坛 + 额外魂晶秘藏",
        accentHex = 0xFFC084FC.toInt(),
        floorSummary = "1波守卫 | 双重奇遇祭坛"
    ),
    TREASURE_VAULT(
        label = "黄金宝库",
        shortTag = "宝库门",
        desc = "仅1波宝库守卫 · 怪物额外掉金，通关出现3座豪华宝箱与金币雨",
        accentHex = 0xFFFFD166.toInt(),
        floorSummary = "1波守卫 | 3座豪华宝箱"
    ),
    OVERLORD_BOSS_LAIR(
        label = "终极首领殿堂",
        shortTag = "♛首领BOSS",
        desc = "唯一通道 · 无杂兵直面终极首领 Boss 决战！击败必掉高阶神兵与海量魂晶",
        accentHex = 0xFFFFD166.toInt(),
        floorSummary = "唯一通道 | 终极首领战",
        isBossLair = true
    ),
    UNKNOWN_FATE(
        label = "未知传送门·宿命裂隙",
        shortTag = "??? 宿命门",
        desc = "通往未知随机房间（全精英试炼 / 星炉工坊 / 黄金宝库 / 双重奇遇 随机揭晓）",
        accentHex = 0xFFA855F7.toInt(),
        floorSummary = "??? 随机揭晓房间",
        isUnknown = true
    ),
    UNKNOWN_FORTUNE(
        label = "未知传送门·星辉盲盒",
        shortTag = "??? 盲盒门",
        desc = "偏高收益的未知房间（35%宝库 / 30%工坊 / 20%奇遇 / 15%精英伏击）",
        accentHex = 0xFF2DD4BF.toInt(),
        floorSummary = "??? 偏高收益随机房",
        isUnknown = true
    ),
    UNKNOWN_ABYSS(
        label = "未知传送门·深渊险境",
        shortTag = "??? 险境门",
        desc = "高风险高回报裂隙（60%全精英试炼并额外赠+45魂晶与双宝箱，40%宝库/奇遇）",
        accentHex = 0xFFFB7185.toInt(),
        floorSummary = "??? 高危高回报裂隙",
        isUnknown = true
    )
}

enum class FloorAffix(
    val label: String,
    val desc: String,
    val accentHex: Int
) {
    NONE("", "", 0xFF94A3B8.toInt()),
    LOW_GRAVITY_MANA("星能潮汐", "全技能与武器蓝量消耗 -25%", 0xFF38BDF8.toInt()),
    ELITE_SURGE("深渊涌动", "精英增援增加 · 魂晶收益 +40%", 0xFFFF2E63.toInt()),
    OVERCLOCK_ARENA("超频战场", "玩家与敌人攻击速度均 +20%", 0xFFFFB830.toInt()),
    GLASS_CANNON("锋刃狂宴", "玩家暴击伤害 +40% · 敌人伤害 +20%", 0xFFE879F9.toInt())
}

data class ActiveBuffIndicator(
    val id: String,
    val label: String,
    val remainingSec: Float,
    val maxSec: Float,
    val accentHex: Int
)

data class ActiveResonanceInfo(
    val category: String,
    val title: String,
    val desc: String,
    val count: Int,
    val accentHex: Int
)

enum class PlayerActionState {
    IDLE,
    RUN,
    DASH,
    ATTACK,
    SKILL
}

data class HeroPoseProfile(
    val idleFrame: Int,
    val runFrame: Int,
    val dashFrame: Int,
    val attackFrame: Int,
    val skill1Frame: Int,
    val skill2Frame: Int
)

object HeroPoseMapper {
    private val legacyDefault = HeroPoseProfile(
        idleFrame = 0, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 3, skill2Frame = 3
    )

    private val profiles: Map<String, HeroPoseProfile> = mapOf(
        // Dynamic splash Frame 0 -> reassigned to DASH / SKILL1; poised upright Frame 1 -> IDLE!
        "iceya_celestial_sakura" to HeroPoseProfile(idleFrame = 1, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 0, skill2Frame = 4),
        "lumina_starlight_idol" to HeroPoseProfile(idleFrame = 1, runFrame = 2, dashFrame = 0, attackFrame = 3, skill1Frame = 0, skill2Frame = 4),
        // Unarmed upright Frame 1 -> IDLE (avoids extra whip/heart clashing with equipped weapon); iconic Frame 0 -> SKILL1!
        "lilith_seraph_rose" to HeroPoseProfile(idleFrame = 1, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 0, skill2Frame = 4),
        // Regal upright Frame 0 -> IDLE; poised casting Frame 1 -> SKILL1; dynamic sprint/lunge Frame 2/3 -> RUN/ATTACK; levitating Frame 4 -> Ultimate SKILL2!
        "iceya_default" to HeroPoseProfile(idleFrame = 0, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 1, skill2Frame = 4),
        "lumina_default" to HeroPoseProfile(idleFrame = 0, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 1, skill2Frame = 4),
        "lilith_default" to HeroPoseProfile(idleFrame = 0, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 1, skill2Frame = 4),
        "nova_default" to HeroPoseProfile(idleFrame = 0, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 1, skill2Frame = 4),
        "iceya_crimson" to HeroPoseProfile(idleFrame = 0, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 1, skill2Frame = 4),
        "iceya_sakura" to HeroPoseProfile(idleFrame = 0, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 1, skill2Frame = 4),
        "lumina_cyber" to HeroPoseProfile(idleFrame = 0, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 1, skill2Frame = 4),
        "lumina_gold" to HeroPoseProfile(idleFrame = 0, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 1, skill2Frame = 4),
        "nova_frost" to HeroPoseProfile(idleFrame = 0, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 1, skill2Frame = 4),
        "nova_eclipse" to HeroPoseProfile(idleFrame = 0, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 1, skill2Frame = 4),
        "lilith_valkyrie" to HeroPoseProfile(idleFrame = 0, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 1, skill2Frame = 4),
        "lilith_emerald" to HeroPoseProfile(idleFrame = 0, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 1, skill2Frame = 4),
        "iceya_frost_empress" to HeroPoseProfile(idleFrame = 0, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 1, skill2Frame = 4),
        "lumina_solar_seraph" to HeroPoseProfile(idleFrame = 0, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 1, skill2Frame = 4),
        "nova_aurora_saint" to HeroPoseProfile(idleFrame = 0, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 1, skill2Frame = 4),
        "nova_celestial_sovereign" to HeroPoseProfile(idleFrame = 0, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 1, skill2Frame = 4),
        "lilith_crimson_empress" to HeroPoseProfile(idleFrame = 0, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 1, skill2Frame = 4),
        "iceya_cyber_ronin" to HeroPoseProfile(idleFrame = 0, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 1, skill2Frame = 4),
        "lumina_phantom_rose" to HeroPoseProfile(idleFrame = 0, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 1, skill2Frame = 4),
        "nova_dream_witch" to HeroPoseProfile(idleFrame = 0, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 1, skill2Frame = 4),
        "lilith_abyss_bride" to HeroPoseProfile(idleFrame = 0, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 1, skill2Frame = 4),
        "kuroha_default" to HeroPoseProfile(idleFrame = 0, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 1, skill2Frame = 4),
        "kuroha_neon_fox" to HeroPoseProfile(idleFrame = 0, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 1, skill2Frame = 4),
        "kuroha_thunder_empress" to HeroPoseProfile(idleFrame = 0, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 1, skill2Frame = 4),
        "seraphina_default" to HeroPoseProfile(idleFrame = 0, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 1, skill2Frame = 4),
        "seraphina_star_choir" to HeroPoseProfile(idleFrame = 0, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 1, skill2Frame = 4),
        "seraphina_dawn_valkyrie" to HeroPoseProfile(idleFrame = 0, runFrame = 2, dashFrame = 2, attackFrame = 3, skill1Frame = 1, skill2Frame = 4)
    )

    fun profileFor(skinId: String): HeroPoseProfile = profiles[skinId] ?: legacyDefault

    fun resolveFrameIndex(
        skinId: String,
        actionState: PlayerActionState,
        isUltimateSkill: Boolean = false
    ): Int {
        val p = profileFor(skinId)
        return when (actionState) {
            PlayerActionState.IDLE -> p.idleFrame
            PlayerActionState.RUN -> p.runFrame
            PlayerActionState.DASH -> p.dashFrame
            PlayerActionState.ATTACK -> p.attackFrame
            PlayerActionState.SKILL -> if (isUltimateSkill) p.skill2Frame else p.skill1Frame
        }
    }
}

data class AfterimageGhost(
    val x: Float,
    val y: Float,
    val facingLeft: Boolean,
    val poseIndex: Int,
    val colorHex: Int,
    var life: Float,
    val maxLife: Float
)

enum class MapLayoutKind(val label: String) {
    FOUR_PILLARS("四柱殿堂"),
    CROSS_FORTRESS("十字要塞"),
    TWIN_CORRIDORS("双廊回廊"),
    DIAMOND_ARENA("菱形角斗场"),
    MAZE_BLOCKS("残垣迷阵"),
    BRIDGE_CHAMBER("星桥大厅"),
    RING_SANCTUM("环状祭坛")
}

enum class HazardTileKind { LAVA, FROST, BOOST }

data class FloorHazardZone(
    val x: Float,
    val y: Float,
    val radius: Float,
    val kind: HazardTileKind,
    var lifeTimer: Float = -1f
)

data class MetaBonuses(
    val atkMultiplier: Float = 1f,
    val bonusMaxHp: Int = 0,
    val bonusMaxShield: Int = 0,
    val bonusCritRate: Float = 0f,
    val bonusCritDamage: Float = 0f,
    val fireRateMult: Float = 1f,
    val moveSpeedMult: Float = 1f,
    val energyRegenMult: Float = 1f,
    val skillCdrMult: Float = 1f,
    val shardBonusMult: Float = 1f,
    val luckBonus: Float = 0f,
    val maxBagSlots: Int = 3,
    val gearVampOnKill: Int = 0,
    val activeSetFourPieceIds: Set<String> = emptySet(),
    val activeSetSummaries: List<String> = emptyList(),
    val bonusMaxEnergy: Int = 0,
    val bonusDamageReduction: Float = 0f,
    val bonusSkillDamagePct: Float = 0f,
    val critOverflowConvertBonus: Float = 0f,
    val forgeMasteryStepBonus: Float = 0f,
    val bonusExecuteDamage: Float = 0f,
    val bonusDashCdr: Float = 0f,
    val bonusShieldBreakInvuln: Float = 0f,
    val bonusBossDmgPct: Float = 0f,
    val bonusElementalDmgPct: Float = 0f,
    val bonusGoldGainPct: Float = 0f,
    val bonusShieldRegenPct: Float = 0f
)

data class ObstacleRect(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val destructible: Boolean = false,
    val isCrystalWall: Boolean = false,
    var lifeTimer: Float = -1f
)

enum class ProjectileMotionKind {
    LINEAR,
    HOMING,
    SINE_WAVE,
    BOOMERANG,
    LOB_ARC,
    TERRAIN_CRYSTAL,
    SPIRAL_CURVE,
    STUTTER_HOMING,
    ENEMY_BOOMERANG,
    SPLIT_BURST,
    WALL_BOUNCE
}

enum class BulletVisualKind {
    // Player projectiles (34 distinct pixel models)
    PLASMA_BOLT,
    REVOLVER_SLUG,
    NEEDLE_BURST,
    TWIN_HELIX_DART,
    KUNAI_BLADE,
    SHURIKEN_STAR,
    SAKURA_FAN_NEEDLE,
    SWORD_WAVE,
    CROSS_SLASH_X,
    FLAME_CRESCENT,
    FROST_PETAL_WAVE,
    REAPER_SCYTHE_DISC,
    SUPREME_PRISM_BLADE,
    CRYSTAL_ARROW,
    BROADHEAD_BOLT,
    BUCKSHOT_PELLET,
    NEON_CHAKRAM,
    SOLAR_SAW_WHEEL,
    MORTAR_SHELL,
    METEOR_COMET,
    ARCANE_STAR,
    RUNE_SIGIL_HEX,
    LIGHTNING_SPEAR,
    SPIRIT_LANTERN_FLAME,
    VOID_SINGULARITY_CORE,
    CELESTIAL_GLYPH_RING,
    RAIL_LANCE,
    HARP_NOTE_LANCE,
    PRISM_DIAMOND_BEAM,
    SNIPER_AP_NEEDLE,
    CRYSTAL_ORB,
    SHOCKWAVE_FIST_HAMMER,
    HOMING_MISSILE,
    SUPREME_SOLAR_FLARE,
    // Enemy & Boss projectiles (8 distinct pixel models)
    ENEMY_SLIME_GLOB,
    ENEMY_VENOM_NEEDLE,
    ENEMY_BONE_ARROW,
    ENEMY_FIRE_BOMB,
    ENEMY_FROST_SHARD,
    ENEMY_HEX_SKULL,
    BOSS_CRIMSON_BLADE,
    BOSS_VOID_STAR
}

data class AimRaySpec(
    val angleRad: Float,
    val length: Float,
    val wavePhase: Float = 0f,
    val waveAmplitude: Float = 0f,
    val isBoomerang: Boolean = false,
    val isHoming: Boolean = false,
    val isChanceGhost: Boolean = false,
    val isBonusSecondary: Boolean = false,
    val bounces: Int = 0
)

data class AimLobTargetSpec(
    val targetX: Float,
    val targetY: Float,
    val blastRadius: Float,
    val isTerrainShaper: Boolean,
    val isChanceGhost: Boolean = false
)

data class AimTrajectoryPlan(
    val trajectory: com.example.game.catalog.WeaponTrajectory,
    val mainCount: Int,
    val guaranteedCount: Int,
    val hasChanceGhostShot: Boolean,
    val effectiveRange: Float,
    val effectiveSpreadRad: Float,
    val meleeArcRadius: Float,
    val meleeIs360: Boolean,
    val mainRays: List<AimRaySpec>,
    val secondaryRays: List<AimRaySpec>,
    val chanceGhostRays: List<AimRaySpec>,
    val lobTargets: List<AimLobTargetSpec>,
    val chanceGhostLobTargets: List<AimLobTargetSpec>
)

enum class SkillFxTheme {
    ICE_BLADE,
    FIRE_NOVA,
    THUNDER_STORM,
    VOID_SINGULARITY,
    BLOOD_MOON,
    STARLIGHT_MATRIX,
    BULLET_OVERDRIVE,
    TIME_FRACTURE
}

data class SkillCastRingFx(
    val x: Float,
    val y: Float,
    val maxRadius: Float,
    val primaryColorHex: Int,
    val secondaryColorHex: Int,
    val theme: SkillFxTheme,
    val isUltimate: Boolean,
    var life: Float,
    val maxLife: Float
)

data class UltimateCutInFx(
    val skillName: String,
    val accentColorHex: Int,
    val theme: SkillFxTheme,
    var life: Float,
    val maxLife: Float
)

enum class SignatureSpecialTag {
    NONE,
    LUMINA_OVERHEAT_FINISHER,
    NOVA_STAR_MARK,
    LILITH_BOOMERANG_SCYTHE,
    KUROHA_THUNDER_KUNAI,
    SERAPHINA_HOLY_LIGHT,
    SERAPHINA_HOLY_CHARGED
}

data class Projectile(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val radius: Float,
    val damage: Int,
    val fromPlayer: Boolean,
    val colorHex: Int,
    var life: Float,
    val maxLife: Float = life,
    val piercing: Boolean = false,
    val homing: Boolean = false,
    val frost: Boolean = false,
    val ignite: Boolean = false,
    val chainLightning: Boolean = false,
    val crit: Boolean = false,
    val vampiric: Boolean = false,
    val executioner: Boolean = false,
    val isLaser: Boolean = false,
    val motionKind: ProjectileMotionKind = ProjectileMotionKind.LINEAR,
    val startX: Float = x,
    val startY: Float = y,
    val targetX: Float = x,
    val targetY: Float = y,
    val wavePhase: Float = 0f,
    val waveAmplitude: Float = 0f,
    val explosionRadius: Float = 0f,
    val hitIds: MutableSet<Int> = HashSet(),
    val visualKind: BulletVisualKind = if (fromPlayer) BulletVisualKind.PLASMA_BOLT else BulletVisualKind.ENEMY_HEX_SKULL,
    val curveRate: Float = 0f,
    val stutterDelay: Float = 0f,
    var stutterTriggered: Boolean = false,
    val splitAtAge: Float = 0f,
    val splitCount: Int = 0,
    var splitTriggered: Boolean = false,
    val burstSpeed: Float = 0f,
    var bouncesRemaining: Int = 0,
    val overcritTier: Int = 0,
    val signatureTag: SignatureSpecialTag = SignatureSpecialTag.NONE,
    val accentColorHex: Int = 0xFFFFFFFF.toInt()
)

enum class BossTelegraphKind {
    CIRCLE_BLAST,
    LASER_BEAM,
    CHARGE_LANE,
    RING_SHOCKWAVE,
    DELAYED_MINE
}

data class BossTelegraph(
    val id: Int,
    val kind: BossTelegraphKind,
    val x: Float,
    val y: Float,
    val endX: Float = x,
    val endY: Float = y,
    val radius: Float,
    val colorHex: Int,
    var timer: Float,
    val maxTimer: Float,
    val damage: Int,
    val ownerEnemyId: Int = -1,
    val innerRadius: Float = 0f,
    val spawnHazardOnDetonate: HazardTileKind? = null
)

data class SlashArc(
    val x: Float,
    val y: Float,
    val angle: Float,
    val radius: Float,
    val colorHex: Int,
    var life: Float,
    val maxLife: Float,
    val styleTag: Int = 0
)

data class HitImpactFx(
    val x: Float,
    val y: Float,
    val angle: Float,
    val radius: Float,
    val colorHex: Int,
    val isCrit: Boolean,
    var life: Float,
    val maxLife: Float
)

data class MuzzleFlashFx(
    val x: Float,
    val y: Float,
    val angle: Float,
    val size: Float,
    val colorHex: Int,
    var life: Float,
    val maxLife: Float
)

data class FloorDecal(
    val x: Float,
    val y: Float,
    val radius: Float,
    val colorHex: Int,
    var life: Float,
    val maxLife: Float
)

data class LightningBoltFx(
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
    val colorHex: Int,
    var life: Float
)

data class ParticleFx(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val size: Float,
    val colorHex: Int,
    var life: Float,
    val maxLife: Float,
    val isStreak: Boolean = false,
    val drag: Float = 2.8f
)

data class FloatingText(
    var x: Float,
    var y: Float,
    var vx: Float = 0f,
    var vy: Float = -68f,
    val text: String,
    val colorHex: Int,
    val isCrit: Boolean,
    var life: Float,
    val maxLife: Float = life
)

enum class PickupKind { GOLD, ENERGY, HEAL, SHARD }

data class PickupItem(
    val id: Int,
    var x: Float,
    var y: Float,
    val kind: PickupKind,
    val amount: Int
)

data class GroundWeaponDrop(
    val id: Int,
    val x: Float,
    val y: Float,
    val weapon: WeaponInstance,
    val spawnX: Float = x,
    val spawnY: Float = y,
    var popTimer: Float = 0f,
    val popDuration: Float = 0f
)

data class GroundEquipmentDrop(
    val id: Int,
    val x: Float,
    val y: Float,
    val equipment: com.example.game.catalog.EquipmentItem
)

data class GroundSkillBookDrop(
    val id: Int,
    val x: Float,
    val y: Float,
    val skill: SkillSpec
)

enum class BossTier {
    NONE,
    ELITE_BOSS,
    OVERLORD_BOSS
}

data class EnemyEntity(
    val id: Int,
    val kind: EnemyKind,
    var x: Float,
    var y: Float,
    var knockVx: Float = 0f,
    var knockVy: Float = 0f,
    var chargeVx: Float = 0f,
    var chargeVy: Float = 0f,
    var chargeDamage: Int = 0,
    val radius: Float,
    var hp: Int,
    val maxHp: Int,
    val speed: Float,
    val contactDamage: Int,
    val scoreValue: Int,
    val isBoss: Boolean = false,
    val isElite: Boolean = false,
    val bossTier: BossTier = BossTier.NONE,
    var attackTimer: Float = 1.2f,
    var patternPhase: Int = 0,
    var bossPhase: Int = 1,
    var shieldHp: Int = 0,
    var maxShieldHp: Int = 0,
    var invulnTimer: Float = 0f,
    var facingAngle: Float = 0f,
    var slowTimer: Float = 0f,
    var burnTimer: Float = 0f,
    var burnTickTimer: Float = 0f,
    var hitFlashTimer: Float = 0f,
    var hitSquashTimer: Float = 0f,
    var specialTimer: Float = 1.8f,
    var dashBurstTimer: Float = 0f,
    var strafeSign: Float = 1f,
    var stuckTimer: Float = 0f,
    var lastNavX: Float = x,
    var lastNavY: Float = y,
    var navSign: Float = 1f,
    var vulnerableTimer: Float = 0f,
    var vulnerablePct: Float = 0f,
    var starMarks: Int = 0,
    var thunderMarks: Int = 0,
    var venomTimer: Float = 0f,
    var venomTickTimer: Float = 0f
)

data class PetRuntime(
    val spec: PetSpec,
    var x: Float,
    var y: Float,
    var attackTimer: Float = 0.5f,
    var interceptShieldTimer: Float = 0f,
    val level: Int = 1,
    val skinId: String = ""
)

data class RemoteTeammateRender(
    val uid: String,
    val heroId: String,
    val skinId: String,
    val x: Float,
    val y: Float,
    val aimAngle: Float,
    val hp: Int,
    val maxHp: Int,
    val firing: Boolean,
    val alive: Boolean
)

data class InteractiveProp(
    val id: String,
    val kind: String, // "chest", "shrine", "anvil", "merchant", "portal"
    val label: String,
    val x: Float,
    val y: Float,
    var used: Boolean = false,
    var remainingUses: Int = -1,
    val maxUses: Int = -1,
    val routeKind: RoomRouteKind? = null,
    val subtitle: String = "",
    val detailDesc: String = "",
    val isBossPortal: Boolean = false
)

data class RunSummary(
    val mode: GameMode,
    val victory: Boolean,
    val floorReached: Int,
    val score: Long,
    val kills: Long,
    val shardsEarned: Long,
    val synthesesPerformed: Int,
    val heroId: String,
    val skinId: String,
    val equipmentObtained: List<com.example.game.catalog.EquipmentItem> = emptyList(),
    val maxCombo: Int = 0,
    val weaponSummaries: List<String> = emptyList(),
    val unlockedBookNames: List<String> = emptyList(),
    val difficultyLabel: String = "普通"
)

data class HudSnapshot(
    val hp: Int = 100,
    val maxHp: Int = 100,
    val shield: Int = 60,
    val maxShield: Int = 60,
    val energy: Int = 180,
    val maxEnergy: Int = 180,
    val floor: Int = 1,
    val wave: Int = 1,
    val totalWaves: Int = 2,
    val biomeName: String = "霓虹废墟",
    val kills: Int = 0,
    val gold: Int = 0,
    val runShards: Int = 0,
    val comboCount: Int = 0,
    val comboTimerRatio: Float = 0f,
    val weapons: List<WeaponInstance> = emptyList(),
    val activeWeaponIndex: Int = 0,
    val maxBagSlots: Int = 1,
    val permanentBagSlots: Int = 1,
    val tempBagSlots: Int = 0,
    val isOverlordRelicChoice: Boolean = false,
    val reviveWardCharges: Int = 0,
    val skillCooldownRemaining: Float = 0f,
    val skillCooldownTotal: Float = 4.5f,
    val skill2CooldownRemaining: Float = 0f,
    val skill2CooldownTotal: Float = 9.5f,
    val dashCooldownRemaining: Float = 0f,
    val dashCooldownTotal: Float = 4.2f,
    val bossName: String? = null,
    val bossTier: BossTier = BossTier.NONE,
    val bossHp: Int = 0,
    val bossMaxHp: Int = 1,
    val bossPhase: Int = 1,
    val bossShieldHp: Int = 0,
    val bossMaxShieldHp: Int = 1,
    val bossInvulnerable: Boolean = false,
    val chargeRatio: Float = 0f,
    val nearbyPrompt: String? = null,
    val nearbyWeaponDrop: GroundWeaponDrop? = null,
    val nearbySkillBookDrop: GroundSkillBookDrop? = null,
    val nearbyPortal: InteractiveProp? = null,
    val pendingNextRoute: RoomRouteKind = RoomRouteKind.STANDARD,
    val activeEvent: SpireRandomEvent? = null,
    val relicChoices: List<RoguelikeRelic> = emptyList(),
    val relicsOwned: List<RoguelikeRelic> = emptyList(),
    val bannerMessage: String? = null,
    val isPaused: Boolean = false,
    val runSummary: RunSummary? = null,
    val fps: Int = 120,
    val hero: HeroSpec = HeroCatalog.heroes.first(),
    val teammateCount: Int = 0,
    val equippedSkill1: SkillSpec = SkillCatalog.defaultSkill1ForHero("iceya"),
    val equippedSkill2: SkillSpec = SkillCatalog.defaultSkill2ForHero("iceya"),
    val pendingSkillBook: SkillSpec? = null,
    val merchantOffers: List<InRunShopOffer> = emptyList(),
    val merchantRefreshCost: Int = 35,
    val atkMultiplier: Float = 1f,
    val critRate: Float = 0.1f,
    val critDamageMult: Float = 1.65f,
    val fireRateMult: Float = 1f,
    val moveSpeedMult: Float = 1f,
    val skillCdrReduction: Float = 0f,
    val petSpec: PetSpec = HeroCatalog.pets.first(),
    val petLevel: Int = 1,
    val petSkinId: String = "",
    val merchantRefreshRemaining: Int = 3,
    val anvilUsesRemaining: Int = 0,
    val anvilUsesMax: Int = 0,
    val merchantVariant: Int = 0,
    val activeBuffTimers: List<ActiveBuffIndicator> = emptyList(),
    val currentRoomRoute: RoomRouteKind = RoomRouteKind.STANDARD,
    val floorAffix: FloorAffix = FloorAffix.NONE,
    val difficulty: GameDifficulty = GameDifficulty.NORMAL,
    val maxCombo: Int = 0,
    val pendingAwakeningOptions: List<com.example.game.catalog.SignatureAwakeningOption> = emptyList(),
    val relicRerollCost: Int = 90,
    val relicRerollAvailable: Boolean = true,
    val activeResonances: List<ActiveResonanceInfo> = emptyList(),
    val activeSetSummaries: List<String> = emptyList(),
    val critOverflowPct: Float = 0f,
    val critOverflowCritDmgBonus: Float = 0f,
    val forgeMasteryStepBonus: Float = 0f
)

data class OffscreenWorldTarget(
    val x: Float,
    val y: Float,
    val colorHex: Int,
    val label: String = ""
)

data class OffscreenIndicator(
    val screenX: Float,
    val screenY: Float,
    val angleRad: Float,
    val colorHex: Int,
    val label: String = ""
)

/**
 * Pure-Kotlin geometry helper computing screen-edge clamped directional indicators
 * only for world targets located strictly outside the visible camera viewport.
 */
fun computeOffscreenIndicators(
    worldTargets: List<OffscreenWorldTarget>,
    camX: Float,
    camY: Float,
    screenW: Float,
    screenH: Float,
    marginPx: Float = 44f
): List<OffscreenIndicator> {
    if (screenW <= 1f || screenH <= 1f || worldTargets.isEmpty()) return emptyList()
    val halfW = screenW * 0.5f
    val halfH = screenH * 0.5f
    val minX = marginPx.coerceAtMost(halfW - 1f)
    val maxX = (screenW - marginPx).coerceAtLeast(halfW + 1f)
    val minY = (marginPx + 24f).coerceAtMost(halfH - 1f) // clear top HUD bar
    val maxY = (screenH - marginPx).coerceAtLeast(halfH + 1f)
    val out = ArrayList<OffscreenIndicator>()
    for (t in worldTargets) {
        val sx = halfW + (t.x - camX)
        val sy = halfH + (t.y - camY)
        if (sx in 0f..screenW && sy in 0f..screenH) continue
        val dx = sx - halfW
        val dy = sy - halfH
        val angle = kotlin.math.atan2(dy, dx)
        val scaleX = if (kotlin.math.abs(dx) > 0.001f) {
            (if (dx > 0f) (maxX - halfW) else (minX - halfW)) / dx
        } else Float.POSITIVE_INFINITY
        val scaleY = if (kotlin.math.abs(dy) > 0.001f) {
            (if (dy > 0f) (maxY - halfH) else (minY - halfH)) / dy
        } else Float.POSITIVE_INFINITY
        val s = kotlin.math.min(scaleX, scaleY).coerceAtLeast(0f)
        out.add(
            OffscreenIndicator(
                screenX = (halfW + dx * s).coerceIn(minX, maxX),
                screenY = (halfH + dy * s).coerceIn(minY, maxY),
                angleRad = angle,
                colorHex = t.colorHex,
                label = t.label
            )
        )
    }
    return out
}

