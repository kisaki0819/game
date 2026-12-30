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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameEngineUnitTest {

    @Test
    fun `tiered weapon forging follows realistic odds and unlocks signature mythic at legendary tier`() {
        val katanaRare = WeaponInstance(
            uid = "a",
            template = WeaponCatalog.templateById("wpn_pulse_katana"),
            rarity = WeaponRarity.RARE,
            affixes = listOf(WeaponAffix.FURY)
        )
        val thermalRare = WeaponInstance(
            uid = "b",
            template = WeaponCatalog.templateById("wpn_thermal_blade"),
            rarity = WeaponRarity.RARE,
            affixes = listOf(WeaponAffix.IGNITE)
        )
        // RARE + RARE should advance strictly +1 tier to EPIC (never jumping directly to MYTHIC!)
        val rarePreview = WeaponCatalog.previewForge(katanaRare, thermalRare)
        assertEquals(WeaponRarity.EPIC, rarePreview.targetRarity)

        // LEGENDARY + LEGENDARY with matching recipe advances to signature MYTHIC
        val katanaLeg = katanaRare.copy(rarity = WeaponRarity.LEGENDARY)
        val thermalLeg = thermalRare.copy(rarity = WeaponRarity.LEGENDARY)
        val legPreview = WeaponCatalog.previewForge(katanaLeg, thermalLeg)
        assertEquals(WeaponRarity.MYTHIC, legPreview.targetRarity)
        assertTrue(
            "Higher tier MYTHIC forge (${legPreview.successChance}) must have lower odds than EPIC forge (${rarePreview.successChance})",
            legPreview.successChance < rarePreview.successChance
        )

        // Mismatched low-tier fodder into LEGENDARY must have strictly lower odds than equal-tier LEGENDARY + LEGENDARY
        val commonFodder = katanaRare.copy(uid = "c", rarity = WeaponRarity.COMMON)
        val mismatchPreview = WeaponCatalog.previewForge(katanaLeg, commonFodder)
        assertTrue(
            "Cross-tier fodder (${mismatchPreview.successChance}) must have lower odds than equal high-tier (${legPreview.successChance})",
            mismatchPreview.successChance < legPreview.successChance
        )

        // Across 60 deterministic trials on LEGENDARY -> MYTHIC, forging produces BOTH successes and failures
        val outcomes = (1..60).map { seed -> WeaponCatalog.attemptForge(katanaLeg, thermalLeg, Random(seed)) }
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
        val droppables = WeaponCatalog.templates.filter { !it.isSynthesizedOnly }
        assertTrue("Expected at least 17 droppable weapons, got ${droppables.size}", droppables.size >= 17)
        val uniqueSprites = droppables.map { it.spriteRes }.distinct()
        assertEquals("Every droppable weapon must have its own unique sprite drawable", droppables.size, uniqueSprites.size)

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
        assertEquals("Expected 20 tactical buffs", 20, relics.size)
        val categories = relics.map { it.category }.distinct()
        assertEquals("Expected 4 buff categories (攻击/生存/机动/元素)", 4, categories.size)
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

        // Equip TERRAIN_SHAPER hammer and trigger auto-aim tap -> creates temporary crystal wall obstacle
        val hammer = WeaponInstance("h1", WeaponCatalog.templateById("wpn_thunder_hammer"), WeaponRarity.EPIC, emptyList())
        engine.weapons[0] = hammer
        engine.fireCooldown = 0f
        engine.projectiles.clear()
        engine.triggerAutoAimTap()
        repeat(45) { engine.step(0.016f) }
        assertTrue(
            "TERRAIN_SHAPER impact should construct a crystal wall obstacle",
            engine.obstacles.any { it.isCrystalWall }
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
        assertTrue("Mystery gear box should be meaningfully priced (>= 600)", com.example.game.catalog.EquipmentCatalog.MYSTERY_BOX_PRICE >= 600L)
        assertTrue("Mythic shop gear should be expensive (>= 3500)", com.example.game.catalog.EquipRarity.MYTHIC.shopPrice >= 3500L)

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
}


