package com.example.game.engine

import androidx.compose.ui.graphics.toArgb
import com.example.data.SavedRunState
import com.example.data.SavedWeaponRecord
import com.example.game.audio.CombatFeedbackListener
import com.example.game.catalog.BiomeTheme
import com.example.game.catalog.EventAndAchievementCatalog
import com.example.game.catalog.EventOption
import com.example.game.catalog.EventOutcomeType
import com.example.game.catalog.HeroCatalog
import com.example.game.catalog.HeroSpec
import com.example.game.catalog.PetAbilityType
import com.example.game.catalog.PetSpec
import com.example.game.catalog.RelicEffectType
import com.example.game.catalog.RoguelikeRelic
import com.example.game.catalog.SpireRandomEvent
import com.example.game.catalog.WeaponAffix
import com.example.game.catalog.WeaponCatalog
import com.example.game.catalog.WeaponInstance
import com.example.game.catalog.WeaponType
import com.example.game.render.EnemyKind
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Frame-rate-independent 2D pixel roguelike combat engine designed for native 120Hz-240Hz+
 * with procedural multi-layout arenas, 11 distinct monster AIs, 20 balanced buffs,
 * expandable weapon backpack, mid-run auto-save/restore, and visceral combat feedback.
 */
class RoguelikeEngine(
    val hero: HeroSpec,
    val skinId: String,
    val petSpec: PetSpec,
    val mode: GameMode,
    val meta: MetaBonuses,
    val seed: Long = System.currentTimeMillis(),
    private val feedback: CombatFeedbackListener? = null,
    savedState: SavedRunState? = null,
    private val onAutoSave: ((SavedRunState) -> Unit)? = null
) {
    var worldWidth = 1520f
    var worldHeight = 960f
    val wallThickness = 56f

    val maxBagSlots: Int = meta.maxBagSlots.coerceIn(3, 8)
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
    var energy = hero.baseEnergy
    var maxEnergy = hero.baseEnergy
    var invulnTimer = 0f
    var shieldRegenDelay = 0f
    var shieldRegenCarry = 0f
    var energyRegenCarry = 0f
    var fireCooldown = 0f
    var skillCooldown = 0f
    var skillActiveTimer = 0f
    var dashCooldown = 0f
    var dashActiveTimer = 0f
    var dashDirX = 1f
    var dashDirY = 0f

    // Weapon swing, action pose & recoil juice
    var playerActionState = PlayerActionState.IDLE
    var attackPoseTimer = 0f
    var weaponSwapAnimTimer = 0f
    var moveMagnitude = 0f
    var weaponRecoil = 0f
    var swingFlip = false
    var meleeSwingTimer = 0f
    private var footstepTimer = 0f
    private var afterimageTimer = 0f

    // Input state (written by dual joysticks)
    var moveInputX = 0f
    var moveInputY = 0f
    var aimInputX = 0f
    var aimInputY = 0f
    var isFiringInput = false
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
    private var attackShotsCounter = 0
    private var lavaTickTimer = 0f
    private var frostHazardSlowTimer = 0f
    private var boostHazardTimer = 0f
    var cursedEnemyEnrage = false

    // Progression & inventory
    var floor = 1
    var wave = 1
    var totalWaves = 2
    var biomeOffset: Int = if (mode == GameMode.ENDLESS) (seed.toInt() and 0x7FFF) % EventAndAchievementCatalog.biomes.size else 0
    var mapLayout: MapLayoutKind = MapLayoutKind.FOUR_PILLARS
    var biome: BiomeTheme = EventAndAchievementCatalog.biomeForFloor(1, biomeOffset)
    var score = 0L
    var kills = 0
    var gold = 0
    var runShards = 0
    var synthesesCount = 0
    var comboCount = 0
    var comboTimer = 0f
    val weapons = mutableListOf(
        WeaponCatalog.createStartingWeapon(hero.startingWeaponId),
        WeaponCatalog.createStartingWeapon(secondaryStarterWeaponId(hero.id))
    )
    var activeWeaponIndex = 0
    val ownedRelics = mutableListOf<RoguelikeRelic>()

    // World entities
    val obstacles = mutableListOf<ObstacleRect>()
    val hazardZones = mutableListOf<FloorHazardZone>()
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
    val pickups = mutableListOf<PickupItem>()
    val groundDrops = mutableListOf<GroundWeaponDrop>()
    val props = mutableListOf<InteractiveProp>()
    val remoteTeammates = mutableListOf<RemoteTeammateRender>()
    private val teammateFireTimers = HashMap<String, Float>()

    val pet = PetRuntime(petSpec, playerX - 42f, playerY + 28f)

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
        if (petSpec.abilityType == PetAbilityType.SHADOW_CLAW) relicCritBonus += 0.06f
        if (petSpec.abilityType == PetAbilityType.CRIMSON_BREATH) relicAtkBonus += 0.09f
        if (savedState != null) {
            restoreFromSave(savedState)
        } else {
            setupFloor(1)
        }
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
        else -> "wpn_crimson_pistols"
    }

    fun swapWeapon() {
        if (weapons.size > 1) {
            activeWeaponIndex = (activeWeaponIndex + 1) % weapons.size
            triggerWeaponSwapFeedback()
            showBanner("切换武器 · ${activeWeapon.displayName}")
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

    fun dropWeaponFromBag(index: Int): Boolean {
        if (weapons.size <= 1 || index !in weapons.indices) return false
        val dropped = weapons.removeAt(index)
        activeWeaponIndex = activeWeaponIndex.coerceIn(0, weapons.lastIndex)
        groundDrops.add(GroundWeaponDrop(nextEntityId++, playerX + 26f, playerY + 26f, dropped))
        showBanner("已丢弃 · ${dropped.displayName}")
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
        savedAtMillis = System.currentTimeMillis()
    )

    fun triggerAutoSave() {
        if (runSummary != null || hp <= 0) return
        onAutoSave?.invoke(exportSaveState())
    }

    private fun restoreFromSave(s: SavedRunState) {
        biomeOffset = s.biomeOffset
        floor = s.floor.coerceAtLeast(1)
        totalWaves = s.totalWaves.coerceAtLeast(2)
        score = s.score
        kills = s.kills
        gold = s.gold
        runShards = s.runShards
        synthesesCount = s.synthesesCount
        cursedEnemyEnrage = s.cursedEnemyEnrage

        // Restore all collected buffs without duplicating max-HP instant heals
        ownedRelics.clear()
        for (rid in s.ownedRelicIds) {
            val rel = EventAndAchievementCatalog.relicById(rid) ?: continue
            ownedRelics.add(rel)
            applyRelicModifier(rel, grantInstantHeal = false)
        }

        // Restore exact vitals & weapons bag
        maxHp = s.maxHp.coerceAtLeast(hero.baseHp)
        hp = s.hp.coerceIn(1, maxHp)
        maxShield = s.maxShield.coerceAtLeast(hero.baseShield)
        shield = s.shield.coerceIn(0, maxShield)
        maxEnergy = s.maxEnergy.coerceAtLeast(hero.baseEnergy)
        energy = s.energy.coerceIn(0, maxEnergy)

        weapons.clear()
        weapons.addAll(s.weapons.map { it.toWeaponInstance() })
        if (weapons.isEmpty()) {
            weapons.add(WeaponCatalog.createStartingWeapon(hero.startingWeaponId))
        }
        activeWeaponIndex = s.activeWeaponIndex.coerceIn(0, weapons.lastIndex)

        // Rebuild exact floor layout & state
        val forcedLayout = MapLayoutKind.entries.getOrNull(s.mapLayoutIndex) ?: MapLayoutKind.FOUR_PILLARS
        setupFloor(
            targetFloor = floor,
            forcedLayout = forcedLayout,
            resumeWave = s.wave.coerceIn(1, totalWaves),
            resumeCleared = s.floorCleared
        )
        if (s.relicChoiceIds.isNotEmpty()) {
            relicChoices = s.relicChoiceIds.mapNotNull { EventAndAchievementCatalog.relicById(it) }
            if (relicChoices.isNotEmpty()) isPaused = true
        }
        showBanner("已读取存档 · 第 $floor 层 · ${biome.name}")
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
        val len = hypot(moveInputX, moveInputY)
        if (len > 0.1f) {
            dashDirX = moveInputX / len
            dashDirY = moveInputY / len
        } else {
            dashDirX = cos(playerAimAngle)
            dashDirY = sin(playerAimAngle)
        }
        dashActiveTimer = 0.18f
        dashCooldown = (1.6f * (1f - relicDashCdrBonus).coerceAtLeast(0.45f))
        invulnTimer = max(invulnTimer, 0.28f + relicDashCdrBonus * 0.18f)
        spawnBurst(playerX, playerY, HeroCatalog.skinById(skinId).palette.glow, 10)
    }

    fun triggerSkill() {
        if (skillCooldown > 0f || isPaused || runSummary != null) return
        val effectiveCd = hero.skillCooldown * meta.skillCdrMult * (1f - relicCdrBonus).coerceAtLeast(0.4f)
        skillCooldown = effectiveCd
        attackPoseTimer = 0.34f
        playerActionState = PlayerActionState.ATTACK
        val glow = HeroCatalog.skinById(skinId).palette.glow

        when (hero.id) {
            "iceya" -> {
                skillActiveTimer = 0.45f
                invulnTimer = max(invulnTimer, 0.65f)
                dashDirX = cos(playerAimAngle)
                dashDirY = sin(playerAimAngle)
                dashActiveTimer = 0.24f
                val dmg = (68 * totalAtkMultiplier()).toInt()
                for (i in -1..1) {
                    val angle = playerAimAngle + i * 0.35f
                    slashArcs.add(SlashArc(playerX, playerY, angle, 146f, glow, 0.28f, 0.28f, i % 2 == 0))
                    projectiles.add(
                        Projectile(
                            x = playerX, y = playerY,
                            vx = cos(angle) * 780f, vy = sin(angle) * 780f,
                            radius = 16f, damage = dmg, fromPlayer = true,
                            colorHex = glow, life = 0.55f, piercing = true, crit = true
                        )
                    )
                }
                damageEnemiesInRadius(playerX, playerY, 160f, dmg, glow, true)
                addImpactShake(11f, cos(playerAimAngle) * 10f, sin(playerAimAngle) * 10f)
                feedback?.onAttack(isMelee = true)
                showBanner("幻影闪斩！")
            }
            "lumina" -> {
                skillActiveTimer = 5.0f
                val dmg = (36 * totalAtkMultiplier()).toInt()
                for (k in 0 until 8) {
                    val a = k * (PI.toFloat() * 2f / 8f)
                    projectiles.add(
                        Projectile(
                            x = playerX, y = playerY,
                            vx = cos(a) * 620f, vy = sin(a) * 620f,
                            radius = 9f, damage = dmg, fromPlayer = true,
                            colorHex = 0xFFFFB830.toInt(), life = 0.9f, homing = true
                        )
                    )
                }
                spawnBurst(playerX, playerY, 0xFFFF4D6D.toInt(), 20)
                addImpactShake(7f)
                feedback?.onAttack(isMelee = false)
                showBanner("火力倾泻！")
            }
            "nova" -> {
                skillActiveTimer = 1.4f
                val dmg = (82 * totalAtkMultiplier()).toInt()
                var hitCount = 0
                for (enemy in enemies.toList()) {
                    val d = hypot(enemy.x - playerX, enemy.y - playerY)
                    if (d <= 330f) {
                        val hitAngle = atan2(enemy.y - playerY, enemy.x - playerX)
                        applyDamageToEnemy(enemy, dmg, isCrit = true, frost = true, ignite = false, vampiric = false, hitAngle = hitAngle, knockForce = 260f)
                        lightningBolts.add(LightningBoltFx(playerX, playerY, enemy.x, enemy.y, 0xFFB366FF.toInt(), 0.34f))
                        hitCount++
                    }
                }
                slashArcs.add(SlashArc(playerX, playerY, 0f, 240f, 0xFFB366FF.toInt(), 0.35f, 0.35f))
                addImpactShake(12f)
                triggerScreenFlash(0xFFB366FF.toInt(), 0.18f)
                showBanner(if (hitCount > 0) "星陨雷狱 · 命中 $hitCount！" else "星陨雷狱！")
            }
            "lilith" -> {
                skillActiveTimer = 4.0f
                shield = min(maxShield, shield + (maxShield * 0.55f).toInt())
                val removedBullets = projectiles.count { !it.fromPlayer && hypot(it.x - playerX, it.y - playerY) < 260f }
                projectiles.removeAll { !it.fromPlayer && hypot(it.x - playerX, it.y - playerY) < 260f }
                val dmg = (58 * totalAtkMultiplier()).toInt()
                damageEnemiesInRadius(playerX, playerY, 215f, dmg, 0xFFFF2E63.toInt(), true)
                slashArcs.add(SlashArc(playerX, playerY, 0f, 215f, 0xFFFF2E63.toInt(), 0.32f, 0.32f))
                addImpactShake(10f)
                triggerScreenFlash(0xFFFF2E63.toInt(), 0.16f)
                showBanner("猩红庇护 · 震碎 $removedBullets 弹幕！")
            }
        }
    }

    fun interactNearby(): Boolean {
        if (isPaused || runSummary != null) return false

        val drop = findNearbyWeaponDrop()
        if (drop != null) {
            pickUpWeapon(drop)
            return true
        }

        val prop = findNearbyProp() ?: return false
        when (prop.kind) {
            "chest" -> {
                prop.used = true
                val rolled = WeaponCatalog.rollWeaponDrop(floor, meta.luckBonus, rng)
                groundDrops.add(GroundWeaponDrop(nextEntityId++, prop.x, prop.y + 34f, rolled))
                val bonusGold = 30 + floor * 12
                gold += bonusGold
                spawnBurst(prop.x, prop.y, 0xFFFFB830.toInt(), 22)
                addImpactShake(4.5f)
                floatingTexts.add(FloatingText(prop.x, prop.y - 24f, text = "${rolled.rarity.label}·${rolled.template.name}", colorHex = rolled.rarity.color.toArgb(), isCrit = true, life = 1.4f))
                showBanner("宝箱掉落 · ${rolled.rarity.label}「${rolled.template.name}」")
                return true
            }
            "shrine" -> {
                prop.used = true
                val events = EventAndAchievementCatalog.randomEvents
                activeEvent = events[rng.nextInt(events.size)]
                isPaused = true
                return true
            }
            "portal" -> {
                if (!floorCleared) return false
                if (mode == GameMode.CAMPAIGN && floor == 8) {
                    finishRun(victory = true)
                    return true
                }
                val available = EventAndAchievementCatalog.relics.shuffled(rng).take(3)
                relicChoices = available
                isPaused = true
                return true
            }
        }
        return false
    }

    fun pickUpWeapon(drop: GroundWeaponDrop) {
        groundDrops.removeAll { it.id == drop.id }
        if (weapons.size < maxBagSlots) {
            weapons.add(drop.weapon)
            activeWeaponIndex = weapons.lastIndex
            triggerWeaponSwapFeedback()
            showBanner("收入背包 (${weapons.size}/$maxBagSlots) · ${drop.weapon.displayName}")
        } else {
            val swappedOut = weapons[activeWeaponIndex]
            weapons[activeWeaponIndex] = drop.weapon
            groundDrops.add(GroundWeaponDrop(nextEntityId++, playerX + 24f, playerY + 24f, swappedOut))
            triggerWeaponSwapFeedback()
            showBanner("背包已满 · 替换 ${drop.weapon.displayName}")
        }
        triggerAutoSave()
    }

    fun synthesizeWeapons(indexA: Int, indexB: Int): WeaponInstance? {
        if (indexA == indexB || indexA !in weapons.indices || indexB !in weapons.indices) return null
        val a = weapons[indexA]
        val b = weapons[indexB]
        val result = WeaponCatalog.synthesize(a, b, rng)
        val hi = max(indexA, indexB)
        val lo = min(indexA, indexB)
        weapons.removeAt(hi)
        weapons.removeAt(lo)
        weapons.add(0, result)
        activeWeaponIndex = 0
        weaponSwapAnimTimer = 0.32f
        synthesesCount++
        score += 1200L
        spawnBurst(playerX, playerY, result.template.colorHex, 28)
        addImpactShake(7f)
        showBanner("熔铸成功 · 【${result.rarity.label}】${result.displayName}！")
        triggerAutoSave()
        return result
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
                val cost = max(1, (hp * 0.25f).toInt())
                hp = (hp - cost).coerceAtLeast(1)
                playerHurtFlash = 0.7f
                playerBloodOverlay = 0.85f
                val legend = WeaponCatalog.rollWeaponDrop(floor + 6, 0.9f, rng)
                groundDrops.add(GroundWeaponDrop(nextEntityId++, playerX, playerY + 36f, legend))
                showBanner("血祭成功 · 掉落传说「${legend.template.name}」")
            }
            EventOutcomeType.GLITCH_OVERCLOCK -> {
                relicCritBonus += 0.07f
                relicFireRateBonus += 0.08f
                runShards += 30
                showBanner("终端超频 · 暴击+7% 攻速+8% 魂晶+30")
            }
            EventOutcomeType.REFORGE_WEAPON -> {
                val cur = activeWeapon
                val extraAffix = WeaponAffix.entries.filter { it !in cur.affixes }.randomOrNull(rng)
                val upgraded = cur.copy(
                    upgradeLevel = cur.upgradeLevel + 1,
                    affixes = if (extraAffix != null && cur.affixes.size < 3) cur.affixes + extraAffix else cur.affixes
                )
                weapons[activeWeaponIndex] = upgraded
                spawnBurst(playerX, playerY, 0xFFB366FF.toInt(), 24)
                showBanner("淬炼完成 · ${upgraded.displayName}！")
            }
            EventOutcomeType.BUY_RELIC_BOOST -> {
                relicAtkBonus += 0.08f
                maxHp += 12
                hp = min(maxHp, hp + 15)
                showBanner("属性强化 · 攻击+8% 生命上限+12")
            }
            EventOutcomeType.CURSED_TREASURE -> {
                cursedEnemyEnrage = true
                runShards += 45
                val legend = WeaponCatalog.rollWeaponDrop(floor + 5, 0.85f, rng)
                groundDrops.add(GroundWeaponDrop(nextEntityId++, playerX, playerY + 36f, legend))
                spawnEliteAmbush(2)
                showBanner("棺椁暴开！精英突袭！")
            }
            EventOutcomeType.SPAWN_ELITE_BOUNTY -> {
                spawnEliteAmbush(2)
                score += 1500L
                showBanner("悬赏精英现身！")
            }
            EventOutcomeType.GAIN_GOLD_AND_SHARDS -> {
                gold += 80
                runShards += 25
                hp = min(maxHp, hp + 25)
                showBanner("补给到手 · 金币+80 魂晶+25")
            }
        }
        triggerAutoSave()
    }

    private fun applyRelicModifier(relic: RoguelikeRelic, grantInstantHeal: Boolean) {
        when (relic.effect) {
            RelicEffectType.ATK_UP -> relicAtkBonus += relic.value
            RelicEffectType.CRIT_UP -> relicCritBonus += relic.value
            RelicEffectType.CRIT_DMG_UP -> relicCritDmgBonus += relic.value
            RelicEffectType.FIRE_RATE_UP -> relicFireRateBonus += relic.value
            RelicEffectType.MAX_HP_UP -> {
                if (grantInstantHeal) {
                    maxHp += relic.value.toInt()
                    hp = min(maxHp, hp + 20)
                }
            }
            RelicEffectType.SHIELD_REGEN_UP -> {
                if (grantInstantHeal) {
                    maxShield += relic.value.toInt()
                    shield = maxShield
                }
            }
            RelicEffectType.MOVE_SPEED_UP -> relicMoveSpeedBonus += relic.value
            RelicEffectType.SKILL_CDR_UP -> relicCdrBonus += relic.value
            RelicEffectType.ENERGY_POOL_UP -> {
                relicEnergyRegenBonus += 0.18f
                if (grantInstantHeal) {
                    maxEnergy += relic.value.toInt()
                    energy = min(maxEnergy, energy + relic.value.toInt())
                }
            }
            RelicEffectType.DASH_CDR_UP -> relicDashCdrBonus = (relicDashCdrBonus + relic.value).coerceAtMost(0.55f)
            RelicEffectType.FROST_PROC -> relicFrostProcChance = (relicFrostProcChance + relic.value).coerceAtMost(0.75f)
            RelicEffectType.BURN_PROC -> relicBurnProcChance = (relicBurnProcChance + relic.value).coerceAtMost(0.75f)
            RelicEffectType.LIGHTNING_CRIT_PROC -> relicLightningCritChance = (relicLightningCritChance + relic.value).coerceAtMost(0.85f)
            RelicEffectType.VAMP_KILL -> relicVampPer6Kills += relic.value.toInt()
            RelicEffectType.FIRST_STRIKE_DMG -> relicFirstStrikeBonus += relic.value
            RelicEffectType.EXECUTE_DMG -> relicExecuteBonus += relic.value
            RelicEffectType.BULLET_VELOCITY_UP -> relicBulletSpeedBonus += relic.value
            RelicEffectType.GOLD_MAGNET -> relicGoldBonus += relic.value
            RelicEffectType.SHIELD_SHOCKWAVE -> relicShieldShockwaveBonus += relic.value
            RelicEffectType.PERIODIC_HOMING_MISSILE -> relicPeriodicHomingTier += relic.value.toInt()
        }
    }

    fun selectRelicAndAdvanceFloor(relic: RoguelikeRelic) {
        ownedRelics.add(relic)
        applyRelicModifier(relic, grantInstantHeal = true)
        relicChoices = emptyList()
        isPaused = false
        setupFloor(floor + 1)
        triggerAutoSave()
    }

    fun abortAndSummarize() {
        finishRun(victory = false)
    }

    private fun setupFloor(
        targetFloor: Int,
        forcedLayout: MapLayoutKind? = null,
        resumeWave: Int = 1,
        resumeCleared: Boolean = false
    ) {
        floor = targetFloor
        biome = EventAndAchievementCatalog.biomeForFloor(floor, biomeOffset)
        wave = resumeWave
        totalWaves = if (floor >= 4) 3 else 2
        waveCleared = resumeCleared
        floorCleared = resumeCleared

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

        enemies.clear()
        projectiles.clear()
        slashArcs.clear()
        hitImpacts.clear()
        muzzleFlashes.clear()
        floorDecals.clear()
        lightningBolts.clear()
        pickups.clear()
        groundDrops.clear()
        props.clear()
        obstacles.clear()
        hazardZones.clear()

        playerX = worldWidth * 0.5f
        playerY = worldHeight * 0.78f
        pet.x = playerX - 42f
        pet.y = playerY + 24f
        if (!resumeCleared) {
            shield = maxShield
            energy = min(maxEnergy, energy + 55)
        }

        buildProceduralMapGeometry(mapLayout)
        props.add(InteractiveProp("anvil_$floor", "anvil", "武器熔炉", worldWidth * 0.14f, worldHeight * 0.5f))

        if (resumeCleared) {
            spawnFloorClearProps()
        } else {
            spawnWave(resumeWave)
            val bossTag = if (floor % 2 == 0) " · BOSS层" else ""
            showBanner("F$floor · ${biome.name} · ${mapLayout.label}$bossTag")
        }
    }

    private fun buildProceduralMapGeometry(layout: MapLayoutKind) {
        fun addBox(cxRatio: Float, cyRatio: Float, w: Float, h: Float) {
            obstacles.add(ObstacleRect(worldWidth * cxRatio - w / 2f, worldHeight * cyRatio - h / 2f, w, h))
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
                    obstacles.add(ObstacleRect(px - 34f, py - 34f, 68f, 68f))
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
        return 1f + f * 0.36f + f * f * 0.05f + if (cursedEnemyEnrage) 0.25f else 0f
    }

    private fun floorDmgScale(): Float = 1f + (floor - 1).coerceAtLeast(0) * 0.20f

    private fun floorSpeedScale(): Float = (1f + (floor - 1).coerceAtLeast(0) * 0.055f).coerceAtMost(1.85f)

    private fun floorFireCdScale(): Float = (1f - (floor - 1).coerceAtLeast(0) * 0.045f).coerceAtLeast(0.56f)

    private fun spawnWave(waveIndex: Int) {
        wave = waveIndex
        waveCleared = false
        val isBossWave = (floor % 2 == 0 && waveIndex == totalWaves)
        val hpScale = floorHpScale()
        val dmgScale = floorDmgScale()
        val spdScale = floorSpeedScale()
        cursedEnemyEnrage = false

        if (isBossWave) {
            val bossHp = (580 * hpScale).toInt()
            enemies.add(
                EnemyEntity(
                    id = nextEntityId++,
                    kind = EnemyKind.BOSS_OVERLORD,
                    x = worldWidth * 0.5f,
                    y = worldHeight * 0.22f,
                    radius = 44f,
                    hp = bossHp,
                    maxHp = bossHp,
                    speed = (120f + floor * 6f).coerceAtMost(215f),
                    contactDamage = (18 * dmgScale).toInt(),
                    scoreValue = 1600 + floor * 400,
                    isBoss = true,
                    attackTimer = 0.95f
                )
            )
            val escortPool = listOf(EnemyKind.CYBER_DRONE, EnemyKind.FROST_ELEMENTAL, EnemyKind.SHADOW_ASSASSIN)
            repeat((2 + floor / 4).coerceAtMost(4)) { idx ->
                val gx = worldWidth * (0.24f + idx * 0.17f).coerceAtMost(0.82f)
                spawnSingleEnemy(escortPool[idx % escortPool.size], gx, worldHeight * 0.28f, hpScale, dmgScale, spdScale, false)
            }
            addImpactShake(10f)
            showBanner("⚠ 尖塔领主降临！(F$floor 强化)")
            return
        }

        val count = (4 + floor + waveIndex).coerceAtMost(15)
        // Progressively unlock tougher enemy archetypes as floors climb!
        val pool = buildList {
            add(EnemyKind.CRIMSON_SLIME)
            add(EnemyKind.CYBER_DRONE)
            add(EnemyKind.SPIRE_CULTIST)
            add(EnemyKind.VENOM_SPIDER)
            if (floor >= 2 || waveIndex >= 2) {
                add(EnemyKind.RAIL_SNIPER)
                add(EnemyKind.FROST_ELEMENTAL)
            }
            if (floor >= 2) {
                add(EnemyKind.VOID_KNIGHT)
            }
            if (floor >= 3) {
                add(EnemyKind.MECHA_TURRET)
                add(EnemyKind.SHADOW_ASSASSIN)
            }
        }
        val eliteCount = when {
            floor >= 6 && waveIndex == totalWaves -> 2
            floor >= 2 && waveIndex == totalWaves -> 1
            else -> 0
        }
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
        val baseHp = when (kind) {
            EnemyKind.CRIMSON_SLIME -> 58
            EnemyKind.CYBER_DRONE -> 62
            EnemyKind.SPIRE_CULTIST -> 74
            EnemyKind.RAIL_SNIPER -> 68
            EnemyKind.VOID_KNIGHT -> 118
            EnemyKind.FROST_ELEMENTAL -> 86
            EnemyKind.VENOM_SPIDER -> 66
            EnemyKind.MECHA_TURRET -> 168
            EnemyKind.SHADOW_ASSASSIN -> 84
            EnemyKind.ELITE_VALKYRIE -> 210
            EnemyKind.BOSS_OVERLORD -> 580
        }
        val hpVal = (baseHp * hpScale).toInt()
        val baseSpd = when (kind) {
            EnemyKind.CRIMSON_SLIME -> 135f
            EnemyKind.CYBER_DRONE -> 185f
            EnemyKind.SPIRE_CULTIST -> 115f
            EnemyKind.RAIL_SNIPER -> 108f
            EnemyKind.VOID_KNIGHT -> 150f
            EnemyKind.FROST_ELEMENTAL -> 122f
            EnemyKind.VENOM_SPIDER -> 225f
            EnemyKind.MECHA_TURRET -> 76f
            EnemyKind.SHADOW_ASSASSIN -> 235f
            EnemyKind.ELITE_VALKYRIE -> 185f
            EnemyKind.BOSS_OVERLORD -> 124f
        }
        val baseDmg = when (kind) {
            EnemyKind.MECHA_TURRET -> 16
            EnemyKind.SHADOW_ASSASSIN, EnemyKind.RAIL_SNIPER -> 14
            EnemyKind.ELITE_VALKYRIE -> 16
            else -> 11
        }
        val radius = when (kind) {
            EnemyKind.MECHA_TURRET -> 28f
            EnemyKind.ELITE_VALKYRIE -> 28f
            EnemyKind.VENOM_SPIDER, EnemyKind.SHADOW_ASSASSIN -> 20f
            else -> 22f
        }
        enemies.add(
            EnemyEntity(
                id = nextEntityId++,
                kind = kind,
                x = x,
                y = y,
                radius = radius,
                hp = hpVal,
                maxHp = hpVal,
                speed = baseSpd * spdScale,
                contactDamage = (baseDmg * dmgScale).toInt(),
                scoreValue = (if (elite) 460 else 150) + floor * 35,
                isElite = elite,
                attackTimer = (0.65f + rng.nextFloat() * 1.0f) * floorFireCdScale(),
                specialTimer = 1.6f + rng.nextFloat() * 1.5f,
                strafeSign = if (rng.nextBoolean()) 1f else -1f
            )
        )
    }

    private fun randomSafeSpawnPos(): Pair<Float, Float> {
        repeat(15) {
            val sx = wallThickness + 70f + rng.nextFloat() * (worldWidth - wallThickness * 2 - 140f)
            val sy = wallThickness + 70f + rng.nextFloat() * (worldHeight - wallThickness * 2 - 140f)
            if (hypot(sx - playerX, sy - playerY) > 220f && !collidesObstacle(sx, sy, 28f)) {
                return sx to sy
            }
        }
        return (worldWidth * 0.5f) to (worldHeight * 0.22f)
    }

    fun step(rawDt: Float) {
        if (isPaused || runSummary != null) return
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
            val shieldRelicCount = ownedRelics.count { it.effect == RelicEffectType.SHIELD_REGEN_UP }
            shieldRegenCarry += dt * (10f + shieldRelicCount * 5f)
            if (shieldRegenCarry >= 1f) {
                val add = shieldRegenCarry.toInt()
                shield = min(maxShield, shield + add)
                shieldRegenCarry -= add
            }
        }
        if (energy < maxEnergy) {
            energyRegenCarry += dt * 15f * meta.energyRegenMult * (1f + relicEnergyRegenBonus)
            if (energyRegenCarry >= 1f) {
                val add = energyRegenCarry.toInt()
                energy = min(maxEnergy, energy + add)
                energyRegenCarry -= add
            }
        }

        lavaTickTimer = max(0f, lavaTickTimer - dt)
        frostHazardSlowTimer = max(0f, frostHazardSlowTimer - dt)
        boostHazardTimer = max(0f, boostHazardTimer - dt)

        updatePlayerMovement(dt)
        updateAimAndFire(dt)
        updatePet(dt)
        updateTeammateAssistFire(dt)
        updateEnemies(dt)
        updateProjectiles(dt)
        updatePickups(dt)
        updateVisualFx(dt)
        checkWaveProgression()

        // Smooth camera tracking
        val camLerp = (1f - exp((-11.0 * dt)).toFloat()).coerceIn(0f, 1f)
        cameraX += (playerX - cameraX) * camLerp
        cameraY += (playerY - cameraY) * camLerp
    }

    private fun updatePlayerMovement(dt: Float) {
        // Check floor hazard/boost zones under the player
        for (hz in hazardZones) {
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
                    }
                    HazardTileKind.BOOST -> {
                        boostHazardTimer = 0.35f
                    }
                }
            }
        }

        moveMagnitude = hypot(moveInputX, moveInputY).coerceIn(0f, 1f)
        val isSprinting = dashActiveTimer > 0f || moveMagnitude >= 0.72f
        val isWalking = !isSprinting && moveMagnitude >= 0.08f
        val sprintBoost = if (dashActiveTimer > 0f) 2.75f else if (isSprinting) 1.14f else 1f
        val terrainMult = when {
            boostHazardTimer > 0f -> 1.28f
            frostHazardSlowTimer > 0f -> 0.74f
            else -> 1f
        }
        val speed = hero.moveSpeed * meta.moveSpeedMult * (1f + relicMoveSpeedBonus) * sprintBoost * terrainMult
        val vx = if (dashActiveTimer > 0f) dashDirX * speed else moveInputX * speed
        val vy = if (dashActiveTimer > 0f) dashDirY * speed else moveInputY * speed

        // Resolve distinct character action module (IDLE / WALK / RUN / ATTACK)
        playerActionState = when {
            attackPoseTimer > 0f -> PlayerActionState.ATTACK
            isSprinting -> PlayerActionState.RUN
            isWalking -> PlayerActionState.WALK
            else -> PlayerActionState.IDLE
        }

        if (isSprinting) {
            playerAnimTime += dt * 12.5f
        } else if (isWalking) {
            playerAnimTime += dt * 7.4f
        }

        if (vx < -10f) playerFacingLeft = true else if (vx > 10f) playerFacingLeft = false

        val nextX = (playerX + vx * dt).coerceIn(wallThickness + 20f, worldWidth - wallThickness - 20f)
        if (!collidesObstacle(nextX, playerY, 18f)) {
            playerX = nextX
        }
        val nextY = (playerY + vy * dt).coerceIn(wallThickness + 20f, worldHeight - wallThickness - 20f)
        if (!collidesObstacle(playerX, nextY, 18f)) {
            playerY = nextY
        }

        // Subtle footstep dust puffs while walking/running so ground motion feels alive
        if (isWalking || isSprinting) {
            footstepTimer -= dt
            if (footstepTimer <= 0f) {
                footstepTimer = if (isSprinting) 0.11f else 0.22f
                val dustColor = if (boostHazardTimer > 0f) 0xFF00F0FF.toInt()
                else if (isSprinting) HeroCatalog.skinById(skinId).palette.glow
                else 0xFFB8B0D4.toInt()
                particles.add(
                    ParticleFx(
                        x = playerX + (rng.nextFloat() - 0.5f) * 14f,
                        y = playerY + 26f,
                        vx = -vx * 0.15f + (rng.nextFloat() - 0.5f) * 28f,
                        vy = -12f - rng.nextFloat() * 18f,
                        size = if (isSprinting) 5.5f else 4f,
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
        if (dashActiveTimer > 0f || isSprinting || boostHazardTimer > 0f) {
            afterimageTimer -= dt
            val interval = if (dashActiveTimer > 0f) 0.028f else 0.095f
            if (afterimageTimer <= 0f && afterimages.size < 16) {
                afterimageTimer = interval
                val poseIdx = if (attackPoseTimer > 0f) 3 else 2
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
        val aimMag = hypot(aimInputX, aimInputY)
        if (aimMag > 0.18f) {
            playerAimAngle = atan2(aimInputY, aimInputX)
            playerFacingLeft = aimInputX < -0.1f
        } else if (isFiringInput) {
            val nearest = findNearestEnemy(playerX, playerY, 680f)
            if (nearest != null) {
                playerAimAngle = atan2(nearest.y - playerY, nearest.x - playerX)
                playerFacingLeft = nearest.x < playerX
            }
        }

        val shouldFire = isFiringInput || aimMag > 0.26f
        if (!shouldFire && wasFiringLastFrame) {
            // Immediately stop any active rapid-fire attack voice when player stops attacking!
            feedback?.onStopAttacking()
        }
        wasFiringLastFrame = shouldFire

        if (shouldFire && fireCooldown <= 0f) {
            fireActiveWeapon()
        }
    }

    private fun fireActiveWeapon() {
        val wpn = activeWeapon
        val overdrive = (hero.id == "lumina" && skillActiveTimer > 0f)
        val cost = if (overdrive) 0 else wpn.effectiveEnergyCost
        attackPoseTimer = 0.24f
        playerActionState = PlayerActionState.ATTACK
        if (cost > energy) {
            fireCooldown = 0.26f
            weaponRecoil = 0.65f
            spawnMuzzleFlash(playerAimAngle, 0xFF00F0FF.toInt(), 18f)
            spawnPlayerProjectile(
                angle = playerAimAngle,
                damage = (wpn.effectiveDamage * 0.5f).toInt().coerceAtLeast(8),
                speed = 640f * (1f + relicBulletSpeedBonus),
                life = 0.58f,
                colorHex = 0xFF00F0FF.toInt(),
                affixes = wpn.affixes,
                isLaser = false
            )
            feedback?.onAttack(isMelee = false)
            return
        }
        energy -= cost

        val rateMult = (1f + relicFireRateBonus + if (overdrive) 0.65f else 0f)
        fireCooldown = (wpn.effectiveFireInterval / rateMult).coerceAtLeast(0.085f)

        val count = wpn.effectiveProjectileCount + if (overdrive) 1 else 0
        val spreadRad = Math.toRadians(wpn.template.spreadDeg.toDouble()).toFloat()
        val dmgBase = (wpn.effectiveDamage * totalAtkMultiplier()).toInt()
        val isMelee = wpn.template.type == WeaponType.BLADE || wpn.template.type == WeaponType.SCYTHE

        // Tactile recoil & subtle directional camera punch on EVERY single basic attack!
        weaponRecoil = 1f
        val kickStrength = when (wpn.template.type) {
            WeaponType.SCYTHE, WeaponType.LASER -> 4.8f
            WeaponType.BLADE, WeaponType.SHOTGUN -> 3.4f
            else -> 1.8f
        }
        addImpactShake(
            shake = if (isMelee) 3.4f else if (wpn.template.type == WeaponType.LASER || wpn.template.type == WeaponType.SHOTGUN) 3.2f else 1.5f,
            kickX = -cos(playerAimAngle) * kickStrength,
            kickY = -sin(playerAimAngle) * kickStrength
        )
        feedback?.onAttack(isMelee = isMelee)

        if (isMelee) {
            swingFlip = !swingFlip
            meleeSwingTimer = 0.14f
            val arcRadius = if (wpn.template.type == WeaponType.SCYTHE) 124f else 104f
            slashArcs.add(SlashArc(playerX, playerY, playerAimAngle, arcRadius, wpn.template.colorHex, 0.18f, 0.18f, swingFlip))
            val sliced = projectiles.filter { p -> !p.fromPlayer && hypot(p.x - playerX, p.y - playerY) < arcRadius }
            for (b in sliced) {
                spawnDirectionalSparks(b.x, b.y, playerAimAngle, 0xFFFFFFFF.toInt(), 5, 240f)
            }
            if (sliced.isNotEmpty()) {
                projectiles.removeAll(sliced.toSet())
            }
            damageEnemiesInCone(playerX, playerY, playerAimAngle, arcRadius, dmgBase, wpn.affixes, wpn.template.colorHex)
        } else {
            val flashSize = when (wpn.template.type) {
                WeaponType.LASER -> 30f
                WeaponType.SHOTGUN -> 26f
                else -> 20f
            }
            spawnMuzzleFlash(playerAimAngle, wpn.template.colorHex, flashSize)
            spawnDirectionalSparks(
                playerX + cos(playerAimAngle) * 28f,
                playerY + sin(playerAimAngle) * 24f,
                playerAimAngle,
                wpn.template.colorHex,
                if (wpn.template.type == WeaponType.SHOTGUN) 6 else 3,
                210f
            )
        }

        val projSpeed = wpn.template.projectileSpeed * (1f + relicBulletSpeedBonus)
        for (i in 0 until count) {
            val offset = if (count <= 1) 0f else {
                val frac = i.toFloat() / (count - 1).toFloat() - 0.5f
                frac * spreadRad
            }
            val angle = playerAimAngle + offset + (rng.nextFloat() - 0.5f) * 0.04f
            val life = wpn.template.range / projSpeed.coerceAtLeast(100f)
            spawnPlayerProjectile(
                angle = angle,
                damage = dmgBase,
                speed = projSpeed,
                life = life,
                colorHex = wpn.template.colorHex,
                affixes = wpn.affixes,
                isLaser = wpn.template.type == WeaponType.LASER
            )
        }

        // Balanced periodic homing micro-missile relic (every 3rd attack)
        attackShotsCounter++
        if (relicPeriodicHomingTier > 0 && attackShotsCounter % 3 == 0) {
            val missileDmg = (dmgBase * 0.55f).toInt().coerceAtLeast(10)
            repeat(relicPeriodicHomingTier.coerceAtMost(3)) { mIdx ->
                val mAngle = playerAimAngle + (if (mIdx % 2 == 0) 0.45f else -0.45f)
                projectiles.add(
                    Projectile(
                        x = playerX + cos(mAngle) * 18f,
                        y = playerY + sin(mAngle) * 18f,
                        vx = cos(mAngle) * 520f,
                        vy = sin(mAngle) * 520f,
                        radius = 6.5f,
                        damage = missileDmg,
                        fromPlayer = true,
                        colorHex = 0xFF00F0FF.toInt(),
                        life = 1.25f,
                        homing = true
                    )
                )
            }
        }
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
        isLaser: Boolean
    ) {
        val critChance = (hero.baseCritRate + meta.bonusCritRate + relicCritBonus +
            if (WeaponAffix.FURY in affixes) 0.14f else 0f).coerceAtMost(0.92f)
        val isCrit = rng.nextFloat() < critChance
        val critMult = 1.72f + relicCritDmgBonus
        val finalDmg = if (isCrit) (damage * critMult).toInt() else damage
        val radius = when {
            isLaser -> 10f
            WeaponAffix.COLOSSAL in affixes -> 11f
            else -> 7.5f
        }
        val frostProc = WeaponAffix.FROSTBITE in affixes || (relicFrostProcChance > 0f && rng.nextFloat() < relicFrostProcChance)
        val burnProc = WeaponAffix.IGNITE in affixes || (relicBurnProcChance > 0f && rng.nextFloat() < relicBurnProcChance)
        projectiles.add(
            Projectile(
                x = playerX + cos(angle) * 22f,
                y = playerY + sin(angle) * 22f,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed,
                radius = radius,
                damage = finalDmg,
                fromPlayer = true,
                colorHex = colorHex,
                life = life,
                piercing = isLaser || WeaponAffix.PIERCING in affixes,
                homing = WeaponAffix.HOMING in affixes,
                frost = frostProc,
                ignite = burnProc,
                chainLightning = WeaponAffix.CHAIN_LIGHTNING in affixes,
                crit = isCrit,
                vampiric = WeaponAffix.VAMPIRIC in affixes || (hero.id == "lilith" && skillActiveTimer > 0f),
                executioner = WeaponAffix.EXECUTIONER in affixes,
                isLaser = isLaser
            )
        )
    }

    private fun updatePet(dt: Float) {
        val targetX = playerX - cos(playerAimAngle) * 44f + sin(elapsedTime * 2.5f) * 14f
        val targetY = playerY - sin(playerAimAngle) * 44f + cos(elapsedTime * 2.5f) * 14f
        val lerp = (dt * 6.5f).coerceAtMost(1f)
        pet.x += (targetX - pet.x) * lerp
        pet.y += (targetY - pet.y) * lerp

        if (pet.spec.abilityType == PetAbilityType.INTERCEPT_LASER) {
            pet.interceptShieldTimer = max(0f, pet.interceptShieldTimer - dt)
            if (pet.interceptShieldTimer <= 0f) {
                val threat = projectiles.firstOrNull { !it.fromPlayer && hypot(it.x - playerX, it.y - playerY) < 95f }
                if (threat != null) {
                    projectiles.remove(threat)
                    pet.interceptShieldTimer = 6.0f
                    lightningBolts.add(LightningBoltFx(pet.x, pet.y, threat.x, threat.y, 0xFF38BDF8.toInt(), 0.2f))
                    spawnBurst(threat.x, threat.y, 0xFF38BDF8.toInt(), 8)
                }
            }
        }

        pet.attackTimer -= dt
        if (pet.attackTimer <= 0f) {
            val target = findNearestEnemy(pet.x, pet.y, 560f)
            if (target != null) {
                pet.attackTimer = pet.spec.fireInterval
                val a = atan2(target.y - pet.y, target.x - pet.x)
                val dmg = (pet.spec.baseDamage * totalAtkMultiplier()).toInt()
                projectiles.add(
                    Projectile(
                        x = pet.x, y = pet.y,
                        vx = cos(a) * 640f, vy = sin(a) * 640f,
                        radius = 6f, damage = dmg, fromPlayer = true,
                        colorHex = pet.spec.primaryColor,
                        life = 0.95f,
                        piercing = pet.spec.abilityType == PetAbilityType.CRIMSON_BREATH,
                        homing = pet.spec.abilityType == PetAbilityType.ARCANE_BOLT,
                        ignite = pet.spec.abilityType == PetAbilityType.CRIMSON_BREATH
                    )
                )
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

    private fun updateEnemies(dt: Float) {
        val knockDecay = exp((-12.0 * dt)).toFloat()
        val iter = enemies.iterator()
        while (iter.hasNext()) {
            val e = iter.next()
            e.hitFlashTimer = max(0f, e.hitFlashTimer - dt)
            e.hitSquashTimer = max(0f, e.hitSquashTimer - dt)
            e.slowTimer = max(0f, e.slowTimer - dt)
            e.specialTimer = max(0f, e.specialTimer - dt)
            e.dashBurstTimer = max(0f, e.dashBurstTimer - dt)

            if (e.burnTimer > 0f) {
                e.burnTimer -= dt
                e.burnTickTimer -= dt
                if (e.burnTickTimer <= 0f) {
                    e.burnTickTimer = 0.45f
                    val burnDmg = (8 + floor * 3)
                    e.hp -= burnDmg
                    e.hitFlashTimer = 0.05f
                    floatingTexts.add(FloatingText(e.x, e.y - e.radius, text = "$burnDmg", colorHex = 0xFFFF7A45.toInt(), isCrit = false, life = 0.55f))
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
            // Perpendicular vector for orbiting & flanking AI
            val px = -uy * e.strafeSign
            val py = ux * e.strafeSign
            val spd = e.speed * if (e.slowTimer > 0f) 0.55f else 1f

            var moveVx = ux * spd
            var moveVy = uy * spd
            when (e.kind) {
                EnemyKind.RAIL_SNIPER, EnemyKind.SPIRE_CULTIST -> {
                    val f = if (dist < 240f) -0.55f else if (dist > 400f) 0.95f else 0.08f
                    moveVx = (ux * f + px * 0.45f) * spd
                    moveVy = (uy * f + py * 0.45f) * spd
                }
                EnemyKind.FROST_ELEMENTAL -> {
                    // Orbits the player smoothly at medium range while throwing giant ice orbs
                    val radial = if (dist < 190f) -0.4f else if (dist > 340f) 0.75f else 0.1f
                    moveVx = (ux * radial + px * 0.85f) * spd
                    moveVy = (uy * radial + py * 0.85f) * spd
                }
                EnemyKind.VENOM_SPIDER -> {
                    // Fast unpredictable zigzag flanker
                    if (e.specialTimer <= 0f) {
                        e.specialTimer = 1.05f + rng.nextFloat() * 0.6f
                        e.strafeSign = -e.strafeSign
                    }
                    moveVx = (ux * 0.85f + px * 0.72f) * spd
                    moveVy = (uy * 0.85f + py * 0.72f) * spd
                }
                EnemyKind.MECHA_TURRET -> {
                    // Heavy slow artillery platform that stops to brace when in range
                    val f = if (dist > 310f) 0.85f else 0.12f
                    moveVx = ux * spd * f
                    moveVy = uy * spd * f
                }
                EnemyKind.SHADOW_ASSASSIN -> {
                    // Periodically unleashes high-speed ambush lunge bursts!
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
                    val enraged = e.hp < e.maxHp * 0.5f
                    val bossSpd = spd * if (enraged) 1.28f else 1f
                    val radial = if (dist < 170f) -0.25f else 0.72f
                    moveVx = (ux * radial + px * 0.55f) * bossSpd
                    moveVy = (uy * radial + py * 0.55f) * bossSpd
                }
                else -> Unit
            }

            val totalVx = moveVx + e.knockVx
            val totalVy = moveVy + e.knockVy
            e.knockVx *= knockDecay
            e.knockVy *= knockDecay

            val nx = (e.x + totalVx * dt).coerceIn(wallThickness + e.radius, worldWidth - wallThickness - e.radius)
            val ny = (e.y + totalVy * dt).coerceIn(wallThickness + e.radius, worldHeight - wallThickness - e.radius)
            if (!collidesObstacle(nx, e.y, e.radius * 0.8f)) e.x = nx
            if (!collidesObstacle(e.x, ny, e.radius * 0.8f)) e.y = ny

            if (dist < e.radius + 16f) {
                damagePlayer(e.contactDamage, atan2(playerY - e.y, playerX - e.x))
            }

            e.attackTimer -= dt
            if (e.attackTimer <= 0f) {
                fireEnemyPattern(e, atan2(dy, dx))
            }
        }
    }

    private fun fireEnemyPattern(e: EnemyEntity, angleToPlayer: Float) {
        val dmg = e.contactDamage
        val cdScale = floorFireCdScale()
        val spdScale = (1f + (floor - 1) * 0.045f).coerceAtMost(1.48f)
        when (e.kind) {
            EnemyKind.CRIMSON_SLIME -> {
                // Slow plump crimson blobs
                e.attackTimer = 2.0f * cdScale
                for (i in -1..1) {
                    val a = angleToPlayer + i * 0.36f
                    spawnEnemyBullet(e.x, e.y, a, 225f * spdScale, 9.5f, dmg, 0xFFFF2E63.toInt())
                }
            }
            EnemyKind.CYBER_DRONE -> {
                // Fast thin twin micro-darts
                e.attackTimer = 1.35f * cdScale
                spawnEnemyBullet(e.x, e.y, angleToPlayer - 0.06f, 420f * spdScale, 5.5f, dmg, 0xFF00F0FF.toInt())
                spawnEnemyBullet(e.x, e.y, angleToPlayer + 0.06f, 420f * spdScale, 5.5f, dmg, 0xFF00F0FF.toInt())
            }
            EnemyKind.SPIRE_CULTIST -> {
                // Rotating arcane ring
                e.attackTimer = 2.15f * cdScale
                e.patternPhase++
                val bolts = 6 + (floor / 4).coerceAtMost(4)
                val rot = e.patternPhase * 0.25f
                for (k in 0 until bolts) {
                    val a = angleToPlayer + rot + k * (PI.toFloat() * 2f / bolts)
                    spawnEnemyBullet(e.x, e.y, a, 240f * spdScale, 8f, dmg, 0xFFB366FF.toInt())
                }
            }
            EnemyKind.RAIL_SNIPER -> {
                // Ultra-fast thin golden sniper round
                e.attackTimer = 2.25f * cdScale
                spawnEnemyBullet(e.x, e.y, angleToPlayer, 575f * spdScale, 5.2f, dmg + 4, 0xFFFFD166.toInt())
            }
            EnemyKind.VOID_KNIGHT -> {
                // Wide 5-bolt medium crescent slash wave
                e.attackTimer = 1.85f * cdScale
                for (i in -2..2) {
                    spawnEnemyBullet(e.x, e.y, angleToPlayer + i * 0.20f, 305f * spdScale, 8.5f, dmg, 0xFFC084FC.toInt())
                }
            }
            EnemyKind.FROST_ELEMENTAL -> {
                // Alternates GIANT slow frost orbs (r=14.5f) and fast icy needle bursts (r=5.5f)
                e.patternPhase++
                if (e.patternPhase % 2 == 0) {
                    e.attackTimer = 2.1f * cdScale
                    for (k in 0 until 4) {
                        val a = angleToPlayer + k * (PI.toFloat() * 0.5f) + 0.35f
                        spawnEnemyBullet(e.x, e.y, a, 185f * spdScale, 14.5f, dmg + 2, 0xFF67E8F9.toInt())
                    }
                } else {
                    e.attackTimer = 1.55f * cdScale
                    for (i in -1..1) {
                        spawnEnemyBullet(e.x, e.y, angleToPlayer + i * 0.14f, 390f * spdScale, 5.5f, dmg, 0xFFA5F3FC.toInt())
                    }
                }
            }
            EnemyKind.VENOM_SPIDER -> {
                // Erratic multi-speed toxic pellet spray
                e.attackTimer = 1.5f * cdScale
                repeat(4) {
                    val spread = (rng.nextFloat() - 0.5f) * 0.58f
                    val spd = (300f + rng.nextFloat() * 115f) * spdScale
                    spawnEnemyBullet(e.x, e.y, angleToPlayer + spread, spd, 6.5f, dmg, 0xFF84CC16.toInt())
                }
            }
            EnemyKind.MECHA_TURRET -> {
                // Massive slow orange cannonball (r=15.5f) flanked by two fast rockets!
                e.attackTimer = 2.35f * cdScale
                spawnEnemyBullet(e.x, e.y, angleToPlayer, 210f * spdScale, 15.5f, dmg + 6, 0xFFFF6B35.toInt())
                spawnEnemyBullet(e.x, e.y, angleToPlayer - 0.30f, 365f * spdScale, 7f, dmg, 0xFFFACC15.toInt())
                spawnEnemyBullet(e.x, e.y, angleToPlayer + 0.30f, 365f * spdScale, 7f, dmg, 0xFFFACC15.toInt())
            }
            EnemyKind.SHADOW_ASSASSIN -> {
                // Blistering rapid-speed 3-kunai narrow ambush fan
                e.attackTimer = 1.45f * cdScale
                for (i in -1..1) {
                    spawnEnemyBullet(e.x, e.y, angleToPlayer + i * 0.12f, 475f * spdScale, 5f, dmg + 2, 0xFFE879F9.toInt())
                }
            }
            EnemyKind.ELITE_VALKYRIE -> {
                e.attackTimer = 1.45f * cdScale
                e.patternPhase++
                val count = 8 + (floor / 4).coerceAtMost(4)
                val rot = e.patternPhase * 0.32f
                for (k in 0 until count) {
                    val a = rot + k * (PI.toFloat() * 2f / count)
                    spawnEnemyBullet(e.x, e.y, a, 295f * spdScale, 8.5f, dmg, 0xFFFF4D6D.toInt())
                }
                spawnEnemyBullet(e.x, e.y, angleToPlayer, 430f * spdScale, 11.5f, dmg + 3, 0xFFFFD166.toInt())
            }
            EnemyKind.BOSS_OVERLORD -> {
                val enraged = e.hp < e.maxHp * 0.5f
                val rageCd = if (enraged) 0.78f else 1f
                e.patternPhase++
                when (e.patternPhase % 4) {
                    0 -> {
                        // Dense rotating crimson bullet ring
                        e.attackTimer = 1.15f * cdScale * rageCd
                        val ring = if (enraged) 16 else 12
                        val offset = e.patternPhase * 0.28f
                        for (k in 0 until ring) {
                            val a = offset + k * (PI.toFloat() * 2f / ring)
                            spawnEnemyBullet(e.x, e.y, a, 280f * spdScale, 8.5f, dmg, 0xFFFF2E63.toInt())
                        }
                    }
                    1 -> {
                        // High-speed 5-lance aimed sniper burst
                        e.attackTimer = 0.92f * cdScale * rageCd
                        for (i in -2..2) {
                            spawnEnemyBullet(e.x, e.y, angleToPlayer + i * 0.14f, 445f * spdScale, 6.5f, dmg, 0xFF00F0FF.toInt())
                        }
                    }
                    2 -> {
                        // Slow GIANT solar plasma orbs that zone the arena
                        e.attackTimer = 1.35f * cdScale * rageCd
                        val orbs = if (enraged) 8 else 6
                        for (k in 0 until orbs) {
                            val a = angleToPlayer + k * (PI.toFloat() * 2f / orbs)
                            spawnEnemyBullet(e.x, e.y, a, 195f * spdScale, 15.5f, dmg + 4, 0xFFFFB830.toInt())
                        }
                    }
                    else -> {
                        // Dual-velocity spiral (fast inner + slow outer)
                        e.attackTimer = 1.2f * cdScale * rageCd
                        for (k in 0 until 8) {
                            val a = angleToPlayer + k * (PI.toFloat() * 2f / 8f)
                            spawnEnemyBullet(e.x, e.y, a, 355f * spdScale, 7f, dmg, 0xFFD946EF.toInt())
                            spawnEnemyBullet(e.x, e.y, a + 0.2f, 225f * spdScale, 11.5f, dmg, 0xFFFF6B35.toInt())
                        }
                    }
                }
            }
        }
    }

    private fun spawnEnemyBullet(x: Float, y: Float, angle: Float, speed: Float, radius: Float, dmg: Int, colorHex: Int) {
        projectiles.add(
            Projectile(
                x = x, y = y,
                vx = cos(angle) * speed, vy = sin(angle) * speed,
                radius = radius, damage = dmg, fromPlayer = false,
                colorHex = colorHex, life = 3.6f
            )
        )
    }

    private fun updateProjectiles(dt: Float) {
        val iter = projectiles.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.life -= dt
            if (p.life <= 0f) {
                iter.remove()
                continue
            }

            if (p.fromPlayer && p.homing) {
                val target = findNearestEnemy(p.x, p.y, 440f)
                if (target != null) {
                    val spd = hypot(p.vx, p.vy).coerceAtLeast(200f)
                    val desiredAngle = atan2(target.y - p.y, target.x - p.x)
                    val curAngle = atan2(p.vy, p.vx)
                    var diff = desiredAngle - curAngle
                    while (diff > PI) diff -= (2 * PI).toFloat()
                    while (diff < -PI) diff += (2 * PI).toFloat()
                    val nextAngle = curAngle + diff * (dt * 7.5f).coerceAtMost(1f)
                    p.vx = cos(nextAngle) * spd
                    p.vy = sin(nextAngle) * spd
                }
            }

            p.x += p.vx * dt
            p.y += p.vy * dt

            if (p.x < wallThickness || p.x > worldWidth - wallThickness ||
                p.y < wallThickness || p.y > worldHeight - wallThickness ||
                (!p.isLaser && collidesObstacle(p.x, p.y, p.radius * 0.6f))
            ) {
                spawnDirectionalSparks(p.x, p.y, atan2(-p.vy, -p.vx), p.colorHex, 5, 190f)
                iter.remove()
                continue
            }

            if (p.fromPlayer) {
                var removed = false
                val hitAngle = atan2(p.vy, p.vx)
                for (enemy in enemies) {
                    if (enemy.id in p.hitIds) continue
                    if (hypot(enemy.x - p.x, enemy.y - p.y) <= enemy.radius + p.radius) {
                        p.hitIds.add(enemy.id)
                        var dmg = p.damage
                        if (p.executioner && enemy.hp < enemy.maxHp * 0.35f) {
                            dmg = (dmg * 1.38f).toInt()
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
                            accentColorHex = p.colorHex
                        )
                        if (p.chainLightning) {
                            triggerChainLightning(enemy, (dmg * 0.55f).toInt())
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
    }

    private fun damageEnemiesInRadius(cx: Float, cy: Float, radius: Float, dmg: Int, colorHex: Int, crit: Boolean) {
        for (e in enemies) {
            if (hypot(e.x - cx, e.y - cy) <= radius + e.radius) {
                val angle = atan2(e.y - cy, e.x - cx)
                applyDamageToEnemy(e, dmg, crit, false, false, hero.id == "lilith" && skillActiveTimer > 0f, angle, 280f, colorHex)
            }
        }
    }

    private fun damageEnemiesInCone(cx: Float, cy: Float, aimAngle: Float, radius: Float, dmg: Int, affixes: List<WeaponAffix>, colorHex: Int) {
        val critChance = (hero.baseCritRate + meta.bonusCritRate + relicCritBonus +
            if (WeaponAffix.FURY in affixes) 0.14f else 0f).coerceAtMost(0.92f)
        val critMult = 1.72f + relicCritDmgBonus
        var hitAny = false
        for (e in enemies) {
            val d = hypot(e.x - cx, e.y - cy)
            if (d <= radius + e.radius) {
                val a = atan2(e.y - cy, e.x - cx)
                var diff = a - aimAngle
                while (diff > PI) diff -= (2 * PI).toFloat()
                while (diff < -PI) diff += (2 * PI).toFloat()
                if (kotlin.math.abs(diff) <= 1.22f) {
                    hitAny = true
                    val isCrit = rng.nextFloat() < critChance
                    val finalDmg = if (isCrit) (dmg * critMult).toInt() else dmg
                    val frostProc = WeaponAffix.FROSTBITE in affixes || (relicFrostProcChance > 0f && rng.nextFloat() < relicFrostProcChance)
                    val burnProc = WeaponAffix.IGNITE in affixes || (relicBurnProcChance > 0f && rng.nextFloat() < relicBurnProcChance)
                    applyDamageToEnemy(
                        enemy = e,
                        dmg = finalDmg,
                        isCrit = isCrit,
                        frost = frostProc,
                        ignite = burnProc,
                        vampiric = WeaponAffix.VAMPIRIC in affixes || (hero.id == "lilith" && skillActiveTimer > 0f),
                        hitAngle = a,
                        knockForce = if (isCrit) 310f else 220f,
                        accentColorHex = colorHex,
                        isHeavyMelee = true
                    )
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
        isHeavyMelee: Boolean = false
    ) {
        var finalDmg = dmg
        if (relicFirstStrikeBonus > 0f && enemy.hp == enemy.maxHp) {
            finalDmg = (finalDmg * (1f + relicFirstStrikeBonus)).toInt()
        }
        if (relicExecuteBonus > 0f && enemy.hp < enemy.maxHp * 0.35f) {
            finalDmg = (finalDmg * (1f + relicExecuteBonus)).toInt()
        }

        enemy.hp -= finalDmg
        enemy.hitFlashTimer = 0.085f
        enemy.hitSquashTimer = 0.12f

        // Physical knockback along the hit vector (Bosses resist partially so they still feel weighty)
        val knockScale = if (enemy.isBoss) 0.25f else if (enemy.isElite) 0.55f else 1.0f
        enemy.knockVx += cos(hitAngle) * knockForce * knockScale
        enemy.knockVy += sin(hitAngle) * knockForce * knockScale

        if (frost) enemy.slowTimer = 2.6f
        if (ignite) {
            enemy.burnTimer = 3.0f
            enemy.burnTickTimer = 0.35f
        }
        if (vampiric && isCrit) {
            hp = min(maxHp, hp + 2)
        }
        if (isCrit && relicLightningCritChance > 0f && rng.nextFloat() < relicLightningCritChance) {
            triggerChainLightning(enemy, (finalDmg * 0.45f).toInt().coerceAtLeast(8))
        }

        // Combo tracker
        comboCount++
        comboTimer = 2.8f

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

        // Bouncy popping damage numbers
        floatingTexts.add(
            FloatingText(
                x = enemy.x + (rng.nextFloat() - 0.5f) * 20f,
                y = enemy.y - enemy.radius - 8f,
                vx = cos(hitAngle) * (24f + rng.nextFloat() * 28f),
                vy = if (isCrit) -105f else -76f,
                text = if (isCrit) "$finalDmg!" else "$finalDmg",
                colorHex = if (isCrit) 0xFFFFD166.toInt() else 0xFFFFFFFF.toInt(),
                isCrit = isCrit,
                life = if (isCrit) 0.78f else 0.58f,
                maxLife = if (isCrit) 0.78f else 0.58f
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
        val next = enemies.firstOrNull { it.id != source.id && it.hp > 0 && hypot(it.x - source.x, it.y - source.y) < 230f }
            ?: return
        next.hp -= chainDmg
        next.hitFlashTimer = 0.09f
        next.hitSquashTimer = 0.1f
        lightningBolts.add(LightningBoltFx(source.x, source.y, next.x, next.y, 0xFF00F0FF.toInt(), 0.20f))
        floatingTexts.add(FloatingText(next.x, next.y - next.radius, text = "$chainDmg", colorHex = 0xFF00F0FF.toInt(), isCrit = false, life = 0.55f))
    }

    private fun onEnemyKilled(e: EnemyEntity) {
        kills++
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

        if (e.isBoss) {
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
                energy = min(maxEnergy, energy + 12)
                floatingTexts.add(FloatingText(playerX, playerY - 32f, text = "+$relicVampPer6Kills 汲取", colorHex = 0xFFFB7185.toInt(), isCrit = false, life = 0.65f))
            }
        }

        pickups.add(PickupItem(nextEntityId++, e.x + 8f, e.y, PickupKind.GOLD, 8 + floor * 3))
        if (rng.nextFloat() < 0.65f) {
            pickups.add(PickupItem(nextEntityId++, e.x - 10f, e.y + 6f, PickupKind.ENERGY, 18))
        }
        if (e.isBoss || e.isElite || rng.nextFloat() < 0.16f) {
            val shardAmount = if (e.isBoss) 35 else if (e.isElite) 12 else 4
            pickups.add(PickupItem(nextEntityId++, e.x, e.y - 10f, PickupKind.SHARD, shardAmount))
        }
        if (e.isBoss || e.isElite || rng.nextFloat() < 0.11f) {
            pickups.add(PickupItem(nextEntityId++, e.x + 12f, e.y - 8f, PickupKind.HEAL, 20))
        }
        if (e.isBoss || (e.isElite && rng.nextFloat() < 0.55f)) {
            val drop = WeaponCatalog.rollWeaponDrop(floor + if (e.isBoss) 3 else 1, meta.luckBonus, rng)
            groundDrops.add(GroundWeaponDrop(nextEntityId++, e.x, e.y, drop))
        }
    }

    private fun damagePlayer(amount: Int, hitAngle: Float = 0f) {
        if (invulnTimer > 0f || runSummary != null) return
        invulnTimer = 0.55f
        shieldRegenDelay = 3.2f

        val hadShield = shield > 0
        var rem = amount
        if (shield > 0) {
            val absorbed = min(shield, rem)
            shield -= absorbed
            rem -= absorbed
        }
        val shieldBroken = hadShield && shield == 0
        val tookHpDamage = rem > 0

        if (shieldBroken) {
            shieldBreakFlash = 1f
            spawnBurst(playerX, playerY, 0xFF00F0FF.toInt(), 16)
            hitImpacts.add(HitImpactFx(playerX, playerY, hitAngle, 64f, 0xFF00F0FF.toInt(), true, 0.24f, 0.24f))
            if (relicShieldShockwaveBonus > 0f) {
                invulnTimer += 0.35f
                val novaDmg = (28 * (1f + relicShieldShockwaveBonus) * totalAtkMultiplier()).toInt()
                damageEnemiesInRadius(playerX, playerY, 165f, novaDmg, 0xFF38BDF8.toInt(), false)
                showBanner("护盾反震！")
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
            finishRun(victory = false)
        }
    }

    private fun updatePickups(dt: Float) {
        val magnetRadius = (if (petSpec.abilityType == PetAbilityType.ARCANE_BOLT) 230f else 155f) + relicGoldBonus * 160f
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
                        val gainedGold = (item.amount * (1f + relicGoldBonus)).toInt().coerceAtLeast(1)
                        gold += gainedGold
                        score += gainedGold * 5L
                    }
                    PickupKind.ENERGY -> energy = min(maxEnergy, energy + item.amount)
                    PickupKind.HEAL -> {
                        hp = min(maxHp, hp + item.amount)
                        floatingTexts.add(FloatingText(playerX, playerY - 30f, text = "+${item.amount} HP", colorHex = 0xFF2EE59D.toInt(), isCrit = false, life = 0.65f))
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
    }

    private fun spawnFloorClearProps() {
        props.add(InteractiveProp("chest_$floor", "chest", "宝箱", worldWidth * 0.36f, worldHeight * 0.44f))
        props.add(InteractiveProp("shrine_$floor", "shrine", "奇遇祭坛", worldWidth * 0.64f, worldHeight * 0.44f))
        val portalLabel = if (mode == GameMode.CAMPAIGN && floor == 8) "通关传送门" else "下一层"
        props.add(InteractiveProp("portal_$floor", "portal", portalLabel, worldWidth * 0.5f, worldHeight * 0.22f))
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
            score += (500L * floor)
            runShards += (15 + floor * 6)
            spawnFloorClearProps()
            showBanner("本层清空！搜刮宝箱或踏入传送门 (已自动存档)")
            triggerAutoSave()
        }
    }

    private fun finishRun(victory: Boolean) {
        if (runSummary != null) return
        feedback?.onStopAttacking()
        val bonusShards = ((floor * 18 + kills * 2) * meta.shardBonusMult).toLong() + runShards
        runSummary = RunSummary(
            mode = mode,
            victory = victory,
            floorReached = floor,
            score = score + (if (victory) 5000L else 0L),
            kills = kills.toLong(),
            goldCollected = gold,
            shardsEarned = bonusShards.coerceAtLeast(25L),
            synthesesPerformed = synthesesCount,
            heroId = hero.id,
            skinId = skinId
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
        if (particles.size > 220) return
        repeat(count) {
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
        if (particles.size > 240) return
        repeat(count) {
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
            val d = hypot(e.x - x, e.y - y)
            if (d < bestDist) {
                bestDist = d
                best = e
            }
        }
        return best
    }

    fun findNearbyWeaponDrop(): GroundWeaponDrop? =
        groundDrops.minByOrNull { hypot(it.x - playerX, it.y - playerY) }
            ?.takeIf { hypot(it.x - playerX, it.y - playerY) < 78f }

    fun findNearbyProp(): InteractiveProp? =
        props.filter { !it.used }
            .minByOrNull { hypot(it.x - playerX, it.y - playerY) }
            ?.takeIf { hypot(it.x - playerX, it.y - playerY) < 88f }

    private fun totalAtkMultiplier(): Float = meta.atkMultiplier * (1f + relicAtkBonus)

    private fun showBanner(msg: String) {
        bannerMessage = msg
        bannerTimer = 2.4f
    }

    fun snapshotHud(currentFps: Int): HudSnapshot {
        val boss = enemies.firstOrNull { it.isBoss }
        val drop = findNearbyWeaponDrop()
        val prop = findNearbyProp()
        val prompt = when {
            drop != null -> "拾取 ${drop.weapon.rarity.label}·${drop.weapon.template.name}"
            prop != null -> "互动 · ${prop.label}"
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
            roomLayoutName = mapLayout.label,
            mode = mode,
            score = score,
            kills = kills,
            gold = gold,
            runShards = runShards,
            comboCount = comboCount,
            comboTimerRatio = (comboTimer / 3.4f).coerceIn(0f, 1f),
            weapons = weapons.toList(),
            activeWeaponIndex = activeWeaponIndex,
            maxBagSlots = maxBagSlots,
            skillCooldownRemaining = skillCooldown,
            skillCooldownTotal = (hero.skillCooldown * meta.skillCdrMult * (1f - relicCdrBonus).coerceAtLeast(0.4f)),
            skillActiveTimer = skillActiveTimer,
            dashCooldownRemaining = dashCooldown,
            bossName = if (boss != null) "${biome.name}·领主" else null,
            bossHp = boss?.hp ?: 0,
            bossMaxHp = boss?.maxHp ?: 1,
            nearbyPrompt = prompt,
            nearbyWeaponDrop = drop,
            activeEvent = activeEvent,
            relicChoices = relicChoices,
            relicsOwned = ownedRelics.toList(),
            bannerMessage = bannerMessage,
            isPaused = isPaused,
            runSummary = runSummary,
            fps = currentFps,
            hero = hero,
            skinId = skinId,
            petName = petSpec.name,
            teammateCount = remoteTeammates.size,
            synthesesCount = synthesesCount
        )
    }
}
