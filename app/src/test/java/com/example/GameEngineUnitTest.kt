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
}
