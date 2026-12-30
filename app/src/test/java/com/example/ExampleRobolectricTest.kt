package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.LocalGameStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertTrue("Expected non-blank app_name", appName.isNotBlank())
    }

    @Test
    fun `local game store persists profile upgrades and leaderboard`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalGameStore(context)
        val initial = store.ensureProfileExists("local_commander", "测试指挥官").getOrThrow()
        assertEquals(200L, initial.soulShards)

        store.updateProfileFields(
            "local_commander",
            mapOf("atkLevel" to 3L, "soulShards" to 520L, "selectedHeroId" to "nova")
        ).getOrThrow()

        store.submitLeaderboardRecord(
            playerName = "测试指挥官",
            heroId = "nova",
            skinId = "nova_default",
            mode = "ENDLESS",
            endlessFloor = 9L,
            score = 8800L,
            kills = 120L
        ).getOrThrow()

        // Re-create store to verify durable persistence across app restarts / overwrite updates
        val reloaded = LocalGameStore(context)
        val profile = reloaded.observeProfile("local_commander").first()
        assertNotNull(profile)
        assertEquals(3L, profile?.atkLevel)
        assertEquals(520L, profile?.soulShards)
        assertEquals("nova", profile?.selectedHeroId)

        val entries = reloaded.observeLeaderboard().first()
        assertEquals(1, entries.size)
        assertEquals(8800L, entries.first().score)
    }

    @Test
    fun `main activity launches cleanly without crashing`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        assertNotNull(controller.get())
        controller.pause().stop().destroy()
    }

    @Test
    fun `pixel sprite atlas loads high-detail sprites for all heroines skins pets weapons and enemies`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        com.example.game.render.PixelSpriteAtlas.init(context)

        for (hero in com.example.game.catalog.HeroCatalog.heroes) {
            val bmp = com.example.game.render.PixelSpriteAtlas.heroineSprite(hero.id)
            assertTrue("Hero ${hero.id} should be high-res (>=64px), was ${bmp.width}x${bmp.height}", bmp.width >= 64 && bmp.height >= 64)
        }
        val skinResIds = com.example.game.catalog.HeroCatalog.skins.map { it.spriteRes }.distinct()
        assertEquals("All 12 skins should have unique bespoke outfit drawables", 12, skinResIds.size)
        for (skin in com.example.game.catalog.HeroCatalog.skins) {
            val bmp = com.example.game.render.PixelSpriteAtlas.skinSprite(skin.id)
            assertTrue("Skin ${skin.id} should be high-res (>=64px), was ${bmp.width}x${bmp.height}", bmp.width >= 64 && bmp.height >= 64)
            val viaHero = com.example.game.render.PixelSpriteAtlas.heroineSprite(skin.heroId, skin.id)
            assertTrue("Hero+skin ${skin.id} should be high-res (>=64px)", viaHero.width >= 64 && viaHero.height >= 64)
            for (pose in com.example.game.render.HeroAnimPose.entries) {
                val frame = com.example.game.render.PixelSpriteAtlas.heroineAnimFrame(skin.heroId, skin.id, pose)
                assertTrue(
                    "Anim frame ${skin.id}/${pose.name} should be >=64px, was ${frame.width}x${frame.height}",
                    frame.width >= 64 && frame.height >= 64
                )
            }
        }
        for (pet in com.example.game.catalog.HeroCatalog.pets) {
            val bmp = com.example.game.render.PixelSpriteAtlas.petSprite(pet)
            assertTrue("Pet ${pet.id} should be high-res (>=64px), was ${bmp.width}x${bmp.height}", bmp.width >= 64 && bmp.height >= 64)
        }
        for (wpn in com.example.game.catalog.WeaponCatalog.templates) {
            val bmp = com.example.game.render.PixelSpriteAtlas.weaponSprite(wpn)
            assertTrue("Weapon ${wpn.id} should be high-res (>=64px), was ${bmp.width}x${bmp.height}", bmp.width >= 64 && bmp.height >= 64)
        }
        for (kind in com.example.game.render.EnemyKind.entries) {
            val bmp = com.example.game.render.PixelSpriteAtlas.enemySprite(kind)
            assertTrue("Enemy $kind should be high-res (>=64px), was ${bmp.width}x${bmp.height}", bmp.width >= 64 && bmp.height >= 64)
        }
    }

    @Test
    fun `roguelike engine switches action poses and weapons cleanly`() {
        val engine = com.example.game.engine.RoguelikeEngine(
            hero = com.example.game.catalog.HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = com.example.game.catalog.HeroCatalog.petById("pet_wisp"),
            mode = com.example.game.engine.GameMode.CAMPAIGN,
            meta = com.example.game.engine.MetaBonuses(),
            seed = 7L,
            feedback = null
        )
        // Starts IDLE with 2 distinct weapons for immediate weapon swapping
        engine.step(0.016f)
        assertEquals(com.example.game.engine.PlayerActionState.IDLE, engine.playerActionState)
        assertTrue("Expected at least 2 starter weapons so player can test weapon swap immediately", engine.weapons.size >= 2)
        val firstWeaponId = engine.activeWeapon.template.id
        engine.swapWeapon()
        assertTrue("Expected active weapon to change after swapWeapon()", engine.activeWeapon.template.id != firstWeaponId)
        assertTrue("Expected weapon swap flourish animation timer to trigger", engine.weaponSwapAnimTimer > 0f)

        // Gentle joystick tilt -> WALK
        engine.moveInputX = 0.4f
        engine.moveInputY = 0f
        engine.step(0.016f)
        assertEquals(com.example.game.engine.PlayerActionState.WALK, engine.playerActionState)

        // Full joystick push -> RUN with afterimage support
        engine.moveInputX = 1.0f
        engine.moveInputY = 0f
        engine.step(0.016f)
        assertEquals(com.example.game.engine.PlayerActionState.RUN, engine.playerActionState)

        // Firing -> ATTACK pose
        engine.aimInputX = 1.0f
        engine.isFiringInput = true
        engine.step(0.016f)
        assertEquals(com.example.game.engine.PlayerActionState.ATTACK, engine.playerActionState)
    }

    @Test
    fun `roguelike engine triggers hit impact shake combo and blood overlay on combat`() {
        var attackEvents = 0
        var hitEvents = 0
        var hurtEvents = 0
        val listener = object : com.example.game.audio.CombatFeedbackListener {
            override fun onAttack(isMelee: Boolean) { attackEvents++ }
            override fun onHit(isCrit: Boolean) { hitEvents++ }
            override fun onKill(isBoss: Boolean) {}
            override fun onPlayerHurt(tookHpDamage: Boolean, shieldBroken: Boolean) { hurtEvents++ }
        }
        val engine = com.example.game.engine.RoguelikeEngine(
            hero = com.example.game.catalog.HeroCatalog.heroById("iceya"),
            skinId = "iceya_crimson",
            petSpec = com.example.game.catalog.HeroCatalog.petById("pet_wisp"),
            mode = com.example.game.engine.GameMode.ENDLESS,
            meta = com.example.game.engine.MetaBonuses(),
            seed = 42L,
            feedback = listener
        )
        // Place an enemy right in front of the player and trigger a melee attack
        val target = engine.enemies.firstOrNull()
        assertNotNull("Expected initial wave enemies to spawn", target)
        if (target != null) {
            target.x = engine.playerX + 45f
            target.y = engine.playerY
            engine.aimInputX = 1f
            engine.aimInputY = 0f
            engine.isFiringInput = true
            engine.step(0.016f)
            assertTrue("Expected attack feedback to fire", attackEvents >= 1)
            assertTrue("Expected hit feedback to fire", hitEvents >= 1)
            assertTrue("Expected hit impact FX or camera shake on hit", engine.hitImpacts.isNotEmpty() || engine.screenShake > 0f)
            assertTrue("Expected combo counter to increment on hit", engine.comboCount >= 1)
            assertTrue("Expected combo timer ratio to be active in HUD snapshot", engine.snapshotHud(60).comboTimerRatio > 0f)
            assertTrue("Expected floor blood decal to spawn on hit", engine.floorDecals.isNotEmpty())

            // Advance past hit-stop and simulate enemy contact damage breaking through shield into HP
            engine.hitStopTimer = 0f
            engine.isFiringInput = false
            engine.shield = 0
            engine.invulnTimer = 0f
            val attacker = engine.enemies.firstOrNull { it.hp > 0 }
            assertNotNull("Expected at least one surviving enemy to test contact damage", attacker)
            if (attacker != null) {
                attacker.x = engine.playerX
                attacker.y = engine.playerY
                engine.step(0.016f)
                assertTrue("Expected player hurt callback on contact damage", hurtEvents >= 1)
                assertTrue("Expected crimson blood overlay when taking HP damage", engine.playerBloodOverlay > 0f)
            }
        }
    }
}
