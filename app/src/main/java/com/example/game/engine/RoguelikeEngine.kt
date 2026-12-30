package com.example.game.engine

import androidx.compose.ui.graphics.toArgb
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
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Frame-rate-independent 2D pixel roguelike combat engine designed for native 120Hz-240Hz+.
 */
class RoguelikeEngine(
    val hero: HeroSpec,
    val skinId: String,
    val petSpec: PetSpec,
    val mode: GameMode,
    val meta: MetaBonuses,
    seed: Long = System.currentTimeMillis()
) {
    val worldWidth = 1520f
    val worldHeight = 960f
    val wallThickness = 56f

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

    // Input state (written by dual joysticks)
    var moveInputX = 0f
    var moveInputY = 0f
    var aimInputX = 0f
    var aimInputY = 0f
    var isFiringInput = false

    // Run modifiers from relics & events
    var relicAtkBonus = 0f
    var relicCritBonus = 0f
    var relicFireRateBonus = 0f
    var relicCdrBonus = 0f
    var relicExtraBullets = 0
    var relicVampPer4Kills = 0
    var killsSinceVamp = 0
    var cursedEnemyEnrage = false

    // Progression & inventory
    var floor = 1
    var wave = 1
    var totalWaves = 2
    var biome: BiomeTheme = EventAndAchievementCatalog.biomeForFloor(1)
    var score = 0L
    var kills = 0
    var gold = 0
    var runShards = 0
    var synthesesCount = 0
    val weapons = mutableListOf(WeaponCatalog.createStartingWeapon(hero.startingWeaponId))
    var activeWeaponIndex = 0
    val ownedRelics = mutableListOf<RoguelikeRelic>()

    // World entities
    val obstacles = mutableListOf<ObstacleRect>()
    val enemies = mutableListOf<EnemyEntity>()
    val projectiles = mutableListOf<Projectile>()
    val slashArcs = mutableListOf<SlashArc>()
    val lightningBolts = mutableListOf<LightningBoltFx>()
    val particles = mutableListOf<ParticleFx>()
    val floatingTexts = mutableListOf<FloatingText>()
    val pickups = mutableListOf<PickupItem>()
    val groundDrops = mutableListOf<GroundWeaponDrop>()
    val props = mutableListOf<InteractiveProp>()
    val remoteTeammates = mutableListOf<RemoteTeammateRender>()
    private val teammateFireTimers = HashMap<String, Float>()

    val pet = PetRuntime(petSpec, playerX - 42f, playerY + 28f)

    // Camera & juice
    var cameraX = playerX
    var cameraY = playerY
    var screenShake = 0f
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
        if (petSpec.abilityType == PetAbilityType.SHADOW_CLAW) relicCritBonus += 0.08f
        if (petSpec.abilityType == PetAbilityType.CRIMSON_BREATH) relicAtkBonus += 0.12f
        setupFloor(1)
    }

    val activeWeapon: WeaponInstance
        get() = weapons[activeWeaponIndex.coerceIn(0, weapons.lastIndex)]

    fun setRemoteTeammates(list: List<RemoteTeammateRender>) {
        remoteTeammates.clear()
        remoteTeammates.addAll(list)
    }

    fun swapWeapon() {
        if (weapons.size > 1) {
            activeWeaponIndex = (activeWeaponIndex + 1) % weapons.size
            showBanner("切换武器：${activeWeapon.displayName}")
        }
    }

    fun selectWeapon(index: Int) {
        if (index in weapons.indices) {
            activeWeaponIndex = index
        }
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
        dashCooldown = 1.6f
        invulnTimer = max(invulnTimer, 0.28f)
        spawnBurst(playerX, playerY, HeroCatalog.skinById(skinId).palette.glow, 10)
    }

    fun triggerSkill() {
        if (skillCooldown > 0f || isPaused || runSummary != null) return
        val effectiveCd = hero.skillCooldown * meta.skillCdrMult * (1f - relicCdrBonus).coerceAtLeast(0.4f)
        skillCooldown = effectiveCd
        val glow = HeroCatalog.skinById(skinId).palette.glow

        when (hero.id) {
            "iceya" -> {
                // 幻影闪斩: Invincible dash + 3 wide ice-cyan slashes
                skillActiveTimer = 0.45f
                invulnTimer = max(invulnTimer, 0.65f)
                dashDirX = cos(playerAimAngle)
                dashDirY = sin(playerAimAngle)
                dashActiveTimer = 0.24f
                val dmg = (68 * totalAtkMultiplier()).toInt()
                for (i in -1..1) {
                    val angle = playerAimAngle + i * 0.35f
                    slashArcs.add(SlashArc(playerX, playerY, angle, 138f, glow, 0.28f, 0.28f))
                    projectiles.add(
                        Projectile(
                            x = playerX, y = playerY,
                            vx = cos(angle) * 780f, vy = sin(angle) * 780f,
                            radius = 16f, damage = dmg, fromPlayer = true,
                            colorHex = glow, life = 0.55f, piercing = true, crit = true
                        )
                    )
                }
                damageEnemiesInRadius(playerX, playerY, 155f, dmg, glow, true)
                screenShake = 8f
                showBanner("幻影闪斩！")
            }
            "lumina" -> {
                // 浮游火网: 5s overdrive rapid fire with zero energy cost + ring missiles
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
                spawnBurst(playerX, playerY, 0xFFFF4D6D.toInt(), 18)
                showBanner("浮游火网 · 超频展开！")
            }
            "nova" -> {
                // 尖塔星陨: Giant arcane AoE + chain lightning + 4s slow
                skillActiveTimer = 1.4f
                val dmg = (82 * totalAtkMultiplier()).toInt()
                var hitCount = 0
                for (enemy in enemies.toList()) {
                    val d = hypot(enemy.x - playerX, enemy.y - playerY)
                    if (d <= 330f) {
                        applyDamageToEnemy(enemy, dmg, isCrit = true, frost = true, ignite = false, vampiric = false)
                        lightningBolts.add(LightningBoltFx(playerX, playerY, enemy.x, enemy.y, 0xFFB366FF.toInt(), 0.32f))
                        hitCount++
                    }
                }
                slashArcs.add(SlashArc(playerX, playerY, 0f, 240f, 0xFFB366FF.toInt(), 0.35f, 0.35f))
                screenShake = 9f
                showBanner(if (hitCount > 0) "尖塔星陨 · 命中 $hitCount 目标！" else "尖塔星陨展开！")
            }
            "lilith" -> {
                // 猩红庇护: Clears enemy bullets, restores 50% shield, 4s lifesteal aura
                skillActiveTimer = 4.0f
                shield = min(maxShield, shield + (maxShield * 0.55f).toInt())
                val removedBullets = projectiles.count { !it.fromPlayer && hypot(it.x - playerX, it.y - playerY) < 260f }
                projectiles.removeAll { !it.fromPlayer && hypot(it.x - playerX, it.y - playerY) < 260f }
                val dmg = (58 * totalAtkMultiplier()).toInt()
                damageEnemiesInRadius(playerX, playerY, 210f, dmg, 0xFFFF2E63.toInt(), false)
                slashArcs.add(SlashArc(playerX, playerY, 0f, 210f, 0xFFFF2E63.toInt(), 0.32f, 0.32f))
                screenShake = 7f
                showBanner("猩红庇护 · 震碎 $removedBullets 弹幕！")
            }
        }
    }

    fun interactNearby(): Boolean {
        if (isPaused || runSummary != null) return false

        // 1. Check nearby ground weapon drop
        val drop = findNearbyWeaponDrop()
        if (drop != null) {
            pickUpWeapon(drop)
            return true
        }

        // 2. Check interactive props
        val prop = findNearbyProp() ?: return false
        when (prop.kind) {
            "chest" -> {
                prop.used = true
                val rolled = WeaponCatalog.rollWeaponDrop(floor, meta.luckBonus, rng)
                groundDrops.add(GroundWeaponDrop(nextEntityId++, prop.x, prop.y + 34f, rolled))
                val bonusGold = 30 + floor * 12
                gold += bonusGold
                spawnBurst(prop.x, prop.y, 0xFFFFB830.toInt(), 20)
                floatingTexts.add(FloatingText(prop.x, prop.y - 24f, "${rolled.rarity.label}·${rolled.template.name}", rolled.rarity.color.toArgb(), true, 1.4f))
                showBanner("开启宝箱：掉落 ${rolled.rarity.label}「${rolled.template.name}」")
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
                // Offer 3 Slay-the-Spire style relics before entering next floor!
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
        if (weapons.size < 3) {
            weapons.add(drop.weapon)
            activeWeaponIndex = weapons.lastIndex
            showBanner("装备新武器：${drop.weapon.displayName}")
        } else {
            val swappedOut = weapons[activeWeaponIndex]
            weapons[activeWeaponIndex] = drop.weapon
            groundDrops.add(GroundWeaponDrop(nextEntityId++, playerX + 24f, playerY + 24f, swappedOut))
            showBanner("替换武器：${drop.weapon.displayName}")
        }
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
        synthesesCount++
        score += 1200L
        spawnBurst(playerX, playerY, result.template.colorHex, 28)
        showBanner("武器合成成功：【${result.rarity.label}】${result.displayName}！")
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
                showBanner("校准完成：生命、护盾与能量全满")
            }
            EventOutcomeType.SACRIFICE_FOR_LEGENDARY -> {
                val cost = max(1, (hp * 0.25f).toInt())
                hp = (hp - cost).coerceAtLeast(1)
                val legend = WeaponCatalog.rollWeaponDrop(floor + 6, 0.9f, rng)
                groundDrops.add(GroundWeaponDrop(nextEntityId++, playerX, playerY + 36f, legend))
                showBanner("血月赐福：掉落 ${legend.rarity.label}「${legend.template.name}」")
            }
            EventOutcomeType.GLITCH_OVERCLOCK -> {
                relicCritBonus += 0.15f
                relicFireRateBonus += 0.18f
                runShards += 35
                showBanner("旁白协议崩溃：暴击+15%，攻速+18%，魂晶+35")
            }
            EventOutcomeType.REFORGE_WEAPON -> {
                val cur = activeWeapon
                val extraAffix = WeaponAffix.entries.filter { it !in cur.affixes }.randomOrNull(rng)
                val upgraded = cur.copy(
                    upgradeLevel = cur.upgradeLevel + 2,
                    affixes = if (extraAffix != null && cur.affixes.size < 3) cur.affixes + extraAffix else cur.affixes
                )
                weapons[activeWeaponIndex] = upgraded
                spawnBurst(playerX, playerY, 0xFFB366FF.toInt(), 22)
                showBanner("铁匠淬炼完成：${upgraded.displayName}！")
            }
            EventOutcomeType.BUY_RELIC_BOOST -> {
                relicAtkBonus += 0.12f
                maxHp += 15
                hp = min(maxHp, hp + 25)
                showBanner("虚空补给：攻击+12%，最大生命+15")
            }
            EventOutcomeType.CURSED_TREASURE -> {
                cursedEnemyEnrage = true
                runShards += 50
                val legend = WeaponCatalog.rollWeaponDrop(floor + 5, 0.85f, rng)
                groundDrops.add(GroundWeaponDrop(nextEntityId++, playerX, playerY + 36f, legend))
                spawnEliteAmbush(2)
                showBanner("诅咒密匣开启！获得传说武器与50魂晶，小心突袭！")
            }
            EventOutcomeType.SPAWN_ELITE_BOUNTY -> {
                spawnEliteAmbush(2)
                score += 1500L
                showBanner("悬赏精英降临！击败赢取双倍奖励")
            }
            EventOutcomeType.GAIN_GOLD_AND_SHARDS -> {
                gold += 90
                runShards += 30
                hp = min(maxHp, hp + 30)
                showBanner("获得 90 金币与 30 魂晶")
            }
        }
    }

    fun selectRelicAndAdvanceFloor(relic: RoguelikeRelic) {
        ownedRelics.add(relic)
        when (relic.effect) {
            RelicEffectType.ATK_UP -> relicAtkBonus += relic.value
            RelicEffectType.CRIT_UP -> relicCritBonus += relic.value
            RelicEffectType.FIRE_RATE_UP -> relicFireRateBonus += relic.value
            RelicEffectType.MAX_HP_UP -> {
                maxHp += relic.value.toInt()
                hp = min(maxHp, hp + 40)
            }
            RelicEffectType.SHIELD_REGEN_UP -> {
                maxShield += relic.value.toInt()
                shield = maxShield
            }
            RelicEffectType.SKILL_CDR_UP -> relicCdrBonus += relic.value
            RelicEffectType.EXTRA_BULLET -> relicExtraBullets += relic.value.toInt()
            RelicEffectType.VAMP_KILL -> relicVampPer4Kills += relic.value.toInt()
        }
        relicChoices = emptyList()
        isPaused = false
        setupFloor(floor + 1)
    }

    fun abortAndSummarize() {
        finishRun(victory = false)
    }

    private fun setupFloor(targetFloor: Int) {
        floor = targetFloor
        biome = EventAndAchievementCatalog.biomeForFloor(floor)
        wave = 1
        totalWaves = if (floor % 2 == 0) 2 else 2
        waveCleared = false
        floorCleared = false

        enemies.clear()
        projectiles.clear()
        slashArcs.clear()
        lightningBolts.clear()
        pickups.clear()
        groundDrops.clear()
        props.clear()
        obstacles.clear()

        playerX = worldWidth * 0.5f
        playerY = worldHeight * 0.72f
        pet.x = playerX - 42f
        pet.y = playerY + 24f
        shield = maxShield
        energy = min(maxEnergy, energy + 60)

        // Build symmetric tactical cover pillars
        val pillarW = 74f
        val pillarH = 74f
        val offsets = listOf(
            Pair(0.24f, 0.32f), Pair(0.76f, 0.32f),
            Pair(0.24f, 0.68f), Pair(0.76f, 0.68f)
        )
        for ((fx, fy) in offsets) {
            obstacles.add(
                ObstacleRect(
                    x = worldWidth * fx - pillarW / 2f,
                    y = worldHeight * fy - pillarH / 2f,
                    w = pillarW,
                    h = pillarH
                )
            )
        }

        // Always provide a Forge Anvil on the left edge for weapon synthesis
        props.add(InteractiveProp("anvil_$floor", "anvil", "星炉合成台", worldWidth * 0.14f, worldHeight * 0.5f))

        spawnWave(1)
        val bossTag = if (floor % 2 == 0) " · BOSS层" else ""
        showBanner("第 $floor 层 · ${biome.name}$bossTag")
    }

    private fun spawnWave(waveIndex: Int) {
        wave = waveIndex
        waveCleared = false
        val isBossWave = (floor % 2 == 0 && waveIndex == totalWaves)
        val scale = 1f + (floor - 1) * 0.24f + if (cursedEnemyEnrage) 0.2f else 0f
        cursedEnemyEnrage = false

        if (isBossWave) {
            val bossHp = (520 * scale).toInt()
            enemies.add(
                EnemyEntity(
                    id = nextEntityId++,
                    kind = EnemyKind.BOSS_OVERLORD,
                    x = worldWidth * 0.5f,
                    y = worldHeight * 0.24f,
                    radius = 44f,
                    hp = bossHp,
                    maxHp = bossHp,
                    speed = 115f + floor * 3f,
                    contactDamage = 18 + floor * 2,
                    scoreValue = 1600 + floor * 350,
                    isBoss = true,
                    attackTimer = 1.0f
                )
            )
            // Boss guards
            repeat(2) { idx ->
                val gx = if (idx == 0) worldWidth * 0.3f else worldWidth * 0.7f
                spawnSingleEnemy(EnemyKind.CYBER_DRONE, gx, worldHeight * 0.28f, scale, false)
            }
            showBanner("警告：尖塔领主降临！")
            return
        }

        val count = (4 + floor + waveIndex).coerceAtMost(13)
        val pool = listOf(
            EnemyKind.CRIMSON_SLIME,
            EnemyKind.CYBER_DRONE,
            EnemyKind.SPIRE_CULTIST,
            EnemyKind.RAIL_SNIPER,
            EnemyKind.VOID_KNIGHT
        )
        repeat(count) { i ->
            val kind = if (i == 0 && floor >= 2 && waveIndex == totalWaves) {
                EnemyKind.ELITE_VALKYRIE
            } else {
                pool[rng.nextInt(pool.size)]
            }
            val pos = randomSafeSpawnPos()
            spawnSingleEnemy(kind, pos.first, pos.second, scale, kind == EnemyKind.ELITE_VALKYRIE)
        }
    }

    private fun spawnEliteAmbush(count: Int) {
        val scale = 1f + (floor - 1) * 0.24f
        repeat(count) {
            val pos = randomSafeSpawnPos()
            spawnSingleEnemy(EnemyKind.ELITE_VALKYRIE, pos.first, pos.second, scale, true)
        }
    }

    private fun spawnSingleEnemy(kind: EnemyKind, x: Float, y: Float, scale: Float, elite: Boolean) {
        val baseHp = when (kind) {
            EnemyKind.CRIMSON_SLIME -> 55
            EnemyKind.CYBER_DRONE -> 62
            EnemyKind.SPIRE_CULTIST -> 74
            EnemyKind.RAIL_SNIPER -> 68
            EnemyKind.VOID_KNIGHT -> 108
            EnemyKind.ELITE_VALKYRIE -> 185
            EnemyKind.BOSS_OVERLORD -> 520
        }
        val hpVal = (baseHp * scale).toInt()
        val spd = when (kind) {
            EnemyKind.CRIMSON_SLIME -> 145f
            EnemyKind.CYBER_DRONE -> 165f
            EnemyKind.SPIRE_CULTIST -> 115f
            EnemyKind.RAIL_SNIPER -> 105f
            EnemyKind.VOID_KNIGHT -> 155f
            EnemyKind.ELITE_VALKYRIE -> 175f
            EnemyKind.BOSS_OVERLORD -> 120f
        }
        enemies.add(
            EnemyEntity(
                id = nextEntityId++,
                kind = kind,
                x = x,
                y = y,
                radius = if (elite) 28f else 22f,
                hp = hpVal,
                maxHp = hpVal,
                speed = spd,
                contactDamage = (10 + floor * 2) + if (elite) 6 else 0,
                scoreValue = (if (elite) 420 else 140) + floor * 30,
                isElite = elite,
                attackTimer = 0.7f + rng.nextFloat() * 1.1f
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

        // Cooldowns & timers
        invulnTimer = max(0f, invulnTimer - dt)
        fireCooldown = max(0f, fireCooldown - dt)
        skillCooldown = max(0f, skillCooldown - dt)
        skillActiveTimer = max(0f, skillActiveTimer - dt)
        dashCooldown = max(0f, dashCooldown - dt)
        dashActiveTimer = max(0f, dashActiveTimer - dt)
        screenShake = max(0f, screenShake - dt * 28f)
        if (bannerTimer > 0f) {
            bannerTimer -= dt
            if (bannerTimer <= 0f) bannerMessage = null
        }

        // Shield & energy passive regeneration
        if (shieldRegenDelay > 0f) {
            shieldRegenDelay -= dt
        } else if (shield < maxShield) {
            shieldRegenCarry += dt * (11f + if (ownedRelics.any { it.effect == RelicEffectType.SHIELD_REGEN_UP }) 8f else 0f)
            if (shieldRegenCarry >= 1f) {
                val add = shieldRegenCarry.toInt()
                shield = min(maxShield, shield + add)
                shieldRegenCarry -= add
            }
        }
        if (energy < maxEnergy) {
            energyRegenCarry += dt * 16f * meta.energyRegenMult
            if (energyRegenCarry >= 1f) {
                val add = energyRegenCarry.toInt()
                energy = min(maxEnergy, energy + add)
                energyRegenCarry -= add
            }
        }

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
        val camLerp = (1f - kotlin.math.exp((-10f * dt).toDouble()).toFloat()).coerceIn(0f, 1f)
        cameraX += (playerX - cameraX) * camLerp
        cameraY += (playerY - cameraY) * camLerp
    }

    private fun updatePlayerMovement(dt: Float) {
        val speed = hero.moveSpeed * meta.moveSpeedMult * if (dashActiveTimer > 0f) 2.75f else 1f
        val vx = if (dashActiveTimer > 0f) dashDirX * speed else moveInputX * speed
        val vy = if (dashActiveTimer > 0f) dashDirY * speed else moveInputY * speed

        if (hypot(vx, vy) > 10f) {
            playerAnimTime += dt * 9f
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

        if (dashActiveTimer > 0f && rng.nextFloat() < 0.65f) {
            particles.add(
                ParticleFx(
                    playerX, playerY, 0f, 0f, 7f,
                    HeroCatalog.skinById(skinId).palette.glow, 0.22f, 0.22f
                )
            )
        }
    }

    private fun updateAimAndFire(dt: Float) {
        val aimMag = hypot(aimInputX, aimInputY)
        if (aimMag > 0.18f) {
            playerAimAngle = atan2(aimInputY, aimInputX)
            playerFacingLeft = aimInputX < -0.1f
        } else if (isFiringInput) {
            // Auto-aim assist toward closest enemy
            val nearest = findNearestEnemy(playerX, playerY, 680f)
            if (nearest != null) {
                playerAimAngle = atan2(nearest.y - playerY, nearest.x - playerX)
                playerFacingLeft = nearest.x < playerX
            }
        }

        val shouldFire = isFiringInput || aimMag > 0.26f
        if (shouldFire && fireCooldown <= 0f) {
            fireActiveWeapon()
        }
    }

    private fun fireActiveWeapon() {
        val wpn = activeWeapon
        val overdrive = (hero.id == "lumina" && skillActiveTimer > 0f)
        val cost = if (overdrive) 0 else wpn.effectiveEnergyCost
        if (cost > energy) {
            // Fallback zero-cost quick plasma bolt so player is never stuck
            fireCooldown = 0.24f
            spawnPlayerProjectile(playerAimAngle, (wpn.effectiveDamage * 0.5f).toInt().coerceAtLeast(8), 660f, 0.6f, 0xFF00F0FF.toInt(), wpn.affixes, false)
            return
        }
        energy -= cost

        val rateMult = (1f + relicFireRateBonus + if (overdrive) 0.8f else 0f)
        fireCooldown = (wpn.effectiveFireInterval / rateMult).coerceAtLeast(0.055f)

        val count = wpn.effectiveProjectileCount + relicExtraBullets + if (overdrive) 1 else 0
        val spreadRad = Math.toRadians(wpn.template.spreadDeg.toDouble()).toFloat()
        val dmgBase = (wpn.effectiveDamage * totalAtkMultiplier()).toInt()

        // Melee blade/scythe arc clears enemy bullets!
        if (wpn.template.type == WeaponType.BLADE || wpn.template.type == WeaponType.SCYTHE) {
            val arcRadius = if (wpn.template.type == WeaponType.SCYTHE) 115f else 95f
            slashArcs.add(SlashArc(playerX, playerY, playerAimAngle, arcRadius, wpn.template.colorHex, 0.16f, 0.16f))
            // Deflect/slice nearby enemy bullets in front cone
            projectiles.removeAll { p ->
                !p.fromPlayer && hypot(p.x - playerX, p.y - playerY) < arcRadius
            }
            damageEnemiesInCone(playerX, playerY, playerAimAngle, arcRadius, dmgBase, wpn.affixes)
        }

        for (i in 0 until count) {
            val offset = if (count <= 1) 0f else {
                val frac = i.toFloat() / (count - 1).toFloat() - 0.5f
                frac * spreadRad
            }
            val angle = playerAimAngle + offset + (rng.nextFloat() - 0.5f) * 0.04f
            val life = wpn.template.range / wpn.template.projectileSpeed
            spawnPlayerProjectile(
                angle = angle,
                damage = dmgBase,
                speed = wpn.template.projectileSpeed,
                life = life,
                colorHex = wpn.template.colorHex,
                affixes = wpn.affixes,
                isLaser = wpn.template.type == WeaponType.LASER
            )
        }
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
            if (WeaponAffix.FURY in affixes) 0.16f else 0f).coerceAtMost(0.95f)
        val isCrit = rng.nextFloat() < critChance
        val finalDmg = if (isCrit) (damage * 1.75f).toInt() else damage
        val radius = when {
            isLaser -> 10f
            WeaponAffix.COLOSSAL in affixes -> 11f
            else -> 7f
        }
        projectiles.add(
            Projectile(
                x = playerX + cos(angle) * 20f,
                y = playerY + sin(angle) * 20f,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed,
                radius = radius,
                damage = finalDmg,
                fromPlayer = true,
                colorHex = colorHex,
                life = life,
                piercing = isLaser || WeaponAffix.PIERCING in affixes,
                homing = WeaponAffix.HOMING in affixes,
                frost = WeaponAffix.FROSTBITE in affixes,
                ignite = WeaponAffix.IGNITE in affixes,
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

        // Drone bullet interceptor passive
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
        val iter = enemies.iterator()
        while (iter.hasNext()) {
            val e = iter.next()
            e.hitFlashTimer = max(0f, e.hitFlashTimer - dt)
            e.slowTimer = max(0f, e.slowTimer - dt)

            if (e.burnTimer > 0f) {
                e.burnTimer -= dt
                e.burnTickTimer -= dt
                if (e.burnTickTimer <= 0f) {
                    e.burnTickTimer = 0.45f
                    val burnDmg = (8 + floor * 3)
                    e.hp -= burnDmg
                    floatingTexts.add(FloatingText(e.x, e.y - e.radius, "$burnDmg", 0xFFFF7A45.toInt(), false, 0.55f))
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
            val spd = e.speed * if (e.slowTimer > 0f) 0.55f else 1f

            // Movement behavior by archetype
            val moveFactor = when (e.kind) {
                EnemyKind.RAIL_SNIPER, EnemyKind.SPIRE_CULTIST -> if (dist < 240f) -0.45f else if (dist > 380f) 1f else 0.1f
                else -> 1f
            }
            val nx = (e.x + (dx / dist) * spd * moveFactor * dt).coerceIn(wallThickness + e.radius, worldWidth - wallThickness - e.radius)
            val ny = (e.y + (dy / dist) * spd * moveFactor * dt).coerceIn(wallThickness + e.radius, worldHeight - wallThickness - e.radius)
            if (!collidesObstacle(nx, e.y, e.radius * 0.8f)) e.x = nx
            if (!collidesObstacle(e.x, ny, e.radius * 0.8f)) e.y = ny

            // Contact damage
            if (dist < e.radius + 16f) {
                damagePlayer(e.contactDamage)
            }

            // Ranged & bullet-hell attack patterns
            e.attackTimer -= dt
            if (e.attackTimer <= 0f) {
                fireEnemyPattern(e, atan2(dy, dx))
            }
        }
    }

    private fun fireEnemyPattern(e: EnemyEntity, angleToPlayer: Float) {
        val dmg = e.contactDamage
        when (e.kind) {
            EnemyKind.CRIMSON_SLIME -> {
                e.attackTimer = 2.0f
                for (i in -1..1) {
                    val a = angleToPlayer + i * 0.35f
                    spawnEnemyBullet(e.x, e.y, a, 270f, 7f, dmg, 0xFFFF2E63.toInt())
                }
            }
            EnemyKind.CYBER_DRONE -> {
                e.attackTimer = 1.4f
                spawnEnemyBullet(e.x, e.y, angleToPlayer, 360f, 7f, dmg, 0xFF00F0FF.toInt())
            }
            EnemyKind.SPIRE_CULTIST -> {
                e.attackTimer = 2.2f
                val bolts = 6
                for (k in 0 until bolts) {
                    val a = angleToPlayer + k * (PI.toFloat() * 2f / bolts)
                    spawnEnemyBullet(e.x, e.y, a, 250f, 8f, dmg, 0xFFB366FF.toInt())
                }
            }
            EnemyKind.RAIL_SNIPER -> {
                e.attackTimer = 2.4f
                spawnEnemyBullet(e.x, e.y, angleToPlayer, 520f, 6f, dmg + 4, 0xFFFFB830.toInt())
            }
            EnemyKind.VOID_KNIGHT -> {
                e.attackTimer = 1.8f
                for (i in -2..2) {
                    spawnEnemyBullet(e.x, e.y, angleToPlayer + i * 0.22f, 300f, 8f, dmg, 0xFFC084FC.toInt())
                }
            }
            EnemyKind.ELITE_VALKYRIE -> {
                e.attackTimer = 1.5f
                e.patternPhase++
                val count = 8
                val rot = e.patternPhase * 0.3f
                for (k in 0 until count) {
                    val a = rot + k * (PI.toFloat() * 2f / count)
                    spawnEnemyBullet(e.x, e.y, a, 310f, 8f, dmg, 0xFFFF4D6D.toInt())
                }
            }
            EnemyKind.BOSS_OVERLORD -> {
                e.patternPhase++
                val mod = e.patternPhase % 3
                if (mod == 0) {
                    // Bullet-hell 14-way spiral ring
                    e.attackTimer = 1.15f
                    val ring = 14
                    val offset = e.patternPhase * 0.25f
                    for (k in 0 until ring) {
                        val a = offset + k * (PI.toFloat() * 2f / ring)
                        spawnEnemyBullet(e.x, e.y, a, 290f, 9f, dmg, 0xFFFF2E63.toInt())
                    }
                } else if (mod == 1) {
                    // Aimed 5-way high-velocity cyber fan
                    e.attackTimer = 0.95f
                    for (i in -2..2) {
                        spawnEnemyBullet(e.x, e.y, angleToPlayer + i * 0.16f, 410f, 8f, dmg, 0xFF00F0FF.toInt())
                    }
                } else {
                    // Twin cross burst
                    e.attackTimer = 1.3f
                    for (k in 0 until 10) {
                        val a = angleToPlayer + k * (PI.toFloat() * 2f / 10f)
                        spawnEnemyBullet(e.x, e.y, a, 240f, 10f, dmg, 0xFFFFB830.toInt())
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
                colorHex = colorHex, life = 3.2f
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

            // Homing steering for player projectiles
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

            // Wall or pillar collision
            if (p.x < wallThickness || p.x > worldWidth - wallThickness ||
                p.y < wallThickness || p.y > worldHeight - wallThickness ||
                (!p.isLaser && collidesObstacle(p.x, p.y, p.radius * 0.6f))
            ) {
                spawnBurst(p.x, p.y, p.colorHex, 4)
                iter.remove()
                continue
            }

            if (p.fromPlayer) {
                var removed = false
                for (enemy in enemies) {
                    if (enemy.id in p.hitIds) continue
                    if (hypot(enemy.x - p.x, enemy.y - p.y) <= enemy.radius + p.radius) {
                        p.hitIds.add(enemy.id)
                        var dmg = p.damage
                        if (p.executioner && enemy.hp < enemy.maxHp * 0.35f) {
                            dmg = (dmg * 1.45f).toInt()
                        }
                        applyDamageToEnemy(enemy, dmg, p.crit, p.frost, p.ignite, p.vampiric)
                        if (p.chainLightning) {
                            triggerChainLightning(enemy, (dmg * 0.6f).toInt())
                        }
                        spawnBurst(p.x, p.y, p.colorHex, 5)
                        if (!p.piercing) {
                            iter.remove()
                            removed = true
                            break
                        }
                    }
                }
                if (removed) continue
            } else {
                if (hypot(playerX - p.x, playerY - p.y) <= 16f + p.radius) {
                    damagePlayer(p.damage)
                    spawnBurst(p.x, p.y, p.colorHex, 6)
                    iter.remove()
                }
            }
        }
    }

    private fun damageEnemiesInRadius(cx: Float, cy: Float, radius: Float, dmg: Int, colorHex: Int, crit: Boolean) {
        for (e in enemies) {
            if (hypot(e.x - cx, e.y - cy) <= radius + e.radius) {
                applyDamageToEnemy(e, dmg, crit, false, false, hero.id == "lilith" && skillActiveTimer > 0f)
                spawnBurst(e.x, e.y, colorHex, 6)
            }
        }
    }

    private fun damageEnemiesInCone(cx: Float, cy: Float, aimAngle: Float, radius: Float, dmg: Int, affixes: List<WeaponAffix>) {
        val critChance = (hero.baseCritRate + meta.bonusCritRate + relicCritBonus +
            if (WeaponAffix.FURY in affixes) 0.16f else 0f).coerceAtMost(0.95f)
        for (e in enemies) {
            val d = hypot(e.x - cx, e.y - cy)
            if (d <= radius + e.radius) {
                val a = atan2(e.y - cy, e.x - cx)
                var diff = a - aimAngle
                while (diff > PI) diff -= (2 * PI).toFloat()
                while (diff < -PI) diff += (2 * PI).toFloat()
                if (kotlin.math.abs(diff) <= 1.15f) {
                    val isCrit = rng.nextFloat() < critChance
                    val finalDmg = if (isCrit) (dmg * 1.75f).toInt() else dmg
                    applyDamageToEnemy(
                        e, finalDmg, isCrit,
                        WeaponAffix.FROSTBITE in affixes,
                        WeaponAffix.IGNITE in affixes,
                        WeaponAffix.VAMPIRIC in affixes || (hero.id == "lilith" && skillActiveTimer > 0f)
                    )
                }
            }
        }
    }

    private fun applyDamageToEnemy(
        enemy: EnemyEntity,
        dmg: Int,
        isCrit: Boolean,
        frost: Boolean,
        ignite: Boolean,
        vampiric: Boolean
    ) {
        enemy.hp -= dmg
        enemy.hitFlashTimer = 0.09f
        if (frost) enemy.slowTimer = 2.6f
        if (ignite) {
            enemy.burnTimer = 3.0f
            enemy.burnTickTimer = 0.35f
        }
        if (vampiric && isCrit) {
            hp = min(maxHp, hp + 2)
        }
        floatingTexts.add(
            FloatingText(
                x = enemy.x + (rng.nextFloat() - 0.5f) * 18f,
                y = enemy.y - enemy.radius - 6f,
                text = if (isCrit) "$dmg!" else "$dmg",
                colorHex = if (isCrit) 0xFFFFB830.toInt() else 0xFFF2F0FF.toInt(),
                isCrit = isCrit,
                life = 0.65f
            )
        )
        if (isCrit) screenShake = max(screenShake, 2.5f)
    }

    private fun triggerChainLightning(source: EnemyEntity, chainDmg: Int) {
        val next = enemies.firstOrNull { it.id != source.id && it.hp > 0 && hypot(it.x - source.x, it.y - source.y) < 230f }
            ?: return
        next.hp -= chainDmg
        next.hitFlashTimer = 0.09f
        lightningBolts.add(LightningBoltFx(source.x, source.y, next.x, next.y, 0xFF00F0FF.toInt(), 0.18f))
        floatingTexts.add(FloatingText(next.x, next.y - next.radius, "$chainDmg", 0xFF00F0FF.toInt(), false, 0.5f))
    }

    private fun onEnemyKilled(e: EnemyEntity) {
        kills++
        score += e.scoreValue.toLong()
        spawnBurst(e.x, e.y, if (e.isBoss) 0xFFFFB830.toInt() else 0xFFFF2E63.toInt(), if (e.isBoss) 32 else 12)
        if (e.isBoss) screenShake = 12f

        // Relic kill-vampirism
        if (relicVampPer4Kills > 0) {
            killsSinceVamp++
            if (killsSinceVamp >= 4) {
                killsSinceVamp = 0
                hp = min(maxHp, hp + relicVampPer4Kills)
                energy = min(maxEnergy, energy + 15)
            }
        }

        // Drops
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

    private fun damagePlayer(amount: Int) {
        if (invulnTimer > 0f || runSummary != null) return
        invulnTimer = 0.52f
        shieldRegenDelay = 3.2f
        screenShake = 6f

        var rem = amount
        if (shield > 0) {
            val absorbed = min(shield, rem)
            shield -= absorbed
            rem -= absorbed
        }
        if (rem > 0) {
            hp = (hp - rem).coerceAtLeast(0)
            floatingTexts.add(FloatingText(playerX, playerY - 28f, "-$rem", 0xFFFF2E63.toInt(), true, 0.7f))
        } else {
            floatingTexts.add(FloatingText(playerX, playerY - 28f, "护盾抵挡", 0xFF38BDF8.toInt(), false, 0.6f))
        }

        if (hp <= 0) {
            finishRun(victory = false)
        }
    }

    private fun updatePickups(dt: Float) {
        val magnetRadius = if (petSpec.abilityType == PetAbilityType.ARCANE_BOLT) 230f else 155f
        val iter = pickups.iterator()
        while (iter.hasNext()) {
            val item = iter.next()
            val dx = playerX - item.x
            val dy = playerY - item.y
            val dist = hypot(dx, dy)
            if (dist < magnetRadius && dist > 1f) {
                val pull = 420f * dt
                item.x += (dx / dist) * pull
                item.y += (dy / dist) * pull
            }
            if (dist < 26f) {
                when (item.kind) {
                    PickupKind.GOLD -> {
                        gold += item.amount
                        score += item.amount * 5L
                    }
                    PickupKind.ENERGY -> energy = min(maxEnergy, energy + item.amount)
                    PickupKind.HEAL -> {
                        hp = min(maxHp, hp + item.amount)
                        floatingTexts.add(FloatingText(playerX, playerY - 30f, "+${item.amount} HP", 0xFF2EE59D.toInt(), false, 0.65f))
                    }
                    PickupKind.SHARD -> {
                        val gained = (item.amount * meta.shardBonusMult).toInt().coerceAtLeast(1)
                        runShards += gained
                        floatingTexts.add(FloatingText(playerX, playerY - 30f, "+$gained 魂晶", 0xFFB366FF.toInt(), false, 0.65f))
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
            if (p.life <= 0f) pIter.remove()
        }
        val tIter = floatingTexts.iterator()
        while (tIter.hasNext()) {
            val t = tIter.next()
            t.life -= dt
            t.y -= 42f * dt
            if (t.life <= 0f) tIter.remove()
        }
    }

    private fun checkWaveProgression() {
        if (enemies.isNotEmpty() || floorCleared) return
        if (!waveCleared) {
            waveCleared = true
            if (wave < totalWaves) {
                spawnWave(wave + 1)
                return
            }
            // Floor cleared! Spawn chest, random event shrine, and portal
            floorCleared = true
            score += (500L * floor)
            runShards += (15 + floor * 6)
            props.add(InteractiveProp("chest_$floor", "chest", "尖塔秘宝箱", worldWidth * 0.36f, worldHeight * 0.44f))
            props.add(InteractiveProp("shrine_$floor", "shrine", "奇遇祭坛", worldWidth * 0.64f, worldHeight * 0.44f))
            val portalLabel = if (mode == GameMode.CAMPAIGN && floor == 8) "通关传送门" else "下一层传送门"
            props.add(InteractiveProp("portal_$floor", "portal", portalLabel, worldWidth * 0.5f, worldHeight * 0.22f))
            showBanner("第 $floor 层已清空！开启宝箱/祭坛或进入传送门")
        }
    }

    private fun finishRun(victory: Boolean) {
        if (runSummary != null) return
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

    private fun spawnBurst(x: Float, y: Float, colorHex: Int, count: Int) {
        if (particles.size > 160) return
        repeat(count) {
            val a = rng.nextFloat() * (PI.toFloat() * 2f)
            val spd = 60f + rng.nextFloat() * 190f
            particles.add(
                ParticleFx(
                    x = x, y = y,
                    vx = cos(a) * spd, vy = sin(a) * spd,
                    size = 4f + rng.nextFloat() * 4f,
                    colorHex = colorHex,
                    life = 0.28f + rng.nextFloat() * 0.22f,
                    maxLife = 0.5f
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
        bannerTimer = 2.6f
    }

    fun snapshotHud(currentFps: Int): HudSnapshot {
        val boss = enemies.firstOrNull { it.isBoss }
        val drop = findNearbyWeaponDrop()
        val prop = findNearbyProp()
        val prompt = when {
            drop != null -> "拾取 ${drop.weapon.rarity.label}·${drop.weapon.template.name}"
            prop != null -> "互动：${prop.label}"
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
            mode = mode,
            score = score,
            kills = kills,
            gold = gold,
            runShards = runShards,
            weapons = weapons.toList(),
            activeWeaponIndex = activeWeaponIndex,
            skillCooldownRemaining = skillCooldown,
            skillCooldownTotal = (hero.skillCooldown * meta.skillCdrMult * (1f - relicCdrBonus).coerceAtLeast(0.4f)),
            skillActiveTimer = skillActiveTimer,
            dashCooldownRemaining = dashCooldown,
            bossName = if (boss != null) "${biome.name}·尖塔领主" else null,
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
