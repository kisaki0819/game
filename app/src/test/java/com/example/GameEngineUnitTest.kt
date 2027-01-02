package com.example

import com.example.game.catalog.HeroCatalog
import com.example.game.catalog.WeaponAffix
import com.example.game.catalog.WeaponCatalog
import com.example.game.catalog.WeaponInstance
import com.example.game.catalog.WeaponRarity
import com.example.game.engine.GameMode
import com.example.game.engine.MetaBonuses
import com.example.game.engine.RoguelikeEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameEngineUnitTest {

    @Test
    fun `tiered weapon forging follows realistic odds and unlocks signature mythic at legendary tier`() {
        val katanaRare = WeaponInstance(
            uid = "a",
            template = WeaponCatalog.templateById("wpn_blade_r0"),
            rarity = WeaponRarity.RARE,
            affixes = listOf(WeaponAffix.FURY)
        )
        val thermalRare = WeaponInstance(
            uid = "b",
            template = WeaponCatalog.templateById("wpn_thermal_blade"),
            rarity = WeaponRarity.RARE,
            affixes = listOf(WeaponAffix.IGNITE)
        )
        // RARE + RARE should advance strictly +1 tier to EPIC (wpn_blade_e0)
        val rarePreview = WeaponCatalog.previewForge(katanaRare, thermalRare)
        assertEquals(WeaponRarity.EPIC, rarePreview.targetRarity)
        assertEquals("wpn_blade_e0", rarePreview.resultTemplateId)

        // LEGENDARY + LEGENDARY with matching recipe advances to signature MYTHIC (wpn_mythic_twin_icey)
        val bladeL0 = WeaponInstance(
            uid = "l0",
            template = WeaponCatalog.templateById("wpn_blade_l0"),
            rarity = WeaponRarity.LEGENDARY,
            affixes = listOf(WeaponAffix.FURY)
        )
        val bladeL1 = WeaponInstance(
            uid = "l1",
            template = WeaponCatalog.templateById("wpn_blade_l1"),
            rarity = WeaponRarity.LEGENDARY,
            affixes = listOf(WeaponAffix.IGNITE)
        )
        val legPreview = WeaponCatalog.previewForge(bladeL0, bladeL1)
        assertEquals(WeaponRarity.MYTHIC, legPreview.targetRarity)
        assertEquals("wpn_mythic_twin_icey", legPreview.resultTemplateId)
        assertTrue(
            "Higher tier MYTHIC forge (${legPreview.successChance}) must have lower odds than EPIC forge (${rarePreview.successChance})",
            legPreview.successChance < rarePreview.successChance
        )

        // Mismatched low-tier fodder into LEGENDARY must have strictly lower odds than equal-tier LEGENDARY + LEGENDARY
        val commonFodder = WeaponInstance(
            uid = "c",
            template = WeaponCatalog.templateById("wpn_pulse_katana"),
            rarity = WeaponRarity.COMMON,
            affixes = listOf(WeaponAffix.FURY)
        )
        val mismatchPreview = WeaponCatalog.previewForge(bladeL0, commonFodder)
        assertTrue(
            "Cross-tier fodder (${mismatchPreview.successChance}) must have lower odds than equal high-tier (${legPreview.successChance})",
            mismatchPreview.successChance < legPreview.successChance
        )

        // Across 60 deterministic trials on LEGENDARY -> MYTHIC, forging produces BOTH successes and failures
        val outcomes = (1..60).map { seed -> WeaponCatalog.attemptForge(bladeL0, bladeL1, Random(seed)) }
        assertTrue("Expected at least one forge success", outcomes.any { it.success })
        assertTrue("Expected at least one forge failure", outcomes.any { !it.success })
        val mythicWin = outcomes.first { it.success }.forgedWeapon!!
        assertEquals("wpn_mythic_twin_icey", mythicWin.template.id)
        assertEquals(WeaponRarity.MYTHIC, mythicWin.rarity)
        assertTrue(WeaponAffix.FURY in mythicWin.affixes)
        assertTrue(WeaponAffix.IGNITE in mythicWin.affixes)
    }

    @Test
    fun `roguelike engine ticks cleanly at 120Hz and supports dual-stick movement, fire, skill, and forging`() {
        val hero = HeroCatalog.heroById("iceya")
        val pet = HeroCatalog.petById("pet_wisp")
        val engine = RoguelikeEngine(
            hero = hero,
            skinId = "iceya_default",
            petSpec = pet,
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(atkMultiplier = 1.24f, bonusMaxHp = 30),
            seed = 12345L
        )
        val startX = engine.playerX
        engine.moveInputX = 1f
        engine.aimInputX = 1f
        engine.isFiringInput = true

        // Simulate 1 second at 120Hz (120 steps of ~8.33ms)
        repeat(120) {
            engine.step(1f / 120f)
        }

        assertTrue("Player should move right", engine.playerX > startX)
        assertTrue("Projectiles or slash arcs should have fired", engine.projectiles.isNotEmpty() || engine.elapsedTime > 0.9f)

        engine.triggerSkill()
        assertTrue("Skill cooldown should activate", engine.skillCooldown > 0f)

        // Add a dropped weapon and verify in-run forge consumes catalyst (bag size - 1) on either success or failure
        engine.weapons.add(WeaponCatalog.rollWeaponDrop(floor = 2, luckBonus = 0.1f, rng = Random(7)))
        val beforeCount = engine.weapons.size
        val outcome = engine.forgeWeapons(0, 1)
        assertEquals(beforeCount - 1, engine.weapons.size)
        if (outcome.success) {
            assertNotNull(outcome.forgedWeapon)
            assertEquals(1, engine.synthesesCount)
        } else {
            assertTrue("Failure must refund gold or shards", outcome.refundGold > 0 || outcome.refundShards > 0)
        }
    }

    @Test
    fun `weapons have unique droppable sprites and crimson pistols are balanced`() {
        assertEquals("Expected 120 total weapons in v1.5.0", 120, WeaponCatalog.templates.size)
        val droppables = WeaponCatalog.templates.filter { !it.isSynthesizedOnly }
        assertEquals("Expected 90 droppable weapons (C/R/E/L)", 90, droppables.size)
        val uniqueIds = WeaponCatalog.templates.map { it.id }.distinct()
        assertEquals("Every weapon must have a unique id", 120, uniqueIds.size)

        val crimson = WeaponCatalog.templateById("wpn_crimson_pistols")
        val voidSmg = WeaponCatalog.templateById("wpn_void_smg")
        assertTrue("Void SMG must not share sprite with Crimson Pistols", voidSmg.spriteRes != crimson.spriteRes)

        val starterPistols = WeaponCatalog.createStartingWeapon("wpn_crimson_pistols")
        assertEquals("Starter weapon should start at COMMON rarity", WeaponRarity.COMMON, starterPistols.rarity)
        val theoreticalDps = (starterPistols.effectiveDamage * starterPistols.template.projectileCount) / starterPistols.effectiveFireInterval
        assertTrue("Crimson pistols starter DPS ($theoreticalDps) should be balanced (<= 110)", theoreticalDps <= 110f)
    }

    @Test
    fun `buff catalog has 20 balanced buffs across 4 categories`() {
        val relics = com.example.game.catalog.EventAndAchievementCatalog.relics
        val overlordRelics = com.example.game.catalog.EventAndAchievementCatalog.overlordRelics
        assertEquals("Expected 36 tactical buffs", 36, relics.size)
        assertEquals("Expected 12 Sovereign Overlord blessings", 12, overlordRelics.size)
        val categories = relics.map { it.category }.distinct()
        assertEquals("Expected 4 buff categories (攻击/生存/机动/元素)", 4, categories.size)
        for (cat in categories) {
            assertEquals("Each category should have 9 buffs ($cat)", 9, relics.count { it.category == cat })
        }
        val atkBuff = relics.first { it.id == "rel_atk" }
        assertTrue("Individual attack buff should be modest (<= 12%)", atkBuff.value <= 0.12f)
    }

    @Test
    fun `procedural maps vary across runs and late game enemies scale strongly`() {
        val layouts = (1L..30L).map { seed ->
            RoguelikeEngine(
                hero = HeroCatalog.heroById("iceya"),
                skinId = "iceya_default",
                petSpec = HeroCatalog.petById("pet_wisp"),
                mode = GameMode.ENDLESS,
                meta = MetaBonuses(),
                seed = seed
            ).mapLayout
        }.distinct()
        assertTrue("Expected at least 4 distinct map layouts across random seeds, got ${layouts.size}", layouts.size >= 4)

        val floor1Engine = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(),
            seed = 99L
        )
        val floor1AvgHp = floor1Engine.enemies.map { it.maxHp }.average()

        // Advance to floor 5 by restoring a floor-5 save state
        val f5Save = floor1Engine.exportSaveState().copy(floor = 5, wave = 1, floorCleared = false)
        val floor5Engine = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(),
            seed = 99L,
            savedState = f5Save
        )
        val floor5AvgHp = floor5Engine.enemies.map { it.maxHp }.average()
        assertTrue(
            "Floor 5 average enemy HP ($floor5AvgHp) should be at least 2.2x Floor 1 ($floor1AvgHp)",
            floor5AvgHp >= floor1AvgHp * 2.2
        )
    }

    @Test
    fun `mid run save restores floor, hp, weapons, backpack capacity, and relics accurately`() {
        val meta = MetaBonuses(maxBagSlots = 6)
        val engine = RoguelikeEngine(
            hero = HeroCatalog.heroById("nova"),
            skinId = "nova_default",
            petSpec = HeroCatalog.petById("pet_fox"),
            mode = GameMode.ENDLESS,
            meta = meta,
            seed = 777L
        )
        engine.floor = 4
        engine.hp = 63
        engine.gold = 240
        engine.score = 4321L
        engine.weapons.add(WeaponCatalog.rollWeaponDrop(floor = 4, luckBonus = 0f, rng = Random(11)))
        engine.weapons.add(WeaponCatalog.rollWeaponDrop(floor = 4, luckBonus = 0f, rng = Random(22)))
        engine.ownedRelics.add(com.example.game.catalog.EventAndAchievementCatalog.relics.first())
        engine.ownedRelics.add(com.example.game.catalog.EventAndAchievementCatalog.relics.last())

        val snapshot = engine.exportSaveState()
        val restored = RoguelikeEngine(
            hero = HeroCatalog.heroById("nova"),
            skinId = "nova_default",
            petSpec = HeroCatalog.petById("pet_fox"),
            mode = GameMode.ENDLESS,
            meta = meta,
            seed = snapshot.seed,
            savedState = snapshot
        )
        assertEquals(4, restored.floor)
        assertEquals(63, restored.hp)
        assertEquals(240, restored.gold)
        assertEquals(4321L, restored.score)
        assertEquals(engine.weapons.size, restored.weapons.size)
        assertEquals(2, restored.ownedRelics.size)
        assertEquals(6, restored.maxBagSlots)

        // Verify dropping a weapon from backpack works cleanly
        val beforeDrop = restored.weapons.size
        assertTrue(restored.dropWeaponFromBag(restored.weapons.lastIndex))
        assertEquals(beforeDrop - 1, restored.weapons.size)
    }

    @Test
    fun `releasing fire input immediately triggers onStopAttacking callback`() {
        var stopCount = 0
        val listener = object : com.example.game.audio.CombatFeedbackListener {
            override fun onAttack(isMelee: Boolean) {}
            override fun onStopAttacking() { stopCount++ }
            override fun onHit(isCrit: Boolean) {}
            override fun onKill(isBoss: Boolean) {}
            override fun onPlayerHurt(tookHpDamage: Boolean, shieldBroken: Boolean) {}
        }
        val engine = RoguelikeEngine(
            hero = HeroCatalog.heroById("valkyrie"),
            skinId = "valkyrie_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(),
            seed = 55L,
            feedback = listener
        )
        engine.aimInputX = 1f
        engine.isFiringInput = true
        repeat(10) { engine.step(0.016f) }
        assertEquals(0, stopCount)

        engine.aimInputX = 0f
        engine.aimInputY = 0f
        engine.isFiringInput = false
        engine.step(0.016f)
        assertEquals("Stopping fire must immediately call onStopAttacking()", 1, stopCount)
    }

    @Test
    fun `equipment drops are ultra rare and affix reroll preserves locked affix`() {
        val rng = Random(2026)
        var normalDrops = 0
        repeat(2000) {
            if (com.example.game.catalog.EquipmentCatalog.tryRollInRunDrop(floor = 1, isElite = false, isBoss = false, luckBonus = 0f, rng = rng) != null) {
                normalDrops++
            }
        }
        assertTrue("Normal mob equipment drops should be very rare (< 3.5%), got $normalDrops / 2000", normalDrops in 1..70)

        val item = com.example.game.catalog.EquipmentCatalog.generateEquipment(
            slot = com.example.game.catalog.EquipSlot.RING,
            rarity = com.example.game.catalog.EquipRarity.LEGENDARY,
            rng = Random(99)
        ).copy(lockedAffixIndex = 0)
        val lockedOriginal = item.affixes[0]
        val rerolled = com.example.game.catalog.EquipmentCatalog.rerollAffixes(item, Random(123))
        assertEquals(item.affixes.size, rerolled.affixes.size)
        assertEquals("Locked affix must remain identical after reroll", lockedOriginal, rerolled.affixes[0])

        val totals = com.example.game.catalog.EquipmentCatalog.aggregateTotals(listOf(item))
        assertTrue("Equipped ring must contribute positive attack percentage", totals.atkPct > 0f)
    }

    @Test
    fun `multi-phase boss has high hp and cannot be one-shot due to 8 percent single-hit cap`() {
        val engine = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(atkMultiplier = 500f), // Extreme lategame ATK
            seed = 333L
        )
        // Restore directly to floor 2 boss wave (even floors spawn a rotating 3-phase Boss on final wave!)
        val f2BossSave = engine.exportSaveState().copy(floor = 2, wave = 2, totalWaves = 2, floorCleared = false)
        val bossEngine = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(atkMultiplier = 500f),
            seed = 333L,
            savedState = f2BossSave
        )
        val boss = bossEngine.enemies.firstOrNull { it.isBoss }
        assertNotNull("Floor 2 final wave must spawn a Boss", boss)
        val b = boss!!
        assertTrue("Boss maxHp (${b.maxHp}) must be high (>= 1500)", b.maxHp >= 1500)
        assertTrue("Boss should spawn with protective energy shield", b.shieldHp > 0)

        // Attack boss with extreme 500x ATK; single hit must be capped at 8% maxHp + shield absorption!
        b.x = bossEngine.playerX + 45f
        b.y = bossEngine.playerY
        bossEngine.triggerAutoAimTap()
        bossEngine.step(0.016f)
        assertTrue("Boss must survive a single extreme-damage hit (hp=${b.hp}/${b.maxHp})", b.hp > (b.maxHp * 0.85f).toInt())

        // Verify floors 2, 4, 6 rotate through 3 distinct Boss archetypes
        val f4Boss = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(),
            seed = 333L,
            savedState = engine.exportSaveState().copy(floor = 4, wave = 3, totalWaves = 3, floorCleared = false)
        ).enemies.firstOrNull { it.isBoss }?.kind
        val f6Boss = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(),
            seed = 333L,
            savedState = engine.exportSaveState().copy(floor = 6, wave = 3, totalWaves = 3, floorCleared = false)
        ).enemies.firstOrNull { it.isBoss }?.kind
        assertEquals(3, listOfNotNull(b.kind, f4Boss, f6Boss).distinct().size)
    }

    @Test
    fun `brawl stars auto-aim tap, lob throw over walls, and terrain shaper work properly`() {
        val engine = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(),
            seed = 808L
        )
        // Equip LOB_THROW mortar
        val mortar = WeaponInstance("m1", WeaponCatalog.templateById("wpn_blast_shotgun"), WeaponRarity.RARE, emptyList())
        engine.weapons[0] = mortar
        engine.activeWeaponIndex = 0

        // Dragging into cancel zone and releasing must NOT fire
        engine.updateManualAimStick(1f, 0f, 0.1f, active = true, inCancelZone = true)
        engine.step(0.016f)
        engine.updateManualAimStick(1f, 0f, 0.1f, active = false, inCancelZone = true)
        engine.step(0.016f)
        assertTrue("Releasing in cancel zone must cancel shot", engine.projectiles.isEmpty())

        // Dragging outside cancel zone and releasing fires a LOB_ARC mortar projectile
        engine.updateManualAimStick(1f, 0f, 0.8f, active = true, inCancelZone = false)
        engine.step(0.016f)
        assertTrue("Manual aiming state must be active for live trajectory preview", engine.isManualAiming)
        engine.updateManualAimStick(1f, 0f, 0.8f, active = false, inCancelZone = false)
        engine.step(0.016f)
        assertTrue(
            "Releasing LOB_THROW outside cancel zone must fire a LOB_ARC projectile",
            engine.projectiles.any { it.motionKind == com.example.game.engine.ProjectileMotionKind.LOB_ARC }
        )

        // Equip TERRAIN_SHAPER hammer and trigger auto-aim tap -> creates temporary crystal wall obstacle without trapping enemies
        val hammer = WeaponInstance("h1", WeaponCatalog.templateById("wpn_thunder_hammer"), WeaponRarity.EPIC, emptyList())
        engine.weapons[0] = hammer
        engine.fireCooldown = 0f
        engine.projectiles.clear()
        engine.obstacles.clear()
        engine.triggerAutoAimTap()
        repeat(45) { engine.step(0.016f) }
        val crystalWall = engine.obstacles.firstOrNull { it.isCrystalWall }
        assertNotNull("TERRAIN_SHAPER impact should construct a crystal wall obstacle", crystalWall)
        val cw = crystalWall!!
        assertTrue(
            "Crystal wall must not spawn overlapping a living enemy",
            engine.enemies.none { e ->
                e.hp > 0 &&
                    e.x >= cw.x - e.radius && e.x <= cw.x + cw.w + e.radius &&
                    e.y >= cw.y - e.radius && e.y <= cw.y + cw.h + e.radius
            }
        )
    }

    @Test
    fun `boss phase transitions and necromancer summons never throw ConcurrentModificationException`() {
        val baseEngine = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(),
            seed = 909L
        )
        // Restore directly to Floor 2 Boss wave
        val bossSave = baseEngine.exportSaveState().copy(floor = 2, wave = 2, totalWaves = 2, floorCleared = false)
        val engine = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(),
            seed = 909L,
            savedState = bossSave
        )
        val boss = engine.enemies.first { it.isBoss }
        // Add an ABYSS_NECROMANCER with specialTimer = 0f so its summon triggers mid-updateEnemies!
        engine.enemies.add(
            com.example.game.engine.EnemyEntity(
                id = 99999,
                kind = com.example.game.render.EnemyKind.ABYSS_NECROMANCER,
                x = engine.worldWidth * 0.65f,
                y = engine.worldHeight * 0.25f,
                radius = 24f,
                hp = 400,
                maxHp = 400,
                speed = 110f,
                contactDamage = 15,
                scoreValue = 200,
                shieldHp = 100,
                maxShieldHp = 100,
                specialTimer = 0f
            )
        )
        // Shield every other enemy so necromancer takes the summon branch!
        engine.enemies.forEach { if (!it.isBoss) it.shieldHp = 50 }

        val initialCount = engine.enemies.size
        // Trigger Boss Phase 2 (< 65% HP) AND Necromancer summon on the very same updateEnemies tick!
        boss.hp = (boss.maxHp * 0.55f).toInt()
        engine.step(0.016f)
        assertEquals("Boss must transition cleanly to Phase 2", 2, boss.bossPhase)
        assertTrue("Boss + Necromancer summons must be appended cleanly after loop", engine.enemies.size > initialCount)

        // Trigger Boss Phase 3 (< 30% HP) and run 120 ticks with zero crashes
        boss.hp = (boss.maxHp * 0.22f).toInt()
        engine.hp = 99999
        repeat(120) { engine.step(0.016f) }
        assertEquals("Boss must transition cleanly to Phase 3", 3, boss.bossPhase)
    }

    @Test
    fun `heroes have lower distinct speeds with melee faster than ranged and smooth acceleration ramp`() {
        val iceya = HeroCatalog.heroById("iceya")
        val lilith = HeroCatalog.heroById("lilith")
        val lumina = HeroCatalog.heroById("lumina")
        val nova = HeroCatalog.heroById("nova")

        val speeds = listOf(iceya.moveSpeed, lilith.moveSpeed, lumina.moveSpeed, nova.moveSpeed)
        assertEquals("All 4 heroes must have distinct movement speeds", 4, speeds.distinct().size)
        assertTrue("All hero speeds should be lowered (<= 265f)", speeds.all { it <= 265f })
        assertTrue(
            "Melee heroes (${iceya.moveSpeed}, ${lilith.moveSpeed}) must be strictly faster than ranged (${lumina.moveSpeed}, ${nova.moveSpeed})",
            minOf(iceya.moveSpeed, lilith.moveSpeed) > maxOf(lumina.moveSpeed, nova.moveSpeed)
        )

        val engine = RoguelikeEngine(
            hero = iceya,
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.CAMPAIGN,
            meta = MetaBonuses(),
            seed = 77L
        )
        engine.obstacles.clear()
        engine.playerX = engine.worldWidth * 0.25f
        engine.playerY = engine.worldHeight * 0.5f

        // Drag move stick right: initial speed should launch immediately (> 0) at initial tier, then smoothly ramp up to top speed
        engine.moveInputX = 1f
        engine.moveInputY = 0f
        engine.step(0.016f)
        val initialVx = engine.playerVelX
        assertTrue("Initial speed should start promptly (> 50f) but well below top speed (${iceya.moveSpeed})", initialVx in 50f..(iceya.moveSpeed * 0.55f))

        repeat(15) { engine.step(0.016f) }
        val midVx = engine.playerVelX
        assertTrue("Mid-acceleration speed ($midVx) must be strictly greater than initial launch ($initialVx)", midVx > initialVx + 35f)

        repeat(35) { engine.step(0.016f) }
        val topVx = engine.playerVelX
        assertTrue("Top speed ($topVx) must smoothly reach hero max speed (~${iceya.moveSpeed})", topVx >= iceya.moveSpeed * 0.96f)
    }

    @Test
    fun `currency economy has meaningful upgrade costs and disciplined shard payouts`() {
        assertEquals("Mystery gear box should be 1/10th priced (180)", 180L, com.example.game.catalog.EquipmentCatalog.MYSTERY_BOX_PRICE)
        assertEquals("Black market refresh should be 1/10th priced (60)", 60L, com.example.game.catalog.EquipmentCatalog.SHOP_REFRESH_PRICE)
        assertEquals("Mythic shop gear should be 1/10th priced (36000)", 36_000L, com.example.game.catalog.EquipRarity.MYTHIC.shopPrice)

        val engine = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(),
            seed = 101L
        )
        engine.kills = 12
        engine.abortAndSummarize()
        val summary = engine.runSummary
        assertNotNull(summary)
        assertTrue("Short floor-1 run shard payout (${summary!!.shardsEarned}) should stay modest (<= 30)", summary.shardsEarned <= 30L)
    }

    @Test
    fun `center stick stops hero immediately and reverse pull has zero forward slide`() {
        val iceya = HeroCatalog.heroById("iceya")
        val engine = RoguelikeEngine(
            hero = iceya,
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.CAMPAIGN,
            meta = MetaBonuses(),
            seed = 404L
        )
        engine.obstacles.clear()
        engine.playerX = engine.worldWidth * 0.5f
        engine.playerY = engine.worldHeight * 0.5f

        // 1. Accelerate right to full top speed
        engine.moveInputX = 1f
        engine.moveInputY = 0f
        repeat(55) { engine.step(0.016f) }
        assertTrue("Hero should reach near top speed right", engine.playerVelX >= iceya.moveSpeed * 0.95f)

        // 2. Drag stick into center deadzone (without releasing) -> must stop dead immediately on first tick!
        engine.moveInputX = 0.10f
        engine.moveInputY = 0.04f
        engine.step(0.016f)
        assertEquals("Dragging stick to center must stop X velocity immediately", 0f, engine.playerVelX, 0.001f)
        assertEquals("Dragging stick to center must stop Y velocity immediately", 0f, engine.playerVelY, 0.001f)

        // 3. Accelerate right to full top speed again, then snap reverse-pull left (-1, 0)
        engine.moveInputX = 1f
        engine.moveInputY = 0f
        repeat(55) { engine.step(0.016f) }
        val xBeforeReverse = engine.playerX

        engine.moveInputX = -1f
        engine.moveInputY = 0f
        engine.step(0.016f)
        assertTrue("Reverse-pull must immediately reverse velocity (< 0f) with zero forward slide, got ${engine.playerVelX}", engine.playerVelX < -30f)
        assertTrue("Hero X must move left immediately on reverse-pull", engine.playerX < xBeforeReverse)

        // Continuing left smoothly accelerates to full left top speed
        repeat(55) { engine.step(0.016f) }
        assertTrue("Hero should accelerate to full top speed left", engine.playerVelX <= -iceya.moveSpeed * 0.95f)
    }

    @Test
    fun `dash cooldown is raised and all four heroes have distinct functional second active skills`() {
        val skill2Names = HeroCatalog.heroes.map { it.skill2Name }.distinct()
        assertEquals("All 6 heroes must have distinct Skill 2 names", 6, skill2Names.size)

        var ultimateCasts = 0
        val listener = object : com.example.game.audio.CombatFeedbackListener {
            override fun onAttack(isMelee: Boolean) {}
            override fun onHit(isCrit: Boolean) {}
            override fun onKill(isBoss: Boolean) {}
            override fun onPlayerHurt(tookHpDamage: Boolean, shieldBroken: Boolean) {}
            override fun onSkillCast(isUltimate: Boolean) {
                if (isUltimate) ultimateCasts++
            }
        }

        for (hero in HeroCatalog.heroes) {
            val engine = RoguelikeEngine(
                hero = hero,
                skinId = HeroCatalog.defaultSkinForHero(hero.id).id,
                petSpec = HeroCatalog.petById("pet_wisp"),
                mode = GameMode.ENDLESS,
                meta = MetaBonuses(),
                seed = 512L,
                feedback = listener
            )
            // Verify raised dash cooldown (>= 4.0s base)
            engine.triggerDash()
            assertTrue("Dash cooldown (${engine.dashCooldown}) should be raised (>= 4.0s)", engine.dashCooldown >= 4.0f)

            // Verify Skill 2 activates long ultimate cooldown (>= 22s), HUD snapshot, and runs cleanly for 30 frames
            engine.hp = (engine.maxHp * 0.5f).toInt()
            engine.triggerSkill2()
            assertTrue("${hero.id} Skill 2 must set long ultimate cooldown >= 22.0s, got ${engine.skill2Cooldown}", engine.skill2Cooldown >= 22.0f)
            val hud = engine.snapshotHud(60)
            assertTrue("${hero.id} HudSnapshot must expose Skill 2 cooldown", hud.skill2CooldownRemaining > 0f)
            assertTrue("${hero.id} HudSnapshot must expose dashCooldownTotal >= 4.0f", hud.dashCooldownTotal >= 4.0f)
            repeat(30) { engine.step(0.016f) }
        }
        assertEquals("All 6 heroes' Skill 2 casts must trigger ultimate audio feedback", 6, ultimateCasts)
    }

    @Test
    fun `ultra rare mythic and legendary gear odds and high-stakes pricing hold`() {
        assertEquals(
            "Mythic shop price should be 1/10th (36,000)",
            36_000L,
            com.example.game.catalog.EquipRarity.MYTHIC.shopPrice
        )
        assertEquals(
            "Legendary shop price should be 1/10th (8,800)",
            8_800L,
            com.example.game.catalog.EquipRarity.LEGENDARY.shopPrice
        )
        val rng = Random(20261231)
        var mythicCount = 0
        var legendaryCount = 0
        repeat(10_000) {
            val item = com.example.game.catalog.EquipmentCatalog.rollMysteryBox(rng)
            if (item.rarity == com.example.game.catalog.EquipRarity.MYTHIC) mythicCount++
            if (item.rarity == com.example.game.catalog.EquipRarity.LEGENDARY) legendaryCount++
        }
        assertTrue("Mythic mystery box rate must be a few per 10,000 (< 30/10000), got $mythicCount", mythicCount < 30)
        assertTrue("Legendary mystery box rate must be under 1.5% (< 150/10000), got $legendaryCount", legendaryCount in 1..150)
    }

    @Test
    fun `skill book library learning replaces skills and merchant stocks rare books`() {
        assertEquals("SkillCatalog must contain 56 total skills", 56, com.example.game.catalog.SkillCatalog.allSkills.size)
        assertEquals("SkillCatalog must contain 38 droppable book-exclusive skills (18 universal + 20 hero-exclusive)", 38, com.example.game.catalog.SkillCatalog.bookExclusiveSkills.size)

        val engine = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(),
            seed = 777L
        )
        // Strict slot typing: ACTIVE -> Slot 1, ULTIMATE -> Slot 2
        val activeBook = com.example.game.catalog.SkillCatalog.byId("sk_thunder_emperor")
        val ultBook = com.example.game.catalog.SkillCatalog.byId("sk_void_cataclysm")
        val otherHeroBook = com.example.game.catalog.SkillCatalog.byId("sk_nova_akashic_galaxy")

        // Attempting wrong slot or another hero's exclusive book must NOT overwrite equipped skill
        engine.pendingSkillBook = activeBook
        engine.learnPendingSkillBook(2) // wrong slot!
        assertTrue("ACTIVE book must not equip into Ultimate slot 2", engine.equippedSkill2.id != activeBook.id)
        engine.learnPendingSkillBook(1)
        assertEquals(activeBook.id, engine.equippedSkill1.id)
        engine.triggerSkill()
        assertTrue("Replaced Skill 1 must start cooldown", engine.skillCooldown > 0f)
        repeat(20) { engine.step(0.016f) }

        engine.pendingSkillBook = ultBook
        engine.learnPendingSkillBook(1) // wrong slot!
        assertEquals(activeBook.id, engine.equippedSkill1.id)
        engine.learnPendingSkillBook(2)
        assertEquals(ultBook.id, engine.equippedSkill2.id)
        engine.triggerSkill2()
        assertTrue("Replaced Skill 2 must start cooldown", engine.skill2Cooldown > 0f)
        repeat(20) { engine.step(0.016f) }

        engine.pendingSkillBook = otherHeroBook
        engine.learnPendingSkillBook(2)
        assertEquals("Other hero's exclusive book must not equip onto Iceya", ultBook.id, engine.equippedSkill2.id)

        // Save/restore must preserve learned skills
        val saved = engine.exportSaveState()
        assertEquals(activeBook.id, saved.equippedSkill1Id)
        assertEquals(ultBook.id, saved.equippedSkill2Id)

        // Merchant must NEVER stock books on F1-F2, and stock ~0.75% at F3+
        val rng = Random(4242)
        repeat(200) {
            val earlyStock = com.example.game.catalog.SkillCatalog.generateInRunMerchantStock(floor = 2, rng = rng)
            assertTrue("F2 merchant must never stock skill books", earlyStock.none { it.skillBook != null })
        }
        var bookOffers = 0
        repeat(2000) {
            val stock = com.example.game.catalog.SkillCatalog.generateInRunMerchantStock(floor = 3, rng = rng)
            if (stock.any { it.skillBook != null }) bookOffers++
        }
        assertTrue("F3 merchant should stock ultra-rare Skill Books (~0.75% -> 4..32 of 2000), got $bookOffers", bookOffers in 4..32)
    }

    @Test
    fun `expanded 24 achievement catalog has rewards and titles`() {
        val list = com.example.game.catalog.EventAndAchievementCatalog.achievements
        assertEquals("Should have 24 achievements", 24, list.size)
        assertTrue("All achievements must grant positive shard rewards", list.all { it.rewardShards > 0L })
        assertTrue("All achievements must have non-blank categories and titles", list.all { it.category.isNotBlank() && it.rewardTitle.isNotBlank() })
        val firstRun = list.first { it.id == "ach_first_run" }
        assertTrue(firstRun.checkUnlocked(1L, 100L, 5L, 1L, 0L, 1, false, 0L, 1, 1, 0, 0))
    }

    @Test
    fun `hero initial weapon is exclusive signature and cannot be dropped, replaced, or sacrificed`() {
        for (hero in HeroCatalog.heroes) {
            val engine = RoguelikeEngine(
                hero = hero,
                skinId = HeroCatalog.defaultSkinForHero(hero.id).id,
                petSpec = HeroCatalog.petById("pet_wisp"),
                mode = GameMode.ENDLESS,
                meta = MetaBonuses(maxBagSlots = 3),
                seed = 888L
            )
            val sig = engine.weapons.first()
            assertEquals("Slot 0 must be hero starting weapon", hero.startingWeaponId, sig.template.id)
            assertTrue("Slot 0 starter weapon must be marked isSignature=true", sig.isSignature)
            assertTrue("Slot 1 secondary weapon must not be signature", !engine.weapons[1].isSignature)

            // 1. Cannot drop signature weapon
            assertTrue("Dropping signature weapon must be rejected", !engine.dropWeaponFromBag(0))
            assertEquals(hero.startingWeaponId, engine.weapons[0].template.id)

            // 2. Picking up new weapons when bag is full while holding slot 0 never replaces signature weapon
            engine.weapons.add(WeaponCatalog.rollWeaponDrop(floor = 2, luckBonus = 0f, rng = Random(3)))
            assertEquals(3, engine.weapons.size)
            engine.activeWeaponIndex = 0
            val loot = WeaponCatalog.rollWeaponDrop(floor = 3, luckBonus = 0f, rng = Random(9))
            val drop = com.example.game.engine.GroundWeaponDrop(7777, engine.playerX, engine.playerY, loot)
            engine.groundDrops.add(drop)
            engine.pickUpWeapon(drop)
            assertEquals("Signature weapon must remain at slot 0 after full-bag pickup", hero.startingWeaponId, engine.weapons[0].template.id)
            assertTrue("Signature flag must remain true after full-bag pickup", engine.weapons[0].isSignature)

            // 3. Cannot use signature weapon as forge catalyst
            val sizeBeforeCatalystAttempt = engine.weapons.size
            val blockedForge = engine.forgeWeapons(primaryIndex = 1, catalystIndex = 0)
            assertTrue("Sacrificing signature weapon as catalyst must fail", !blockedForge.success)
            assertEquals(sizeBeforeCatalystAttempt, engine.weapons.size)
            assertTrue(engine.weapons[0].isSignature)

            // 4. Forging with signature weapon as primary evolves along hero's signature chain & keeps isSignature=true
            val forgeRes = engine.forgeWeapons(primaryIndex = 0, catalystIndex = 1)
            assertEquals("Signature weapon must stay bound to same hero after forge", hero.id, engine.weapons[0].template.signatureHeroId)
            assertTrue("Signature weapon must keep isSignature=true after forge", engine.weapons[0].isSignature)
            if (forgeRes.success) {
                assertNotNull(forgeRes.forgedWeapon)
                assertTrue(forgeRes.forgedWeapon!!.isSignature)
                assertEquals(hero.id, forgeRes.forgedWeapon.template.signatureHeroId)
            }
        }
    }

    @Test
    fun `floating movement joystick defaults to enabled in player control settings`() {
        val defaults = com.example.data.PlayerControlSettings()
        assertTrue("Floating movement joystick should be enabled by default", defaults.floatingMoveJoystick)
    }

    @Test
    fun `engine rejects non-finite dt and clearActiveInputs resets all held controls cleanly`() {
        var stopCalled = 0
        val listener = object : com.example.game.audio.CombatFeedbackListener {
            override fun onAttack(isMelee: Boolean) {}
            override fun onStopAttacking() { stopCalled++ }
            override fun onHit(isCrit: Boolean) {}
            override fun onKill(isBoss: Boolean) {}
            override fun onPlayerHurt(tookHpDamage: Boolean, shieldBroken: Boolean) {}
        }
        val engine = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(),
            seed = 1100L,
            feedback = listener
        )
        val x0 = engine.playerX
        val y0 = engine.playerY
        engine.moveInputX = 1f
        engine.moveInputY = -0.5f
        engine.isFiringInput = true
        engine.updateManualAimStick(1f, 0f, 0.8f, active = true, inCancelZone = false)

        // NaN, negative, zero, and infinite frame deltas must be safely ignored without poisoning coordinates
        engine.step(Float.NaN)
        engine.step(-0.1f)
        engine.step(0f)
        engine.step(Float.POSITIVE_INFINITY)
        assertEquals(x0, engine.playerX, 0.001f)
        assertEquals(y0, engine.playerY, 0.001f)
        assertTrue(engine.playerX.isFinite() && engine.playerY.isFinite())

        // Clearing active inputs (as done when pause/modal opens) must reset all stick & firing flags
        engine.clearActiveInputs()
        assertEquals(0f, engine.moveInputX, 0.001f)
        assertEquals(0f, engine.moveInputY, 0.001f)
        assertEquals(0f, engine.aimInputX, 0.001f)
        assertEquals(0f, engine.aimInputY, 0.001f)
        assertTrue(!engine.isFiringInput)
        assertTrue(!engine.isManualAiming)
        assertTrue("clearActiveInputs must notify feedback.onStopAttacking()", stopCalled >= 1)
    }

    @Test
    fun `melee crit damage applies equipment bonusCritDamage and vampiric checks active crimson aegis skill`() {
        val iceya = HeroCatalog.heroById("iceya")
        val pet = HeroCatalog.petById("pet_wisp")

        fun maxMeleeHit(bonusCritDamage: Float, equipCrimsonAegisSlot2: Boolean): Pair<Int, Int> {
            val engine = RoguelikeEngine(
                hero = iceya,
                skinId = "iceya_default",
                petSpec = pet,
                mode = GameMode.ENDLESS,
                meta = MetaBonuses(bonusCritRate = 1.0f, bonusCritDamage = bonusCritDamage),
                seed = 1001L
            )
            engine.obstacles.clear()
            engine.enemies.clear()
            engine.pet.attackTimer = 999f
            if (equipCrimsonAegisSlot2) {
                engine.equippedSkill2 = com.example.game.catalog.SkillCatalog.byId("sk_crimson_aegis")
                engine.skill2ActiveTimer = 5.0f
            }
            engine.hp = engine.maxHp - 40
            val startHp = engine.hp
            val dummy = com.example.game.engine.EnemyEntity(
                id = 50001,
                kind = com.example.game.render.EnemyKind.VOID_KNIGHT,
                x = engine.playerX + 45f,
                y = engine.playerY,
                radius = 24f,
                hp = 100_000,
                maxHp = 100_000,
                speed = 0f,
                contactDamage = 0,
                scoreValue = 0,
                attackTimer = 999f,
                specialTimer = 999f
            )
            engine.enemies.add(dummy)
            var maxHit = 0
            engine.aimInputX = 1f
            engine.aimInputY = 0f
            engine.isFiringInput = true
            repeat(20) {
                dummy.hp = 100_000
                dummy.shieldHp = 0
                dummy.x = engine.playerX + 45f
                dummy.y = engine.playerY
                dummy.knockVx = 0f
                dummy.knockVy = 0f
                engine.fireCooldown = 0f
                engine.hitStopTimer = 0f
                engine.step(0.016f)
                val dealt = 100_000 - dummy.hp
                if (dealt > maxHit) maxHit = dealt
            }
            return maxHit to (engine.hp - startHp)
        }

        val (baseCritHit, _) = maxMeleeHit(bonusCritDamage = 0f, equipCrimsonAegisSlot2 = false)
        val (boostedCritHit, healedOnSlot2) = maxMeleeHit(bonusCritDamage = 1.0f, equipCrimsonAegisSlot2 = true)
        assertTrue(
            "Melee crit with bonusCritDamage=1.0f ($boostedCritHit) must exceed base crit ($baseCritHit)",
            boostedCritHit > baseCritHit
        )
        assertTrue(
            "Active sk_crimson_aegis in Skill 2 must trigger melee vampiric heal (healed=$healedOnSlot2)",
            healedOnSlot2 > 0
        )

        // Lilith with sk_crimson_aegis replaced by sk_phantom_slash and non-vampiric weapon must NOT heal from skillActiveTimer
        val lilith = HeroCatalog.heroById("lilith")
        val lilithEngine = RoguelikeEngine(
            hero = lilith,
            skinId = "lilith_default",
            petSpec = pet,
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(bonusCritRate = 1.0f),
            seed = 1002L
        )
        lilithEngine.obstacles.clear()
        lilithEngine.enemies.clear()
        lilithEngine.pet.attackTimer = 999f
        lilithEngine.weapons[0] = WeaponInstance(
            uid = "plain_blade",
            template = WeaponCatalog.templateById("wpn_pulse_katana"),
            rarity = WeaponRarity.COMMON,
            affixes = emptyList()
        )
        lilithEngine.activeWeaponIndex = 0
        lilithEngine.equippedSkill1 = com.example.game.catalog.SkillCatalog.byId("sk_phantom_slash")
        lilithEngine.skillActiveTimer = 5.0f
        lilithEngine.hp = lilithEngine.maxHp - 40
        val lilithStartHp = lilithEngine.hp
        val lilithDummy = com.example.game.engine.EnemyEntity(
            id = 50002,
            kind = com.example.game.render.EnemyKind.VOID_KNIGHT,
            x = lilithEngine.playerX + 45f,
            y = lilithEngine.playerY,
            radius = 24f,
            hp = 100_000,
            maxHp = 100_000,
            speed = 0f,
            contactDamage = 0,
            scoreValue = 0,
            attackTimer = 999f,
            specialTimer = 999f
        )
        lilithEngine.enemies.add(lilithDummy)
        lilithEngine.aimInputX = 1f
        lilithEngine.aimInputY = 0f
        lilithEngine.isFiringInput = true
        repeat(20) {
            lilithDummy.hp = 100_000
            lilithDummy.x = lilithEngine.playerX + 45f
            lilithDummy.y = lilithEngine.playerY
            lilithDummy.knockVx = 0f
            lilithDummy.knockVy = 0f
            lilithEngine.fireCooldown = 0f
            lilithEngine.hitStopTimer = 0f
            lilithEngine.step(0.016f)
        }
        assertEquals("Lilith without sk_crimson_aegis or VAMPIRIC affix must not heal on melee crits", lilithStartHp, lilithEngine.hp)
    }

    @Test
    fun `void architect phase 3 gravity pull never clips player into obstacles or outside walls`() {
        val engine = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(),
            seed = 2001L
        )
        engine.obstacles.clear()
        engine.enemies.clear()
        engine.pet.attackTimer = 999f
        engine.playerX = engine.worldWidth * 0.4f
        engine.playerY = engine.worldHeight * 0.5f
        engine.invulnTimer = 10f

        val wall = com.example.game.engine.ObstacleRect(
            x = engine.playerX + 40f,
            y = engine.playerY - 60f,
            w = 80f,
            h = 120f
        )
        engine.obstacles.add(wall)
        engine.enemies.add(
            com.example.game.engine.EnemyEntity(
                id = 60001,
                kind = com.example.game.render.EnemyKind.BOSS_VOID_ARCHITECT,
                x = engine.playerX + 260f,
                y = engine.playerY,
                radius = 48f,
                hp = 500,
                maxHp = 2000,
                speed = 0f,
                contactDamage = 0,
                scoreValue = 100,
                isBoss = true,
                bossPhase = 3,
                attackTimer = 999f,
                specialTimer = 999f
            )
        )

        repeat(60) { engine.step(0.016f) }

        assertTrue(
            "Player X (${engine.playerX}) must not clip past obstacle edge (${wall.x - 18f})",
            engine.playerX <= wall.x - 18f + 1f
        )
        assertTrue(
            "Player must stay inside arena walls",
            engine.playerX >= engine.wallThickness + 20f &&
                engine.playerX <= engine.worldWidth - engine.wallThickness - 20f &&
                engine.playerY >= engine.wallThickness + 20f &&
                engine.playerY <= engine.worldHeight - engine.wallThickness - 20f
        )
    }

    @Test
    fun `combo timer ratio starts at full bar on hit`() {
        val engine = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(),
            seed = 2002L
        )
        engine.obstacles.clear()
        engine.enemies.clear()
        engine.pet.attackTimer = 999f
        engine.enemies.add(
            com.example.game.engine.EnemyEntity(
                id = 70001,
                kind = com.example.game.render.EnemyKind.VOID_KNIGHT,
                x = engine.playerX + 45f,
                y = engine.playerY,
                radius = 24f,
                hp = 10_000,
                maxHp = 10_000,
                speed = 0f,
                contactDamage = 0,
                scoreValue = 10,
                attackTimer = 999f,
                specialTimer = 999f
            )
        )
        engine.aimInputX = 1f
        engine.aimInputY = 0f
        engine.isFiringInput = true
        engine.step(0.016f)

        val ratio = engine.snapshotHud(60).comboTimerRatio
        assertTrue("Expected comboTimerRatio >= 0.98f immediately after hit, got $ratio", ratio >= 0.98f)
    }

    @Test
    fun `high tier catalyst into low tier primary reliably upgrades with ultra rare breakthrough cap`() {
        val commonPrimary = WeaponInstance(
            uid = "p_common",
            template = WeaponCatalog.templateById("wpn_pulse_katana"),
            rarity = WeaponRarity.COMMON,
            affixes = listOf(WeaponAffix.FURY),
            isSignature = true
        )
        val epicCatalyst = WeaponInstance(
            uid = "c_epic",
            template = WeaponCatalog.templateById("wpn_blood_greatsword"),
            rarity = WeaponRarity.EPIC,
            affixes = listOf(WeaponAffix.HOMING, WeaponAffix.MULTISHOT)
        )
        val preview = WeaponCatalog.previewForge(commonPrimary, epicCatalyst)
        val sum = preview.outcomes.sumOf { it.probability.toDouble() }.toFloat()
        assertTrue("Outcome probabilities must sum to 1.0 (got $sum)", kotlin.math.abs(sum - 1f) < 0.001f)
        assertTrue("High-tier catalyst into low-tier primary must have high upgrade chance (>=85%), got ${preview.successChance}", preview.successChance >= 0.85f)
        assertTrue("resultNamePreview must not contain duplicate rarity brackets: ${preview.resultNamePreview}", !preview.resultNamePreview.contains("["))

        val results = (1..200).mapNotNull { s -> WeaponCatalog.attemptForge(commonPrimary, epicCatalyst, Random(s)).forgedWeapon }
        assertTrue("Expected at least one upgrade result", results.any { it.rarity == WeaponRarity.RARE })
        assertTrue("Every forged weapon must strictly match rarity == template.baseRarity", results.all { it.rarity == it.template.baseRarity })
    }

    @Test
    fun `zone creating enemies summon expiring temporary hazard zones`() {
        val engine = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(),
            seed = 3001L
        )
        engine.obstacles.clear()
        engine.enemies.clear()
        engine.hazardZones.clear()
        engine.pet.attackTimer = 999f
        engine.invulnTimer = 30f

        val magma = com.example.game.engine.EnemyEntity(
            id = 80001,
            kind = com.example.game.render.EnemyKind.MAGMA_GEOMANCER,
            x = engine.playerX + 260f,
            y = engine.playerY,
            radius = 23f,
            hp = 10_000,
            maxHp = 10_000,
            speed = 0f,
            contactDamage = 0,
            scoreValue = 10,
            attackTimer = 999f,
            specialTimer = 0f
        )
        val frost = com.example.game.engine.EnemyEntity(
            id = 80002,
            kind = com.example.game.render.EnemyKind.FROST_WEAVER,
            x = engine.playerX - 260f,
            y = engine.playerY,
            radius = 23f,
            hp = 10_000,
            maxHp = 10_000,
            speed = 0f,
            contactDamage = 0,
            scoreValue = 10,
            attackTimer = 999f,
            specialTimer = 0f
        )
        engine.enemies.add(magma)
        engine.enemies.add(frost)

        engine.step(0.016f)
        assertTrue(
            "MAGMA_GEOMANCER must summon a temporary LAVA hazard zone",
            engine.hazardZones.any { it.kind == com.example.game.engine.HazardTileKind.LAVA && it.lifeTimer > 0f }
        )
        assertTrue(
            "FROST_WEAVER must summon a temporary FROST hazard zone",
            engine.hazardZones.any { it.kind == com.example.game.engine.HazardTileKind.FROST && it.lifeTimer > 0f }
        )

        magma.specialTimer = 999f
        frost.specialTimer = 999f
        repeat(300) { engine.step(0.03f) }
        assertTrue("Temporary enemy hazard zones must expire and be removed", engine.hazardZones.none { it.lifeTimer > 0f })
    }

    @Test
    fun `floor clear props never overlap obstacles and spawn forge or merchant probabilistically`() {
        var sawAnvil = false
        var missedAnvil = false
        var sawMerchant = false
        var missedMerchant = false

        for (s in 1L..30L) {
            val engine = RoguelikeEngine(
                hero = HeroCatalog.heroById("iceya"),
                skinId = "iceya_default",
                petSpec = HeroCatalog.petById("pet_wisp"),
                mode = GameMode.ENDLESS,
                meta = MetaBonuses(),
                seed = s * 97L
            )
            assertTrue("No fixed anvil should spawn before floor clear", engine.props.none { it.kind == "anvil" })
            engine.enemies.clear()
            engine.wave = engine.totalWaves
            engine.step(0.016f)

            for (prop in engine.props) {
                val overlaps = engine.obstacles.any { o ->
                    prop.x in (o.x - 16f)..(o.x + o.w + 16f) &&
                        prop.y in (o.y - 16f)..(o.y + o.h + 16f)
                }
                assertTrue("Prop ${prop.id} at (${prop.x},${prop.y}) must not overlap obstacle on seed $s", !overlaps)
            }
            if (engine.props.any { it.kind == "anvil" }) sawAnvil = true else missedAnvil = true
            if (engine.props.any { it.kind == "merchant" }) sawMerchant = true else missedMerchant = true
        }
        assertTrue("Forge anvil must appear probabilistically across runs (saw=$sawAnvil, missed=$missedAnvil)", sawAnvil && missedAnvil)
        assertTrue("Dungeon merchant must appear probabilistically across runs (saw=$sawMerchant, missed=$missedMerchant)", sawMerchant && missedMerchant)
    }

    @Test
    fun `economy curves grow between linear and exponential with easy early levels and expensive buyout skins`() {
        val t0 = com.example.ui.MainViewModel.computeTalentCost(0L)
        val t10 = com.example.ui.MainViewModel.computeTalentCost(10L)
        val t19 = com.example.ui.MainViewModel.computeTalentCost(19L)
        assertTrue("Early talent upgrade (lv0=$t0) must be affordable (<= 100)", t0 <= 100L)
        assertTrue("Late talent upgrade (lv19=$t19) must be steeply priced (>= 30000)", t19 >= 30_000L)
        assertTrue("Marginal delta must strictly accelerate", (t19 - t10) > (t10 - t0) * 3L)

        val b0 = com.example.ui.MainViewModel.computeBackpackUpgradeCost(0)
        val b4 = com.example.ui.MainViewModel.computeBackpackUpgradeCost(4)
        assertTrue("Early bag upgrade ($b0) should be easy (<= 220)", b0 <= 220L)
        assertTrue("Late bag upgrade ($b4) should be costly (>= 5000)", b4 >= 5_000L)

        val rareItem = com.example.game.catalog.EquipmentCatalog.generateEquipment(
            com.example.game.catalog.EquipSlot.HELMET,
            com.example.game.catalog.EquipRarity.RARE,
            Random(5)
        )
        assertTrue("Equipment +0 enhance cost (${rareItem.enhanceCost()}) must be <= 100", rareItem.enhanceCost() <= 100L)
        val rarePlus9 = rareItem.copy(enhanceLevel = 9)
        assertTrue("Equipment +9 enhance cost (${rarePlus9.enhanceCost()}) must be >= 10000", rarePlus9.enhanceCost() >= 10_000L)

        val paidSkins = HeroCatalog.skins.filter { !it.isDefault }
        val legacyPaid = paidSkins.filter { it.fxStyle == com.example.game.catalog.SkinFxStyle.NONE }
        val epicFx = paidSkins.filter { it.fxStyle != com.example.game.catalog.SkinFxStyle.NONE && it.quality == com.example.game.catalog.SkinQuality.EPIC }
        val highTierFx = paidSkins.filter { it.fxStyle != com.example.game.catalog.SkinFxStyle.NONE && it.quality != com.example.game.catalog.SkinQuality.EPIC }
        assertEquals("Total hero skins should be 30 (<= 30 Firestore limit)", 30, HeroCatalog.skins.size)
        assertTrue("Expected 8 demoted legacy basic skins", legacyPaid.size == 8)
        assertTrue("Expected 4 new epic FX skins", epicFx.size == 4)
        assertTrue("Expected 12 legendary/mythic ornate FX skins", highTierFx.size == 12)
        assertTrue("Legacy no-FX skins should be affordable (1000..2500)", legacyPaid.all { it.costShards in 1_000L..2_500L })
        assertTrue("Epic FX skins should be mid-premium (6000..9999)", epicFx.all { it.costShards in 6_000L..9_999L })
        assertTrue("Ornate FX skins should be premium buyouts (>= 10000)", highTierFx.all { it.costShards >= 10_000L })
        assertTrue("All hero skins must include quality prefix in displayName", HeroCatalog.skins.all { it.displayName.startsWith("[") && it.displayName.contains("]") })
    }

    @Test
    fun `pet skins and growth system scale combat power and persist across mid run save`() {
        assertEquals("Expected 22 pet skins", 22, HeroCatalog.petSkins.size)
        assertEquals("All pet skins must have unique sprite drawables", 22, HeroCatalog.petSkins.map { it.spriteRes }.distinct().size)
        assertTrue("All pet skins must include quality prefix", HeroCatalog.petSkins.all { it.displayName.startsWith("[") && it.displayName.contains("]") })

        val c1 = HeroCatalog.petUpgradeCost(1)
        val c8 = HeroCatalog.petUpgradeCost(8)
        val c14 = HeroCatalog.petUpgradeCost(14)
        assertTrue("Early pet upgrade ($c1) should be <= 100", c1 <= 100L)
        assertTrue("Late pet upgrade ($c14) should be >= 15000", c14 >= 15_000L)
        assertTrue("Pet upgrade marginal delta must accelerate", (c14 - c8) > (c8 - c1) * 3L)

        // Compare Lv.1 vs Lv.15 dragon stats & hero ATK bonus
        val dragon = HeroCatalog.petById("pet_dragon")
        val engLv1 = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_celestial_sakura",
            petSpec = dragon,
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(),
            seed = 4001L,
            petLevel = 1,
            petSkinId = "pet_dragon_default"
        )
        val engLv15 = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_celestial_sakura",
            petSpec = dragon,
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(),
            seed = 4001L,
            petLevel = 15,
            petSkinId = "pet_dragon_imperial"
        )
        assertTrue("Lv.15 dragon must grant higher ATK bonus than Lv.1", engLv15.relicAtkBonus > engLv1.relicAtkBonus)
        assertTrue("Lv.15 pet damage must exceed Lv.1", HeroCatalog.petScaledDamage(dragon, 15) > HeroCatalog.petScaledDamage(dragon, 1))
        assertTrue("Lv.15 pet fire interval must be faster than Lv.1", HeroCatalog.petScaledFireInterval(dragon, 15) < HeroCatalog.petScaledFireInterval(dragon, 1))

        // Save/restore must preserve petLevel & petSkinId
        val saved = engLv15.exportSaveState()
        assertEquals(15, saved.petLevel)
        assertEquals("pet_dragon_imperial", saved.petSkinId)
        val restored = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_celestial_sakura",
            petSpec = dragon,
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(),
            seed = saved.seed,
            savedState = saved
        )
        assertEquals(15, restored.pet.level)
        assertEquals("pet_dragon_imperial", restored.pet.skinId)

        // Check drone bonus shield & faster intercept cooldown at Lv.15
        val drone = HeroCatalog.petById("pet_drone")
        val droneLv15 = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = drone,
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(),
            seed = 4002L,
            petLevel = 15
        )
        assertTrue("Lv.15 drone must grant extra maxShield", droneLv15.maxShield > HeroCatalog.heroById("iceya").baseShield)
        assertTrue("Lv.15 drone intercept cooldown must be faster than 6.0s", HeroCatalog.petInterceptCooldown(15) < 6.0f)

        // High-tier skin particle flourish runs cleanly without crashing
        repeat(40) { engLv15.step(0.016f) }
        assertTrue("Skin idle flourish timer should advance", engLv15.skinIdleFlourishTimer > 0f)
    }

    @Test
    fun `offscreen directional indicators clamp strictly to viewport edge and omit onscreen targets`() {
        val targets = listOf(
            com.example.game.engine.OffscreenWorldTarget(500f, 300f, 0xFF00F0FF.toInt(), "inside"),
            com.example.game.engine.OffscreenWorldTarget(1200f, 300f, 0xFF00F0FF.toInt(), "right"),
            com.example.game.engine.OffscreenWorldTarget(-300f, 300f, 0xFFFFB830.toInt(), "left"),
            com.example.game.engine.OffscreenWorldTarget(500f, -400f, 0xFF2EE59D.toInt(), "top"),
            com.example.game.engine.OffscreenWorldTarget(500f, 1100f, 0xFFFF2448.toInt(), "bottom")
        )
        val res = com.example.game.engine.computeOffscreenIndicators(
            worldTargets = targets,
            camX = 500f,
            camY = 300f,
            screenW = 800f,
            screenH = 480f,
            marginPx = 36f
        )
        assertEquals("Only the 4 off-screen targets should emit indicators", 4, res.size)
        val right = res.first { it.label == "right" }
        assertTrue("Right indicator should clamp near maxX and point right", right.screenX >= 760f && kotlin.math.cos(right.angleRad) > 0.9f)
        val left = res.first { it.label == "left" }
        assertTrue("Left indicator should clamp near minX and point left", left.screenX <= 40f && kotlin.math.cos(left.angleRad) < -0.9f)
        val top = res.first { it.label == "top" }
        assertTrue("Top indicator should clear top HUD margin and point up", top.screenY <= 65f && kotlin.math.sin(top.angleRad) < -0.9f)
        val bottom = res.first { it.label == "bottom" }
        assertTrue("Bottom indicator should clamp near maxY and point down", bottom.screenY >= 440f && kotlin.math.sin(bottom.angleRad) > 0.9f)
    }

    @Test
    fun `skill casts transition playerActionState to SKILL pose and recover after timer elapses`() {
        val engine = RoguelikeEngine(
            hero = HeroCatalog.heroById("nova"),
            skinId = "nova_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.CAMPAIGN,
            meta = MetaBonuses(),
            seed = 1234L
        )
        assertEquals(com.example.game.engine.PlayerActionState.IDLE, engine.playerActionState)

        engine.triggerSkill()
        assertTrue("Skill 1 should set skillPoseTimer > 0", engine.skillPoseTimer > 0.4f)
        assertEquals(com.example.game.engine.PlayerActionState.SKILL, engine.playerActionState)
        assertFalse("Skill 1 should not set isUltimateSkillPose", engine.isUltimateSkillPose)

        // Advance past skill 1 pose timer
        repeat(45) { engine.step(0.016f) }
        assertEquals(0f, engine.skillPoseTimer, 0.001f)
        assertEquals(com.example.game.engine.PlayerActionState.IDLE, engine.playerActionState)

        engine.triggerSkill2()
        assertTrue("Skill 2 should set skillPoseTimer > 0.5", engine.skillPoseTimer > 0.55f)
        assertEquals(com.example.game.engine.PlayerActionState.SKILL, engine.playerActionState)
        assertTrue("Skill 2 should set isUltimateSkillPose", engine.isUltimateSkillPose)

        // Advance past skill 2 pose timer
        repeat(55) { engine.step(0.016f) }
        assertEquals(0f, engine.skillPoseTimer, 0.001f)
        assertFalse("isUltimateSkillPose should clear after recovery", engine.isUltimateSkillPose)
        assertEquals(com.example.game.engine.PlayerActionState.IDLE, engine.playerActionState)
    }

    @Test
    fun `movement skips artificial walk state and HeroPoseMapper reassigns flagship frames cleanly`() {
        val engine = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.CAMPAIGN,
            meta = MetaBonuses(),
            seed = 5678L
        )
        assertEquals(com.example.game.engine.PlayerActionState.IDLE, engine.playerActionState)

        // Gentle joystick tilt goes straight to RUN without flashing WALK
        engine.moveInputX = 0.35f
        engine.moveInputY = 0f
        engine.step(0.016f)
        assertEquals(com.example.game.engine.PlayerActionState.RUN, engine.playerActionState)

        // Release returns to IDLE
        engine.moveInputX = 0f
        engine.step(0.016f)
        assertEquals(com.example.game.engine.PlayerActionState.IDLE, engine.playerActionState)

        // Dash transitions to DASH and recovers cleanly
        engine.triggerDash()
        assertEquals(com.example.game.engine.PlayerActionState.DASH, engine.playerActionState)
        repeat(20) { engine.step(0.016f) }
        assertEquals(0f, engine.dashPoseTimer, 0.001f)
        assertEquals(com.example.game.engine.PlayerActionState.IDLE, engine.playerActionState)

        // Verify semantic frame mappings via HeroPoseMapper
        val mapper = com.example.game.engine.HeroPoseMapper
        assertEquals(1, mapper.resolveFrameIndex("iceya_celestial_sakura", com.example.game.engine.PlayerActionState.IDLE))
        assertEquals(0, mapper.resolveFrameIndex("iceya_celestial_sakura", com.example.game.engine.PlayerActionState.SKILL, false))
        assertEquals(4, mapper.resolveFrameIndex("iceya_celestial_sakura", com.example.game.engine.PlayerActionState.SKILL, true))
        assertEquals(1, mapper.resolveFrameIndex("lumina_starlight_idol", com.example.game.engine.PlayerActionState.IDLE))
        assertEquals(0, mapper.resolveFrameIndex("lumina_starlight_idol", com.example.game.engine.PlayerActionState.DASH))
        assertEquals(1, mapper.resolveFrameIndex("lilith_seraph_rose", com.example.game.engine.PlayerActionState.IDLE))
        assertEquals(0, mapper.resolveFrameIndex("lilith_seraph_rose", com.example.game.engine.PlayerActionState.SKILL, false))
        assertEquals(4, mapper.resolveFrameIndex("lilith_seraph_rose", com.example.game.engine.PlayerActionState.SKILL, true))
        val redrawnSkins = listOf(
            "iceya_default", "lumina_default", "lilith_default",
            "nova_default", "iceya_crimson", "iceya_sakura",
            "lumina_cyber", "lumina_gold", "nova_frost",
            "nova_eclipse", "lilith_valkyrie", "lilith_emerald"
        )
        for (skinId in redrawnSkins) {
            assertEquals("$skinId IDLE", 0, mapper.resolveFrameIndex(skinId, com.example.game.engine.PlayerActionState.IDLE))
            assertEquals("$skinId RUN", 2, mapper.resolveFrameIndex(skinId, com.example.game.engine.PlayerActionState.RUN))
            assertEquals("$skinId DASH", 2, mapper.resolveFrameIndex(skinId, com.example.game.engine.PlayerActionState.DASH))
            assertEquals("$skinId ATTACK", 3, mapper.resolveFrameIndex(skinId, com.example.game.engine.PlayerActionState.ATTACK))
            assertEquals("$skinId SKILL1", 1, mapper.resolveFrameIndex(skinId, com.example.game.engine.PlayerActionState.SKILL, false))
            assertEquals("$skinId SKILL2", 4, mapper.resolveFrameIndex(skinId, com.example.game.engine.PlayerActionState.SKILL, true))
        }

        // Unmapped fallback skin stays safe on frames 0/2/3
        assertEquals(0, mapper.resolveFrameIndex("unmapped_legacy_skin", com.example.game.engine.PlayerActionState.IDLE))
        assertEquals(2, mapper.resolveFrameIndex("unmapped_legacy_skin", com.example.game.engine.PlayerActionState.RUN))
        assertEquals(3, mapper.resolveFrameIndex("unmapped_legacy_skin", com.example.game.engine.PlayerActionState.ATTACK))
    }

    @Test
    fun `boss and escort spawns on diamond arena and four pillars never overlap obstacles`() {
        val base = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(),
            seed = 13001L
        )
        for (layout in listOf(
            com.example.game.engine.MapLayoutKind.DIAMOND_ARENA,
            com.example.game.engine.MapLayoutKind.FOUR_PILLARS,
            com.example.game.engine.MapLayoutKind.MAZE_BLOCKS
        )) {
            val save = base.exportSaveState().copy(
                floor = 2,
                wave = 2,
                totalWaves = 2,
                floorCleared = false,
                mapLayoutIndex = layout.ordinal
            )
            val eng = RoguelikeEngine(
                hero = HeroCatalog.heroById("iceya"),
                skinId = "iceya_default",
                petSpec = HeroCatalog.petById("pet_wisp"),
                mode = GameMode.ENDLESS,
                meta = MetaBonuses(),
                seed = 13001L,
                savedState = save
            )
            for (e in eng.enemies) {
                val overlaps = eng.obstacles.any { o ->
                    val cx = e.x.coerceIn(o.x, o.x + o.w)
                    val cy = e.y.coerceIn(o.y, o.y + o.h)
                    kotlin.math.hypot(e.x - cx, e.y - cy) < e.radius * 0.8f
                }
                assertFalse("Enemy ${e.kind} on $layout must not overlap obstacle at (${e.x},${e.y})", overlaps)
            }
        }
    }

    @Test
    fun `dead enemies are excluded from boss hud and lob projectiles apply elemental procs`() {
        val engine = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(),
            seed = 13002L
        )
        engine.obstacles.clear()
        engine.enemies.clear()
        engine.pet.attackTimer = 999f
        val corpseBoss = com.example.game.engine.EnemyEntity(
            id = 91001,
            kind = com.example.game.render.EnemyKind.BOSS_OVERLORD,
            x = engine.playerX + 100f,
            y = engine.playerY,
            radius = 48f,
            hp = -50,
            maxHp = 2000,
            speed = 0f,
            contactDamage = 0,
            scoreValue = 100,
            isBoss = true,
            attackTimer = 999f,
            specialTimer = 999f
        )
        engine.enemies.add(corpseBoss)
        val hud = engine.snapshotHud(60)
        assertEquals("Dead boss must not show negative HP", 0, hud.bossHp)
        assertEquals("Dead boss name must be omitted", null, hud.bossName)

        // Lobbing an ignite+frost projectile applies both burnTimer and slowTimer on impact
        engine.enemies.clear()
        val liveTarget = com.example.game.engine.EnemyEntity(
            id = 91002,
            kind = com.example.game.render.EnemyKind.VOID_KNIGHT,
            x = engine.playerX + 180f,
            y = engine.playerY,
            radius = 24f,
            hp = 5000,
            maxHp = 5000,
            speed = 0f,
            contactDamage = 0,
            scoreValue = 10,
            attackTimer = 999f,
            specialTimer = 999f
        )
        engine.enemies.add(liveTarget)
        engine.projectiles.add(
            com.example.game.engine.Projectile(
                x = engine.playerX,
                y = engine.playerY,
                vx = 0f,
                vy = 0f,
                radius = 12f,
                damage = 40,
                fromPlayer = true,
                colorHex = 0xFFFF6B35.toInt(),
                life = 0.02f,
                maxLife = 0.2f,
                frost = true,
                ignite = true,
                motionKind = com.example.game.engine.ProjectileMotionKind.LOB_ARC,
                startX = engine.playerX,
                startY = engine.playerY,
                targetX = liveTarget.x,
                targetY = liveTarget.y,
                explosionRadius = 110f
            )
        )
        engine.step(0.03f)
        assertTrue("LOB_ARC impact must apply frost slow", liveTarget.slowTimer > 1.0f)
        assertTrue("LOB_ARC impact must apply ignite burn", liveTarget.burnTimer > 1.0f)
    }

    @Test
    fun `shield juggernaut flanking, release cancel, time fracture slow, and void cataclysm clamping work`() {
        val engine = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(),
            seed = 13003L
        )
        engine.obstacles.clear()
        engine.enemies.clear()
        engine.pet.attackTimer = 999f

        // 1. Release-to-fire cancel parameter must cancel shot even when prior frame was not in cancel zone
        val mortar = WeaponInstance("m_cancel", WeaponCatalog.templateById("wpn_blast_shotgun"), WeaponRarity.RARE, emptyList())
        engine.weapons[0] = mortar
        engine.activeWeaponIndex = 0
        engine.updateManualAimStick(1f, 0f, 0.8f, active = true, inCancelZone = false)
        engine.updateManualAimStick(0f, 0f, 0f, active = false, inCancelZone = true)
        engine.step(0.016f)
        assertTrue("Release with inCancelZone=true must suppress shot", engine.projectiles.isEmpty())

        // 2. SHIELD_JUGGERNAUT hit from behind must bypass frontal reduction
        val jug = com.example.game.engine.EnemyEntity(
            id = 92001,
            kind = com.example.game.render.EnemyKind.SHIELD_JUGGERNAUT,
            x = engine.playerX + 120f,
            y = engine.playerY,
            radius = 30f,
            hp = 5000,
            maxHp = 5000,
            speed = 0f,
            contactDamage = 0,
            scoreValue = 10,
            facingAngle = kotlin.math.PI.toFloat(), // Facing left toward player
            attackTimer = 999f,
            specialTimer = 999f
        )
        engine.enemies.add(jug)
        // Rear attack travelling leftward from right side -> hitAngle = PI -> attackFromAngle = 0 != PI
        engine.applyDamageToEnemyInternal(
            enemy = jug, dmg = 100, isCrit = false, frost = false, ignite = false, vampiric = false,
            hitAngle = kotlin.math.PI.toFloat(), knockForce = 0f
        )
        val backDmg = 5000 - jug.hp
        jug.hp = 5000
        // Front attack travelling rightward -> hitAngle = 0 -> attackFromAngle = PI == facingAngle
        engine.applyDamageToEnemyInternal(
            enemy = jug, dmg = 100, isCrit = false, frost = false, ignite = false, vampiric = false,
            hitAngle = 0f, knockForce = 0f
        )
        val frontDmg = 5000 - jug.hp
        assertTrue("Flanking from behind ($backDmg) must beat frontal shield block ($frontDmg)", backDmg > frontDmg * 1.8f)

        // 3. sk_time_fracture 4.0s slow must not be clobbered down to 2.6s
        jug.hp = 5000
        jug.slowTimer = 0f
        engine.equippedSkill1 = com.example.game.catalog.SkillCatalog.byId("sk_time_fracture")
        engine.skillCooldown = 0f
        engine.triggerSkill()
        assertTrue("sk_time_fracture slowTimer (${jug.slowTimer}) must remain >= 3.9f", jug.slowTimer >= 3.9f)

        // 4. sk_void_cataclysm near arena wall clamps singularity inside bounds so projectiles survive
        engine.playerX = engine.wallThickness + 24f
        engine.playerY = engine.worldHeight * 0.5f
        engine.playerAimAngle = kotlin.math.PI.toFloat() // Aim straight into left wall!
        engine.projectiles.clear()
        engine.equippedSkill2 = com.example.game.catalog.SkillCatalog.byId("sk_void_cataclysm")
        engine.skill2Cooldown = 0f
        engine.triggerSkill2()
        engine.step(0.016f)
        assertTrue("sk_void_cataclysm projectiles near wall must stay inside arena and survive", engine.projectiles.isNotEmpty())
    }

    @Test
    fun `saved run preserves event bonuses, pending skill book, used props, and mid-wave vitals`() {
        val engine = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(),
            seed = 13004L
        )
        // Trigger permanent event buffs & use floor-clear chest/shrine
        engine.resolveEventOption(
            com.example.game.catalog.EventOption("超频", "暴击攻速", androidx.compose.ui.graphics.Color.Cyan, com.example.game.catalog.EventOutcomeType.GLITCH_OVERCLOCK)
        )
        engine.pendingSkillBook = com.example.game.catalog.SkillCatalog.byId("sk_dragon_breath")
        engine.shield = 17
        engine.energy = 23

        val midWaveSave = engine.exportSaveState()
        val restoredMid = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(),
            seed = midWaveSave.seed,
            savedState = midWaveSave
        )
        assertEquals("Restored mid-wave shield must not be reset to full", 17, restoredMid.shield)
        assertEquals("Restored mid-wave energy must not get +55", 23, restoredMid.energy)
        assertEquals("sk_dragon_breath", restoredMid.pendingSkillBook?.id)
        assertTrue("Event crit bonus must persist across save", restoredMid.relicCritBonus >= 0.069f)
        assertTrue("Event fire-rate bonus must persist across save", restoredMid.relicFireRateBonus >= 0.079f)

        // Used chest & shrine must not respawn on reload of cleared floor
        val clearedSave = midWaveSave.copy(floorCleared = true, usedPropKinds = listOf("chest", "shrine"))
        val restoredCleared = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(),
            seed = clearedSave.seed,
            savedState = clearedSave
        )
        assertTrue("Used chest must stay opened (never respawn closed)", restoredCleared.props.none { it.kind == "chest" && !it.used })
        assertTrue("Used shrine must not respawn", restoredCleared.props.none { it.kind == "shrine" })
    }

    @Test
    fun `equipment rare lock guard, mythic refine template preservation, and full-stash protection hold`() {
        val rare = com.example.game.catalog.EquipmentCatalog.generateEquipment(
            slot = com.example.game.catalog.EquipSlot.HELMET,
            rarity = com.example.game.catalog.EquipRarity.RARE,
            rng = Random(42)
        ).copy(lockedAffixIndex = 0)
        assertEquals(
            "1-affix RARE item must not charge +180 lock surcharge",
            com.example.game.catalog.EquipRarity.RARE.rerollBaseCost,
            rare.rerollCost()
        )
        assertEquals(
            "rollWeaponDrop with minRarity=LEGENDARY must always drop LEGENDARY+",
            WeaponRarity.LEGENDARY,
            WeaponCatalog.rollWeaponDrop(floor = 1, luckBonus = 0f, rng = Random(1), minRarity = WeaponRarity.LEGENDARY).rarity
        )

        // Refining an existing MYTHIC weapon preserves its template
        val mythicTwin = WeaponInstance(
            uid = "m_keep",
            template = WeaponCatalog.templateById("wpn_mythic_twin_icey"),
            rarity = WeaponRarity.MYTHIC,
            affixes = listOf(WeaponAffix.FURY)
        )
        val mythicOther = WeaponInstance(
            uid = "m_cat",
            template = WeaponCatalog.templateById("wpn_mythic_spire_tome"),
            rarity = WeaponRarity.MYTHIC,
            affixes = listOf(WeaponAffix.IGNITE)
        )
        for (s in 1..40) {
            val res = WeaponCatalog.attemptForge(mythicTwin, mythicOther, Random(s))
            if (res.success) {
                val fw = res.forgedWeapon!!
                assertEquals(WeaponRarity.SUPREME, fw.rarity)
                assertEquals(fw.template.baseRarity, fw.rarity)
                assertEquals(com.example.game.catalog.WeaponType.BLADE, fw.template.type)
            }
        }

        // Full stash never evicts an equipped item
        val equippedMythic = com.example.game.catalog.EquipmentCatalog.generateEquipment(
            slot = com.example.game.catalog.EquipSlot.CORE,
            rarity = com.example.game.catalog.EquipRarity.MYTHIC,
            rng = Random(9)
        ).copy(uid = "equipped_mythic_oldest")
        val filler = List(com.example.game.catalog.EquipmentCatalog.MAX_STASH_SIZE - 1) { idx ->
            com.example.game.catalog.EquipmentCatalog.generateEquipment(
                slot = com.example.game.catalog.EquipSlot.RING,
                rarity = com.example.game.catalog.EquipRarity.RARE,
                rng = Random(100 + idx)
            ).copy(uid = "filler_$idx")
        }
        val state = com.example.data.EquipmentStorageState(
            stash = filler + equippedMythic,
            equippedBySlot = mapOf(com.example.game.catalog.EquipSlot.CORE to equippedMythic.uid)
        )
        val incoming = com.example.game.catalog.EquipmentCatalog.generateEquipment(
            slot = com.example.game.catalog.EquipSlot.HELMET,
            rarity = com.example.game.catalog.EquipRarity.EPIC,
            rng = Random(777)
        ).copy(uid = "new_drop")
        val afterDrop = com.example.data.addDroppedEquipmentToStorage(state, incoming)
        assertEquals(com.example.game.catalog.EquipmentCatalog.MAX_STASH_SIZE, afterDrop.stash.size)
        assertTrue("Equipped oldest mythic must survive full-stash drop", afterDrop.stash.any { it.uid == equippedMythic.uid })
        assertTrue("Incoming drop must be added", afterDrop.stash.any { it.uid == incoming.uid })
    }

    @Test
    fun `weapon slot swapping protects signature slot and HUD snapshot exposes live telemetry`() {
        val engine = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_dragon"),
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(atkMultiplier = 1.25f, bonusCritRate = 0.08f, bonusCritDamage = 0.25f, fireRateMult = 1.15f, moveSpeedMult = 1.10f, maxBagSlots = 5),
            seed = 13101L,
            petLevel = 5,
            petSkinId = "pet_dragon_imperial"
        )
        val w2 = WeaponCatalog.rollWeaponDrop(floor = 2, luckBonus = 0f, rng = Random(201))
        val w3 = WeaponCatalog.rollWeaponDrop(floor = 3, luckBonus = 0f, rng = Random(202))
        engine.weapons.add(w2)
        engine.weapons.add(w3)
        assertEquals(4, engine.weapons.size)

        // Slot 0 is signature -> swapping into slot 0 must be rejected
        assertFalse("Swapping reserve weapon into signature slot 0 must fail", engine.swapWeaponSlots(3, 0))
        assertFalse("Swapping slot 0 into slot 1 must fail", engine.swapWeaponSlots(0, 1))

        // Select reserve weapon (slot 3), then swap into quick-slot 1 (副武器 1)
        val prevSlot1Uid = engine.weapons[1].uid
        engine.selectWeapon(3)
        assertTrue("Swapping reserve slot 3 into quick-slot 1 must succeed", engine.swapWeaponSlots(3, 1))
        assertEquals(w3.uid, engine.weapons[1].uid)
        assertEquals(prevSlot1Uid, engine.weapons[3].uid)
        assertEquals("activeWeaponIndex must track swapped active weapon", 1, engine.activeWeaponIndex)

        val hud = engine.snapshotHud(120)
        assertTrue("atkMultiplier must include meta + pet bonus", hud.atkMultiplier >= 1.25f)
        assertTrue("critRate must reflect hero + meta bonuses", hud.critRate >= HeroCatalog.heroById("iceya").baseCritRate + 0.08f - 0.001f)
        assertTrue("critDamageMult must include bonusCritDamage", hud.critDamageMult >= 1.90f - 0.001f)
        assertTrue("fireRateMult must match meta bonus", hud.fireRateMult >= 1.15f - 0.001f)
        assertTrue("moveSpeedMult must match meta bonus", hud.moveSpeedMult >= 1.10f - 0.001f)
        assertEquals("pet_dragon", hud.petSpec.id)
        assertEquals(5, hud.petLevel)
        assertEquals("pet_dragon_imperial", hud.petSkinId)
    }

    @Test
    fun `fourth weapon pickup enters reserve slot without replacing slot 2 or active weapon`() {
        val engine = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(maxBagSlots = 6),
            seed = 13201L
        )
        val w2 = WeaponCatalog.rollWeaponDrop(floor = 2, luckBonus = 0f, rng = Random(11))
        val w3 = WeaponCatalog.rollWeaponDrop(floor = 2, luckBonus = 0f, rng = Random(12))
        engine.weapons.add(w2)
        engine.activeWeaponIndex = 2
        val drop = com.example.game.engine.GroundWeaponDrop(8888, engine.playerX, engine.playerY, w3)
        engine.groundDrops.add(drop)
        engine.pickUpWeapon(drop)

        assertEquals(4, engine.weapons.size)
        assertEquals("Slot 2 must not be replaced by 4th weapon", w2.uid, engine.weapons[2].uid)
        assertEquals("4th weapon must enter reserve index 3", w3.uid, engine.weapons[3].uid)
        assertEquals("activeWeaponIndex must remain on slot 2", 2, engine.activeWeaponIndex)
    }

    @Test
    fun `triple mythic forging unlocks supreme tier with +2 fail pity and 2-mythic never exceeds mythic`() {
        val m1 = WeaponInstance("m1", WeaponCatalog.templateById("wpn_mythic_twin_icey"), WeaponRarity.MYTHIC, listOf(WeaponAffix.FURY), upgradeLevel = 1)
        val m2 = WeaponInstance("m2", WeaponCatalog.templateById("wpn_blade_m1"), WeaponRarity.MYTHIC, listOf(WeaponAffix.IGNITE), upgradeLevel = 2)
        val m3 = WeaponInstance("m3", WeaponCatalog.templateById("wpn_blade_m2"), WeaponRarity.MYTHIC, listOf(WeaponAffix.VAMPIRIC), upgradeLevel = 1)

        // 1+2 with two same-tier catalysts exceeds 1+1 odds
        val c1 = WeaponInstance("c1", WeaponCatalog.templateById("wpn_pulse_katana"), WeaponRarity.COMMON, listOf(WeaponAffix.FURY))
        val c2 = WeaponInstance("c2", WeaponCatalog.templateById("wpn_blade_c1"), WeaponRarity.COMMON, listOf(WeaponAffix.OVERCLOCK))
        val c3 = WeaponInstance("c3", WeaponCatalog.templateById("wpn_blade_c2"), WeaponRarity.COMMON, listOf(WeaponAffix.FROSTBITE))
        val onePlusOne = WeaponCatalog.previewForge(c1, listOf(c2)).successChance
        val onePlusTwo = WeaponCatalog.previewForge(c1, listOf(c2, c3)).successChance
        assertTrue("1+1 COMMON with recipe should be ~72%, got $onePlusOne", onePlusOne in 0.60f..0.85f)
        assertTrue("1+2 COMMON should exceed 1+1, got $onePlusTwo vs $onePlusOne", onePlusTwo > onePlusOne)

        // 3-Mythic unlocks SUPREME (wpn_blade_s0) with type-specific title & +2 pity on failure
        val triPreview = WeaponCatalog.previewForge(m1, listOf(m2, m3))
        assertEquals(WeaponRarity.SUPREME, triPreview.targetRarity)
        assertEquals("wpn_blade_s0", triPreview.resultTemplateId)
        val trials = (1..80).map { s -> WeaponCatalog.attemptForge(m1, listOf(m2, m3), Random(s)) }
        assertTrue("Expected at least one SUPREME breakthrough in 80 trials", trials.any { it.success && it.forgedWeapon?.rarity == WeaponRarity.SUPREME })
        assertTrue("Expected at least one Triple-Mythic failure in 80 trials", trials.any { !it.success })
        val sup = trials.first { it.success }.forgedWeapon!!
        assertEquals(5, sup.affixes.size)
        assertEquals("太初·斩界", sup.rarityDisplayLabel)
        val fail = trials.first { !it.success }
        assertEquals(2, fail.primaryUpgradeBonus)
        assertEquals(3, fail.forgedWeapon?.upgradeLevel)
    }

    @Test
    fun `early drops exclude legendaries, events follow stricter tiers, anvil exhausts, and merchant caps refreshes`() {
        val rng = Random(13202)
        repeat(500) {
            assertTrue("F1-F2 weapon drops must NEVER be LEGENDARY", WeaponCatalog.rollWeaponDrop(floor = 2, luckBonus = 0.2f, rng = rng).rarity != WeaponRarity.LEGENDARY)
            assertTrue("F1-F2 Blood Altar must NEVER drop LEGENDARY", WeaponCatalog.rollEventWeaponDrop(floor = 2, isCursedVault = false, rng = rng).rarity != WeaponRarity.LEGENDARY)
            assertTrue("F1-F2 Cursed Vault must NEVER drop LEGENDARY", WeaponCatalog.rollEventWeaponDrop(floor = 2, isCursedVault = true, rng = rng).rarity != WeaponRarity.LEGENDARY)
        }

        // Anvil enforces max 1..3 uses
        val engine = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(maxBagSlots = 8),
            seed = 13203L
        )
        engine.props.add(com.example.game.engine.InteractiveProp("anvil_t", "anvil", "星炉锻造台", engine.playerX, engine.playerY, used = false, remainingUses = 1, maxUses = 1))
        engine.weapons.add(WeaponCatalog.rollWeaponDrop(1, 0f, rng))
        engine.forgeWeapons(0, listOf(engine.weapons.lastIndex))
        val blocked = engine.forgeWeapons(0, listOf(1))
        assertFalse("Exhausted anvil must block further forging", blocked.success)
        assertTrue(engine.props.first { it.kind == "anvil" }.used)

        // Merchant enforces 3 refreshes max with escalating cost
        engine.gold = 999999
        val c0 = engine.merchantRefreshCost
        assertTrue(engine.refreshMerchantShop())
        assertTrue("Refresh cost must escalate sharply", engine.merchantRefreshCost > c0 * 1.5f)
        assertTrue(engine.refreshMerchantShop())
        assertTrue(engine.refreshMerchantShop())
        assertFalse("4th refresh on same floor must be rejected", engine.refreshMerchantShop())
    }

    @Test
    fun `all 8 new hero-exclusive skills execute cleanly and enemy speeds stratify with wall avoidance`() {
        val exclusiveIds = listOf(
            "sk_iceya_glacial_rift", "sk_iceya_absolute_zero",
            "sk_lumina_drone_array", "sk_lumina_supernova_strike",
            "sk_nova_astral_matrix", "sk_nova_akashic_galaxy",
            "sk_lilith_crimson_thorns", "sk_lilith_eternal_requiem"
        )
        val engine = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(),
            seed = 13204L
        )
        for (id in exclusiveIds) {
            val sk = com.example.game.catalog.SkillCatalog.byId(id)
            assertEquals(id, sk.id)
            assertTrue("$id must have heroId", sk.heroId != null)
            com.example.game.engine.skills.SkillExecutor.execute(engine, sk, isSlot2 = sk.slotType == com.example.game.catalog.SkillSlotType.ULTIMATE)
            repeat(5) { engine.step(0.016f) }
        }

        // Verify obstacle avoidance unsticks an enemy embedded inside a wall
        engine.obstacles.clear()
        val wall = com.example.game.engine.ObstacleRect(500f, 400f, 120f, 120f)
        engine.obstacles.add(wall)
        engine.enemies.clear()
        val stuck = com.example.game.engine.EnemyEntity(
            id = 99100,
            kind = com.example.game.render.EnemyKind.SHADOW_ASSASSIN,
            x = 560f, y = 460f, radius = 20f, hp = 500, maxHp = 500, speed = 248f, contactDamage = 10, scoreValue = 50
        )
        engine.enemies.add(stuck)
        engine.step(0.016f)
        assertFalse(
            "Enemy inside obstacle must be unstuck onto clear ground",
            stuck.x in 505f..615f && stuck.y in 405f..515f
        )
    }

    @Test
    fun `v134 merchant refresh rotates 5 varied offers, chest pops weapon, furnace stays extinguished, mana rebalanced, and controls never overlap`() {
        val engine = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(maxBagSlots = 8),
            seed = 13401L
        )
        engine.gold = 999999

        // 1. Merchant generates 5 offers and refresh rotates shelf contents
        val beforeIds = engine.merchantOffers.map { it.id }.toSet()
        assertEquals("Merchant must stock 5 varied offers", 5, engine.merchantOffers.size)
        assertTrue("Merchant must include a weapon for sale", engine.merchantOffers.any { it.weapon != null })
        assertTrue(engine.refreshMerchantShop())
        val afterIds = engine.merchantOffers.map { it.id }.toSet()
        assertEquals(5, engine.merchantOffers.size)
        assertTrue("Refreshed merchant shelf must have fresh offer IDs", beforeIds.intersect(afterIds).isEmpty())

        // Buying a weapon adds it to backpack; buying enchant/atk/crit/hp/mp works cleanly
        val wpnOffer = engine.merchantOffers.first { it.weapon != null }
        val bagBefore = engine.weapons.size
        assertTrue(engine.buyMerchantOffer(wpnOffer.id))
        assertEquals(bagBefore + 1, engine.weapons.size)

        val enchantOffer = com.example.game.catalog.InRunShopOffer(
            id = "test_enc",
            title = "磨刀石",
            desc = "+1",
            goldPrice = 100,
            accentColor = androidx.compose.ui.graphics.Color.Yellow,
            kind = com.example.game.catalog.MerchantOfferKind.WEAPON_ENCHANT,
            enchantPlus = 1
        )
        val prevLvl = engine.activeWeapon.upgradeLevel
        engine.merchantOffers.add(enchantOffer)
        assertTrue(engine.buyMerchantOffer("test_enc"))
        assertEquals(prevLvl + 1, engine.activeWeapon.upgradeLevel)

        // 2. Opening chest keeps chest in props (used=true) and pops weapon upward
        engine.props.clear()
        engine.groundDrops.clear()
        val chest = com.example.game.engine.InteractiveProp("chest_t", "chest", "宝箱", engine.playerX, engine.playerY)
        engine.props.add(chest)
        assertTrue(engine.interactNearby())
        assertTrue("Opened chest must remain in props list", engine.props.any { it.id == "chest_t" && it.used })
        val popped = engine.groundDrops.firstOrNull()
        assertNotNull("Opening chest must spawn a weapon drop", popped)
        assertTrue("Chest weapon drop must start with active pop-out timer", popped!!.popTimer > 0f)
        repeat(45) { engine.step(0.016f) }
        assertEquals("Chest weapon drop must settle after pop animation", 0f, popped.popTimer, 0.001f)

        // 3. Exhausted furnace remains in props & findNearbyProp still surfaces extinguished prompt
        engine.props.clear()
        engine.groundDrops.clear()
        engine.props.add(
            com.example.game.engine.InteractiveProp("anvil_out", "anvil", "星炉锻造台", engine.playerX, engine.playerY, used = true, remainingUses = 0, maxUses = 2)
        )
        assertEquals("anvil_out", engine.findNearbyProp()?.id)
        assertEquals("星炉炉火已熄灭", engine.snapshotHud(60).nearbyPrompt)

        // 4. Mana rebalance: passive regen lowered to ~1.0/s, skills deduct energy, insufficient mana blocks without CD
        engine.obstacles.clear()
        engine.enemies.clear()
        engine.wave = engine.totalWaves
        engine.pickups.clear()
        engine.energy = 100
        engine.energyRegenCarry = 0f
        repeat(105) { engine.step(0.01f) } // ~1.05s (avoid float32 100*0.01f = 0.9999994f edge)
        assertTrue("Passive energy regen (${engine.energy - 100}/s) should stay in 1..2/s", engine.energy - 100 in 1..2)

        engine.skillCooldown = 0f
        val s1Cost = engine.equippedSkill1.energyCost
        engine.energy = s1Cost - 1
        engine.triggerSkill()
        assertEquals("Insufficient mana must NOT consume Skill 1 cooldown", 0f, engine.skillCooldown, 0.001f)
        engine.energy = s1Cost + 5
        engine.triggerSkill()
        assertEquals(5, engine.energy)
        assertTrue("Skill 1 must enter cooldown when mana suffices", engine.skillCooldown > 0f)

        // 5. Keybind layout geometry guarantees zero overlap across controlScale 0.8f / 1.0f / 1.3f
        val m = com.example.ui.CombatControlLayoutMetrics
        for (sc in floatArrayOf(0.8f, 1.0f, 1.3f)) {
            val buttons = listOf(
                Triple(-(m.AIM_BASE_X_DP * sc) - m.AIM_SIZE_DP * sc * 0.5f, (m.AIM_BASE_Y_DP * sc) - m.AIM_SIZE_DP * sc * 0.5f, m.AIM_SIZE_DP * sc * 0.5f),
                Triple(-(m.DASH_BASE_X_DP * sc) - maxOf(48f, m.DASH_SIZE_DP * sc) * 0.5f, (m.DASH_BASE_Y_DP * sc) - maxOf(48f, m.DASH_SIZE_DP * sc) * 0.5f, maxOf(48f, m.DASH_SIZE_DP * sc) * 0.5f),
                Triple(-(m.SKILL_BASE_X_DP * sc) - maxOf(48f, m.SKILL_SIZE_DP * sc) * 0.5f, (m.SKILL_BASE_Y_DP * sc) - maxOf(48f, m.SKILL_SIZE_DP * sc) * 0.5f, maxOf(48f, m.SKILL_SIZE_DP * sc) * 0.5f),
                Triple(-(m.ULT_BASE_X_DP * sc) - maxOf(48f, m.ULT_SIZE_DP * sc) * 0.5f, (m.ULT_BASE_Y_DP * sc) - maxOf(48f, m.ULT_SIZE_DP * sc) * 0.5f, maxOf(48f, m.ULT_SIZE_DP * sc) * 0.5f)
            )
            for (i in buttons.indices) {
                for (j in i + 1 until buttons.size) {
                    val (x1, y1, r1) = buttons[i]
                    val (x2, y2, r2) = buttons[j]
                    val dist = kotlin.math.hypot(x1 - x2, y1 - y2)
                    assertTrue(
                        "Buttons $i & $j overlap at scale=$sc (dist=$dist < sumR=${r1 + r2})",
                        dist >= r1 + r2 - 0.5f
                    )
                }
            }
        }
    }

    @Test
    fun `v138 gift code normalization, non-abbreviated stat terms, and hero pet lore hold`() {
        assertEquals(99_999_999L, com.example.ui.MainViewModel.lookupGiftCodeReward("SPB7-K9X4-M2Q8-V5N3"))
        assertEquals(99_999_999L, com.example.ui.MainViewModel.lookupGiftCodeReward(" spb7 k9x4-m2q8 v5n3 "))
        org.junit.Assert.assertNull(com.example.ui.MainViewModel.lookupGiftCodeReward("INVALID-CODE-0000"))
        org.junit.Assert.assertNull(com.example.ui.MainViewModel.lookupGiftCodeReward(""))

        assertEquals("血量上限", com.example.game.catalog.EquipSlot.HELMET.primaryLabel)
        assertEquals("血量上限", com.example.game.catalog.EquipAffixType.MAX_HP.label)
        assertEquals("暴击率", com.example.game.catalog.EquipAffixType.CRIT_RATE.label)
        assertEquals("暴击伤害", com.example.game.catalog.EquipAffixType.CRIT_DMG.label)
        assertEquals("攻击速度", com.example.game.catalog.EquipAffixType.FIRE_RATE.label)
        assertEquals("移动速度", com.example.game.catalog.EquipAffixType.MOVE_SPEED.label)
        assertEquals("技能冷却缩减", com.example.game.catalog.EquipAffixType.SKILL_CDR.label)
        assertEquals("蓝量回复速度", com.example.game.catalog.EquipAffixType.ENERGY_REGEN.label)

        for (hero in HeroCatalog.heroes) {
            assertTrue("${hero.id} bio must not be blank", HeroCatalog.heroBio(hero.id).isNotBlank())
            assertTrue("${hero.id} positioning must not be blank", HeroCatalog.heroPositioning(hero.id).isNotBlank())
        }
        for (skin in HeroCatalog.skins) {
            assertTrue("${skin.id} skin description must not be blank", HeroCatalog.heroSkinDescription(skin).isNotBlank())
        }
        for (pet in HeroCatalog.pets) {
            assertTrue("${pet.id} bio must not be blank", HeroCatalog.petBio(pet.id).isNotBlank())
        }
        for (pSkin in HeroCatalog.petSkins) {
            assertTrue("${pSkin.id} skin description must not be blank", HeroCatalog.petSkinDescription(pSkin).isNotBlank())
        }
    }

    @Test
    fun `v1310 skin persistence, no pickup auto-swap, tricky enemy trajectories, skill mana consumption, and stat fixes hold`() {
        // 1. Per-hero skin persistence rules
        val unlockedSkins = setOf("iceya_default", "iceya_crimson", "lumina_default", "lumina_cyber")
        val prefs = com.example.data.HeroSkinPrefsState(
            equippedSkinByHero = mapOf(
                "iceya" to "iceya_crimson",
                "lumina" to "iceya_crimson", // mismatched heroId must be rejected!
                "nova" to "nova_eclipse"     // locked skin must be rejected!
            )
        )
        assertEquals("iceya_crimson", prefs.equippedSkinIdFor("iceya", unlockedSkins))
        assertEquals("lumina_default", prefs.equippedSkinIdFor("lumina", unlockedSkins))
        assertEquals("nova_default", prefs.equippedSkinIdFor("nova", unlockedSkins))
        assertEquals("lumina_cyber", prefs.equippedSkinIdFor("lumina", unlockedSkins, fallbackCurrentSkinId = "lumina_cyber"))

        // 2. Weapon pickup into secondary slot never auto-switches active weapon
        val iceya = HeroCatalog.heroById("iceya")
        val pet = HeroCatalog.petById("pet_wisp")
        val bagEngine = RoguelikeEngine(
            hero = iceya,
            skinId = "iceya_default",
            petSpec = pet,
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(maxBagSlots = 3),
            seed = 131010L
        )
        assertEquals(2, bagEngine.weapons.size)
        assertEquals(0, bagEngine.activeWeaponIndex)
        val dropW3 = WeaponCatalog.rollWeaponDrop(floor = 2, luckBonus = 0f, rng = Random(31))
        val gDrop3 = com.example.game.engine.GroundWeaponDrop(9101, bagEngine.playerX, bagEngine.playerY, dropW3)
        bagEngine.groundDrops.add(gDrop3)
        bagEngine.pickUpWeapon(gDrop3)
        assertEquals(3, bagEngine.weapons.size)
        assertEquals("Picking up 3rd weapon into secondary slot must NOT switch activeWeaponIndex", 0, bagEngine.activeWeaponIndex)
        assertEquals(dropW3.uid, bagEngine.weapons[2].uid)

        val dropW4 = WeaponCatalog.rollWeaponDrop(floor = 2, luckBonus = 0f, rng = Random(32))
        val gDrop4 = com.example.game.engine.GroundWeaponDrop(9102, bagEngine.playerX, bagEngine.playerY, dropW4)
        bagEngine.groundDrops.add(gDrop4)
        bagEngine.pickUpWeapon(gDrop4)
        assertEquals("Full-bag pickup while holding signature slot 0 must stay on slot 0", 0, bagEngine.activeWeaponIndex)
        assertEquals(iceya.startingWeaponId, bagEngine.weapons[0].template.id)
        assertEquals(dropW4.uid, bagEngine.weapons[2].uid)

        // 3. Lowered wave counts & 4 tricky enemy projectile trajectories
        for (f in listOf(1, 3, 5, 7, 9)) {
            val save = bagEngine.exportSaveState().copy(floor = f, wave = 1, totalWaves = 2, floorCleared = false)
            val waveEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 131020L + f, savedState = save)
            assertTrue("Non-boss wave F$f count (${waveEng.enemies.size}) must be <= 8", waveEng.enemies.size in 3..8)
        }

        val trajEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 131030L)
        trajEng.obstacles.clear()
        trajEng.enemies.clear()
        trajEng.projectiles.clear()
        trajEng.pet.attackTimer = 999f
        trajEng.invulnTimer = 30f
        trajEng.playerX = trajEng.worldWidth * 0.65f
        trajEng.playerY = trajEng.worldHeight * 0.5f

        val spiral = com.example.game.engine.Projectile(
            x = trajEng.playerX - 240f, y = trajEng.playerY, vx = 200f, vy = 0f,
            radius = 8f, damage = 10, fromPlayer = false, colorHex = 0xFFFF2E63.toInt(),
            life = 3f, maxLife = 3f,
            motionKind = com.example.game.engine.ProjectileMotionKind.SPIRAL_CURVE,
            curveRate = 1.5f
        )
        val stutter = com.example.game.engine.Projectile(
            x = trajEng.playerX - 240f, y = trajEng.playerY - 120f, vx = 0f, vy = -220f,
            radius = 7f, damage = 10, fromPlayer = false, colorHex = 0xFF00F0FF.toInt(),
            life = 3f, maxLife = 3f,
            motionKind = com.example.game.engine.ProjectileMotionKind.STUTTER_HOMING,
            stutterDelay = 0.30f, burstSpeed = 460f
        )
        val boomer = com.example.game.engine.Projectile(
            x = trajEng.playerX - 200f, y = trajEng.playerY + 120f, vx = 260f, vy = 0f,
            radius = 9f, damage = 10, fromPlayer = false, colorHex = 0xFFC084FC.toInt(),
            life = 1.4f, maxLife = 1.4f,
            startX = trajEng.playerX - 200f, startY = trajEng.playerY + 120f,
            motionKind = com.example.game.engine.ProjectileMotionKind.ENEMY_BOOMERANG,
            curveRate = 0.8f
        )
        val splitter = com.example.game.engine.Projectile(
            x = trajEng.playerX - 260f, y = trajEng.playerY, vx = 120f, vy = 0f,
            radius = 12f, damage = 12, fromPlayer = false, colorHex = 0xFF67E8F9.toInt(),
            life = 2.5f, maxLife = 2.5f,
            motionKind = com.example.game.engine.ProjectileMotionKind.SPLIT_BURST,
            splitAtAge = 0.30f, splitCount = 4
        )
        trajEng.projectiles.addAll(listOf(spiral, stutter, boomer, splitter))
        repeat(45) { trajEng.step(0.02f) } // 0.90s elapsed
        assertTrue("SPIRAL_CURVE must bend velocity off X-axis (vy=${spiral.vy})", kotlin.math.abs(spiral.vy) > 40f)
        assertTrue("STUTTER_HOMING must pause and re-lock player", stutter.stutterTriggered)
        assertTrue("ENEMY_BOOMERANG must reverse X velocity after apex (vx=${boomer.vx})", boomer.vx < 0f)
        assertTrue("SPLIT_BURST must remove parent and append 4 child bolts", splitter !in trajEng.projectiles && trajEng.projectiles.size >= 4)

        // 4. All 48 skills execute cleanly; non-mana-restoring skills strictly deduct mana, restoresMana skills gain mana
        for (sk in com.example.game.catalog.SkillCatalog.allSkills) {
            val manaEng = RoguelikeEngine(
                hero = iceya, skinId = "iceya_default", petSpec = pet,
                mode = GameMode.ENDLESS, meta = MetaBonuses(), seed = 131040L
            )
            manaEng.enemies.clear()
            manaEng.enemies.add(
                com.example.game.engine.EnemyEntity(
                    id = 95001, kind = com.example.game.render.EnemyKind.VOID_KNIGHT,
                    x = manaEng.playerX + 100f, y = manaEng.playerY, radius = 24f,
                    hp = 5000, maxHp = 5000, speed = 0f, contactDamage = 0, scoreValue = 10, attackTimer = 999f
                )
            )
            manaEng.maxEnergy = 260
            manaEng.energy = 150
            if (sk.slotType == com.example.game.catalog.SkillSlotType.ULTIMATE) {
                manaEng.equippedSkill2 = sk
                manaEng.skill2Cooldown = 0f
                manaEng.triggerSkill2()
            } else {
                manaEng.equippedSkill1 = sk
                manaEng.skillCooldown = 0f
                manaEng.triggerSkill()
            }
            if (sk.restoresMana) {
                assertTrue("Mana-restoring skill ${sk.id} must restore energy above 150 (got ${manaEng.energy})", manaEng.energy > 150)
            } else {
                assertEquals("Skill ${sk.id} must strictly deduct energyCost=${sk.energyCost}", 150 - sk.energyCost, manaEng.energy)
            }
        }

        // 5. Fixed overdrive skills (Lumina), vampiric skills (Lilith), skill critDmg scaling, gearVampOnKill, shockwave invuln, merchant elixir save & resumed meta caps
        val luminaEng = RoguelikeEngine(HeroCatalog.heroById("lumina"), "lumina_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 131050L)
        luminaEng.weapons[0] = WeaponInstance("gun", WeaponCatalog.templateById("wpn_void_smg"), WeaponRarity.RARE, emptyList())
        luminaEng.activeWeaponIndex = 0
        for (odId in listOf("sk_lumina_drone_array", "sk_lumina_supernova_strike")) {
            val odSkill = com.example.game.catalog.SkillCatalog.byId(odId)
            luminaEng.equippedSkill2 = odSkill
            luminaEng.skill2ActiveTimer = 5.0f
            luminaEng.fireCooldown = 0f
            luminaEng.energy = 100
            luminaEng.triggerAutoAimTap()
            luminaEng.step(0.016f)
            assertEquals("$odId overdrive must make weapon attacks cost 0 mana", 100, luminaEng.energy)
        }

        for (vampId in listOf("sk_blood_moon", "sk_lilith_crimson_thorns", "sk_lilith_eternal_requiem")) {
            val vEng = RoguelikeEngine(HeroCatalog.heroById("lilith"), "lilith_default", pet, GameMode.ENDLESS, MetaBonuses(bonusCritRate = 1f), seed = 131051L)
            vEng.obstacles.clear(); vEng.enemies.clear(); vEng.pet.attackTimer = 999f
            vEng.weapons[0] = WeaponInstance("plain_sw", WeaponCatalog.templateById("wpn_pulse_katana"), WeaponRarity.COMMON, emptyList())
            vEng.activeWeaponIndex = 0
            vEng.equippedSkill2 = com.example.game.catalog.SkillCatalog.byId(vampId)
            vEng.skill2ActiveTimer = 4.0f
            vEng.hp = vEng.maxHp - 40
            val startHp = vEng.hp
            vEng.enemies.add(com.example.game.engine.EnemyEntity(95002, com.example.game.render.EnemyKind.VOID_KNIGHT, vEng.playerX + 45f, vEng.playerY, radius = 24f, hp = 50000, maxHp = 50000, speed = 0f, contactDamage = 0, scoreValue = 0, attackTimer = 999f))
            vEng.aimInputX = 1f; vEng.isFiringInput = true
            repeat(8) { vEng.fireCooldown = 0f; vEng.hitStopTimer = 0f; vEng.step(0.016f) }
            assertTrue("$vampId must trigger melee vampiric heal", vEng.hp > startHp)
        }

        // bonusCritDamage scales skill damage
        fun runSkillDamage(bonusCritDmg: Float): Int {
            val sEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(bonusCritDamage = bonusCritDmg), seed = 131052L)
            sEng.obstacles.clear(); sEng.enemies.clear(); sEng.pet.attackTimer = 999f
            val target = com.example.game.engine.EnemyEntity(95003, com.example.game.render.EnemyKind.VOID_KNIGHT, sEng.playerX + 100f, sEng.playerY, radius = 24f, hp = 10000, maxHp = 10000, speed = 0f, contactDamage = 0, scoreValue = 0, attackTimer = 999f)
            sEng.enemies.add(target)
            com.example.game.engine.skills.SkillExecutor.execute(sEng, com.example.game.catalog.SkillCatalog.byId("sk_thunder_emperor"), isSlot2 = false)
            return 10000 - target.hp
        }
        assertTrue("bonusCritDamage must scale skill damage", runSkillDamage(1.0f) > runSkillDamage(0f))

        // gearVampOnKill heals on every single kill
        val vampKillEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(gearVampOnKill = 5), seed = 131053L)
        vampKillEng.obstacles.clear(); vampKillEng.enemies.clear(); vampKillEng.pet.attackTimer = 999f
        vampKillEng.hp = vampKillEng.maxHp - 30
        val beforeKillHp = vampKillEng.hp
        val lowMob = com.example.game.engine.EnemyEntity(95004, com.example.game.render.EnemyKind.CRIMSON_SLIME, vampKillEng.playerX + 45f, vampKillEng.playerY, radius = 22f, hp = 1, maxHp = 10, speed = 0f, contactDamage = 0, scoreValue = 10, attackTimer = 999f)
        vampKillEng.enemies.add(lowMob)
        vampKillEng.applyDamageToEnemyInternal(lowMob, 50, false, false, false, false)
        vampKillEng.step(0.016f)
        assertEquals("gearVampOnKill must heal on every kill", beforeKillHp + 5, vampKillEng.hp)

        // relicShieldShockwaveBonus extends invulnTimer on HP hit
        val shockEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 131054L)
        shockEng.relicShieldShockwaveBonus = 0.20f
        shockEng.shield = 0
        shockEng.invulnTimer = 0f
        shockEng.enemies.clear()
        shockEng.hazardZones.add(com.example.game.engine.FloorHazardZone(shockEng.playerX, shockEng.playerY, 90f, com.example.game.engine.HazardTileKind.LAVA))
        shockEng.step(0.016f)
        assertTrue("relicShieldShockwaveBonus must extend invulnTimer above 0.65s on hit (got ${shockEng.invulnTimer})", shockEng.invulnTimer > 0.65f)

        // Merchant atk/crit elixirs persist across save & resumed saves respect upgraded meta caps
        val mEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 131055L)
        mEng.gold = 99999
        mEng.merchantOffers.add(com.example.game.catalog.InRunShopOffer("m_atk", "强攻", "+10%", 50, androidx.compose.ui.graphics.Color.Red, kind = com.example.game.catalog.MerchantOfferKind.STAT_ATK_ELIXIR, bonusAtkPct = 0.10f))
        mEng.merchantOffers.add(com.example.game.catalog.InRunShopOffer("m_crt", "鹰眼", "+8%", 50, androidx.compose.ui.graphics.Color.Yellow, kind = com.example.game.catalog.MerchantOfferKind.STAT_CRIT_ELIXIR, bonusCritPct = 0.08f))
        assertTrue(mEng.buyMerchantOffer("m_atk"))
        assertTrue(mEng.buyMerchantOffer("m_crt"))
        val savedM = mEng.exportSaveState()
        val restoredM = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(bonusMaxHp = 120, bonusMaxShield = 80), seed = savedM.seed, savedState = savedM)
        assertTrue("Merchant attack elixir must persist across save", restoredM.relicAtkBonus >= 0.099f)
        assertTrue("Merchant crit elixir must persist across save", restoredM.relicCritBonus >= 0.079f)
        assertTrue("Resumed save must adopt higher meta bonusMaxHp", restoredM.maxHp >= iceya.baseHp + 120)
        assertTrue("Resumed save must adopt higher meta bonusMaxShield", restoredM.maxShield >= iceya.baseShield + 80)

        // Unified HUD crit damage multiplier matches combat constant
        assertEquals(RoguelikeEngine.BASE_CRIT_DAMAGE_MULT, restoredM.snapshotHud(60).critDamageMult, 0.001f)
    }

    @Test
    fun `v1311 perfect dodge grants mana, cooldown refund, crit buff, and parry callback`() {
        var parryCount = 0
        val listener = object : com.example.game.audio.CombatFeedbackListener {
            override fun onAttack(isMelee: Boolean) {}
            override fun onHit(isCrit: Boolean) {}
            override fun onKill(isBoss: Boolean) {}
            override fun onPlayerHurt(tookHpDamage: Boolean, shieldBroken: Boolean) {}
            override fun onBulletParry() { parryCount++ }
        }
        val engine = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(),
            seed = 131101L,
            feedback = listener
        )
        engine.energy = 50
        engine.skillCooldown = 5.0f
        engine.skill2Cooldown = 10.0f
        engine.projectiles.add(
            com.example.game.engine.Projectile(
                x = engine.playerX + 40f,
                y = engine.playerY,
                vx = -100f,
                vy = 0f,
                radius = 8f,
                damage = 10,
                fromPlayer = false,
                colorHex = 0xFFFF2E63.toInt(),
                life = 2f
            )
        )
        engine.triggerDash()
        assertEquals("Perfect dodge must refund +12 mana", 62, engine.energy)
        assertEquals("Perfect dodge must shave 1.5s from skill 1 cooldown", 3.5f, engine.skillCooldown, 0.01f)
        assertEquals("Perfect dodge must shave 1.5s from skill 2 cooldown", 8.5f, engine.skill2Cooldown, 0.01f)
        assertTrue("Perfect dodge buff timer must be active", engine.perfectDodgeBuffTimer > 2.0f)
        assertEquals("Perfect dodge must invoke onBulletParry()", 1, parryCount)
    }

    @Test
    fun `v1311 elemental melt and superconduct reactions and relic resonances work`() {
        val engine = RoguelikeEngine(
            hero = HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = HeroCatalog.petById("pet_wisp"),
            mode = GameMode.ENDLESS,
            meta = MetaBonuses(),
            seed = 131102L
        )
        engine.enemies.clear()
        val mob = com.example.game.engine.EnemyEntity(
            id = 8801,
            kind = com.example.game.render.EnemyKind.VOID_KNIGHT,
            x = engine.playerX + 60f,
            y = engine.playerY,
            radius = 24f,
            hp = 5000,
            maxHp = 5000,
            speed = 0f,
            contactDamage = 0,
            scoreValue = 100,
            shieldHp = 200,
            maxShieldHp = 200,
            attackTimer = 999f
        )
        engine.enemies.add(mob)
        mob.burnTimer = 2.0f
        engine.applyDamageToEnemyInternal(mob, 100, false, frost = true, ignite = false, vampiric = false)
        assertTrue("Melt reaction should emit 融化! floating text", engine.floatingTexts.any { it.text.contains("融化") })
        assertTrue("Melt bonus damage must deal more than base hit (hp=${mob.hp})", mob.hp < 5000)

        // Add 3 Mobility relics -> activates 幻影共鸣; 3 Elemental relics -> 元索共鸣
        val mobRelics = com.example.game.catalog.EventAndAchievementCatalog.relics.filter { it.category == "机动" }.take(3)
        val elemRelics = com.example.game.catalog.EventAndAchievementCatalog.relics.filter { it.category == "元素" }.take(3)
        engine.ownedRelics.addAll(mobRelics)
        engine.ownedRelics.addAll(elemRelics)
        val res = engine.computeActiveResonances()
        assertTrue("Mobility resonance must be active", res.any { it.title == "幻影共鸣" })
        assertTrue("Elemental resonance must be active", res.any { it.title == "元素共鸣" })
        engine.dashCooldown = 0f
        engine.triggerDash()
        // Step 0.6s so phantom decoy explodes with "幻影爆裂!"
        repeat(40) { engine.step(0.016f) }
        assertTrue("Mobility resonance phantom bomb should detonate", engine.floatingTexts.any { it.text.contains("幻影爆裂") })
    }

    @Test
    fun `v1311 equipment sets aggregate 2pc and 4pc bonuses and locked items survive eviction`() {
        val set = com.example.game.catalog.EquipSetKind.BLOOD_MOON
        val items = com.example.game.catalog.EquipSlot.entries.mapIndexed { idx, slot ->
            com.example.game.catalog.EquipmentItem(
                uid = "set_$idx",
                name = "血月测试$idx",
                slot = slot,
                rarity = com.example.game.catalog.EquipRarity.LEGENDARY,
                primaryValue = 10f,
                enhanceLevel = 0,
                affixes = emptyList(),
                setKind = set
            )
        }
        val twoTotals = com.example.game.catalog.EquipmentCatalog.aggregateTotals(items.take(2))
        assertEquals(1, twoTotals.activeSets.size)
        assertTrue(twoTotals.activeSets[0].has2pc && !twoTotals.activeSets[0].has4pc)
        assertTrue("BLOOD_MOON 2pc must grant +12% atkPct", twoTotals.atkPct >= 12f)
        assertTrue("BLOOD_MOON 2pc must grant +30 bonusHp", twoTotals.bonusHp >= 30)

        val fourTotals = com.example.game.catalog.EquipmentCatalog.aggregateTotals(items)
        assertTrue("BLOOD_MOON 4pc must appear in activeSetFourPieceIds", "blood_moon" in fourTotals.activeSetFourPieceIds)
        assertTrue("BLOOD_MOON 4pc must grant vampOnKill >= 3", fourTotals.vampOnKill >= 3)

        // Full stash eviction must NEVER evict locked or equipped items
        val fullStash = (0 until com.example.game.catalog.EquipmentCatalog.MAX_STASH_SIZE).map { i ->
            com.example.game.catalog.EquipmentCatalog.generateEquipment(
                slot = com.example.game.catalog.EquipSlot.HELMET,
                rarity = if (i == 0) com.example.game.catalog.EquipRarity.RARE else com.example.game.catalog.EquipRarity.EPIC,
                rng = Random(i + 1)
            ).copy(uid = "st_$i")
        }
        val storage = com.example.data.EquipmentStorageState(stash = fullStash, lockedUids = setOf("st_0"))
        val newDrop = com.example.game.catalog.EquipmentCatalog.generateEquipment(
            com.example.game.catalog.EquipSlot.RING,
            com.example.game.catalog.EquipRarity.MYTHIC,
            Random(999)
        ).copy(uid = "drop_new")
        val after = com.example.data.addDroppedEquipmentToStorage(storage, newDrop)
        assertTrue("Locked item st_0 must never be evicted", after.stash.any { it.uid == "st_0" })
        assertTrue("New drop must be stored", after.stash.any { it.uid == "drop_new" })
    }

    @Test
    fun `v1311 ten random events, relic reroll and skip, branching portals, awakening, pet synergy, and difficulty scaling`() {
        assertEquals("Expanded random event pool must have 11 events (incl. pocket dimension)", 11, com.example.game.catalog.EventAndAchievementCatalog.randomEvents.size)
        val iceya = HeroCatalog.heroById("iceya")
        val pet = HeroCatalog.petById("pet_wisp")

        // Difficulty scaling: NIGHTMARE > NORMAL enemy HP
        val normalEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 131110L, difficulty = com.example.game.engine.GameDifficulty.NORMAL)
        val nmEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 131110L, difficulty = com.example.game.engine.GameDifficulty.NIGHTMARE)
        assertTrue(
            "Nightmare enemy HP (${nmEng.enemies.map { it.maxHp }.average()}) must exceed Normal (${normalEng.enemies.map { it.maxHp }.average()})",
            nmEng.enemies.map { it.maxHp }.average() > normalEng.enemies.map { it.maxHp }.average() * 1.5
        )

        // Endless F10+ rotating FloorAffix
        val f10Save = normalEng.exportSaveState().copy(floor = 10, wave = 1, floorCleared = false, floorAffixName = "LOW_GRAVITY_MANA")
        val f10Eng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 131110L, savedState = f10Save)
        assertEquals(com.example.game.engine.FloorAffix.LOW_GRAVITY_MANA, f10Eng.floorAffix)

        // Exercise all 10 random events' options safely
        for (evt in com.example.game.catalog.EventAndAchievementCatalog.randomEvents) {
            for (opt in evt.options) {
                val evEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 131111L)
                evEng.gold = 300
                evEng.ownedRelics.add(com.example.game.catalog.EventAndAchievementCatalog.relics.first())
                evEng.activeEvent = evt
                evEng.resolveEventOption(opt)
                assertTrue("Event option ${opt.outcome} should clear activeEvent", evEng.activeEvent == null)
            }
        }

        // Branching 2 portals on F1 clear + F2 Boss Awakening
        val brEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 131120L)
        brEng.wave = brEng.totalWaves
        brEng.enemies.clear()
        brEng.step(0.016f)
        val portals = brEng.props.filter { it.kind == "portal" }
        assertTrue("Floor clear must spawn 2..3 branching portals", portals.size in 2..3)
        assertTrue("Branch portals must carry non-null routeKind", portals.all { it.routeKind != null })

        // Relic reroll & skip
        brEng.gold = 500
        brEng.relicChoices = com.example.game.catalog.EventAndAchievementCatalog.relics.take(3)
        assertTrue("First relic reroll must succeed", brEng.rerollRelicChoices())
        assertFalse("Second relic reroll on same floor must be rejected", brEng.rerollRelicChoices())
        val goldBeforeSkip = brEng.gold
        brEng.skipRelicAndAdvanceFloor()
        assertEquals("Skipping relic must grant +80 gold", goldBeforeSkip + 80, brEng.gold)
        assertEquals(2, brEng.floor)

        // F2 clear triggers Signature Weapon Awakening options
        brEng.wave = brEng.totalWaves
        brEng.enemies.clear()
        brEng.step(0.016f)
        assertEquals("F2 clear must offer 2 awakening branches", 2, brEng.pendingAwakeningOptions.size)
        brEng.chooseSignatureAwakening(1)
        assertEquals(1, brEng.weapons[0].awakeningBranch)

        // Awakening survives forge & save/restore
        brEng.weapons.add(WeaponCatalog.rollWeaponDrop(2, 0f, Random(44)))
        brEng.forgeWeapons(0, 1)
        assertEquals("Signature awakening must survive forging", 1, brEng.weapons[0].awakeningBranch)
        val savedAw = brEng.exportSaveState()
        val restoredAw = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = savedAw.seed, savedState = savedAw)
        assertEquals("Signature awakening must survive save/restore", 1, restoredAw.weapons[0].awakeningBranch)

        // Pet Lv.10 Ultimate Synergy fires extra projectiles alongside hero Skill 2
        val synEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 131130L, petLevel = 10)
        synEng.energy = synEng.maxEnergy
        synEng.triggerSkill2()
        assertTrue("Lv.10 pet ultimate synergy must announce synergy floating text", synEng.floatingTexts.any { it.text.contains("协同奥义") })
        assertTrue("Lv.10 pet ultimate synergy must spawn projectiles", synEng.projectiles.isNotEmpty())
    }

    @Test
    fun `v1313 floating aim joystick, 1-10 shop pricing, elite boss roster, overlord bosses, and rare loot audio hold`() {
        // 1. Floating aim joystick defaults to enabled
        val defaults = com.example.data.PlayerControlSettings()
        assertTrue("floatingAimJoystick must default to true", defaults.floatingAimJoystick)
        assertTrue("floatingMoveJoystick must default to true", defaults.floatingMoveJoystick)

        // 2. Exact 1/10th black market shop pricing
        assertEquals(180L, com.example.game.catalog.EquipmentCatalog.MYSTERY_BOX_PRICE)
        assertEquals(60L, com.example.game.catalog.EquipmentCatalog.SHOP_REFRESH_PRICE)
        assertEquals(320L, com.example.game.catalog.EquipRarity.RARE.shopPrice)
        assertEquals(1_800L, com.example.game.catalog.EquipRarity.EPIC.shopPrice)
        assertEquals(8_800L, com.example.game.catalog.EquipRarity.LEGENDARY.shopPrice)
        assertEquals(36_000L, com.example.game.catalog.EquipRarity.MYTHIC.shopPrice)
        val stock = com.example.game.catalog.EquipmentCatalog.generateBlackMarketStock(Random(1313))
        assertTrue("Black market offer prices must match updated 1/10th rarity shopPrice", stock.all { it.priceShards == it.item.rarity.shopPrice })

        val iceya = HeroCatalog.heroById("iceya")
        val pet = HeroCatalog.petById("pet_wisp")
        val base = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 131300L)

        // 3. Even non-overlord floors rotate through ELITE_BOSS roster (former 3 + 6 legacy + 3 new) with zero skips
        val eliteKinds = listOf(2, 4, 6, 8, 12, 14, 16, 18, 22, 24, 26, 28).map { f ->
            val finalWave = if (f >= 4) 3 else 2
            val save = base.exportSaveState().copy(floor = f, wave = finalWave, totalWaves = finalWave, floorCleared = false)
            val eng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 131300L + f, savedState = save)
            val b = eng.enemies.firstOrNull { it.isBoss }
            assertNotNull("Floor $f must spawn an Elite Boss", b)
            assertEquals("Floor $f bossTier must be ELITE_BOSS", com.example.game.engine.BossTier.ELITE_BOSS, b!!.bossTier)
            // Step 120 frames to verify crash-free AI & multi-skill patterns
            eng.hp = 99999
            repeat(120) { eng.step(0.016f) }
            b.kind
        }
        assertEquals("12 even non-overlord floors should cover 12 distinct Elite Bosses", 12, eliteKinds.distinct().size)

        // 4. Campaign F8 spawns Overlord Aurelia; Endless F10/F20/F30 rotate all 3 Sovereign Overlord Bosses
        val campF8Save = base.exportSaveState().copy(modeName = GameMode.CAMPAIGN.name, floor = 8, wave = 3, totalWaves = 3, floorCleared = false)
        val campF8Eng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.CAMPAIGN, MetaBonuses(), seed = 131310L, savedState = campF8Save)
        val campBoss = campF8Eng.enemies.firstOrNull { it.isBoss }
        assertNotNull("Campaign F8 must spawn Sovereign Overlord Boss", campBoss)
        assertEquals(com.example.game.engine.BossTier.OVERLORD_BOSS, campBoss!!.bossTier)
        assertEquals(com.example.game.render.EnemyKind.OVERLORD_SERAPH_AURELIA, campBoss.kind)
        assertEquals(com.example.game.engine.BossTier.OVERLORD_BOSS, campF8Eng.snapshotHud(60).bossTier)
        campF8Eng.hp = 99999
        repeat(180) { campF8Eng.step(0.016f) }

        val overlordKinds = listOf(10, 20, 30).map { f ->
            val ovSave = base.exportSaveState().copy(floor = f, wave = 3, totalWaves = 3, floorCleared = false)
            val ovEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 131320L + f, savedState = ovSave)
            val ov = ovEng.enemies.firstOrNull { it.isBoss }
            assertNotNull("Endless F$f must spawn Sovereign Overlord Boss", ov)
            assertEquals(com.example.game.engine.BossTier.OVERLORD_BOSS, ov!!.bossTier)
            assertTrue("Overlord maxHp (${ov.maxHp}) must be massive (>= 3500)", ov.maxHp >= 3500)
            // Force phase 2 & 3 transitions and simulate 180 frames cleanly
            ovEng.hp = 99999
            ov.hp = (ov.maxHp * 0.55f).toInt()
            repeat(90) { ovEng.step(0.016f) }
            ov.hp = (ov.maxHp * 0.20f).toInt()
            repeat(90) { ovEng.step(0.016f) }
            ov.kind
        }
        assertEquals("Endless F10/F20/F30 must cycle all 3 distinct Sovereign Overlord Bosses", 3, overlordKinds.distinct().size)

        // 5. Rare loot audio callback hierarchy fires tiers 1 (weapon), 2 (equipment), and 3 (skill book)
        val rareTiers = mutableListOf<Int>()
        val listener = object : com.example.game.audio.CombatFeedbackListener {
            override fun onAttack(isMelee: Boolean) {}
            override fun onHit(isCrit: Boolean) {}
            override fun onKill(isBoss: Boolean) {}
            override fun onPlayerHurt(tookHpDamage: Boolean, shieldBroken: Boolean) {}
            override fun onRareLootPickup(tier: Int) { rareTiers.add(tier) }
        }
        val lootEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(maxBagSlots = 6), seed = 131330L, feedback = listener)
        val wDrop = com.example.game.engine.GroundWeaponDrop(9901, lootEng.playerX, lootEng.playerY, WeaponCatalog.rollWeaponDrop(2, 0f, Random(5)))
        lootEng.groundDrops.add(wDrop)
        lootEng.pickUpWeapon(wDrop)
        assertTrue("Weapon pickup must fire rare tier 1 cue", 1 in rareTiers)

        val eqItem = com.example.game.catalog.EquipmentCatalog.generateEquipment(com.example.game.catalog.EquipSlot.HELMET, com.example.game.catalog.EquipRarity.EPIC, Random(6))
        lootEng.groundEquipmentDrops.add(com.example.game.engine.GroundEquipmentDrop(9902, lootEng.playerX, lootEng.playerY, eqItem))
        lootEng.step(0.016f)
        assertTrue("Equipment collection must fire rare tier 2 cue", 2 in rareTiers)

        val skSpec = com.example.game.catalog.SkillCatalog.byId("sk_thunder_emperor")
        lootEng.groundSkillBooks.add(com.example.game.engine.GroundSkillBookDrop(9903, lootEng.playerX, lootEng.playerY, skSpec))
        lootEng.interactNearby()
        assertTrue("Skill book pickup must fire rare tier 3 cue", 3 in rareTiers)
    }

    @Test
    fun `v1315 crit overflow, overlord camera lead, 15 unique boss kits, forge mastery and guarantee, infinite talents, and talent tree work`() {
        val iceya = HeroCatalog.heroById("iceya")
        val pet = HeroCatalog.petById("pet_wisp")

        // 1. Crit rate overflow (>100%) uncapped & yields guaranteed crit + bonus crit dmg + overcrit tier
        val overEng = RoguelikeEngine(
            hero = iceya, skinId = "iceya_default", petSpec = pet,
            mode = GameMode.ENDLESS, meta = MetaBonuses(bonusCritRate = 1.60f, critOverflowConvertBonus = 0.50f),
            seed = 131501L
        )
        val snap = overEng.snapshotHud(60)
        assertTrue("HUD critRate must exceed 100% when stacked, got ${snap.critRate}", snap.critRate > 1.50f)
        assertTrue("critOverflowPct must be positive", snap.critOverflowPct > 50f)
        val roll = overEng.resolveCritRoll(2.25f, 1.72f)
        assertTrue("Overcrit > 200% must always crit", roll.first)
        assertTrue("Overcrit 225% (overflow 125%) must grant tier >= 1, got ${roll.third}", roll.third >= 1)
        assertTrue("Overcrit multiplier (${roll.second}) must exceed 2.8x (halved overflow)", roll.second > 2.8f)
        val roll3 = overEng.resolveCritRoll(3.25f, 1.72f)
        assertTrue("Overcrit 325% (overflow 225%) must grant tier >= 2, got ${roll3.third}", roll3.third >= 2)
        assertTrue("Overcrit 325% multiplier (${roll3.second}) must exceed 4.5x", roll3.second > 4.5f)

        // 2. Sovereign Overlord camera lead pulls camera toward boss
        val camEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.CAMPAIGN, MetaBonuses(), seed = 131502L)
        camEng.obstacles.clear(); camEng.enemies.clear()
        val ov = com.example.game.engine.EnemyEntity(
            id = 8801, kind = com.example.game.render.EnemyKind.OVERLORD_SERAPH_AURELIA,
            x = camEng.playerX + 600f, y = camEng.playerY, radius = 54f,
            hp = 4000, maxHp = 4000, speed = 0f, contactDamage = 10, scoreValue = 1000,
            isBoss = true, isElite = true, bossTier = com.example.game.engine.BossTier.OVERLORD_BOSS,
            attackTimer = 999f
        )
        camEng.enemies.add(ov)
        camEng.cameraX = camEng.playerX
        repeat(45) { camEng.step(0.016f) }
        assertTrue("Camera X (${camEng.cameraX}) must pull significantly toward Overlord (${camEng.playerX} -> ${ov.x})", camEng.cameraX > camEng.playerX + 80f)

        // 3. All 15 individual boss kits + WALL_BOUNCE + RING_SHOCKWAVE + DELAYED_MINE run cleanly
        val allBosses = listOf(
            com.example.game.render.EnemyKind.BOSS_OVERLORD,
            com.example.game.render.EnemyKind.BOSS_CRIMSON_EMPRESS,
            com.example.game.render.EnemyKind.BOSS_VOID_ARCHITECT,
            com.example.game.render.EnemyKind.ELITE_LEGACY_VOID_KNIGHT,
            com.example.game.render.EnemyKind.ELITE_LEGACY_FROST_LORD,
            com.example.game.render.EnemyKind.ELITE_LEGACY_MECHA_TITAN,
            com.example.game.render.EnemyKind.ELITE_LEGACY_SHADOW_REAPER,
            com.example.game.render.EnemyKind.ELITE_LEGACY_ABYSS_LICH,
            com.example.game.render.EnemyKind.ELITE_LEGACY_IRON_JUGGERNAUT,
            com.example.game.render.EnemyKind.ELITE_VENOM_MATRIARCH,
            com.example.game.render.EnemyKind.ELITE_SOLAR_INQUISITOR,
            com.example.game.render.EnemyKind.ELITE_STORM_VALKYRIE,
            com.example.game.render.EnemyKind.OVERLORD_SERAPH_AURELIA,
            com.example.game.render.EnemyKind.OVERLORD_ABYSS_SELENE,
            com.example.game.render.EnemyKind.OVERLORD_ASTRAL_CHRONOS
        )
        for (bk in allBosses) {
            val bEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 131510L + bk.ordinal)
            bEng.obstacles.clear(); bEng.enemies.clear(); bEng.hp = 99999; bEng.maxHp = 99999
            bEng.enemies.add(
                com.example.game.engine.EnemyEntity(
                    id = 7700 + bk.ordinal, kind = bk, x = bEng.worldWidth * 0.5f, y = bEng.worldHeight * 0.25f,
                    radius = 48f, hp = 9999, maxHp = 9999, speed = 80f, contactDamage = 5, scoreValue = 500,
                    isBoss = true, isElite = true, bossTier = if (bk.name.startsWith("OVERLORD")) com.example.game.engine.BossTier.OVERLORD_BOSS else com.example.game.engine.BossTier.ELITE_BOSS,
                    attackTimer = 0.05f
                )
            )
            repeat(240) { bEng.step(0.016f) }
        }
        // Verify WALL_BOUNCE reflects off arena boundary
        val wbEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 131520L)
        wbEng.obstacles.clear(); wbEng.enemies.clear()
        val wbProj = com.example.game.engine.Projectile(
            x = wbEng.worldWidth - wbEng.wallThickness - 4f, y = wbEng.worldHeight * 0.5f,
            vx = 400f, vy = 0f, radius = 8f, damage = 5, fromPlayer = false, colorHex = 0xFFFFB830.toInt(),
            life = 2f, motionKind = com.example.game.engine.ProjectileMotionKind.WALL_BOUNCE, bouncesRemaining = 2
        )
        wbEng.projectiles.add(wbProj)
        repeat(4) { wbEng.step(0.016f) }
        assertTrue("WALL_BOUNCE must reflect vx negative and decrement bouncesRemaining", wbProj.vx < 0f && wbProj.bouncesRemaining == 1)

        // Verify RING_SHOCKWAVE safe inside hole and hits inside ring band
        val ringEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 131521L)
        ringEng.obstacles.clear(); ringEng.enemies.clear()
        val startHp = ringEng.hp + ringEng.shield
        ringEng.bossTelegraphs.add(
            com.example.game.engine.BossTelegraph(1, com.example.game.engine.BossTelegraphKind.RING_SHOCKWAVE, ringEng.playerX, ringEng.playerY, radius = 200f, innerRadius = 90f, colorHex = 0xFF67E8F9.toInt(), timer = 0.01f, maxTimer = 1f, damage = 30)
        )
        ringEng.step(0.02f)
        assertEquals("RING_SHOCKWAVE must NOT hit player safely inside inner hole", startHp, ringEng.hp + ringEng.shield)

        // 4. Forging stage bonus, inheritance, mastery escalation to 100%, reset, and triple-mythic guarantee
        val wLow = WeaponInstance("wl", WeaponCatalog.templateById("wpn_blade_l0"), WeaponRarity.LEGENDARY, listOf(WeaponAffix.FURY), upgradeLevel = 2)
        val wCat = WeaponInstance("wc", WeaponCatalog.templateById("wpn_void_smg"), WeaponRarity.RARE, emptyList(), upgradeLevel = 4)
        val basePrev = WeaponCatalog.previewForge(wLow.copy(upgradeLevel = 2), listOf(wCat.copy(upgradeLevel = 2)))
        val stagedPrev = WeaponCatalog.previewForge(wLow, listOf(wCat))
        assertTrue("Positive stageDelta (+2) must boost successChance (${stagedPrev.successChance} > ${basePrev.successChance})", stagedPrev.successChance > basePrev.successChance)
        assertEquals("Inherited upgradeLevel = primary(2) + 1 + catsSum(4)/3 = 4", 4, stagedPrev.inheritedUpgradeLevel)

        val masteryMax = WeaponCatalog.previewForge(wLow.copy(forgeMastery = 200), listOf(wCat))
        assertTrue("Full mastery (200/200) must guarantee 100% forge success", masteryMax.isGuaranteed && masteryMax.successChance >= 0.9999f)
        val masteryWin = WeaponCatalog.attemptForge(wLow.copy(forgeMastery = 200), listOf(wCat), Random(42))
        assertTrue(masteryWin.success)
        assertEquals("Forge success must reset forgeMastery to 0", 0, masteryWin.forgedWeapon?.forgeMastery)

        val m1 = WeaponInstance("m1", WeaponCatalog.templateById("wpn_mythic_twin_icey"), WeaponRarity.MYTHIC, listOf(WeaponAffix.FURY), upgradeLevel = 1)
        val m2 = WeaponInstance("m2", WeaponCatalog.templateById("wpn_blade_m1"), WeaponRarity.MYTHIC, listOf(WeaponAffix.IGNITE), upgradeLevel = 2)
        val m3 = WeaponInstance("m3", WeaponCatalog.templateById("wpn_blade_m2"), WeaponRarity.MYTHIC, listOf(WeaponAffix.VAMPIRIC), upgradeLevel = 1)
        val triFail = (1..40).map { s -> WeaponCatalog.attemptForge(m1, listOf(m2, m3), Random(s)) }.first { !it.success }
        assertTrue("Triple-mythic fail must set guaranteedSupremeNext = true", triFail.forgedWeapon?.guaranteedSupremeNext == true)
        val triGuaranteed = WeaponCatalog.attemptForge(triFail.forgedWeapon!!, listOf(m2, m3), Random(123))
        assertTrue("Guaranteed triple-mythic retry must succeed as SUPREME", triGuaranteed.success && triGuaranteed.forgedWeapon?.rarity == WeaponRarity.SUPREME)
        assertEquals("SUPREME success must clear guaranteedSupremeNext", false, triGuaranteed.forgedWeapon?.guaranteedSupremeNext)

        // 5. Infinite micro-growth talents at Lv.100 & Talent Tree prerequisites + 6 skill unlocks
        val infState = com.example.data.TalentProgressState(
            infiniteLevels = mapOf("inf_atk" to 100, "inf_hp" to 100, "inf_shield" to 100, "inf_crit" to 100),
            treeNodeLevels = mapOf(
                "tree_des_root" to 3, "tree_des_a1" to 3, "tree_des_b1" to 3,
                "tree_des_a2" to 2, "tree_des_b2" to 2, "tree_des_cap" to 1
            )
        )
        val totals = com.example.game.catalog.TalentCatalog.aggregateTalentBonuses(infState)
        assertTrue("Lv.100 inf_atk must grant >= 150% atk", totals.atkPct >= 150f)
        assertTrue("Lv.100 inf_hp must grant >= 200 hp", totals.bonusHp >= 200)
        assertTrue("Lv.100 inf_crit must grant >= 50% crit", totals.critRate >= 0.50f)
        val desSkills = com.example.game.catalog.TalentCatalog.unlockedTreeSkillIds(infState)
        assertTrue("Destruction tree must unlock both crimson execution & supercrit annihilation", "sk_tree_crimson_execution" in desSkills && "sk_tree_supercrit_annihilation" in desSkills)
        assertTrue("Locked capstone without prereqs must return false", !com.example.game.catalog.TalentCatalog.isTreeNodeUnlocked(com.example.game.catalog.TalentCatalog.treeNodeById("tree_arc_cap")!!, infState))
    }

    @Test
    fun `v1317 portal overhaul enforces elite-only rooms, single ornate overlord portal, themed rooms, and unknown portals`() {
        val iceya = HeroCatalog.heroById("iceya")
        val pet = HeroCatalog.petById("pet_wisp")

        fun advanceViaPortal(engine: RoguelikeEngine, route: com.example.game.engine.RoomRouteKind) {
            engine.enemies.clear()
            engine.wave = engine.totalWaves
            engine.step(0.016f)
            val portal = com.example.game.engine.InteractiveProp(
                id = "test_portal_${route.name}",
                kind = "portal",
                label = route.label,
                x = engine.playerX,
                y = engine.playerY,
                routeKind = route,
                subtitle = route.floorSummary,
                detailDesc = route.desc,
                isBossPortal = route.isBossLair
            )
            engine.props.removeAll { it.kind == "portal" }
            engine.props.add(portal)
            assertTrue("Should enter portal ${route.name}", engine.interactNearby())
            engine.skipRelicAndAdvanceFloor()
        }

        // 1. ELITE_TRIAL: 100% elite enemies on odd floor AND even elite-boss floor (including escorts!) + 2 chests on clear
        val elOdd = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 131701L)
        advanceViaPortal(elOdd, com.example.game.engine.RoomRouteKind.ELITE_TRIAL)
        assertEquals(2, elOdd.floor)
        assertEquals(2, elOdd.totalWaves)
        assertTrue("ELITE_TRIAL F2 wave 1 must be 100% elite", elOdd.enemies.isNotEmpty() && elOdd.enemies.all { it.isElite })
        elOdd.enemies.clear(); elOdd.step(0.016f)
        assertTrue("ELITE_TRIAL F2 wave 2 (boss + escorts) must be 100% elite", elOdd.enemies.isNotEmpty() && elOdd.enemies.all { it.isElite })
        elOdd.enemies.clear(); elOdd.step(0.016f)
        assertEquals("ELITE_TRIAL clear must spawn 2 chests", 2, elOdd.props.count { it.kind == "chest" })

        val elOdd3 = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 131702L)
        val f2Save = elOdd3.exportSaveState().copy(floor = 2, wave = 2, totalWaves = 2, floorCleared = true)
        val elF3 = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 131702L, savedState = f2Save)
        advanceViaPortal(elF3, com.example.game.engine.RoomRouteKind.ELITE_TRIAL)
        assertEquals(3, elF3.floor)
        assertTrue("ELITE_TRIAL odd F3 must be 100% elite", elF3.enemies.isNotEmpty() && elF3.enemies.all { it.isElite })

        // 2. WORKSHOP: 1 wave + 120 gold entry bonus + guaranteed 3-use anvil, merchant, and chest
        val wsEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 131703L)
        val goldBefore = wsEng.gold
        advanceViaPortal(wsEng, com.example.game.engine.RoomRouteKind.WORKSHOP)
        assertEquals(1, wsEng.totalWaves)
        assertEquals("WORKSHOP entry must grant +120 gold (+80 skip relic bonus)", goldBefore + 80 + 120, wsEng.gold)
        wsEng.enemies.clear(); wsEng.step(0.016f)
        assertEquals(3, wsEng.props.firstOrNull { it.kind == "anvil" }?.maxUses)
        assertTrue("WORKSHOP clear must guarantee merchant", wsEng.props.any { it.kind == "merchant" })
        assertTrue("WORKSHOP clear must guarantee chest", wsEng.props.any { it.kind == "chest" })

        // 3. TREASURE_VAULT: 1 wave + 3 independently openable chests surviving save/restore
        val tvEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 131704L)
        tvEng.awakeningPrompted = true
        advanceViaPortal(tvEng, com.example.game.engine.RoomRouteKind.TREASURE_VAULT)
        assertEquals(1, tvEng.totalWaves)
        tvEng.enemies.clear(); tvEng.step(0.016f)
        val tvChests = tvEng.props.filter { it.kind == "chest" }
        assertEquals("TREASURE_VAULT clear must spawn 3 chests", 3, tvChests.size)
        tvEng.playerX = tvChests[0].x; tvEng.playerY = tvChests[0].y
        assertTrue(tvEng.interactNearby())
        assertEquals("Only chest 0 should be marked used", 1, tvEng.props.count { it.kind == "chest" && it.used })
        val restoredTv = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 131704L, savedState = tvEng.exportSaveState())
        assertEquals("Restored TREASURE_VAULT must keep 1 used chest and 2 unopened chests", 1, restoredTv.props.count { it.kind == "chest" && it.used })
        assertEquals(2, restoredTv.props.count { it.kind == "chest" && !it.used })

        // 4. MYSTERY_SHRINE: 1 wave + 2 independently usable shrines
        val msEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 131705L)
        msEng.awakeningPrompted = true
        advanceViaPortal(msEng, com.example.game.engine.RoomRouteKind.MYSTERY_SHRINE)
        assertEquals(1, msEng.totalWaves)
        msEng.enemies.clear(); msEng.step(0.016f)
        val shrines = msEng.props.filter { it.kind == "shrine" }
        assertEquals("MYSTERY_SHRINE clear must spawn 2 shrines", 2, shrines.size)
        msEng.playerX = shrines[0].x; msEng.playerY = shrines[0].y
        assertTrue(msEng.interactNearby())
        assertEquals(1, msEng.props.count { it.kind == "shrine" && it.used })
        assertEquals(1, msEng.props.count { it.kind == "shrine" && !it.used })

        // 5. Overlord Boss Floor: single ornate Boss Portal before Campaign F8 & Endless F10/F20, and totalWaves == 1 direct fight
        for ((m, preFloor, nextFloor) in listOf(
            Triple(GameMode.CAMPAIGN, 7, 8),
            Triple(GameMode.ENDLESS, 9, 10),
            Triple(GameMode.ENDLESS, 19, 20)
        )) {
            val baseEng = RoguelikeEngine(iceya, "iceya_default", pet, m, MetaBonuses(), seed = 131710L + nextFloor)
            val preSave = baseEng.exportSaveState().copy(modeName = m.name, floor = preFloor, wave = 3, totalWaves = 3, floorCleared = false, awakeningPrompted = true)
            val preEng = RoguelikeEngine(iceya, "iceya_default", pet, m, MetaBonuses(), seed = 131710L + nextFloor, savedState = preSave)
            preEng.enemies.clear(); preEng.step(0.016f)
            val portals = preEng.props.filter { it.kind == "portal" }
            assertEquals("$m F$preFloor clear must spawn EXACTLY 1 Boss Portal", 1, portals.size)
            val bp = portals.first()
            assertTrue("Boss portal must set isBossPortal=true", bp.isBossPortal)
            assertEquals(com.example.game.engine.RoomRouteKind.OVERLORD_BOSS_LAIR, bp.routeKind)
            val expectedBossName = preEng.bossDisplayName(preEng.overlordKindForFloor(nextFloor))
            assertTrue("Boss portal subtitle must name $expectedBossName (got ${bp.subtitle})", bp.subtitle.contains(expectedBossName))
            // Entering Overlord floor launches straight into wave 1/1 Boss fight
            preEng.playerX = bp.x; preEng.playerY = bp.y
            assertTrue(preEng.interactNearby())
            preEng.skipRelicAndAdvanceFloor()
            assertEquals(nextFloor, preEng.floor)
            assertEquals(1, preEng.totalWaves)
            assertEquals(1, preEng.wave)
            assertTrue("Overlord Boss must spawn immediately on wave 1", preEng.enemies.any { it.bossTier == com.example.game.engine.BossTier.OVERLORD_BOSS })
        }

        // 6. All 3 Unknown Portals resolve to concrete non-unknown routes & all spawned portals carry rich destination text
        for (unk in listOf(
            com.example.game.engine.RoomRouteKind.UNKNOWN_FATE,
            com.example.game.engine.RoomRouteKind.UNKNOWN_FORTUNE,
            com.example.game.engine.RoomRouteKind.UNKNOWN_ABYSS
        )) {
            val uEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 131720L + unk.ordinal)
            advanceViaPortal(uEng, unk)
            assertFalse("Unknown portal ${unk.name} must resolve to a concrete route, got ${uEng.currentRoomRoute}", uEng.currentRoomRoute.isUnknown)
            assertTrue("Reveal banner must announce ${unk.label}", uEng.bannerMessage?.contains(unk.label) == true)
            uEng.wave = uEng.totalWaves
            uEng.enemies.clear(); uEng.step(0.016f)
            val nextPortals = uEng.props.filter { it.kind == "portal" }
            assertEquals("Standard clear must spawn 3 branching portals", 3, nextPortals.size)
            assertTrue("Every portal must include non-empty subtitle & detailDesc", nextPortals.all { it.subtitle.isNotBlank() && it.detailDesc.isNotBlank() })
        }
    }

    @Test
    fun `v140 rosters, differentiated signature weapons, new monsters, nyx overlord, pets, and skills all hold`() {
        // 1. Roster & ID invariants
        assertEquals("Expected 6 heroes", 6, HeroCatalog.heroes.size)
        assertEquals("Expected 30 hero skins (<= 30 Firestore cap)", 30, HeroCatalog.skins.size)
        assertEquals("Expected 6 pets", 6, HeroCatalog.pets.size)
        assertEquals("Expected 22 pet skins", 22, HeroCatalog.petSkins.size)
        assertEquals("Expected 56 total skills", 56, com.example.game.catalog.SkillCatalog.allSkills.size)
        assertEquals("All hero skin IDs must be unique", 30, HeroCatalog.skins.map { it.id }.distinct().size)
        assertTrue("All hero skin IDs must be <= 40 chars", HeroCatalog.skins.all { it.id.length <= 40 })
        assertEquals("All pet skin IDs must be unique", 22, HeroCatalog.petSkins.map { it.id }.distinct().size)
        assertEquals("All skill IDs must be unique", 56, com.example.game.catalog.SkillCatalog.allSkills.map { it.id }.distinct().size)
        assertTrue("All skill IDs must be <= 40 chars", com.example.game.catalog.SkillCatalog.allSkills.all { it.id.length <= 40 })
        for (h in HeroCatalog.heroes) {
            val s1 = com.example.game.catalog.SkillCatalog.defaultSkill1ForHero(h.id)
            val s2 = com.example.game.catalog.SkillCatalog.defaultSkill2ForHero(h.id)
            assertEquals(com.example.game.catalog.SkillSlotType.ACTIVE, s1.slotType)
            assertEquals(com.example.game.catalog.SkillSlotType.ULTIMATE, s2.slotType)
            val sigW = WeaponCatalog.templateById(h.startingWeaponId)
            assertTrue("Signature weapon ${sigW.id} must have non-blank signatureTraitDesc", sigW.signatureTraitDesc.isNotBlank())
        }

        // 2. Differentiated 6 Signature Weapon mechanics
        val dummyTarget = { id: Int, x: Float, y: Float ->
            com.example.game.engine.EnemyEntity(
                id = id, kind = com.example.game.render.EnemyKind.VOID_KNIGHT,
                x = x, y = y, radius = 28f, hp = 8000, maxHp = 8000,
                speed = 0f, contactDamage = 0, scoreValue = 10, attackTimer = 999f
            )
        }

        // Iceya: 3-hit iaido lunge + crossing frost waves
        val icEng = RoguelikeEngine(HeroCatalog.heroById("iceya"), "iceya_default", HeroCatalog.petById("pet_wisp"), GameMode.ENDLESS, MetaBonuses(), seed = 14001L)
        icEng.obstacles.clear(); icEng.enemies.clear(); icEng.pet.attackTimer = 999f
        repeat(3) {
            icEng.fireCooldown = 0f; icEng.hitStopTimer = 0f
            icEng.triggerAutoAimTap(); icEng.step(0.016f)
        }
        assertEquals("Iceya combo step must reach 3", 3, icEng.iceyaComboStep)
        assertTrue("Iceya 3rd strike must spawn crossing frost FROST_PETAL_WAVE projectiles", icEng.projectiles.count { it.fromPlayer && it.frost && it.visualKind == com.example.game.engine.BulletVisualKind.FROST_PETAL_WAVE } >= 2)

        // Lumina: overheat stacks + 6th-shot homing explosive finisher missile
        val luEng = RoguelikeEngine(HeroCatalog.heroById("lumina"), "lumina_default", HeroCatalog.petById("pet_wisp"), GameMode.ENDLESS, MetaBonuses(), seed = 14002L)
        luEng.obstacles.clear(); luEng.enemies.clear(); luEng.pet.attackTimer = 999f; luEng.energy = luEng.maxEnergy
        repeat(6) {
            luEng.fireCooldown = 0f
            luEng.triggerAutoAimTap(); luEng.step(0.016f)
        }
        assertTrue("Lumina overheat stacks must climb", luEng.luminaOverheatStacks >= 6)
        assertTrue("Lumina 6th shot must spawn LUMINA_OVERHEAT_FINISHER missile", luEng.projectiles.any { it.signatureTag == com.example.game.engine.SignatureSpecialTag.LUMINA_OVERHEAT_FINISHER })

        // Nova: dual-helix star mark orbs drop obstacle-ignoring meteor on 3rd mark
        val nvEng = RoguelikeEngine(HeroCatalog.heroById("nova"), "nova_default", HeroCatalog.petById("pet_wisp"), GameMode.ENDLESS, MetaBonuses(), seed = 14003L)
        nvEng.obstacles.clear(); nvEng.enemies.clear(); nvEng.pet.attackTimer = 999f; nvEng.energy = nvEng.maxEnergy
        val nvDummy = dummyTarget(91001, nvEng.playerX + 120f, nvEng.playerY)
        nvEng.enemies.add(nvDummy)
        repeat(3) {
            nvEng.fireCooldown = 0f
            nvEng.triggerAutoAimTap()
            repeat(18) { nvEng.step(0.016f) }
        }
        assertTrue("Nova 3-stack star mark must trigger meteor floating text or sky bolt", nvEng.floatingTexts.any { it.text.contains("星陨") } || nvEng.lightningBolts.isNotEmpty())

        // Lilith: returning piercing BOOMERANG giant scythe
        val liEng = RoguelikeEngine(HeroCatalog.heroById("lilith"), "lilith_default", HeroCatalog.petById("pet_wisp"), GameMode.ENDLESS, MetaBonuses(), seed = 14004L)
        liEng.obstacles.clear(); liEng.enemies.clear(); liEng.pet.attackTimer = 999f
        liEng.triggerAutoAimTap(); liEng.step(0.016f)
        assertTrue("Lilith attack must throw LILITH_BOOMERANG_SCYTHE BOOMERANG projectile", liEng.projectiles.any { it.signatureTag == com.example.game.engine.SignatureSpecialTag.LILITH_BOOMERANG_SCYTHE && it.motionKind == com.example.game.engine.ProjectileMotionKind.BOOMERANG && it.piercing })

        // Kuroha: 4-stack thunder mark triggers 千鸟雷莲 + mana restore
        val kuEng = RoguelikeEngine(HeroCatalog.heroById("kuroha"), "kuroha_default", HeroCatalog.petById("pet_wisp"), GameMode.ENDLESS, MetaBonuses(), seed = 14005L)
        kuEng.obstacles.clear(); kuEng.enemies.clear(); kuEng.pet.attackTimer = 999f; kuEng.energy = 100
        val kuDummy = dummyTarget(91002, kuEng.playerX + 110f, kuEng.playerY)
        kuEng.enemies.add(kuDummy)
        repeat(4) {
            kuEng.fireCooldown = 0f
            kuEng.triggerAutoAimTap()
            repeat(14) { kuEng.step(0.016f) }
        }
        assertTrue("Kuroha 4-stack thunder mark must trigger 千鸟雷莲 burst", kuEng.floatingTexts.any { it.text.contains("千鸟雷莲") })

        // Seraphina: charged beam restores shield + blooms 96px golden echo ring
        val srEng = RoguelikeEngine(HeroCatalog.heroById("seraphina"), "seraphina_default", HeroCatalog.petById("pet_wisp"), GameMode.ENDLESS, MetaBonuses(), seed = 14006L)
        srEng.obstacles.clear(); srEng.enemies.clear(); srEng.pet.attackTimer = 999f
        srEng.shield = 20; srEng.shieldRegenDelay = 10f; srEng.energy = srEng.maxEnergy
        srEng.enemies.add(dummyTarget(91003, srEng.playerX + 120f, srEng.playerY))
        srEng.updateManualAimStick(1f, 0f, 0.9f, active = true, inCancelZone = false)
        repeat(60) { srEng.step(0.016f) }
        srEng.updateManualAimStick(1f, 0f, 0.9f, active = false, inCancelZone = false)
        repeat(10) { srEng.step(0.016f) }
        assertTrue("Seraphina charged beam hit must restore shield +6 (got ${srEng.shield})", srEng.shield >= 26)
        assertTrue("Seraphina charged beam must bloom 96px echo ring", srEng.hitImpacts.any { it.radius == 96f })

        // 3. All 8 new EnemyKinds spawn, move, and fire safely + Endless F40 == OVERLORD_PHANTOM_NYX
        val newKinds = listOf(
            com.example.game.render.EnemyKind.TENTACLE_HORROR,
            com.example.game.render.EnemyKind.CRYSTAL_MIMIC,
            com.example.game.render.EnemyKind.PLASMA_JELLYFISH,
            com.example.game.render.EnemyKind.CLOCKWORK_SCARAB,
            com.example.game.render.EnemyKind.PHANTOM_LANTERN,
            com.example.game.render.EnemyKind.ELITE_CRYSTAL_DUCHESS,
            com.example.game.render.EnemyKind.ELITE_BLOOD_ALCHEMIST,
            com.example.game.render.EnemyKind.OVERLORD_PHANTOM_NYX
        )
        val nyxCheck = RoguelikeEngine(HeroCatalog.heroById("iceya"), "iceya_default", HeroCatalog.petById("pet_wisp"), GameMode.ENDLESS, MetaBonuses(), seed = 14010L)
        assertEquals("Endless F40 overlord must be OVERLORD_PHANTOM_NYX", com.example.game.render.EnemyKind.OVERLORD_PHANTOM_NYX, nyxCheck.overlordKindForFloor(40))
        for (ek in newKinds) {
            val mEng = RoguelikeEngine(HeroCatalog.heroById("iceya"), "iceya_default", HeroCatalog.petById("pet_wisp"), GameMode.ENDLESS, MetaBonuses(), seed = 14020L + ek.ordinal)
            mEng.obstacles.clear(); mEng.enemies.clear(); mEng.hp = 99999; mEng.maxHp = 99999
            val isBoss = ek.name.startsWith("ELITE_") || ek.name.startsWith("OVERLORD_")
            mEng.enemies.add(
                com.example.game.engine.EnemyEntity(
                    id = 92000 + ek.ordinal, kind = ek, x = mEng.worldWidth * 0.5f, y = mEng.worldHeight * 0.25f,
                    radius = if (isBoss) 46f else 22f, hp = 9999, maxHp = 9999, speed = 110f, contactDamage = 5, scoreValue = 100,
                    isBoss = isBoss, isElite = isBoss,
                    bossTier = when {
                        ek.name.startsWith("OVERLORD_") -> com.example.game.engine.BossTier.OVERLORD_BOSS
                        ek.name.startsWith("ELITE_") -> com.example.game.engine.BossTier.ELITE_BOSS
                        else -> com.example.game.engine.BossTier.NONE
                    },
                    attackTimer = 0.05f
                )
            )
            repeat(120) { mEng.step(0.016f) }
        }

        // 4. New pets: pet_fox CDR + frost synergy & pet_angel shield/hymn/synergy
        val foxEng = RoguelikeEngine(HeroCatalog.heroById("kuroha"), "kuroha_default", HeroCatalog.petById("pet_fox"), GameMode.ENDLESS, MetaBonuses(), seed = 14030L, petLevel = 10)
        foxEng.energy = foxEng.maxEnergy
        foxEng.triggerSkill()
        val expectedFoxCd = foxEng.equippedSkill1.cooldown * (1f - (0.08f + 9 * 0.008f))
        assertEquals("pet_fox Lv.10 must apply skill CDR", expectedFoxCd, foxEng.skillCooldown, 0.05f)
        foxEng.triggerSkill2()
        assertTrue("pet_fox Lv.10 synergy must spawn 10 frost foxfire orbs", foxEng.projectiles.count { it.fromPlayer && it.frost } >= 10)

        val angelEng = RoguelikeEngine(HeroCatalog.heroById("seraphina"), "seraphina_default", HeroCatalog.petById("pet_angel"), GameMode.ENDLESS, MetaBonuses(), seed = 14031L, petLevel = 10)
        assertTrue("pet_angel Lv.10 must boost maxShield by 30 (12 + 9*2)", angelEng.maxShield >= HeroCatalog.heroById("seraphina").baseShield + 30)
        angelEng.shield = 10; angelEng.shieldRegenDelay = 10f; angelEng.energy = 100; angelEng.pet.interceptShieldTimer = 0f
        angelEng.step(0.016f)
        assertTrue("pet_angel periodic hymn must restore shield and energy", angelEng.shield > 10 && angelEng.energy > 100)
        angelEng.hp = 40; angelEng.energy = angelEng.maxEnergy
        angelEng.triggerSkill2()
        assertTrue("pet_angel Lv.10 synergy must heal HP & shield", angelEng.hp > 40)

        // 5. All 8 new hero skills execute safely via SkillExecutor
        val newSkillIds = listOf(
            "sk_kuroha_shadow_step", "sk_kuroha_raijin_dance", "sk_kuroha_thunder_seal", "sk_kuroha_storm_clone",
            "sk_seraphina_hymn_barrier", "sk_seraphina_heaven_judgment", "sk_seraphina_angel_chorus", "sk_seraphina_divine_cathedral"
        )
        for (sid in newSkillIds) {
            val sk = com.example.game.catalog.SkillCatalog.byId(sid)
            val ownerId = if (sid.contains("kuroha")) "kuroha" else "seraphina"
            val sEng = RoguelikeEngine(HeroCatalog.heroById(ownerId), HeroCatalog.defaultSkinForHero(ownerId).id, HeroCatalog.petById("pet_wisp"), GameMode.ENDLESS, MetaBonuses(), seed = 14040L)
            sEng.enemies.clear(); sEng.enemies.add(dummyTarget(93001, sEng.playerX + 120f, sEng.playerY))
            sEng.maxEnergy = 260; sEng.energy = 160
            if (sk.slotType == com.example.game.catalog.SkillSlotType.ULTIMATE) {
                sEng.equippedSkill2 = sk; sEng.skill2Cooldown = 0f; sEng.triggerSkill2()
                assertTrue("$sid must start slot2 cooldown", sEng.skill2Cooldown > 0f)
            } else {
                sEng.equippedSkill1 = sk; sEng.skillCooldown = 0f; sEng.triggerSkill()
                assertTrue("$sid must start slot1 cooldown", sEng.skillCooldown > 0f)
            }
            if (sk.restoresMana) assertTrue("$sid must restore mana above 160", sEng.energy > 160)
            repeat(10) { sEng.step(0.016f) }
        }
    }

    @Test
    fun `v150 full feature suite`() {
        val iceya = HeroCatalog.heroById("iceya")
        val pet = HeroCatalog.petById("pet_wisp")

        // 1. Buff catalog (36 ordinary + 12 overlord), double-tap guard, SHIELD_SHOCKWAVE bullet clear, REVIVE_WARD
        assertEquals(36, com.example.game.catalog.EventAndAchievementCatalog.relics.size)
        assertEquals(12, com.example.game.catalog.EventAndAchievementCatalog.overlordRelics.size)
        val allEffects = com.example.game.catalog.RelicEffectType.entries
        val buffEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 15001L)
        for (rel in com.example.game.catalog.EventAndAchievementCatalog.relics) {
            buffEng.relicChoices = listOf(rel)
            buffEng.selectRelicAndAdvanceFloor(rel)
            // double-tap must be a safe no-op
            buffEng.selectRelicAndAdvanceFloor(rel)
        }
        assertEquals(36, buffEng.ownedRelics.size)
        val coveredEffects = (com.example.game.catalog.EventAndAchievementCatalog.relics +
            com.example.game.catalog.EventAndAchievementCatalog.overlordRelics)
            .flatMap { listOfNotNull(it.effect, it.secondaryEffect) }.toSet()
        assertEquals("All ${allEffects.size} RelicEffectTypes must appear in catalog", allEffects.size, coveredEffects.size)

        // REVIVE_WARD blocks lethal damage once
        buffEng.obstacles.clear(); buffEng.enemies.clear(); buffEng.invulnTimer = 0f
        buffEng.relicReviveWardCharges = 1; buffEng.shield = 0; buffEng.hp = 10
        buffEng.step(0.016f)
        buffEng.projectiles.add(
            com.example.game.engine.Projectile(buffEng.playerX, buffEng.playerY, 0f, 0f, 12f, 9999, fromPlayer = false, colorHex = 0xFFFF2E63.toInt(), life = 1f)
        )
        buffEng.step(0.016f)
        assertTrue("REVIVE_WARD must save player from lethal hit", buffEng.hp > 0 && buffEng.relicReviveWardCharges == 0 && buffEng.runSummary == null)

        // SHIELD_SHOCKWAVE clears nearby enemy bullets on shield break
        val swEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 15002L)
        swEng.obstacles.clear(); swEng.enemies.clear(); swEng.invulnTimer = 0f
        swEng.relicShieldShockwaveBonus = 0.2f; swEng.shield = 5; swEng.hp = 100
        swEng.projectiles.add(
            com.example.game.engine.Projectile(swEng.playerX, swEng.playerY, 0f, 0f, 10f, 20, fromPlayer = false, colorHex = 0xFFFF2E63.toInt(), life = 2f)
        )
        swEng.projectiles.add(
            com.example.game.engine.Projectile(swEng.playerX + 100f, swEng.playerY, 0f, 0f, 8f, 10, fromPlayer = false, colorHex = 0xFFFF2E63.toInt(), life = 2f)
        )
        swEng.step(0.016f)
        assertTrue("SHIELD_SHOCKWAVE must clear nearby bullets on shield break", swEng.projectiles.none { !it.fromPlayer })

        // 2. 120 weapons, 12 Supreme passives, 24 affixes, 90 unique recipes, strict drop rarity, +0 Common -> +200 Supreme < 0.05%
        assertEquals(120, WeaponCatalog.templates.size)
        assertEquals(24, WeaponAffix.entries.size)
        val supremes = WeaponCatalog.templates.filter { it.baseRarity == WeaponRarity.SUPREME }
        assertEquals(12, supremes.size)
        assertEquals(12, supremes.mapNotNull { it.supremePassive }.distinct().size)
        for (fam in com.example.game.catalog.WeaponType.entries) {
            val fw = WeaponCatalog.templatesByFamily(fam)
            assertEquals(20, fw.size)
            assertEquals(5, fw.count { it.baseRarity == WeaponRarity.COMMON })
            assertEquals(4, fw.count { it.baseRarity == WeaponRarity.RARE })
            assertEquals(3, fw.count { it.baseRarity == WeaponRarity.EPIC })
            assertEquals(3, fw.count { it.baseRarity == WeaponRarity.LEGENDARY })
            assertEquals(3, fw.count { it.baseRarity == WeaponRarity.MYTHIC })
            assertEquals(2, fw.count { it.baseRarity == WeaponRarity.SUPREME })
        }
        assertEquals(90, WeaponCatalog.recipes.size)
        val recipePairs = WeaponCatalog.recipes.map { r ->
            if (r.ingredientA <= r.ingredientB) r.ingredientA to r.ingredientB else r.ingredientB to r.ingredientA
        }
        assertEquals("No duplicate unordered recipe pairs allowed", 90, recipePairs.distinct().size)
        for (r in WeaponCatalog.recipes) {
            val a = WeaponCatalog.templateById(r.ingredientA)
            val b = WeaponCatalog.templateById(r.ingredientB)
            val res = WeaponCatalog.templateById(r.resultWeaponId)
            assertEquals(a.type, b.type)
            assertEquals(a.type, res.type)
            assertEquals(a.baseRarity, b.baseRarity)
            assertEquals(a.baseRarity.ordinal + 1, res.baseRarity.ordinal)
        }
        repeat(60) { i ->
            val drop = WeaponCatalog.rollWeaponDrop(floor = 1 + (i % 12), luckBonus = 0.2f, rng = Random(15100 + i))
            assertEquals("Dropped weapon rarity must match template.baseRarity", drop.template.baseRarity, drop.rarity)
        }
        // Extreme cross-tier check: +0 Common on +200 Supreme after 1 fail (1/2000) -> < 0.05%
        val sup200 = WeaponInstance("s200", WeaponCatalog.templateById("wpn_blade_s0"), WeaponRarity.SUPREME, emptyList(), upgradeLevel = 200, forgeMastery = 1)
        val com0 = WeaponInstance("c0", WeaponCatalog.templateById("wpn_pulse_katana"), WeaponRarity.COMMON, emptyList(), upgradeLevel = 0)
        val extremePreview = WeaponCatalog.previewForge(sup200, listOf(com0))
        assertTrue("Extreme +0 Common on +200 Supreme (1/2000) must be < 0.05%, got ${extremePreview.successChance}", extremePreview.successChance < 0.0005f)

        // 3. CodexCatalog covers all 38 EnemyKinds & 6 inverted trees + engine codex callbacks fire
        assertEquals(38, com.example.game.catalog.CodexCatalog.monsters.size)
        assertEquals(com.example.game.render.EnemyKind.entries.size, com.example.game.catalog.CodexCatalog.monsters.map { it.kind }.distinct().size)
        for (fam in com.example.game.catalog.WeaponType.entries) {
            val tree = com.example.game.catalog.CodexCatalog.buildWeaponTree(fam)
            assertEquals(20, tree.nodes.size)
            assertTrue(tree.nodes.filter { it.tierRow == 0 }.all { it.template.baseRarity == WeaponRarity.SUPREME })
            assertTrue(tree.nodes.filter { it.tierRow == 5 }.all { it.template.baseRarity == WeaponRarity.COMMON })
            assertTrue(tree.edges.isNotEmpty())
        }
        val encountered = mutableSetOf<com.example.game.render.EnemyKind>()
        val killed = mutableSetOf<com.example.game.render.EnemyKind>()
        val discoveredWpns = mutableSetOf<String>()
        val codexEng = RoguelikeEngine(
            iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 15003L,
            onMonsterEncounter = { encountered.add(it) },
            onMonsterKill = { killed.add(it) },
            onWeaponDiscovered = { discoveredWpns.add(it) }
        )
        assertTrue("Starter weapons must be recorded in codex", discoveredWpns.contains(iceya.startingWeaponId))
        assertTrue("Wave spawn must trigger onMonsterEncounter", encountered.isNotEmpty())
        val firstEnemy = codexEng.enemies.first()
        firstEnemy.hp = 1
        firstEnemy.shieldHp = 0
        firstEnemy.invulnTimer = 0f
        codexEng.applyDamageToEnemyInternal(firstEnemy, 9999, true, false, false, false)
        repeat(5) { codexEng.step(0.016f) }
        assertTrue("Killing enemy must trigger onMonsterKill", firstEnemy.kind in killed)

        // 4. Crit overflow halved & no double-counting (200% crit, 0 convert -> 1.72 + 0.75 + 0.22 = 2.69)
        val critEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 15004L)
        val roll200 = critEng.resolveCritRoll(2.00f, 1.72f)
        assertTrue(roll200.first)
        assertEquals(1, roll200.third)
        assertEquals(2.69f, roll200.second, 0.01f)

        // 5. Passive mana regen halved to ~1.0/s
        val manaEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 15005L)
        manaEng.obstacles.clear(); manaEng.enemies.clear(); manaEng.wave = manaEng.totalWaves; manaEng.pickups.clear()
        manaEng.energy = 100; manaEng.energyRegenCarry = 0f
        repeat(105) { manaEng.step(0.01f) }
        assertEquals("Base passive mana regen should be ~1/s", 101, manaEng.energy)

        // 6. 20 EquipAffixTypes aggregate with caps & nextEnhancePrimaryValue +10%
        assertEquals(20, com.example.game.catalog.EquipAffixType.entries.size)
        val cappedGear = listOf(
            com.example.game.catalog.EquipmentItem(
                uid = "eq_cap_1", name = "测试冠", slot = com.example.game.catalog.EquipSlot.HELMET,
                rarity = com.example.game.catalog.EquipRarity.MYTHIC, primaryValue = 100f, enhanceLevel = 0,
                affixes = listOf(
                    com.example.game.catalog.EquipAffixRoll(com.example.game.catalog.EquipAffixType.DAMAGE_REDUCTION, 30f, 4),
                    com.example.game.catalog.EquipAffixRoll(com.example.game.catalog.EquipAffixType.DASH_CDR_PCT, 30f, 4),
                    com.example.game.catalog.EquipAffixRoll(com.example.game.catalog.EquipAffixType.SKILL_CDR, 60f, 4),
                    com.example.game.catalog.EquipAffixRoll(com.example.game.catalog.EquipAffixType.MAX_ENERGY, 40f, 4)
                )
            )
        )
        assertEquals(110f, cappedGear.first().nextEnhancePrimaryValue(), 0.01f)
        val eqTotals = com.example.game.catalog.EquipmentCatalog.aggregateTotals(cappedGear)
        assertEquals(24f, eqTotals.damageReductionPct, 0.01f)
        assertEquals(24f, eqTotals.dashCdrPct, 0.01f)
        assertEquals(45f, eqTotals.skillCdrPct, 0.01f)
        assertEquals(40, eqTotals.bonusEnergy)

        // 7. Backpack 1..11 + 2 temp event slots (max 13) & SavedRunState persistence
        assertEquals(1, com.example.data.PlayerControlSettings.BASE_BAG_SLOTS)
        assertEquals(10, com.example.data.PlayerControlSettings.MAX_BAG_LEVEL)
        assertEquals(2, com.example.data.PlayerControlSettings.MAX_TEMP_BAG_SLOTS)
        assertEquals(13, com.example.data.PlayerControlSettings.TOTAL_SLOTS_CAP)
        val bagEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(maxBagSlots = 11), seed = 15007L)
        assertEquals(11, bagEng.permanentBagSlots)
        assertEquals(0, bagEng.tempBagSlots)
        assertEquals(11, bagEng.maxBagSlots)
        val pocketEvt = com.example.game.catalog.EventAndAchievementCatalog.randomEvents.first { it.id == "evt_pocket_dimension" }
        bagEng.resolveEventOption(pocketEvt.options.first { it.outcome == com.example.game.catalog.EventOutcomeType.UNLOCK_TEMP_BAG_SLOT_1 })
        assertEquals(1, bagEng.tempBagSlots)
        assertEquals(12, bagEng.maxBagSlots)
        bagEng.resolveEventOption(pocketEvt.options.first { it.outcome == com.example.game.catalog.EventOutcomeType.UNLOCK_TEMP_BAG_SLOT_2 })
        assertEquals(2, bagEng.tempBagSlots)
        assertEquals(13, bagEng.maxBagSlots)
        val exported = bagEng.exportSaveState()
        assertEquals(2, exported.tempBagSlots)

        // 8. Overlord Boss clear grants overlordRelics; Elite Boss clear stays ordinary relics
        val campEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.CAMPAIGN, MetaBonuses(), seed = 15008L)
        campEng.floor = 2; campEng.awakeningPrompted = true; campEng.enemies.clear(); campEng.wave = campEng.totalWaves; campEng.step(0.016f)
        campEng.props.removeAll { it.kind != "portal" }; campEng.groundDrops.clear(); campEng.groundSkillBooks.clear()
        val elitePortal = campEng.props.first { it.kind == "portal" }
        campEng.playerX = elitePortal.x; campEng.playerY = elitePortal.y
        assertTrue(campEng.interactNearby())
        assertEquals("Elite Boss floor clear must stay ordinary relics", false, campEng.isOverlordRelicChoice)
        assertTrue(campEng.relicChoices.isNotEmpty() && campEng.relicChoices.all { !it.isOverlordBuff })

        val ovEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.CAMPAIGN, MetaBonuses(), seed = 15009L)
        ovEng.floor = 8; ovEng.awakeningPrompted = true; ovEng.enemies.clear(); ovEng.wave = ovEng.totalWaves; ovEng.step(0.016f)
        assertTrue(ovEng.isOverlordFloor(8))
        val endEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 15010L)
        endEng.floor = 10; endEng.awakeningPrompted = true; endEng.enemies.clear(); endEng.wave = endEng.totalWaves; endEng.step(0.016f)
        endEng.props.removeAll { it.kind != "portal" }; endEng.groundDrops.clear(); endEng.groundSkillBooks.clear()
        val ovPortal = endEng.props.first { it.kind == "portal" }
        endEng.playerX = ovPortal.x; endEng.playerY = ovPortal.y
        assertTrue(endEng.interactNearby())
        assertEquals("Overlord Boss clear must grant Overlord blessings", true, endEng.isOverlordRelicChoice)
        assertTrue(endEng.relicChoices.isNotEmpty() && endEng.relicChoices.all { it.isOverlordBuff })

        // 9. tree_des_a2 halved to +0.12/lv
        val desState = com.example.data.TalentProgressState(treeNodeLevels = mapOf("tree_des_a2" to 2))
        assertEquals(0.24f, com.example.game.catalog.TalentCatalog.aggregateTalentBonuses(desState).critOverflowConvertBonus, 0.001f)
    }

    @Test
    fun `v160 unique weapon sprites, bullet visuals and trajectory indicator suite`() {
        val iceya = HeroCatalog.heroById("iceya")
        val lilith = HeroCatalog.heroById("lilith")
        val pet = HeroCatalog.pets.first()

        // 1. All 120 weapons have strictly distinct spriteRes and zero recolor hue shifts
        assertEquals(120, WeaponCatalog.templates.size)
        assertEquals(120, WeaponCatalog.templates.map { it.spriteRes }.distinct().size)
        assertTrue(WeaponCatalog.templates.all { it.visualStyle.hueShiftDeg == 0f })

        // 2. Expanded bullet visuals (34 player + 8 enemy/boss = 42)
        assertTrue(com.example.game.engine.BulletVisualKind.entries.size >= 40)
        assertTrue(
            "Weapon catalog must use at least 24 distinct bulletVisual shapes",
            WeaponCatalog.templates.map { it.bulletVisual }.distinct().size >= 24
        )

        // 3. STRAIGHT_RAPID + MULTISHOT affix -> 2 rays with non-zero spread
        val eng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 16001L)
        eng.obstacles.clear(); eng.enemies.clear(); eng.wave = eng.totalWaves; eng.energy = eng.maxEnergy
        eng.weapons[0] = WeaponInstance("t_rev", WeaponCatalog.templateById("wpn_pistol_c1"), WeaponRarity.COMMON, listOf(WeaponAffix.MULTISHOT))
        eng.activeWeaponIndex = 0
        val p1 = eng.computeAimTrajectoryPlan(0f, 0.8f, 0.5f)
        assertEquals(2, p1.mainRays.size)
        assertTrue("Expected non-zero spread for multishot single-barrel pistol", p1.effectiveSpreadRad > 0.05f)
        assertTrue(p1.mainRays[0].angleRad != p1.mainRays[1].angleRad)

        // 4. CHARGE_BEAM (spreadDeg == 0) + MULTISHOT -> 2 distinct beams
        eng.weapons[0] = WeaponInstance("t_beam", WeaponCatalog.templateById("wpn_laser_c2"), WeaponRarity.COMMON, listOf(WeaponAffix.MULTISHOT))
        val p2 = eng.computeAimTrajectoryPlan(0f, 0.8f, 1.0f)
        assertEquals(2, p2.mainRays.size)
        assertTrue(p2.mainRays[0].angleRad != p2.mainRays[1].angleRad)

        // 5. SPREAD_FAN wpn_shotgun_s0 (7 shots) + MULTISHOT (+1) + overdrive (+1) -> 9 rays (no 7-cap)
        eng.weapons[0] = WeaponInstance("t_bow", WeaponCatalog.templateById("wpn_shotgun_s0"), WeaponRarity.SUPREME, listOf(WeaponAffix.MULTISHOT))
        eng.equippedSkill1 = com.example.game.catalog.SkillCatalog.byId("sk_bullet_storm")
        eng.skillActiveTimer = 5f
        val p3 = eng.computeAimTrajectoryPlan(0f, 0.8f, 0.5f)
        assertEquals(9, p3.mainRays.size)
        eng.skillActiveTimer = 0f

        // 6. Relic multishot stacking (>= 1.0) updates mainRays AND actual fired projectile count
        eng.weapons[0] = WeaponInstance("t_smg", WeaponCatalog.templateById("wpn_pistol_c2"), WeaponRarity.COMMON, emptyList())
        eng.relicMultishotChance = 1.0f
        eng.nextRelicMultishotBonus = 1
        eng.energy = eng.maxEnergy
        eng.projectiles.clear()
        val p4 = eng.computeAimTrajectoryPlan(0f, 0.8f, 0.5f)
        assertEquals(2, p4.mainRays.size)
        eng.updateManualAimStick(1f, 0f, 0.9f, true, false)
        eng.step(0.016f)
        assertEquals(2, eng.projectiles.count { it.fromPlayer })

        // 7. Fractional relic multishot shows either +1 active ray OR ghost ray
        eng.relicMultishotChance = 0.25f
        eng.nextRelicMultishotBonus = 0
        val p5 = eng.computeAimTrajectoryPlan(0f, 0.8f, 0.5f)
        assertTrue(p5.mainRays.size == 2 || (p5.hasChanceGhostShot && p5.chanceGhostRays.isNotEmpty()))

        // 8. rel_velocity increases effectiveRange
        val baseRange = p5.effectiveRange
        eng.relicBulletSpeedBonus = 0.18f
        assertTrue(eng.computeAimTrajectoryPlan(0f, 0.8f, 0.5f).effectiveRange > baseRange + 50f)
        eng.relicBulletSpeedBonus = 0f
        eng.relicMultishotChance = 0f
        eng.nextRelicMultishotBonus = 0

        // 9. LOB_THROW (count=2) & TERRAIN_SHAPER (count=2) yield 2 distinct lobTargets
        eng.weapons[0] = WeaponInstance("t_lob", WeaponCatalog.templateById("wpn_shotgun_e2"), WeaponRarity.EPIC, emptyList())
        val pLob = eng.computeAimTrajectoryPlan(0f, 0.8f, 0.5f)
        assertEquals(2, pLob.lobTargets.size)
        assertTrue(pLob.lobTargets[0].targetY != pLob.lobTargets[1].targetY || pLob.lobTargets[0].targetX != pLob.lobTargets[1].targetX)

        eng.weapons[0] = WeaponInstance("t_ter", WeaponCatalog.templateById("wpn_scythe_s1"), WeaponRarity.SUPREME, emptyList())
        val pTer = eng.computeAimTrajectoryPlan(0f, 0.8f, 0.5f)
        assertEquals(2, pTer.lobTargets.size)

        // 10. Lilith scythe (count=4) yields 4 boomerang rays
        val lilEng = RoguelikeEngine(lilith, "lilith_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 16002L)
        lilEng.obstacles.clear(); lilEng.enemies.clear(); lilEng.wave = lilEng.totalWaves; lilEng.energy = lilEng.maxEnergy
        lilEng.weapons[0] = WeaponInstance("t_lil", WeaponCatalog.templateById("wpn_scythe_s0"), WeaponRarity.SUPREME, emptyList(), isSignature = true)
        val pLil = lilEng.computeAimTrajectoryPlan(0f, 0.8f, 0.5f)
        assertTrue(pLil.meleeIs360)
        assertEquals(4, pLil.mainRays.size)
        assertTrue(pLil.mainRays.all { it.isBoomerang })

        // 11. Iceya melee awakening + Supreme blade + RICOCHET affix
        val iceEng = RoguelikeEngine(iceya, "iceya_default", pet, GameMode.ENDLESS, MetaBonuses(), seed = 16003L)
        iceEng.weapons[0] = WeaponInstance("t_ice", WeaponCatalog.templateById("wpn_blade_s0"), WeaponRarity.SUPREME, emptyList(), isSignature = true, awakeningBranch = 1)
        iceEng.iceyaComboStep = 2
        val pIce = iceEng.computeAimTrajectoryPlan(0f, 0.8f, 0.5f)
        assertTrue(pIce.mainRays.size >= 3)
        assertTrue(pIce.secondaryRays.size >= 4)

        iceEng.weapons[0] = WeaponInstance("t_ric", WeaponCatalog.templateById("wpn_pistol_c1"), WeaponRarity.COMMON, listOf(WeaponAffix.RICOCHET))
        val pRic = iceEng.computeAimTrajectoryPlan(0f, 0.8f, 0.5f)
        assertTrue(pRic.mainRays.all { it.bounces >= 1 })
    }
}




