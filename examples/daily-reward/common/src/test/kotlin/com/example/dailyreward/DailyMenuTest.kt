package com.example.dailyreward

import com.novaco.luxapi.database.LuxDatabase
import com.novaco.luxapi.testing.FakeLuxPlayer
import com.novaco.luxapi.testing.LuxTestServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/**
 * Tests what the menu shows and what a click does.
 */
class DailyMenuTest {

    private val minute = 60_000L
    private var now = 1_000_000_000_000L
    private val rewards = DailyRewards(DailyConfig(), DailyRewardMod.wallets) { now }
    private val menu = DailyMenu(rewards)
    private lateinit var server: LuxTestServer

    /**
     * Starts a server that keeps the wallets in memory.
     */
    @BeforeEach
    fun start() {
        server = LuxTestServer()
        LuxDatabase.init()
    }

    /**
     * Stops the server.
     */
    @AfterEach
    fun stop() {
        server.close()
    }

    /**
     * The normal way: open, click, done.
     */
    @Test
    fun `a ready reward can be claimed with a click`() {
        val ash = joinAndLoad()

        assertTrue(menu.open(ash))
        val screen = ash.screen!!
        assertEquals("Daily Reward", screen.title)
        assertEquals(1, screen.rows)
        assertEquals(
            mapOf(4 to ("diamond" to "Claim 100 coins"), 8 to ("gold_ingot" to "Balance: 0 coins")),
            itemsOf(ash)
        )

        screen.click(4)

        assertEquals(100L, rewards.balance(ash))
        assertEquals(listOf("You received 100 coins"), ash.messages)
        assertNull(ash.screen)
    }

    /**
     * The player sees when to come back.
     */
    @Test
    fun `a claimed reward shows the time left and a click does nothing`() {
        val ash = joinAndLoad()
        rewards.claim(ash)
        now += (18 * 60 + 48) * minute

        menu.open(ash)

        assertEquals(
            mapOf(4 to ("clock" to "Come back in 5h 12m"), 8 to ("gold_ingot" to "Balance: 100 coins")),
            itemsOf(ash)
        )
        ash.screen!!.click(4)
        assertEquals(100L, rewards.balance(ash))
        assertNotNull(ash.screen)
    }

    /**
     * The diamond is still on the screen, but the reward is gone.
     */
    @Test
    fun `a menu that stayed open cannot pay twice`() {
        val ash = joinAndLoad()
        menu.open(ash)
        rewards.claim(ash)

        ash.screen!!.click(4)

        assertEquals(100L, rewards.balance(ash))
        assertEquals(emptyList<String>(), ash.messages)
    }

    /**
     * Without the data there is no balance to show.
     */
    @Test
    fun `nothing opens while the data is loading`() {
        val ash = server.join("Ash")

        assertFalse(menu.open(ash))
        assertNull(ash.screen)
    }

    private fun itemsOf(player: FakeLuxPlayer): Map<Int, Pair<String?, String>> =
        player.screen!!.items.mapValues { (_, item) -> item.material to item.displayName }

    private fun joinAndLoad(): FakeLuxPlayer {
        val ash = server.join("Ash")
        server.scheduler.tickUntil { rewards.balance(ash) != null }
        return ash
    }
}
