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
}
