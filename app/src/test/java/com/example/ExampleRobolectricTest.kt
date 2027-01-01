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
        assertEquals(120L, initial.soulShards)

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
        assertEquals("All 20 skins should have unique bespoke outfit drawables", 20, skinResIds.size)
        for (skin in com.example.game.catalog.HeroCatalog.skins) {
            val bmp = com.example.game.render.PixelSpriteAtlas.skinSprite(skin.id)
            assertTrue("Skin ${skin.id} should be high-res (>=64px), was ${bmp.width}x${bmp.height}", bmp.width >= 64 && bmp.height >= 64)
            val viaHero = com.example.game.render.PixelSpriteAtlas.heroineSprite(skin.heroId, skin.id)
            assertTrue("Hero+skin ${skin.id} should be high-res (>=64px)", viaHero.width >= 64 && viaHero.height >= 64)
            for (frameIdx in 0..4) {
                val frame = com.example.game.render.PixelSpriteAtlas.heroineAnimFrameByIndex(skin.heroId, skin.id, frameIdx)
                assertTrue(
                    "Anim frame ${skin.id}/$frameIdx should be >=64px, was ${frame.width}x${frame.height}",
                    frame.width >= 64 && frame.height >= 64
                )
            }
        }
        for (pet in com.example.game.catalog.HeroCatalog.pets) {
            val bmp = com.example.game.render.PixelSpriteAtlas.petSprite(pet)
            assertTrue("Pet ${pet.id} should be high-res (>=64px), was ${bmp.width}x${bmp.height}", bmp.width >= 64 && bmp.height >= 64)
        }
        val petSkinResIds = com.example.game.catalog.HeroCatalog.petSkins.map { it.spriteRes }.distinct()
        assertEquals("All 12 pet skins should have unique drawables", 12, petSkinResIds.size)
        for (ps in com.example.game.catalog.HeroCatalog.petSkins) {
            val bmp = com.example.game.render.PixelSpriteAtlas.petSkinSprite(ps.id)
            assertTrue("PetSkin ${ps.id} should be high-res (>=64px), was ${bmp.width}x${bmp.height}", bmp.width >= 64 && bmp.height >= 64)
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

        // Any joystick tilt past deadzone transitions straight into RUN (no artificial WALK phase)
        engine.moveInputX = 0.4f
        engine.moveInputY = 0f
        engine.step(0.016f)
        assertEquals(com.example.game.engine.PlayerActionState.RUN, engine.playerActionState)

        // Full joystick push stays smoothly in RUN pose
        engine.moveInputX = 1.0f
        engine.moveInputY = 0f
        repeat(12) { engine.step(0.016f) }
        assertEquals(com.example.game.engine.PlayerActionState.RUN, engine.playerActionState)

        // Dash triggers DASH pose
        engine.triggerDash()
        assertEquals(com.example.game.engine.PlayerActionState.DASH, engine.playerActionState)

        // Firing -> ATTACK pose (once dash finishes)
        repeat(20) { engine.step(0.016f) }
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

    @Test
    fun `settings and mid run auto save persist across store restarts`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = com.example.data.LocalSettingsAndSaveStore(context, "test_commander")
        store.updateSettings {
            it.copy(
                masterVolume = 0.45f,
                sfxVolume = 0.60f,
                hapticsEnabled = false,
                controlScale = 1.2f,
                leftHandedMode = true,
                skillBtnOffsetX = -18f,
                skillBtnOffsetY = 24f,
                bagLevel = 3
            )
        }
        val engine = com.example.game.engine.RoguelikeEngine(
            hero = com.example.game.catalog.HeroCatalog.heroById("iceya"),
            skinId = "iceya_default",
            petSpec = com.example.game.catalog.HeroCatalog.petById("pet_wisp"),
            mode = com.example.game.engine.GameMode.CAMPAIGN,
            meta = com.example.game.engine.MetaBonuses(maxBagSlots = store.settings.value.maxBagSlots),
            seed = 123L
        )
        engine.floor = 3
        engine.gold = 155
        engine.ownedRelics.add(com.example.game.catalog.EventAndAchievementCatalog.relics[0])
        store.saveRun(engine.exportSaveState())

        // Recreate store to confirm SharedPreferences persistence
        val reloaded = com.example.data.LocalSettingsAndSaveStore(context, "test_commander")
        val s = reloaded.settings.value
        assertEquals(0.45f, s.masterVolume, 0.001f)
        assertEquals(0.60f, s.sfxVolume, 0.001f)
        assertEquals(false, s.hapticsEnabled)
        assertEquals(true, s.leftHandedMode)
        assertEquals(-18f, s.skillBtnOffsetX, 0.01f)
        assertEquals(6, s.maxBagSlots)

        val saved = reloaded.savedRun.value
        assertNotNull(saved)
        assertEquals(3, saved?.floor)
        assertEquals(155, saved?.gold)
        assertEquals(listOf("rel_atk"), saved?.ownedRelicIds)

        reloaded.resetKeybinds()
        assertEquals(0f, reloaded.settings.value.skillBtnOffsetX, 0.01f)
        assertEquals(false, reloaded.settings.value.leftHandedMode)
        // Resetting keybinds must NOT wipe bagLevel or volume settings
        assertEquals(6, reloaded.settings.value.maxBagSlots)
        assertEquals(0.45f, reloaded.settings.value.masterVolume, 0.001f)

        reloaded.clearSavedRun()
        assertEquals(null, reloaded.savedRun.value)
    }

    @Test
    fun `equipment stash, equipped slots, locked affixes, and black market persist across restarts`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = com.example.data.LocalSettingsAndSaveStore(context, "equip_commander")
        assertTrue("Black market should initialize with 3 offers", store.equipmentState.value.shopOffers.size == 3)

        val item = com.example.game.catalog.EquipmentCatalog.generateEquipment(
            slot = com.example.game.catalog.EquipSlot.CORE,
            rarity = com.example.game.catalog.EquipRarity.MYTHIC,
            rng = kotlin.random.Random(77)
        ).copy(enhanceLevel = 4, lockedAffixIndex = 1)
        store.addDroppedEquipment(item)
        store.updateEquipmentState { st ->
            st.copy(equippedBySlot = st.equippedBySlot + (item.slot to item.uid))
        }

        val reloaded = com.example.data.LocalSettingsAndSaveStore(context, "equip_commander")
        val st = reloaded.equipmentState.value
        assertEquals(1, st.stash.size)
        val restored = st.equippedForSlot(com.example.game.catalog.EquipSlot.CORE)
        assertNotNull(restored)
        assertEquals(item.uid, restored?.uid)
        assertEquals(4, restored?.enhanceLevel)
        assertEquals(1, restored?.lockedAffixIndex)
        assertEquals(4, restored?.affixes?.size)
    }

    @Test
    fun `lan coop session init packet preserves exact seed and mode`() {
        val encoded = com.example.data.LanCoopManager.encodeSessionInit(987654L, "ENDLESS", "LAN321")
        val parsed = com.example.data.LanCoopManager.parseSessionInit(encoded)
        assertNotNull(parsed)
        assertEquals(987654L, parsed?.seed)
        assertEquals("ENDLESS", parsed?.mode)
        assertEquals("LAN321", parsed?.roomCode)
        assertEquals(null, com.example.data.LanCoopManager.parseSessionInit("""{"peerId":"p1","x":10}"""))
        assertEquals(null, com.example.data.LanCoopManager.parseSessionInit("not-json"))
    }

    @Test
    fun `pixel hazard tiles, portal frames, and merchant prop render valid bitmaps`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        com.example.game.render.PixelSpriteAtlas.init(context)

        for (kind in com.example.game.engine.HazardTileKind.entries) {
            for (frame in 0..1) {
                val bmp = com.example.game.render.PixelSpriteAtlas.hazardTileSprite(kind, frame)
                assertTrue("Hazard $kind frame $frame should be >=16px", bmp.width >= 16 && bmp.height >= 16)
            }
        }
        for (frame in 0..3) {
            val bmp = com.example.game.render.PixelSpriteAtlas.portalSprite(frame)
            assertTrue("Portal frame $frame should be >=24px", bmp.width >= 24 && bmp.height >= 24)
        }
        val merchant = com.example.game.render.PixelSpriteAtlas.propSprite("merchant")
        assertTrue("Merchant prop should be >=16x12", merchant.width >= 16 && merchant.height >= 12)
    }

    @Test
    fun `pet progress state persists levels unlocked skins and equipped skins across restarts`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = com.example.data.LocalSettingsAndSaveStore(context, "pet_commander")
        store.updatePetProgress { cur ->
            cur.copy(
                petLevels = mapOf("pet_dragon" to 9, "pet_wisp" to 4),
                unlockedPetSkinIds = setOf("pet_dragon_imperial", "pet_wisp_sakura"),
                equippedPetSkinByPet = mapOf("pet_dragon" to "pet_dragon_imperial")
            )
        }
        val reloaded = com.example.data.LocalSettingsAndSaveStore(context, "pet_commander")
        val p = reloaded.petProgressState.value
        assertEquals(9, p.levelOf("pet_dragon"))
        assertEquals(4, p.levelOf("pet_wisp"))
        assertEquals(1, p.levelOf("pet_cat"))
        assertTrue(p.isSkinUnlocked(com.example.game.catalog.HeroCatalog.petSkinById("pet_dragon_imperial")))
        assertEquals("pet_dragon_imperial", p.equippedSkinIdFor("pet_dragon"))
        assertEquals("pet_cat_default", p.equippedSkinIdFor("pet_cat"))
    }

    @Test
    fun `pixel equipment slot icons and new rpg hud icons render valid bitmaps`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        com.example.game.render.PixelSpriteAtlas.init(context)

        for (slot in com.example.game.catalog.EquipSlot.entries) {
            for (rarity in com.example.game.catalog.EquipRarity.entries) {
                val bmp = com.example.game.render.PixelSpriteAtlas.equipSlotIcon(slot, rarity)
                assertTrue("Equip icon $slot/$rarity should be 16x16", bmp.width == 16 && bmp.height == 16)
            }
        }
        for (key in listOf(
            "bag", "mystery_box", "anvil_icon", "merchant_icon", "pause_icon",
            "btn_move", "btn_attack", "btn_skill1", "btn_skill2", "btn_dash",
            "heart", "shield", "energy", "coin", "shard", "lock"
        )) {
            val bmp = com.example.game.render.PixelSpriteAtlas.hudIcon(key)
            assertTrue("HUD icon $key should be >=8px", bmp.width >= 8 && bmp.height >= 8)
        }
    }

    @Test
    fun `skill progress state persists unlocked books and slot-typed hero loadouts across restarts`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = com.example.data.LocalSettingsAndSaveStore(context, "skill_commander")
        store.updateSkillProgress { cur ->
            cur.copy(
                unlockedSkillIds = setOf("sk_thunder_emperor", "sk_iceya_absolute_zero"),
                equippedSkill1ByHero = mapOf("iceya" to "sk_thunder_emperor"),
                equippedSkill2ByHero = mapOf("iceya" to "sk_iceya_absolute_zero")
            )
        }
        val reloaded = com.example.data.LocalSettingsAndSaveStore(context, "skill_commander")
        val sp = reloaded.skillProgressState.value
        assertEquals("sk_thunder_emperor", sp.equippedSkill1For("iceya").id)
        assertEquals("sk_iceya_absolute_zero", sp.equippedSkill2For("iceya").id)
        // Other hero must NOT inherit Iceya's exclusive ultimate
        assertEquals("sk_blood_moon", sp.equippedSkill2For("lilith").id)
    }
}


