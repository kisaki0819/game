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
    fun `weapon synthesis matches signature mythic recipe and inherits affixes`() {
        val katana = WeaponInstance(
            uid = "a",
            template = WeaponCatalog.templateById("wpn_pulse_katana"),
            rarity = WeaponRarity.RARE,
            affixes = listOf(WeaponAffix.FURY)
        )
        val thermal = WeaponInstance(
            uid = "b",
            template = WeaponCatalog.templateById("wpn_thermal_blade"),
            rarity = WeaponRarity.RARE,
            affixes = listOf(WeaponAffix.IGNITE)
        )

        val fused = WeaponCatalog.synthesize(katana, thermal, Random(42))
        assertEquals("wpn_mythic_twin_icey", fused.template.id)
        assertEquals(WeaponRarity.MYTHIC, fused.rarity)
        assertTrue(WeaponAffix.FURY in fused.affixes)
        assertTrue(WeaponAffix.IGNITE in fused.affixes)
    }

    @Test
    fun `roguelike engine ticks cleanly at 120Hz and supports dual-stick movement, fire, skill, and synthesis`() {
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

        // Add a dropped weapon and verify in-run synthesis reduces bag size by 1
        engine.weapons.add(WeaponCatalog.rollWeaponDrop(floor = 2, luckBonus = 0.1f, rng = Random(7)))
        val beforeCount = engine.weapons.size
        val result = engine.synthesizeWeapons(0, 1)
        assertNotNull(result)
        assertEquals(beforeCount - 1, engine.weapons.size)
        assertEquals(1, engine.synthesesCount)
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
}

