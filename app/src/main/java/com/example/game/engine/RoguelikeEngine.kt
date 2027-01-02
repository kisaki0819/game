package com.example.game.engine

import androidx.compose.ui.graphics.toArgb
import com.example.data.SavedRunState
import com.example.data.SavedWeaponRecord
import com.example.game.audio.CombatFeedbackListener
import com.example.game.catalog.BiomeTheme
import com.example.game.catalog.EquipmentCatalog
import com.example.game.catalog.EquipmentItem
import com.example.game.catalog.EventAndAchievementCatalog
import com.example.game.catalog.EventOption
import com.example.game.catalog.EventOutcomeType
import com.example.game.catalog.ForgeOutcome
import com.example.game.catalog.HeroCatalog
import com.example.game.catalog.HeroSpec
import com.example.game.catalog.InRunShopOffer
import com.example.game.catalog.MerchantOfferKind
import com.example.game.catalog.PetAbilityType
import com.example.game.catalog.PetSpec
import com.example.game.catalog.RelicEffectType
import com.example.game.catalog.RoguelikeRelic
import com.example.game.catalog.SignatureAwakeningOption
import com.example.game.catalog.SkillCatalog
import com.example.game.catalog.SkillSpec
import com.example.game.catalog.SkinFxStyle
import com.example.game.catalog.SpireRandomEvent
import com.example.game.catalog.SupremeWeaponPassive
import com.example.game.catalog.WeaponAffix
import com.example.game.catalog.WeaponCatalog
import com.example.game.catalog.WeaponInstance
import com.example.game.catalog.WeaponRarity
import com.example.game.catalog.WeaponTrajectory
import com.example.game.catalog.WeaponType
import com.example.game.engine.skills.SkillExecutor
import com.example.game.render.EnemyKind
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Frame-rate-independent 2D pixel roguelike combat engine designed for native 120Hz-240Hz+
 * with procedural multi-layout arenas, 16 enemy/boss archetypes, multi-phase bosses with
 * telegraphed skills, Brawl Stars aiming + 8 trajectory mechanics, rare equipment drops,
 * realistic tiered forging, expandable weapon backpack, and mid-run auto-save/restore.
 */
class RoguelikeEngine(
    val hero: HeroSpec,
    val skinId: String,
    val petSpec: PetSpec,
    val mode: GameMode,
    val meta: MetaBonuses,
    val seed: Long = System.currentTimeMillis(),
    private val feedback: CombatFeedbackListener? = null,
    val savedState: SavedRunState? = null,
    private val onAutoSave: ((SavedRunState) -> Unit)? = null,
    private val onEquipmentDropped: ((EquipmentItem) -> Unit)? = null,
    val petLevel: Int = 1,
    val petSkinId: String = "",
    private val initialSkill1Id: String = "",
    private val initialSkill2Id: String = "",
    private val onSkillBookUnlocked: ((SkillSpec) -> Boolean)? = null,
    difficulty: GameDifficulty = GameDifficulty.NORMAL,
    private val onMonsterEncounter: ((EnemyKind) -> Unit)? = null,
    private val onMonsterKill: ((EnemyKind) -> Unit)? = null,
    private val onWeaponDiscovered: ((String) -> Unit)? = null
) {
    val difficulty: GameDifficulty = savedState?.difficultyName?.let { n ->
        GameDifficulty.entries.firstOrNull { it.name == n }
    } ?: difficulty
    var worldWidth = 1520f
    var worldHeight = 960f
    val wallThickness = 56f

    val permanentBagSlots: Int = meta.maxBagSlots.coerceIn(
        com.example.data.PlayerControlSettings.BASE_BAG_SLOTS,
        com.example.data.PlayerControlSettings.BASE_BAG_SLOTS + com.example.data.PlayerControlSettings.MAX_BAG_LEVEL
    )
    var tempBagSlots: Int = 0
    val maxBagSlots: Int
        get() = (permanentBagSlots + tempBagSlots).coerceIn(
            com.example.data.PlayerControlSettings.BASE_BAG_SLOTS,
            com.example.data.PlayerControlSettings.TOTAL_SLOTS_CAP
        )
    private val rng = Random(seed)
    private var nextEntityId = 1

    // Player runtime
    var playerX = worldWidth * 0.5f
    var playerY = worldHeight * 0.55f
    var playerAimAngle = 0f
    var playerFacingLeft = false
    var playerAnimTime = 0f
    var hp = hero.baseHp + meta.bonusMaxHp
    var maxHp = hero.baseHp + meta.bonusMaxHp
    var shield = hero.baseShield + meta.bonusMaxShield
    var maxShield = hero.baseShield + meta.bonusMaxShield
    var energy = hero.baseEnergy + meta.bonusMaxEnergy
    var maxEnergy = hero.baseEnergy + meta.bonusMaxEnergy
    var invulnTimer = 0f
    var shieldRegenDelay = 0f
    var shieldRegenCarry = 0f
    var energyRegenCarry = 0f
    var fireCooldown = 0f
    var skillCooldown = 0f
    var skillActiveTimer = 0f
    var skill2Cooldown = 0f
    var skill2ActiveTimer = 0f
    var equippedSkill1: SkillSpec = initialSkill1Id.takeIf { it.isNotBlank() }
        ?.let { SkillCatalog.byId(it) }
        ?.takeIf { it.slotType == com.example.game.catalog.SkillSlotType.ACTIVE && SkillCatalog.canHeroEquip(it, hero.id) }
        ?: SkillCatalog.defaultSkill1ForHero(hero.id)
    var equippedSkill2: SkillSpec = initialSkill2Id.takeIf { it.isNotBlank() }
        ?.let { SkillCatalog.byId(it) }
        ?.takeIf { it.slotType == com.example.game.catalog.SkillSlotType.ULTIMATE && SkillCatalog.canHeroEquip(it, hero.id) }
        ?: SkillCatalog.defaultSkill2ForHero(hero.id)
    var dashCooldown = 0f
    var dashActiveTimer = 0f
    var dashDirX = 1f
    var dashDirY = 0f

    // Weapon swing, action pose & recoil juice
    var playerActionState = PlayerActionState.IDLE
    var attackPoseTimer = 0f
    var skillPoseTimer = 0f
    var isUltimateSkillPose = false
    var dashPoseTimer = 0f
    var weaponSwapAnimTimer = 0f
    var moveMagnitude = 0f
    var playerVelX = 0f
    var playerVelY = 0f
    var playerSpeedRatio = 0f
    var weaponRecoil = 0f
    var swingFlip = false
    var meleeSwingTimer = 0f
    private var footstepTimer = 0f
    private var afterimageTimer = 0f

    // Input state & Brawl Stars aiming + live trajectory telegraph state
    var moveInputX = 0f
    var moveInputY = 0f
    var aimInputX = 0f
    var aimInputY = 0f
    var isFiringInput = false
    var isManualAiming = false
    var aimStickDistance = 0f
    var aimInCancelZone = false
    var chargeRatio = 0f
    private var pendingAutoTapShot = false
    private var pendingReleaseShot = false
    private var releaseShotAngle = 0f
    private var releaseShotDistRatio = 0.72f
    private var releaseShotCharge = 0f
    private var wasFiringLastFrame = false

    // Run modifiers from 20 balanced relics & events
    var relicAtkBonus = 0f
    var relicCritBonus = 0f
    var relicCritDmgBonus = 0f
    var relicFireRateBonus = 0f
    var relicMoveSpeedBonus = 0f
    var relicCdrBonus = 0f
    var relicDashCdrBonus = 0f
    var relicEnergyRegenBonus = 0f
    var relicBulletSpeedBonus = 0f
    var relicGoldBonus = 0f
    var relicFirstStrikeBonus = 0f
    var relicExecuteBonus = 0f
    var relicFrostProcChance = 0f
    var relicBurnProcChance = 0f
    var relicLightningCritChance = 0f
    var relicShieldShockwaveBonus = 0f
    var relicPeriodicHomingTier = 0
    var relicVampPer6Kills = 0
    var killsSinceVamp = 0
    var relicDamageReductionBonus = 0f
    var relicBossDmgBonus = 0f
    var relicSkillDmgBonus = 0f
    var relicMultishotChance = 0f
    var nextRelicMultishotBonus = 0
    var relicPierceAllChance = 0f
    var relicCritShieldRegen = 0
    var relicCritManaRegen = 0
    var relicKillSpeedBonus = 0f
    var killSpeedBurstTimer = 0f
    var relicLowHpBerserkBonus = 0f
    var relicShieldOverchargeBonus = 0f
    var relicElementalDmgBonus = 0f
    var relicVenomProcChance = 0f
    var relicDashBombTier = 0
    var relicReviveWardCharges = 0
    var relicEnergyCostReduction = 0f
    var relicEliteShardBonus = 0f
    var isOverlordRelicChoice = false
    private var tempoRampStacks = 0
    private var tempoRampTimer = 0f
    private var chronoStrikeCounter = 0
    private var eventAtkBonus = 0f
    private var eventCritBonus = 0f
    private var eventFireRateBonus = 0f
    private var eventEnergyRegenBonus = 0f
    private val usedPropKinds = mutableSetOf<String>()
    private var attackShotsCounter = 0
    var iceyaComboStep = 0
    var iceyaComboTimer = 0f
    var luminaOverheatStacks = 0
    var luminaOverheatTimer = 0f
    var luminaBarrelSide = 1
    var luminaShotCycle = 0
    private var lavaTickTimer = 0f
    private var frostHazardSlowTimer = 0f
    private var boostHazardTimer = 0f
    var perfectDodgeBuffTimer = 0f
    var astralSetBuffTimer = 0f
    var skillAtkBuffTimer = 0f
    var skillAtkBuffPct = 0f
    var skillCritBuffTimer = 0f
    var skillCritBuffPct = 0f
    var skillCritDmgBuffTimer = 0f
    var skillCritDmgBuffPct = 0f
    var skillFireRateBuffTimer = 0f
    var skillFireRateBuffPct = 0f
    var skillMoveSpeedBuffTimer = 0f
    var skillMoveSpeedBuffPct = 0f
    var skillDamageReduceTimer = 0f
    var skillDamageReducePct = 0f
    var skillTriElementTimer = 0f
    var skillZeroManaTimer = 0f
    var skillReflectBurstTimer = 0f
    var skillReflectBurstDmg = 0
    var cursedEnemyEnrage = false
    private data class PhantomBomb(val x: Float, val y: Float, var timer: Float)
    private val phantomBombs = mutableListOf<PhantomBomb>()

    // Progression & inventory
    var floor = 1
    var wave = 1
    var totalWaves = 2
    var biomeOffset: Int = if (mode == GameMode.ENDLESS) (seed.toInt() and 0x7FFF) % EventAndAchievementCatalog.biomes.size else 0
    var mapLayout: MapLayoutKind = MapLayoutKind.FOUR_PILLARS
    var biome: BiomeTheme = EventAndAchievementCatalog.biomeForFloor(1, biomeOffset)
    var currentRoomRoute: RoomRouteKind = RoomRouteKind.STANDARD
    private var pendingSelectedRoute: RoomRouteKind = RoomRouteKind.STANDARD
    private var unknownAbyssBonus: Boolean = false
    var floorAffix: FloorAffix = FloorAffix.NONE
    var relicRerollUsed = false
    val relicRerollCost: Int
        get() = 80 + floor * 30
    var awakeningPrompted = false
    var pendingAwakeningOptions: List<SignatureAwakeningOption> = emptyList()
    val unlockedBookNamesInRun = mutableListOf<String>()
    var score = 0L
    var kills = 0
    var gold = 0
    var runShards = 0
    var synthesesCount = 0
    var comboCount = 0
    var maxCombo = 0
    var comboTimer = 0f
    val weapons = mutableListOf<WeaponInstance>().apply {
        add(WeaponCatalog.createStartingWeapon(hero.startingWeaponId, isSignature = true))
        if (meta.maxBagSlots >= 2) {
            add(WeaponCatalog.createStartingWeapon(secondaryStarterWeaponId(hero.id), isSignature = false))
        }
    }
    var activeWeaponIndex = 0
    val ownedRelics = mutableListOf<RoguelikeRelic>()
    val obtainedEquipment = mutableListOf<EquipmentItem>()

    // World entities
    val obstacles = mutableListOf<ObstacleRect>()
    val hazardZones = mutableListOf<FloorHazardZone>()
    val bossTelegraphs = mutableListOf<BossTelegraph>()
    val enemies = mutableListOf<EnemyEntity>()
    val projectiles = mutableListOf<Projectile>()
    val slashArcs = mutableListOf<SlashArc>()
    val hitImpacts = mutableListOf<HitImpactFx>()
    val muzzleFlashes = mutableListOf<MuzzleFlashFx>()
    val floorDecals = mutableListOf<FloorDecal>()
    val lightningBolts = mutableListOf<LightningBoltFx>()
    val particles = mutableListOf<ParticleFx>()
    val afterimages = mutableListOf<AfterimageGhost>()
    val floatingTexts = mutableListOf<FloatingText>()
    val skillCastRings = mutableListOf<SkillCastRingFx>()
    var ultimateCutIn: UltimateCutInFx? = null
    val pickups = mutableListOf<PickupItem>()
    val groundDrops = mutableListOf<GroundWeaponDrop>()
    val groundEquipmentDrops = mutableListOf<GroundEquipmentDrop>()
    val groundSkillBooks = mutableListOf<GroundSkillBookDrop>()
    val props = mutableListOf<InteractiveProp>()
    val remoteTeammates = mutableListOf<RemoteTeammateRender>()
    private val teammateFireTimers = HashMap<String, Float>()
    var pendingSkillBook: SkillSpec? = null
    var pendingSkillBookNewlyUnlocked: Boolean = true
    var merchantVariant: Int = rng.nextInt(3)
    private var lastNoManaBannerMs: Long = 0L
    private var isIteratingProjectiles = false
    private var pendingClearBulletsRadius = 0f
    var merchantOffers: MutableList<InRunShopOffer> = SkillCatalog.generateInRunMerchantStock(1, rng, hero.id, meta.luckBonus).toMutableList()
    var merchantRefreshCount: Int = 0
    val merchantRefreshCost: Int
        get() = ((180 + floor * 45) * 1.75.pow(merchantRefreshCount)).roundToInt()
    private var savedAnvilRemainingUses: Int = -1
    private var savedAnvilMaxUses: Int = -1

    val skinSpec = HeroCatalog.skinById(skinId)
    val resolvedPetLevel: Int = (savedState?.petLevel ?: petLevel).coerceIn(1, 15)
    val resolvedPetSkinId: String = (savedState?.petSkinId?.takeIf { it.isNotBlank() } ?: petSkinId)
        .ifBlank { HeroCatalog.defaultPetSkinFor(petSpec.id).id }
    val petSkinSpec = HeroCatalog.petSkinById(resolvedPetSkinId)
    val pet = PetRuntime(
        spec = petSpec,
        x = playerX - 42f,
        y = playerY + 28f,
        level = resolvedPetLevel,
        skinId = resolvedPetSkinId
    )
    var skinIdleFlourishTimer = 0f
    private var skinTrailTimer = 0f

    // Camera, hit-stop & visceral screen FX
    var cameraX = playerX
    var cameraY = playerY
    var screenShake = 0f
    var camKickX = 0f
    var camKickY = 0f
    var hitStopTimer = 0f
    var playerHurtFlash = 0f
    var playerBloodOverlay = 0f
    var shieldBreakFlash = 0f
    var screenFlashAlpha = 0f
    var screenFlashColorHex = 0xFFFFFFFF.toInt()
    var elapsedTime = 0f
    var bannerMessage: String? = null
    var bannerTimer = 0f
    var activeEvent: SpireRandomEvent? = null
    var relicChoices: List<RoguelikeRelic> = emptyList()
    var isPaused = false
    var runSummary: RunSummary? = null

    private var waveCleared = false
    private var floorCleared = false

    init {
        if (petSpec.abilityType == PetAbilityType.SHADOW_CLAW) {
            relicCritBonus += 0.08f + (resolvedPetLevel - 1) * 0.007f
        }
        if (petSpec.abilityType == PetAbilityType.CRIMSON_BREATH) {
            relicAtkBonus += 0.12f + (resolvedPetLevel - 1) * 0.011f
        }
        if (petSpec.abilityType == PetAbilityType.INTERCEPT_LASER && resolvedPetLevel > 1) {
            val bonusShield = (resolvedPetLevel - 1) * 3
            maxShield += bonusShield
            shield += bonusShield
        }
        if (petSpec.abilityType == PetAbilityType.HOLY_HEAL_HYMN) {
            val bonusShield = 12 + (resolvedPetLevel - 1) * 2
            maxShield += bonusShield
            shield += bonusShield
            pet.interceptShieldTimer = 8.0f
        }
        if (savedState != null) {
            restoreFromSave(savedState)
        } else {
            setupFloor(1)
        }
        weapons.forEach { onWeaponDiscovered?.invoke(it.template.id) }
    }

    val activeWeapon: WeaponInstance
        get() = weapons[activeWeaponIndex.coerceIn(0, weapons.lastIndex)]

    fun setRemoteTeammates(list: List<RemoteTeammateRender>) {
        remoteTeammates.clear()
        remoteTeammates.addAll(list)
    }

    private fun secondaryStarterWeaponId(heroId: String): String = when (heroId) {
        "iceya" -> "wpn_crimson_pistols"
        "lumina" -> "wpn_frost_shotgun"
        "nova" -> "wpn_pulse_katana"
        "lilith" -> "wpn_prism_railgun"
        "kuroha" -> "wpn_shadow_shuriken"
        "seraphina" -> "wpn_astral_staff"
        else -> "wpn_crimson_pistols"
    }

    fun swapWeapon() {
        if (weapons.size > 1) {
            activeWeaponIndex = (activeWeaponIndex + 1) % weapons.size
            triggerWeaponSwapFeedback()
            showBanner("已切换至 ${activeWeapon.displayName}")
            triggerAutoSave()
        }
    }

    fun selectWeapon(index: Int) {
        if (index in weapons.indices && index != activeWeaponIndex) {
            activeWeaponIndex = index
            triggerWeaponSwapFeedback()
            triggerAutoSave()
        }
    }

    fun swapWeaponSlots(indexA: Int, indexB: Int): Boolean {
        if (indexA !in weapons.indices || indexB !in weapons.indices || indexA == indexB) return false
        if (indexA == 0 || indexB == 0) return false
        if (weapons[indexA].isSignature || weapons[indexB].isSignature) return false
        val temp = weapons[indexA]
        weapons[indexA] = weapons[indexB]
        weapons[indexB] = temp
        if (activeWeaponIndex == indexA) {
            activeWeaponIndex = indexB
        } else if (activeWeaponIndex == indexB) {
            activeWeaponIndex = indexA
        }
        triggerWeaponSwapFeedback()
        triggerAutoSave()
        return true
    }

    fun dropWeaponFromBag(index: Int): Boolean {
        if (weapons.size <= 1 || index !in weapons.indices) return false
        if (weapons[index].isSignature) {
            showBanner("✦ 专属武器无法丢弃或替换")
            return false
        }
        val dropped = weapons.removeAt(index)
        activeWeaponIndex = activeWeaponIndex.coerceIn(0, weapons.lastIndex)
        groundDrops.add(GroundWeaponDrop(nextEntityId++, playerX + 26f, playerY + 26f, dropped))
        showBanner("已丢弃 ${dropped.displayName}")
        triggerAutoSave()
        return true
    }

    fun exportSaveState(): SavedRunState = SavedRunState(
        modeName = mode.name,
        seed = seed,
        heroId = hero.id,
        skinId = skinId,
        petId = petSpec.id,
        floor = floor,
        wave = wave,
        totalWaves = totalWaves,
        floorCleared = floorCleared,
        mapLayoutIndex = mapLayout.ordinal,
        biomeOffset = biomeOffset,
        hp = hp.coerceAtLeast(1),
        maxHp = maxHp,
        shield = shield,
        maxShield = maxShield,
        energy = energy,
        maxEnergy = maxEnergy,
        score = score,
        kills = kills,
        gold = gold,
        runShards = runShards,
        synthesesCount = synthesesCount,
        weapons = weapons.map { SavedWeaponRecord.fromWeaponInstance(it) },
        activeWeaponIndex = activeWeaponIndex.coerceIn(0, weapons.lastIndex),
        ownedRelicIds = ownedRelics.map { it.id },
        relicChoiceIds = relicChoices.map { it.id },
        cursedEnemyEnrage = cursedEnemyEnrage,
        savedAtMillis = System.currentTimeMillis(),
        equippedSkill1Id = equippedSkill1.id,
        equippedSkill2Id = equippedSkill2.id,
        petLevel = pet.level,
        petSkinId = pet.skinId,
        eventAtkBonus = eventAtkBonus,
        eventCritBonus = eventCritBonus,
        eventFireRateBonus = eventFireRateBonus,
        pendingSkillBookId = pendingSkillBook?.id ?: "",
        activeEventId = activeEvent?.id ?: "",
        usedPropKinds = usedPropKinds.toList(),
        merchantRefreshCount = merchantRefreshCount,
        anvilRemainingUses = props.firstOrNull { it.kind == "anvil" }?.remainingUses ?: -1,
        anvilMaxUses = props.firstOrNull { it.kind == "anvil" }?.maxUses ?: -1,
        difficultyName = difficulty.name,
        roomRouteName = currentRoomRoute.name,
        floorAffixName = floorAffix.name,
        maxCombo = maxCombo,
        relicRerollUsed = relicRerollUsed,
        awakeningPrompted = awakeningPrompted,
        unlockedBookNames = unlockedBookNamesInRun.toList(),
        tempBagSlots = tempBagSlots.coerceIn(0, com.example.data.PlayerControlSettings.MAX_TEMP_BAG_SLOTS),
        isOverlordRelicChoice = isOverlordRelicChoice,
        eventEnergyRegenBonus = eventEnergyRegenBonus
    )

    fun triggerAutoSave() {
        if (runSummary != null || hp <= 0) return
        onAutoSave?.invoke(exportSaveState())
    }

    private fun restoreFromSave(s: SavedRunState) {
        biomeOffset = s.biomeOffset
        floor = s.floor.coerceAtLeast(1)
        totalWaves = s.totalWaves.coerceAtLeast(1)
        score = s.score
        kills = s.kills
        gold = s.gold
        runShards = s.runShards
        synthesesCount = s.synthesesCount
        cursedEnemyEnrage = s.cursedEnemyEnrage
        currentRoomRoute = RoomRouteKind.entries.firstOrNull { it.name == s.roomRouteName } ?: RoomRouteKind.STANDARD
        pendingSelectedRoute = currentRoomRoute
        floorAffix = FloorAffix.entries.firstOrNull { it.name == s.floorAffixName } ?: FloorAffix.NONE
        maxCombo = s.maxCombo.coerceAtLeast(0)
        relicRerollUsed = s.relicRerollUsed
        awakeningPrompted = s.awakeningPrompted
        tempBagSlots = s.tempBagSlots.coerceIn(0, com.example.data.PlayerControlSettings.MAX_TEMP_BAG_SLOTS)
        isOverlordRelicChoice = s.isOverlordRelicChoice
        unlockedBookNamesInRun.clear()
        unlockedBookNamesInRun.addAll(s.unlockedBookNames)

        // Restore all collected buffs without duplicating max-HP instant heals
        ownedRelics.clear()
        for (rid in s.ownedRelicIds) {
            val rel = EventAndAchievementCatalog.relicById(rid) ?: continue
            ownedRelics.add(rel)
            applyRelicModifier(rel, grantInstantHeal = false)
        }
        eventAtkBonus = s.eventAtkBonus.coerceAtLeast(0f)
        eventCritBonus = s.eventCritBonus.coerceAtLeast(0f)
        eventFireRateBonus = s.eventFireRateBonus.coerceAtLeast(0f)
        eventEnergyRegenBonus = s.eventEnergyRegenBonus.coerceAtLeast(0f)
        relicAtkBonus += eventAtkBonus
        relicCritBonus += eventCritBonus
        relicFireRateBonus += eventFireRateBonus
        relicEnergyRegenBonus += eventEnergyRegenBonus
        if (ownedRelics.any { it.effect == RelicEffectType.REVIVE_WARD || it.secondaryEffect == RelicEffectType.REVIVE_WARD }) {
            relicReviveWardCharges = ownedRelics.sumOf { r ->
                (if (r.effect == RelicEffectType.REVIVE_WARD) r.value.toInt() else 0) +
                    (if (r.secondaryEffect == RelicEffectType.REVIVE_WARD) r.secondaryValue.toInt() else 0)
            }.coerceAtLeast(1)
        }
        rerollNextMultishotBonus()
        usedPropKinds.clear()
        usedPropKinds.addAll(s.usedPropKinds)

        // Restore exact vitals & weapons bag (never downgrade below upgraded meta + relic caps)
        val petBonusShield = when {
            petSpec.abilityType == PetAbilityType.HOLY_HEAL_HYMN -> 12 + (resolvedPetLevel - 1) * 2
            petSpec.abilityType == PetAbilityType.INTERCEPT_LASER && resolvedPetLevel > 1 -> (resolvedPetLevel - 1) * 3
            else -> 0
        }
        val expectedMinMaxHp = hero.baseHp + meta.bonusMaxHp +
            ownedRelics.sumOf { r ->
                (if (r.effect == RelicEffectType.MAX_HP_UP) r.value.toInt() else 0) +
                    (if (r.secondaryEffect == RelicEffectType.MAX_HP_UP) r.secondaryValue.toInt() else 0)
            }
        val expectedMinMaxShield = hero.baseShield + meta.bonusMaxShield + petBonusShield +
            ownedRelics.sumOf { r ->
                (if (r.effect == RelicEffectType.SHIELD_REGEN_UP) r.value.toInt() else 0) +
                    (if (r.secondaryEffect == RelicEffectType.SHIELD_REGEN_UP) r.secondaryValue.toInt() else 0)
            }
        val expectedMinMaxEnergy = hero.baseEnergy + meta.bonusMaxEnergy +
            ownedRelics.sumOf { r ->
                (if (r.effect == RelicEffectType.ENERGY_POOL_UP) r.value.toInt() else 0) +
                    (if (r.secondaryEffect == RelicEffectType.ENERGY_POOL_UP) r.secondaryValue.toInt() else 0)
            }
        maxHp = maxOf(s.maxHp, expectedMinMaxHp).coerceAtLeast(hero.baseHp)
        hp = s.hp.coerceIn(1, maxHp)
        maxShield = maxOf(s.maxShield, expectedMinMaxShield).coerceAtLeast(hero.baseShield)
        shield = s.shield.coerceIn(0, maxShield)
        maxEnergy = maxOf(s.maxEnergy, expectedMinMaxEnergy).coerceAtLeast(hero.baseEnergy)
        energy = s.energy.coerceIn(0, maxEnergy)

        weapons.clear()
        weapons.addAll(s.weapons.map { it.toWeaponInstance() })
        if (weapons.isEmpty()) {
            weapons.add(WeaponCatalog.createStartingWeapon(hero.startingWeaponId, isSignature = true))
        } else if (weapons.none { it.isSignature }) {
            val sigIdx = weapons.indexOfFirst { it.template.id == hero.startingWeaponId }
            if (sigIdx >= 0) {
                val sig = weapons.removeAt(sigIdx).copy(isSignature = true)
                weapons.add(0, sig)
            } else {
                weapons.add(0, WeaponCatalog.createStartingWeapon(hero.startingWeaponId, isSignature = true))
            }
        }
        activeWeaponIndex = s.activeWeaponIndex.coerceIn(0, weapons.lastIndex)
        if (s.equippedSkill1Id.isNotBlank()) {
            equippedSkill1 = SkillCatalog.byId(s.equippedSkill1Id)
        }
        if (s.equippedSkill2Id.isNotBlank()) {
            equippedSkill2 = SkillCatalog.byId(s.equippedSkill2Id)
        }

        // Rebuild exact floor layout & state
        savedAnvilRemainingUses = s.anvilRemainingUses
        savedAnvilMaxUses = s.anvilMaxUses
        val forcedLayout = MapLayoutKind.entries.getOrNull(s.mapLayoutIndex) ?: MapLayoutKind.FOUR_PILLARS
        setupFloor(
            targetFloor = floor,
            forcedLayout = forcedLayout,
            resumeWave = s.wave.coerceIn(1, totalWaves),
            resumeCleared = s.floorCleared,
            isRestoring = true
        )
        merchantRefreshCount = s.merchantRefreshCount.coerceAtLeast(0)
        if (s.pendingSkillBookId.isNotBlank()) {
            pendingSkillBook = SkillCatalog.allSkills.firstOrNull { it.id == s.pendingSkillBookId }
            if (pendingSkillBook != null) isPaused = true
        }
        if (s.activeEventId.isNotBlank()) {
            activeEvent = EventAndAchievementCatalog.randomEvents.firstOrNull { it.id == s.activeEventId }
            if (activeEvent != null) isPaused = true
        }
        if (s.relicChoiceIds.isNotEmpty()) {
            relicChoices = s.relicChoiceIds.mapNotNull { EventAndAchievementCatalog.relicById(it) }
            if (relicChoices.isNotEmpty()) isPaused = true
        }
        showBanner("继续冒险：第 $floor 层 ${biome.name}")
    }

    private fun triggerWeaponSwapFeedback() {
        weaponSwapAnimTimer = 0.28f
        meleeSwingTimer = 0f
        weaponRecoil = 0f
        spawnBurst(playerX, playerY, activeWeapon.template.colorHex, 10)
        floatingTexts.add(
            FloatingText(
                x = playerX,
                y = playerY - 46f,
                vx = 0f,
                vy = -48f,
                text = activeWeapon.template.name,
                colorHex = activeWeapon.template.colorHex,
                isCrit = false,
                life = 0.72f
            )
        )
    }

    fun triggerDash() {
        if (dashCooldown > 0f || isPaused || runSummary != null) return
        val originX = playerX
        val originY = playerY
        val isPerfectDodge = projectiles.any { p ->
            !p.fromPlayer && hypot(p.x - originX, p.y - originY) <= p.radius + 78f
        } || bossTelegraphs.any { tg ->
            tg.timer <= 0.42f && when (tg.kind) {
                BossTelegraphKind.CIRCLE_BLAST, BossTelegraphKind.DELAYED_MINE -> hypot(originX - tg.x, originY - tg.y) <= tg.radius + 36f
                BossTelegraphKind.RING_SHOCKWAVE -> {
                    val d = hypot(originX - tg.x, originY - tg.y)
                    d >= (tg.innerRadius - 20f).coerceAtLeast(0f) && d <= tg.radius + 30f
                }
                BossTelegraphKind.LASER_BEAM, BossTelegraphKind.CHARGE_LANE ->
                    pointToSegmentDist(originX, originY, tg.x, tg.y, tg.endX, tg.endY) <= tg.radius + 36f
            }
        }
        val len = hypot(moveInputX, moveInputY)
        if (len > 0.1f) {
            dashDirX = moveInputX / len
            dashDirY = moveInputY / len
        } else {
            dashDirX = cos(playerAimAngle)
            dashDirY = sin(playerAimAngle)
        }
        dashActiveTimer = 0.18f
        dashPoseTimer = 0.24f
        if (skillPoseTimer <= 0f) {
            playerActionState = PlayerActionState.DASH
        }
        dashCooldown = (4.2f * (1f - relicDashCdrBonus - meta.bonusDashCdr).coerceAtLeast(0.45f))
        invulnTimer = max(invulnTimer, 0.28f + relicDashCdrBonus * 0.18f)
        if (isPerfectDodge) {
            hitStopTimer = max(hitStopTimer, 0.08f)
            invulnTimer = max(invulnTimer, 0.58f)
            perfectDodgeBuffTimer = 2.5f
            energy = (energy + 12).coerceAtMost(maxEnergy)
            skillCooldown = (skillCooldown - 1.5f).coerceAtLeast(0f)
            skill2Cooldown = (skill2Cooldown - 1.5f).coerceAtLeast(0f)
            triggerScreenFlash(0xFF00F0FF.toInt(), 0.28f)
            spawnBurst(originX, originY, 0xFF67E8F9.toInt(), 14)
            floatingTexts.add(FloatingText(originX, originY - 46f, text = "★ 极限闪避！", colorHex = 0xFF67E8F9.toInt(), isCrit = true, life = 0.95f))
            showBanner("★ 极限闪避！蓝量+12 · 冷却-1.5s · 暴击率+25%")
            feedback?.onBulletParry()
        } else {
            spawnBurst(originX, originY, HeroCatalog.skinById(skinId).palette.glow, 10)
            feedback?.onDash()
        }
        if (relicDashBombTier > 0) {
            val bombDmg = (34 * relicDashBombTier * totalAtkMultiplier()).toInt().coerceAtLeast(18)
            damageEnemiesInRadius(originX, originY, 130f, bombDmg, 0xFF2DD4BF.toInt(), false)
            hitImpacts.add(HitImpactFx(originX, originY, 0f, 130f, 0xFF2DD4BF.toInt(), true, 0.22f, 0.22f))
        }
        if (hasMobilityResonance()) {
            phantomBombs.add(PhantomBomb(originX, originY, 0.45f))
        }
    }

    private fun petCdrMult(): Float =
        if (petSpec.abilityType == PetAbilityType.FROST_FOXFIRE) {
            (1f - (0.08f + (resolvedPetLevel - 1) * 0.008f)).coerceAtLeast(0.75f)
        } else 1f

    fun triggerSkill() {
        if (skillCooldown > 0f || isPaused || runSummary != null) return
        val manaCost = effectiveManaCost(equippedSkill1.energyCost)
        if (energy < manaCost) {
            showBanner("能量不足（需要 $manaCost 蓝量）")
            feedback?.onUiClick("error")
            return
        }
        energy -= manaCost
        val effectiveCd = equippedSkill1.cooldown * meta.skillCdrMult * (1f - relicCdrBonus).coerceAtLeast(0.4f) * petCdrMult()
        skillCooldown = effectiveCd
        skillPoseTimer = 0.52f
        isUltimateSkillPose = false
        playerActionState = PlayerActionState.SKILL
        SkillExecutor.execute(this, equippedSkill1, isSlot2 = false)
        if ("astral_sovereign" in meta.activeSetFourPieceIds) {
            shield = min(maxShield, shield + (maxShield * 0.15f).roundToInt().coerceAtLeast(8))
            astralSetBuffTimer = 3.0f
        }
        feedback?.onSkillCast(isUltimate = false)
    }

    fun triggerSkill2() {
        if (skill2Cooldown > 0f || isPaused || runSummary != null) return
        val manaCost = effectiveManaCost(equippedSkill2.energyCost)
        if (energy < manaCost) {
            showBanner("能量不足（需要 $manaCost 蓝量）")
            feedback?.onUiClick("error")
            return
        }
        energy -= manaCost
        val effectiveCd = equippedSkill2.cooldown * meta.skillCdrMult * (1f - relicCdrBonus).coerceAtLeast(0.40f) * petCdrMult()
        skill2Cooldown = effectiveCd
        skillPoseTimer = 0.68f
        isUltimateSkillPose = true
        playerActionState = PlayerActionState.SKILL
        SkillExecutor.execute(this, equippedSkill2, isSlot2 = true)
        if ("astral_sovereign" in meta.activeSetFourPieceIds) {
            shield = min(maxShield, shield + (maxShield * 0.15f).roundToInt().coerceAtLeast(8))
            astralSetBuffTimer = 3.0f
        }
        if (pet.level >= 10) {
            triggerPetUltimateSynergy()
        }
        feedback?.onSkillCast(isUltimate = true)
    }

    private fun triggerPetUltimateSynergy() {
        val boltColor = if (petSkinSpec.petId == pet.spec.id) petSkinSpec.primaryColorHex else pet.spec.primaryColor
        val lv15Mult = if (pet.level >= 15) 1.25f else 1f
        val baseDmg = (HeroCatalog.petScaledDamage(pet.spec, pet.level) * 1.45f * lv15Mult * totalAtkMultiplier()).toInt().coerceAtLeast(24)
        when (pet.spec.abilityType) {
            PetAbilityType.ARCANE_BOLT -> {
                energy = min(maxEnergy, energy + 15)
                for (k in 0 until 8) {
                    val a = k * (PI.toFloat() * 2f / 8f)
                    projectiles.add(
                        Projectile(
                            x = pet.x, y = pet.y,
                            vx = cos(a) * 620f, vy = sin(a) * 620f,
                            radius = 9f, damage = baseDmg, fromPlayer = true,
                            colorHex = boltColor, life = 1.2f, homing = true, crit = true,
                            motionKind = ProjectileMotionKind.HOMING,
                            visualKind = BulletVisualKind.ARCANE_STAR
                        )
                    )
                }
            }
            PetAbilityType.INTERCEPT_LASER -> {
                val cleared = projectiles.removeAll { !it.fromPlayer && hypot(it.x - playerX, it.y - playerY) <= 340f }
                shield = min(maxShield, shield + 25)
                for (k in 0 until 6) {
                    val a = k * (PI.toFloat() * 2f / 6f) + playerAimAngle
                    projectiles.add(
                        Projectile(
                            x = pet.x, y = pet.y,
                            vx = cos(a) * 920f, vy = sin(a) * 920f,
                            radius = 8f, damage = baseDmg, fromPlayer = true,
                            colorHex = boltColor, life = 0.85f, piercing = true, isLaser = true,
                            visualKind = BulletVisualKind.RAIL_LANCE
                        )
                    )
                }
                if (cleared) spawnBurst(playerX, playerY, boltColor, 18)
            }
            PetAbilityType.SHADOW_CLAW -> {
                for (k in 0 until 6) {
                    val a = playerAimAngle + (k - 2.5f) * 0.24f
                    projectiles.add(
                        Projectile(
                            x = pet.x, y = pet.y,
                            vx = cos(a) * 760f, vy = sin(a) * 760f,
                            radius = 12f, damage = (baseDmg * 1.15f).toInt(), fromPlayer = true,
                            colorHex = boltColor, life = 0.90f, piercing = true, crit = true,
                            visualKind = BulletVisualKind.SWORD_WAVE
                        )
                    )
                }
            }
            PetAbilityType.CRIMSON_BREATH -> {
                for (i in -1..1) {
                    val a = playerAimAngle + i * 0.22f
                    projectiles.add(
                        Projectile(
                            x = pet.x, y = pet.y,
                            vx = cos(a) * 720f, vy = sin(a) * 720f,
                            radius = 16f, damage = (baseDmg * 1.25f).toInt(), fromPlayer = true,
                            colorHex = boltColor, life = 1.05f, piercing = true, ignite = true, crit = true,
                            visualKind = BulletVisualKind.MORTAR_SHELL
                        )
                    )
                }
            }
            PetAbilityType.FROST_FOXFIRE -> {
                for (k in 0 until 10) {
                    val a = k * (PI.toFloat() * 2f / 10f)
                    projectiles.add(
                        Projectile(
                            x = pet.x, y = pet.y,
                            vx = cos(a) * 600f, vy = sin(a) * 600f,
                            radius = 10f, damage = baseDmg, fromPlayer = true,
                            colorHex = boltColor, life = 1.3f, homing = true, frost = true, crit = true,
                            motionKind = ProjectileMotionKind.HOMING,
                            visualKind = BulletVisualKind.ARCANE_STAR
                        )
                    )
                }
                applyEnemySlowRadiusInternal(320f, 3.0f)
            }
            PetAbilityType.HOLY_HEAL_HYMN -> {
                projectiles.removeAll { !it.fromPlayer && hypot(it.x - playerX, it.y - playerY) <= 260f }
                hp = min(maxHp, hp + (maxHp * 0.18f).roundToInt().coerceAtLeast(12))
                shield = min(maxShield, shield + (maxShield * 0.40f).roundToInt().coerceAtLeast(10))
                for (k in 0 until 6) {
                    val a = playerAimAngle + k * (PI.toFloat() * 2f / 6f)
                    projectiles.add(
                        Projectile(
                            x = pet.x, y = pet.y,
                            vx = cos(a) * 820f, vy = sin(a) * 820f,
                            radius = 11f, damage = (baseDmg * 1.1f).toInt(), fromPlayer = true,
                            colorHex = boltColor, life = 1.05f, piercing = true, crit = true,
                            visualKind = BulletVisualKind.CRYSTAL_ARROW
                        )
                    )
                }
            }
        }
        spawnBurst(pet.x, pet.y, boltColor, 16)
        floatingTexts.add(FloatingText(pet.x, pet.y - 34f, text = "✦ ${pet.spec.name} 协同奥义！", colorHex = boltColor, isCrit = true, life = 0.95f))
    }

    fun chooseSignatureAwakening(branch: Int) {
        if (pendingAwakeningOptions.isEmpty()) return
        val chosen = pendingAwakeningOptions.firstOrNull { it.branch == branch } ?: return
        val sigIdx = weapons.indexOfFirst { it.isSignature }
        if (sigIdx >= 0) {
            weapons[sigIdx] = weapons[sigIdx].copy(awakeningBranch = chosen.branch)
        }
        awakeningPrompted = true
        pendingAwakeningOptions = emptyList()
        isPaused = false
        spawnBurst(playerX, playerY, chosen.accentColor.toArgb(), 34)
        triggerScreenFlash(chosen.accentColor.toArgb(), 0.28f)
        feedback?.onForgeSuccess(isMythic = true)
        showBanner("✦ 专属武器觉醒：【${chosen.title}】！")
        triggerAutoSave()
    }

    fun learnPendingSkillBook(slotIndex: Int) {
        val book = pendingSkillBook ?: return
        if (!SkillCatalog.canHeroEquip(book, hero.id)) {
            showBanner("《${book.name}》为其他角色专属，已永久存入技能库")
            pendingSkillBook = null
            isPaused = false
            triggerAutoSave()
            return
        }
        val requiredSlot = if (book.slotType == com.example.game.catalog.SkillSlotType.ULTIMATE) 2 else 1
        if (slotIndex != requiredSlot) {
            return
        }
        if (requiredSlot == 1) {
            equippedSkill1 = book
            skillCooldown = 0f
            skillActiveTimer = 0f
        } else {
            equippedSkill2 = book
            skill2Cooldown = 0f
            skill2ActiveTimer = 0f
        }
        pendingSkillBook = null
        isPaused = false
        spawnBurst(playerX, playerY, book.accentColor.toArgb(), 26)
        triggerScreenFlash(book.accentColor.toArgb(), 0.20f)
        showBanner("★ 装备技能 [${book.rarity.label}] ${book.name}（已永久解锁）！")
        triggerAutoSave()
    }

    fun discardPendingSkillBook() {
        val book = pendingSkillBook ?: return
        pendingSkillBook = null
        isPaused = false
        gold += 30
        showBanner("《${book.name}》已收入技能库（营地随时切换，+30金）")
        triggerAutoSave()
    }

    fun buyMerchantOffer(offerId: String): Boolean {
        val idx = merchantOffers.indexOfFirst { it.id == offerId && !it.sold }
        if (idx < 0) return false
        val offer = merchantOffers[idx]
        if (gold < offer.goldPrice) {
            showBanner("金币不足（需要 ${offer.goldPrice} 金币）")
            feedback?.onUiClick("error")
            return false
        }
        gold -= offer.goldPrice
        merchantOffers[idx] = offer.copy(sold = true)
        val highRarity = offer.skillBook != null || offer.weapon != null || offer.relic != null
        when {
            offer.skillBook != null -> {
                val isNew = onSkillBookUnlocked?.invoke(offer.skillBook) ?: true
                pendingSkillBookNewlyUnlocked = isNew
                if (isNew && offer.skillBook.name !in unlockedBookNamesInRun) {
                    unlockedBookNamesInRun.add(offer.skillBook.name)
                }
                if (!isNew) {
                    val refund = SkillCatalog.duplicateRefundShards(offer.skillBook.rarity)
                    runShards += refund
                    showBanner("已拥有《${offer.skillBook.name}》· 返还 +$refund 魂晶")
                }
                pendingSkillBook = offer.skillBook
                isPaused = true
                spawnBurst(playerX, playerY, offer.skillBook.accentColor.toArgb(), 24)
                if (isNew) showBanner("★ 永久解锁秘籍《${offer.skillBook.name}》！")
            }
            offer.weapon != null -> {
                val boughtWpn = offer.weapon
                if (weapons.size < maxBagSlots) {
                    weapons.add(boughtWpn)
                    showBanner("购入武器 [${boughtWpn.rarityDisplayLabel}] ${boughtWpn.displayName}（已存入背包）")
                } else {
                    groundDrops.add(GroundWeaponDrop(nextEntityId++, playerX, playerY + 36f, boughtWpn, spawnX = playerX, spawnY = playerY, popTimer = 0.42f, popDuration = 0.42f))
                    showBanner("背包已满！[${boughtWpn.rarityDisplayLabel}] ${boughtWpn.displayName} 已落在脚下")
                }
                spawnBurst(playerX, playerY, boughtWpn.rarity.color.toArgb(), 18)
            }
            offer.relic != null -> {
                val r = offer.relic
                ownedRelics.add(r)
                applyRelicModifier(r, grantInstantHeal = true)
                spawnBurst(playerX, playerY, r.accentColor.toArgb(), 18)
                showBanner("购入增益「${r.name}」 · ${r.desc}")
            }
            offer.enchantPlus > 0 -> {
                val cur = activeWeapon
                weapons[activeWeaponIndex] = cur.copy(upgradeLevel = cur.upgradeLevel + offer.enchantPlus)
                spawnBurst(playerX, playerY, 0xFFFFB830.toInt(), 20)
                showBanner("「${cur.template.name}」强化等级 +${offer.enchantPlus} → +${cur.upgradeLevel + offer.enchantPlus}")
            }
            offer.bonusAtkPct > 0f -> {
                eventAtkBonus += offer.bonusAtkPct
                relicAtkBonus += offer.bonusAtkPct
                spawnBurst(playerX, playerY, offer.accentColor.toArgb(), 16)
                showBanner("购入「${offer.title}」 攻击力 +${(offer.bonusAtkPct * 100f).roundToInt()}%")
            }
            offer.bonusCritPct > 0f -> {
                eventCritBonus += offer.bonusCritPct
                relicCritBonus += offer.bonusCritPct
                spawnBurst(playerX, playerY, offer.accentColor.toArgb(), 16)
                showBanner("购入「${offer.title}」 暴击率 +${(offer.bonusCritPct * 100f).roundToInt()}%")
            }
            offer.bonusMaxHp > 0 -> {
                maxHp += offer.bonusMaxHp
                hp = min(maxHp, hp + offer.bonusMaxHp)
                spawnBurst(playerX, playerY, offer.accentColor.toArgb(), 16)
                showBanner("购入「${offer.title}」 血量上限 +${offer.bonusMaxHp}")
            }
            offer.bonusMaxEnergy > 0 -> {
                maxEnergy += offer.bonusMaxEnergy
                energy = min(maxEnergy, energy + offer.bonusMaxEnergy / 2)
                spawnBurst(playerX, playerY, offer.accentColor.toArgb(), 16)
                showBanner("购入「${offer.title}」 蓝量上限 +${offer.bonusMaxEnergy}")
            }
            offer.shardAmount > 0 -> {
                runShards += offer.shardAmount
                spawnBurst(playerX, playerY, offer.accentColor.toArgb(), 16)
                showBanner("购入「${offer.title}」 获得 +${offer.shardAmount} 魂晶")
            }
            else -> {
                val parts = mutableListOf<String>()
                val healGain = if (offer.healPct > 0f) (maxHp * offer.healPct).roundToInt().coerceIn(35, 110) else offer.healAmount
                if (healGain > 0) {
                    hp = min(maxHp, hp + healGain)
                    parts.add("血量+$healGain")
                }
                val shieldGain = if (offer.shieldPct > 0f) (maxShield * offer.shieldPct).roundToInt().coerceAtLeast(15) else offer.shieldAmount
                if (shieldGain > 0) {
                    shield = min(maxShield, shield + shieldGain)
                    parts.add("护盾+$shieldGain")
                }
                if (offer.energyAmount > 0) {
                    energy = min(maxEnergy, energy + offer.energyAmount)
                    parts.add("能量+${offer.energyAmount}")
                }
                spawnBurst(playerX, playerY, offer.accentColor.toArgb(), 14)
                showBanner("购入「${offer.title}」 ${parts.joinToString(" ")}")
            }
        }
        feedback?.onUnlockOrPurchase(isHighRarity = highRarity)
        triggerAutoSave()
        return true
    }

    fun refreshMerchantShop(): Boolean {
        if (merchantRefreshCount >= MAX_MERCHANT_REFRESHES) {
            showBanner("本层行商刷新次数已达上限（$MAX_MERCHANT_REFRESHES 次）")
            feedback?.onUiClick("error")
            return false
        }
        val cost = merchantRefreshCost
        if (gold < cost) {
            showBanner("金币不足（刷新需要 $cost 金币）")
            feedback?.onUiClick("error")
            return false
        }
        gold -= cost
        merchantRefreshCount++
        val prevKinds = merchantOffers.map { it.kind }.toSet()
        merchantOffers = SkillCatalog.generateInRunMerchantStock(
            floor = floor,
            rng = rng,
            currentHeroId = hero.id,
            luckBonus = meta.luckBonus,
            previousOfferKinds = prevKinds
        ).toMutableList()
        val hasBook = merchantOffers.any { it.skillBook != null }
        feedback?.onUiClick("refresh")
        showBanner(if (hasBook) "★ 行商刷新出稀世技能书！" else "行商货架已换新（剩余${MAX_MERCHANT_REFRESHES - merchantRefreshCount}次）")
        triggerAutoSave()
        return true
    }

    fun interactNearby(): Boolean {
        if (isPaused || runSummary != null) return false

        val bookDrop = findNearbySkillBookDrop()
        if (bookDrop != null) {
            groundSkillBooks.removeAll { it.id == bookDrop.id }
            val isNew = onSkillBookUnlocked?.invoke(bookDrop.skill) ?: true
            pendingSkillBookNewlyUnlocked = isNew
            if (isNew && bookDrop.skill.name !in unlockedBookNamesInRun) {
                unlockedBookNamesInRun.add(bookDrop.skill.name)
            }
            if (!isNew) {
                val refund = SkillCatalog.duplicateRefundShards(bookDrop.skill.rarity)
                runShards += refund
                showBanner("已拥有《${bookDrop.skill.name}》· 返还 +$refund 魂晶")
            }
            pendingSkillBook = bookDrop.skill
            isPaused = true
            feedback?.onRareLootPickup(tier = 3)
            triggerAutoSave()
            return true
        }

        val drop = findNearbyWeaponDrop()
        if (drop != null) {
            pickUpWeapon(drop)
            return true
        }

        val prop = findNearbyProp() ?: return false
        when (prop.kind) {
            "chest" -> {
                if (prop.used) return false
                prop.used = true
                usedPropKinds.add(prop.id)
                val rolled = WeaponCatalog.rollWeaponDrop(floor, meta.luckBonus, rng)
                val landX = (prop.x + (rng.nextFloat() - 0.5f) * 34f).coerceIn(wallThickness + 28f, worldWidth - wallThickness - 28f)
                val landY = (prop.y + 52f).coerceIn(wallThickness + 28f, worldHeight - wallThickness - 28f)
                groundDrops.add(
                    GroundWeaponDrop(
                        id = nextEntityId++,
                        x = landX,
                        y = landY,
                        weapon = rolled,
                        spawnX = prop.x,
                        spawnY = prop.y - 6f,
                        popTimer = 0.58f,
                        popDuration = 0.58f
                    )
                )
                val bonusGold = 30 + floor * 12
                gold += bonusGold
                spawnBurst(prop.x, prop.y - 8f, 0xFFFFD166.toInt(), 28)
                spawnBurst(prop.x, prop.y - 4f, rolled.rarity.color.toArgb(), 14)
                addImpactShake(5.5f)
                feedback?.onChestOpen()
                floatingTexts.add(FloatingText(prop.x, prop.y - 28f, text = "[${rolled.rarity.label}] ${rolled.template.name}", colorHex = rolled.rarity.color.toArgb(), isCrit = true, life = 1.4f))
                showBanner("开启宝箱！跃出 ${rolled.rarity.label}「${rolled.template.name}」 +${bonusGold}金")
                triggerAutoSave()
                return true
            }
            "shrine" -> {
                prop.used = true
                usedPropKinds.add(prop.id)
                val events = EventAndAchievementCatalog.randomEvents
                activeEvent = events[rng.nextInt(events.size)]
                isPaused = true
                triggerAutoSave()
                return true
            }
            "portal" -> {
                if (!floorCleared || enemies.any { it.hp > 0 }) {
                    showBanner("⚠ 请先击败本层残留敌人再进入传送门！")
                    return false
                }
                if (mode == GameMode.CAMPAIGN && floor == 8) {
                    finishRun(victory = true)
                    return true
                }
                pendingSelectedRoute = prop.routeKind ?: RoomRouteKind.STANDARD
                val defeatedOverlord = isOverlordFloor(floor)
                isOverlordRelicChoice = defeatedOverlord
                val pool = if (defeatedOverlord) {
                    EventAndAchievementCatalog.overlordRelics
                } else {
                    EventAndAchievementCatalog.relics
                }
                relicChoices = pool.shuffled(rng).take(3)
                isPaused = true
                triggerAutoSave()
                return true
            }
        }
        return false
    }

    fun pickUpWeapon(drop: GroundWeaponDrop) {
        onWeaponDiscovered?.invoke(drop.weapon.template.id)
        if (weapons.size < maxBagSlots) {
            groundDrops.removeAll { it.id == drop.id }
            weapons.add(drop.weapon)
            spawnBurst(playerX, playerY, drop.weapon.template.colorHex, 8)
            feedback?.onRareLootPickup(tier = 1)
            if (weapons.size <= 3) {
                showBanner("已装配至副武器槽 (${weapons.size}/$maxBagSlots)：${drop.weapon.displayName}")
            } else {
                showBanner("已收入备战背包 (${weapons.size}/$maxBagSlots)：${drop.weapon.displayName}")
            }
        } else {
            val replaceIdx = if (!weapons[activeWeaponIndex].isSignature) {
                activeWeaponIndex
            } else {
                weapons.indexOfLast { !it.isSignature }
            }
            if (replaceIdx < 0) {
                showBanner("✦ 专属武器不可替换，请先扩充背包")
                return
            }
            groundDrops.removeAll { it.id == drop.id }
            val swappedOut = weapons[replaceIdx]
            weapons[replaceIdx] = drop.weapon
            groundDrops.add(GroundWeaponDrop(nextEntityId++, playerX + 24f, playerY + 24f, swappedOut))
            if (replaceIdx == activeWeaponIndex) {
                triggerWeaponSwapFeedback()
                feedback?.onRareLootPickup(tier = 1)
                showBanner("已替换为 ${drop.weapon.displayName}")
            } else {
                spawnBurst(playerX, playerY, drop.weapon.template.colorHex, 8)
                feedback?.onRareLootPickup(tier = 1)
                showBanner("副武器槽已替换为 ${drop.weapon.displayName}")
            }
        }
        triggerAutoSave()
    }

    /**
     * Brawl Stars-style quick tap on the attack button:
     * Instantly snaps aim to nearest enemy within range and fires (or quick-fires charge/lob weapons).
     */
    fun triggerAutoAimTap() {
        val nearest = findNearestEnemy(playerX, playerY, activeWeapon.template.range.coerceAtLeast(620f))
        if (nearest != null) {
            playerAimAngle = atan2(nearest.y - playerY, nearest.x - playerX)
            playerFacingLeft = nearest.x < playerX
            val dist = hypot(nearest.x - playerX, nearest.y - playerY)
            releaseShotDistRatio = (dist / activeWeapon.template.range.coerceAtLeast(240f)).coerceIn(0.28f, 1.0f)
        } else {
            releaseShotDistRatio = 0.65f
        }
        releaseShotAngle = playerAimAngle
        releaseShotCharge = 0.40f
        pendingAutoTapShot = true
    }

    /**
     * Brawl Stars-style aim stick drag handler:
     * - Dragging shows live weapon trajectory preview on Canvas.
     * - For release-to-fire weapons (CHARGE_BEAM, LOB_THROW, TERRAIN_SHAPER), dragging aims/charges
     *   and releasing outside the center cancel zone fires; dragging back to center cancels cleanly.
     * - For standard/rapid weapons, dragging manually aims and fires continuously along the previewed path.
     */
    fun updateManualAimStick(
        nx: Float,
        ny: Float,
        mag: Float,
        active: Boolean,
        inCancelZone: Boolean
    ) {
        val releaseWeapon = activeWeapon.template.trajectory.releaseToFire
        if (active) {
            aimInputX = nx * mag
            aimInputY = ny * mag
            aimStickDistance = mag.coerceIn(0f, 1f)
            aimInCancelZone = inCancelZone
            isManualAiming = mag > 0.14f
            if (mag > 0.14f) {
                playerAimAngle = atan2(ny, nx)
                playerFacingLeft = nx < -0.1f
            }
            if (releaseWeapon) {
                isFiringInput = false
            } else {
                isFiringInput = !inCancelZone
            }
        } else {
            if (releaseWeapon && isManualAiming && !aimInCancelZone && !inCancelZone) {
                releaseShotAngle = playerAimAngle
                releaseShotDistRatio = aimStickDistance.coerceIn(0.25f, 1f)
                releaseShotCharge = chargeRatio.coerceIn(0.20f, 1f)
                pendingReleaseShot = true
            }
            isManualAiming = false
            aimInCancelZone = false
            aimStickDistance = 0f
            aimInputX = 0f
            aimInputY = 0f
            isFiringInput = false
            chargeRatio = 0f
            feedback?.onStopAttacking()
        }
    }

    fun forgeWeapons(primaryIndex: Int, catalystIndex: Int): ForgeOutcome =
        forgeWeapons(primaryIndex, listOf(catalystIndex))

    fun forgeWeapons(primaryIndex: Int, rawCatalystIndices: List<Int>): ForgeOutcome {
        val anvil = props.firstOrNull { it.kind == "anvil" }
        if (anvil != null && anvil.maxUses > 0 && anvil.remainingUses <= 0) {
            val msg = "星炉炉火已熄灭，本层锻造次数已用尽"
            showBanner(msg)
            return ForgeOutcome(false, null, 0, 0, msg)
        }
        val catalystIndices = rawCatalystIndices.distinct().filter { it != primaryIndex && it in weapons.indices }.take(2)
        if (primaryIndex !in weapons.indices || catalystIndices.isEmpty()) {
            return ForgeOutcome(false, null, 0, 0, "请选择主武器与 1–2 把不同的祭品武器")
        }
        val primary = weapons[primaryIndex]
        val catalysts = catalystIndices.map { weapons[it] }
        if (catalysts.any { it.isSignature }) {
            val msg = "✦ 专属武器不可作为祭品消耗（可作为主武淬炼升阶）"
            showBanner(msg)
            return ForgeOutcome(false, null, 0, 0, msg)
        }

        val outcome = WeaponCatalog.attemptForge(primary, catalysts, rng, meta.forgeMasteryStepBonus)
        val sortedCatsDesc = catalystIndices.sortedDescending()
        if (outcome.success && outcome.forgedWeapon != null) {
            val forged = outcome.forgedWeapon
            val removeIndices = (catalystIndices + primaryIndex).distinct().sortedDescending()
            for (idx in removeIndices) weapons.removeAt(idx)
            val insertAt = if (forged.isSignature) 0 else if (weapons.firstOrNull()?.isSignature == true) 1 else 0
            weapons.add(insertAt.coerceIn(0, weapons.size), forged)
            activeWeaponIndex = insertAt.coerceIn(0, weapons.lastIndex)
            weaponSwapAnimTimer = 0.34f
            synthesesCount++
            onWeaponDiscovered?.invoke(forged.template.id)
            score += if (forged.rarity == WeaponRarity.SUPREME) 5000L else 1200L
            spawnBurst(playerX, playerY, forged.rarity.color.toArgb(), if (forged.rarity == WeaponRarity.SUPREME) 44 else 30)
            addImpactShake(if (forged.rarity == WeaponRarity.SUPREME) 12f else 7.5f)
            feedback?.onForgeSuccess(isMythic = forged.rarity >= WeaponRarity.MYTHIC)
            showBanner(outcome.message)
        } else {
            // Failure: catalysts shatter into gold & shards; ALWAYS save updated primary (forgeMastery & triple-mythic guarantee!)
            var updatedPrimaryIdx = primaryIndex
            for (ci in sortedCatsDesc) {
                weapons.removeAt(ci)
                if (ci < updatedPrimaryIdx) updatedPrimaryIdx--
                if (ci < activeWeaponIndex) activeWeaponIndex--
            }
            if (outcome.forgedWeapon != null && updatedPrimaryIdx in weapons.indices) {
                weapons[updatedPrimaryIdx] = outcome.forgedWeapon
            }
            activeWeaponIndex = activeWeaponIndex.coerceIn(0, (weapons.size - 1).coerceAtLeast(0))
            gold += outcome.refundGold
            runShards += outcome.refundShards
            spawnBurst(playerX, playerY, 0xFFFF4D6D.toInt(), 20)
            addImpactShake(5f)
            feedback?.onForgeFail()
            showBanner(outcome.message)
        }
        if (anvil != null && anvil.maxUses > 0) {
            anvil.remainingUses = (anvil.remainingUses - 1).coerceAtLeast(0)
            if (anvil.remainingUses <= 0) {
                anvil.used = true
            }
        }
        triggerAutoSave()
        return outcome
    }

    fun resolveEventOption(option: EventOption) {
        activeEvent = null
        isPaused = false
        when (option.outcome) {
            EventOutcomeType.HEAL_FULL -> {
                hp = maxHp
                shield = maxShield
                energy = maxEnergy
                showBanner("状态回满！")
            }
            EventOutcomeType.SACRIFICE_FOR_LEGENDARY -> {
                val cost = max(1, (hp * 0.30f).toInt())
                hp = (hp - cost).coerceAtLeast(1)
                playerHurtFlash = 0.7f
                playerBloodOverlay = 0.85f
                val reward = WeaponCatalog.rollEventWeaponDrop(floor, isCursedVault = false, rng = rng)
                groundDrops.add(GroundWeaponDrop(nextEntityId++, playerX, playerY + 36f, reward))
                showBanner("血祭成功，掉落[${reward.rarity.label}]「${reward.template.name}」")
            }
            EventOutcomeType.GLITCH_OVERCLOCK -> {
                eventCritBonus += 0.07f
                eventFireRateBonus += 0.08f
                relicCritBonus += 0.07f
                relicFireRateBonus += 0.08f
                runShards += 12
                showBanner("终端超频：暴击率+7% 攻击速度+8% 魂晶+12")
            }
            EventOutcomeType.REFORGE_WEAPON -> {
                if (gold >= 120) {
                    gold -= 120
                } else {
                    val costHp = max(1, (hp * 0.18f).toInt())
                    hp = (hp - costHp).coerceAtLeast(1)
                    playerHurtFlash = 0.45f
                }
                val cur = activeWeapon
                val upgraded = cur.copy(upgradeLevel = cur.upgradeLevel + 1)
                weapons[activeWeaponIndex] = upgraded
                spawnBurst(playerX, playerY, 0xFFB366FF.toInt(), 24)
                showBanner("锻打完成：${upgraded.displayName}（强化+1）！")
            }
            EventOutcomeType.BUY_RELIC_BOOST -> {
                eventAtkBonus += 0.08f
                relicAtkBonus += 0.08f
                maxHp += 12
                hp = min(maxHp, hp + 15)
                showBanner("属性强化：攻击+8% 生命上限+12")
            }
            EventOutcomeType.CURSED_TREASURE -> {
                cursedEnemyEnrage = true
                val shardGain = when {
                    floor <= 2 -> 14
                    floor <= 5 -> 20
                    else -> 26
                }
                runShards += shardGain
                val reward = WeaponCatalog.rollEventWeaponDrop(floor, isCursedVault = true, rng = rng)
                groundDrops.add(GroundWeaponDrop(nextEntityId++, playerX, playerY + 36f, reward))
                spawnEliteAmbush(2)
                showBanner("棺椁暴开！掉落[${reward.rarity.label}]「${reward.template.name}」· 精英突袭！")
            }
            EventOutcomeType.SPAWN_ELITE_BOUNTY -> {
                spawnEliteAmbush(2)
                score += 1500L
                showBanner("悬赏精英现身！")
            }
            EventOutcomeType.GAIN_GOLD_AND_SHARDS -> {
                gold += 80
                runShards += 10
                hp = min(maxHp, hp + 25)
                showBanner("获得补给：金币+80 魂晶+10")
            }
            EventOutcomeType.GAMBLE_DICE -> {
                if (rng.nextBoolean()) {
                    gold += 180
                    runShards += 25
                    val reward = WeaponCatalog.rollWeaponDrop(floor, effectiveLuckBonus(), rng, minRarity = WeaponRarity.RARE)
                    groundDrops.add(GroundWeaponDrop(nextEntityId++, playerX, playerY + 36f, reward))
                    spawnBurst(playerX, playerY, 0xFFFFB830.toInt(), 24)
                    showBanner("赌运爆棚！金币+180 魂晶+25，掉落[${reward.rarity.label}]${reward.template.name}")
                } else {
                    val cost = max(1, (hp * 0.20f).toInt())
                    hp = (hp - cost).coerceAtLeast(1)
                    gold += 50
                    playerHurtFlash = 0.5f
                    showBanner("手气欠佳…损失 ${cost} 血量，收回 50 金币")
                }
            }
            EventOutcomeType.TEMPER_SIGNATURE -> {
                if (gold >= 240) {
                    gold -= 240
                } else {
                    val costHp = max(1, (hp * 0.25f).toInt())
                    hp = (hp - costHp).coerceAtLeast(1)
                    playerHurtFlash = 0.5f
                }
                val sigIdx = weapons.indexOfFirst { it.isSignature }.takeIf { it >= 0 } ?: 0
                val sig = weapons[sigIdx]
                val masteryGain = (sig.rarity.masteryCap * 0.30f).roundToInt().coerceAtLeast(1)
                val upgraded = sig.copy(
                    upgradeLevel = sig.upgradeLevel + 1,
                    forgeMastery = (sig.forgeMastery + masteryGain).coerceAtMost(sig.rarity.masteryCap)
                )
                weapons[sigIdx] = upgraded
                spawnBurst(playerX, playerY, 0xFF00F0FF.toInt(), 26)
                showBanner("星陨淬炼完成！${upgraded.displayName} 强化+1，熟练度 +${masteryGain}！")
            }
            EventOutcomeType.SCHOLAR_STUDY -> {
                if (rng.nextFloat() < 0.35f) {
                    val bookPool = SkillCatalog.bookExclusiveSkills.filter { SkillCatalog.canHeroEquip(it, hero.id) }
                    val rolledBook = if (bookPool.isNotEmpty()) bookPool[rng.nextInt(bookPool.size)] else null
                    if (rolledBook != null) {
                        groundSkillBooks.add(GroundSkillBookDrop(nextEntityId++, playerX + 22f, playerY + 28f, rolledBook))
                        spawnBurst(playerX, playerY, rolledBook.accentColor.toArgb(), 22)
                        showBanner("学者馈赠！掉落秘籍《${rolledBook.name}》")
                    }
                } else {
                    maxEnergy += 30
                    energy = min(maxEnergy, energy + 30)
                    eventEnergyRegenBonus += 0.12f
                    relicEnergyRegenBonus += 0.12f
                    showBanner("研习感悟：蓝量上限+30、蓝量回复速度+12%")
                }
            }
            EventOutcomeType.MANA_WELLSPRING -> {
                maxEnergy += 35
                energy = maxEnergy
                skillCooldown = 0f
                skill2Cooldown = 0f
                spawnBurst(playerX, playerY, 0xFF38BDF8.toInt(), 24)
                showBanner("星泉灌顶！蓝量上限+35，回满并重置技能冷却")
            }
            EventOutcomeType.SHADOW_CONTRACT -> {
                eventAtkBonus += 0.16f
                eventCritBonus += 0.08f
                relicAtkBonus += 0.16f
                relicCritBonus += 0.08f
                cursedEnemyEnrage = true
                spawnBurst(playerX, playerY, 0xFFFF2E63.toInt(), 24)
                showBanner("契约生效！攻击力+16% 暴击率+8% · 怪物狂暴强化！")
            }
            EventOutcomeType.MIRROR_RELIC -> {
                val mirrorPool = ownedRelics.filter { !it.isOverlordBuff }
                val chosen = if (mirrorPool.isNotEmpty()) {
                    mirrorPool[rng.nextInt(mirrorPool.size)]
                } else {
                    EventAndAchievementCatalog.relics[rng.nextInt(EventAndAchievementCatalog.relics.size)]
                }
                ownedRelics.add(chosen)
                applyRelicModifier(chosen, grantInstantHeal = true)
                spawnBurst(playerX, playerY, 0xFFE879F9.toInt(), 24)
                showBanner("双生镜映照！获得增益「${chosen.name}」")
            }
            EventOutcomeType.UNLOCK_TEMP_BAG_SLOT_1 -> {
                val before = tempBagSlots
                tempBagSlots = (tempBagSlots + 1).coerceAtMost(com.example.data.PlayerControlSettings.MAX_TEMP_BAG_SLOTS)
                if (tempBagSlots > before) {
                    spawnBurst(playerX, playerY, 0xFF38BDF8.toInt(), 20)
                    showBanner("✦ 次元折叠！本局临时背包 +1（现 ${permanentBagSlots}+${tempBagSlots} 格）")
                } else {
                    gold += 90
                    showBanner("临时背包已达上限，改为赠予 +90 金币！")
                }
            }
            EventOutcomeType.UNLOCK_TEMP_BAG_SLOT_2 -> {
                val costHp = max(1, (hp * 0.25f).toInt())
                hp = (hp - costHp).coerceAtLeast(1)
                playerHurtFlash = 0.45f
                val before = tempBagSlots
                tempBagSlots = com.example.data.PlayerControlSettings.MAX_TEMP_BAG_SLOTS
                if (tempBagSlots > before) {
                    spawnBurst(playerX, playerY, 0xFFC084FC.toInt(), 26)
                    showBanner("✦ 极限扩容！本局临时背包满额 ${permanentBagSlots}+${tempBagSlots} 格！")
                } else {
                    runShards += 35
                    showBanner("临时背包已满额，返还 +35 魂晶！")
                }
            }
        }
        triggerAutoSave()
    }

    private fun applySingleRelicEffect(effect: RelicEffectType, value: Float, grantInstantHeal: Boolean) {
        when (effect) {
            RelicEffectType.ATK_UP -> relicAtkBonus += value
            RelicEffectType.CRIT_UP -> relicCritBonus += value
            RelicEffectType.CRIT_DMG_UP -> relicCritDmgBonus += value
            RelicEffectType.FIRE_RATE_UP -> relicFireRateBonus += value
            RelicEffectType.MAX_HP_UP -> {
                if (grantInstantHeal) {
                    maxHp += value.toInt()
                    hp = min(maxHp, hp + if (value >= 50f) value.toInt() else 20)
                }
            }
            RelicEffectType.SHIELD_REGEN_UP -> {
                if (grantInstantHeal) {
                    maxShield += value.toInt()
                    shield = maxShield
                }
            }
            RelicEffectType.MOVE_SPEED_UP -> relicMoveSpeedBonus += value
            RelicEffectType.SKILL_CDR_UP -> relicCdrBonus += value
            RelicEffectType.ENERGY_POOL_UP -> {
                relicEnergyRegenBonus += if (value >= 60f) 0.25f else 0.12f
                if (grantInstantHeal) {
                    maxEnergy += value.toInt()
                    energy = min(maxEnergy, energy + value.toInt())
                }
            }
            RelicEffectType.DASH_CDR_UP -> relicDashCdrBonus = (relicDashCdrBonus + value).coerceAtMost(0.55f)
            RelicEffectType.FROST_PROC -> relicFrostProcChance = (relicFrostProcChance + value).coerceAtMost(0.75f)
            RelicEffectType.BURN_PROC -> relicBurnProcChance = (relicBurnProcChance + value).coerceAtMost(0.75f)
            RelicEffectType.LIGHTNING_CRIT_PROC -> relicLightningCritChance = (relicLightningCritChance + value).coerceAtMost(0.85f)
            RelicEffectType.VAMP_KILL -> relicVampPer6Kills += value.toInt()
            RelicEffectType.FIRST_STRIKE_DMG -> relicFirstStrikeBonus += value
            RelicEffectType.EXECUTE_DMG -> relicExecuteBonus += value
            RelicEffectType.BULLET_VELOCITY_UP -> relicBulletSpeedBonus += value
            RelicEffectType.GOLD_MAGNET -> relicGoldBonus += value
            RelicEffectType.SHIELD_SHOCKWAVE -> relicShieldShockwaveBonus += value
            RelicEffectType.PERIODIC_HOMING_MISSILE -> relicPeriodicHomingTier += value.toInt()
            RelicEffectType.DAMAGE_REDUCTION_UP -> relicDamageReductionBonus = (relicDamageReductionBonus + value).coerceAtMost(0.35f)
            RelicEffectType.BOSS_DMG_UP -> relicBossDmgBonus += value
            RelicEffectType.SKILL_DMG_UP -> relicSkillDmgBonus += value
            RelicEffectType.MULTISHOT_CHANCE -> {
                relicMultishotChance = (relicMultishotChance + value).coerceAtMost(2.0f)
                rerollNextMultishotBonus()
            }
            RelicEffectType.PIERCE_ALL_CHANCE -> relicPierceAllChance = (relicPierceAllChance + value).coerceAtMost(0.85f)
            RelicEffectType.CRIT_SHIELD_REGEN -> relicCritShieldRegen += value.toInt()
            RelicEffectType.CRIT_MANA_REGEN -> relicCritManaRegen += value.toInt()
            RelicEffectType.KILL_SPEED_BURST -> relicKillSpeedBonus = (relicKillSpeedBonus + value).coerceAtMost(0.45f)
            RelicEffectType.LOW_HP_BERSERK -> relicLowHpBerserkBonus += value
            RelicEffectType.SHIELD_OVERCHARGE_DMG -> relicShieldOverchargeBonus += value
            RelicEffectType.ELEMENTAL_DMG_UP -> relicElementalDmgBonus += value
            RelicEffectType.VENOM_PROC -> relicVenomProcChance = (relicVenomProcChance + value).coerceAtMost(0.75f)
            RelicEffectType.DASH_BOMB -> relicDashBombTier += value.toInt()
            RelicEffectType.REVIVE_WARD -> if (grantInstantHeal) relicReviveWardCharges += value.toInt()
            RelicEffectType.ENERGY_COST_REDUCTION -> relicEnergyCostReduction = (relicEnergyCostReduction + value).coerceAtMost(0.45f)
            RelicEffectType.ELITE_SHARD_BONUS -> relicEliteShardBonus += value
        }
    }

    private fun applyRelicModifier(relic: RoguelikeRelic, grantInstantHeal: Boolean) {
        applySingleRelicEffect(relic.effect, relic.value, grantInstantHeal)
        val sec = relic.secondaryEffect
        if (sec != null && relic.secondaryValue != 0f) {
            applySingleRelicEffect(sec, relic.secondaryValue, grantInstantHeal)
        }
    }

    fun rerollRelicChoices(): Boolean {
        if (relicChoices.isEmpty() || relicRerollUsed || gold < relicRerollCost) return false
        gold -= relicRerollCost
        relicRerollUsed = true
        val prevIds = relicChoices.map { it.id }.toSet()
        val pool = if (isOverlordRelicChoice) EventAndAchievementCatalog.overlordRelics else EventAndAchievementCatalog.relics
        val freshPool = pool.filter { it.id !in prevIds }
        relicChoices = (if (freshPool.size >= 3) freshPool else pool).shuffled(rng).take(3)
        feedback?.onAffixReroll(hasGodRoll = isOverlordRelicChoice)
        showBanner(if (isOverlordRelicChoice) "✦ 已刷新王座赐福选项！" else "✦ 已刷新增益选项！")
        triggerAutoSave()
        return true
    }

    fun skipRelicAndAdvanceFloor() {
        if (relicChoices.isEmpty()) return
        val wasUnknown = pendingSelectedRoute.isUnknown
        gold += if (isOverlordRelicChoice) 180 else 80
        hp = min(maxHp, hp + (maxHp * 0.25f).roundToInt())
        relicChoices = emptyList()
        isOverlordRelicChoice = false
        isPaused = false
        setupFloor(floor + 1)
        if (wasUnknown) {
            val reveal = bannerMessage.orEmpty()
            showBanner(if (reveal.isNotBlank()) "${reveal} · 放弃增益补给" else "放弃增益，获得金币与 25% 血量补给！")
        } else {
            showBanner("放弃增益，获得金币与 25% 血量补给！")
        }
        triggerAutoSave()
    }

    fun selectRelicAndAdvanceFloor(relic: RoguelikeRelic) {
        if (relicChoices.isEmpty()) return
        ownedRelics.add(relic)
        applyRelicModifier(relic, grantInstantHeal = true)
        relicChoices = emptyList()
        isOverlordRelicChoice = false
        isPaused = false
        setupFloor(floor + 1)
        val floorBanner = bannerMessage.orEmpty()
        val prefix = if (relic.isOverlordBuff) "♛ 已获王座赐福「${relic.name}」" else "已获得「${relic.name}」"
        showBanner(if (floorBanner.isNotBlank()) "${prefix} · ${floorBanner}" else prefix)
        triggerAutoSave()
    }

    fun abortAndSummarize() {
        finishRun(victory = false)
    }

    fun isOverlordFloor(targetFloor: Int): Boolean =
        (mode == GameMode.CAMPAIGN && targetFloor == 8) ||
            (mode != GameMode.CAMPAIGN && targetFloor >= 10 && targetFloor % 10 == 0)

    fun isEliteBossFloor(targetFloor: Int): Boolean =
        !isOverlordFloor(targetFloor) && targetFloor >= 2 && targetFloor % 2 == 0

    fun overlordKindForFloor(targetFloor: Int): EnemyKind {
        val overlordRoster = listOf(
            EnemyKind.OVERLORD_SERAPH_AURELIA,
            EnemyKind.OVERLORD_ABYSS_SELENE,
            EnemyKind.OVERLORD_ASTRAL_CHRONOS,
            EnemyKind.OVERLORD_PHANTOM_NYX
        )
        return if (mode == GameMode.CAMPAIGN && targetFloor == 8) {
            EnemyKind.OVERLORD_SERAPH_AURELIA
        } else {
            overlordRoster[((targetFloor / 10 - 1).coerceAtLeast(0)) % overlordRoster.size]
        }
    }

    fun eliteBossKindForFloor(targetFloor: Int): EnemyKind {
        val eliteBossRoster = listOf(
            EnemyKind.BOSS_OVERLORD,
            EnemyKind.BOSS_CRIMSON_EMPRESS,
            EnemyKind.BOSS_VOID_ARCHITECT,
            EnemyKind.ELITE_LEGACY_VOID_KNIGHT,
            EnemyKind.ELITE_LEGACY_FROST_LORD,
            EnemyKind.ELITE_LEGACY_MECHA_TITAN,
            EnemyKind.ELITE_LEGACY_SHADOW_REAPER,
            EnemyKind.ELITE_LEGACY_ABYSS_LICH,
            EnemyKind.ELITE_LEGACY_IRON_JUGGERNAUT,
            EnemyKind.ELITE_VENOM_MATRIARCH,
            EnemyKind.ELITE_SOLAR_INQUISITOR,
            EnemyKind.ELITE_STORM_VALKYRIE,
            EnemyKind.ELITE_CRYSTAL_DUCHESS,
            EnemyKind.ELITE_BLOOD_ALCHEMIST
        )
        val overlordsBefore = if (mode == GameMode.CAMPAIGN) 0 else ((targetFloor - 1).coerceAtLeast(0) / 10)
        val eliteIdx = ((targetFloor / 2 - 1) - overlordsBefore).coerceAtLeast(0) % eliteBossRoster.size
        return eliteBossRoster[eliteIdx]
    }

    private fun resolveUnknownRoute(unknown: RoomRouteKind): Pair<RoomRouteKind, Boolean> {
        val r = rng.nextFloat()
        return when (unknown) {
            RoomRouteKind.UNKNOWN_FATE -> when {
                r < 0.25f -> RoomRouteKind.ELITE_TRIAL to false
                r < 0.50f -> RoomRouteKind.WORKSHOP to false
                r < 0.75f -> RoomRouteKind.TREASURE_VAULT to false
                else -> RoomRouteKind.MYSTERY_SHRINE to false
            }
            RoomRouteKind.UNKNOWN_FORTUNE -> when {
                r < 0.35f -> RoomRouteKind.TREASURE_VAULT to false
                r < 0.65f -> RoomRouteKind.WORKSHOP to false
                r < 0.85f -> RoomRouteKind.MYSTERY_SHRINE to false
                else -> RoomRouteKind.ELITE_TRIAL to false
            }
            RoomRouteKind.UNKNOWN_ABYSS -> when {
                r < 0.60f -> RoomRouteKind.ELITE_TRIAL to true
                r < 0.85f -> RoomRouteKind.TREASURE_VAULT to false
                else -> RoomRouteKind.MYSTERY_SHRINE to false
            }
            else -> RoomRouteKind.STANDARD to false
        }
    }

    private fun setupFloor(
        targetFloor: Int,
        forcedLayout: MapLayoutKind? = null,
        resumeWave: Int = 1,
        resumeCleared: Boolean = false,
        isRestoring: Boolean = false
    ) {
        floor = targetFloor
        biome = EventAndAchievementCatalog.biomeForFloor(floor, biomeOffset)
        var revealedFromUnknown: RoomRouteKind? = null
        if (!isRestoring) {
            unknownAbyssBonus = false
            when {
                isOverlordFloor(targetFloor) -> {
                    currentRoomRoute = RoomRouteKind.OVERLORD_BOSS_LAIR
                }
                pendingSelectedRoute.isUnknown -> {
                    val (resolved, abyssBonus) = resolveUnknownRoute(pendingSelectedRoute)
                    currentRoomRoute = resolved
                    unknownAbyssBonus = abyssBonus
                    revealedFromUnknown = pendingSelectedRoute
                }
                else -> {
                    currentRoomRoute = if (targetFloor == 1) RoomRouteKind.STANDARD else pendingSelectedRoute
                }
            }
            relicRerollUsed = false
            floorAffix = if (mode == GameMode.ENDLESS && targetFloor >= 10) {
                val affixes = listOf(
                    FloorAffix.LOW_GRAVITY_MANA,
                    FloorAffix.ELITE_SURGE,
                    FloorAffix.OVERCLOCK_ARENA,
                    FloorAffix.GLASS_CANNON
                )
                affixes[(targetFloor - 10) % affixes.size]
            } else FloorAffix.NONE
        }
        val baseWaves = if (floor >= 4) 3 else 2
        totalWaves = when {
            isOverlordFloor(targetFloor) -> 1
            currentRoomRoute == RoomRouteKind.WORKSHOP ||
                currentRoomRoute == RoomRouteKind.MYSTERY_SHRINE ||
                currentRoomRoute == RoomRouteKind.TREASURE_VAULT -> 1
            currentRoomRoute == RoomRouteKind.ELITE_TRIAL -> 2
            else -> baseWaves
        }
        val clampedWave = resumeWave.coerceIn(1, totalWaves)
        wave = clampedWave
        waveCleared = resumeCleared
        floorCleared = resumeCleared
        if (!isRestoring) {
            usedPropKinds.clear()
        }

        // Pick a fresh random procedural map layout (never repeating the exact same layout twice in a row)
        val layouts = MapLayoutKind.entries
        mapLayout = forcedLayout ?: layouts.filter { it != mapLayout || floor == 1 }.let { pool ->
            pool[rng.nextInt(pool.size)]
        }

        // Dynamic room size per layout so maps feel genuinely varied!
        worldWidth = when (mapLayout) {
            MapLayoutKind.BRIDGE_CHAMBER -> 1620f
            MapLayoutKind.TWIN_CORRIDORS -> 1580f
            MapLayoutKind.DIAMOND_ARENA -> 1440f
            else -> 1460f + (rng.nextInt(3) * 70f)
        }
        worldHeight = when (mapLayout) {
            MapLayoutKind.BRIDGE_CHAMBER -> 880f
            MapLayoutKind.RING_SANCTUM -> 1000f
            else -> 900f + (rng.nextInt(3) * 55f)
        }

        collectAllGroundEquipmentDrops()
        enemies.clear()
        bossTelegraphs.clear()
        projectiles.clear()
        slashArcs.clear()
        hitImpacts.clear()
        muzzleFlashes.clear()
        floorDecals.clear()
        lightningBolts.clear()
        particles.clear()
        afterimages.clear()
        floatingTexts.clear()
        skillCastRings.clear()
        ultimateCutIn = null
        pickups.clear()
        groundDrops.clear()
        groundEquipmentDrops.clear()
        groundSkillBooks.clear()
        merchantVariant = rng.nextInt(3)
        merchantOffers = SkillCatalog.generateInRunMerchantStock(targetFloor, rng, hero.id, effectiveLuckBonus()).toMutableList()
        merchantRefreshCount = 0
        props.clear()
        obstacles.clear()
        hazardZones.clear()
        phantomBombs.clear()

        lavaTickTimer = 0f
        frostHazardSlowTimer = 0f
        boostHazardTimer = 0f
        perfectDodgeBuffTimer = 0f
        astralSetBuffTimer = 0f
        dashActiveTimer = 0f
        hitStopTimer = 0f
        iceyaComboStep = 0
        iceyaComboTimer = 0f
        luminaOverheatStacks = 0
        luminaOverheatTimer = 0f
        luminaBarrelSide = 1
        luminaShotCycle = 0

        playerX = worldWidth * 0.5f
        playerY = worldHeight * 0.78f
        cameraX = playerX
        cameraY = playerY
        playerVelX = 0f
        playerVelY = 0f
        playerSpeedRatio = 0f
        pet.x = playerX - 42f
        pet.y = playerY + 24f
        if (!resumeCleared && !isRestoring) {
            shield = maxShield
            energy = min(maxEnergy, energy + 10)
            if (ownedRelics.any { it.effect == RelicEffectType.REVIVE_WARD || it.secondaryEffect == RelicEffectType.REVIVE_WARD }) {
                relicReviveWardCharges = ownedRelics.sumOf { r ->
                    (if (r.effect == RelicEffectType.REVIVE_WARD) r.value.toInt() else 0) +
                        (if (r.secondaryEffect == RelicEffectType.REVIVE_WARD) r.secondaryValue.toInt() else 0)
                }.coerceAtLeast(1)
            }
        }

        buildProceduralMapGeometry(mapLayout)

        if (resumeCleared) {
            spawnFloorClearProps()
        } else {
            if (!isRestoring) {
                if (currentRoomRoute == RoomRouteKind.WORKSHOP) {
                    gold += 120
                }
                if (unknownAbyssBonus) {
                    runShards += 45
                }
            }
            spawnWave(clampedWave)
            if (revealedFromUnknown != null) {
                showBanner(
                    "✦ ${revealedFromUnknown.label}揭晓 → 第${floor}层【${currentRoomRoute.label}】！" +
                        if (unknownAbyssBonus) "（深渊险境额外 +45 魂晶！）" else ""
                )
            } else {
                val bossTag = if (isOverlordFloor(floor)) " [♛终极首领]" else if (isEliteBossFloor(floor)) " [精英首领]" else ""
                val routeTag = if (currentRoomRoute != RoomRouteKind.STANDARD && !currentRoomRoute.isBossLair) " · ${currentRoomRoute.label}" else ""
                val affixTag = if (floorAffix != FloorAffix.NONE) " · ${floorAffix.label}" else ""
                val bonusTag = if (!isRestoring && currentRoomRoute == RoomRouteKind.WORKSHOP) " · 赠+120金" else ""
                showBanner("第${floor}层 ${biome.name} ${mapLayout.label}$bossTag$routeTag$affixTag$bonusTag")
            }
        }
    }

    private fun buildProceduralMapGeometry(layout: MapLayoutKind) {
        fun addBox(cxRatio: Float, cyRatio: Float, w: Float, h: Float) {
            obstacles.add(
                ObstacleRect(
                    x = worldWidth * cxRatio - w / 2f,
                    y = worldHeight * cyRatio - h / 2f,
                    w = w,
                    h = h,
                    destructible = true
                )
            )
        }
        when (layout) {
            MapLayoutKind.FOUR_PILLARS -> {
                addBox(0.24f, 0.32f, 76f, 76f)
                addBox(0.76f, 0.32f, 76f, 76f)
                addBox(0.24f, 0.68f, 76f, 76f)
                addBox(0.76f, 0.68f, 76f, 76f)
            }
            MapLayoutKind.CROSS_FORTRESS -> {
                addBox(0.50f, 0.44f, 220f, 44f)
                addBox(0.50f, 0.44f, 44f, 190f)
                addBox(0.18f, 0.26f, 64f, 64f)
                addBox(0.82f, 0.26f, 64f, 64f)
            }
            MapLayoutKind.TWIN_CORRIDORS -> {
                addBox(0.32f, 0.36f, 240f, 42f)
                addBox(0.68f, 0.36f, 240f, 42f)
                addBox(0.32f, 0.64f, 210f, 42f)
                addBox(0.68f, 0.64f, 210f, 42f)
            }
            MapLayoutKind.DIAMOND_ARENA -> {
                addBox(0.50f, 0.24f, 120f, 46f)
                addBox(0.20f, 0.50f, 48f, 140f)
                addBox(0.80f, 0.50f, 48f, 140f)
                addBox(0.35f, 0.48f, 54f, 54f)
                addBox(0.65f, 0.48f, 54f, 54f)
            }
            MapLayoutKind.MAZE_BLOCKS -> {
                addBox(0.26f, 0.28f, 140f, 46f)
                addBox(0.62f, 0.32f, 48f, 150f)
                addBox(0.38f, 0.56f, 48f, 150f)
                addBox(0.74f, 0.64f, 150f, 46f)
            }
            MapLayoutKind.BRIDGE_CHAMBER -> {
                // Narrowing side bastions creating a tactical central combat bridge
                addBox(0.14f, 0.24f, 210f, 110f)
                addBox(0.86f, 0.24f, 210f, 110f)
                addBox(0.14f, 0.76f, 210f, 110f)
                addBox(0.86f, 0.76f, 210f, 110f)
                addBox(0.50f, 0.46f, 70f, 70f)
            }
            MapLayoutKind.RING_SANCTUM -> {
                val ringCount = 6
                val rx = worldWidth * 0.24f
                val ry = worldHeight * 0.24f
                for (i in 0 until ringCount) {
                    val a = i * (PI.toFloat() * 2f / ringCount) + 0.3f
                    val px = worldWidth * 0.5f + cos(a) * rx
                    val py = worldHeight * 0.48f + sin(a) * ry
                    obstacles.add(ObstacleRect(px - 34f, py - 34f, 68f, 68f, destructible = true))
                }
            }
        }

        // Add 2–3 themed floor hazard / speed zones that never overlap player spawn or obstacles
        val hazardCount = 2 + (floor % 2)
        val primaryHazard = when (biome.id) {
            "frost_sanctum" -> HazardTileKind.FROST
            "void_foundry", "crimson_spire" -> HazardTileKind.LAVA
            else -> if (rng.nextBoolean()) HazardTileKind.BOOST else HazardTileKind.LAVA
        }
        repeat(hazardCount) { idx ->
            val kind = if (idx == 0) primaryHazard else HazardTileKind.BOOST
            for (attempt in 0 until 12) {
                val hx = wallThickness + 140f + rng.nextFloat() * (worldWidth - wallThickness * 2 - 280f)
                val hy = wallThickness + 120f + rng.nextFloat() * (worldHeight - wallThickness * 2 - 260f)
                if (hypot(hx - playerX, hy - playerY) > 150f && !collidesObstacle(hx, hy, 64f)) {
                    hazardZones.add(FloorHazardZone(hx, hy, 56f, kind))
                    break
                }
            }
        }
    }

    private fun floorHpScale(): Float {
        val f = (floor - 1).coerceAtLeast(0)
        // True late-game compound scaling: F1=1.0x, F3=1.92x, F5=3.24x, F8=5.97x, F12=11.0x
        val base = 1f + f * 0.36f + f * f * 0.05f + if (cursedEnemyEnrage) 0.25f else 0f
        return base * difficulty.enemyHpMult
    }

    private fun floorDmgScale(): Float {
        val affixMult = if (floorAffix == FloorAffix.GLASS_CANNON) 1.20f else 1f
        return (1f + (floor - 1).coerceAtLeast(0) * 0.20f) * difficulty.enemyDmgMult * affixMult
    }

    private fun floorSpeedScale(): Float = (1f + (floor - 1).coerceAtLeast(0) * 0.055f).coerceAtMost(1.85f)

    private fun floorFireCdScale(): Float {
        val affixMult = if (floorAffix == FloorAffix.OVERCLOCK_ARENA) 0.83f else 1f
        return ((1f - (floor - 1).coerceAtLeast(0) * 0.025f) * affixMult).coerceAtLeast(0.68f)
    }

    private fun effectiveManaCost(baseCost: Int): Int {
        val affixMult = if (floorAffix == FloorAffix.LOW_GRAVITY_MANA) 0.75f else 1f
        val relicMult = (1f - relicEnergyCostReduction).coerceAtLeast(0.55f)
        return (baseCost * affixMult * relicMult).roundToInt().coerceAtLeast(0)
    }

    private fun effectiveLuckBonus(): Float = meta.luckBonus + difficulty.luckBonus

    private fun spawnWave(waveIndex: Int) {
        wave = waveIndex
        waveCleared = false
        val isOverlordWave = waveIndex == totalWaves && isOverlordFloor(floor)
        val isEliteBossWave = !isOverlordWave && isEliteBossFloor(floor) && waveIndex == totalWaves
        val hpScale = floorHpScale()
        val dmgScale = floorDmgScale()
        val spdScale = floorSpeedScale()
        cursedEnemyEnrage = false

        val escortPool = listOf(
            EnemyKind.CYBER_DRONE,
            EnemyKind.FROST_ELEMENTAL,
            EnemyKind.SHADOW_ASSASSIN,
            EnemyKind.GOBLIN_BOMBER,
            EnemyKind.SHIELD_JUGGERNAUT,
            EnemyKind.MAGMA_GEOMANCER,
            EnemyKind.FROST_WEAVER,
            EnemyKind.PLASMA_JELLYFISH,
            EnemyKind.PHANTOM_LANTERN
        )

        if (isOverlordWave) {
            val overlordKind = overlordKindForFloor(floor)
            val overlordBaseHp = when (overlordKind) {
                EnemyKind.OVERLORD_SERAPH_AURELIA -> 3850
                EnemyKind.OVERLORD_ABYSS_SELENE -> 3650
                EnemyKind.OVERLORD_ASTRAL_CHRONOS -> 4100
                EnemyKind.OVERLORD_PHANTOM_NYX -> 4250
                else -> 3850
            }
            val overlordHp = (overlordBaseHp * hpScale).toInt()
            val overlordShield = (overlordHp * 0.30f).toInt()
            val bossPos = findClearPosNear(worldWidth * 0.5f, worldHeight * 0.22f, 54f)
            onMonsterEncounter?.invoke(overlordKind)
            enemies.add(
                EnemyEntity(
                    id = nextEntityId++,
                    kind = overlordKind,
                    x = bossPos.first,
                    y = bossPos.second,
                    radius = 54f,
                    hp = overlordHp,
                    maxHp = overlordHp,
                    speed = (138f + floor * 5f).coerceAtMost(230f),
                    contactDamage = (28 * dmgScale).toInt(),
                    scoreValue = 6500 + floor * 1200,
                    isBoss = true,
                    isElite = true,
                    bossTier = BossTier.OVERLORD_BOSS,
                    bossPhase = 1,
                    shieldHp = overlordShield,
                    maxShieldHp = overlordShield,
                    attackTimer = 1.0f,
                    specialTimer = 2.8f
                )
            )
            repeat(2) { idx ->
                val gx = worldWidth * (0.24f + idx * 0.52f)
                val ePos = findClearPosNear(gx, worldHeight * 0.30f, 32f)
                spawnSingleEnemy(escortPool[(floor + idx) % escortPool.size], ePos.first, ePos.second, hpScale, dmgScale, spdScale, false)
            }
            addImpactShake(16f)
            triggerScreenFlash(0xFFFFD166.toInt(), 0.28f)
            showBanner("♛ 终极首领【${bossDisplayName(overlordKind)}】降临！")
            return
        }

        if (isEliteBossWave) {
            val bossKind = eliteBossKindForFloor(floor)
            val bossBaseHp = when (bossKind) {
                EnemyKind.BOSS_OVERLORD -> 1850
                EnemyKind.BOSS_CRIMSON_EMPRESS -> 1700
                EnemyKind.BOSS_VOID_ARCHITECT -> 2050
                EnemyKind.ELITE_LEGACY_VOID_KNIGHT -> 1920
                EnemyKind.ELITE_LEGACY_FROST_LORD -> 1680
                EnemyKind.ELITE_LEGACY_MECHA_TITAN -> 2100
                EnemyKind.ELITE_LEGACY_SHADOW_REAPER -> 1650
                EnemyKind.ELITE_LEGACY_ABYSS_LICH -> 1760
                EnemyKind.ELITE_LEGACY_IRON_JUGGERNAUT -> 2180
                EnemyKind.ELITE_VENOM_MATRIARCH -> 1880
                EnemyKind.ELITE_SOLAR_INQUISITOR -> 2020
                EnemyKind.ELITE_STORM_VALKYRIE -> 1940
                EnemyKind.ELITE_CRYSTAL_DUCHESS -> 1960
                EnemyKind.ELITE_BLOOD_ALCHEMIST -> 2080
                else -> 1850
            }
            val bossHp = (bossBaseHp * hpScale).toInt()
            val bossShield = (bossHp * 0.24f).toInt()
            val bossPos = findClearPosNear(worldWidth * 0.5f, worldHeight * 0.22f, 46f)
            onMonsterEncounter?.invoke(bossKind)
            enemies.add(
                EnemyEntity(
                    id = nextEntityId++,
                    kind = bossKind,
                    x = bossPos.first,
                    y = bossPos.second,
                    radius = 46f,
                    hp = bossHp,
                    maxHp = bossHp,
                    speed = (128f + floor * 6f).coerceAtMost(220f),
                    contactDamage = (22 * dmgScale).toInt(),
                    scoreValue = 2200 + floor * 550,
                    isBoss = true,
                    isElite = true,
                    bossTier = BossTier.ELITE_BOSS,
                    bossPhase = 1,
                    shieldHp = bossShield,
                    maxShieldHp = bossShield,
                    attackTimer = 1.0f,
                    specialTimer = 3.2f
                )
            )
            val escortElite = currentRoomRoute == RoomRouteKind.ELITE_TRIAL
            val escortHpScale = if (escortElite) hpScale * 1.25f else hpScale
            repeat(if (floor >= 6) 2 else 1) { idx ->
                val gx = worldWidth * (0.22f + idx * 0.18f).coerceAtMost(0.84f)
                val ePos = findClearPosNear(gx, worldHeight * 0.30f, 32f)
                spawnSingleEnemy(escortPool[idx % escortPool.size], ePos.first, ePos.second, escortHpScale, dmgScale, spdScale, escortElite)
            }
            addImpactShake(12f)
            showBanner(if (escortElite) "⚠ 精英试炼 · 首领【${bossDisplayName(bossKind)}】率精英护卫降临！" else "⚠ 精英首领【${bossDisplayName(bossKind)}】降临！")
            return
        }

        when (currentRoomRoute) {
            RoomRouteKind.ELITE_TRIAL -> {
                // 100% ELITE-ONLY room: every spawned enemy is strictly elite!
                val elitePool = listOf(
                    EnemyKind.VOID_KNIGHT,
                    EnemyKind.SHADOW_ASSASSIN,
                    EnemyKind.SHIELD_JUGGERNAUT,
                    EnemyKind.ABYSS_NECROMANCER,
                    EnemyKind.MECHA_TURRET,
                    EnemyKind.MAGMA_GEOMANCER,
                    EnemyKind.FROST_WEAVER,
                    EnemyKind.RAIL_SNIPER,
                    EnemyKind.FROST_ELEMENTAL,
                    EnemyKind.TENTACLE_HORROR,
                    EnemyKind.PLASMA_JELLYFISH
                )
                val eliteTotal = (3 + floor / 3).coerceIn(3, 5)
                val valkyrieCount = if (floor >= 5) 2 else 1
                repeat(eliteTotal) { i ->
                    val kind = if (i < valkyrieCount) EnemyKind.ELITE_VALKYRIE else elitePool[rng.nextInt(elitePool.size)]
                    val pos = randomSafeSpawnPos()
                    spawnSingleEnemy(kind, pos.first, pos.second, hpScale * 1.32f, dmgScale * 1.10f, spdScale, true)
                }
                return
            }
            RoomRouteKind.WORKSHOP -> {
                val guardPool = listOf(EnemyKind.CYBER_DRONE, EnemyKind.MECHA_TURRET, EnemyKind.RAIL_SNIPER, EnemyKind.SHIELD_JUGGERNAUT, EnemyKind.CLOCKWORK_SCARAB)
                val cnt = (3 + if (floor >= 5) 1 else 0).coerceIn(3, 4)
                repeat(cnt) {
                    val pos = randomSafeSpawnPos()
                    spawnSingleEnemy(guardPool[rng.nextInt(guardPool.size)], pos.first, pos.second, hpScale, dmgScale, spdScale, false)
                }
                return
            }
            RoomRouteKind.MYSTERY_SHRINE -> {
                val shrinePool = listOf(EnemyKind.SPIRE_CULTIST, EnemyKind.FROST_ELEMENTAL, EnemyKind.ABYSS_NECROMANCER, EnemyKind.FROST_WEAVER, EnemyKind.MAGMA_GEOMANCER, EnemyKind.PHANTOM_LANTERN)
                val cnt = (3 + if (floor >= 5) 1 else 0).coerceIn(3, 4)
                repeat(cnt) {
                    val pos = randomSafeSpawnPos()
                    spawnSingleEnemy(shrinePool[rng.nextInt(shrinePool.size)], pos.first, pos.second, hpScale, dmgScale, spdScale, false)
                }
                return
            }
            RoomRouteKind.TREASURE_VAULT -> {
                val vaultPool = listOf(EnemyKind.GOBLIN_BOMBER, EnemyKind.CRIMSON_SLIME, EnemyKind.VENOM_SPIDER, EnemyKind.SHADOW_ASSASSIN, EnemyKind.CRYSTAL_MIMIC)
                val cnt = (3 + floor / 4).coerceIn(3, 5)
                val hasGuard = floor >= 3
                repeat(cnt) { i ->
                    val kind = if (hasGuard && i == 0) EnemyKind.ELITE_VALKYRIE else vaultPool[rng.nextInt(vaultPool.size)]
                    val pos = randomSafeSpawnPos()
                    spawnSingleEnemy(kind, pos.first, pos.second, hpScale, dmgScale, spdScale, kind == EnemyKind.ELITE_VALKYRIE)
                }
                return
            }
            else -> Unit
        }

        val count = (2 + (floor + 1) / 2 + waveIndex).coerceIn(3, 8)
        // Progressively unlock all non-boss monster archetypes as floors climb!
        val pool = buildList {
            add(EnemyKind.CRIMSON_SLIME)
            add(EnemyKind.CYBER_DRONE)
            add(EnemyKind.SPIRE_CULTIST)
            add(EnemyKind.VENOM_SPIDER)
            add(EnemyKind.GOBLIN_BOMBER)
            add(EnemyKind.TENTACLE_HORROR)
            if (floor >= 2 || waveIndex >= 2) {
                add(EnemyKind.RAIL_SNIPER)
                add(EnemyKind.FROST_ELEMENTAL)
                add(EnemyKind.SHIELD_JUGGERNAUT)
                add(EnemyKind.MAGMA_GEOMANCER)
                add(EnemyKind.FROST_WEAVER)
                add(EnemyKind.PLASMA_JELLYFISH)
                add(EnemyKind.CLOCKWORK_SCARAB)
            }
            if (floor >= 2) {
                add(EnemyKind.VOID_KNIGHT)
                add(EnemyKind.ABYSS_NECROMANCER)
            }
            if (floor >= 3) {
                add(EnemyKind.MECHA_TURRET)
                add(EnemyKind.SHADOW_ASSASSIN)
                add(EnemyKind.PHANTOM_LANTERN)
            }
        }
        val eliteCount = when {
            floor >= 6 && waveIndex == totalWaves -> 2
            floor >= 2 && waveIndex == totalWaves -> 1
            else -> 0
        } + (if (floorAffix == FloorAffix.ELITE_SURGE) 1 else 0)
        repeat(count) { i ->
            val kind = if (i < eliteCount) {
                EnemyKind.ELITE_VALKYRIE
            } else {
                pool[rng.nextInt(pool.size)]
            }
            val pos = randomSafeSpawnPos()
            spawnSingleEnemy(kind, pos.first, pos.second, hpScale, dmgScale, spdScale, kind == EnemyKind.ELITE_VALKYRIE)
        }
    }

    private fun spawnEliteAmbush(count: Int) {
        val hpScale = floorHpScale()
        val dmgScale = floorDmgScale()
        val spdScale = floorSpeedScale()
        repeat(count) {
            val pos = randomSafeSpawnPos()
            spawnSingleEnemy(EnemyKind.ELITE_VALKYRIE, pos.first, pos.second, hpScale, dmgScale, spdScale, true)
        }
    }

    private fun spawnSingleEnemy(
        kind: EnemyKind,
        x: Float,
        y: Float,
        hpScale: Float,
        dmgScale: Float,
        spdScale: Float,
        elite: Boolean
    ) {
        onMonsterEncounter?.invoke(kind)
        enemies.add(buildEnemyEntity(kind, x, y, hpScale, dmgScale, spdScale, elite))
    }

    private fun buildEnemyEntity(
        kind: EnemyKind,
        x: Float,
        y: Float,
        hpScale: Float,
        dmgScale: Float,
        spdScale: Float,
        elite: Boolean
    ): EnemyEntity {
        val baseHp = when (kind) {
            EnemyKind.CRIMSON_SLIME -> 58
            EnemyKind.CYBER_DRONE -> 62
            EnemyKind.SPIRE_CULTIST -> 74
            EnemyKind.RAIL_SNIPER -> 68
            EnemyKind.VOID_KNIGHT -> 122
            EnemyKind.FROST_ELEMENTAL -> 88
            EnemyKind.VENOM_SPIDER -> 66
            EnemyKind.MECHA_TURRET -> 175
            EnemyKind.SHADOW_ASSASSIN -> 86
            EnemyKind.GOBLIN_BOMBER -> 92
            EnemyKind.ABYSS_NECROMANCER -> 112
            EnemyKind.SHIELD_JUGGERNAUT -> 225
            EnemyKind.MAGMA_GEOMANCER -> 104
            EnemyKind.FROST_WEAVER -> 98
            EnemyKind.ELITE_VALKYRIE -> 240
            EnemyKind.BOSS_OVERLORD -> 1850
            EnemyKind.BOSS_CRIMSON_EMPRESS -> 1700
            EnemyKind.BOSS_VOID_ARCHITECT -> 2050
            EnemyKind.ELITE_LEGACY_VOID_KNIGHT -> 1920
            EnemyKind.ELITE_LEGACY_FROST_LORD -> 1680
            EnemyKind.ELITE_LEGACY_MECHA_TITAN -> 2100
            EnemyKind.ELITE_LEGACY_SHADOW_REAPER -> 1650
            EnemyKind.ELITE_LEGACY_ABYSS_LICH -> 1760
            EnemyKind.ELITE_LEGACY_IRON_JUGGERNAUT -> 2180
            EnemyKind.ELITE_VENOM_MATRIARCH -> 1880
            EnemyKind.ELITE_SOLAR_INQUISITOR -> 2020
            EnemyKind.ELITE_STORM_VALKYRIE -> 1940
            EnemyKind.OVERLORD_SERAPH_AURELIA -> 3850
            EnemyKind.OVERLORD_ABYSS_SELENE -> 3650
            EnemyKind.OVERLORD_ASTRAL_CHRONOS -> 4100
            EnemyKind.TENTACLE_HORROR -> 96
            EnemyKind.CRYSTAL_MIMIC -> 128
            EnemyKind.PLASMA_JELLYFISH -> 78
            EnemyKind.CLOCKWORK_SCARAB -> 148
            EnemyKind.PHANTOM_LANTERN -> 84
            EnemyKind.ELITE_CRYSTAL_DUCHESS -> 1960
            EnemyKind.ELITE_BLOOD_ALCHEMIST -> 2080
            EnemyKind.OVERLORD_PHANTOM_NYX -> 4250
        }
        val hpVal = (baseHp * 1.18f * hpScale).toInt()
        val baseSpd = when (kind) {
            // Slow armored/heavy tier (58..96)
            EnemyKind.MECHA_TURRET -> 58f
            EnemyKind.SHIELD_JUGGERNAUT -> 76f
            EnemyKind.ELITE_LEGACY_IRON_JUGGERNAUT -> 82f
            EnemyKind.ELITE_LEGACY_MECHA_TITAN -> 74f
            EnemyKind.VOID_KNIGHT -> 92f
            EnemyKind.BOSS_OVERLORD -> 94f
            EnemyKind.BOSS_VOID_ARCHITECT -> 96f
            EnemyKind.ELITE_SOLAR_INQUISITOR -> 102f
            EnemyKind.CLOCKWORK_SCARAB -> 102f
            // Medium ranged/caster tier (104..148)
            EnemyKind.RAIL_SNIPER -> 104f
            EnemyKind.ABYSS_NECROMANCER -> 106f
            EnemyKind.ELITE_LEGACY_ABYSS_LICH -> 108f
            EnemyKind.MAGMA_GEOMANCER -> 108f
            EnemyKind.TENTACLE_HORROR -> 108f
            EnemyKind.SPIRE_CULTIST -> 112f
            EnemyKind.ELITE_BLOOD_ALCHEMIST -> 112f
            EnemyKind.FROST_WEAVER -> 114f
            EnemyKind.ELITE_LEGACY_FROST_LORD -> 116f
            EnemyKind.FROST_ELEMENTAL -> 118f
            EnemyKind.ELITE_CRYSTAL_DUCHESS -> 118f
            EnemyKind.ELITE_LEGACY_VOID_KNIGHT -> 122f
            EnemyKind.GOBLIN_BOMBER -> 124f
            EnemyKind.PLASMA_JELLYFISH -> 126f
            EnemyKind.ELITE_VENOM_MATRIARCH -> 130f
            EnemyKind.PHANTOM_LANTERN -> 132f
            EnemyKind.CRIMSON_SLIME -> 134f
            EnemyKind.OVERLORD_ASTRAL_CHRONOS -> 134f
            EnemyKind.OVERLORD_SERAPH_AURELIA -> 142f
            EnemyKind.OVERLORD_PHANTOM_NYX -> 146f
            EnemyKind.BOSS_CRIMSON_EMPRESS -> 148f
            EnemyKind.OVERLORD_ABYSS_SELENE -> 152f
            // Fast flanker/assassin tier (162..248)
            EnemyKind.CRYSTAL_MIMIC -> 162f
            EnemyKind.CYBER_DRONE -> 186f
            EnemyKind.ELITE_VALKYRIE -> 194f
            EnemyKind.ELITE_STORM_VALKYRIE -> 198f
            EnemyKind.ELITE_LEGACY_SHADOW_REAPER -> 208f
            EnemyKind.VENOM_SPIDER -> 228f
            EnemyKind.SHADOW_ASSASSIN -> 248f
        }
        val baseDmg = when (kind) {
            EnemyKind.MECHA_TURRET, EnemyKind.SHIELD_JUGGERNAUT -> 17
            EnemyKind.GOBLIN_BOMBER, EnemyKind.ABYSS_NECROMANCER -> 15
            EnemyKind.CLOCKWORK_SCARAB -> 15
            EnemyKind.CRYSTAL_MIMIC -> 16
            EnemyKind.MAGMA_GEOMANCER, EnemyKind.TENTACLE_HORROR -> 14
            EnemyKind.FROST_WEAVER, EnemyKind.PLASMA_JELLYFISH, EnemyKind.PHANTOM_LANTERN -> 13
            EnemyKind.SHADOW_ASSASSIN, EnemyKind.RAIL_SNIPER -> 14
            EnemyKind.ELITE_VALKYRIE -> 17
            EnemyKind.ELITE_CRYSTAL_DUCHESS -> 20
            EnemyKind.ELITE_BLOOD_ALCHEMIST -> 21
            EnemyKind.OVERLORD_PHANTOM_NYX -> 28
            else -> 11
        }
        val radius = when (kind) {
            EnemyKind.OVERLORD_PHANTOM_NYX -> 54f
            EnemyKind.ELITE_CRYSTAL_DUCHESS, EnemyKind.ELITE_BLOOD_ALCHEMIST -> 46f
            EnemyKind.SHIELD_JUGGERNAUT -> 31f
            EnemyKind.MECHA_TURRET, EnemyKind.ELITE_VALKYRIE -> 28f
            EnemyKind.CLOCKWORK_SCARAB -> 25f
            EnemyKind.GOBLIN_BOMBER, EnemyKind.ABYSS_NECROMANCER, EnemyKind.TENTACLE_HORROR -> 24f
            EnemyKind.MAGMA_GEOMANCER, EnemyKind.FROST_WEAVER, EnemyKind.CRYSTAL_MIMIC -> 23f
            EnemyKind.PLASMA_JELLYFISH, EnemyKind.PHANTOM_LANTERN -> 21f
            EnemyKind.VENOM_SPIDER, EnemyKind.SHADOW_ASSASSIN -> 20f
            else -> 22f
        }
        val initShield = when (kind) {
            EnemyKind.SHIELD_JUGGERNAUT -> (hpVal * 0.35f).toInt()
            EnemyKind.CLOCKWORK_SCARAB -> (hpVal * 0.30f).toInt()
            EnemyKind.ABYSS_NECROMANCER -> (hpVal * 0.25f).toInt()
            EnemyKind.CRYSTAL_MIMIC -> (hpVal * 0.20f).toInt()
            else -> 0
        }
        return EnemyEntity(
            id = nextEntityId++,
            kind = kind,
            x = x,
            y = y,
            radius = radius,
            hp = hpVal,
            maxHp = hpVal,
            speed = baseSpd * spdScale,
            contactDamage = (baseDmg * dmgScale).toInt(),
            scoreValue = (if (elite) 480 else 165) + floor * 38,
            isElite = elite,
            shieldHp = initShield,
            maxShieldHp = initShield,
            attackTimer = (1.25f + rng.nextFloat() * 1.15f) * floorFireCdScale(),
            specialTimer = 1.6f + rng.nextFloat() * 1.5f,
            strafeSign = if (rng.nextBoolean()) 1f else -1f
        )
    }

    fun bossDisplayName(kind: EnemyKind): String = when (kind) {
        EnemyKind.BOSS_OVERLORD -> "尖塔剑使·绯刃"
        EnemyKind.BOSS_CRIMSON_EMPRESS -> "猩红魔导·卡蜜拉"
        EnemyKind.BOSS_VOID_ARCHITECT -> "虚空司书·伊芙"
        EnemyKind.ELITE_LEGACY_VOID_KNIGHT -> "赤炎骸骑·雷诺斯"
        EnemyKind.ELITE_LEGACY_FROST_LORD -> "寒霜灵王·瑟琳"
        EnemyKind.ELITE_LEGACY_MECHA_TITAN -> "重装机神·泰坦"
        EnemyKind.ELITE_LEGACY_SHADOW_REAPER -> "暗影收割·夜枭"
        EnemyKind.ELITE_LEGACY_ABYSS_LICH -> "深渊巫妖·莫尔"
        EnemyKind.ELITE_LEGACY_IRON_JUGGERNAUT -> "巨盾牛魔·巴斯特"
        EnemyKind.ELITE_VENOM_MATRIARCH -> "剧毒蛛后·阿莱克涅"
        EnemyKind.ELITE_SOLAR_INQUISITOR -> "炽焰审判官·索尔"
        EnemyKind.ELITE_STORM_VALKYRIE -> "雷鸣女武神·芙蕾雅"
        EnemyKind.OVERLORD_SERAPH_AURELIA -> "炽穹圣裁·奥蕾莉亚"
        EnemyKind.OVERLORD_ABYSS_SELENE -> "永夜月蚀·塞勒涅"
        EnemyKind.OVERLORD_ASTRAL_CHRONOS -> "星穹时序·克洛诺娅"
        EnemyKind.ELITE_CRYSTAL_DUCHESS -> "晶镜公爵·维多利亚"
        EnemyKind.ELITE_BLOOD_ALCHEMIST -> "赤炼药皇·卡西娅"
        EnemyKind.OVERLORD_PHANTOM_NYX -> "永夜幻后·倪克斯"
        else -> "${biome.name}领主"
    }

    private fun findClearPosNear(prefX: Float, prefY: Float, radius: Float): Pair<Float, Float> {
        val minX = wallThickness + radius + 8f
        val maxX = (worldWidth - wallThickness - radius - 8f).coerceAtLeast(minX)
        val minY = wallThickness + radius + 8f
        val maxY = (worldHeight - wallThickness - radius - 8f).coerceAtLeast(minY)
        val px = prefX.coerceIn(minX, maxX)
        val py = prefY.coerceIn(minY, maxY)
        if (!collidesObstacle(px, py, radius + 4f)) return px to py
        for (ring in 1..14) {
            val r = ring * 28f
            for (k in 0 until 16) {
                val a = k * (PI.toFloat() * 2f / 16f)
                val cx = (px + cos(a) * r).coerceIn(minX, maxX)
                val cy = (py + sin(a) * r).coerceIn(minY, maxY)
                if (!collidesObstacle(cx, cy, radius + 4f)) return cx to cy
            }
        }
        return (worldWidth * 0.5f) to (worldHeight * 0.5f)
    }

    private fun randomSafeSpawnPos(): Pair<Float, Float> {
        repeat(15) {
            val sx = wallThickness + 70f + rng.nextFloat() * (worldWidth - wallThickness * 2 - 140f)
            val sy = wallThickness + 70f + rng.nextFloat() * (worldHeight - wallThickness * 2 - 140f)
            if (hypot(sx - playerX, sy - playerY) > 220f && !collidesObstacle(sx, sy, 28f)) {
                return sx to sy
            }
        }
        return findClearPosNear(worldWidth * 0.5f, worldHeight * 0.22f, 28f)
    }

    fun clearActiveInputs() {
        moveInputX = 0f
        moveInputY = 0f
        aimInputX = 0f
        aimInputY = 0f
        aimStickDistance = 0f
        isManualAiming = false
        aimInCancelZone = false
        isFiringInput = false
        chargeRatio = 0f
        pendingAutoTapShot = false
        pendingReleaseShot = false
        feedback?.onStopAttacking()
    }

    fun step(rawDt: Float) {
        if (isPaused || runSummary != null || !rawDt.isFinite() || rawDt <= 0f) return
        val dt = rawDt.coerceIn(0.0005f, 0.033f)
        elapsedTime += dt

        // Screen FX & shake always animate even during brief hit-stop so impacts feel snappy, not frozen!
        val shakeDecay = exp((-14.0 * dt)).toFloat()
        screenShake = if (screenShake < 0.15f) 0f else screenShake * shakeDecay
        camKickX *= shakeDecay
        camKickY *= shakeDecay
        playerHurtFlash = max(0f, playerHurtFlash - dt * 3.2f)
        playerBloodOverlay = max(0f, playerBloodOverlay - dt * 0.65f)
        shieldBreakFlash = max(0f, shieldBreakFlash - dt * 3.6f)
        screenFlashAlpha = max(0f, screenFlashAlpha - dt * 6.5f)
        weaponRecoil = max(0f, weaponRecoil - dt * 7.5f)
        meleeSwingTimer = max(0f, meleeSwingTimer - dt)
        attackPoseTimer = max(0f, attackPoseTimer - dt)
        skillPoseTimer = max(0f, skillPoseTimer - dt)
        if (skillPoseTimer <= 0f) isUltimateSkillPose = false
        dashPoseTimer = max(0f, dashPoseTimer - dt)
        weaponSwapAnimTimer = max(0f, weaponSwapAnimTimer - dt)

        // Hit-stop micro-freeze on heavy impacts, crits, kills, and taking hits
        if (hitStopTimer > 0f) {
            hitStopTimer = max(0f, hitStopTimer - dt)
            return
        }

        // Combo decay
        if (comboTimer > 0f) {
            comboTimer -= dt
            if (comboTimer <= 0f) comboCount = 0
        }

        // Cooldowns & timers
        invulnTimer = max(0f, invulnTimer - dt)
        fireCooldown = max(0f, fireCooldown - dt)
        skillCooldown = max(0f, skillCooldown - dt)
        skillActiveTimer = max(0f, skillActiveTimer - dt)
        skill2Cooldown = max(0f, skill2Cooldown - dt)
        skill2ActiveTimer = max(0f, skill2ActiveTimer - dt)
        dashCooldown = max(0f, dashCooldown - dt)
        dashActiveTimer = max(0f, dashActiveTimer - dt)
        if (bannerTimer > 0f) {
            bannerTimer -= dt
            if (bannerTimer <= 0f) bannerMessage = null
        }

        // Shield & energy passive regeneration
        if (shieldRegenDelay > 0f) {
            shieldRegenDelay -= dt
        } else if (shield < maxShield) {
            val shieldRelicCount = ownedRelics.count { it.effect == RelicEffectType.SHIELD_REGEN_UP || it.secondaryEffect == RelicEffectType.SHIELD_REGEN_UP }
            val defResMult = if (hasDefenseResonance()) 1.5f else 1f
            shieldRegenCarry += dt * (10f + shieldRelicCount * 5f) * defResMult * (1f + meta.bonusShieldRegenPct)
            if (shieldRegenCarry >= 1f) {
                val add = shieldRegenCarry.toInt()
                shield = min(maxShield, shield + add)
                shieldRegenCarry -= add
            }
        }
        if (energy < maxEnergy) {
            val petRegenMult = if (petSpec.abilityType == PetAbilityType.HOLY_HEAL_HYMN) {
                1.10f + (resolvedPetLevel - 1) * 0.01f
            } else 1f
            energyRegenCarry += dt * 1.0f * meta.energyRegenMult * (1f + relicEnergyRegenBonus) * petRegenMult
            if (energyRegenCarry >= 1f) {
                val add = energyRegenCarry.toInt()
                energy = min(maxEnergy, energy + add)
                energyRegenCarry -= add
            }
        }

        if (killSpeedBurstTimer > 0f) killSpeedBurstTimer = max(0f, killSpeedBurstTimer - dt)
        if (tempoRampTimer > 0f) {
            tempoRampTimer = max(0f, tempoRampTimer - dt)
            if (tempoRampTimer <= 0f) tempoRampStacks = 0
        }

        if (iceyaComboTimer > 0f) {
            iceyaComboTimer = max(0f, iceyaComboTimer - dt)
            if (iceyaComboTimer <= 0f) iceyaComboStep = 0
        }
        if (luminaOverheatTimer > 0f) {
            luminaOverheatTimer = max(0f, luminaOverheatTimer - dt)
            if (luminaOverheatTimer <= 0f) luminaOverheatStacks = 0
        }

        lavaTickTimer = max(0f, lavaTickTimer - dt)
        frostHazardSlowTimer = max(0f, frostHazardSlowTimer - dt)
        boostHazardTimer = max(0f, boostHazardTimer - dt)
        perfectDodgeBuffTimer = max(0f, perfectDodgeBuffTimer - dt)
        astralSetBuffTimer = max(0f, astralSetBuffTimer - dt)
        skillAtkBuffTimer = max(0f, skillAtkBuffTimer - dt).also { if (it <= 0f) skillAtkBuffPct = 0f }
        skillCritBuffTimer = max(0f, skillCritBuffTimer - dt).also { if (it <= 0f) skillCritBuffPct = 0f }
        skillCritDmgBuffTimer = max(0f, skillCritDmgBuffTimer - dt).also { if (it <= 0f) skillCritDmgBuffPct = 0f }
        skillFireRateBuffTimer = max(0f, skillFireRateBuffTimer - dt).also { if (it <= 0f) skillFireRateBuffPct = 0f }
        skillMoveSpeedBuffTimer = max(0f, skillMoveSpeedBuffTimer - dt).also { if (it <= 0f) skillMoveSpeedBuffPct = 0f }
        skillDamageReduceTimer = max(0f, skillDamageReduceTimer - dt).also { if (it <= 0f) skillDamageReducePct = 0f }
        skillTriElementTimer = max(0f, skillTriElementTimer - dt)
        skillZeroManaTimer = max(0f, skillZeroManaTimer - dt)
        skillReflectBurstTimer = max(0f, skillReflectBurstTimer - dt).also { if (it <= 0f) skillReflectBurstDmg = 0 }

        updatePhantomBombs(dt)
        updateTemporaryObstacles(dt)
        updateTemporaryHazardZones(dt)
        updatePlayerMovement(dt)
        updateSkinFxParticles(dt)
        updateAimAndFire(dt)
        updatePet(dt)
        updateTeammateAssistFire(dt)
        updateBossTelegraphs(dt)
        updateEnemies(dt)
        updateProjectiles(dt)
        updatePickups(dt)
        updateVisualFx(dt)
        checkWaveProgression()

        // Smooth camera tracking with Sovereign Overlord camera lead
        val activeOverlord = enemies.firstOrNull { it.hp > 0 && it.bossTier == BossTier.OVERLORD_BOSS }
        val targetCamX: Float
        val targetCamY: Float
        val camRate: Double
        if (activeOverlord != null) {
            val odx = activeOverlord.x - playerX
            val ody = activeOverlord.y - playerY
            val odist = hypot(odx, ody).coerceAtLeast(1f)
            val pull = min(odist * 0.26f, 195f)
            targetCamX = (playerX + (odx / odist) * pull).coerceIn(wallThickness + 80f, worldWidth - wallThickness - 80f)
            targetCamY = (playerY + (ody / odist) * pull).coerceIn(wallThickness + 80f, worldHeight - wallThickness - 80f)
            camRate = -7.5
        } else {
            targetCamX = playerX
            targetCamY = playerY
            camRate = -11.0
        }
        val camLerp = (1f - exp((camRate * dt)).toFloat()).coerceIn(0f, 1f)
        cameraX += (targetCamX - cameraX) * camLerp
        cameraY += (targetCamY - cameraY) * camLerp
    }

    private fun updatePhantomBombs(dt: Float) {
        val iter = phantomBombs.iterator()
        while (iter.hasNext()) {
            val b = iter.next()
            b.timer -= dt
            if (b.timer <= 0f) {
                projectiles.removeAll { !it.fromPlayer && hypot(it.x - b.x, it.y - b.y) <= 135f }
                val dmg = (78 * totalAtkMultiplier()).toInt().coerceAtLeast(18)
                damageEnemiesInRadius(b.x, b.y, 135f, dmg, 0xFF2DD4BF.toInt(), true)
                hitImpacts.add(HitImpactFx(b.x, b.y, 0f, 135f, 0xFF2DD4BF.toInt(), true, 0.25f, 0.25f))
                spawnBurst(b.x, b.y, 0xFF2DD4BF.toInt(), 20)
                floatingTexts.add(FloatingText(b.x, b.y - 26f, text = "幻影爆裂!", colorHex = 0xFF2DD4BF.toInt(), isCrit = true, life = 0.72f))
                iter.remove()
            }
        }
    }

    private fun updateTemporaryObstacles(dt: Float) {
        val iter = obstacles.iterator()
        while (iter.hasNext()) {
            val o = iter.next()
            if (o.lifeTimer > 0f) {
                o.lifeTimer -= dt
                if (o.lifeTimer <= 0f) {
                    spawnBurst(o.x + o.w / 2f, o.y + o.h / 2f, 0xFF38BDF8.toInt(), 8)
                    iter.remove()
                }
            }
        }
    }

    private fun updateTemporaryHazardZones(dt: Float) {
        val iter = hazardZones.iterator()
        while (iter.hasNext()) {
            val hz = iter.next()
            if (hz.lifeTimer > 0f) {
                hz.lifeTimer -= dt
                if (hz.lifeTimer <= 0f) {
                    val burstCol = when (hz.kind) {
                        HazardTileKind.LAVA -> 0xFFFF6B35.toInt()
                        HazardTileKind.FROST -> 0xFF67E8F9.toInt()
                        HazardTileKind.BOOST -> 0xFF34D399.toInt()
                    }
                    spawnBurst(hz.x, hz.y, burstCol, 6)
                    iter.remove()
                }
            }
        }
    }

    private fun addTemporaryHazardZone(x: Float, y: Float, radius: Float, kind: HazardTileKind, duration: Float) {
        if (hazardZones.size >= 10) {
            val oldestTempIdx = hazardZones.indexOfFirst { it.lifeTimer > 0f }
            if (oldestTempIdx >= 0) hazardZones.removeAt(oldestTempIdx) else return
        }
        val zx = x.coerceIn(wallThickness + 68f, worldWidth - wallThickness - 68f)
        val zy = y.coerceIn(wallThickness + 68f, worldHeight - wallThickness - 68f)
        hazardZones.add(FloorHazardZone(zx, zy, radius, kind, lifeTimer = duration))
        val col = when (kind) {
            HazardTileKind.LAVA -> 0xFFFF6B35.toInt()
            HazardTileKind.FROST -> 0xFF67E8F9.toInt()
            HazardTileKind.BOOST -> 0xFF34D399.toInt()
        }
        spawnBurst(zx, zy, col, 12)
    }

    private fun updatePlayerMovement(dt: Float) {
        // Check floor hazard/boost zones under the player
        for (hz in hazardZones.toList()) {
            if (hypot(playerX - hz.x, playerY - hz.y) < hz.radius) {
                when (hz.kind) {
                    HazardTileKind.LAVA -> {
                        if (dashActiveTimer <= 0f && lavaTickTimer <= 0f) {
                            lavaTickTimer = 0.65f
                            damagePlayer(5 + floor, playerAimAngle + PI.toFloat())
                            spawnBurst(playerX, playerY + 14f, 0xFFFF6B35.toInt(), 6)
                        }
                    }
                    HazardTileKind.FROST -> {
                        frostHazardSlowTimer = 0.25f
                        if (particles.size < 110 && rng.nextFloat() < dt * 10f) {
                            particles.add(
                                ParticleFx(
                                    x = playerX + (rng.nextFloat() - 0.5f) * 20f,
                                    y = playerY + 20f,
                                    vx = (rng.nextFloat() - 0.5f) * 32f,
                                    vy = -22f - rng.nextFloat() * 18f,
                                    size = 4.5f,
                                    colorHex = 0xFFBAE6FD.toInt(),
                                    life = 0.28f,
                                    maxLife = 0.28f,
                                    isStreak = false,
                                    drag = 3.5f
                                )
                            )
                        }
                    }
                    HazardTileKind.BOOST -> {
                        boostHazardTimer = 0.35f
                    }
                }
            }
        }

        val rawMag = hypot(moveInputX, moveInputY)
        moveMagnitude = rawMag.coerceIn(0f, 1f)
        val terrainMult = when {
            boostHazardTimer > 0f -> 1.24f
            frostHazardSlowTimer > 0f -> 0.74f
            else -> 1f
        }
        val skill2SpeedMult = if (isSkillActiveById("sk_sword_domain")) 1.26f else 1f
        val astralMult = if (astralSetBuffTimer > 0f) 1.15f else 1f
        val killHasteMult = if (killSpeedBurstTimer > 0f) 1f + relicKillSpeedBonus else 1f
        val skillMoveMult = 1f + if (skillMoveSpeedBuffTimer > 0f) skillMoveSpeedBuffPct else 0f
        val maxSpd = hero.moveSpeed * meta.moveSpeedMult * (1f + relicMoveSpeedBonus) * terrainMult * skill2SpeedMult * astralMult * killHasteMult * skillMoveMult

        // Center-rest deadzone (~8dp center zone): dragging stick to center OR releasing immediately stops the hero
        val centerDeadzone = 0.20f

        if (dashActiveTimer > 0f) {
            val dashSpd = maxSpd * 2.55f
            playerVelX = dashDirX * dashSpd
            playerVelY = dashDirY * dashSpd
        } else if (moveMagnitude >= centerDeadzone) {
            val dirX = moveInputX / rawMag.coerceAtLeast(0.001f)
            val dirY = moveInputY / rawMag.coerceAtLeast(0.001f)
            // Remap [centerDeadzone..1] -> [0.18..1] so edge-of-deadzone feels crisp and proportional
            val effectiveMag = ((moveMagnitude - centerDeadzone) / (1f - centerDeadzone)).coerceIn(0.18f, 1f)
            val targetSpeed = maxSpd * effectiveMag

            val curSpeed = hypot(playerVelX, playerVelY)
            val initLaunchSpeed = maxSpd * 0.34f * effectiveMag
            val dot = if (curSpeed > 1f) (playerVelX * dirX + playerVelY * dirY) / curSpeed else 1f

            if (curSpeed < initLaunchSpeed || dot < 0.25f) {
                // Reverse-pull or sharp cutback (>75°): cancel opposite inertia IMMEDIATELY (zero forward slide!)
                // and launch crisply in the new stick direction before accelerating up to max speed
                playerVelX = dirX * initLaunchSpeed
                playerVelY = dirY * initLaunchSpeed
            } else {
                // Continuing or gently curving: steer velocity cleanly onto (dirX, dirY) while ramping speed smoothly
                val accelStep = maxSpd * 1.45f * dt
                val nextSpeed = when {
                    curSpeed < targetSpeed -> min(targetSpeed, curSpeed + accelStep)
                    curSpeed > targetSpeed -> max(targetSpeed, curSpeed - accelStep * 2.4f)
                    else -> targetSpeed
                }
                playerVelX = dirX * nextSpeed
                playerVelY = dirY * nextSpeed
            }
        } else {
            // Instant standstill when stick is returned to center or released
            playerVelX = 0f
            playerVelY = 0f
        }

        val vx = playerVelX
        val vy = playerVelY
        val curSpeed = hypot(vx, vy)
        playerSpeedRatio = (curSpeed / maxSpd.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val isDashing = dashActiveTimer > 0f || dashPoseTimer > 0f
        val isMoving = curSpeed > 18f || moveMagnitude >= centerDeadzone

        // Direct, snappy combat action states (no artificial WALK transition)
        playerActionState = when {
            skillPoseTimer > 0f -> PlayerActionState.SKILL
            isDashing -> PlayerActionState.DASH
            attackPoseTimer > 0f -> PlayerActionState.ATTACK
            isMoving -> PlayerActionState.RUN
            else -> PlayerActionState.IDLE
        }

        if (isMoving || isDashing) {
            playerAnimTime += dt * (8.8f + playerSpeedRatio * 3.4f)
        }

        if (vx < -10f) playerFacingLeft = true else if (vx > 10f) playerFacingLeft = false

        val nextX = (playerX + vx * dt).coerceIn(wallThickness + 20f, worldWidth - wallThickness - 20f)
        if (!collidesObstacle(nextX, playerY, 18f)) {
            playerX = nextX
        } else {
            playerVelX = 0f
        }
        val nextY = (playerY + vy * dt).coerceIn(wallThickness + 20f, worldHeight - wallThickness - 20f)
        if (!collidesObstacle(playerX, nextY, 18f)) {
            playerY = nextY
        } else {
            playerVelY = 0f
        }

        // Subtle footstep dust puffs while moving/dashing so ground motion feels alive
        if (isMoving || isDashing) {
            footstepTimer -= dt
            if (footstepTimer <= 0f) {
                footstepTimer = if (isDashing || playerSpeedRatio >= 0.72f) 0.11f else 0.17f
                val dustColor = if (boostHazardTimer > 0f) 0xFF00F0FF.toInt()
                else if (isDashing || playerSpeedRatio >= 0.72f) HeroCatalog.skinById(skinId).palette.glow
                else 0xFFB8B0D4.toInt()
                particles.add(
                    ParticleFx(
                        x = playerX + (rng.nextFloat() - 0.5f) * 14f,
                        y = playerY + 26f,
                        vx = -vx * 0.15f + (rng.nextFloat() - 0.5f) * 28f,
                        vy = -12f - rng.nextFloat() * 18f,
                        size = if (isDashing || playerSpeedRatio >= 0.72f) 5.5f else 4f,
                        colorHex = dustColor,
                        life = 0.24f,
                        maxLife = 0.24f,
                        isStreak = false,
                        drag = 4.5f
                    )
                )
            }
        } else {
            footstepTimer = 0f
        }

        // Speed afterimage ghosts when dashing or sprinting at full speed
        if (dashActiveTimer > 0f || boostHazardTimer > 0f || (isMoving && playerSpeedRatio >= 0.80f)) {
            afterimageTimer -= dt
            val interval = if (dashActiveTimer > 0f) 0.028f else 0.095f
            if (afterimageTimer <= 0f && afterimages.size < 16) {
                afterimageTimer = interval
                val poseIdx = HeroPoseMapper.resolveFrameIndex(skinId, playerActionState, isUltimateSkillPose)
                val ghostLife = if (dashActiveTimer > 0f) 0.22f else 0.14f
                afterimages.add(
                    AfterimageGhost(
                        x = playerX,
                        y = playerY,
                        facingLeft = playerFacingLeft,
                        poseIndex = poseIdx,
                        colorHex = HeroCatalog.skinById(skinId).palette.glow,
                        life = ghostLife,
                        maxLife = ghostLife
                    )
                )
            }
        } else {
            afterimageTimer = 0f
        }
    }

    private fun updateAimAndFire(dt: Float) {
        val wpn = activeWeapon
        val traj = wpn.template.trajectory
        val aimMag = hypot(aimInputX, aimInputY)
        if (aimMag > 0.14f) {
            playerAimAngle = atan2(aimInputY, aimInputX)
            playerFacingLeft = aimInputX < -0.1f
        } else if (isFiringInput) {
            val nearest = findNearestEnemy(playerX, playerY, wpn.template.range.coerceAtLeast(640f))
            if (nearest != null) {
                playerAimAngle = atan2(nearest.y - playerY, nearest.x - playerX)
                playerFacingLeft = nearest.x < playerX
            }
        }

        // Charge build-up while dragging CHARGE_BEAM weapons
        if (traj == WeaponTrajectory.CHARGE_BEAM && isManualAiming && !aimInCancelZone) {
            val awakeBranch = if (wpn.isSignature) wpn.awakeningBranch else 0
            val chargeDuration = when {
                wpn.template.signatureHeroId == "seraphina" && awakeBranch == 1 -> 0.82f / 1.45f
                wpn.template.signatureHeroId == "seraphina" -> 0.76f
                else -> 0.82f
            }
            chargeRatio = (chargeRatio + dt / chargeDuration).coerceIn(0f, 1f)
        } else if (!isManualAiming) {
            chargeRatio = 0f
        }

        // Handle Brawl Stars quick auto-aim tap
        if (pendingAutoTapShot) {
            pendingAutoTapShot = false
            if (fireCooldown <= 0f) {
                fireActiveWeapon(
                    overrideAngle = releaseShotAngle,
                    distRatio = releaseShotDistRatio,
                    chargeAmt = releaseShotCharge
                )
            }
            return
        }

        // Handle Brawl Stars release-to-fire (CHARGE_BEAM / LOB_THROW / TERRAIN_SHAPER)
        if (pendingReleaseShot) {
            pendingReleaseShot = false
            if (fireCooldown <= 0f) {
                fireActiveWeapon(
                    overrideAngle = releaseShotAngle,
                    distRatio = releaseShotDistRatio,
                    chargeAmt = releaseShotCharge
                )
            }
            return
        }

        val shouldFire = !traj.releaseToFire && (isFiringInput || aimMag > 0.24f)
        if (!shouldFire && wasFiringLastFrame) {
            feedback?.onStopAttacking()
        }
        wasFiringLastFrame = shouldFire

        if (shouldFire && fireCooldown <= 0f) {
            val distRatio = if (aimStickDistance > 0.15f) aimStickDistance else 0.72f
            fireActiveWeapon(overrideAngle = playerAimAngle, distRatio = distRatio, chargeAmt = 0.5f)
        }
    }

    private fun rerollNextMultishotBonus() {
        val guaranteed = relicMultishotChance.toInt().coerceAtLeast(0)
        val frac = (relicMultishotChance - guaranteed).coerceIn(0f, 0.999f)
        nextRelicMultishotBonus = guaranteed + if (frac > 0f && rng.nextFloat() < frac) 1 else 0
    }

    fun isBoomerangWeapon(tpl: com.example.game.catalog.WeaponTemplate): Boolean =
        tpl.id == "wpn_neon_chakram" || tpl.name.contains("轮")

    fun computeEffectiveSpreadRad(wpn: WeaponInstance, totalCount: Int): Float {
        if (totalCount <= 1) return 0f
        val baseDeg = wpn.template.spreadDeg
        val extra = (totalCount - wpn.template.projectileCount).coerceAtLeast(0)
        val deg = when {
            baseDeg > 0.5f -> (baseDeg + extra * 5f).coerceAtMost(76f)
            wpn.template.trajectory == WeaponTrajectory.CHARGE_BEAM -> ((totalCount - 1) * 6.5f).coerceIn(6.5f, 30f)
            else -> ((totalCount - 1) * 8f).coerceIn(8f, 38f)
        }
        return Math.toRadians(deg.toDouble()).toFloat()
    }

    /**
     * Canonical single source of truth shared by BOTH live floor aim preview rendering
     * (`drawAimTrajectoryPreview`) and actual weapon firing (`fireActiveWeapon`).
     */
    fun computeAimTrajectoryPlan(
        aimAngle: Float = playerAimAngle,
        distRatio: Float = if (aimStickDistance > 0.15f) aimStickDistance else 0.72f,
        chargeAmt: Float = chargeRatio
    ): AimTrajectoryPlan {
        val wpn = activeWeapon
        val tpl = wpn.template
        val traj = tpl.trajectory
        val overdrive = isOverdriveSkillActive()
        val awakeBranch = if (wpn.isSignature) wpn.awakeningBranch else 0
        val sigHero = tpl.signatureHeroId
        val luminaFastAwake = sigHero == "lumina" && awakeBranch == 1
        val novaSplitAwake = sigHero == "nova" && awakeBranch == 1
        val iceyaTwinAwake = sigHero == "iceya" && awakeBranch == 1
        val lilithStormAwake = sigHero == "lilith" && awakeBranch == 1
        val kurohaFanAwake = sigHero == "kuroha" && awakeBranch == 1
        val seraphFastAwake = sigHero == "seraphina" && awakeBranch == 1
        val isLuminaPistols = sigHero == "lumina"
        val isIceyaKatana = sigHero == "iceya"
        val isLilithScythe = sigHero == "lilith"
        val isSeraphLance = sigHero == "seraphina"
        val isNovaStaff = sigHero == "nova"
        val isKurohaKunai = sigHero == "kuroha"
        val isBoomerang = isBoomerangWeapon(tpl)
        val supremePassive = tpl.supremePassive

        val guaranteedRelic = relicMultishotChance.toInt().coerceAtLeast(0)
        val fracRelic = (relicMultishotChance - guaranteedRelic).coerceIn(0f, 0.999f)
        val procRelicBonus = if (fracRelic > 0f && nextRelicMultishotBonus > guaranteedRelic) 1 else 0
        val staticBonus = (if (overdrive || isSkillActiveById("sk_lumina_ammo_overdrive")) 1 else 0) +
            (if (luminaFastAwake) 1 else 0) +
            (if (novaSplitAwake) 2 else 0) +
            (if (kurohaFanAwake) 2 else 0)
        val guaranteedCount = (wpn.effectiveProjectileCount + guaranteedRelic + staticBonus).coerceAtLeast(1)
        val actualCount = (guaranteedCount + procRelicBonus).coerceAtLeast(1)
        val hasChanceGhostShot = fracRelic > 0f && procRelicBonus == 0

        val effectiveRange = tpl.range * (1f + relicBulletSpeedBonus)
        val effectiveSpreadRad = computeEffectiveSpreadRad(wpn, actualCount)
        val baseArcRadius = if (tpl.type == WeaponType.SCYTHE) 128f else 106f
        val meleeArcRadius = baseArcRadius * (1f + relicBulletSpeedBonus * 0.5f) * (if (lilithStormAwake) 1.35f else 1f)
        val hasRicochet = WeaponAffix.RICOCHET in wpn.affixes
        val bounceCount = when {
            traj == WeaponTrajectory.MELEE_CLEAVE || traj == WeaponTrajectory.LOB_THROW || traj == WeaponTrajectory.TERRAIN_SHAPER || traj == WeaponTrajectory.CURVED_WAVE -> 0
            else -> max(if (isKurohaKunai && kurohaFanAwake) 1 else 0, if (hasRicochet) 1 else 0)
        }
        val autoHoming = traj == WeaponTrajectory.HOMING_SEEKER || novaSplitAwake || isNovaStaff || WeaponAffix.HOMING in wpn.affixes
        val waveAmp = if (isBoomerang) 125f else if (isNovaStaff) 190f else 280f
        val rayLen = when (traj) {
            WeaponTrajectory.CHARGE_BEAM -> effectiveRange * (0.85f + chargeAmt.coerceIn(0f, 1f) * 0.35f)
            else -> effectiveRange
        }

        val mainRays = ArrayList<AimRaySpec>(actualCount)
        val secondaryRays = ArrayList<AimRaySpec>()
        val chanceGhostRays = ArrayList<AimRaySpec>()
        val lobTargets = ArrayList<AimLobTargetSpec>()
        val chanceGhostLobTargets = ArrayList<AimLobTargetSpec>()

        fun buildLobTarget(angle: Float, dist: Float, blastR: Float, isTerrain: Boolean, isGhost: Boolean): AimLobTargetSpec {
            val pad = if (isTerrain) 36f else 24f
            val tx = (playerX + cos(angle) * dist).coerceIn(wallThickness + pad, worldWidth - wallThickness - pad)
            val ty = (playerY + sin(angle) * dist).coerceIn(wallThickness + pad, worldHeight - wallThickness - pad)
            return AimLobTargetSpec(tx, ty, blastR, isTerrain, isGhost)
        }

        when {
            isLilithScythe -> {
                val scytheSpread = computeEffectiveSpreadRad(wpn, actualCount)
                for (i in 0 until actualCount) {
                    val off = if (actualCount <= 1) 0f else (i.toFloat() / (actualCount - 1).toFloat() - 0.5f) * scytheSpread
                    mainRays.add(
                        AimRaySpec(
                            angleRad = aimAngle + off,
                            length = 420f,
                            waveAmplitude = 105f,
                            isBoomerang = true
                        )
                    )
                }
                if (hasChanceGhostShot) {
                    val gSpread = computeEffectiveSpreadRad(wpn, actualCount + 1)
                    chanceGhostRays.add(
                        AimRaySpec(
                            angleRad = aimAngle + gSpread * 0.5f,
                            length = 420f,
                            waveAmplitude = 105f,
                            isBoomerang = true,
                            isChanceGhost = true
                        )
                    )
                }
            }
            traj == WeaponTrajectory.MELEE_CLEAVE -> {
                if (isIceyaKatana && iceyaComboStep == 2) {
                    val iaidoCount = max(2, actualCount)
                    val iaidoSpread = max(0.28f, computeEffectiveSpreadRad(wpn, iaidoCount))
                    for (i in 0 until iaidoCount) {
                        val off = (i.toFloat() / (iaidoCount - 1).toFloat() - 0.5f) * iaidoSpread
                        mainRays.add(AimRaySpec(aimAngle + off, 520f))
                    }
                }
                if (iceyaTwinAwake) {
                    for (side in floatArrayOf(-0.18f, 0.18f)) {
                        secondaryRays.add(AimRaySpec(aimAngle + side, 425f, isBonusSecondary = true))
                    }
                }
                if (supremePassive == SupremeWeaponPassive.DIMENSIONAL_RIFT_SLASH) {
                    for (side in floatArrayOf(-0.22f, 0.22f)) {
                        secondaryRays.add(AimRaySpec(aimAngle + side, 585f, isBonusSecondary = true))
                    }
                }
            }
            traj == WeaponTrajectory.LOB_THROW || traj == WeaponTrajectory.TERRAIN_SHAPER -> {
                val isTerrain = traj == WeaponTrajectory.TERRAIN_SHAPER
                val maxTargets = if (isTerrain) 3 else 4
                val n = actualCount.coerceAtMost(maxTargets)
                val throwDist = (effectiveRange * distRatio.coerceIn(if (isTerrain) 0.30f else 0.28f, 1.0f))
                    .coerceIn(if (isTerrain) 120f else 130f, effectiveRange)
                val blastR = if (isTerrain) 104f else 110f
                val lobSpread = if (n <= 1) 0f else computeEffectiveSpreadRad(wpn, n).coerceAtLeast((n - 1) * 0.14f)
                for (i in 0 until n) {
                    val off = if (n <= 1) 0f else (i.toFloat() / (n - 1).toFloat() - 0.5f) * lobSpread
                    lobTargets.add(buildLobTarget(aimAngle + off, throwDist, blastR, isTerrain, isGhost = false))
                }
                if (hasChanceGhostShot && n < maxTargets) {
                    val gSpread = computeEffectiveSpreadRad(wpn, n + 1).coerceAtLeast(n * 0.14f)
                    chanceGhostLobTargets.add(buildLobTarget(aimAngle + gSpread * 0.5f, throwDist, blastR, isTerrain, isGhost = true))
                }
            }
            traj == WeaponTrajectory.CURVED_WAVE -> {
                for (i in 0 until actualCount) {
                    val off = if (actualCount <= 1) 0f else (i.toFloat() / (actualCount - 1).toFloat() - 0.5f) * effectiveSpreadRad
                    mainRays.add(
                        AimRaySpec(
                            angleRad = aimAngle + off,
                            length = if (isBoomerang) 440f else rayLen,
                            wavePhase = if (i % 2 == 0) 0f else PI.toFloat(),
                            waveAmplitude = waveAmp,
                            isBoomerang = isBoomerang,
                            isHoming = !isBoomerang && autoHoming
                        )
                    )
                }
                if (hasChanceGhostShot) {
                    val gSpread = computeEffectiveSpreadRad(wpn, actualCount + 1)
                    chanceGhostRays.add(
                        AimRaySpec(
                            angleRad = aimAngle + gSpread * 0.5f,
                            length = if (isBoomerang) 440f else rayLen,
                            wavePhase = if (actualCount % 2 == 0) 0f else PI.toFloat(),
                            waveAmplitude = waveAmp,
                            isBoomerang = isBoomerang,
                            isHoming = !isBoomerang && autoHoming,
                            isChanceGhost = true
                        )
                    )
                }
            }
            else -> {
                for (i in 0 until actualCount) {
                    val off = if (actualCount <= 1) 0f else (i.toFloat() / (actualCount - 1).toFloat() - 0.5f) * effectiveSpreadRad
                    mainRays.add(
                        AimRaySpec(
                            angleRad = aimAngle + off,
                            length = rayLen,
                            isHoming = autoHoming && !(isKurohaKunai && kurohaFanAwake),
                            bounces = bounceCount
                        )
                    )
                }
                if (hasChanceGhostShot) {
                    val gSpread = computeEffectiveSpreadRad(wpn, actualCount + 1)
                    chanceGhostRays.add(
                        AimRaySpec(
                            angleRad = aimAngle + gSpread * 0.5f,
                            length = rayLen,
                            isHoming = autoHoming && !(isKurohaKunai && kurohaFanAwake),
                            isChanceGhost = true,
                            bounces = bounceCount
                        )
                    )
                }
            }
        }

        // Secondary bonus rays (charged notes, supreme missiles, periodic homing missiles, Lumina finisher)
        if (traj == WeaponTrajectory.CHARGE_BEAM && isSeraphLance && seraphFastAwake && chargeAmt >= 0.85f) {
            for (side in floatArrayOf(-0.28f, 0.28f)) {
                secondaryRays.add(AimRaySpec(aimAngle + side, 520f, isHoming = true, isBonusSecondary = true))
            }
        }
        val luminaFinisherInterval = if (luminaFastAwake) 4 else 6
        if (isLuminaPistols && (luminaShotCycle + 1) % luminaFinisherInterval == 0) {
            secondaryRays.add(AimRaySpec(aimAngle, 520f, isHoming = true, isBonusSecondary = true))
        }
        if (supremePassive == SupremeWeaponPassive.INFINITE_NOVA_VOLLEY) {
            for (side in floatArrayOf(-0.32f, 0.32f)) {
                secondaryRays.add(AimRaySpec(aimAngle + side, 540f, isHoming = true, isBonusSecondary = true))
            }
        }
        if (isLuminaPistols && awakeBranch == 2 && (attackShotsCounter + 1) % 2 == 0) {
            secondaryRays.add(AimRaySpec(aimAngle, 520f, isHoming = true, isBonusSecondary = true))
        }
        if (relicPeriodicHomingTier > 0 && (attackShotsCounter + 1) % 3 == 0) {
            repeat(relicPeriodicHomingTier.coerceAtMost(3)) { mIdx ->
                val off = if (mIdx % 2 == 0) 0.45f else -0.45f
                secondaryRays.add(AimRaySpec(aimAngle + off, 500f, isHoming = true, isBonusSecondary = true))
            }
        }

        return AimTrajectoryPlan(
            trajectory = traj,
            mainCount = actualCount,
            guaranteedCount = guaranteedCount,
            hasChanceGhostShot = hasChanceGhostShot,
            effectiveRange = effectiveRange,
            effectiveSpreadRad = effectiveSpreadRad,
            meleeArcRadius = meleeArcRadius,
            meleeIs360 = isLilithScythe,
            mainRays = mainRays,
            secondaryRays = secondaryRays,
            chanceGhostRays = chanceGhostRays,
            lobTargets = lobTargets,
            chanceGhostLobTargets = chanceGhostLobTargets
        )
    }

    private fun fireActiveWeapon(
        overrideAngle: Float = playerAimAngle,
        distRatio: Float = 0.72f,
        chargeAmt: Float = 0.5f
    ) {
        playerAimAngle = overrideAngle
        val wpn = activeWeapon
        val traj = wpn.template.trajectory
        val overdrive = isOverdriveSkillActive()
        val zeroMana = overdrive || skillZeroManaTimer > 0f
        val cost = if (zeroMana) 0 else effectiveManaCost(wpn.effectiveEnergyCost)
        attackPoseTimer = 0.24f
        playerActionState = PlayerActionState.ATTACK
        if (cost > energy) {
            fireCooldown = 0.34f
            weaponRecoil = 0.55f
            spawnMuzzleFlash(playerAimAngle, 0xFF00F0FF.toInt(), 14f)
            spawnPlayerProjectile(
                angle = playerAimAngle,
                damage = (wpn.effectiveDamage * totalAtkMultiplier() * 0.38f).toInt().coerceAtLeast(6),
                speed = 610f * (1f + relicBulletSpeedBonus),
                life = 0.54f,
                colorHex = 0xFF38BDF8.toInt(),
                affixes = wpn.affixes,
                isLaser = false
            )
            val nowMs = System.nanoTime() / 1_000_000L
            if (nowMs - lastNoManaBannerMs >= 2500L) {
                lastNoManaBannerMs = nowMs
                floatingTexts.add(FloatingText(playerX, playerY - 38f, text = "蓝量不足", colorHex = 0xFF38BDF8.toInt(), isCrit = false, life = 0.72f))
                feedback?.onUiClick("error")
            } else {
                feedback?.onAttack(isMelee = false)
            }
            return
        }
        energy -= cost

        // Snapshot canonical trajectory plan BEFORE incrementing shot counters so preview == fired shot 1:1
        val plan = computeAimTrajectoryPlan(overrideAngle, distRatio, chargeAmt)
        val awakeBranch = if (wpn.isSignature) wpn.awakeningBranch else 0
        val sigHero = wpn.template.signatureHeroId
        val supremePassive = wpn.template.supremePassive
        val luminaFastAwake = sigHero == "lumina" && awakeBranch == 1
        val iceyaTwinAwake = sigHero == "iceya" && awakeBranch == 1
        val iceyaArmorAwake = sigHero == "iceya" && awakeBranch == 2
        val lilithStormAwake = sigHero == "lilith" && awakeBranch == 1
        val lilithBloodAwake = sigHero == "lilith" && awakeBranch == 2
        val kurohaFanAwake = sigHero == "kuroha" && awakeBranch == 1
        val seraphFastAwake = sigHero == "seraphina" && awakeBranch == 1
        val seraphJudgeAwake = sigHero == "seraphina" && awakeBranch == 2

        val isLuminaPistols = sigHero == "lumina"
        if (isLuminaPistols) {
            luminaOverheatStacks = (luminaOverheatStacks + 1).coerceAtMost(10)
            luminaOverheatTimer = 2.0f
            luminaBarrelSide = -luminaBarrelSide
            luminaShotCycle++
        }
        val luminaOverheatBonus = if (isLuminaPistols) min(0.22f, luminaOverheatStacks * 0.025f) else 0f
        val tempoBonus = if (WeaponAffix.TEMPO_RAMP in wpn.affixes) (tempoRampStacks * 0.02f).coerceAtMost(0.20f) else 0f

        val rateMult = (
            meta.fireRateMult *
                (1f + relicFireRateBonus +
                    luminaOverheatBonus +
                    tempoBonus +
                    (if (overdrive) 0.65f else 0f) +
                    (if (skillFireRateBuffTimer > 0f) skillFireRateBuffPct else 0f) +
                    (if (isSkillActiveById("sk_sword_domain")) 0.28f else 0f) +
                    (if (luminaFastAwake) 0.22f else 0f) +
                    (if (floorAffix == FloorAffix.OVERCLOCK_ARENA) 0.20f else 0f))
            ).coerceAtLeast(0.5f)
        fireCooldown = (wpn.effectiveFireInterval / rateMult).coerceAtLeast(0.085f)

        val isSeraphLance = sigHero == "seraphina"
        val isSeraphCharged = isSeraphLance && chargeAmt >= 0.85f
        val chargeDmgScale = when {
            isSeraphCharged -> 2.15f * (if (seraphJudgeAwake) 1.35f else 1f)
            traj == WeaponTrajectory.CHARGE_BEAM -> (0.85f + chargeAmt.coerceIn(0f, 1f) * 1.30f)
            else -> 1f
        }
        val awakeDmgMult = when {
            iceyaArmorAwake -> 1.24f
            lilithBloodAwake -> 1.20f
            else -> 1f
        }
        val dmgBase = (wpn.effectiveDamage * totalAtkMultiplier() * chargeDmgScale * awakeDmgMult).toInt().coerceAtLeast(1)
        val isMelee = traj == WeaponTrajectory.MELEE_CLEAVE
        val isIceyaKatana = sigHero == "iceya"
        val isLilithScythe = sigHero == "lilith"
        val slashStyleTag = when {
            wpn.template.baseRarity == WeaponRarity.SUPREME -> 4
            isLilithScythe || wpn.template.id == "wpn_blood_greatsword" -> 3
            wpn.template.bulletVisual == BulletVisualKind.FLAME_CRESCENT -> 2
            wpn.template.bulletVisual == BulletVisualKind.FROST_PETAL_WAVE -> 1
            else -> 0
        }
        var iceyaIaidoTriggered = false

        // Tactile recoil & directional camera punch on every attack
        weaponRecoil = 1f
        val kickStrength = when (traj) {
            WeaponTrajectory.CHARGE_BEAM, WeaponTrajectory.TERRAIN_SHAPER -> 5.2f
            WeaponTrajectory.MELEE_CLEAVE, WeaponTrajectory.SPREAD_FAN, WeaponTrajectory.LOB_THROW -> 3.6f
            else -> 1.8f
        }
        addImpactShake(
            shake = if (isMelee) 3.4f else if (traj == WeaponTrajectory.CHARGE_BEAM || traj == WeaponTrajectory.LOB_THROW) 3.8f else 1.5f,
            kickX = -cos(playerAimAngle) * kickStrength,
            kickY = -sin(playerAimAngle) * kickStrength
        )
        when {
            isMelee && wpn.template.type == WeaponType.SCYTHE -> feedback?.onHeavyAttack("heavy_melee")
            traj == WeaponTrajectory.CHARGE_BEAM || wpn.template.type == WeaponType.LASER -> feedback?.onHeavyAttack("laser")
            wpn.template.type == WeaponType.STAFF -> feedback?.onHeavyAttack("magic")
            else -> feedback?.onAttack(isMelee = isMelee)
        }

        if (isMelee) {
            swingFlip = !swingFlip
            meleeSwingTimer = 0.14f
            val arcRadius = plan.meleeArcRadius
            if (isLilithScythe) {
                slashArcs.add(SlashArc(playerX, playerY, playerAimAngle, arcRadius * 1.15f, 0xFFFF2E63.toInt(), 0.24f, 0.24f, slashStyleTag))
                slashArcs.add(SlashArc(playerX, playerY, playerAimAngle + PI.toFloat(), arcRadius * 1.15f, 0xFFFF4D6D.toInt(), 0.24f, 0.24f, slashStyleTag))
            } else {
                slashArcs.add(SlashArc(playerX, playerY, playerAimAngle, arcRadius, wpn.template.colorHex, 0.18f, 0.18f, slashStyleTag))
            }
            val parryR = if (isLilithScythe) arcRadius * 1.15f else arcRadius
            val sliced = projectiles.filter { p -> !p.fromPlayer && p.motionKind != ProjectileMotionKind.LOB_ARC && hypot(p.x - playerX, p.y - playerY) < parryR }
            for (b in sliced) {
                spawnDirectionalSparks(b.x, b.y, playerAimAngle, 0xFFFFFFFF.toInt(), 5, 240f)
            }
            if (sliced.isNotEmpty()) {
                projectiles.removeAll(sliced.toSet())
                if (lilithStormAwake) {
                    shield = min(maxShield, shield + 5 * sliced.size.coerceAtMost(4))
                }
                feedback?.onBulletParry()
            }
            val meleeAffixes = buildList {
                addAll(wpn.affixes)
                if (lilithStormAwake && WeaponAffix.IGNITE !in this) add(WeaponAffix.IGNITE)
                if (lilithBloodAwake && WeaponAffix.EXECUTIONER !in this) add(WeaponAffix.EXECUTIONER)
            }
            damageEnemiesInCone(playerX, playerY, playerAimAngle, arcRadius, dmgBase, meleeAffixes, wpn.template.colorHex)
            if (isIceyaKatana) {
                iceyaComboStep = (iceyaComboStep % 3) + 1
                iceyaComboTimer = 1.6f
                if (iceyaComboStep == 3) {
                    iceyaIaidoTriggered = true
                    val poseIdx = HeroPoseMapper.resolveFrameIndex(skinId, PlayerActionState.DASH, false)
                    afterimages.add(AfterimageGhost(playerX, playerY, playerFacingLeft, poseIdx, 0xFF67E8F9.toInt(), 0.26f, 0.26f))
                    val lungeX = (playerX + cos(playerAimAngle) * 28f).coerceIn(wallThickness + 20f, worldWidth - wallThickness - 20f)
                    val lungeY = (playerY + sin(playerAimAngle) * 28f).coerceIn(wallThickness + 20f, worldHeight - wallThickness - 20f)
                    if (!collidesObstacle(lungeX, lungeY, 18f)) {
                        playerX = lungeX
                        playerY = lungeY
                    }
                    slashArcs.add(SlashArc(playerX, playerY, playerAimAngle + 0.35f, arcRadius * 1.28f, 0xFF67E8F9.toInt(), 0.28f, 0.28f, slashStyleTag))
                    slashArcs.add(SlashArc(playerX, playerY, playerAimAngle - 0.35f, arcRadius * 1.28f, 0xFF00F0FF.toInt(), 0.28f, 0.28f, slashStyleTag))
                    val iaidoDmg = (dmgBase * 1.45f).toInt().coerceAtLeast(12)
                    val iaidoRays = if (plan.mainRays.isNotEmpty()) plan.mainRays else listOf(
                        AimRaySpec(playerAimAngle - 0.14f, 520f),
                        AimRaySpec(playerAimAngle + 0.14f, 520f)
                    )
                    for (ray in iaidoRays) {
                        projectiles.add(
                            Projectile(
                                x = playerX + cos(ray.angleRad) * 22f,
                                y = playerY + sin(ray.angleRad) * 22f,
                                vx = cos(ray.angleRad) * 860f,
                                vy = sin(ray.angleRad) * 860f,
                                radius = 15f,
                                damage = iaidoDmg,
                                fromPlayer = true,
                                colorHex = wpn.template.colorHex,
                                life = 0.62f,
                                piercing = true,
                                frost = true,
                                crit = true,
                                visualKind = wpn.template.bulletVisual,
                                accentColorHex = wpn.template.visualStyle.accentHex
                            )
                        )
                    }
                    floatingTexts.add(FloatingText(playerX, playerY - 46f, text = "✦ 居合三连!", colorHex = 0xFF67E8F9.toInt(), isCrit = true, life = 0.72f))
                }
            }
            if (iceyaTwinAwake) {
                for (side in floatArrayOf(-0.18f, 0.18f)) {
                    val waveAng = playerAimAngle + side
                    projectiles.add(
                        Projectile(
                            x = playerX + cos(waveAng) * 20f,
                            y = playerY + sin(waveAng) * 20f,
                            vx = cos(waveAng) * 760f,
                            vy = sin(waveAng) * 760f,
                            radius = 12f,
                            damage = (dmgBase * 0.72f).toInt().coerceAtLeast(10),
                            fromPlayer = true,
                            colorHex = 0xFF67E8F9.toInt(),
                            life = 0.56f,
                            piercing = true,
                            frost = true,
                            visualKind = wpn.template.bulletVisual,
                            accentColorHex = wpn.template.visualStyle.accentHex
                        )
                    )
                }
            }
        } else {
            val flashSize = when (traj) {
                WeaponTrajectory.CHARGE_BEAM -> 26f + chargeAmt * 18f
                WeaponTrajectory.LOB_THROW, WeaponTrajectory.TERRAIN_SHAPER -> 28f
                WeaponTrajectory.SPREAD_FAN -> 26f
                else -> 20f
            }
            if (isLuminaPistols) {
                val sideAng = playerAimAngle + (PI.toFloat() * 0.5f) * luminaBarrelSide
                val mx = playerX + cos(playerAimAngle) * 32f + cos(sideAng) * 9f
                val my = playerY + sin(playerAimAngle) * 24f + sin(sideAng) * 9f
                muzzleFlashes.add(MuzzleFlashFx(mx, my, playerAimAngle, flashSize, wpn.template.colorHex, 0.065f, 0.065f))
            } else {
                spawnMuzzleFlash(playerAimAngle, wpn.template.colorHex, flashSize)
            }
            spawnDirectionalSparks(
                playerX + cos(playerAimAngle) * 28f,
                playerY + sin(playerAimAngle) * 24f,
                playerAimAngle,
                wpn.template.colorHex,
                if (traj == WeaponTrajectory.SPREAD_FAN || traj == WeaponTrajectory.CHARGE_BEAM) 7 else 3,
                210f
            )
        }

        val projSpeed = wpn.template.projectileSpeed * (1f + relicBulletSpeedBonus)
        val effectiveRange = plan.effectiveRange
        when {
            isLilithScythe -> {
                for (ray in plan.mainRays) {
                    projectiles.add(
                        Projectile(
                            x = playerX + cos(ray.angleRad) * 24f,
                            y = playerY + sin(ray.angleRad) * 24f,
                            vx = cos(ray.angleRad) * 560f,
                            vy = sin(ray.angleRad) * 560f,
                            radius = 18f,
                            damage = dmgBase,
                            fromPlayer = true,
                            colorHex = wpn.template.colorHex,
                            life = 1.05f,
                            maxLife = 1.05f,
                            piercing = true,
                            vampiric = true,
                            executioner = true,
                            ignite = lilithStormAwake || WeaponAffix.IGNITE in wpn.affixes,
                            motionKind = ProjectileMotionKind.BOOMERANG,
                            waveAmplitude = ray.waveAmplitude.coerceAtLeast(105f),
                            visualKind = wpn.template.bulletVisual,
                            signatureTag = SignatureSpecialTag.LILITH_BOOMERANG_SCYTHE,
                            accentColorHex = wpn.template.visualStyle.accentHex
                        )
                    )
                }
            }
            iceyaIaidoTriggered -> Unit
            traj == WeaponTrajectory.LOB_THROW -> {
                for (target in plan.lobTargets) {
                    val dist = hypot(target.targetX - playerX, target.targetY - playerY)
                    val flightTime = (dist / projSpeed.coerceAtLeast(360f)).coerceIn(0.32f, 0.78f)
                    val ang = atan2(target.targetY - playerY, target.targetX - playerX)
                    spawnPlayerProjectile(
                        angle = ang,
                        damage = dmgBase,
                        speed = projSpeed,
                        life = flightTime,
                        colorHex = wpn.template.colorHex,
                        affixes = wpn.affixes,
                        isLaser = false,
                        motionKind = ProjectileMotionKind.LOB_ARC,
                        targetX = target.targetX,
                        targetY = target.targetY,
                        explosionRadius = target.blastRadius
                    )
                }
            }
            traj == WeaponTrajectory.TERRAIN_SHAPER -> {
                for (target in plan.lobTargets) {
                    val dist = hypot(target.targetX - playerX, target.targetY - playerY)
                    val flightTime = (dist / projSpeed.coerceAtLeast(380f)).coerceIn(0.28f, 0.65f)
                    val ang = atan2(target.targetY - playerY, target.targetX - playerX)
                    spawnPlayerProjectile(
                        angle = ang,
                        damage = dmgBase,
                        speed = projSpeed,
                        life = flightTime,
                        colorHex = wpn.template.colorHex,
                        affixes = wpn.affixes,
                        isLaser = false,
                        motionKind = ProjectileMotionKind.TERRAIN_CRYSTAL,
                        targetX = target.targetX,
                        targetY = target.targetY,
                        explosionRadius = target.blastRadius
                    )
                }
            }
            traj == WeaponTrajectory.CURVED_WAVE -> {
                val isNovaStaff = wpn.template.signatureHeroId == "nova"
                for (ray in plan.mainRays) {
                    val life = if (ray.isBoomerang) 1.25f else (effectiveRange / projSpeed.coerceAtLeast(150f))
                    spawnPlayerProjectile(
                        angle = ray.angleRad,
                        damage = dmgBase,
                        speed = projSpeed,
                        life = life,
                        colorHex = wpn.template.colorHex,
                        affixes = wpn.affixes,
                        isLaser = false,
                        motionKind = if (ray.isBoomerang) ProjectileMotionKind.BOOMERANG else ProjectileMotionKind.SINE_WAVE,
                        wavePhase = ray.wavePhase,
                        waveAmplitude = ray.waveAmplitude,
                        signatureTag = if (isNovaStaff) SignatureSpecialTag.NOVA_STAR_MARK else SignatureSpecialTag.NONE
                    )
                }
            }
            traj == WeaponTrajectory.CHARGE_BEAM -> {
                for (ray in plan.mainRays) {
                    val life = (effectiveRange * (0.85f + chargeAmt * 0.35f)) / projSpeed.coerceAtLeast(200f)
                    spawnPlayerProjectile(
                        angle = ray.angleRad,
                        damage = dmgBase,
                        speed = projSpeed * (0.95f + chargeAmt * 0.35f),
                        life = life,
                        colorHex = wpn.template.colorHex,
                        affixes = wpn.affixes,
                        isLaser = true,
                        bonusRadius = chargeAmt * 6f + (if (isSeraphCharged) 9f else 0f),
                        forceCrit = chargeAmt >= 0.92f || isSeraphCharged,
                        signatureTag = when {
                            isSeraphCharged -> SignatureSpecialTag.SERAPHINA_HOLY_CHARGED
                            isSeraphLance -> SignatureSpecialTag.SERAPHINA_HOLY_LIGHT
                            else -> SignatureSpecialTag.NONE
                        }
                    )
                }
                if (isSeraphCharged && seraphFastAwake) {
                    for (side in floatArrayOf(-0.28f, 0.28f)) {
                        val a = playerAimAngle + side
                        projectiles.add(
                            Projectile(
                                x = playerX + cos(a) * 20f,
                                y = playerY + sin(a) * 20f,
                                vx = cos(a) * 680f,
                                vy = sin(a) * 680f,
                                radius = 10f,
                                damage = (dmgBase * 0.42f).toInt().coerceAtLeast(10),
                                fromPlayer = true,
                                colorHex = 0xFFFFE58F.toInt(),
                                life = 1.15f,
                                homing = true,
                                motionKind = ProjectileMotionKind.HOMING,
                                visualKind = BulletVisualKind.HARP_NOTE_LANCE,
                                accentColorHex = 0xFF67E8F9.toInt()
                            )
                        )
                    }
                }
            }
            else -> {
                val isKurohaKunai = wpn.template.signatureHeroId == "kuroha"
                for (ray in plan.mainRays) {
                    val life = effectiveRange / projSpeed.coerceAtLeast(100f)
                    spawnPlayerProjectile(
                        angle = ray.angleRad,
                        damage = dmgBase,
                        speed = projSpeed,
                        life = life,
                        colorHex = wpn.template.colorHex,
                        affixes = wpn.affixes,
                        isLaser = wpn.template.type == WeaponType.LASER,
                        motionKind = when {
                            ray.bounces > 0 -> ProjectileMotionKind.WALL_BOUNCE
                            ray.isHoming -> ProjectileMotionKind.HOMING
                            else -> ProjectileMotionKind.LINEAR
                        },
                        signatureTag = if (isKurohaKunai) SignatureSpecialTag.KUROHA_THUNDER_KUNAI else SignatureSpecialTag.NONE,
                        bouncesRemaining = ray.bounces
                    )
                }
            }
        }

        // Lumina overheat finisher grenade shell (6th shot, or 4th shot with Branch 1)
        val luminaFinisherInterval = if (luminaFastAwake) 4 else 6
        if (isLuminaPistols && luminaShotCycle % luminaFinisherInterval == 0) {
            val gDmg = (dmgBase * 1.55f).toInt().coerceAtLeast(16)
            projectiles.add(
                Projectile(
                    x = playerX + cos(playerAimAngle) * 22f,
                    y = playerY + sin(playerAimAngle) * 22f,
                    vx = cos(playerAimAngle) * 620f,
                    vy = sin(playerAimAngle) * 620f,
                    radius = 11f,
                    damage = gDmg,
                    fromPlayer = true,
                    colorHex = 0xFFFF6B35.toInt(),
                    life = 1.25f,
                    homing = true,
                    ignite = true,
                    explosionRadius = 92f,
                    motionKind = ProjectileMotionKind.HOMING,
                    visualKind = BulletVisualKind.HOMING_MISSILE,
                    signatureTag = SignatureSpecialTag.LUMINA_OVERHEAT_FINISHER
                )
            )
        }

        // Balanced periodic homing micro-missile relic (every 3rd attack) + Lumina Branch 2 awakening
        attackShotsCounter++
        if (supremePassive == SupremeWeaponPassive.DIMENSIONAL_RIFT_SLASH) {
            projectiles.removeAll { !it.fromPlayer && hypot(it.x - playerX, it.y - playerY) <= 130f }
            for (side in floatArrayOf(-0.22f, 0.22f)) {
                val wa = playerAimAngle + side
                projectiles.add(
                    Projectile(
                        x = playerX + cos(wa) * 24f, y = playerY + sin(wa) * 24f,
                        vx = cos(wa) * 900f, vy = sin(wa) * 900f,
                        radius = 16f, damage = (dmgBase * 0.85f).toInt().coerceAtLeast(16),
                        fromPlayer = true, colorHex = 0xFFFFE066.toInt(), life = 0.65f,
                        piercing = true, crit = true, visualKind = BulletVisualKind.SUPREME_PRISM_BLADE,
                        accentColorHex = 0xFF67E8F9.toInt()
                    )
                )
            }
        }
        if (supremePassive == SupremeWeaponPassive.INFINITE_NOVA_VOLLEY) {
            for (side in floatArrayOf(-0.32f, 0.32f)) {
                val wa = playerAimAngle + side
                projectiles.add(
                    Projectile(
                        x = playerX + cos(wa) * 20f, y = playerY + sin(wa) * 20f,
                        vx = cos(wa) * 760f, vy = sin(wa) * 760f,
                        radius = 10f, damage = (dmgBase * 0.72f).toInt().coerceAtLeast(14),
                        fromPlayer = true, colorHex = 0xFFFFE066.toInt(), life = 1.15f,
                        homing = true, motionKind = ProjectileMotionKind.HOMING,
                        visualKind = BulletVisualKind.ARCANE_STAR,
                        accentColorHex = 0xFFFF5E8A.toInt()
                    )
                )
            }
        }
        if (supremePassive == SupremeWeaponPassive.TITAN_WORLD_BREAKER) {
            projectiles.removeAll { !it.fromPlayer && hypot(it.x - playerX, it.y - playerY) <= 145f }
            damageEnemiesInRadius(playerX, playerY, 115f, (dmgBase * 0.55f).toInt().coerceAtLeast(14), 0xFFFFE066.toInt(), false)
            hitImpacts.add(HitImpactFx(playerX, playerY, 0f, 115f, 0xFFFFE066.toInt(), true, 0.24f, 0.24f))
        }
        if (wpn.template.signatureHeroId == "lumina" && awakeBranch == 2 && attackShotsCounter % 2 == 0) {
            val missileDmg = (dmgBase * 0.90f).toInt().coerceAtLeast(14)
            projectiles.add(
                Projectile(
                    x = playerX + cos(playerAimAngle) * 20f,
                    y = playerY + sin(playerAimAngle) * 20f,
                    vx = cos(playerAimAngle) * 580f,
                    vy = sin(playerAimAngle) * 580f,
                    radius = 9f,
                    damage = missileDmg,
                    fromPlayer = true,
                    colorHex = 0xFFFF4D6D.toInt(),
                    life = 1.25f,
                    homing = true,
                    ignite = true,
                    motionKind = ProjectileMotionKind.HOMING,
                    visualKind = BulletVisualKind.HOMING_MISSILE
                )
            )
        }
        if (relicPeriodicHomingTier > 0 && attackShotsCounter % 3 == 0) {
            val roll = resolveCritRoll(totalCritRateFor(wpn.affixes), baseCritDamageMult())
            val missileDmg = ((dmgBase * 0.55f) * if (roll.first) roll.second else 1f).toInt().coerceAtLeast(10)
            repeat(relicPeriodicHomingTier.coerceAtMost(3)) { mIdx ->
                val mAngle = playerAimAngle + (if (mIdx % 2 == 0) 0.45f else -0.45f)
                projectiles.add(
                    Projectile(
                        x = playerX + cos(mAngle) * 18f,
                        y = playerY + sin(mAngle) * 18f,
                        vx = cos(mAngle) * 520f,
                        vy = sin(mAngle) * 520f,
                        radius = 7.5f,
                        damage = missileDmg,
                        fromPlayer = true,
                        colorHex = 0xFF00F0FF.toInt(),
                        life = 1.25f,
                        homing = true,
                        crit = roll.first,
                        overcritTier = roll.third,
                        motionKind = ProjectileMotionKind.HOMING,
                        visualKind = BulletVisualKind.HOMING_MISSILE
                    )
                )
            }
        }
        rerollNextMultishotBonus()
    }

    private fun spawnMuzzleFlash(angle: Float, colorHex: Int, size: Float) {
        val mx = playerX + cos(angle) * 34f
        val my = playerY + sin(angle) * 26f
        muzzleFlashes.add(MuzzleFlashFx(mx, my, angle, size, colorHex, 0.065f, 0.065f))
    }

    private fun spawnPlayerProjectile(
        angle: Float,
        damage: Int,
        speed: Float,
        life: Float,
        colorHex: Int,
        affixes: List<WeaponAffix>,
        isLaser: Boolean,
        motionKind: ProjectileMotionKind = ProjectileMotionKind.LINEAR,
        targetX: Float = playerX,
        targetY: Float = playerY,
        wavePhase: Float = 0f,
        waveAmplitude: Float = 0f,
        explosionRadius: Float = 0f,
        bonusRadius: Float = 0f,
        forceCrit: Boolean = false,
        signatureTag: SignatureSpecialTag = SignatureSpecialTag.NONE,
        bouncesRemaining: Int = 0
    ) {
        val critRoll = resolveCritRoll(totalCritRateFor(affixes), baseCritDamageMult(), forceCrit)
        val isCrit = critRoll.first
        val finalDmg = if (isCrit) (damage * critRoll.second).toInt() else damage
        val overcritTier = critRoll.third
        val triElem = skillTriElementTimer > 0f
        val baseRadius = when {
            isLaser -> 10f
            motionKind == ProjectileMotionKind.LOB_ARC || motionKind == ProjectileMotionKind.TERRAIN_CRYSTAL -> 11f
            motionKind == ProjectileMotionKind.BOOMERANG -> 12f
            WeaponAffix.COLOSSAL in affixes -> 11f
            else -> 7.5f
        }
        val extraFrost = (if ("frost_star" in meta.activeSetFourPieceIds) 0.20f else 0f) +
            (if (activeWeapon.isSignature && activeWeapon.template.signatureHeroId == "nova" && activeWeapon.awakeningBranch == 1) 0.28f else 0f)
        val frostProc = triElem || WeaponAffix.FROSTBITE in affixes ||
            ((relicFrostProcChance + extraFrost) > 0f && rng.nextFloat() < (relicFrostProcChance + extraFrost).coerceAtMost(0.95f))
        val burnProc = triElem || WeaponAffix.IGNITE in affixes || (relicBurnProcChance > 0f && rng.nextFloat() < relicBurnProcChance)
        val novaChainAwake = activeWeapon.isSignature && activeWeapon.template.signatureHeroId == "nova" && activeWeapon.awakeningBranch == 2
        val novaSplitAwake = activeWeapon.isSignature && activeWeapon.template.signatureHeroId == "nova" && activeWeapon.awakeningBranch == 1
        val sx = playerX + cos(angle) * 22f
        val sy = playerY + sin(angle) * 22f
        val tpl = activeWeapon.template
        val visualKind = when {
            motionKind == ProjectileMotionKind.LOB_ARC &&
                tpl.bulletVisual != BulletVisualKind.MORTAR_SHELL &&
                tpl.bulletVisual != BulletVisualKind.METEOR_COMET &&
                tpl.bulletVisual != BulletVisualKind.SPIRIT_LANTERN_FLAME &&
                tpl.bulletVisual != BulletVisualKind.VOID_SINGULARITY_CORE -> BulletVisualKind.MORTAR_SHELL
            motionKind == ProjectileMotionKind.TERRAIN_CRYSTAL &&
                tpl.bulletVisual != BulletVisualKind.CRYSTAL_ORB &&
                tpl.bulletVisual != BulletVisualKind.SHOCKWAVE_FIST_HAMMER -> BulletVisualKind.CRYSTAL_ORB
            motionKind == ProjectileMotionKind.BOOMERANG &&
                tpl.bulletVisual != BulletVisualKind.NEON_CHAKRAM &&
                tpl.bulletVisual != BulletVisualKind.SOLAR_SAW_WHEEL &&
                tpl.bulletVisual != BulletVisualKind.CELESTIAL_GLYPH_RING &&
                tpl.bulletVisual != BulletVisualKind.REAPER_SCYTHE_DISC &&
                tpl.bulletVisual != BulletVisualKind.SUPREME_PRISM_BLADE -> BulletVisualKind.NEON_CHAKRAM
            else -> tpl.bulletVisual
        }
        val isNovaStaff = tpl.signatureHeroId == "nova"
        val isKurohaKunai = tpl.signatureHeroId == "kuroha"
        val supremePierce = tpl.supremePassive == SupremeWeaponPassive.THUNDER_SAKURA_STORM ||
            tpl.supremePassive == SupremeWeaponPassive.HEAVENLY_JUDGMENT_RAY
        val relicPierce = relicPierceAllChance > 0f && rng.nextFloat() < relicPierceAllChance
        val hasRicochet = WeaponAffix.RICOCHET in affixes
        val finalMotion = if (hasRicochet && motionKind == ProjectileMotionKind.LINEAR) ProjectileMotionKind.WALL_BOUNCE else motionKind
        val finalBounces = max(bouncesRemaining, if (hasRicochet) 1 else 0)
        val finalExplosion = if (explosionRadius > 0f) explosionRadius else if (WeaponAffix.EXPLOSIVE in affixes) 68f else 0f
        projectiles.add(
            Projectile(
                x = sx,
                y = sy,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed,
                radius = baseRadius + bonusRadius,
                damage = finalDmg,
                fromPlayer = true,
                colorHex = if (tpl.baseRarity == WeaponRarity.SUPREME) 0xFFFFE066.toInt() else colorHex,
                life = life,
                maxLife = life,
                piercing = isLaser || isKurohaKunai || supremePierce || relicPierce || motionKind == ProjectileMotionKind.BOOMERANG || WeaponAffix.PIERCING in affixes,
                homing = novaSplitAwake || isNovaStaff || motionKind == ProjectileMotionKind.HOMING || WeaponAffix.HOMING in affixes,
                frost = frostProc,
                ignite = burnProc,
                chainLightning = triElem || novaChainAwake || WeaponAffix.CHAIN_LIGHTNING in affixes,
                crit = isCrit,
                vampiric = WeaponAffix.VAMPIRIC in affixes || isVampiricSkillActive(),
                executioner = WeaponAffix.EXECUTIONER in affixes,
                isLaser = isLaser,
                motionKind = finalMotion,
                startX = sx,
                startY = sy,
                targetX = targetX,
                targetY = targetY,
                wavePhase = wavePhase,
                waveAmplitude = waveAmplitude,
                explosionRadius = finalExplosion,
                visualKind = visualKind,
                bouncesRemaining = finalBounces,
                overcritTier = overcritTier,
                signatureTag = signatureTag,
                accentColorHex = tpl.visualStyle.accentHex
            )
        )
    }

    private fun updateSkinFxParticles(dt: Float) {
        val style = skinSpec.fxStyle
        if (style == SkinFxStyle.NONE) return
        skinIdleFlourishTimer = (skinIdleFlourishTimer + dt) % 3.2f
        if (particles.size >= 115) return
        skinTrailTimer -= dt
        val isMoving = playerSpeedRatio > 0.25f || dashActiveTimer > 0f
        if (skinTrailTimer <= 0f) {
            skinTrailTimer = if (isMoving) 0.14f else 0.34f
            val col = when (style) {
                SkinFxStyle.SAKURA_BLOSSOM -> 0xFFFFB7D5.toInt()
                SkinFxStyle.GLACIAL_CROWN -> 0xFFBAE6FD.toInt()
                SkinFxStyle.CYBER_STARLIGHT -> if (rng.nextBoolean()) 0xFF67E8F9.toInt() else 0xFFFF9BB3.toInt()
                SkinFxStyle.SOLAR_SERAPH -> 0xFFFFD166.toInt()
                SkinFxStyle.AURORA_CRYSTAL -> if (rng.nextBoolean()) 0xFF7DD3FC.toInt() else 0xFFE9D5FF.toInt()
                SkinFxStyle.CELESTIAL_GALAXY -> if (rng.nextBoolean()) 0xFFC084FC.toInt() else 0xFFFFE58F.toInt()
                SkinFxStyle.SACRED_ROSE -> if (rng.nextBoolean()) 0xFFFFD6E0.toInt() else 0xFFFFE599.toInt()
                SkinFxStyle.BLOOD_MOON_ECLIPSE -> if (rng.nextBoolean()) 0xFFFF2E63.toInt() else 0xFFFFD166.toInt()
                SkinFxStyle.THUNDER_PETAL -> if (rng.nextBoolean()) 0xFFC084FC.toInt() else 0xFFFFB7D5.toInt()
                SkinFxStyle.THUNDER_SOVEREIGN -> if (rng.nextBoolean()) 0xFFA855F7.toInt() else 0xFF38BDF8.toInt()
                SkinFxStyle.SACRED_CHORUS -> if (rng.nextBoolean()) 0xFFFFD166.toInt() else 0xFFFFF3B0.toInt()
                SkinFxStyle.DAWN_CATHEDRAL -> if (rng.nextBoolean()) 0xFFFFE58F.toInt() else 0xFF7DD3FC.toInt()
                SkinFxStyle.NEON_BLADE -> if (rng.nextBoolean()) 0xFF00F0FF.toInt() else 0xFFFF2E63.toInt()
                SkinFxStyle.PHANTOM_CARDS -> if (rng.nextBoolean()) 0xFFFF4D6D.toInt() else 0xFFE9D5FF.toInt()
                SkinFxStyle.DREAM_STAR -> if (rng.nextBoolean()) 0xFFC084FC.toInt() else 0xFF67E8F9.toInt()
                SkinFxStyle.PHANTOM_VEIL -> if (rng.nextBoolean()) 0xFFFF2E63.toInt() else 0xFFB366FF.toInt()
                else -> skinSpec.palette.glow
            }
            val spreadX = (rng.nextFloat() - 0.5f) * (if (isMoving) 38f else 52f)
            val spreadY = (rng.nextFloat() - 0.5f) * 28f - 10f
            val driftY = if (style == SkinFxStyle.SAKURA_BLOSSOM || style == SkinFxStyle.SACRED_ROSE || style == SkinFxStyle.SOLAR_SERAPH) 22f else -24f
            particles.add(
                ParticleFx(
                    x = playerX + spreadX,
                    y = playerY + spreadY,
                    vx = (rng.nextFloat() - 0.5f) * 26f - playerVelX * 0.08f,
                    vy = driftY + (rng.nextFloat() - 0.5f) * 14f,
                    size = if (isMoving) 5.5f else 4.5f,
                    colorHex = col,
                    life = 0.65f,
                    maxLife = 0.65f,
                    isStreak = false,
                    drag = 1.6f
                )
            )
        }
    }

    private fun updatePet(dt: Float) {
        val targetX = playerX - cos(playerAimAngle) * 44f + sin(elapsedTime * 2.5f) * 14f
        val targetY = playerY - sin(playerAimAngle) * 44f + cos(elapsedTime * 2.5f) * 14f
        val lerp = (dt * 6.5f).coerceAtMost(1f)
        pet.x += (targetX - pet.x) * lerp
        pet.y += (targetY - pet.y) * lerp

        val boltColor = if (petSkinSpec.petId == pet.spec.id) petSkinSpec.primaryColorHex else pet.spec.primaryColor

        if (pet.spec.abilityType == PetAbilityType.INTERCEPT_LASER) {
            pet.interceptShieldTimer = max(0f, pet.interceptShieldTimer - dt)
            if (pet.interceptShieldTimer <= 0f) {
                val threat = projectiles.firstOrNull { !it.fromPlayer && hypot(it.x - playerX, it.y - playerY) < 95f }
                if (threat != null) {
                    projectiles.remove(threat)
                    pet.interceptShieldTimer = HeroCatalog.petInterceptCooldown(pet.level)
                    lightningBolts.add(LightningBoltFx(pet.x, pet.y, threat.x, threat.y, boltColor, 0.2f))
                    spawnBurst(threat.x, threat.y, boltColor, 8)
                }
            }
        } else if (pet.spec.abilityType == PetAbilityType.HOLY_HEAL_HYMN) {
            pet.interceptShieldTimer = max(0f, pet.interceptShieldTimer - dt)
            if (pet.interceptShieldTimer <= 0f) {
                pet.interceptShieldTimer = (12f - (pet.level - 1) * 0.4f).coerceAtLeast(6.5f)
                val shieldGain = (maxShield * 0.08f).roundToInt().coerceAtLeast(4)
                val manaGain = if (pet.level >= 5) 5 else 4
                shield = min(maxShield, shield + shieldGain)
                energy = min(maxEnergy, energy + manaGain)
                spawnBurst(playerX, playerY, 0xFFFFD166.toInt(), 12)
                floatingTexts.add(FloatingText(playerX, playerY - 44f, text = "♪ 圣咏回复 +${shieldGain}盾 +${manaGain}蓝", colorHex = 0xFFFFD166.toInt(), isCrit = false, life = 0.85f))
            }
        }

        pet.attackTimer -= dt
        if (pet.attackTimer <= 0f) {
            val target = findNearestEnemy(pet.x, pet.y, 560f)
            if (target != null) {
                val lv5 = pet.level >= 5
                val lv15Mult = if (pet.level >= 15) 1.25f else 1f
                pet.attackTimer = HeroCatalog.petScaledFireInterval(pet.spec, pet.level) * if (lv5 && pet.spec.abilityType == PetAbilityType.INTERCEPT_LASER) 0.85f else 1f
                val baseAngle = atan2(target.y - pet.y, target.x - pet.x)
                val dmg = (HeroCatalog.petScaledDamage(pet.spec, pet.level) * lv15Mult * totalAtkMultiplier()).toInt()
                val angles = when (pet.spec.abilityType) {
                    PetAbilityType.CRIMSON_BREATH -> if (lv5) floatArrayOf(baseAngle - 0.18f, baseAngle, baseAngle + 0.18f) else floatArrayOf(baseAngle)
                    PetAbilityType.FROST_FOXFIRE -> if (lv5) floatArrayOf(baseAngle - 0.22f, baseAngle, baseAngle + 0.22f) else floatArrayOf(baseAngle - 0.13f, baseAngle + 0.13f)
                    else -> if (lv5) floatArrayOf(baseAngle - 0.11f, baseAngle + 0.11f) else floatArrayOf(baseAngle)
                }
                for (a in angles) {
                    projectiles.add(
                        Projectile(
                            x = pet.x, y = pet.y,
                            vx = cos(a) * 640f, vy = sin(a) * 640f,
                            radius = 6f + (pet.level - 1) * 0.14f, damage = dmg, fromPlayer = true,
                            colorHex = boltColor,
                            life = 0.95f,
                            piercing = pet.spec.abilityType == PetAbilityType.CRIMSON_BREATH || pet.spec.abilityType == PetAbilityType.HOLY_HEAL_HYMN,
                            homing = pet.spec.abilityType == PetAbilityType.ARCANE_BOLT || pet.spec.abilityType == PetAbilityType.FROST_FOXFIRE,
                            frost = pet.spec.abilityType == PetAbilityType.FROST_FOXFIRE,
                            ignite = pet.spec.abilityType == PetAbilityType.CRIMSON_BREATH,
                            motionKind = if (pet.spec.abilityType == PetAbilityType.FROST_FOXFIRE) ProjectileMotionKind.HOMING else ProjectileMotionKind.LINEAR,
                            visualKind = when (pet.spec.abilityType) {
                                PetAbilityType.FROST_FOXFIRE -> BulletVisualKind.ARCANE_STAR
                                PetAbilityType.HOLY_HEAL_HYMN -> BulletVisualKind.CRYSTAL_ARROW
                                else -> BulletVisualKind.PLASMA_BOLT
                            }
                        )
                    )
                }
            }
        }
    }

    private fun updateTeammateAssistFire(dt: Float) {
        for (mate in remoteTeammates) {
            if (!mate.alive || !mate.firing) continue
            val t = (teammateFireTimers[mate.uid] ?: 0f) - dt
            if (t <= 0f) {
                teammateFireTimers[mate.uid] = 0.24f
                val glow = HeroCatalog.skinById(mate.skinId).palette.glow
                projectiles.add(
                    Projectile(
                        x = mate.x + cos(mate.aimAngle) * 18f,
                        y = mate.y + sin(mate.aimAngle) * 18f,
                        vx = cos(mate.aimAngle) * 700f,
                        vy = sin(mate.aimAngle) * 700f,
                        radius = 7f,
                        damage = (22 * (1f + floor * 0.14f)).toInt(),
                        fromPlayer = true,
                        colorHex = glow,
                        life = 0.75f
                    )
                )
            } else {
                teammateFireTimers[mate.uid] = t
            }
        }
    }

    private fun updateBossTelegraphs(dt: Float) {
        val iter = bossTelegraphs.iterator()
        while (iter.hasNext()) {
            val tg = iter.next()
            tg.timer -= dt
            if (tg.timer <= 0f) {
                if (tg.ownerEnemyId >= 0 && enemies.none { it.id == tg.ownerEnemyId && it.hp > 0 }) {
                    iter.remove()
                    continue
                }
                when (tg.kind) {
                    BossTelegraphKind.CIRCLE_BLAST -> {
                        spawnBurst(tg.x, tg.y, tg.colorHex, 20)
                        hitImpacts.add(HitImpactFx(tg.x, tg.y, 0f, tg.radius, tg.colorHex, true, 0.25f, 0.25f))
                        addImpactShake(6f)
                        if (hypot(playerX - tg.x, playerY - tg.y) <= tg.radius + 14f) {
                            damagePlayer(tg.damage, atan2(playerY - tg.y, playerX - tg.x))
                        }
                    }
                    BossTelegraphKind.RING_SHOCKWAVE -> {
                        spawnBurst(tg.x, tg.y, tg.colorHex, 24)
                        hitImpacts.add(HitImpactFx(tg.x, tg.y, 0f, tg.radius, tg.colorHex, true, 0.30f, 0.30f))
                        addImpactShake(8f)
                        val pd = hypot(playerX - tg.x, playerY - tg.y)
                        if (pd >= (tg.innerRadius - 10f).coerceAtLeast(0f) && pd <= tg.radius + 12f) {
                            damagePlayer(tg.damage, atan2(playerY - tg.y, playerX - tg.x))
                        }
                    }
                    BossTelegraphKind.DELAYED_MINE -> {
                        spawnBurst(tg.x, tg.y, tg.colorHex, 22)
                        hitImpacts.add(HitImpactFx(tg.x, tg.y, 0f, tg.radius, tg.colorHex, true, 0.28f, 0.28f))
                        addImpactShake(7f)
                        tg.spawnHazardOnDetonate?.let { hzKind ->
                            addTemporaryHazardZone(tg.x, tg.y, tg.radius * 0.92f, hzKind, 6.5f)
                        }
                        if (hypot(playerX - tg.x, playerY - tg.y) <= tg.radius + 14f) {
                            damagePlayer(tg.damage, atan2(playerY - tg.y, playerX - tg.x))
                        }
                    }
                    BossTelegraphKind.LASER_BEAM -> {
                        lightningBolts.add(LightningBoltFx(tg.x, tg.y, tg.endX, tg.endY, tg.colorHex, 0.26f))
                        spawnBurst(tg.endX, tg.endY, tg.colorHex, 12)
                        addImpactShake(7f)
                        val distToSeg = pointToSegmentDist(playerX, playerY, tg.x, tg.y, tg.endX, tg.endY)
                        if (distToSeg <= tg.radius + 13f) {
                            damagePlayer(tg.damage, atan2(tg.endY - tg.y, tg.endX - tg.x))
                        }
                    }
                    BossTelegraphKind.CHARGE_LANE -> {
                        val owner = enemies.firstOrNull { it.id == tg.ownerEnemyId && it.hp > 0 }
                        if (owner != null) {
                            val dx = tg.endX - owner.x
                            val dy = tg.endY - owner.y
                            val duration = 0.42f
                            owner.chargeVx = dx / duration
                            owner.chargeVy = dy / duration
                            owner.chargeDamage = tg.damage
                            owner.dashBurstTimer = duration
                            spawnBurst(owner.x, owner.y, tg.colorHex, 14)
                        }
                    }
                }
                iter.remove()
            }
        }
    }

    private fun pointToSegmentDist(px: Float, py: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val dx = x2 - x1
        val dy = y2 - y1
        val lenSq = dx * dx + dy * dy
        if (lenSq < 1f) return hypot(px - x1, py - y1)
        val t = (((px - x1) * dx + (py - y1) * dy) / lenSq).coerceIn(0f, 1f)
        return hypot(px - (x1 + t * dx), py - (y1 + t * dy))
    }

    private fun updateEnemies(dt: Float) {
        val knockDecay = exp((-12.0 * dt)).toFloat()
        val pendingSummons = mutableListOf<EnemyEntity>()
        val iter = enemies.iterator()
        while (iter.hasNext()) {
            val e = iter.next()
            e.hitFlashTimer = max(0f, e.hitFlashTimer - dt)
            e.hitSquashTimer = max(0f, e.hitSquashTimer - dt)
            e.slowTimer = max(0f, e.slowTimer - dt)
            e.vulnerableTimer = max(0f, e.vulnerableTimer - dt)
            if (e.vulnerableTimer <= 0f) e.vulnerablePct = 0f
            e.specialTimer = max(0f, e.specialTimer - dt)
            e.dashBurstTimer = max(0f, e.dashBurstTimer - dt)
            if (e.dashBurstTimer <= 0f && e.chargeDamage > 0) {
                e.chargeVx = 0f
                e.chargeVy = 0f
                e.chargeDamage = 0
            }
            e.invulnTimer = max(0f, e.invulnTimer - dt)

            // Boss Multi-Phase Transition Checks (Phase 2 @ 65% HP, Phase 3 @ 30% HP)
            if (e.isBoss && e.hp > 0) {
                val hpRatio = e.hp.toFloat() / e.maxHp.coerceAtLeast(1).toFloat()
                val desiredPhase = when {
                    hpRatio <= 0.30f -> 3
                    hpRatio <= 0.65f -> 2
                    else -> 1
                }
                if (desiredPhase > e.bossPhase) {
                    val isOv = e.bossTier == BossTier.OVERLORD_BOSS
                    e.bossPhase = desiredPhase
                    e.invulnTimer = if (isOv) 1.25f else 1.05f
                    e.shieldHp = (e.maxHp * if (isOv) {
                        if (desiredPhase == 3) 0.32f else 0.24f
                    } else {
                        if (desiredPhase == 3) 0.28f else 0.20f
                    }).toInt()
                    e.maxShieldHp = max(e.maxShieldHp, e.shieldHp)
                    addImpactShake(if (isOv) 18f else 14f)
                    triggerScreenFlash(if (isOv) 0xFFFFD166.toInt() else 0xFFFF2E63.toInt(), if (isOv) 0.30f else 0.24f)
                    spawnBurst(e.x, e.y, if (isOv) 0xFFE879F9.toInt() else 0xFFFFB830.toInt(), if (isOv) 42 else 32)
                    val phaseTitle = if (desiredPhase == 2) "二阶段狂暴护盾" else "三阶段终焉领域"
                    val prefix = if (isOv) "♛ 终极首领【${bossDisplayName(e.kind)}】" else "⚠ 精英首领【${bossDisplayName(e.kind)}】"
                    showBanner("$prefix 开启$phaseTitle！")
                    // Queue phase reinforcements cleanly so we NEVER mutate `enemies` mid-iteration!
                    if (enemies.size + pendingSummons.size < (if (isOv) 7 else 6)) {
                        val summonKind = when (e.kind) {
                            EnemyKind.BOSS_CRIMSON_EMPRESS, EnemyKind.ELITE_LEGACY_SHADOW_REAPER -> EnemyKind.SHADOW_ASSASSIN
                            EnemyKind.BOSS_VOID_ARCHITECT, EnemyKind.ELITE_LEGACY_FROST_LORD -> EnemyKind.FROST_ELEMENTAL
                            EnemyKind.ELITE_VENOM_MATRIARCH -> EnemyKind.VENOM_SPIDER
                            EnemyKind.ELITE_SOLAR_INQUISITOR -> EnemyKind.MAGMA_GEOMANCER
                            EnemyKind.ELITE_STORM_VALKYRIE -> EnemyKind.CYBER_DRONE
                            EnemyKind.OVERLORD_SERAPH_AURELIA -> EnemyKind.ELITE_VALKYRIE
                            EnemyKind.OVERLORD_ABYSS_SELENE -> EnemyKind.SHADOW_ASSASSIN
                            EnemyKind.OVERLORD_ASTRAL_CHRONOS -> EnemyKind.FROST_WEAVER
                            EnemyKind.ELITE_CRYSTAL_DUCHESS -> EnemyKind.CRYSTAL_MIMIC
                            EnemyKind.ELITE_BLOOD_ALCHEMIST -> EnemyKind.PLASMA_JELLYFISH
                            EnemyKind.OVERLORD_PHANTOM_NYX -> if (desiredPhase >= 3) EnemyKind.TENTACLE_HORROR else EnemyKind.PHANTOM_LANTERN
                            else -> EnemyKind.SPIRE_CULTIST
                        }
                        repeat(if (isOv) 2 else 1) { idx ->
                            val sPos = findClearPosNear(e.x + (if (idx == 0) -130f else 130f), e.y + 60f, 24f)
                            pendingSummons.add(
                                buildEnemyEntity(summonKind, sPos.first, sPos.second, floorHpScale() * 0.72f, floorDmgScale(), floorSpeedScale(), false)
                            )
                        }
                    }
                }
            }

            if (e.burnTimer > 0f) {
                e.burnTimer -= dt
                e.burnTickTimer -= dt
                if (e.burnTickTimer <= 0f && e.invulnTimer <= 0f) {
                    e.burnTickTimer = 0.45f
                    val elemMult = 1f + relicElementalDmgBonus + meta.bonusElementalDmgPct
                    val burnDmg = ((8 + floor * 3) * elemMult).roundToInt()
                    e.hp -= burnDmg
                    e.hitFlashTimer = 0.05f
                    floatingTexts.add(FloatingText(e.x, e.y - e.radius, text = "$burnDmg", colorHex = 0xFFFF7A45.toInt(), isCrit = false, life = 0.55f))
                }
            }
            if (e.venomTimer > 0f) {
                e.venomTimer -= dt
                e.venomTickTimer -= dt
                if (e.venomTickTimer <= 0f && e.invulnTimer <= 0f) {
                    e.venomTickTimer = 0.55f
                    val elemMult = 1f + relicElementalDmgBonus + meta.bonusElementalDmgPct
                    val venomDmg = ((7 + floor * 3) * elemMult).roundToInt()
                    e.hp -= venomDmg
                    e.hitFlashTimer = 0.04f
                    floatingTexts.add(FloatingText(e.x, e.y - e.radius, text = "$venomDmg", colorHex = 0xFF4ADE80.toInt(), isCrit = false, life = 0.50f))
                }
            }

            if (e.hp <= 0) {
                onEnemyKilled(e)
                iter.remove()
                continue
            }

            val dx = playerX - e.x
            val dy = playerY - e.y
            val dist = hypot(dx, dy).coerceAtLeast(1f)
            val ux = dx / dist
            val uy = dy / dist
            e.facingAngle = atan2(dy, dx)
            val px = -uy * e.strafeSign
            val py = ux * e.strafeSign
            val spd = e.speed * if (e.slowTimer > 0f) 0.55f else 1f

            var moveVx = ux * spd
            var moveVy = uy * spd
            when (e.kind) {
                EnemyKind.RAIL_SNIPER, EnemyKind.SPIRE_CULTIST, EnemyKind.GOBLIN_BOMBER -> {
                    val f = if (dist < 240f) -0.55f else if (dist > 410f) 0.92f else 0.08f
                    moveVx = (ux * f + px * 0.45f) * spd
                    moveVy = (uy * f + py * 0.45f) * spd
                }
                EnemyKind.ABYSS_NECROMANCER -> {
                    // Backline summoner & support caster
                    val f = if (dist < 270f) -0.65f else if (dist > 460f) 0.85f else 0.05f
                    moveVx = (ux * f + px * 0.65f) * spd
                    moveVy = (uy * f + py * 0.65f) * spd
                    if (e.specialTimer <= 0f) {
                        e.specialTimer = 4.6f * floorFireCdScale()
                        // Shield nearby allies OR summon a minion!
                        val ally = enemies.firstOrNull { it.id != e.id && !it.isBoss && it.shieldHp <= 0 }
                        if (ally != null) {
                            ally.shieldHp = (45 * floorHpScale()).toInt()
                            ally.maxShieldHp = ally.shieldHp
                            lightningBolts.add(LightningBoltFx(e.x, e.y, ally.x, ally.y, 0xFFB366FF.toInt(), 0.28f))
                            floatingTexts.add(FloatingText(ally.x, ally.y - 26f, text = "护盾强化", colorHex = 0xFFB366FF.toInt(), isCrit = false, life = 0.7f))
                        } else if (enemies.size + pendingSummons.size < 7) {
                            val sPos = findClearPosNear(e.x + 36f, e.y + 24f, 24f)
                            pendingSummons.add(
                                buildEnemyEntity(EnemyKind.CYBER_DRONE, sPos.first, sPos.second, floorHpScale() * 0.55f, floorDmgScale(), floorSpeedScale(), false)
                            )
                            spawnBurst(sPos.first, sPos.second, 0xFFB366FF.toInt(), 10)
                        }
                    }
                }
                EnemyKind.SHIELD_JUGGERNAUT -> {
                    // Heavy front-armored bruiser that telegraphs a bull-charge lane
                    if (e.specialTimer <= 0f && dist in 130f..430f) {
                        e.specialTimer = 3.8f * floorFireCdScale()
                        bossTelegraphs.add(
                            BossTelegraph(
                                id = nextEntityId++,
                                kind = BossTelegraphKind.CHARGE_LANE,
                                x = e.x, y = e.y,
                                endX = (e.x + ux * 310f).coerceIn(wallThickness + 30f, worldWidth - wallThickness - 30f),
                                endY = (e.y + uy * 310f).coerceIn(wallThickness + 30f, worldHeight - wallThickness - 30f),
                                radius = 32f,
                                colorHex = 0xFF38BDF8.toInt(),
                                timer = 0.65f,
                                maxTimer = 0.65f,
                                damage = e.contactDamage + 8,
                                ownerEnemyId = e.id
                            )
                        )
                    }
                    val f = if (e.dashBurstTimer > 0f) 0.15f else 0.92f
                    moveVx = ux * spd * f
                    moveVy = uy * spd * f
                }
                EnemyKind.MAGMA_GEOMANCER -> {
                    // Zone caster: summons temporary molten lava pools ahead of the player
                    val f = if (dist < 240f) -0.55f else if (dist > 430f) 0.85f else 0.10f
                    moveVx = (ux * f + px * 0.55f) * spd
                    moveVy = (uy * f + py * 0.55f) * spd
                    if (e.specialTimer <= 0f) {
                        e.specialTimer = 4.4f * floorFireCdScale()
                        addTemporaryHazardZone(
                            x = playerX + playerVelX * 0.35f,
                            y = playerY + playerVelY * 0.35f,
                            radius = 62f,
                            kind = HazardTileKind.LAVA,
                            duration = 7.5f
                        )
                    }
                }
                EnemyKind.FROST_WEAVER -> {
                    // Zone caster: lays down temporary glacial frost slow fields
                    val f = if (dist < 220f) -0.50f else if (dist > 400f) 0.82f else 0.10f
                    moveVx = (ux * f + px * 0.70f) * spd
                    moveVy = (uy * f + py * 0.70f) * spd
                    if (e.specialTimer <= 0f) {
                        e.specialTimer = 4.2f * floorFireCdScale()
                        addTemporaryHazardZone(
                            x = playerX + playerVelX * 0.35f,
                            y = playerY + playerVelY * 0.35f,
                            radius = 68f,
                            kind = HazardTileKind.FROST,
                            duration = 7.5f
                        )
                    }
                }
                EnemyKind.FROST_ELEMENTAL -> {
                    val radial = if (dist < 190f) -0.4f else if (dist > 340f) 0.75f else 0.1f
                    moveVx = (ux * radial + px * 0.85f) * spd
                    moveVy = (uy * radial + py * 0.85f) * spd
                }
                EnemyKind.VENOM_SPIDER -> {
                    if (e.specialTimer <= 0f) {
                        e.specialTimer = 1.05f + rng.nextFloat() * 0.6f
                        e.strafeSign = -e.strafeSign
                    }
                    moveVx = (ux * 0.85f + px * 0.72f) * spd
                    moveVy = (uy * 0.85f + py * 0.72f) * spd
                }
                EnemyKind.MECHA_TURRET -> {
                    val f = if (dist > 310f) 0.85f else 0.12f
                    moveVx = ux * spd * f
                    moveVy = uy * spd * f
                }
                EnemyKind.SHADOW_ASSASSIN -> {
                    if (e.specialTimer <= 0f && dist in 110f..440f) {
                        e.specialTimer = 2.6f * floorFireCdScale()
                        e.dashBurstTimer = 0.34f
                        spawnBurst(e.x, e.y, 0xFF9333EA.toInt(), 6)
                    }
                    val burstMult = if (e.dashBurstTimer > 0f) 2.55f else 0.88f
                    val strafeAmt = if (e.dashBurstTimer > 0f) 0.08f else 0.55f
                    moveVx = (ux * burstMult + px * strafeAmt) * spd
                    moveVy = (uy * burstMult + py * strafeAmt) * spd
                }
                EnemyKind.VOID_KNIGHT, EnemyKind.ELITE_VALKYRIE -> {
                    val strafeAmt = if (dist < 260f) 0.48f else 0.22f
                    moveVx = (ux * 0.95f + px * strafeAmt) * spd
                    moveVy = (uy * 0.95f + py * strafeAmt) * spd
                }
                EnemyKind.BOSS_OVERLORD -> {
                    val phaseMult = 1f + (e.bossPhase - 1) * 0.18f
                    val radial = if (dist < 170f) -0.25f else 0.72f
                    moveVx = (ux * radial + px * 0.55f) * spd * phaseMult
                    moveVy = (uy * radial + py * 0.55f) * spd * phaseMult
                }
                EnemyKind.BOSS_CRIMSON_EMPRESS -> {
                    // Agile teleporting crimson boss!
                    if (e.specialTimer <= 0f) {
                        e.specialTimer = (3.4f - e.bossPhase * 0.55f).coerceAtLeast(1.7f)
                        val blinkAngle = rng.nextFloat() * PI.toFloat() * 2f
                        val bPos = findClearPosNear(playerX + cos(blinkAngle) * 260f, playerY + sin(blinkAngle) * 220f, e.radius)
                        spawnBurst(e.x, e.y, 0xFFFF2E63.toInt(), 16)
                        e.x = bPos.first
                        e.y = bPos.second
                        spawnBurst(e.x, e.y, 0xFFFF2E63.toInt(), 16)
                    }
                    val phaseMult = 1.1f + (e.bossPhase - 1) * 0.20f
                    moveVx = (ux * 0.35f + px * 0.95f) * spd * phaseMult
                    moveVy = (uy * 0.35f + py * 0.95f) * spd * phaseMult
                }
                EnemyKind.BOSS_VOID_ARCHITECT -> {
                    // Floating astral judge; Phase 3 applies gentle gravity vortex pull!
                    if (e.bossPhase >= 3 && dist in 110f..480f) {
                        val pullX = (playerX - ux * 58f * dt).coerceIn(wallThickness + 20f, worldWidth - wallThickness - 20f)
                        if (!collidesObstacle(pullX, playerY, 18f)) {
                            playerX = pullX
                        }
                        val pullY = (playerY - uy * 58f * dt).coerceIn(wallThickness + 20f, worldHeight - wallThickness - 20f)
                        if (!collidesObstacle(playerX, pullY, 18f)) {
                            playerY = pullY
                        }
                    }
                    val radial = if (dist < 220f) -0.35f else 0.45f
                    moveVx = (ux * radial + px * 0.65f) * spd
                    moveVy = (uy * radial + py * 0.65f) * spd
                }
                EnemyKind.ELITE_LEGACY_VOID_KNIGHT, EnemyKind.ELITE_SOLAR_INQUISITOR -> {
                    val f = if (dist < 140f) 0.25f else 0.96f
                    moveVx = (ux * f + px * 0.42f) * spd
                    moveVy = (uy * f + py * 0.42f) * spd
                }
                EnemyKind.ELITE_LEGACY_FROST_LORD, EnemyKind.ELITE_LEGACY_ABYSS_LICH, EnemyKind.ELITE_VENOM_MATRIARCH -> {
                    val f = if (dist < 210f) -0.45f else if (dist > 390f) 0.80f else 0.12f
                    moveVx = (ux * f + px * 0.76f) * spd
                    moveVy = (uy * f + py * 0.76f) * spd
                }
                EnemyKind.ELITE_LEGACY_MECHA_TITAN, EnemyKind.ELITE_LEGACY_IRON_JUGGERNAUT -> {
                    moveVx = (ux * 0.88f + px * 0.20f) * spd
                    moveVy = (uy * 0.88f + py * 0.20f) * spd
                }
                EnemyKind.ELITE_LEGACY_SHADOW_REAPER, EnemyKind.ELITE_STORM_VALKYRIE -> {
                    if (e.specialTimer <= 0f) {
                        e.specialTimer = (3.6f - e.bossPhase * 0.45f).coerceAtLeast(1.9f)
                        val ang = rng.nextFloat() * PI.toFloat() * 2f
                        val bPos = findClearPosNear(playerX + cos(ang) * 240f, playerY + sin(ang) * 210f, e.radius)
                        spawnBurst(e.x, e.y, if (e.kind == EnemyKind.ELITE_STORM_VALKYRIE) 0xFF38BDF8.toInt() else 0xFFC084FC.toInt(), 14)
                        e.x = bPos.first
                        e.y = bPos.second
                        spawnBurst(e.x, e.y, if (e.kind == EnemyKind.ELITE_STORM_VALKYRIE) 0xFF38BDF8.toInt() else 0xFFC084FC.toInt(), 14)
                    }
                    moveVx = (ux * 0.52f + px * 0.88f) * spd
                    moveVy = (uy * 0.52f + py * 0.88f) * spd
                }
                EnemyKind.OVERLORD_SERAPH_AURELIA -> {
                    val phaseMult = 1f + (e.bossPhase - 1) * 0.18f
                    val radial = if (dist < 190f) -0.32f else if (dist > 370f) 0.72f else 0.10f
                    moveVx = (ux * radial + px * 0.78f) * spd * phaseMult
                    moveVy = (uy * radial + py * 0.78f) * spd * phaseMult
                }
                EnemyKind.OVERLORD_ABYSS_SELENE -> {
                    if (e.specialTimer <= 0f) {
                        e.specialTimer = (3.1f - e.bossPhase * 0.48f).coerceAtLeast(1.6f)
                        val blinkAng = rng.nextFloat() * PI.toFloat() * 2f
                        val bPos = findClearPosNear(playerX + cos(blinkAng) * 270f, playerY + sin(blinkAng) * 230f, e.radius)
                        spawnBurst(e.x, e.y, 0xFFFF2E63.toInt(), 20)
                        e.x = bPos.first
                        e.y = bPos.second
                        spawnBurst(e.x, e.y, 0xFFC084FC.toInt(), 20)
                    }
                    if (e.bossPhase >= 3 && dist in 120f..460f) {
                        val pullX = (playerX - ux * 50f * dt).coerceIn(wallThickness + 20f, worldWidth - wallThickness - 20f)
                        if (!collidesObstacle(pullX, playerY, 18f)) playerX = pullX
                        val pullY = (playerY - uy * 50f * dt).coerceIn(wallThickness + 20f, worldHeight - wallThickness - 20f)
                        if (!collidesObstacle(playerX, pullY, 18f)) playerY = pullY
                    }
                    moveVx = (ux * 0.28f + px * 0.96f) * spd
                    moveVy = (uy * 0.28f + py * 0.96f) * spd
                }
                EnemyKind.OVERLORD_ASTRAL_CHRONOS -> {
                    if (e.specialTimer <= 0f) {
                        e.specialTimer = (3.8f - e.bossPhase * 0.50f).coerceAtLeast(2.0f)
                        val qx = worldWidth * (if (e.x < worldWidth * 0.5f) 0.72f else 0.28f)
                        val qy = worldHeight * (if (e.y < worldHeight * 0.5f) 0.70f else 0.30f)
                        val bPos = findClearPosNear(qx, qy, e.radius)
                        spawnBurst(e.x, e.y, 0xFF38BDF8.toInt(), 18)
                        e.x = bPos.first
                        e.y = bPos.second
                        spawnBurst(e.x, e.y, 0xFFFFD166.toInt(), 18)
                    }
                    val radial = if (dist < 240f) -0.30f else 0.42f
                    moveVx = (ux * radial + px * 0.72f) * spd
                    moveVy = (uy * radial + py * 0.72f) * spd
                }
                EnemyKind.TENTACLE_HORROR -> {
                    val radial = if (dist < 180f) -0.35f else if (dist > 340f) 0.80f else 0.15f
                    moveVx = (ux * radial + px * 0.45f) * spd
                    moveVy = (uy * radial + py * 0.45f) * spd
                }
                EnemyKind.CRYSTAL_MIMIC -> {
                    if (e.specialTimer <= 0f && dist in 100f..400f) {
                        e.specialTimer = 2.5f * floorFireCdScale()
                        e.dashBurstTimer = 0.28f
                        spawnBurst(e.x, e.y, 0xFFFFD166.toInt(), 6)
                    }
                    val lunge = if (e.dashBurstTimer > 0f) 2.25f else 0.90f
                    moveVx = (ux * lunge + px * 0.38f) * spd
                    moveVy = (uy * lunge + py * 0.38f) * spd
                }
                EnemyKind.PLASMA_JELLYFISH, EnemyKind.PHANTOM_LANTERN -> {
                    val radial = if (dist < 220f) -0.45f else if (dist > 400f) 0.75f else 0.08f
                    moveVx = (ux * radial + px * 0.85f) * spd
                    moveVy = (uy * radial + py * 0.85f) * spd
                }
                EnemyKind.CLOCKWORK_SCARAB -> {
                    if (e.specialTimer <= 0f && dist in 140f..420f) {
                        e.specialTimer = 4.0f * floorFireCdScale()
                        bossTelegraphs.add(
                            BossTelegraph(
                                id = nextEntityId++,
                                kind = BossTelegraphKind.CHARGE_LANE,
                                x = e.x, y = e.y,
                                endX = (e.x + ux * 280f).coerceIn(wallThickness + 30f, worldWidth - wallThickness - 30f),
                                endY = (e.y + uy * 280f).coerceIn(wallThickness + 30f, worldHeight - wallThickness - 30f),
                                radius = 26f,
                                colorHex = 0xFFFFB830.toInt(),
                                timer = 0.65f,
                                maxTimer = 0.65f,
                                damage = e.contactDamage + 5,
                                ownerEnemyId = e.id
                            )
                        )
                    }
                    val f = if (e.dashBurstTimer > 0f) 0.15f else 0.90f
                    moveVx = ux * spd * f
                    moveVy = uy * spd * f
                }
                EnemyKind.ELITE_CRYSTAL_DUCHESS -> {
                    val f = if (dist < 210f) -0.42f else if (dist > 400f) 0.72f else 0.12f
                    moveVx = (ux * f + px * 0.78f) * spd
                    moveVy = (uy * f + py * 0.78f) * spd
                }
                EnemyKind.ELITE_BLOOD_ALCHEMIST -> {
                    val f = if (dist < 230f) -0.48f else if (dist > 410f) 0.78f else 0.10f
                    moveVx = (ux * f + px * 0.72f) * spd
                    moveVy = (uy * f + py * 0.72f) * spd
                }
                EnemyKind.OVERLORD_PHANTOM_NYX -> {
                    if (e.specialTimer <= 0f) {
                        e.specialTimer = (3.2f - e.bossPhase * 0.45f).coerceAtLeast(1.7f)
                        val blinkAng = rng.nextFloat() * PI.toFloat() * 2f
                        val bPos = findClearPosNear(playerX + cos(blinkAng) * 285f, playerY + sin(blinkAng) * 240f, e.radius)
                        spawnBurst(e.x, e.y, 0xFFC084FC.toInt(), 20)
                        e.x = bPos.first
                        e.y = bPos.second
                        spawnBurst(e.x, e.y, 0xFFFF2E63.toInt(), 20)
                    }
                    if (e.bossPhase >= 3 && dist in 130f..480f) {
                        val pullX = (playerX - ux * 46f * dt).coerceIn(wallThickness + 20f, worldWidth - wallThickness - 20f)
                        if (!collidesObstacle(pullX, playerY, 18f)) playerX = pullX
                        val pullY = (playerY - uy * 46f * dt).coerceIn(wallThickness + 20f, worldHeight - wallThickness - 20f)
                        if (!collidesObstacle(playerX, pullY, 18f)) playerY = pullY
                    }
                    moveVx = (ux * 0.30f + px * 0.94f) * spd
                    moveVy = (uy * 0.30f + py * 0.94f) * spd
                }
                else -> Unit
            }

            val isCharging = e.dashBurstTimer > 0f && e.chargeDamage > 0
            val clearLos = hasLineOfSight(e.x, e.y, playerX, playerY)
            // If ranged enemy's sightline is blocked by a pillar, actively strafe out around cover
            if (!isCharging && !clearLos && e.kind in listOf(
                    EnemyKind.RAIL_SNIPER, EnemyKind.SPIRE_CULTIST, EnemyKind.CYBER_DRONE,
                    EnemyKind.ABYSS_NECROMANCER, EnemyKind.FROST_ELEMENTAL, EnemyKind.FROST_WEAVER, EnemyKind.MAGMA_GEOMANCER
                )
            ) {
                val navPx = -uy * e.navSign
                val navPy = ux * e.navSign
                moveVx = (ux * 0.25f + navPx * 0.95f) * spd
                moveVy = (uy * 0.25f + navPy * 0.95f) * spd
            }
            val totalVx = if (isCharging) e.chargeVx else moveVx + e.knockVx
            val totalVy = if (isCharging) e.chargeVy else moveVy + e.knockVy
            e.knockVx *= knockDecay
            e.knockVy *= knockDecay

            // Emergency unstick if enemy ever spawns or gets pushed inside a crystal wall / pillar
            if (collidesObstacle(e.x, e.y, e.radius * 0.72f)) {
                val free = findClearPosNear(e.x, e.y, e.radius)
                e.x = free.first
                e.y = free.second
            }

            val hitChargeWall = moveEnemyWithAvoidance(e, totalVx, totalVy, dt, isCharging)
            if (hitChargeWall) {
                e.dashBurstTimer = 0f
                e.chargeVx = 0f
                e.chargeVy = 0f
                e.chargeDamage = 0
            }

            if (dist < e.radius + 16f) {
                val hitDmg = if (isCharging) e.chargeDamage else e.contactDamage
                damagePlayer(hitDmg, atan2(playerY - e.y, playerX - e.x))
            }

            e.attackTimer -= dt
            if (e.attackTimer <= 0f) {
                val isDirectShooter = e.kind in listOf(
                    EnemyKind.RAIL_SNIPER, EnemyKind.CYBER_DRONE, EnemyKind.SPIRE_CULTIST, EnemyKind.MECHA_TURRET
                )
                if (isDirectShooter && !clearLos) {
                    e.attackTimer = 0.35f
                } else {
                    fireEnemyPattern(e, atan2(dy, dx))
                }
            }
        }
        if (pendingSummons.isNotEmpty()) {
            enemies.addAll(pendingSummons)
        }
    }

    private fun enemyBulletVisualFor(kind: EnemyKind): BulletVisualKind = when (kind) {
        EnemyKind.CRIMSON_SLIME -> BulletVisualKind.ENEMY_SLIME_GLOB
        EnemyKind.MAGMA_GEOMANCER, EnemyKind.GOBLIN_BOMBER -> BulletVisualKind.ENEMY_FIRE_BOMB
        EnemyKind.VENOM_SPIDER, EnemyKind.SHADOW_ASSASSIN -> BulletVisualKind.ENEMY_VENOM_NEEDLE
        EnemyKind.RAIL_SNIPER, EnemyKind.CYBER_DRONE, EnemyKind.VOID_KNIGHT -> BulletVisualKind.ENEMY_BONE_ARROW
        EnemyKind.FROST_ELEMENTAL, EnemyKind.FROST_WEAVER, EnemyKind.SHIELD_JUGGERNAUT -> BulletVisualKind.ENEMY_FROST_SHARD
        EnemyKind.SPIRE_CULTIST, EnemyKind.ABYSS_NECROMANCER -> BulletVisualKind.ENEMY_HEX_SKULL
        EnemyKind.BOSS_OVERLORD, EnemyKind.BOSS_CRIMSON_EMPRESS, EnemyKind.ELITE_LEGACY_VOID_KNIGHT, EnemyKind.ELITE_SOLAR_INQUISITOR -> BulletVisualKind.BOSS_CRIMSON_BLADE
        EnemyKind.BOSS_VOID_ARCHITECT, EnemyKind.ELITE_VALKYRIE, EnemyKind.MECHA_TURRET, EnemyKind.ELITE_LEGACY_MECHA_TITAN, EnemyKind.ELITE_STORM_VALKYRIE, EnemyKind.OVERLORD_ASTRAL_CHRONOS -> BulletVisualKind.BOSS_VOID_STAR
        EnemyKind.ELITE_LEGACY_FROST_LORD, EnemyKind.ELITE_LEGACY_IRON_JUGGERNAUT -> BulletVisualKind.ENEMY_FROST_SHARD
        EnemyKind.ELITE_LEGACY_SHADOW_REAPER, EnemyKind.ELITE_VENOM_MATRIARCH -> BulletVisualKind.ENEMY_VENOM_NEEDLE
        EnemyKind.ELITE_LEGACY_ABYSS_LICH -> BulletVisualKind.ENEMY_HEX_SKULL
        EnemyKind.OVERLORD_SERAPH_AURELIA -> BulletVisualKind.BOSS_VOID_STAR
        EnemyKind.OVERLORD_ABYSS_SELENE -> BulletVisualKind.BOSS_CRIMSON_BLADE
        EnemyKind.TENTACLE_HORROR -> BulletVisualKind.ENEMY_VENOM_NEEDLE
        EnemyKind.CRYSTAL_MIMIC -> BulletVisualKind.ENEMY_FROST_SHARD
        EnemyKind.PLASMA_JELLYFISH -> BulletVisualKind.ENEMY_HEX_SKULL
        EnemyKind.CLOCKWORK_SCARAB -> BulletVisualKind.ENEMY_BONE_ARROW
        EnemyKind.PHANTOM_LANTERN -> BulletVisualKind.ENEMY_FIRE_BOMB
        EnemyKind.ELITE_CRYSTAL_DUCHESS -> BulletVisualKind.ENEMY_FROST_SHARD
        EnemyKind.ELITE_BLOOD_ALCHEMIST -> BulletVisualKind.ENEMY_SLIME_GLOB
        EnemyKind.OVERLORD_PHANTOM_NYX -> BulletVisualKind.BOSS_VOID_STAR
    }

    private fun fireEnemyPattern(e: EnemyEntity, angleToPlayer: Float) {
        val dmg = e.contactDamage
        val cdScale = floorFireCdScale()
        val spdScale = (1f + (floor - 1) * 0.035f).coerceAtMost(1.38f)
        val bv = enemyBulletVisualFor(e.kind)
        when (e.kind) {
            EnemyKind.CRIMSON_SLIME -> {
                e.attackTimer = 2.75f * cdScale
                val curves = floatArrayOf(-0.95f, 0f, 0.95f)
                val spreads = floatArrayOf(-0.28f, 0f, 0.28f)
                for (i in 0..2) {
                    spawnTrickyEnemyBullet(
                        e.x, e.y, angleToPlayer + spreads[i], 215f * spdScale, 9.5f, dmg, 0xFFFF2E63.toInt(), bv,
                        motionKind = ProjectileMotionKind.SPIRAL_CURVE, curveRate = curves[i]
                    )
                }
            }
            EnemyKind.CYBER_DRONE -> {
                e.attackTimer = 2.10f * cdScale
                spawnTrickyEnemyBullet(
                    e.x, e.y, angleToPlayer - 0.85f, 260f * spdScale, 6.2f, dmg, 0xFF00F0FF.toInt(), bv,
                    motionKind = ProjectileMotionKind.STUTTER_HOMING, stutterDelay = 0.42f, burstSpeed = 480f * spdScale
                )
                spawnTrickyEnemyBullet(
                    e.x, e.y, angleToPlayer + 0.85f, 260f * spdScale, 6.2f, dmg, 0xFF00F0FF.toInt(), bv,
                    motionKind = ProjectileMotionKind.STUTTER_HOMING, stutterDelay = 0.42f, burstSpeed = 480f * spdScale
                )
            }
            EnemyKind.SPIRE_CULTIST -> {
                e.attackTimer = 2.95f * cdScale
                e.patternPhase++
                val bolts = 5
                val spinDir = if (e.patternPhase % 2 == 0) 0.85f else -0.85f
                val rot = e.patternPhase * 0.28f
                for (k in 0 until bolts) {
                    val a = angleToPlayer + rot + k * (PI.toFloat() * 2f / bolts)
                    spawnTrickyEnemyBullet(
                        e.x, e.y, a, 230f * spdScale, 8.2f, dmg, 0xFFB366FF.toInt(), bv,
                        motionKind = ProjectileMotionKind.SPIRAL_CURVE, curveRate = spinDir
                    )
                }
            }
            EnemyKind.RAIL_SNIPER -> {
                e.attackTimer = 3.15f * cdScale
                spawnEnemyBullet(e.x, e.y, angleToPlayer, 560f * spdScale, 5.5f, dmg + 4, 0xFFFFD166.toInt(), bv)
                spawnTrickyEnemyBullet(
                    e.x, e.y, angleToPlayer - 0.65f, 250f * spdScale, 5.8f, dmg + 1, 0xFFFFD166.toInt(), bv,
                    motionKind = ProjectileMotionKind.STUTTER_HOMING, stutterDelay = 0.50f, burstSpeed = 520f * spdScale
                )
                spawnTrickyEnemyBullet(
                    e.x, e.y, angleToPlayer + 0.65f, 250f * spdScale, 5.8f, dmg + 1, 0xFFFFD166.toInt(), bv,
                    motionKind = ProjectileMotionKind.STUTTER_HOMING, stutterDelay = 0.50f, burstSpeed = 520f * spdScale
                )
            }
            EnemyKind.VOID_KNIGHT -> {
                e.attackTimer = 2.65f * cdScale
                val spreads = floatArrayOf(-0.45f, 0f, 0.45f)
                val curves = floatArrayOf(0.9f, -0.9f, -0.9f)
                for (i in 0..2) {
                    spawnTrickyEnemyBullet(
                        e.x, e.y, angleToPlayer + spreads[i], 300f * spdScale, 9f, dmg, 0xFFC084FC.toInt(), bv,
                        motionKind = ProjectileMotionKind.ENEMY_BOOMERANG, curveRate = curves[i], life = 2.5f
                    )
                }
            }
            EnemyKind.FROST_ELEMENTAL -> {
                e.patternPhase++
                if (e.patternPhase % 2 == 0) {
                    e.attackTimer = 2.75f * cdScale
                    spawnTrickyEnemyBullet(
                        e.x, e.y, angleToPlayer, 210f * spdScale, 15f, dmg + 2, 0xFF67E8F9.toInt(), bv,
                        motionKind = ProjectileMotionKind.SPLIT_BURST, splitAtAge = 0.62f, splitCount = 4, life = 2.6f
                    )
                } else {
                    e.attackTimer = 2.30f * cdScale
                    for (i in -1..1) {
                        spawnTrickyEnemyBullet(
                            e.x, e.y, angleToPlayer + i * 0.22f, 310f * spdScale, 6.2f, dmg, 0xFFA5F3FC.toInt(), bv,
                            motionKind = ProjectileMotionKind.SINE_WAVE, wavePhase = i * 1.4f, waveAmplitude = 180f, life = 3.2f
                        )
                    }
                }
            }
            EnemyKind.VENOM_SPIDER -> {
                e.attackTimer = 2.35f * cdScale
                val phases = floatArrayOf(0f, PI.toFloat(), PI.toFloat() * 0.5f)
                for (i in 0..2) {
                    val spread = (i - 1) * 0.24f
                    spawnTrickyEnemyBullet(
                        e.x, e.y, angleToPlayer + spread, 275f * spdScale, 6.8f, dmg, 0xFF84CC16.toInt(), bv,
                        motionKind = ProjectileMotionKind.SINE_WAVE, wavePhase = phases[i], waveAmplitude = 210f, life = 3.2f
                    )
                }
            }
            EnemyKind.MECHA_TURRET -> {
                e.attackTimer = 3.10f * cdScale
                spawnTrickyEnemyBullet(
                    e.x, e.y, angleToPlayer, 200f * spdScale, 16f, dmg + 6, 0xFFFF6B35.toInt(), BulletVisualKind.ENEMY_FIRE_BOMB,
                    motionKind = ProjectileMotionKind.SPLIT_BURST, splitAtAge = 0.68f, splitCount = 5, life = 2.8f
                )
                spawnTrickyEnemyBullet(
                    e.x, e.y, angleToPlayer - 0.36f, 290f * spdScale, 7.2f, dmg, 0xFFFACC15.toInt(), bv,
                    motionKind = ProjectileMotionKind.SPIRAL_CURVE, curveRate = 0.72f
                )
                spawnTrickyEnemyBullet(
                    e.x, e.y, angleToPlayer + 0.36f, 290f * spdScale, 7.2f, dmg, 0xFFFACC15.toInt(), bv,
                    motionKind = ProjectileMotionKind.SPIRAL_CURVE, curveRate = -0.72f
                )
            }
            EnemyKind.SHADOW_ASSASSIN -> {
                e.attackTimer = 2.25f * cdScale
                val spreads = floatArrayOf(-0.95f, 0f, 0.95f)
                for (i in 0..2) {
                    spawnTrickyEnemyBullet(
                        e.x, e.y, angleToPlayer + spreads[i], 270f * spdScale, 5.5f, dmg + 2, 0xFFE879F9.toInt(), bv,
                        motionKind = ProjectileMotionKind.STUTTER_HOMING, stutterDelay = 0.36f, burstSpeed = 510f * spdScale
                    )
                }
            }
            EnemyKind.GOBLIN_BOMBER -> {
                // Lobs a wall-crossing magma bomb onto player's position with a ground blast telegraph!
                e.attackTimer = 3.20f * cdScale
                val tx = (playerX + (rng.nextFloat() - 0.5f) * 70f).coerceIn(wallThickness + 30f, worldWidth - wallThickness - 30f)
                val ty = (playerY + (rng.nextFloat() - 0.5f) * 70f).coerceIn(wallThickness + 30f, worldHeight - wallThickness - 30f)
                projectiles.add(
                    Projectile(
                        x = e.x, y = e.y, vx = 0f, vy = 0f,
                        radius = 10f, damage = dmg + 5, fromPlayer = false,
                        colorHex = 0xFFFF6B35.toInt(), life = 0.96f, maxLife = 0.96f,
                        motionKind = ProjectileMotionKind.LOB_ARC,
                        startX = e.x, startY = e.y, targetX = tx, targetY = ty,
                        explosionRadius = 78f,
                        visualKind = BulletVisualKind.ENEMY_FIRE_BOMB
                    )
                )
            }
            EnemyKind.ABYSS_NECROMANCER -> {
                // Slow waving abyssal spirit orbs
                e.attackTimer = 2.90f * cdScale
                for (i in -1..1) {
                    spawnTrickyEnemyBullet(
                        e.x, e.y, angleToPlayer + i * 0.42f, 245f * spdScale, 9f, dmg, 0xFFB366FF.toInt(), BulletVisualKind.ENEMY_HEX_SKULL,
                        motionKind = ProjectileMotionKind.SINE_WAVE, wavePhase = i * 1.5f, waveAmplitude = 200f, life = 3.2f
                    )
                }
            }
            EnemyKind.SHIELD_JUGGERNAUT -> {
                e.attackTimer = 2.85f * cdScale
                spawnTrickyEnemyBullet(
                    e.x, e.y, angleToPlayer - 0.34f, 240f * spdScale, 10.5f, dmg + 2, 0xFF38BDF8.toInt(), bv,
                    motionKind = ProjectileMotionKind.SPIRAL_CURVE, curveRate = 0.80f
                )
                spawnTrickyEnemyBullet(
                    e.x, e.y, angleToPlayer + 0.34f, 240f * spdScale, 10.5f, dmg + 2, 0xFF38BDF8.toInt(), bv,
                    motionKind = ProjectileMotionKind.SPIRAL_CURVE, curveRate = -0.80f
                )
                spawnTrickyEnemyBullet(
                    e.x, e.y, angleToPlayer, 225f * spdScale, 13.5f, dmg + 3, 0xFF38BDF8.toInt(), bv,
                    motionKind = ProjectileMotionKind.SPLIT_BURST, splitAtAge = 0.60f, splitCount = 3, life = 2.6f
                )
            }
            EnemyKind.MAGMA_GEOMANCER -> {
                e.attackTimer = 2.80f * cdScale
                val curves = floatArrayOf(-0.80f, 0f, 0.80f)
                val spreads = floatArrayOf(-0.26f, 0f, 0.26f)
                for (i in 0..2) {
                    spawnTrickyEnemyBullet(
                        e.x, e.y, angleToPlayer + spreads[i], 265f * spdScale, 8.2f, dmg, 0xFFFF6B35.toInt(), bv,
                        motionKind = ProjectileMotionKind.SPIRAL_CURVE, curveRate = curves[i]
                    )
                }
            }
            EnemyKind.FROST_WEAVER -> {
                e.attackTimer = 2.65f * cdScale
                spawnTrickyEnemyBullet(
                    e.x, e.y, angleToPlayer, 295f * spdScale, 6.8f, dmg, 0xFF67E8F9.toInt(), bv,
                    motionKind = ProjectileMotionKind.SINE_WAVE, wavePhase = 0f, waveAmplitude = 185f, life = 3.2f
                )
                spawnTrickyEnemyBullet(
                    e.x, e.y, angleToPlayer, 295f * spdScale, 6.8f, dmg, 0xFF67E8F9.toInt(), bv,
                    motionKind = ProjectileMotionKind.SINE_WAVE, wavePhase = PI.toFloat(), waveAmplitude = 185f, life = 3.2f
                )
            }
            EnemyKind.ELITE_VALKYRIE -> {
                e.attackTimer = 2.25f * cdScale
                e.patternPhase++
                val count = 6
                val spinDir = if (e.patternPhase % 2 == 0) 0.78f else -0.78f
                val rot = e.patternPhase * 0.35f
                for (k in 0 until count) {
                    val a = rot + k * (PI.toFloat() * 2f / count)
                    spawnTrickyEnemyBullet(
                        e.x, e.y, a, 270f * spdScale, 8.5f, dmg, 0xFFFF4D6D.toInt(), bv,
                        motionKind = ProjectileMotionKind.SPIRAL_CURVE, curveRate = spinDir
                    )
                }
                spawnTrickyEnemyBullet(
                    e.x, e.y, angleToPlayer - 0.32f, 345f * spdScale, 11f, dmg + 3, 0xFFFFD166.toInt(), BulletVisualKind.BOSS_CRIMSON_BLADE,
                    motionKind = ProjectileMotionKind.ENEMY_BOOMERANG, curveRate = 0.85f, life = 2.6f
                )
                spawnTrickyEnemyBullet(
                    e.x, e.y, angleToPlayer + 0.32f, 345f * spdScale, 11f, dmg + 3, 0xFFFFD166.toInt(), BulletVisualKind.BOSS_CRIMSON_BLADE,
                    motionKind = ProjectileMotionKind.ENEMY_BOOMERANG, curveRate = -0.85f, life = 2.6f
                )
            }
            EnemyKind.BOSS_OVERLORD -> {
                val p = e.bossPhase
                val rageCd = when (p) { 3 -> 0.78f; 2 -> 0.88f; else -> 1f }
                e.patternPhase++
                when (e.patternPhase % 4) {
                    0 -> {
                        e.attackTimer = 1.65f * cdScale * rageCd
                        val ring = 6 + p * 2
                        val offset = e.patternPhase * 0.28f
                        for (k in 0 until ring) {
                            val spin = if (k % 2 == 0) 0.88f else -0.88f
                            spawnTrickyEnemyBullet(
                                e.x, e.y, offset + k * (PI.toFloat() * 2f / ring), 245f * spdScale, 8.8f, dmg, 0xFFFF2E63.toInt(), bv,
                                motionKind = ProjectileMotionKind.SPIRAL_CURVE, curveRate = spin
                            )
                        }
                    }
                    1 -> {
                        e.attackTimer = 1.85f * cdScale * rageCd
                        val beams = if (p >= 2) 4 else 2
                        for (k in 0 until beams) {
                            val a = angleToPlayer + k * (PI.toFloat() / beams)
                            bossTelegraphs.add(
                                BossTelegraph(
                                    id = nextEntityId++,
                                    kind = BossTelegraphKind.LASER_BEAM,
                                    x = e.x, y = e.y,
                                    endX = e.x + cos(a) * 980f,
                                    endY = e.y + sin(a) * 980f,
                                    radius = 18f,
                                    colorHex = 0xFFFF2E63.toInt(),
                                    timer = 0.88f, maxTimer = 0.88f,
                                    damage = dmg + 10,
                                    ownerEnemyId = e.id
                                )
                            )
                        }
                    }
                    2 -> {
                        e.attackTimer = 1.75f * cdScale * rageCd
                        repeat(2 + p) { idx ->
                            val ox = if (idx == 0) 0f else (rng.nextFloat() - 0.5f) * 260f
                            val oy = if (idx == 0) 0f else (rng.nextFloat() - 0.5f) * 220f
                            bossTelegraphs.add(
                                BossTelegraph(
                                    id = nextEntityId++,
                                    kind = BossTelegraphKind.CIRCLE_BLAST,
                                    x = (playerX + ox).coerceIn(wallThickness + 50f, worldWidth - wallThickness - 50f),
                                    y = (playerY + oy).coerceIn(wallThickness + 50f, worldHeight - wallThickness - 50f),
                                    radius = 74f,
                                    colorHex = 0xFFFFB830.toInt(),
                                    timer = 0.94f, maxTimer = 0.94f,
                                    damage = dmg + 8
                                )
                            )
                        }
                    }
                    else -> {
                        e.attackTimer = 1.70f * cdScale * rageCd
                        for (k in 0 until 4) {
                            val a = angleToPlayer + k * (PI.toFloat() * 0.5f) + 0.3f
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 210f * spdScale, 14f, dmg + 3, 0xFFFF6B35.toInt(), BulletVisualKind.BOSS_VOID_STAR,
                                motionKind = ProjectileMotionKind.SPLIT_BURST, splitAtAge = 0.65f, splitCount = 4, life = 2.8f
                            )
                        }
                    }
                }
            }
            EnemyKind.BOSS_CRIMSON_EMPRESS -> {
                val p = e.bossPhase
                val rageCd = when (p) { 3 -> 0.78f; 2 -> 0.88f; else -> 1f }
                e.patternPhase++
                when (e.patternPhase % 4) {
                    0 -> {
                        e.attackTimer = 1.55f * cdScale * rageCd
                        val blades = 3 + p
                        for (i in 0 until blades) {
                            val frac = i.toFloat() / (blades - 1).coerceAtLeast(1) - 0.5f
                            val a = angleToPlayer + frac * 1.1f
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 305f * spdScale, 8.2f, dmg + 2, 0xFFFF2E63.toInt(), BulletVisualKind.BOSS_CRIMSON_BLADE,
                                motionKind = ProjectileMotionKind.SINE_WAVE, wavePhase = i * 1.0f, waveAmplitude = 215f, life = 3.2f
                            )
                        }
                    }
                    1 -> {
                        e.attackTimer = 1.80f * cdScale * rageCd
                        repeat(2 + p) { idx ->
                            val a = idx * (PI.toFloat() * 2f / (2 + p))
                            val distOff = if (idx == 0) 0f else 118f
                            bossTelegraphs.add(
                                BossTelegraph(
                                    id = nextEntityId++,
                                    kind = BossTelegraphKind.CIRCLE_BLAST,
                                    x = (playerX + cos(a) * distOff).coerceIn(wallThickness + 55f, worldWidth - wallThickness - 55f),
                                    y = (playerY + sin(a) * distOff).coerceIn(wallThickness + 55f, worldHeight - wallThickness - 55f),
                                    radius = 68f,
                                    colorHex = 0xFFFF2E63.toInt(),
                                    timer = 0.90f, maxTimer = 0.90f,
                                    damage = dmg + 9
                                )
                            )
                        }
                    }
                    2 -> {
                        e.attackTimer = 1.75f * cdScale * rageCd
                        bossTelegraphs.add(
                            BossTelegraph(
                                id = nextEntityId++,
                                kind = BossTelegraphKind.CHARGE_LANE,
                                x = e.x, y = e.y,
                                endX = (e.x + cos(angleToPlayer) * 390f).coerceIn(wallThickness + 40f, worldWidth - wallThickness - 40f),
                                endY = (e.y + sin(angleToPlayer) * 390f).coerceIn(wallThickness + 40f, worldHeight - wallThickness - 40f),
                                radius = 38f,
                                colorHex = 0xFFFF4D6D.toInt(),
                                timer = 0.68f, maxTimer = 0.68f,
                                damage = dmg + 8,
                                ownerEnemyId = e.id
                            )
                        )
                    }
                    else -> {
                        e.attackTimer = 1.65f * cdScale * rageCd
                        val petals = 4 + p
                        for (k in 0 until petals) {
                            val a = e.patternPhase * 0.35f + k * (PI.toFloat() * 2f / petals)
                            if (k % 2 == 0) {
                                spawnTrickyEnemyBullet(
                                    e.x, e.y, a, 285f * spdScale, 9f, dmg, 0xFFFB7185.toInt(), bv,
                                    motionKind = ProjectileMotionKind.ENEMY_BOOMERANG, curveRate = 0.85f, life = 2.7f
                                )
                            } else {
                                spawnTrickyEnemyBullet(
                                    e.x, e.y, a, 245f * spdScale, 7.2f, dmg, 0xFFFF4D6D.toInt(), bv,
                                    motionKind = ProjectileMotionKind.STUTTER_HOMING, stutterDelay = 0.45f, burstSpeed = 480f * spdScale
                                )
                            }
                        }
                    }
                }
            }
            EnemyKind.BOSS_VOID_ARCHITECT -> {
                val p = e.bossPhase
                val rageCd = when (p) { 3 -> 0.78f; 2 -> 0.88f; else -> 1f }
                e.patternPhase++
                when (e.patternPhase % 4) {
                    0 -> {
                        e.attackTimer = 1.90f * cdScale * rageCd
                        val rays = 3 + p
                        val rot = e.patternPhase * 0.4f
                        for (k in 0 until rays) {
                            val a = rot + k * (PI.toFloat() * 2f / rays)
                            bossTelegraphs.add(
                                BossTelegraph(
                                    id = nextEntityId++,
                                    kind = BossTelegraphKind.LASER_BEAM,
                                    x = e.x, y = e.y,
                                    endX = e.x + cos(a) * 1050f,
                                    endY = e.y + sin(a) * 1050f,
                                    radius = 16f,
                                    colorHex = 0xFF00F0FF.toInt(),
                                    timer = 0.92f, maxTimer = 0.92f,
                                    damage = dmg + 10,
                                    ownerEnemyId = e.id
                                )
                            )
                        }
                    }
                    1 -> {
                        e.attackTimer = 1.65f * cdScale * rageCd
                        for (k in 0 until 6) {
                            val a = angleToPlayer + k * (PI.toFloat() * 2f / 6f)
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 250f * spdScale, 9.5f, dmg + 3, 0xFFB366FF.toInt(), bv,
                                motionKind = ProjectileMotionKind.STUTTER_HOMING, stutterDelay = 0.48f, burstSpeed = 500f * spdScale
                            )
                        }
                    }
                    2 -> {
                        e.attackTimer = 1.85f * cdScale * rageCd
                        if (hazardZones.size < 10) {
                            addTemporaryHazardZone(
                                x = playerX,
                                y = playerY,
                                radius = 74f,
                                kind = if (p >= 2) HazardTileKind.LAVA else HazardTileKind.FROST,
                                duration = 10f
                            )
                        }
                        bossTelegraphs.add(
                            BossTelegraph(
                                id = nextEntityId++,
                                kind = BossTelegraphKind.LASER_BEAM,
                                x = e.x, y = e.y,
                                endX = e.x + cos(angleToPlayer) * 1050f,
                                endY = e.y + sin(angleToPlayer) * 1050f,
                                radius = 22f,
                                colorHex = 0xFFFFD166.toInt(),
                                timer = 0.80f, maxTimer = 0.80f,
                                damage = dmg + 12,
                                ownerEnemyId = e.id
                            )
                        )
                    }
                    else -> {
                        e.attackTimer = 1.70f * cdScale * rageCd
                        val ring = 6 + p
                        for (k in 0 until ring) {
                            val a = k * (PI.toFloat() * 2f / ring)
                            if (k % 2 == 0) {
                                spawnTrickyEnemyBullet(
                                    e.x, e.y, a, 225f * spdScale, 12.5f, dmg + 2, 0xFF38BDF8.toInt(), bv,
                                    motionKind = ProjectileMotionKind.SPLIT_BURST, splitAtAge = 0.65f, splitCount = 3, life = 2.8f
                                )
                            } else {
                                spawnTrickyEnemyBullet(
                                    e.x, e.y, a, 245f * spdScale, 8.8f, dmg, 0xFF00F0FF.toInt(), BulletVisualKind.ENEMY_FROST_SHARD,
                                    motionKind = ProjectileMotionKind.SPIRAL_CURVE, curveRate = if (e.patternPhase % 2 == 0) 0.90f else -0.90f
                                )
                            }
                        }
                    }
                }
            }
            // ==================== 9 Individual Legacy & New Elite Boss Rotations ====================
            EnemyKind.ELITE_LEGACY_VOID_KNIGHT -> {
                val p = e.bossPhase
                e.patternPhase++
                when (e.patternPhase % 3) {
                    0 -> {
                        e.attackTimer = 1.65f * cdScale
                        bossTelegraphs.add(
                            BossTelegraph(
                                nextEntityId++, BossTelegraphKind.CHARGE_LANE,
                                e.x, e.y,
                                (e.x + cos(angleToPlayer) * 390f).coerceIn(wallThickness + 40f, worldWidth - wallThickness - 40f),
                                (e.y + sin(angleToPlayer) * 390f).coerceIn(wallThickness + 40f, worldHeight - wallThickness - 40f),
                                36f, 0xFFFF2E63.toInt(), 0.72f, 0.72f, dmg + 9, e.id
                            )
                        )
                    }
                    1 -> {
                        e.attackTimer = 1.75f * cdScale
                        val bolts = 5 + p * 2
                        for (k in 0 until bolts) {
                            val a = angleToPlayer + (k - bolts / 2) * 0.22f
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 285f * spdScale, 9.5f, dmg + 2, 0xFFFF2E63.toInt(), bv,
                                motionKind = ProjectileMotionKind.ENEMY_BOOMERANG, curveRate = if (k % 2 == 0) 0.85f else -0.85f, life = 2.6f
                            )
                        }
                    }
                    else -> {
                        e.attackTimer = 1.85f * cdScale
                        repeat(2 + p) { idx ->
                            val ox = (idx - 1) * 105f
                            val oy = if (idx % 2 == 0) -65f else 65f
                            bossTelegraphs.add(
                                BossTelegraph(
                                    id = nextEntityId++, kind = BossTelegraphKind.DELAYED_MINE,
                                    x = (playerX + ox).coerceIn(wallThickness + 55f, worldWidth - wallThickness - 55f),
                                    y = (playerY + oy).coerceIn(wallThickness + 55f, worldHeight - wallThickness - 55f),
                                    radius = 62f, colorHex = 0xFFFF4D6D.toInt(), timer = 1.15f, maxTimer = 1.15f,
                                    damage = dmg + 10, spawnHazardOnDetonate = HazardTileKind.LAVA
                                )
                            )
                        }
                    }
                }
            }
            EnemyKind.ELITE_SOLAR_INQUISITOR -> {
                val p = e.bossPhase
                e.patternPhase++
                when (e.patternPhase % 3) {
                    0 -> {
                        e.attackTimer = 1.70f * cdScale
                        val rays = 4
                        val rot = angleToPlayer + e.patternPhase * 0.35f
                        for (k in 0 until rays) {
                            val a = rot + k * (PI.toFloat() * 0.5f)
                            bossTelegraphs.add(
                                BossTelegraph(
                                    nextEntityId++, BossTelegraphKind.LASER_BEAM,
                                    e.x, e.y, e.x + cos(a) * 1020f, e.y + sin(a) * 1020f,
                                    17f, 0xFFFF6B35.toInt(), 0.84f, 0.84f, dmg + 10, e.id
                                )
                            )
                        }
                    }
                    1 -> {
                        e.attackTimer = 1.65f * cdScale
                        val count = 4 + p
                        for (k in 0 until count) {
                            val a = angleToPlayer + (k - (count - 1) * 0.5f) * 0.34f
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 320f * spdScale, 9f, dmg + 3, 0xFFFFB830.toInt(), bv,
                                motionKind = ProjectileMotionKind.WALL_BOUNCE, bouncesRemaining = 2, life = 3.8f
                            )
                        }
                    }
                    else -> {
                        e.attackTimer = 1.85f * cdScale
                        bossTelegraphs.add(
                            BossTelegraph(
                                id = nextEntityId++, kind = BossTelegraphKind.RING_SHOCKWAVE,
                                x = e.x, y = e.y, radius = 250f + p * 35f, innerRadius = 115f,
                                colorHex = 0xFFFFB830.toInt(), timer = 0.96f, maxTimer = 0.96f, damage = dmg + 11, ownerEnemyId = e.id
                            )
                        )
                    }
                }
            }
            EnemyKind.ELITE_LEGACY_FROST_LORD -> {
                val p = e.bossPhase
                e.patternPhase++
                when (e.patternPhase % 3) {
                    0 -> {
                        e.attackTimer = 1.72f * cdScale
                        bossTelegraphs.add(
                            BossTelegraph(
                                id = nextEntityId++, kind = BossTelegraphKind.RING_SHOCKWAVE,
                                x = playerX, y = playerY, radius = 195f, innerRadius = 82f,
                                colorHex = 0xFF67E8F9.toInt(), timer = 0.98f, maxTimer = 0.98f, damage = dmg + 9
                            )
                        )
                    }
                    1 -> {
                        e.attackTimer = 1.68f * cdScale
                        val waves = 5 + p
                        for (i in 0 until waves) {
                            val frac = i.toFloat() / (waves - 1).coerceAtLeast(1) - 0.5f
                            spawnTrickyEnemyBullet(
                                e.x, e.y, angleToPlayer + frac * 1.15f, 295f * spdScale, 7.6f, dmg, 0xFF67E8F9.toInt(), bv,
                                motionKind = ProjectileMotionKind.SINE_WAVE, wavePhase = i * 1.1f, waveAmplitude = 195f, life = 3.2f
                            )
                        }
                    }
                    else -> {
                        e.attackTimer = 1.80f * cdScale
                        addTemporaryHazardZone(playerX, playerY, 74f, HazardTileKind.FROST, 8.0f)
                        val ring = 6 + p * 2
                        for (k in 0 until ring) {
                            val a = e.patternPhase * 0.35f + k * (PI.toFloat() * 2f / ring)
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 240f * spdScale, 8.8f, dmg, 0xFFBAE6FD.toInt(), bv,
                                motionKind = ProjectileMotionKind.SPIRAL_CURVE, curveRate = if (k % 2 == 0) 0.85f else -0.85f
                            )
                        }
                    }
                }
            }
            EnemyKind.ELITE_LEGACY_ABYSS_LICH -> {
                val p = e.bossPhase
                e.patternPhase++
                when (e.patternPhase % 3) {
                    0 -> {
                        e.attackTimer = 1.82f * cdScale
                        for (k in 0 until 3 + (p - 1)) {
                            val a = angleToPlayer + (k - 1) * 0.48f
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 210f * spdScale, 14f, dmg + 3, 0xFFC084FC.toInt(), bv,
                                motionKind = ProjectileMotionKind.SPLIT_BURST, splitAtAge = 0.62f, splitCount = 4, life = 2.8f
                            )
                        }
                    }
                    1 -> {
                        e.attackTimer = 1.72f * cdScale
                        val skulls = 4 + p * 2
                        for (k in 0 until skulls) {
                            val a = angleToPlayer + k * (PI.toFloat() * 2f / skulls)
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 245f * spdScale, 8f, dmg + 2, 0xFFC084FC.toInt(), bv,
                                motionKind = ProjectileMotionKind.STUTTER_HOMING, stutterDelay = 0.48f, burstSpeed = 485f * spdScale
                            )
                        }
                    }
                    else -> {
                        e.attackTimer = 1.88f * cdScale
                        repeat(3) { idx ->
                            val ang = idx * (PI.toFloat() * 2f / 3f) + e.patternPhase * 0.4f
                            bossTelegraphs.add(
                                BossTelegraph(
                                    id = nextEntityId++, kind = BossTelegraphKind.DELAYED_MINE,
                                    x = (playerX + cos(ang) * 110f).coerceIn(wallThickness + 55f, worldWidth - wallThickness - 55f),
                                    y = (playerY + sin(ang) * 110f).coerceIn(wallThickness + 55f, worldHeight - wallThickness - 55f),
                                    radius = 68f, colorHex = 0xFFE879F9.toInt(), timer = 1.25f, maxTimer = 1.25f,
                                    damage = dmg + 10, spawnHazardOnDetonate = HazardTileKind.FROST
                                )
                            )
                        }
                    }
                }
            }
            EnemyKind.ELITE_LEGACY_MECHA_TITAN -> {
                val p = e.bossPhase
                e.patternPhase++
                when (e.patternPhase % 3) {
                    0 -> {
                        e.attackTimer = 1.86f * cdScale
                        val rays = 2 + p
                        for (k in 0 until rays) {
                            val a = angleToPlayer + (k - (rays - 1) * 0.5f) * 0.36f
                            bossTelegraphs.add(
                                BossTelegraph(
                                    nextEntityId++, BossTelegraphKind.LASER_BEAM,
                                    e.x, e.y, e.x + cos(a) * 1020f, e.y + sin(a) * 1020f,
                                    19f, 0xFFFACC15.toInt(), 0.88f, 0.88f, dmg + 11, e.id
                                )
                            )
                        }
                    }
                    1 -> {
                        e.attackTimer = 1.78f * cdScale
                        repeat(3 + (p - 1)) { idx ->
                            val tx = (playerX + (idx - 1) * 95f).coerceIn(wallThickness + 45f, worldWidth - wallThickness - 45f)
                            val ty = (playerY + (rng.nextFloat() - 0.5f) * 85f).coerceIn(wallThickness + 45f, worldHeight - wallThickness - 45f)
                            projectiles.add(
                                Projectile(
                                    x = e.x, y = e.y, vx = 0f, vy = 0f, radius = 12f, damage = dmg + 5, fromPlayer = false,
                                    colorHex = 0xFFFACC15.toInt(), life = 0.92f, maxLife = 0.92f, motionKind = ProjectileMotionKind.LOB_ARC,
                                    startX = e.x, startY = e.y, targetX = tx, targetY = ty, explosionRadius = 86f,
                                    visualKind = BulletVisualKind.ENEMY_FIRE_BOMB
                                )
                            )
                        }
                    }
                    else -> {
                        e.attackTimer = 1.65f * cdScale
                        val shells = 5 + p
                        for (k in 0 until shells) {
                            val a = angleToPlayer + (k - (shells - 1) * 0.5f) * 0.28f
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 330f * spdScale, 9.2f, dmg + 3, 0xFFFFB830.toInt(), bv,
                                motionKind = ProjectileMotionKind.WALL_BOUNCE, bouncesRemaining = 2, life = 3.6f
                            )
                        }
                    }
                }
            }
            EnemyKind.ELITE_LEGACY_IRON_JUGGERNAUT -> {
                val p = e.bossPhase
                e.patternPhase++
                when (e.patternPhase % 3) {
                    0 -> {
                        e.attackTimer = 1.80f * cdScale
                        bossTelegraphs.add(
                            BossTelegraph(
                                nextEntityId++, BossTelegraphKind.CHARGE_LANE,
                                e.x, e.y,
                                (e.x + cos(angleToPlayer) * 410f).coerceIn(wallThickness + 40f, worldWidth - wallThickness - 40f),
                                (e.y + sin(angleToPlayer) * 410f).coerceIn(wallThickness + 40f, worldHeight - wallThickness - 40f),
                                44f, 0xFF38BDF8.toInt(), 0.70f, 0.70f, dmg + 12, e.id
                            )
                        )
                    }
                    1 -> {
                        e.attackTimer = 1.82f * cdScale
                        bossTelegraphs.add(
                            BossTelegraph(
                                id = nextEntityId++, kind = BossTelegraphKind.RING_SHOCKWAVE,
                                x = e.x, y = e.y, radius = 240f + p * 28f, innerRadius = 96f,
                                colorHex = 0xFF38BDF8.toInt(), timer = 0.88f, maxTimer = 0.88f, damage = dmg + 10, ownerEnemyId = e.id
                            )
                        )
                    }
                    else -> {
                        e.attackTimer = 1.68f * cdScale
                        val axes = 4 + p
                        for (k in 0 until axes) {
                            val a = angleToPlayer + (k - (axes - 1) * 0.5f) * 0.30f
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 295f * spdScale, 11f, dmg + 2, 0xFF38BDF8.toInt(), bv,
                                motionKind = ProjectileMotionKind.ENEMY_BOOMERANG, curveRate = if (k % 2 == 0) 0.9f else -0.9f, life = 2.6f
                            )
                        }
                    }
                }
            }
            EnemyKind.ELITE_LEGACY_SHADOW_REAPER -> {
                val p = e.bossPhase
                e.patternPhase++
                when (e.patternPhase % 3) {
                    0 -> {
                        e.attackTimer = 1.52f * cdScale
                        val scythes = 5 + p
                        for (k in 0 until scythes) {
                            val a = angleToPlayer + (k - (scythes - 1) * 0.5f) * 0.28f
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 315f * spdScale, 10f, dmg + 3, 0xFFE879F9.toInt(), BulletVisualKind.BOSS_CRIMSON_BLADE,
                                motionKind = ProjectileMotionKind.ENEMY_BOOMERANG, curveRate = if (k % 2 == 0) 0.95f else -0.95f, life = 2.7f
                            )
                        }
                    }
                    1 -> {
                        e.attackTimer = 1.58f * cdScale
                        val kunai = 5 + p * 2
                        for (k in 0 until kunai) {
                            val a = angleToPlayer + k * (PI.toFloat() * 2f / kunai)
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 265f * spdScale, 7.2f, dmg + 2, 0xFFC084FC.toInt(), bv,
                                motionKind = ProjectileMotionKind.STUTTER_HOMING, stutterDelay = 0.35f, burstSpeed = 540f * spdScale
                            )
                        }
                    }
                    else -> {
                        e.attackTimer = 1.68f * cdScale
                        bossTelegraphs.add(
                            BossTelegraph(
                                nextEntityId++, BossTelegraphKind.CHARGE_LANE,
                                e.x, e.y,
                                (e.x + cos(angleToPlayer) * 430f).coerceIn(wallThickness + 40f, worldWidth - wallThickness - 40f),
                                (e.y + sin(angleToPlayer) * 430f).coerceIn(wallThickness + 40f, worldHeight - wallThickness - 40f),
                                32f, 0xFFE879F9.toInt(), 0.58f, 0.58f, dmg + 10, e.id
                            )
                        )
                    }
                }
            }
            EnemyKind.ELITE_STORM_VALKYRIE -> {
                val p = e.bossPhase
                e.patternPhase++
                when (e.patternPhase % 3) {
                    0 -> {
                        e.attackTimer = 1.72f * cdScale
                        val beams = 3 + (p - 1)
                        for (k in 0 until beams) {
                            val a = angleToPlayer + (k - (beams - 1) * 0.5f) * 0.38f
                            bossTelegraphs.add(
                                BossTelegraph(
                                    nextEntityId++, BossTelegraphKind.LASER_BEAM,
                                    e.x, e.y, e.x + cos(a) * 1000f, e.y + sin(a) * 1000f,
                                    16f, 0xFF38BDF8.toInt(), 0.78f, 0.78f, dmg + 10, e.id
                                )
                            )
                        }
                    }
                    1 -> {
                        e.attackTimer = 1.60f * cdScale
                        val orbs = 5 + p
                        for (k in 0 until orbs) {
                            val a = angleToPlayer + k * (PI.toFloat() * 2f / orbs)
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 355f * spdScale, 8.2f, dmg + 2, 0xFF67E8F9.toInt(), bv,
                                motionKind = ProjectileMotionKind.WALL_BOUNCE, bouncesRemaining = 2, life = 3.6f
                            )
                        }
                    }
                    else -> {
                        e.attackTimer = 1.78f * cdScale
                        bossTelegraphs.add(
                            BossTelegraph(
                                id = nextEntityId++, kind = BossTelegraphKind.RING_SHOCKWAVE,
                                x = playerX, y = playerY, radius = 210f, innerRadius = 90f,
                                colorHex = 0xFF38BDF8.toInt(), timer = 0.88f, maxTimer = 0.88f, damage = dmg + 9
                            )
                        )
                    }
                }
            }
            EnemyKind.ELITE_VENOM_MATRIARCH -> {
                val p = e.bossPhase
                e.patternPhase++
                when (e.patternPhase % 3) {
                    0 -> {
                        e.attackTimer = 1.80f * cdScale
                        repeat(3 + (p - 1)) { idx ->
                            val ox = (idx - 1) * 110f + (rng.nextFloat() - 0.5f) * 30f
                            val oy = (rng.nextFloat() - 0.5f) * 120f
                            bossTelegraphs.add(
                                BossTelegraph(
                                    id = nextEntityId++, kind = BossTelegraphKind.DELAYED_MINE,
                                    x = (playerX + ox).coerceIn(wallThickness + 55f, worldWidth - wallThickness - 55f),
                                    y = (playerY + oy).coerceIn(wallThickness + 55f, worldHeight - wallThickness - 55f),
                                    radius = 66f, colorHex = 0xFF84CC16.toInt(), timer = 1.18f, maxTimer = 1.18f,
                                    damage = dmg + 9, spawnHazardOnDetonate = HazardTileKind.LAVA
                                )
                            )
                        }
                    }
                    1 -> {
                        e.attackTimer = 1.64f * cdScale
                        val needles = 6 + p
                        for (i in 0 until needles) {
                            val frac = i.toFloat() / (needles - 1).coerceAtLeast(1) - 0.5f
                            spawnTrickyEnemyBullet(
                                e.x, e.y, angleToPlayer + frac * 1.25f, 300f * spdScale, 7.2f, dmg, 0xFF84CC16.toInt(), bv,
                                motionKind = ProjectileMotionKind.SINE_WAVE, wavePhase = i * 1.3f, waveAmplitude = 215f, life = 3.2f
                            )
                        }
                    }
                    else -> {
                        e.attackTimer = 1.76f * cdScale
                        for (k in 0 until 3 + (p - 1)) {
                            val a = angleToPlayer + (k - 1) * 0.45f
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 215f * spdScale, 13.5f, dmg + 3, 0xFF84CC16.toInt(), BulletVisualKind.ENEMY_SLIME_GLOB,
                                motionKind = ProjectileMotionKind.SPLIT_BURST, splitAtAge = 0.58f, splitCount = 4, life = 2.7f
                            )
                        }
                    }
                }
            }
            // ==================== 3 Sovereign Overlord Boss 6-Skill Modules ====================
            EnemyKind.OVERLORD_SERAPH_AURELIA -> {
                val p = e.bossPhase
                val rageCd = when (p) { 3 -> 0.72f; 2 -> 0.84f; else -> 0.96f }
                e.patternPhase++
                when (e.patternPhase % 6) {
                    0 -> { // Seraphic Cross-Laser Matrix
                        e.attackTimer = 1.75f * cdScale * rageCd
                        val beams = 4 + (p - 1) * 2
                        val rot = e.patternPhase * 0.25f
                        for (k in 0 until beams) {
                            val a = rot + k * (PI.toFloat() * 2f / beams)
                            bossTelegraphs.add(
                                BossTelegraph(
                                    nextEntityId++, BossTelegraphKind.LASER_BEAM,
                                    e.x, e.y, e.x + cos(a) * 1150f, e.y + sin(a) * 1150f,
                                    20f, 0xFFFFD166.toInt(), 0.86f, 0.86f, dmg + 12, e.id
                                )
                            )
                        }
                    }
                    1 -> { // Golden Counter-Spinning Petal Danmaku
                        e.attackTimer = 1.55f * cdScale * rageCd
                        val ring = 10 + p * 2
                        for (k in 0 until ring) {
                            val a = e.patternPhase * 0.2f + k * (PI.toFloat() * 2f / ring)
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 248f * spdScale, 9.2f, dmg + 2, if (k % 2 == 0) 0xFFFFD166.toInt() else 0xFFFF7A45.toInt(), bv,
                                motionKind = ProjectileMotionKind.SPIRAL_CURVE, curveRate = if (k % 2 == 0) 0.92f else -0.92f
                            )
                        }
                    }
                    2 -> { // Solar Judgment Ring Shockwave + Meteor
                        e.attackTimer = 1.70f * cdScale * rageCd
                        bossTelegraphs.add(
                            BossTelegraph(
                                id = nextEntityId++, kind = BossTelegraphKind.RING_SHOCKWAVE,
                                x = e.x, y = e.y, radius = 290f + p * 40f, innerRadius = 128f,
                                colorHex = 0xFFFFD166.toInt(), timer = 0.94f, maxTimer = 0.94f, damage = dmg + 12, ownerEnemyId = e.id
                            )
                        )
                        val count = 2 + p
                        repeat(count) { idx ->
                            val a = idx * (PI.toFloat() * 2f / count)
                            bossTelegraphs.add(
                                BossTelegraph(
                                    nextEntityId++, BossTelegraphKind.CIRCLE_BLAST,
                                    (playerX + cos(a) * 140f).coerceIn(wallThickness + 55f, worldWidth - wallThickness - 55f),
                                    (playerY + sin(a) * 140f).coerceIn(wallThickness + 55f, worldHeight - wallThickness - 55f),
                                    radius = 70f, colorHex = 0xFFFFB830.toInt(), timer = 0.90f, maxTimer = 0.90f, damage = dmg + 11
                                )
                            )
                        }
                    }
                    3 -> { // Twin Radiant Lances (Stutter-Homing Volley)
                        e.attackTimer = 1.60f * cdScale * rageCd
                        for (k in 0 until 6 + p) {
                            val a = angleToPlayer + k * (PI.toFloat() * 2f / (6 + p))
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 265f * spdScale, 8.2f, dmg + 3, 0xFFFFF3B0.toInt(), BulletVisualKind.BOSS_CRIMSON_BLADE,
                                motionKind = ProjectileMotionKind.STUTTER_HOMING, stutterDelay = 0.44f, burstSpeed = 530f * spdScale
                            )
                        }
                    }
                    4 -> { // Sanctified Flame Charge + Lava Seal
                        e.attackTimer = 1.75f * cdScale * rageCd
                        addTemporaryHazardZone(e.x, e.y, 76f, HazardTileKind.LAVA, 9.0f)
                        bossTelegraphs.add(
                            BossTelegraph(
                                nextEntityId++, BossTelegraphKind.CHARGE_LANE,
                                e.x, e.y,
                                (e.x + cos(angleToPlayer) * 440f).coerceIn(wallThickness + 45f, worldWidth - wallThickness - 45f),
                                (e.y + sin(angleToPlayer) * 440f).coerceIn(wallThickness + 45f, worldHeight - wallThickness - 45f),
                                42f, 0xFFFFD166.toInt(), 0.70f, 0.70f, dmg + 12, e.id
                            )
                        )
                    }
                    else -> { // Supernova Split-Burst Halo
                        e.attackTimer = 1.65f * cdScale * rageCd
                        for (k in 0 until 4 + p) {
                            val a = angleToPlayer + k * (PI.toFloat() * 2f / (4 + p))
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 215f * spdScale, 15f, dmg + 4, 0xFFFF6B35.toInt(), bv,
                                motionKind = ProjectileMotionKind.SPLIT_BURST, splitAtAge = 0.62f, splitCount = 4, life = 2.9f
                            )
                        }
                    }
                }
            }
            EnemyKind.OVERLORD_ABYSS_SELENE -> {
                val p = e.bossPhase
                val rageCd = when (p) { 3 -> 0.72f; 2 -> 0.84f; else -> 0.96f }
                e.patternPhase++
                when (e.patternPhase % 6) {
                    0 -> { // Crimson Crescent Boomerang Fan
                        e.attackTimer = 1.50f * cdScale * rageCd
                        val blades = 5 + p * 2
                        for (k in 0 until blades) {
                            val a = angleToPlayer + (k - blades / 2) * 0.24f
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 300f * spdScale, 10.5f, dmg + 3, 0xFFFF2E63.toInt(), BulletVisualKind.BOSS_CRIMSON_BLADE,
                                motionKind = ProjectileMotionKind.ENEMY_BOOMERANG, curveRate = if (k % 2 == 0) 0.95f else -0.95f, life = 2.8f
                            )
                        }
                    }
                    1 -> { // Eclipse Lantern Stutter-Homing Ring
                        e.attackTimer = 1.55f * cdScale * rageCd
                        for (k in 0 until 6 + p * 2) {
                            val a = e.patternPhase * 0.35f + k * (PI.toFloat() * 2f / (6 + p * 2))
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 255f * spdScale, 7.8f, dmg + 2, 0xFFC084FC.toInt(), BulletVisualKind.ENEMY_HEX_SKULL,
                                motionKind = ProjectileMotionKind.STUTTER_HOMING, stutterDelay = 0.42f, burstSpeed = 520f * spdScale
                            )
                        }
                    }
                    2 -> { // Blood Moon Triple Laser Cross
                        e.attackTimer = 1.80f * cdScale * rageCd
                        val rays = 3 + p
                        for (k in 0 until rays) {
                            val a = angleToPlayer + k * (PI.toFloat() / rays)
                            bossTelegraphs.add(
                                BossTelegraph(
                                    nextEntityId++, BossTelegraphKind.LASER_BEAM,
                                    e.x, e.y, e.x + cos(a) * 1120f, e.y + sin(a) * 1120f,
                                    18f, 0xFFFF2E63.toInt(), 0.84f, 0.84f, dmg + 12, e.id
                                )
                            )
                        }
                    }
                    3 -> { // Twilight Scythe Wave Burst
                        e.attackTimer = 1.60f * cdScale * rageCd
                        val count = 6 + p
                        for (i in 0 until count) {
                            val frac = i.toFloat() / (count - 1).coerceAtLeast(1) - 0.5f
                            spawnTrickyEnemyBullet(
                                e.x, e.y, angleToPlayer + frac * 1.4f, 310f * spdScale, 9.0f, dmg + 2, 0xFFFB7185.toInt(), bv,
                                motionKind = ProjectileMotionKind.SINE_WAVE, wavePhase = i * 1.0f, waveAmplitude = 230f, life = 3.2f
                            )
                        }
                    }
                    4 -> { // Lunar Rift Delayed Mines + Ring Shockwave
                        e.attackTimer = 1.75f * cdScale * rageCd
                        repeat(3 + (p - 1)) { idx ->
                            val ox = if (idx == 0) 0f else (rng.nextFloat() - 0.5f) * 280f
                            val oy = if (idx == 0) 0f else (rng.nextFloat() - 0.5f) * 240f
                            bossTelegraphs.add(
                                BossTelegraph(
                                    id = nextEntityId++, kind = BossTelegraphKind.DELAYED_MINE,
                                    x = (playerX + ox).coerceIn(wallThickness + 55f, worldWidth - wallThickness - 55f),
                                    y = (playerY + oy).coerceIn(wallThickness + 55f, worldHeight - wallThickness - 55f),
                                    radius = 72f, colorHex = 0xFFE879F9.toInt(), timer = 1.15f, maxTimer = 1.15f,
                                    damage = dmg + 11, spawnHazardOnDetonate = if (p >= 2) HazardTileKind.LAVA else HazardTileKind.FROST
                                )
                            )
                        }
                    }
                    else -> { // Crimson Moon Charge Slash
                        e.attackTimer = 1.65f * cdScale * rageCd
                        bossTelegraphs.add(
                            BossTelegraph(
                                nextEntityId++, BossTelegraphKind.CHARGE_LANE,
                                e.x, e.y,
                                (e.x + cos(angleToPlayer) * 450f).coerceIn(wallThickness + 45f, worldWidth - wallThickness - 45f),
                                (e.y + sin(angleToPlayer) * 450f).coerceIn(wallThickness + 45f, worldHeight - wallThickness - 45f),
                                40f, 0xFFFF2E63.toInt(), 0.66f, 0.66f, dmg + 12, e.id
                            )
                        )
                    }
                }
            }
            EnemyKind.OVERLORD_ASTRAL_CHRONOS -> {
                val p = e.bossPhase
                val rageCd = when (p) { 3 -> 0.72f; 2 -> 0.84f; else -> 0.96f }
                e.patternPhase++
                when (e.patternPhase % 6) {
                    0 -> { // Clockwork Astrolabe 12-Spoke Spiral
                        e.attackTimer = 1.62f * cdScale * rageCd
                        val spokes = 8 + p * 2
                        for (k in 0 until spokes) {
                            val a = e.patternPhase * 0.28f + k * (PI.toFloat() * 2f / spokes)
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 240f * spdScale, 9.0f, dmg + 2, if (k % 2 == 0) 0xFF38BDF8.toInt() else 0xFFFFD166.toInt(), bv,
                                motionKind = ProjectileMotionKind.SPIRAL_CURVE, curveRate = if (k % 2 == 0) 1.0f else -1.0f
                            )
                        }
                    }
                    1 -> { // Temporal Hourglass Split-Orbs
                        e.attackTimer = 1.68f * cdScale * rageCd
                        for (k in 0 until 4 + p) {
                            val a = angleToPlayer + k * (PI.toFloat() * 2f / (4 + p))
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 210f * spdScale, 15.5f, dmg + 4, 0xFF67E8F9.toInt(), bv,
                                motionKind = ProjectileMotionKind.SPLIT_BURST, splitAtAge = 0.60f, splitCount = 4, life = 3.0f
                            )
                        }
                    }
                    2 -> { // Rotating Celestial Clock-Hand Lasers
                        e.attackTimer = 1.82f * cdScale * rageCd
                        val rays = 4 + p
                        val rot = e.patternPhase * 0.5f
                        for (k in 0 until rays) {
                            val a = rot + k * (PI.toFloat() * 2f / rays)
                            bossTelegraphs.add(
                                BossTelegraph(
                                    nextEntityId++, BossTelegraphKind.LASER_BEAM,
                                    e.x, e.y, e.x + cos(a) * 1200f, e.y + sin(a) * 1200f,
                                    18f, 0xFF38BDF8.toInt(), 0.88f, 0.88f, dmg + 12, e.id
                                )
                            )
                        }
                    }
                    3 -> { // Frozen Time Field + Safe-Gap Meteor Ring
                        e.attackTimer = 1.75f * cdScale * rageCd
                        addTemporaryHazardZone(playerX, playerY, 82f, HazardTileKind.FROST, 9.5f)
                        val blasts = 4 + p
                        repeat(blasts) { idx ->
                            val a = idx * (PI.toFloat() * 2f / blasts)
                            bossTelegraphs.add(
                                BossTelegraph(
                                    nextEntityId++, BossTelegraphKind.CIRCLE_BLAST,
                                    (playerX + cos(a) * 145f).coerceIn(wallThickness + 55f, worldWidth - wallThickness - 55f),
                                    (playerY + sin(a) * 145f).coerceIn(wallThickness + 55f, worldHeight - wallThickness - 55f),
                                    radius = 74f, colorHex = 0xFFFFD166.toInt(), timer = 0.90f, maxTimer = 0.90f, damage = dmg + 10
                                )
                            )
                        }
                    }
                    4 -> { // Starlight Scepter Homing Constellations
                        e.attackTimer = 1.58f * cdScale * rageCd
                        for (k in 0 until 7 + p) {
                            val a = angleToPlayer + k * (PI.toFloat() * 2f / (7 + p))
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 250f * spdScale, 8.2f, dmg + 3, 0xFFBAE6FD.toInt(), bv,
                                motionKind = ProjectileMotionKind.STUTTER_HOMING, stutterDelay = 0.46f, burstSpeed = 515f * spdScale
                            )
                        }
                    }
                    else -> { // Chronos Wall-Bouncing Astral Echo Orbs
                        e.attackTimer = 1.60f * cdScale * rageCd
                        val ring = 6 + p
                        for (k in 0 until ring) {
                            val a = k * (PI.toFloat() * 2f / ring)
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 320f * spdScale, 9.5f, dmg + 3, 0xFFFFD166.toInt(), BulletVisualKind.BOSS_VOID_STAR,
                                motionKind = ProjectileMotionKind.WALL_BOUNCE, bouncesRemaining = 2, life = 3.9f
                            )
                        }
                    }
                }
            }
            // ==================== v1.4 New Mobs, Elite Bosses & Overlord ====================
            EnemyKind.TENTACLE_HORROR -> {
                e.attackTimer = 2.60f * cdScale
                for (i in -1..1) {
                    spawnTrickyEnemyBullet(
                        e.x, e.y, angleToPlayer + i * 0.30f, 270f * spdScale, 7.6f, dmg, 0xFF9333EA.toInt(), bv,
                        motionKind = ProjectileMotionKind.SINE_WAVE, wavePhase = i * 1.1f, waveAmplitude = 205f, life = 3.1f
                    )
                }
            }
            EnemyKind.CRYSTAL_MIMIC -> {
                e.attackTimer = 2.45f * cdScale
                for (i in -1..1) {
                    spawnTrickyEnemyBullet(
                        e.x, e.y, angleToPlayer + i * 0.36f, 330f * spdScale, 8.2f, dmg + 2, 0xFFFFD166.toInt(), bv,
                        motionKind = ProjectileMotionKind.WALL_BOUNCE, bouncesRemaining = 1, life = 3.0f
                    )
                }
            }
            EnemyKind.PLASMA_JELLYFISH -> {
                e.attackTimer = 2.85f * cdScale
                for (k in 0 until 4) {
                    val a = angleToPlayer + k * (PI.toFloat() * 0.5f)
                    spawnTrickyEnemyBullet(
                        e.x, e.y, a, 240f * spdScale, 8.5f, dmg, 0xFF67E8F9.toInt(), bv,
                        motionKind = ProjectileMotionKind.SPIRAL_CURVE, curveRate = if (k % 2 == 0) 0.90f else -0.90f
                    )
                }
            }
            EnemyKind.CLOCKWORK_SCARAB -> {
                e.attackTimer = 2.95f * cdScale
                spawnTrickyEnemyBullet(
                    e.x, e.y, angleToPlayer, 215f * spdScale, 13.5f, dmg + 3, 0xFFFFB830.toInt(), BulletVisualKind.ENEMY_FIRE_BOMB,
                    motionKind = ProjectileMotionKind.SPLIT_BURST, splitAtAge = 0.62f, splitCount = 4, life = 2.7f
                )
            }
            EnemyKind.PHANTOM_LANTERN -> {
                e.attackTimer = 2.55f * cdScale
                for (side in floatArrayOf(-0.65f, 0.65f)) {
                    spawnTrickyEnemyBullet(
                        e.x, e.y, angleToPlayer + side, 255f * spdScale, 7.6f, dmg + 1, 0xFFE879F9.toInt(), bv,
                        motionKind = ProjectileMotionKind.STUTTER_HOMING, stutterDelay = 0.44f, burstSpeed = 490f * spdScale
                    )
                }
            }
            EnemyKind.ELITE_CRYSTAL_DUCHESS -> {
                val p = e.bossPhase
                e.patternPhase++
                when (e.patternPhase % 4) {
                    0 -> {
                        e.attackTimer = 1.62f * cdScale
                        val shards = 5 + p
                        for (k in 0 until shards) {
                            val a = angleToPlayer + (k - (shards - 1) * 0.5f) * 0.28f
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 330f * spdScale, 8.8f, dmg + 2, 0xFF67E8F9.toInt(), bv,
                                motionKind = ProjectileMotionKind.WALL_BOUNCE, bouncesRemaining = 2, life = 3.7f
                            )
                        }
                    }
                    1 -> {
                        e.attackTimer = 1.78f * cdScale
                        val rays = 3 + p
                        for (k in 0 until rays) {
                            val a = angleToPlayer + k * (PI.toFloat() * 2f / rays)
                            bossTelegraphs.add(
                                BossTelegraph(
                                    nextEntityId++, BossTelegraphKind.LASER_BEAM,
                                    e.x, e.y, e.x + cos(a) * 1020f, e.y + sin(a) * 1020f,
                                    16f, 0xFFBAE6FD.toInt(), 0.84f, 0.84f, dmg + 10, e.id
                                )
                            )
                        }
                    }
                    2 -> {
                        e.attackTimer = 1.80f * cdScale
                        bossTelegraphs.add(
                            BossTelegraph(
                                id = nextEntityId++, kind = BossTelegraphKind.RING_SHOCKWAVE,
                                x = playerX, y = playerY, radius = 215f, innerRadius = 92f,
                                colorHex = 0xFFC084FC.toInt(), timer = 0.92f, maxTimer = 0.92f, damage = dmg + 10
                            )
                        )
                    }
                    else -> {
                        e.attackTimer = 1.68f * cdScale
                        val ring = 6 + p
                        for (k in 0 until ring) {
                            val a = e.patternPhase * 0.30f + k * (PI.toFloat() * 2f / ring)
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 240f * spdScale, 9.2f, dmg + 2, 0xFF38BDF8.toInt(), bv,
                                motionKind = ProjectileMotionKind.SPIRAL_CURVE, curveRate = if (k % 2 == 0) 0.92f else -0.92f
                            )
                        }
                    }
                }
            }
            EnemyKind.ELITE_BLOOD_ALCHEMIST -> {
                val p = e.bossPhase
                e.patternPhase++
                when (e.patternPhase % 4) {
                    0 -> {
                        e.attackTimer = 1.72f * cdScale
                        repeat(3 + (p - 1)) { idx ->
                            val ox = (idx - 1) * 108f
                            val oy = (rng.nextFloat() - 0.5f) * 120f
                            bossTelegraphs.add(
                                BossTelegraph(
                                    id = nextEntityId++, kind = BossTelegraphKind.DELAYED_MINE,
                                    x = (playerX + ox).coerceIn(wallThickness + 55f, worldWidth - wallThickness - 55f),
                                    y = (playerY + oy).coerceIn(wallThickness + 55f, worldHeight - wallThickness - 55f),
                                    radius = 68f, colorHex = 0xFFFF2E63.toInt(), timer = 1.15f, maxTimer = 1.15f,
                                    damage = dmg + 10, spawnHazardOnDetonate = HazardTileKind.LAVA
                                )
                            )
                        }
                    }
                    1 -> {
                        e.attackTimer = 1.65f * cdScale
                        for (k in 0 until 4 + (p - 1)) {
                            val a = angleToPlayer + (k - 1.5f) * 0.40f
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 215f * spdScale, 14f, dmg + 3, 0xFFFF4D6D.toInt(), bv,
                                motionKind = ProjectileMotionKind.SPLIT_BURST, splitAtAge = 0.60f, splitCount = 4, life = 2.8f
                            )
                        }
                    }
                    2 -> {
                        e.attackTimer = 1.75f * cdScale
                        repeat(2 + p) { idx ->
                            val tx = (playerX + (idx - 1) * 90f).coerceIn(wallThickness + 40f, worldWidth - wallThickness - 40f)
                            val ty = (playerY + (rng.nextFloat() - 0.5f) * 90f).coerceIn(wallThickness + 40f, worldHeight - wallThickness - 40f)
                            projectiles.add(
                                Projectile(
                                    x = e.x, y = e.y, vx = 0f, vy = 0f,
                                    radius = 12f, damage = dmg + 5, fromPlayer = false,
                                    colorHex = 0xFFFF2E63.toInt(), life = 0.90f, maxLife = 0.90f,
                                    motionKind = ProjectileMotionKind.LOB_ARC,
                                    startX = e.x, startY = e.y, targetX = tx, targetY = ty,
                                    explosionRadius = 84f, visualKind = BulletVisualKind.ENEMY_FIRE_BOMB
                                )
                            )
                        }
                    }
                    else -> {
                        e.attackTimer = 1.66f * cdScale
                        val orbs = 5 + p
                        for (k in 0 until orbs) {
                            val a = angleToPlayer + k * (PI.toFloat() * 2f / orbs)
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 250f * spdScale, 8.2f, dmg + 2, 0xFFFB7185.toInt(), bv,
                                motionKind = ProjectileMotionKind.STUTTER_HOMING, stutterDelay = 0.44f, burstSpeed = 495f * spdScale
                            )
                        }
                    }
                }
            }
            EnemyKind.OVERLORD_PHANTOM_NYX -> {
                val p = e.bossPhase
                val rageCd = when (p) { 3 -> 0.72f; 2 -> 0.84f; else -> 0.96f }
                e.patternPhase++
                when (e.patternPhase % 6) {
                    0 -> { // Violet-Crimson Double Spiral Danmaku
                        e.attackTimer = 1.54f * cdScale * rageCd
                        val ring = 10 + p * 2
                        for (k in 0 until ring) {
                            val a = e.patternPhase * 0.24f + k * (PI.toFloat() * 2f / ring)
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 250f * spdScale, 9.2f, dmg + 2, if (k % 2 == 0) 0xFFC084FC.toInt() else 0xFFFF2E63.toInt(), bv,
                                motionKind = ProjectileMotionKind.SPIRAL_CURVE, curveRate = if (k % 2 == 0) 0.98f else -0.98f
                            )
                        }
                    }
                    1 -> { // Abyssal Cross Lasers
                        e.attackTimer = 1.78f * cdScale * rageCd
                        val rays = 4 + (p - 1) * 2
                        val rot = angleToPlayer + e.patternPhase * 0.32f
                        for (k in 0 until rays) {
                            val a = rot + k * (PI.toFloat() * 2f / rays)
                            bossTelegraphs.add(
                                BossTelegraph(
                                    nextEntityId++, BossTelegraphKind.LASER_BEAM,
                                    e.x, e.y, e.x + cos(a) * 1160f, e.y + sin(a) * 1160f,
                                    19f, 0xFFC084FC.toInt(), 0.84f, 0.84f, dmg + 12, e.id
                                )
                            )
                        }
                    }
                    2 -> { // Phantom Lantern Delayed Mines + Frost/Lava Hazard
                        e.attackTimer = 1.72f * cdScale * rageCd
                        repeat(3 + (p - 1)) { idx ->
                            val a = idx * (PI.toFloat() * 2f / (3 + (p - 1))) + e.patternPhase * 0.4f
                            bossTelegraphs.add(
                                BossTelegraph(
                                    id = nextEntityId++, kind = BossTelegraphKind.DELAYED_MINE,
                                    x = (playerX + cos(a) * 125f).coerceIn(wallThickness + 55f, worldWidth - wallThickness - 55f),
                                    y = (playerY + sin(a) * 125f).coerceIn(wallThickness + 55f, worldHeight - wallThickness - 55f),
                                    radius = 74f, colorHex = 0xFFFF2E63.toInt(), timer = 1.12f, maxTimer = 1.12f,
                                    damage = dmg + 11, spawnHazardOnDetonate = if (p >= 2) HazardTileKind.LAVA else HazardTileKind.FROST
                                )
                            )
                        }
                    }
                    3 -> { // Nyx Mirror Bouncing Orbs
                        e.attackTimer = 1.58f * cdScale * rageCd
                        val orbs = 6 + p
                        for (k in 0 until orbs) {
                            val a = k * (PI.toFloat() * 2f / orbs)
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 325f * spdScale, 9.5f, dmg + 3, 0xFFE879F9.toInt(), bv,
                                motionKind = ProjectileMotionKind.WALL_BOUNCE, bouncesRemaining = 2, life = 3.8f
                            )
                        }
                    }
                    4 -> { // Ember Boomerang Crescents + Stutter-Homing Volley
                        e.attackTimer = 1.56f * cdScale * rageCd
                        val blades = 4 + p * 2
                        for (k in 0 until blades) {
                            val a = angleToPlayer + (k - blades / 2) * 0.25f
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 295f * spdScale, 10f, dmg + 3, 0xFFFF2E63.toInt(), BulletVisualKind.BOSS_CRIMSON_BLADE,
                                motionKind = ProjectileMotionKind.ENEMY_BOOMERANG, curveRate = if (k % 2 == 0) 0.94f else -0.94f, life = 2.7f
                            )
                        }
                    }
                    else -> { // Void Eclipse Split-Burst Stars
                        e.attackTimer = 1.62f * cdScale * rageCd
                        for (k in 0 until 4 + p) {
                            val a = angleToPlayer + k * (PI.toFloat() * 2f / (4 + p))
                            spawnTrickyEnemyBullet(
                                e.x, e.y, a, 215f * spdScale, 15.5f, dmg + 4, 0xFFC084FC.toInt(), bv,
                                motionKind = ProjectileMotionKind.SPLIT_BURST, splitAtAge = 0.60f, splitCount = 4, life = 3.0f
                            )
                        }
                    }
                }
            }
        }
    }

    private fun spawnEnemyBullet(
        x: Float,
        y: Float,
        angle: Float,
        speed: Float,
        radius: Float,
        dmg: Int,
        colorHex: Int,
        visualKind: BulletVisualKind = BulletVisualKind.ENEMY_HEX_SKULL
    ) {
        projectiles.add(
            Projectile(
                x = x, y = y,
                vx = cos(angle) * speed, vy = sin(angle) * speed,
                radius = radius, damage = dmg, fromPlayer = false,
                colorHex = colorHex, life = 3.6f, maxLife = 3.6f,
                visualKind = visualKind
            )
        )
    }

    private fun spawnTrickyEnemyBullet(
        x: Float,
        y: Float,
        angle: Float,
        speed: Float,
        radius: Float,
        dmg: Int,
        colorHex: Int,
        visualKind: BulletVisualKind,
        motionKind: ProjectileMotionKind,
        curveRate: Float = 0f,
        stutterDelay: Float = 0f,
        splitAtAge: Float = 0f,
        splitCount: Int = 0,
        burstSpeed: Float = 0f,
        wavePhase: Float = 0f,
        waveAmplitude: Float = 0f,
        life: Float = 3.2f,
        bouncesRemaining: Int = 0
    ) {
        projectiles.add(
            Projectile(
                x = x, y = y,
                vx = cos(angle) * speed, vy = sin(angle) * speed,
                radius = radius, damage = dmg, fromPlayer = false,
                colorHex = colorHex, life = life, maxLife = life,
                motionKind = motionKind,
                startX = x, startY = y,
                wavePhase = wavePhase,
                waveAmplitude = waveAmplitude,
                visualKind = visualKind,
                curveRate = curveRate,
                stutterDelay = stutterDelay,
                splitAtAge = splitAtAge,
                splitCount = splitCount,
                burstSpeed = burstSpeed,
                bouncesRemaining = bouncesRemaining
            )
        )
    }

    private fun updateProjectiles(dt: Float) {
        val pendingChildProjectiles = mutableListOf<Projectile>()
        isIteratingProjectiles = true
        try {
            val iter = projectiles.iterator()
            while (iter.hasNext()) {
            val p = iter.next()
            p.life -= dt

            // Parabolic wall-crossing Lobber (LOB_ARC) and Terrain Shaper (TERRAIN_CRYSTAL)
            if (p.motionKind == ProjectileMotionKind.LOB_ARC || p.motionKind == ProjectileMotionKind.TERRAIN_CRYSTAL) {
                val progress = (1f - (p.life / p.maxLife.coerceAtLeast(0.05f))).coerceIn(0f, 1f)
                p.x = p.startX + (p.targetX - p.startX) * progress
                p.y = p.startY + (p.targetY - p.startY) * progress
                if (p.life <= 0f) {
                    val blastR = if (p.explosionRadius > 10f) p.explosionRadius else 95f
                    if (p.fromPlayer) {
                        hitImpacts.add(HitImpactFx(p.targetX, p.targetY, 0f, blastR, p.colorHex, p.crit, 0.28f, 0.28f))
                        spawnBurst(p.targetX, p.targetY, p.colorHex, 24)
                        addImpactShake(7.5f)
                        damageEnemiesInRadius(
                            cx = p.targetX,
                            cy = p.targetY,
                            radius = blastR,
                            dmg = p.damage,
                            colorHex = p.colorHex,
                            crit = p.crit,
                            frost = p.frost,
                            ignite = p.ignite,
                            vampiric = p.vampiric,
                            executioner = p.executioner,
                            chainLightning = p.chainLightning
                        )
                        if (p.motionKind == ProjectileMotionKind.TERRAIN_CRYSTAL) {
                            handleTerrainCrystalImpact(p.targetX, p.targetY, blastR)
                        }
                    } else {
                        hitImpacts.add(HitImpactFx(p.targetX, p.targetY, 0f, blastR, p.colorHex, true, 0.25f, 0.25f))
                        spawnBurst(p.targetX, p.targetY, p.colorHex, 18)
                        addImpactShake(5.5f)
                        if (hypot(playerX - p.targetX, playerY - p.targetY) <= blastR + 12f) {
                            damagePlayer(p.damage, atan2(playerY - p.targetY, playerX - p.targetX))
                        }
                    }
                    iter.remove()
                }
                continue
            }

            if (p.life <= 0f) {
                iter.remove()
                continue
            }

            when (p.motionKind) {
                ProjectileMotionKind.HOMING -> {
                    if (p.fromPlayer) {
                        steerProjectileHoming(p, dt, range = 480f, turnRate = 8.5f)
                    }
                }
                ProjectileMotionKind.SINE_WAVE -> {
                    if (p.fromPlayer && p.homing) {
                        steerProjectileHoming(p, dt, range = 440f, turnRate = 6.2f)
                    }
                    val age = (p.maxLife - p.life).coerceAtLeast(0f)
                    val baseAngle = atan2(p.vy, p.vx)
                    val perpX = -sin(baseAngle)
                    val perpY = cos(baseAngle)
                    val waveVel = cos(age * 11f + p.wavePhase) * p.waveAmplitude
                    p.x += perpX * waveVel * dt
                    p.y += perpY * waveVel * dt
                }
                ProjectileMotionKind.BOOMERANG -> {
                    val age = (p.maxLife - p.life).coerceAtLeast(0f)
                    val half = p.maxLife * 0.48f
                    if (age > half) {
                        // Return toward player and reset hit list once at apex so boomerang hits both ways!
                        if (p.hitIds.isNotEmpty() && age - dt <= half) {
                            p.hitIds.clear()
                        }
                        val rx = playerX - p.x
                        val ry = playerY - p.y
                        val rDist = hypot(rx, ry).coerceAtLeast(1f)
                        val returnSpd = 760f
                        p.vx += ((rx / rDist) * returnSpd - p.vx) * (dt * 7f).coerceAtMost(1f)
                        p.vy += ((ry / rDist) * returnSpd - p.vy) * (dt * 7f).coerceAtMost(1f)
                        if (rDist < 28f && age > half + 0.12f) {
                            iter.remove()
                            continue
                        }
                    } else {
                        // Curved arc outward
                        val perpX = -p.vy * 0.0022f
                        val perpY = p.vx * 0.0022f
                        p.vx += perpX * p.waveAmplitude * dt
                        p.vy += perpY * p.waveAmplitude * dt
                    }
                }
                ProjectileMotionKind.SPIRAL_CURVE -> {
                    val dAng = p.curveRate * dt
                    val cs = cos(dAng)
                    val sn = sin(dAng)
                    val nvx = p.vx * cs - p.vy * sn
                    val nvy = p.vx * sn + p.vy * cs
                    p.vx = nvx
                    p.vy = nvy
                }
                ProjectileMotionKind.STUTTER_HOMING -> {
                    val age = (p.maxLife - p.life).coerceAtLeast(0f)
                    if (age >= 0.28f && !p.stutterTriggered) {
                        if (age < 0.28f + p.stutterDelay) {
                            val brake = exp(-10.0 * dt).toFloat()
                            p.vx *= brake
                            p.vy *= brake
                        } else {
                            p.stutterTriggered = true
                            val dx = playerX - p.x
                            val dy = playerY - p.y
                            val d = hypot(dx, dy).coerceAtLeast(1f)
                            val spd = if (p.burstSpeed > 0f) p.burstSpeed else 480f
                            p.vx = (dx / d) * spd
                            p.vy = (dy / d) * spd
                            spawnBurst(p.x, p.y, p.colorHex, 5)
                        }
                    }
                }
                ProjectileMotionKind.ENEMY_BOOMERANG -> {
                    val age = (p.maxLife - p.life).coerceAtLeast(0f)
                    val half = p.maxLife * 0.45f
                    if (age < half) {
                        val dAng = p.curveRate * dt
                        val cs = cos(dAng)
                        val sn = sin(dAng)
                        val brake = (1f - 0.55f * dt).coerceAtLeast(0.5f)
                        val nvx = (p.vx * cs - p.vy * sn) * brake
                        val nvy = (p.vx * sn + p.vy * cs) * brake
                        p.vx = nvx
                        p.vy = nvy
                    } else {
                        val rx = p.startX - p.x
                        val ry = p.startY - p.y
                        val rDist = hypot(rx, ry).coerceAtLeast(1f)
                        val ux = rx / rDist
                        val uy = ry / rDist
                        val perpSign = if (p.curveRate >= 0f) 1f else -1f
                        val returnSpd = 360f
                        val targetVx = (ux - uy * 0.22f * perpSign) * returnSpd
                        val targetVy = (uy + ux * 0.22f * perpSign) * returnSpd
                        val blend = (dt * 6.5f).coerceAtMost(1f)
                        p.vx += (targetVx - p.vx) * blend
                        p.vy += (targetVy - p.vy) * blend
                        if (rDist < 26f && age > half + 0.18f) {
                            iter.remove()
                            continue
                        }
                    }
                }
                ProjectileMotionKind.SPLIT_BURST -> {
                    val age = (p.maxLife - p.life).coerceAtLeast(0f)
                    if (!p.splitTriggered && p.splitAtAge > 0f && age >= p.splitAtAge) {
                        p.splitTriggered = true
                        val cnt = p.splitCount.coerceIn(3, 6)
                        val baseAng = atan2(playerY - p.y, playerX - p.x)
                        val childR = (p.radius * 0.62f).coerceAtLeast(5.5f)
                        val childDmg = (p.damage * 0.85f).toInt().coerceAtLeast(6)
                        val angles = if (cnt == 4) {
                            floatArrayOf(baseAng - 1.05f, baseAng - 0.35f, baseAng + 0.35f, baseAng + 1.05f)
                        } else {
                            FloatArray(cnt) { idx ->
                                val f = if (cnt <= 1) 0f else idx.toFloat() / (cnt - 1).toFloat() - 0.5f
                                baseAng + f * 1.90f
                            }
                        }
                        for (ca in angles) {
                            pendingChildProjectiles.add(
                                Projectile(
                                    x = p.x, y = p.y,
                                    vx = cos(ca) * 310f, vy = sin(ca) * 310f,
                                    radius = childR, damage = childDmg, fromPlayer = false,
                                    colorHex = p.colorHex, life = 2.4f, maxLife = 2.4f,
                                    visualKind = p.visualKind
                                )
                            )
                        }
                        spawnBurst(p.x, p.y, p.colorHex, 10)
                        iter.remove()
                        continue
                    }
                }
                else -> {
                    if (p.fromPlayer && p.homing) {
                        steerProjectileHoming(p, dt, range = 440f, turnRate = 7.5f)
                    }
                }
            }

            p.x += p.vx * dt
            p.y += p.vy * dt

            // Wall-bouncing ricochet projectiles reflect cleanly off arena walls & obstacles
            val hitLeft = p.x < wallThickness
            val hitRight = p.x > worldWidth - wallThickness
            val hitTop = p.y < wallThickness
            val hitBottom = p.y > worldHeight - wallThickness
            val hitObs = !p.isLaser && p.motionKind != ProjectileMotionKind.BOOMERANG && collidesObstacle(p.x, p.y, p.radius * 0.6f)
            if (p.motionKind == ProjectileMotionKind.WALL_BOUNCE && p.bouncesRemaining > 0 && (hitLeft || hitRight || hitTop || hitBottom || hitObs)) {
                if (hitLeft || hitRight) {
                    p.vx = -p.vx
                    p.x = p.x.coerceIn(wallThickness + 2f, worldWidth - wallThickness - 2f)
                }
                if (hitTop || hitBottom) {
                    p.vy = -p.vy
                    p.y = p.y.coerceIn(wallThickness + 2f, worldHeight - wallThickness - 2f)
                }
                if (hitObs && !hitLeft && !hitRight && !hitTop && !hitBottom) {
                    p.vx = -p.vx
                    p.vy = -p.vy
                    p.x += p.vx * dt * 1.4f
                    p.y += p.vy * dt * 1.4f
                }
                p.bouncesRemaining--
                spawnDirectionalSparks(p.x, p.y, atan2(p.vy, p.vx), p.colorHex, 6, 200f)
            } else {
                val allowWallGrace = p.motionKind == ProjectileMotionKind.ENEMY_BOOMERANG &&
                    (p.maxLife - p.life) <= p.maxLife * 0.45f + 0.15f
                if (!allowWallGrace && (hitLeft || hitRight || hitTop || hitBottom || hitObs)) {
                    spawnDirectionalSparks(p.x, p.y, atan2(-p.vy, -p.vx), p.colorHex, 5, 190f)
                    iter.remove()
                    continue
                }
            }

            if (p.fromPlayer) {
                var removed = false
                val hitAngle = atan2(p.vy, p.vx)
                for (enemy in enemies.toList()) {
                    if (enemy.hp <= 0 || enemy.id in p.hitIds) continue
                    if (hypot(enemy.x - p.x, enemy.y - p.y) <= enemy.radius + p.radius) {
                        p.hitIds.add(enemy.id)
                        var dmg = p.damage
                        if (p.executioner && enemy.hp < enemy.maxHp * 0.40f) {
                            dmg = (dmg * 1.30f).toInt()
                        }
                        applyDamageToEnemy(
                            enemy = enemy,
                            dmg = dmg,
                            isCrit = p.crit,
                            frost = p.frost,
                            ignite = p.ignite,
                            vampiric = p.vampiric,
                            hitAngle = hitAngle,
                            knockForce = if (p.isLaser) 230f else if (p.crit) 210f else 135f,
                            accentColorHex = p.colorHex,
                            isPiercingArmor = p.isLaser || p.piercing,
                            overcritTier = p.overcritTier
                        )
                        if (p.chainLightning) {
                            triggerChainLightning(enemy, (dmg * 0.55f).toInt())
                        }
                        when (p.signatureTag) {
                            SignatureSpecialTag.LUMINA_OVERHEAT_FINISHER -> {
                                val blastR = if (p.explosionRadius > 10f) p.explosionRadius else 92f
                                hitImpacts.add(HitImpactFx(p.x, p.y, 0f, blastR, 0xFFFF6B35.toInt(), p.crit, 0.24f, 0.24f))
                                spawnBurst(p.x, p.y, 0xFFFF6B35.toInt(), 16)
                                damageEnemiesInRadius(p.x, p.y, blastR, (dmg * 0.65f).toInt().coerceAtLeast(10), 0xFFFF6B35.toInt(), p.crit, ignite = true)
                            }
                            SignatureSpecialTag.NOVA_STAR_MARK -> {
                                enemy.starMarks++
                                val threshold = if (activeWeapon.isSignature && activeWeapon.template.signatureHeroId == "nova" && activeWeapon.awakeningBranch == 2) 2 else 3
                                if (enemy.starMarks >= threshold) {
                                    enemy.starMarks = 0
                                    val meteorDmg = (dmg * 1.35f).toInt().coerceAtLeast(18)
                                    lightningBolts.add(LightningBoltFx(enemy.x, enemy.y - 240f, enemy.x, enemy.y, 0xFFE879F9.toInt(), 0.36f))
                                    hitImpacts.add(HitImpactFx(enemy.x, enemy.y, 0f, 118f, 0xFFC084FC.toInt(), true, 0.28f, 0.28f))
                                    damageEnemiesInRadius(enemy.x, enemy.y, 118f, meteorDmg, 0xFFC084FC.toInt(), true, chainLightning = true)
                                    floatingTexts.add(FloatingText(enemy.x, enemy.y - enemy.radius - 30f, text = "✦ 天坠星陨!", colorHex = 0xFFE879F9.toInt(), isCrit = true, life = 0.78f))
                                }
                            }
                            SignatureSpecialTag.LILITH_BOOMERANG_SCYTHE -> {
                                if (!enemy.isBoss) {
                                    val pdx = playerX - enemy.x
                                    val pdy = playerY - enemy.y
                                    val pd = hypot(pdx, pdy).coerceAtLeast(1f)
                                    val nx = (enemy.x + (pdx / pd) * 18f).coerceIn(wallThickness + 20f, worldWidth - wallThickness - 20f)
                                    val ny = (enemy.y + (pdy / pd) * 18f).coerceIn(wallThickness + 20f, worldHeight - wallThickness - 20f)
                                    if (!collidesObstacle(nx, ny, enemy.radius)) {
                                        enemy.x = nx
                                        enemy.y = ny
                                    }
                                }
                            }
                            SignatureSpecialTag.KUROHA_THUNDER_KUNAI -> {
                                enemy.thunderMarks++
                                val kurohaBranch2 = activeWeapon.isSignature && activeWeapon.template.signatureHeroId == "kuroha" && activeWeapon.awakeningBranch == 2
                                val threshold = if (kurohaBranch2) 3 else 4
                                if (enemy.thunderMarks >= threshold) {
                                    enemy.thunderMarks = 0
                                    val lotusDmg = (dmg * 1.80f).toInt().coerceAtLeast(22)
                                    hitImpacts.add(HitImpactFx(enemy.x, enemy.y, 0f, 128f, 0xFFC084FC.toInt(), true, 0.28f, 0.28f))
                                    spawnBurst(enemy.x, enemy.y, 0xFFC084FC.toInt(), 18)
                                    damageEnemiesInRadius(enemy.x, enemy.y, 128f, lotusDmg, 0xFFC084FC.toInt(), true, frost = kurohaBranch2, chainLightning = true)
                                    energy = min(maxEnergy, energy + 6)
                                    floatingTexts.add(FloatingText(enemy.x, enemy.y - enemy.radius - 30f, text = "⚡ 千鸟雷莲! +6蓝", colorHex = 0xFFC084FC.toInt(), isCrit = true, life = 0.80f))
                                }
                            }
                            SignatureSpecialTag.SERAPHINA_HOLY_LIGHT -> {
                                shield = min(maxShield, shield + 2)
                            }
                            SignatureSpecialTag.SERAPHINA_HOLY_CHARGED -> {
                                if (p.hitIds.size == 1) {
                                    shield = min(maxShield, shield + 6)
                                    hitImpacts.add(HitImpactFx(enemy.x, enemy.y, 0f, 96f, 0xFFFFD166.toInt(), true, 0.26f, 0.26f))
                                    damageEnemiesInRadius(enemy.x, enemy.y, 96f, (dmg * 0.45f).toInt().coerceAtLeast(12), 0xFFFFD166.toInt(), false)
                                }
                                if (activeWeapon.isSignature && activeWeapon.template.signatureHeroId == "seraphina" && activeWeapon.awakeningBranch == 2) {
                                    enemy.vulnerableTimer = max(enemy.vulnerableTimer, 4.0f)
                                    enemy.vulnerablePct = max(enemy.vulnerablePct, 0.25f)
                                }
                            }
                            SignatureSpecialTag.NONE -> Unit
                        }
                        if (WeaponAffix.EXPLOSIVE in activeWeapon.affixes && p.explosionRadius <= 72f && p.motionKind != ProjectileMotionKind.LOB_ARC) {
                            damageEnemiesInRadius(p.x, p.y, 68f, (dmg * 0.35f).toInt().coerceAtLeast(6), 0xFFF97316.toInt(), false)
                            hitImpacts.add(HitImpactFx(p.x, p.y, 0f, 68f, 0xFFF97316.toInt(), false, 0.16f, 0.16f))
                        }
                        if (!p.splitTriggered && (WeaponAffix.SPLIT_BURST in activeWeapon.affixes || activeWeapon.template.supremePassive == SupremeWeaponPassive.DAWN_NOVA_BARRAGE)) {
                            p.splitTriggered = true
                            val shardCount = if (activeWeapon.template.supremePassive == SupremeWeaponPassive.DAWN_NOVA_BARRAGE) 2 else 1
                            repeat(shardCount) { idx ->
                                val sa = hitAngle + if (idx == 0) 0.55f else -0.55f
                                pendingChildProjectiles.add(
                                    Projectile(
                                        x = p.x, y = p.y,
                                        vx = cos(sa) * 580f, vy = sin(sa) * 580f,
                                        radius = 6.5f, damage = (dmg * 0.38f).toInt().coerceAtLeast(6),
                                        fromPlayer = true, colorHex = 0xFFA78BFA.toInt(),
                                        life = 0.72f, homing = true, hitIds = mutableSetOf(enemy.id),
                                        motionKind = ProjectileMotionKind.HOMING,
                                        visualKind = BulletVisualKind.ARCANE_STAR
                                    )
                                )
                            }
                        }
                        if (WeaponAffix.GRAVITY_PULL in activeWeapon.affixes || activeWeapon.template.supremePassive == SupremeWeaponPassive.CELESTIAL_COMET_FALL || activeWeapon.template.supremePassive == SupremeWeaponPassive.VOID_SINGULARITY_ORB) {
                            val pullR = if (activeWeapon.template.supremePassive != null) 120f else 85f
                            for (other in enemies) {
                                if (other.hp <= 0 || other.isBoss || other.id == enemy.id) continue
                                val od = hypot(other.x - p.x, other.y - p.y)
                                if (od in 18f..pullR) {
                                    val px = (p.x - other.x) / od * 16f
                                    val py = (p.y - other.y) / od * 16f
                                    if (!collidesObstacle(other.x + px, other.y + py, other.radius * 0.8f)) {
                                        other.x += px
                                        other.y += py
                                    }
                                }
                            }
                            if (activeWeapon.template.supremePassive == SupremeWeaponPassive.VOID_SINGULARITY_ORB) {
                                triggerChainLightning(enemy, (dmg * 0.40f).toInt().coerceAtLeast(10))
                            }
                            if (activeWeapon.template.supremePassive == SupremeWeaponPassive.CELESTIAL_COMET_FALL) {
                                enemy.burnTimer = max(enemy.burnTimer, 3.0f)
                                if (enemy.burnTickTimer <= 0f) enemy.burnTickTimer = 0.35f
                            }
                        }
                        if (activeWeapon.template.supremePassive == SupremeWeaponPassive.AKASHIC_PRISM_NOVA) {
                            enemy.starMarks++
                            if (enemy.starMarks >= 3) {
                                enemy.starMarks = 0
                                damageEnemiesInRadius(enemy.x, enemy.y, 120f, (dmg * 1.1f).toInt().coerceAtLeast(18), 0xFFFFE066.toInt(), true, chainLightning = true)
                                hitImpacts.add(HitImpactFx(enemy.x, enemy.y, 0f, 120f, 0xFFFFE066.toInt(), true, 0.28f, 0.28f))
                            }
                        }
                        if (activeWeapon.template.supremePassive == SupremeWeaponPassive.HEAVENLY_JUDGMENT_RAY) {
                            enemy.vulnerableTimer = max(enemy.vulnerableTimer, 4.0f)
                            enemy.vulnerablePct = max(enemy.vulnerablePct, 0.25f)
                        }
                        if (!p.piercing) {
                            iter.remove()
                            removed = true
                            break
                        }
                    }
                }
                if (removed) continue
            } else {
                if (hypot(playerX - p.x, playerY - p.y) <= 15f + p.radius) {
                    damagePlayer(p.damage, atan2(p.vy, p.vx))
                    spawnBurst(p.x, p.y, p.colorHex, 8)
                    iter.remove()
                }
            }
        }
        } finally {
            isIteratingProjectiles = false
        }
        if (pendingClearBulletsRadius > 0f) {
            val r = pendingClearBulletsRadius
            pendingClearBulletsRadius = 0f
            if (r >= 99999f) {
                projectiles.removeAll { !it.fromPlayer }
            } else {
                projectiles.removeAll { !it.fromPlayer && hypot(it.x - playerX, it.y - playerY) <= r }
            }
        }
        if (pendingChildProjectiles.isNotEmpty()) {
            projectiles.addAll(pendingChildProjectiles)
        }
        cleanupDeadEnemies()
    }

    private fun steerProjectileHoming(p: Projectile, dt: Float, range: Float, turnRate: Float) {
        val target = findNearestEnemy(p.x, p.y, range) ?: return
        val spd = hypot(p.vx, p.vy).coerceAtLeast(200f)
        val desiredAngle = atan2(target.y - p.y, target.x - p.x)
        val curAngle = atan2(p.vy, p.vx)
        var diff = desiredAngle - curAngle
        while (diff > PI) diff -= (2 * PI).toFloat()
        while (diff < -PI) diff += (2 * PI).toFloat()
        val nextAngle = curAngle + diff * (dt * turnRate).coerceAtMost(1f)
        p.vx = cos(nextAngle) * spd
        p.vy = sin(nextAngle) * spd
    }

    private fun cleanupDeadEnemies() {
        val iter = enemies.iterator()
        while (iter.hasNext()) {
            val e = iter.next()
            if (e.hp <= 0) {
                onEnemyKilled(e)
                iter.remove()
            }
        }
    }

    /**
     * Terrain Shaper impact:
     * - If impacting near destructible obstacles, SHATTERS them to open firing lanes!
     * - Otherwise deploys a glowing temporary Energy Crystal Wall (blocks enemy shots for 9s)
     *   and leaves a BOOST acceleration field for the player!
     */
    private fun handleTerrainCrystalImpact(tx: Float, ty: Float, blastR: Float) {
        var shatteredAny = false
        val obsIter = obstacles.iterator()
        while (obsIter.hasNext()) {
            val o = obsIter.next()
            val ocx = o.x + o.w * 0.5f
            val ocy = o.y + o.h * 0.5f
            if (o.destructible && hypot(ocx - tx, ocy - ty) <= blastR + max(o.w, o.h) * 0.5f) {
                spawnBurst(ocx, ocy, 0xFFFFB830.toInt(), 22)
                floatingTexts.add(FloatingText(ocx, ocy - 18f, text = "地形粉碎!", colorHex = 0xFF38BDF8.toInt(), isCrit = true, life = 0.85f))
                obsIter.remove()
                shatteredAny = true
            }
        }
        if (!shatteredAny) {
            val wallW = 76f
            val wallH = 40f
            fun canPlaceWallAt(cx: Float, cy: Float): Boolean {
                val wx = cx - wallW * 0.5f
                val wy = cy - wallH * 0.5f
                if (wx < wallThickness + 8f || wx + wallW > worldWidth - wallThickness - 8f ||
                    wy < wallThickness + 8f || wy + wallH > worldHeight - wallThickness - 8f
                ) return false
                if (hypot(playerX - cx, playerY - cy) <= 62f) return false
                val overlapsEnemy = enemies.any { e ->
                    e.hp > 0 &&
                        e.x >= wx - e.radius - 4f && e.x <= wx + wallW + e.radius + 4f &&
                        e.y >= wy - e.radius - 4f && e.y <= wy + wallH + e.radius + 4f
                }
                if (overlapsEnemy) return false
                val overlapsObstacle = obstacles.any { o ->
                    wx < o.x + o.w + 4f && wx + wallW > o.x - 4f &&
                        wy < o.y + o.h + 4f && wy + wallH > o.y - 4f
                }
                return !overlapsObstacle
            }

            var placeX: Float? = null
            var placeY: Float? = null
            if (canPlaceWallAt(tx, ty)) {
                placeX = tx
                placeY = ty
            } else {
                val baseAngle = atan2(playerY - ty, playerX - tx)
                val angleOffsets = floatArrayOf(0f, 0.785f, -0.785f, 1.571f, -1.571f, 2.356f, -2.356f, PI.toFloat())
                val radii = floatArrayOf(76f, 120f)
                search@ for (r in radii) {
                    for (da in angleOffsets) {
                        val cx = tx + cos(baseAngle + da) * r
                        val cy = ty + sin(baseAngle + da) * r
                        if (canPlaceWallAt(cx, cy)) {
                            placeX = cx
                            placeY = cy
                            break@search
                        }
                    }
                }
            }

            if (placeX != null && placeY != null) {
                // Limit player-created crystal walls to 3 active at once
                val existingCrystals = obstacles.filter { it.isCrystalWall }
                if (existingCrystals.size >= 3) {
                    obstacles.remove(existingCrystals.first())
                }
                obstacles.add(
                    ObstacleRect(
                        x = placeX - wallW * 0.5f,
                        y = placeY - wallH * 0.5f,
                        w = wallW,
                        h = wallH,
                        destructible = true,
                        isCrystalWall = true,
                        lifeTimer = 9.0f
                    )
                )
                floatingTexts.add(FloatingText(placeX, placeY - 24f, text = "晶壁构筑!", colorHex = 0xFF2EE59D.toInt(), isCrit = false, life = 0.8f))
            }
            if (hazardZones.size < 8) {
                hazardZones.add(FloorHazardZone(tx, ty, 64f, HazardTileKind.BOOST))
            }
        }
    }

    private fun damageEnemiesInRadius(
        cx: Float,
        cy: Float,
        radius: Float,
        dmg: Int,
        colorHex: Int,
        crit: Boolean,
        frost: Boolean = false,
        ignite: Boolean = false,
        vampiric: Boolean = false,
        executioner: Boolean = false,
        chainLightning: Boolean = false
    ) {
        val applyVamp = vampiric || isVampiricSkillActive()
        for (e in enemies.toList()) {
            if (e.hp <= 0) continue
            if (hypot(e.x - cx, e.y - cy) <= radius + e.radius) {
                val angle = atan2(e.y - cy, e.x - cx)
                var finalDmg = dmg
                if (executioner && e.hp < e.maxHp * 0.40f) {
                    finalDmg = (finalDmg * 1.30f).toInt()
                }
                applyDamageToEnemy(e, finalDmg, crit, frost, ignite, applyVamp, angle, 280f, colorHex)
                if (chainLightning) {
                    triggerChainLightning(e, (finalDmg * 0.55f).toInt().coerceAtLeast(8))
                }
            }
        }
    }

    private fun damageEnemiesInCone(cx: Float, cy: Float, aimAngle: Float, radius: Float, dmg: Int, affixes: List<WeaponAffix>, colorHex: Int) {
        val critChance = totalCritRateFor(affixes)
        val critMult = baseCritDamageMult()
        val triElem = skillTriElementTimer > 0f
        val iceyaArmorAwake = activeWeapon.isSignature && activeWeapon.template.signatureHeroId == "iceya" && activeWeapon.awakeningBranch == 2
        val extraFrost = if ("frost_star" in meta.activeSetFourPieceIds) 0.20f else 0f
        var hitAny = false
        for (e in enemies.toList()) {
            if (e.hp <= 0) continue
            val d = hypot(e.x - cx, e.y - cy)
            if (d <= radius + e.radius) {
                val a = atan2(e.y - cy, e.x - cx)
                var diff = a - aimAngle
                while (diff > PI) diff -= (2 * PI).toFloat()
                while (diff < -PI) diff += (2 * PI).toFloat()
                if (kotlin.math.abs(diff) <= 1.22f) {
                    hitAny = true
                    val roll = resolveCritRoll(critChance, critMult, forceCrit = iceyaArmorAwake && e.slowTimer > 0f)
                    val isCrit = roll.first
                    var finalDmg = if (isCrit) (dmg * roll.second).toInt() else dmg
                    if (WeaponAffix.EXECUTIONER in affixes && e.hp < e.maxHp * 0.40f) {
                        finalDmg = (finalDmg * 1.30f).toInt()
                    }
                    val frostProc = triElem || WeaponAffix.FROSTBITE in affixes ||
                        ((relicFrostProcChance + extraFrost) > 0f && rng.nextFloat() < (relicFrostProcChance + extraFrost).coerceAtMost(0.95f))
                    val burnProc = triElem || WeaponAffix.IGNITE in affixes || (relicBurnProcChance > 0f && rng.nextFloat() < relicBurnProcChance)
                    applyDamageToEnemy(
                        enemy = e,
                        dmg = finalDmg,
                        isCrit = isCrit,
                        frost = frostProc,
                        ignite = burnProc,
                        vampiric = WeaponAffix.VAMPIRIC in affixes || isVampiricSkillActive(),
                        hitAngle = a,
                        knockForce = if (isCrit) 310f else 220f,
                        accentColorHex = colorHex,
                        isHeavyMelee = true,
                        overcritTier = roll.third
                    )
                    if (triElem || WeaponAffix.CHAIN_LIGHTNING in affixes) {
                        triggerChainLightning(e, (finalDmg * 0.55f).toInt().coerceAtLeast(8))
                    }
                }
            }
        }
        if (hitAny) {
            hitStopTimer = max(hitStopTimer, 0.024f)
        }
    }

    private fun applyDamageToEnemy(
        enemy: EnemyEntity,
        dmg: Int,
        isCrit: Boolean,
        frost: Boolean,
        ignite: Boolean,
        vampiric: Boolean,
        hitAngle: Float = playerAimAngle,
        knockForce: Float = 160f,
        accentColorHex: Int = 0xFFFFB830.toInt(),
        isHeavyMelee: Boolean = false,
        isPiercingArmor: Boolean = false,
        overcritTier: Int = 0
    ) {
        if (enemy.invulnTimer > 0f) {
            floatingTexts.add(FloatingText(enemy.x, enemy.y - enemy.radius - 10f, text = "免疫", colorHex = 0xFF67E8F9.toInt(), isCrit = false, life = 0.45f))
            return
        }
        var finalDmg = dmg
        if (enemy.vulnerableTimer > 0f && enemy.vulnerablePct > 0f) {
            finalDmg = (finalDmg * (1f + enemy.vulnerablePct)).toInt()
        }
        if (relicFirstStrikeBonus > 0f && enemy.hp == enemy.maxHp) {
            finalDmg = (finalDmg * (1f + relicFirstStrikeBonus)).toInt()
        }
        if (WeaponAffix.FIRST_BLOOD in activeWeapon.affixes && enemy.hp == enemy.maxHp) {
            finalDmg = (finalDmg * 1.28f).toInt()
        }
        val bossBonus = relicBossDmgBonus + meta.bonusBossDmgPct + (if (WeaponAffix.BOSS_SLAYER in activeWeapon.affixes) 0.22f else 0f)
        if (bossBonus > 0f && (enemy.isBoss || enemy.isElite)) {
            finalDmg = (finalDmg * (1f + bossBonus)).toInt()
        }
        val totalExecute = relicExecuteBonus + meta.bonusExecuteDamage
        if (totalExecute > 0f && enemy.hp < enemy.maxHp * 0.35f) {
            finalDmg = (finalDmg * (1f + totalExecute)).toInt()
        }
        if (activeWeapon.template.supremePassive == SupremeWeaponPassive.ABYSSAL_ECLIPSE_REAP && enemy.hp < enemy.maxHp * 0.35f) {
            finalDmg = (finalDmg * 1.30f).toInt()
            hp = min(maxHp, hp + 3)
            shield = min(maxShield, shield + 3)
        }
        if (WeaponAffix.ARMOR_SHRED in activeWeapon.affixes) {
            enemy.vulnerableTimer = max(enemy.vulnerableTimer, 3.5f)
            enemy.vulnerablePct = max(enemy.vulnerablePct, 0.15f)
        }
        if (WeaponAffix.VENOM in activeWeapon.affixes || (relicVenomProcChance > 0f && rng.nextFloat() < relicVenomProcChance)) {
            enemy.venomTimer = max(enemy.venomTimer, 3.2f)
            if (enemy.venomTickTimer <= 0f) enemy.venomTickTimer = 0.45f
        }
        if (WeaponAffix.TEMPO_RAMP in activeWeapon.affixes) {
            tempoRampStacks = (tempoRampStacks + 1).coerceAtMost(10)
            tempoRampTimer = 2.6f
        }

        // Shield Juggernaut / Iron Juggernaut frontal tower shield reduces non-piercing frontal hits by 55%
        if ((enemy.kind == EnemyKind.SHIELD_JUGGERNAUT || enemy.kind == EnemyKind.ELITE_LEGACY_IRON_JUGGERNAUT) && !isPiercingArmor) {
            val attackFromAngle = hitAngle + PI.toFloat()
            var angDiff = attackFromAngle - enemy.facingAngle
            while (angDiff > PI) angDiff -= (2 * PI).toFloat()
            while (angDiff < -PI) angDiff += (2 * PI).toFloat()
            if (kotlin.math.abs(angDiff) < 1.05f) {
                finalDmg = (finalDmg * 0.45f).toInt().coerceAtLeast(3)
                floatingTexts.add(FloatingText(enemy.x, enemy.y - enemy.radius - 20f, text = "格挡", colorHex = 0xFF38BDF8.toInt(), isCrit = false, life = 0.42f))
            }
        }

        // Anti-one-shot Boss Armor Cap: no single hit exceeds 8% of Boss Max HP!
        if (enemy.isBoss) {
            val cap = max(35, (enemy.maxHp * 0.08f).toInt())
            finalDmg = min(finalDmg, cap)
        }

        // Absorb with enemy energy shield first (Boss phase shield / Necromancer barrier / Juggernaut armor)
        var hpDmg = finalDmg
        if (enemy.shieldHp > 0) {
            val absorbed = min(enemy.shieldHp, hpDmg)
            enemy.shieldHp -= absorbed
            hpDmg -= absorbed
            if (enemy.shieldHp <= 0) {
                spawnBurst(enemy.x, enemy.y, 0xFF38BDF8.toInt(), 16)
                floatingTexts.add(FloatingText(enemy.x, enemy.y - enemy.radius - 24f, text = "破盾!", colorHex = 0xFF38BDF8.toInt(), isCrit = true, life = 0.72f))
            }
        }
        enemy.hp -= hpDmg
        enemy.hitFlashTimer = 0.085f
        enemy.hitSquashTimer = 0.12f

        // Physical knockback along the hit vector (Bosses resist partially so they still feel weighty)
        val knockScale = if (enemy.isBoss) 0.25f else if (enemy.isElite) 0.55f else 1.0f
        enemy.knockVx += cos(hitAngle) * knockForce * knockScale
        enemy.knockVy += sin(hitAngle) * knockForce * knockScale

        // Elemental reactions (checked before refreshing new status timers)
        val elemResBonus = if (hasElementalResonance()) 0.35f else 0f
        if ((frost && enemy.burnTimer > 0f) || (ignite && enemy.slowTimer > 0f)) {
            if (frost) enemy.burnTimer = 0f else enemy.slowTimer = 0f
            val meltMult = 0.45f + elemResBonus + if ("frost_star" in meta.activeSetFourPieceIds) 0.25f else 0f
            val burst = (finalDmg * meltMult).roundToInt().coerceAtLeast(10)
            enemy.hp -= burst
            if (hasElementalResonance()) energy = min(maxEnergy, energy + 6)
            spawnBurst(enemy.x, enemy.y, 0xFFFFB830.toInt(), 12)
            floatingTexts.add(FloatingText(enemy.x, enemy.y - enemy.radius - 26f, vy = -96f, text = "融化! +$burst", colorHex = 0xFFFFB830.toInt(), isCrit = true, life = 0.85f))
        }
        val thunderSet = "thunder_core" in meta.activeSetFourPieceIds
        val lightningChance = (relicLightningCritChance + if (thunderSet) 0.25f else 0f).coerceAtMost(0.95f)
        val willLightning = isCrit && lightningChance > 0f && rng.nextFloat() < lightningChance
        if (willLightning && enemy.slowTimer > 0f) {
            enemy.slowTimer = 0f
            val strip = (enemy.shieldHp * 0.35f).roundToInt()
            enemy.shieldHp = (enemy.shieldHp - strip).coerceAtLeast(0)
            val scRadius = if (thunderSet) 165f else 130f
            val scDmg = (finalDmg * (0.40f + elemResBonus)).roundToInt().coerceAtLeast(8)
            for (other in enemies.toList()) {
                if (other.hp > 0 && hypot(other.x - enemy.x, other.y - enemy.y) <= scRadius + other.radius) {
                    other.hp -= scDmg
                    other.hitFlashTimer = 0.08f
                    if (other.id != enemy.id) {
                        lightningBolts.add(LightningBoltFx(enemy.x, enemy.y, other.x, other.y, 0xFFC084FC.toInt(), 0.22f))
                    }
                }
            }
            if (hasElementalResonance()) energy = min(maxEnergy, energy + 6)
            hitImpacts.add(HitImpactFx(enemy.x, enemy.y, 0f, scRadius, 0xFFC084FC.toInt(), true, 0.24f, 0.24f))
            floatingTexts.add(FloatingText(enemy.x, enemy.y - enemy.radius - 30f, vy = -98f, text = "超导!", colorHex = 0xFFC084FC.toInt(), isCrit = true, life = 0.85f))
        }

        if (frost) enemy.slowTimer = max(enemy.slowTimer, 2.6f)
        if (ignite) {
            enemy.burnTimer = 3.0f
            enemy.burnTickTimer = 0.35f
        }
        val lilithBloodAwake = activeWeapon.isSignature && activeWeapon.template.signatureHeroId == "lilith" && activeWeapon.awakeningBranch == 2
        if (isCrit && (vampiric || lilithBloodAwake)) {
            hp = min(maxHp, hp + if (lilithBloodAwake) 4 else 2)
        }
        if (isCrit && (relicCritShieldRegen > 0 || WeaponAffix.SHIELD_LEECH in activeWeapon.affixes)) {
            shield = min(maxShield, shield + relicCritShieldRegen + if (WeaponAffix.SHIELD_LEECH in activeWeapon.affixes) 3 else 0)
        }
        if (isCrit && relicCritManaRegen > 0) {
            energy = min(maxEnergy, energy + relicCritManaRegen)
        }
        if (isCrit && activeWeapon.template.supremePassive == SupremeWeaponPassive.HYPERION_STARFIRE) {
            shield = min(maxShield, shield + 4)
            hitImpacts.add(HitImpactFx(enemy.x, enemy.y, 0f, 82f, 0xFFFFE066.toInt(), true, 0.22f, 0.22f))
            damageEnemiesInRadius(enemy.x, enemy.y, 82f, (finalDmg * 0.35f).toInt().coerceAtLeast(10), 0xFFFFE066.toInt(), false)
        }
        if (isCrit && activeWeapon.template.supremePassive == SupremeWeaponPassive.THUNDER_SAKURA_STORM) {
            triggerChainLightning(enemy, (finalDmg * 0.50f).toInt().coerceAtLeast(12))
        }
        if (isCrit && activeWeapon.isSignature && activeWeapon.template.signatureHeroId == "lumina" && activeWeapon.awakeningBranch == 1) {
            energy = min(maxEnergy, energy + 4)
        }
        if (isCrit && activeWeapon.isSignature && activeWeapon.template.signatureHeroId == "nova" && activeWeapon.awakeningBranch == 2) {
            skillCooldown = (skillCooldown - 0.35f).coerceAtLeast(0f)
            skill2Cooldown = (skill2Cooldown - 0.35f).coerceAtLeast(0f)
        }
        if (activeWeapon.template.supremePassive == SupremeWeaponPassive.CHRONO_MIRAGE_BLADE) {
            chronoStrikeCounter++
            if (chronoStrikeCounter >= 3) {
                chronoStrikeCounter = 0
                enemy.slowTimer = max(enemy.slowTimer, 2.5f)
                val mirageDmg = (finalDmg * 0.65f).toInt().coerceAtLeast(12)
                enemy.hp -= mirageDmg
                floatingTexts.add(FloatingText(enemy.x, enemy.y - enemy.radius - 28f, text = "时序幻斩 $mirageDmg!", colorHex = 0xFF67E8F9.toInt(), isCrit = true, life = 0.72f))
            }
        }
        if (isCrit && hasOffenseResonance()) {
            val splash = (finalDmg * 0.30f).roundToInt().coerceAtLeast(6)
            for (other in enemies.toList()) {
                if (other.id != enemy.id && other.hp > 0 && hypot(other.x - enemy.x, other.y - enemy.y) <= 95f + other.radius) {
                    other.hp -= splash
                    other.hitFlashTimer = 0.06f
                }
            }
        }
        if (willLightning) {
            triggerChainLightning(enemy, (finalDmg * 0.45f).toInt().coerceAtLeast(8))
        }

        // Combo tracker
        comboCount++
        if (comboCount > maxCombo) maxCombo = comboCount
        comboTimer = COMBO_DURATION

        // Anime impact slash-cross + shockwave ring right at point of impact!
        hitImpacts.add(
            HitImpactFx(
                x = enemy.x - cos(hitAngle) * enemy.radius * 0.35f,
                y = enemy.y - sin(hitAngle) * enemy.radius * 0.35f,
                angle = hitAngle + (rng.nextFloat() - 0.5f) * 0.5f,
                radius = if (isCrit) 44f else 28f,
                colorHex = if (isCrit) 0xFFFFD166.toInt() else accentColorHex,
                isCrit = isCrit,
                life = if (isCrit) 0.20f else 0.13f,
                maxLife = if (isCrit) 0.20f else 0.13f
            )
        )

        // Directional crimson splatter + bright kinetic spark streaks!
        spawnDirectionalSparks(enemy.x, enemy.y, hitAngle, 0xFFFF2448.toInt(), if (isCrit) 8 else 4, if (isCrit) 340f else 230f)
        spawnDirectionalSparks(enemy.x, enemy.y, hitAngle, if (isCrit) 0xFFFFE58F.toInt() else accentColorHex, if (isCrit) 7 else 4, if (isCrit) 380f else 260f)

        // Leave a subtle fading crimson blood splatter on the stone floor!
        if (floorDecals.size < 45) {
            floorDecals.add(
                FloorDecal(
                    x = enemy.x + cos(hitAngle) * 14f + (rng.nextFloat() - 0.5f) * 14f,
                    y = enemy.y + sin(hitAngle) * 14f + (rng.nextFloat() - 0.5f) * 14f,
                    radius = if (isCrit) 13f + rng.nextFloat() * 7f else 8f + rng.nextFloat() * 5f,
                    colorHex = 0xAA8A0F24.toInt(),
                    life = 4.5f,
                    maxLife = 4.5f
                )
            )
        }

        // Bouncy popping damage numbers (with crimson-gold Overcrit flair!)
        val isOvercrit = overcritTier >= 1
        if (isOvercrit) {
            spawnDirectionalSparks(enemy.x, enemy.y, hitAngle, 0xFFFF4D6D.toInt(), 6, 420f)
        }
        floatingTexts.add(
            FloatingText(
                x = enemy.x + (rng.nextFloat() - 0.5f) * 20f,
                y = enemy.y - enemy.radius - 8f,
                vx = cos(hitAngle) * (24f + rng.nextFloat() * 28f),
                vy = if (isOvercrit) -122f else if (isCrit) -105f else -76f,
                text = when {
                    overcritTier >= 2 -> "★★超暴击 $finalDmg!"
                    overcritTier == 1 -> "★超暴击 $finalDmg!"
                    isCrit -> "$finalDmg!"
                    else -> "$finalDmg"
                },
                colorHex = when {
                    overcritTier >= 2 -> 0xFFFF2E63.toInt()
                    overcritTier == 1 -> 0xFFFF7A45.toInt()
                    isCrit -> 0xFFFFD166.toInt()
                    else -> 0xFFFFFFFF.toInt()
                },
                isCrit = isCrit || isOvercrit,
                life = if (isOvercrit) 0.92f else if (isCrit) 0.78f else 0.58f,
                maxLife = if (isOvercrit) 0.92f else if (isCrit) 0.78f else 0.58f
            )
        )

        // Directional screen shake + hit-stop on crits/melee
        if (isCrit) {
            addImpactShake(6.5f, cos(hitAngle) * 6f, sin(hitAngle) * 6f)
            hitStopTimer = max(hitStopTimer, if (isHeavyMelee) 0.032f else 0.020f)
        } else {
            addImpactShake(2.6f, cos(hitAngle) * 2.5f, sin(hitAngle) * 2.5f)
        }
        feedback?.onHit(isCrit = isCrit)
    }

    private fun triggerChainLightning(source: EnemyEntity, chainDmg: Int) {
        val next = enemies.firstOrNull {
            it.id != source.id && it.hp > 0 && it.invulnTimer <= 0f &&
                hypot(it.x - source.x, it.y - source.y) < 230f
        } ?: return
        var applied = (chainDmg * (1f + relicElementalDmgBonus + meta.bonusElementalDmgPct)).roundToInt()
        if (next.isBoss) {
            applied = min(applied, (next.maxHp * 0.08f).toInt().coerceAtLeast(1))
        }
        var hpDmg = applied
        if (next.shieldHp > 0) {
            val absorbed = min(next.shieldHp, hpDmg)
            next.shieldHp -= absorbed
            hpDmg -= absorbed
        }
        next.hp -= hpDmg
        next.hitFlashTimer = 0.09f
        next.hitSquashTimer = 0.1f
        lightningBolts.add(LightningBoltFx(source.x, source.y, next.x, next.y, 0xFF00F0FF.toInt(), 0.20f))
        floatingTexts.add(FloatingText(next.x, next.y - next.radius, text = "$applied", colorHex = 0xFF00F0FF.toInt(), isCrit = false, life = 0.55f))
    }

    private fun onEnemyKilled(e: EnemyEntity) {
        kills++
        onMonsterKill?.invoke(e.kind)
        if (WeaponAffix.SOUL_SIPHON in activeWeapon.affixes) {
            energy = min(maxEnergy, energy + 3)
        }
        if (relicKillSpeedBonus > 0f) {
            killSpeedBurstTimer = 2.5f
        }
        score += e.scoreValue.toLong()
        val burstColor = if (e.isBoss) 0xFFFFB830.toInt() else 0xFFFF2448.toInt()
        spawnBurst(e.x, e.y, burstColor, if (e.isBoss) 40 else 18)
        spawnBurst(e.x, e.y, 0xFFFFE58F.toInt(), if (e.isBoss) 20 else 8)

        // Dramatic kill shockwave + blood pool decal
        hitImpacts.add(
            HitImpactFx(
                x = e.x, y = e.y, angle = rng.nextFloat() * PI.toFloat(),
                radius = if (e.isBoss) 110f else 56f,
                colorHex = burstColor, isCrit = true,
                life = if (e.isBoss) 0.38f else 0.24f,
                maxLife = if (e.isBoss) 0.38f else 0.24f
            )
        )
        if (floorDecals.size < 55) {
            floorDecals.add(
                FloorDecal(
                    x = e.x, y = e.y + 8f,
                    radius = if (e.isBoss) 42f else 22f,
                    colorHex = 0xCC7A0A1E.toInt(),
                    life = 6.5f, maxLife = 6.5f
                )
            )
        }

        val isOverlord = e.bossTier == BossTier.OVERLORD_BOSS
        if (isOverlord) {
            addImpactShake(24f)
            hitStopTimer = max(hitStopTimer, 0.11f)
            triggerScreenFlash(0xFFFFD166.toInt(), 0.36f)
            spawnBurst(e.x, e.y, 0xFFE879F9.toInt(), 56)
            showBanner("♛ 终极首领【${bossDisplayName(e.kind)}】已被讨伐！丰厚奖励掉落！")
        } else if (e.isBoss) {
            addImpactShake(18f)
            hitStopTimer = max(hitStopTimer, 0.085f)
            triggerScreenFlash(0xFFFFD166.toInt(), 0.28f)
        } else {
            addImpactShake(if (e.isElite) 11f else 7.5f)
            hitStopTimer = max(hitStopTimer, if (e.isElite) 0.045f else 0.028f)
        }
        feedback?.onKill(isBoss = e.isBoss)

        if (relicVampPer6Kills > 0) {
            killsSinceVamp++
            if (killsSinceVamp >= 6) {
                killsSinceVamp = 0
                hp = min(maxHp, hp + relicVampPer6Kills)
                floatingTexts.add(FloatingText(playerX, playerY - 32f, text = "+$relicVampPer6Kills 汲取", colorHex = 0xFFFB7185.toInt(), isCrit = false, life = 0.65f))
            }
        }
        if (meta.gearVampOnKill > 0) {
            val prevHp = hp
            hp = min(maxHp, hp + meta.gearVampOnKill)
            if (prevHp < maxHp) {
                floatingTexts.add(FloatingText(playerX, playerY - 46f, text = "+${meta.gearVampOnKill} 血量", colorHex = 0xFF2EE59D.toInt(), isCrit = false, life = 0.55f))
            }
        }

        pickups.add(PickupItem(nextEntityId++, e.x + 8f, e.y, PickupKind.GOLD, 8 + floor * 3))
        if (e.kind == EnemyKind.CRYSTAL_MIMIC) {
            pickups.add(PickupItem(nextEntityId++, e.x - 16f, e.y - 6f, PickupKind.GOLD, 35 + floor * 12))
            pickups.add(PickupItem(nextEntityId++, e.x + 16f, e.y + 8f, PickupKind.GOLD, 35 + floor * 12))
        }
        if (currentRoomRoute == RoomRouteKind.TREASURE_VAULT) {
            pickups.add(PickupItem(nextEntityId++, e.x - 14f, e.y - 8f, PickupKind.GOLD, 20 + floor * 6))
        }
        if (rng.nextFloat() < 0.32f) {
            pickups.add(PickupItem(nextEntityId++, e.x - 10f, e.y + 6f, PickupKind.ENERGY, 6))
        }
        if (e.isBoss || e.isElite || rng.nextFloat() < 0.07f) {
            val baseShard = if (isOverlord) 60 else if (e.isBoss) 24 else if (e.isElite) 6 else 1
            val routeMult = if (currentRoomRoute == RoomRouteKind.ELITE_TRIAL) 2f else 1f
            val affixMult = if (floorAffix == FloorAffix.ELITE_SURGE) 1.4f else 1f
            val eliteShardMult = if (e.isBoss || e.isElite) 1f + relicEliteShardBonus else 1f
            val shardAmount = (baseShard * routeMult * affixMult * eliteShardMult * difficulty.shardMult).roundToInt().coerceAtLeast(1)
            pickups.add(PickupItem(nextEntityId++, e.x, e.y - 10f, PickupKind.SHARD, shardAmount))
        }
        if (e.isBoss || e.isElite || rng.nextFloat() < 0.11f) {
            pickups.add(PickupItem(nextEntityId++, e.x + 12f, e.y - 8f, PickupKind.HEAL, 20))
        }
        if (e.isBoss || (e.isElite && rng.nextFloat() < 0.55f)) {
            val dropFloor = if (isOverlord) floor + 3 else if (e.isBoss) floor + 1 else floor
            val minR = when {
                isOverlord && floor >= 10 -> if (rng.nextFloat() < 0.25f) WeaponRarity.LEGENDARY else WeaponRarity.EPIC
                isOverlord -> WeaponRarity.EPIC
                e.isBoss && floor >= 8 -> WeaponRarity.EPIC
                e.isBoss && floor >= 4 -> WeaponRarity.RARE
                currentRoomRoute == RoomRouteKind.ELITE_TRIAL && e.isElite -> if (floor >= 5) WeaponRarity.EPIC else WeaponRarity.RARE
                else -> WeaponRarity.COMMON
            }
            val drop = WeaponCatalog.rollWeaponDrop(dropFloor, effectiveLuckBonus(), rng, minRarity = minR)
            groundDrops.add(GroundWeaponDrop(nextEntityId++, e.x, e.y, drop))
        }

        // Ultra-rare persistent Equipment drop (boosted for Sovereign Overlord Bosses & Elite Trial!)
        val equipLuck = effectiveLuckBonus() + if (currentRoomRoute == RoomRouteKind.ELITE_TRIAL) 0.12f else 0f
        val equipDrop = EquipmentCatalog.tryRollInRunDrop(
            floor = floor,
            isElite = e.isElite,
            isBoss = e.isBoss,
            luckBonus = equipLuck,
            rng = rng,
            isOverlord = isOverlord
        )
        if (equipDrop != null) {
            groundEquipmentDrops.add(GroundEquipmentDrop(nextEntityId++, e.x - 16f, e.y - 12f, equipDrop))
            spawnBurst(e.x, e.y, equipDrop.rarity.color.toArgb(), 26)
            triggerScreenFlash(equipDrop.rarity.color.toArgb(), 0.22f)
            feedback?.onRareLootPickup(tier = 2)
            showBanner("★ 极稀装备掉落！【${equipDrop.rarity.label}】${equipDrop.name}（走近拾取/自动入库）")
        }

        // Ultra-rare two-tier Skill Book drop (2.5x boosted for Sovereign Overlord Bosses!)
        val bookDrop = SkillCatalog.tryRollMonsterSkillBook(
            floor = floor,
            isElite = e.isElite,
            isBoss = e.isBoss,
            luckBonus = meta.luckBonus,
            rng = rng,
            currentHeroId = hero.id,
            isOverlord = isOverlord
        )
        if (bookDrop != null) {
            groundSkillBooks.add(GroundSkillBookDrop(nextEntityId++, e.x + 18f, e.y + 12f, bookDrop))
            spawnBurst(e.x, e.y, bookDrop.accentColor.toArgb(), 28)
            triggerScreenFlash(bookDrop.accentColor.toArgb(), 0.24f)
            feedback?.onRareLootPickup(tier = 3)
            showBanner("★ 秘籍掉落！【${bookDrop.rarity.label}】《${bookDrop.name}》技能书！")
        }
    }

    private fun damagePlayer(amount: Int, hitAngle: Float = 0f) {
        if (invulnTimer > 0f || runSummary != null) return
        invulnTimer = 0.55f + relicShieldShockwaveBonus
        shieldRegenDelay = 3.2f

        val hadShield = shield > 0
        val totalDr = (meta.bonusDamageReduction + relicDamageReductionBonus + (if (skillDamageReduceTimer > 0f) skillDamageReducePct else 0f) + (if (hasDefenseResonance()) 0.15f else 0f))
            .coerceIn(0f, 0.65f)
        var rem = (amount * (1f - totalDr)).roundToInt().coerceAtLeast(1)
        if (shield > 0) {
            val absorbed = min(shield, rem)
            shield -= absorbed
            rem -= absorbed
        }
        val shieldBroken = hadShield && shield == 0
        val tookHpDamage = rem > 0

        if (skillReflectBurstTimer > 0f && skillReflectBurstDmg > 0) {
            damageEnemiesInRadius(playerX, playerY, 220f, skillReflectBurstDmg, 0xFF67E8F9.toInt(), false)
            hitImpacts.add(HitImpactFx(playerX, playerY, 0f, 220f, 0xFF67E8F9.toInt(), true, 0.25f, 0.25f))
            floatingTexts.add(FloatingText(playerX, playerY - 48f, text = "星环反震!", colorHex = 0xFF67E8F9.toInt(), isCrit = true, life = 0.65f))
        }

        if (shieldBroken) {
            invulnTimer = max(invulnTimer, 0.55f + relicShieldShockwaveBonus + meta.bonusShieldBreakInvuln)
            shieldBreakFlash = 1f
            spawnBurst(playerX, playerY, 0xFF00F0FF.toInt(), 16)
            hitImpacts.add(HitImpactFx(playerX, playerY, hitAngle, 64f, 0xFF00F0FF.toInt(), true, 0.24f, 0.24f))
            if (relicShieldShockwaveBonus > 0f) {
                val novaDmg = (28 * (1f + relicShieldShockwaveBonus) * totalAtkMultiplier()).toInt()
                damageEnemiesInRadius(playerX, playerY, 165f, novaDmg, 0xFF38BDF8.toInt(), false)
                clearEnemyBulletsSafe(165f)
                showBanner("护盾反震并震碎弹幕！")
            }
        }

        if (tookHpDamage) {
            hp = (hp - rem).coerceAtLeast(0)
            playerHurtFlash = 1f
            playerBloodOverlay = 1f
            hitStopTimer = max(hitStopTimer, 0.052f)
            addImpactShake(15f, cos(hitAngle) * 12f, sin(hitAngle) * 12f)
            triggerScreenFlash(0xFFFF1438.toInt(), 0.24f)
            spawnDirectionalSparks(playerX, playerY, hitAngle, 0xFFFF1438.toInt(), 14, 320f)
            if (floorDecals.size < 55) {
                floorDecals.add(FloorDecal(playerX, playerY + 12f, 20f, 0xCC990C24.toInt(), 6f, 6f))
            }
            floatingTexts.add(FloatingText(playerX, playerY - 30f, vy = -95f, text = "-$rem", colorHex = 0xFFFF2448.toInt(), isCrit = true, life = 0.85f))
        } else {
            addImpactShake(7.5f, cos(hitAngle) * 6f, sin(hitAngle) * 6f)
            floatingTexts.add(FloatingText(playerX, playerY - 28f, text = if (shieldBroken) "破盾!" else "格挡", colorHex = 0xFF38BDF8.toInt(), isCrit = shieldBroken, life = 0.65f))
        }

        feedback?.onPlayerHurt(tookHpDamage = tookHpDamage, shieldBroken = shieldBroken)

        if (hp <= 0) {
            if (relicReviveWardCharges > 0) {
                relicReviveWardCharges--
                hp = (maxHp * 0.35f).roundToInt().coerceAtLeast(1)
                shield = maxShield
                invulnTimer = 1.6f
                clearEnemyBulletsSafe(99999f)
                spawnBurst(playerX, playerY, 0xFFFDE047.toInt(), 36)
                triggerScreenFlash(0xFFFDE047.toInt(), 0.36f)
                showBanner("★ 替死星符发动！抵挡致命伤害并清屏！")
                return
            }
            finishRun(victory = false)
        }
    }

    private fun clearEnemyBulletsSafe(radius: Float) {
        if (isIteratingProjectiles) {
            pendingClearBulletsRadius = max(pendingClearBulletsRadius, radius)
        } else if (radius >= 99999f) {
            projectiles.removeAll { !it.fromPlayer }
        } else {
            projectiles.removeAll { !it.fromPlayer && hypot(it.x - playerX, it.y - playerY) <= radius }
        }
    }

    private fun updatePickups(dt: Float) {
        val magnetRadius = (if (petSpec.abilityType == PetAbilityType.ARCANE_BOLT) 230f + (pet.level - 1) * 10f else 155f) + relicGoldBonus * 160f
        val iter = pickups.iterator()
        while (iter.hasNext()) {
            val item = iter.next()
            val dx = playerX - item.x
            val dy = playerY - item.y
            val dist = hypot(dx, dy)
            if (dist < magnetRadius && dist > 1f) {
                val pull = 440f * dt
                item.x += (dx / dist) * pull
                item.y += (dy / dist) * pull
            }
            if (dist < 26f) {
                when (item.kind) {
                    PickupKind.GOLD -> {
                        val gainedGold = (item.amount * (1f + relicGoldBonus + meta.bonusGoldGainPct)).toInt().coerceAtLeast(1)
                        gold += gainedGold
                        score += gainedGold * 5L
                        feedback?.onPickup(isEnergy = false)
                    }
                    PickupKind.ENERGY -> {
                        energy = min(maxEnergy, energy + item.amount)
                        feedback?.onPickup(isEnergy = true)
                    }
                    PickupKind.HEAL -> {
                        hp = min(maxHp, hp + item.amount)
                        floatingTexts.add(FloatingText(playerX, playerY - 30f, text = "+${item.amount} 血量", colorHex = 0xFF2EE59D.toInt(), isCrit = false, life = 0.65f))
                    }
                    PickupKind.SHARD -> {
                        val gained = (item.amount * meta.shardBonusMult).toInt().coerceAtLeast(1)
                        runShards += gained
                        floatingTexts.add(FloatingText(playerX, playerY - 30f, text = "+$gained 魂晶", colorHex = 0xFFB366FF.toInt(), isCrit = false, life = 0.65f))
                    }
                }
                iter.remove()
            }
        }

        // Auto-collect ultra-rare Equipment Drops when nearby (magnetized generously so they are never missed)
        val eqIter = groundEquipmentDrops.iterator()
        while (eqIter.hasNext()) {
            val eqDrop = eqIter.next()
            val d = hypot(playerX - eqDrop.x, playerY - eqDrop.y)
            if (d < 85f) {
                collectEquipmentItem(eqDrop.equipment)
                eqIter.remove()
            }
        }
    }

    private fun collectEquipmentItem(eq: EquipmentItem) {
        obtainedEquipment.add(eq)
        onEquipmentDropped?.invoke(eq)
        feedback?.onRareLootPickup(tier = 2)
        spawnBurst(playerX, playerY, eq.rarity.color.toArgb(), 24)
        floatingTexts.add(
            FloatingText(
                playerX, playerY - 40f,
                text = "★ 入库 [${eq.rarity.label}] ${eq.name}",
                colorHex = eq.rarity.color.toArgb(),
                isCrit = true,
                life = 1.2f
            )
        )
    }

    private fun collectAllGroundEquipmentDrops() {
        if (groundEquipmentDrops.isEmpty()) return
        val snapshot = groundEquipmentDrops.toList()
        groundEquipmentDrops.clear()
        for (d in snapshot) {
            collectEquipmentItem(d.equipment)
        }
    }

    private fun updateVisualFx(dt: Float) {
        val sIter = slashArcs.iterator()
        while (sIter.hasNext()) {
            val s = sIter.next()
            s.life -= dt
            if (s.life <= 0f) sIter.remove()
        }
        val hIter = hitImpacts.iterator()
        while (hIter.hasNext()) {
            val h = hIter.next()
            h.life -= dt
            if (h.life <= 0f) hIter.remove()
        }
        val mIter = muzzleFlashes.iterator()
        while (mIter.hasNext()) {
            val m = mIter.next()
            m.life -= dt
            if (m.life <= 0f) mIter.remove()
        }
        val dIter = floorDecals.iterator()
        while (dIter.hasNext()) {
            val d = dIter.next()
            d.life -= dt
            if (d.life <= 0f) dIter.remove()
        }
        val lIter = lightningBolts.iterator()
        while (lIter.hasNext()) {
            val l = lIter.next()
            l.life -= dt
            if (l.life <= 0f) lIter.remove()
        }
        val pIter = particles.iterator()
        while (pIter.hasNext()) {
            val p = pIter.next()
            p.life -= dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            val damping = exp((-p.drag * dt).toDouble()).toFloat()
            p.vx *= damping
            p.vy *= damping
            if (p.life <= 0f) pIter.remove()
        }
        val aIter = afterimages.iterator()
        while (aIter.hasNext()) {
            val g = aIter.next()
            g.life -= dt
            if (g.life <= 0f) aIter.remove()
        }
        val tIter = floatingTexts.iterator()
        while (tIter.hasNext()) {
            val t = tIter.next()
            t.life -= dt
            t.x += t.vx * dt
            t.y += t.vy * dt
            t.vy += 120f * dt
            if (t.life <= 0f) tIter.remove()
        }
        val rIter = skillCastRings.iterator()
        while (rIter.hasNext()) {
            val ring = rIter.next()
            ring.life -= dt
            if (ring.life <= 0f) rIter.remove()
        }
        ultimateCutIn?.let { cut ->
            cut.life -= dt
            if (cut.life <= 0f) ultimateCutIn = null
        }
        for (drop in groundDrops) {
            if (drop.popTimer > 0f) {
                drop.popTimer = max(0f, drop.popTimer - dt)
                if (particles.size < 130 && rng.nextFloat() < dt * 28f) {
                    val p = 1f - (drop.popTimer / drop.popDuration.coerceAtLeast(0.01f))
                    val px = drop.spawnX + (drop.x - drop.spawnX) * p
                    val py = drop.spawnY + (drop.y - drop.spawnY) * p - sin(p * PI.toFloat()) * 64f
                    particles.add(
                        ParticleFx(
                            x = px,
                            y = py,
                            vx = (rng.nextFloat() - 0.5f) * 60f,
                            vy = -20f - rng.nextFloat() * 40f,
                            size = 4.5f,
                            colorHex = drop.weapon.rarity.color.toArgb(),
                            life = 0.25f,
                            maxLife = 0.25f,
                            drag = 3.2f
                        )
                    )
                }
            }
        }
    }

    private fun findSafePropPos(prefX: Float, prefY: Float, minPropSpacing: Float = 96f): Pair<Float, Float> {
        val minX = wallThickness + 80f
        val maxX = worldWidth - wallThickness - 80f
        val minY = wallThickness + 80f
        val maxY = worldHeight - wallThickness - 80f

        fun isValid(cx: Float, cy: Float, spacing: Float): Boolean {
            if (cx !in minX..maxX || cy !in minY..maxY) return false
            if (collidesObstacle(cx, cy, 46f)) return false
            if (props.any { !it.used && hypot(it.x - cx, it.y - cy) < spacing }) return false
            return true
        }

        val px = prefX.coerceIn(minX, maxX)
        val py = prefY.coerceIn(minY, maxY)
        if (isValid(px, py, minPropSpacing) && hypot(px - playerX, py - playerY) >= 72f) {
            return px to py
        }
        val radii = floatArrayOf(60f, 110f, 165f, 220f, 290f)
        for (r in radii) {
            for (k in 0 until 12) {
                val a = k * (PI.toFloat() * 2f / 12f)
                val cx = (px + cos(a) * r).coerceIn(minX, maxX)
                val cy = (py + sin(a) * r).coerceIn(minY, maxY)
                if (isValid(cx, cy, minPropSpacing) && hypot(cx - playerX, cy - playerY) >= 72f) {
                    return cx to cy
                }
            }
        }
        repeat(40) {
            val rx = minX + rng.nextFloat() * (maxX - minX)
            val ry = minY + rng.nextFloat() * (maxY - minY)
            if (isValid(rx, ry, 72f)) return rx to ry
        }
        return px to py
    }

    private fun spawnFloorClearProps() {
        val spawnedEvents = mutableListOf<String>()
        val nextFloor = floor + 1
        val nextIsOverlord = isOverlordFloor(nextFloor)
        val nextIsEliteBoss = isEliteBossFloor(nextFloor)

        if (mode == GameMode.CAMPAIGN && floor == 8) {
            val portalPos = findSafePropPos(worldWidth * 0.5f, worldHeight * 0.20f, minPropSpacing = 120f)
            props.add(
                InteractiveProp(
                    id = "portal_victory",
                    kind = "portal",
                    label = "✦ 通关星界传送门",
                    x = portalPos.first,
                    y = portalPos.second,
                    routeKind = RoomRouteKind.STANDARD,
                    subtitle = "凯旋通关 · 领取胜利结算",
                    detailDesc = "你已击败尖塔终极首领！踏入此门即可完成尖塔闯关胜利结算并带回本局全部战利品。",
                    isBossPortal = true
                )
            )
        } else if (nextIsOverlord) {
            val ovName = bossDisplayName(overlordKindForFloor(nextFloor))
            val portalPos = findSafePropPos(worldWidth * 0.5f, worldHeight * 0.20f, minPropSpacing = 120f)
            props.add(
                InteractiveProp(
                    id = "portal_overlord_$floor",
                    kind = "portal",
                    label = "♛ 终极首领殿堂",
                    x = portalPos.first,
                    y = portalPos.second,
                    routeKind = RoomRouteKind.OVERLORD_BOSS_LAIR,
                    subtitle = "直面【$ovName】",
                    detailDesc = "第 $nextFloor 层为终极首领 Boss 关（唯一通道）。踏入后无杂兵波次，直接迎战终极首领【$ovName】，击败必掉高阶神兵、海量魂晶与大幅提升的装备/秘籍掉率！",
                    isBossPortal = true
                )
            )
        } else {
            val knownPool = listOf(
                RoomRouteKind.ELITE_TRIAL,
                RoomRouteKind.WORKSHOP,
                RoomRouteKind.TREASURE_VAULT,
                RoomRouteKind.MYSTERY_SHRINE,
                RoomRouteKind.STANDARD
            ).shuffled(rng)
            val chosen = mutableListOf<RoomRouteKind>()
            val firstNonStd = knownPool.firstOrNull { it != RoomRouteKind.STANDARD } ?: RoomRouteKind.ELITE_TRIAL
            chosen.add(firstNonStd)
            chosen.add(knownPool.first { it != firstNonStd })
            if (rng.nextFloat() < 0.75f) {
                val unknownPool = listOf(
                    RoomRouteKind.UNKNOWN_FATE,
                    RoomRouteKind.UNKNOWN_FORTUNE,
                    RoomRouteKind.UNKNOWN_ABYSS
                )
                chosen.add(unknownPool[rng.nextInt(unknownPool.size)])
            } else {
                chosen.add(knownPool.first { it !in chosen })
            }

            val anchors = listOf(
                worldWidth * 0.24f to worldHeight * 0.20f,
                worldWidth * 0.50f to worldHeight * 0.19f,
                worldWidth * 0.76f to worldHeight * 0.20f
            )
            chosen.forEachIndexed { idx, route ->
                val pPos = findSafePropPos(anchors[idx].first, anchors[idx].second, minPropSpacing = 112f)
                val label = if (route.isUnknown) route.label else "前往·${route.label}"
                val sub = if (nextIsEliteBoss && !route.isUnknown) {
                    "${route.floorSummary} · 末波精英首领"
                } else {
                    route.floorSummary
                }
                val detail = if (route.isUnknown) {
                    route.desc + if (nextIsEliteBoss) "（注意：第 $nextFloor 层末波包含精英首领战）" else ""
                } else {
                    route.desc + if (nextIsEliteBoss) " 本层末波还将迎战精英首领【${bossDisplayName(eliteBossKindForFloor(nextFloor))}】！" else ""
                }
                props.add(
                    InteractiveProp(
                        id = "portal_${idx}_$floor",
                        kind = "portal",
                        label = label,
                        x = pPos.first,
                        y = pPos.second,
                        routeKind = route,
                        subtitle = sub,
                        detailDesc = detail,
                        isBossPortal = false
                    )
                )
            }
        }

        val chestCount = when {
            currentRoomRoute == RoomRouteKind.TREASURE_VAULT -> 3
            currentRoomRoute == RoomRouteKind.ELITE_TRIAL || unknownAbyssBonus -> 2
            else -> 1
        }
        val chestAnchors = listOf(
            worldWidth * 0.36f to worldHeight * 0.46f,
            worldWidth * 0.50f to worldHeight * 0.44f,
            worldWidth * 0.24f to worldHeight * 0.52f
        )
        repeat(chestCount) { idx ->
            val chestId = "chest_${floor}_$idx"
            val isUsed = "chest" in usedPropKinds || chestId in usedPropKinds
            val cPos = findSafePropPos(chestAnchors[idx].first, chestAnchors[idx].second)
            props.add(
                InteractiveProp(
                    id = chestId,
                    kind = "chest",
                    label = if (isUsed) "已开启宝箱" else if (currentRoomRoute == RoomRouteKind.TREASURE_VAULT) "宝库宝箱 ${idx + 1}" else "宝箱",
                    x = cPos.first,
                    y = cPos.second,
                    used = isUsed
                )
            )
        }
        if (currentRoomRoute == RoomRouteKind.TREASURE_VAULT) {
            repeat(5) { idx ->
                val ang = idx * (PI.toFloat() * 2f / 5f)
                pickups.add(
                    PickupItem(
                        nextEntityId++,
                        worldWidth * 0.5f + cos(ang) * 68f,
                        worldHeight * 0.58f + sin(ang) * 42f,
                        PickupKind.GOLD,
                        45 + floor * 10
                    )
                )
            }
            spawnedEvents.add("3座宝库宝箱+金币雨")
        } else if (chestCount == 2) {
            spawnedEvents.add("双倍宝箱奖励")
        }

        val shrineCount = if (currentRoomRoute == RoomRouteKind.MYSTERY_SHRINE) 2 else 1
        repeat(shrineCount) { idx ->
            val shrineId = "shrine_${floor}_$idx"
            val isUsed = "shrine" in usedPropKinds || shrineId in usedPropKinds
            if (!isUsed) {
                val prefX = if (idx == 0) worldWidth * 0.64f else worldWidth * 0.50f
                val prefY = if (idx == 0) worldHeight * 0.44f else worldHeight * 0.58f
                val shrinePos = findSafePropPos(prefX, prefY)
                props.add(
                    InteractiveProp(
                        id = shrineId,
                        kind = "shrine",
                        label = if (shrineCount == 2) "奇遇祭坛 ${idx + 1}" else "奇遇祭坛",
                        x = shrinePos.first,
                        y = shrinePos.second
                    )
                )
            }
        }
        if (shrineCount == 2) {
            repeat(2) { idx ->
                pickups.add(
                    PickupItem(
                        nextEntityId++,
                        worldWidth * (0.44f + idx * 0.12f),
                        worldHeight * 0.52f,
                        PickupKind.SHARD,
                        18 + floor * 4
                    )
                )
            }
            spawnedEvents.add("双重奇遇祭坛+魂晶秘藏")
        }

        val isBossFloor = isEliteBossFloor(floor) || isOverlordFloor(floor)
        val forceWorkshop = currentRoomRoute == RoomRouteKind.WORKSHOP
        if (forceWorkshop || rng.nextFloat() < if (isBossFloor) 0.60f else 0.45f) {
            val anvilPos = findSafePropPos(worldWidth * 0.20f, worldHeight * 0.48f)
            val maxUses = if (savedAnvilMaxUses > 0) savedAnvilMaxUses else if (forceWorkshop) 3 else rng.nextInt(1, 4)
            val remUses = if (savedAnvilMaxUses > 0) savedAnvilRemainingUses.coerceIn(0, maxUses) else maxUses
            props.add(
                InteractiveProp(
                    id = "anvil_$floor",
                    kind = "anvil",
                    label = "星炉锻造台",
                    x = anvilPos.first,
                    y = anvilPos.second,
                    used = remUses <= 0,
                    remainingUses = remUses,
                    maxUses = maxUses
                )
            )
            savedAnvilMaxUses = -1
            savedAnvilRemainingUses = -1
            spawnedEvents.add("星炉锻造台($remUses/${maxUses}次)")
        }
        if (forceWorkshop || rng.nextFloat() < if (isBossFloor) 0.55f else 0.40f) {
            val merchPos = findSafePropPos(worldWidth * 0.80f, worldHeight * 0.48f)
            props.add(InteractiveProp("merchant_$floor", "merchant", "地牢行商", merchPos.first, merchPos.second))
            spawnedEvents.add("地牢行商")
        }
        when {
            mode == GameMode.CAMPAIGN && floor == 8 ->
                showBanner("♛ 恭喜击溃终极首领！前方开启【通关星界传送门】！(已自动存档)")
            nextIsOverlord ->
                showBanner("本层清空！前方开启唯一【终极首领殿堂】巨型传送门！(已自动存档)")
            spawnedEvents.isNotEmpty() ->
                showBanner("本层清空！偶遇 ${spawnedEvents.joinToString(" & ")} (已自动存档)")
            else ->
                showBanner("本层清空！请选择前方分支传送门 (已自动存档)")
        }
    }

    private fun checkWaveProgression() {
        if (enemies.isNotEmpty() || floorCleared) return
        if (!waveCleared) {
            waveCleared = true
            if (wave < totalWaves) {
                spawnWave(wave + 1)
                triggerAutoSave()
                return
            }
            floorCleared = true
            bossTelegraphs.clear()
            score += (500L * floor)
            runShards += ((6 + floor * 3) * difficulty.shardMult).roundToInt()
            spawnFloorClearProps()
            if (floor >= 2 && !awakeningPrompted && weapons.firstOrNull()?.isSignature == true && weapons.first().awakeningBranch == 0) {
                pendingAwakeningOptions = WeaponCatalog.signatureAwakeningOptionsFor(hero.id)
                isPaused = true
                showBanner("★ 专属武装觉醒共鸣！请选择觉醒分支")
            }
            triggerAutoSave()
        }
    }

    private fun finishRun(victory: Boolean) {
        if (runSummary != null) return
        collectAllGroundEquipmentDrops()
        feedback?.onStopAttacking()
        val bonusShards = ((floor * 7 + kills / 3) * meta.shardBonusMult * difficulty.shardMult).toLong() + runShards
        runSummary = RunSummary(
            mode = mode,
            victory = victory,
            floorReached = floor,
            score = score + (if (victory) 5000L else 0L),
            kills = kills.toLong(),
            shardsEarned = bonusShards.coerceAtLeast(8L),
            synthesesPerformed = synthesesCount,
            heroId = hero.id,
            skinId = skinId,
            equipmentObtained = obtainedEquipment.toList(),
            maxCombo = maxCombo,
            weaponSummaries = weapons.map { "[${it.rarityDisplayLabel}] ${it.displayName}" },
            unlockedBookNames = unlockedBookNamesInRun.toList(),
            difficultyLabel = difficulty.label
        )
    }

    private fun addImpactShake(shake: Float, kickX: Float = 0f, kickY: Float = 0f) {
        screenShake = max(screenShake, shake)
        camKickX = (camKickX + kickX).coerceIn(-18f, 18f)
        camKickY = (camKickY + kickY).coerceIn(-18f, 18f)
    }

    private fun triggerScreenFlash(colorHex: Int, alpha: Float) {
        screenFlashColorHex = colorHex
        screenFlashAlpha = max(screenFlashAlpha, alpha)
    }

    private fun spawnBurst(x: Float, y: Float, colorHex: Int, count: Int) {
        if (particles.size > 115) return
        val cappedCount = count.coerceAtMost((120 - particles.size).coerceAtLeast(0))
        repeat(cappedCount) {
            val a = rng.nextFloat() * (PI.toFloat() * 2f)
            val spd = 90f + rng.nextFloat() * 260f
            val life = 0.22f + rng.nextFloat() * 0.24f
            particles.add(
                ParticleFx(
                    x = x, y = y,
                    vx = cos(a) * spd, vy = sin(a) * spd,
                    size = 4f + rng.nextFloat() * 4.5f,
                    colorHex = colorHex,
                    life = life,
                    maxLife = life,
                    isStreak = true,
                    drag = 4.2f
                )
            )
        }
    }

    private fun spawnDirectionalSparks(x: Float, y: Float, dirAngle: Float, colorHex: Int, count: Int, baseSpeed: Float) {
        if (particles.size > 120) return
        val cappedCount = count.coerceAtMost((125 - particles.size).coerceAtLeast(0))
        repeat(cappedCount) {
            val spread = (rng.nextFloat() - 0.5f) * 1.15f
            val a = dirAngle + spread
            val spd = baseSpeed * (0.55f + rng.nextFloat() * 0.85f)
            val life = 0.16f + rng.nextFloat() * 0.20f
            particles.add(
                ParticleFx(
                    x = x, y = y,
                    vx = cos(a) * spd, vy = sin(a) * spd,
                    size = 3.5f + rng.nextFloat() * 4f,
                    colorHex = colorHex,
                    life = life,
                    maxLife = life,
                    isStreak = true,
                    drag = 5.5f
                )
            )
        }
    }

    private fun collidesObstacle(x: Float, y: Float, r: Float): Boolean {
        for (o in obstacles) {
            val closestX = x.coerceIn(o.x, o.x + o.w)
            val closestY = y.coerceIn(o.y, o.y + o.h)
            if (hypot(x - closestX, y - closestY) < r) return true
        }
        return false
    }

    private fun findNearestEnemy(x: Float, y: Float, maxRange: Float): EnemyEntity? {
        var best: EnemyEntity? = null
        var bestDist = maxRange
        for (e in enemies) {
            if (e.hp <= 0) continue
            val d = hypot(e.x - x, e.y - y)
            if (d < bestDist) {
                bestDist = d
                best = e
            }
        }
        return best
    }

    fun findNearbySkillBookDrop(): GroundSkillBookDrop? =
        groundSkillBooks.minByOrNull { hypot(it.x - playerX, it.y - playerY) }
            ?.takeIf { hypot(it.x - playerX, it.y - playerY) < 86f }

    fun findNearbyWeaponDrop(): GroundWeaponDrop? =
        groundDrops.minByOrNull { hypot(it.x - playerX, it.y - playerY) }
            ?.takeIf { hypot(it.x - playerX, it.y - playerY) < 78f }

    fun findNearbyProp(): InteractiveProp? =
        props.filter { (!it.used || it.kind == "anvil") && hypot(it.x - playerX, it.y - playerY) < (if (it.isBossPortal) 128f else 98f) }
            .minByOrNull { hypot(it.x - playerX, it.y - playerY) }

    private fun isSkillActiveById(skillId: String): Boolean =
        (equippedSkill1.id == skillId && skillActiveTimer > 0f) ||
            (equippedSkill2.id == skillId && skill2ActiveTimer > 0f)

    private fun isOverdriveSkillActive(): Boolean =
        isSkillActiveById("sk_bullet_storm") ||
            isSkillActiveById("sk_lumina_drone_array") ||
            isSkillActiveById("sk_lumina_supernova_strike")

    private fun isVampiricSkillActive(): Boolean =
        isSkillActiveById("sk_crimson_aegis") ||
            isSkillActiveById("sk_blood_moon") ||
            isSkillActiveById("sk_lilith_crimson_thorns") ||
            isSkillActiveById("sk_lilith_eternal_requiem") ||
            isSkillActiveById("sk_lilith_blood_pact")

    fun hasOffenseResonance(): Boolean = ownedRelics.count { it.category == "攻击" } >= 3
    fun hasDefenseResonance(): Boolean = ownedRelics.count { it.category == "生存" } >= 3
    fun hasMobilityResonance(): Boolean = ownedRelics.count { it.category == "机动" } >= 3
    fun hasElementalResonance(): Boolean = ownedRelics.count { it.category == "元素" } >= 3

    fun computeActiveResonances(): List<ActiveResonanceInfo> {
        val counts = ownedRelics.groupingBy { it.category }.eachCount()
        val list = mutableListOf<ActiveResonanceInfo>()
        counts["攻击"]?.takeIf { it >= 3 }?.let {
            list.add(ActiveResonanceInfo("攻击", "锋刃共鸣", "暴击伤害+25%，暴击溅射30%伤害", it, 0xFFFF2E63.toInt()))
        }
        counts["生存"]?.takeIf { it >= 3 }?.let {
            list.add(ActiveResonanceInfo("生存", "铁壁共鸣", "护盾回复+50%，受击减伤15%", it, 0xFF38BDF8.toInt()))
        }
        counts["机动"]?.takeIf { it >= 3 }?.let {
            list.add(ActiveResonanceInfo("机动", "幻影共鸣", "闪避原地留下延时爆裂清弹幻影", it, 0xFF2DD4BF.toInt()))
        }
        counts["元素"]?.takeIf { it >= 3 }?.let {
            list.add(ActiveResonanceInfo("元素", "元素共鸣", "元素反应伤害+35%，每次触发回蓝6", it, 0xFFC084FC.toInt()))
        }
        return list
    }

    private fun totalAtkMultiplier(): Float {
        val bloodMoon4pc = if ("blood_moon" in meta.activeSetFourPieceIds && hp < maxHp * 0.5f) 1.20f else 1f
        val lowHpBerserk = if (relicLowHpBerserkBonus > 0f && hp < maxHp * 0.45f) 1f + relicLowHpBerserkBonus else 1f
        val shieldOver = if (relicShieldOverchargeBonus > 0f && shield >= maxShield) 1f + relicShieldOverchargeBonus else 1f
        val skBuff = 1f + if (skillAtkBuffTimer > 0f) skillAtkBuffPct else 0f
        return meta.atkMultiplier * (1f + relicAtkBonus) * bloodMoon4pc * lowHpBerserk * shieldOver * skBuff
    }

    /** Uncapped critical rate supporting >100% overflow conversion into Overcrit damage & tiers. */
    private fun totalCritRateFor(affixes: List<WeaponAffix>): Float {
        val lilithBloodAwake = if (activeWeapon.isSignature && activeWeapon.template.signatureHeroId == "lilith" && activeWeapon.awakeningBranch == 2) 0.12f else 0f
        val pdBonus = if (perfectDodgeBuffTimer > 0f) 0.25f else 0f
        val furyBonus = if (WeaponAffix.FURY in affixes) 0.10f else 0f
        val skBuff = if (skillCritBuffTimer > 0f) skillCritBuffPct else 0f
        return (hero.baseCritRate + meta.bonusCritRate + relicCritBonus + furyBonus + activeWeapon.stageCritRateBonus + lilithBloodAwake + pdBonus + skBuff).coerceAtLeast(0f)
    }

    /** Returns Triple(isCrit, finalDamageMult, overcritTier). Fixed double-count & halved v1.5.0 overflow. */
    fun resolveCritRoll(rawCritRate: Float, baseCritMult: Float, forceCrit: Boolean = false): Triple<Boolean, Float, Int> {
        val clamped = rawCritRate.coerceAtLeast(0f)
        if (clamped <= 1f) {
            val crit = forceCrit || rng.nextFloat() < clamped
            return Triple(crit, if (crit) baseCritMult else 1f, 0)
        }
        val overflow = clamped - 1f
        val guaranteedBonus = overflow * (0.75f + meta.critOverflowConvertBonus)
        val whole = overflow.toInt()
        val frac = overflow - whole
        val overcritTier = whole + if (rng.nextFloat() < frac) 1 else 0
        val finalMult = baseCritMult + guaranteedBonus + overcritTier * 0.22f
        return Triple(true, finalMult, overcritTier)
    }

    private fun baseCritDamageMult(): Float {
        val offRes = if (hasOffenseResonance()) 0.25f else 0f
        val affixBonus = if (floorAffix == FloorAffix.GLASS_CANNON) 0.40f else 0f
        val iceyaArmorAwake = if (activeWeapon.isSignature && activeWeapon.template.signatureHeroId == "iceya" && activeWeapon.awakeningBranch == 2) 0.35f else 0f
        val critSurgeBonus = if (WeaponAffix.CRIT_SURGE in activeWeapon.affixes) 0.28f else 0f
        val skBuff = if (skillCritDmgBuffTimer > 0f) skillCritDmgBuffPct else 0f
        return BASE_CRIT_DAMAGE_MULT + meta.bonusCritDamage + relicCritDmgBonus + offRes + affixBonus + iceyaArmorAwake + critSurgeBonus + skBuff
    }

    private fun totalCritDamageMult(): Float {
        val overflowSteady = (totalCritRateFor(activeWeapon.affixes) - 1f).coerceAtLeast(0f) * (0.75f + meta.critOverflowConvertBonus)
        return baseCritDamageMult() + overflowSteady
    }

    internal fun skillCritDmgMultiplierInternal(): Float =
        (1f + (meta.bonusCritDamage + relicCritDmgBonus) * 0.55f + (if (skillCritDmgBuffTimer > 0f) skillCritDmgBuffPct else 0f)) *
            (1f + meta.bonusSkillDamagePct + relicSkillDmgBonus)

    private fun showBanner(msg: String) {
        bannerMessage = msg
        bannerTimer = 2.4f
    }

    // Internal bridges for modular SkillExecutor
    internal fun totalAtkMultiplierInternal(): Float = totalAtkMultiplier()
    internal fun damageEnemiesInRadiusInternal(cx: Float, cy: Float, radius: Float, dmg: Int, colorHex: Int, crit: Boolean) =
        damageEnemiesInRadius(cx, cy, radius, dmg, colorHex, crit)
    internal fun applyDamageToEnemyInternal(
        enemy: EnemyEntity,
        dmg: Int,
        isCrit: Boolean,
        frost: Boolean,
        ignite: Boolean,
        vampiric: Boolean,
        hitAngle: Float = playerAimAngle,
        knockForce: Float = 160f,
        accentColorHex: Int = 0xFFFFB830.toInt()
    ) = applyDamageToEnemy(enemy, dmg, isCrit, frost, ignite, vampiric, hitAngle, knockForce, accentColorHex)
    internal fun spawnBurstInternal(x: Float, y: Float, colorHex: Int, count: Int) = spawnBurst(x, y, colorHex, count)
    internal fun spawnSkillCastVfxInternal(
        x: Float,
        y: Float,
        maxRadius: Float,
        primaryHex: Int,
        secondaryHex: Int,
        theme: SkillFxTheme,
        isUltimate: Boolean,
        skillName: String
    ) {
        val dur = if (isUltimate) 0.92f else 0.56f
        skillCastRings.add(
            SkillCastRingFx(x, y, maxRadius, primaryHex, secondaryHex, theme, isUltimate, dur, dur)
        )
        skillCastRings.add(
            SkillCastRingFx(x, y, maxRadius * 0.72f, secondaryHex, primaryHex, theme, isUltimate, dur * 0.75f, dur * 0.75f)
        )
        spawnBurst(x, y, primaryHex, if (isUltimate) 42 else 22)
        spawnBurst(x, y, secondaryHex, if (isUltimate) 24 else 12)
        triggerScreenFlash(primaryHex, if (isUltimate) 0.32f else 0.16f)
        if (isUltimate) {
            ultimateCutIn = UltimateCutInFx(skillName, primaryHex, theme, 0.95f, 0.95f)
        }
    }
    internal fun addImpactShakeInternal(shake: Float, kickX: Float = 0f, kickY: Float = 0f) = addImpactShake(shake, kickX, kickY)
    internal fun triggerScreenFlashInternal(colorHex: Int, alpha: Float) = triggerScreenFlash(colorHex, alpha)
    internal fun showBannerInternal(msg: String) = showBanner(msg)
    internal fun collidesObstacleInternal(x: Float, y: Float, r: Float): Boolean = collidesObstacle(x, y, r)
    internal fun applySkillBuffsInternal(
        atkDur: Float = 0f, atkPct: Float = 0f,
        critDur: Float = 0f, critPct: Float = 0f,
        critDmgDur: Float = 0f, critDmgPct: Float = 0f,
        fireRateDur: Float = 0f, fireRatePct: Float = 0f,
        moveDur: Float = 0f, movePct: Float = 0f,
        drDur: Float = 0f, drPct: Float = 0f,
        triElemDur: Float = 0f,
        zeroManaDur: Float = 0f,
        reflectDur: Float = 0f, reflectDmg: Int = 0
    ) {
        if (atkDur > 0f) { skillAtkBuffTimer = max(skillAtkBuffTimer, atkDur); skillAtkBuffPct = max(skillAtkBuffPct, atkPct) }
        if (critDur > 0f) { skillCritBuffTimer = max(skillCritBuffTimer, critDur); skillCritBuffPct = max(skillCritBuffPct, critPct) }
        if (critDmgDur > 0f) { skillCritDmgBuffTimer = max(skillCritDmgBuffTimer, critDmgDur); skillCritDmgBuffPct = max(skillCritDmgBuffPct, critDmgPct) }
        if (fireRateDur > 0f) { skillFireRateBuffTimer = max(skillFireRateBuffTimer, fireRateDur); skillFireRateBuffPct = max(skillFireRateBuffPct, fireRatePct) }
        if (moveDur > 0f) { skillMoveSpeedBuffTimer = max(skillMoveSpeedBuffTimer, moveDur); skillMoveSpeedBuffPct = max(skillMoveSpeedBuffPct, movePct) }
        if (drDur > 0f) { skillDamageReduceTimer = max(skillDamageReduceTimer, drDur); skillDamageReducePct = max(skillDamageReducePct, drPct) }
        if (triElemDur > 0f) skillTriElementTimer = max(skillTriElementTimer, triElemDur)
        if (zeroManaDur > 0f) skillZeroManaTimer = max(skillZeroManaTimer, zeroManaDur)
        if (reflectDur > 0f) { skillReflectBurstTimer = max(skillReflectBurstTimer, reflectDur); skillReflectBurstDmg = max(skillReflectBurstDmg, reflectDmg) }
    }
    internal fun restoreManaInternal(amount: Int): Int {
        val before = energy
        energy = min(maxEnergy, energy + amount.coerceAtLeast(0))
        return energy - before
    }
    internal fun reduceOtherSkillCooldownInternal(isSlot2: Boolean, seconds: Float) {
        if (isSlot2) {
            skillCooldown = (skillCooldown - seconds).coerceAtLeast(0f)
        } else {
            skill2Cooldown = (skill2Cooldown - seconds).coerceAtLeast(0f)
        }
    }
    internal fun resetDashCooldownInternal() {
        dashCooldown = 0f
    }
    internal fun applyEnemyVulnerabilityInternal(radius: Float, pct: Float, duration: Float): Int {
        var count = 0
        for (e in enemies) {
            if (e.hp <= 0) continue
            if (radius == Float.MAX_VALUE || hypot(e.x - playerX, e.y - playerY) <= radius) {
                e.vulnerableTimer = max(e.vulnerableTimer, duration)
                e.vulnerablePct = max(e.vulnerablePct, pct)
                count++
            }
        }
        return count
    }
    internal fun applyEnemySlowRadiusInternal(radius: Float, duration: Float) {
        for (e in enemies) {
            if (e.hp <= 0) continue
            if (hypot(e.x - playerX, e.y - playerY) <= radius) {
                e.slowTimer = max(e.slowTimer, duration)
            }
        }
    }
    internal fun applyEnemyBurnAllInternal(duration: Float) {
        for (e in enemies) {
            if (e.hp <= 0) continue
            e.burnTimer = max(e.burnTimer, duration)
            e.burnTickTimer = 0.35f
        }
    }
    internal fun applyExecuteDamageInRadiusInternal(
        cx: Float, cy: Float, radius: Float, dmg: Int, thresholdPct: Float, bonusPct: Float, colorHex: Int
    ) {
        for (e in enemies.toList()) {
            if (e.hp <= 0) continue
            if (hypot(e.x - cx, e.y - cy) <= radius + e.radius) {
                val mult = if (e.hp < e.maxHp * thresholdPct) 1f + bonusPct else 1f
                applyDamageToEnemy(e, (dmg * mult).toInt(), isCrit = true, frost = false, ignite = false, vampiric = false, hitAngle = atan2(e.y - cy, e.x - cx), knockForce = 260f, accentColorHex = colorHex)
            }
        }
    }

    internal fun hasLineOfSight(x1: Float, y1: Float, x2: Float, y2: Float): Boolean {
        val steps = 12
        for (i in 1 until steps) {
            val t = i.toFloat() / steps.toFloat()
            val sx = x1 + (x2 - x1) * t
            val sy = y1 + (y2 - y1) * t
            if (obstacles.any { o -> sx in o.x..(o.x + o.w) && sy in o.y..(o.y + o.h) }) {
                return false
            }
        }
        return true
    }

    private fun moveEnemyWithAvoidance(e: EnemyEntity, vx: Float, vy: Float, dt: Float, isCharging: Boolean): Boolean {
        val minX = wallThickness + e.radius
        val maxX = worldWidth - wallThickness - e.radius
        val minY = wallThickness + e.radius
        val maxY = worldHeight - wallThickness - e.radius
        val rCheck = e.radius * 0.8f
        val targetNx = (e.x + vx * dt).coerceIn(minX, maxX)
        val targetNy = (e.y + vy * dt).coerceIn(minY, maxY)

        if (isCharging) {
            var hit = false
            if (!collidesObstacle(targetNx, e.y, rCheck)) e.x = targetNx else hit = true
            if (!collidesObstacle(e.x, targetNy, rCheck)) e.y = targetNy else hit = true
            return hit
        }

        val movedFull = !collidesObstacle(targetNx, targetNy, rCheck)
        if (movedFull) {
            e.x = targetNx
            e.y = targetNy
        } else {
            val mag = hypot(vx, vy)
            var steered = false
            if (mag > 8f) {
                val baseAng = atan2(vy, vx)
                val s = if (e.navSign >= 0f) 1f else -1f
                val offsets = floatArrayOf(0.61f * s, -0.61f * s, 1.22f * s, -1.22f * s, 1.83f * s, -1.83f * s, 2.44f * s, -2.44f * s)
                for (da in offsets) {
                    val sx = (e.x + cos(baseAng + da) * mag * dt).coerceIn(minX, maxX)
                    val sy = (e.y + sin(baseAng + da) * mag * dt).coerceIn(minY, maxY)
                    if (!collidesObstacle(sx, sy, rCheck)) {
                        e.x = sx
                        e.y = sy
                        steered = true
                        break
                    }
                }
            }
            if (!steered) {
                if (!collidesObstacle(targetNx, e.y, rCheck)) e.x = targetNx
                if (!collidesObstacle(e.x, targetNy, rCheck)) e.y = targetNy
            }
        }

        // Anti-stuck detector: flip lateral bypass sign if trapped against geometry while trying to move
        if (hypot(vx, vy) > 16f) {
            e.stuckTimer += dt
            if (e.stuckTimer >= 0.40f) {
                if (hypot(e.x - e.lastNavX, e.y - e.lastNavY) < 6f) {
                    e.navSign = -e.navSign
                    e.strafeSign = -e.strafeSign
                }
                e.stuckTimer = 0f
                e.lastNavX = e.x
                e.lastNavY = e.y
            }
        }
        return false
    }

    fun snapshotHud(currentFps: Int): HudSnapshot {
        val boss = enemies.firstOrNull { it.isBoss && it.hp > 0 }
        val anvilProp = props.firstOrNull { it.kind == "anvil" }
        val bookDrop = findNearbySkillBookDrop()
        val drop = findNearbyWeaponDrop()
        val prop = findNearbyProp()
        val prompt = when {
            bookDrop != null -> "研习《${bookDrop.skill.name}》"
            drop != null -> "拾取 ${drop.weapon.template.name}"
            prop != null -> when (prop.kind) {
                "anvil" -> if (prop.maxUses > 0 && prop.remainingUses <= 0) "星炉炉火已熄灭" else if (prop.maxUses > 0) "使用 星炉锻造台 (剩${prop.remainingUses}/${prop.maxUses}次)" else "使用 星炉锻造台"
                "merchant" -> "访问 地牢行商"
                else -> prop.label
            }
            else -> null
        }
        return HudSnapshot(
            hp = hp,
            maxHp = maxHp,
            shield = shield,
            maxShield = maxShield,
            energy = energy,
            maxEnergy = maxEnergy,
            floor = floor,
            wave = wave,
            totalWaves = totalWaves,
            biomeName = biome.name,
            kills = kills,
            gold = gold,
            runShards = runShards,
            comboCount = comboCount,
            comboTimerRatio = (comboTimer / COMBO_DURATION).coerceIn(0f, 1f),
            weapons = weapons.toList(),
            activeWeaponIndex = activeWeaponIndex,
            maxBagSlots = maxBagSlots,
            permanentBagSlots = permanentBagSlots,
            tempBagSlots = tempBagSlots,
            isOverlordRelicChoice = isOverlordRelicChoice,
            reviveWardCharges = relicReviveWardCharges,
            skillCooldownRemaining = skillCooldown,
            skillCooldownTotal = (equippedSkill1.cooldown * meta.skillCdrMult * (1f - relicCdrBonus).coerceAtLeast(0.40f) * petCdrMult()),
            skill2CooldownRemaining = skill2Cooldown,
            skill2CooldownTotal = (equippedSkill2.cooldown * meta.skillCdrMult * (1f - relicCdrBonus).coerceAtLeast(0.40f) * petCdrMult()),
            dashCooldownRemaining = dashCooldown,
            dashCooldownTotal = (4.2f * (1f - relicDashCdrBonus - meta.bonusDashCdr).coerceAtLeast(0.45f)),
            bossName = if (boss != null) bossDisplayName(boss.kind) else null,
            bossTier = boss?.bossTier ?: BossTier.NONE,
            bossHp = (boss?.hp ?: 0).coerceAtLeast(0),
            bossMaxHp = (boss?.maxHp ?: 1).coerceAtLeast(1),
            bossPhase = boss?.bossPhase ?: 1,
            bossShieldHp = (boss?.shieldHp ?: 0).coerceAtLeast(0),
            bossMaxShieldHp = (boss?.maxShieldHp ?: 1).coerceAtLeast(1),
            bossInvulnerable = (boss?.invulnTimer ?: 0f) > 0f,
            chargeRatio = chargeRatio,
            nearbyPrompt = prompt,
            nearbyWeaponDrop = drop,
            nearbySkillBookDrop = bookDrop,
            nearbyPortal = if (bookDrop == null && drop == null && prop?.kind == "portal") prop else null,
            pendingNextRoute = pendingSelectedRoute,
            activeEvent = activeEvent,
            relicChoices = relicChoices,
            relicsOwned = ownedRelics.toList(),
            bannerMessage = bannerMessage,
            isPaused = isPaused,
            runSummary = runSummary,
            fps = currentFps,
            hero = hero,
            teammateCount = remoteTeammates.size,
            equippedSkill1 = equippedSkill1,
            equippedSkill2 = equippedSkill2,
            pendingSkillBook = pendingSkillBook,
            merchantOffers = merchantOffers.toList(),
            merchantRefreshCost = merchantRefreshCost,
            atkMultiplier = totalAtkMultiplier(),
            critRate = totalCritRateFor(activeWeapon.affixes),
            critDamageMult = totalCritDamageMult(),
            fireRateMult = meta.fireRateMult * (1f + relicFireRateBonus + (if (skillFireRateBuffTimer > 0f) skillFireRateBuffPct else 0f) + if (floorAffix == FloorAffix.OVERCLOCK_ARENA) 0.20f else 0f),
            moveSpeedMult = meta.moveSpeedMult * (1f + relicMoveSpeedBonus + (if (skillMoveSpeedBuffTimer > 0f) skillMoveSpeedBuffPct else 0f) + if (astralSetBuffTimer > 0f) 0.15f else 0f),
            skillCdrReduction = (1f - meta.skillCdrMult * (1f - relicCdrBonus).coerceAtLeast(0.4f) * petCdrMult())
                .coerceIn(0f, 0.70f),
            critOverflowPct = (totalCritRateFor(activeWeapon.affixes) - 1f).coerceAtLeast(0f) * 100f,
            critOverflowCritDmgBonus = (totalCritRateFor(activeWeapon.affixes) - 1f).coerceAtLeast(0f) * (0.75f + meta.critOverflowConvertBonus) * 100f,
            forgeMasteryStepBonus = meta.forgeMasteryStepBonus,
            petSpec = pet.spec,
            petLevel = pet.level,
            petSkinId = pet.skinId,
            merchantRefreshRemaining = (MAX_MERCHANT_REFRESHES - merchantRefreshCount).coerceAtLeast(0),
            anvilUsesRemaining = (anvilProp?.remainingUses ?: 0).coerceAtLeast(0),
            anvilUsesMax = (anvilProp?.maxUses ?: 0).coerceAtLeast(0),
            merchantVariant = merchantVariant,
            activeBuffTimers = buildList {
                if (perfectDodgeBuffTimer > 0f) add(ActiveBuffIndicator("pd", "极限闪避", perfectDodgeBuffTimer, 2.5f, 0xFF67E8F9.toInt()))
                if (astralSetBuffTimer > 0f) add(ActiveBuffIndicator("astral", "星界疾行", astralSetBuffTimer, 3.0f, 0xFFFFB830.toInt()))
                if (skillActiveTimer > 0f) add(ActiveBuffIndicator("sk1", equippedSkill1.name, skillActiveTimer, 5.5f, equippedSkill1.accentColor.toArgb()))
                if (skill2ActiveTimer > 0f) add(ActiveBuffIndicator("sk2", equippedSkill2.name, skill2ActiveTimer, 5.0f, equippedSkill2.accentColor.toArgb()))
                if (boostHazardTimer > 0f) add(ActiveBuffIndicator("boost", "加速场", boostHazardTimer, 0.35f, 0xFF34D399.toInt()))
                if (frostHazardSlowTimer > 0f) add(ActiveBuffIndicator("frost", "霜冻减速", frostHazardSlowTimer, 0.25f, 0xFF38BDF8.toInt()))
                if (skillAtkBuffTimer > 0f) add(ActiveBuffIndicator("sk_atk", "攻击+${(skillAtkBuffPct * 100).toInt()}%", skillAtkBuffTimer, 8.0f, 0xFFFF7A45.toInt()))
                if (skillCritBuffTimer > 0f) add(ActiveBuffIndicator("sk_crit", "暴击+${(skillCritBuffPct * 100).toInt()}%", skillCritBuffTimer, 7.5f, 0xFFFFB830.toInt()))
                if (skillFireRateBuffTimer > 0f) add(ActiveBuffIndicator("sk_fr", "攻速+${(skillFireRateBuffPct * 100).toInt()}%", skillFireRateBuffTimer, 7.5f, 0xFF00F0FF.toInt()))
                if (skillDamageReduceTimer > 0f) add(ActiveBuffIndicator("sk_dr", "减伤+${(skillDamageReducePct * 100).toInt()}%", skillDamageReduceTimer, 8.0f, 0xFF2EE59D.toInt()))
                if (skillTriElementTimer > 0f) add(ActiveBuffIndicator("sk_tri", "三元附魔", skillTriElementTimer, 8.0f, 0xFFC084FC.toInt()))
                if (skillZeroManaTimer > 0f) add(ActiveBuffIndicator("sk_zm", "零蓝耗", skillZeroManaTimer, 7.5f, 0xFF38BDF8.toInt()))
            },
            currentRoomRoute = currentRoomRoute,
            floorAffix = floorAffix,
            difficulty = difficulty,
            maxCombo = maxCombo,
            pendingAwakeningOptions = pendingAwakeningOptions,
            relicRerollCost = relicRerollCost,
            relicRerollAvailable = !relicRerollUsed,
            activeResonances = computeActiveResonances(),
            activeSetSummaries = meta.activeSetSummaries
        )
    }

    companion object {
        const val COMBO_DURATION = 2.8f
        const val MAX_MERCHANT_REFRESHES = 3
        const val BASE_CRIT_DAMAGE_MULT = 1.72f
    }
}
