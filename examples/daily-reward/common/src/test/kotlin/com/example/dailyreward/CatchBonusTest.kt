package com.example.dailyreward

import com.novaco.luxapi.database.LuxDatabase
import com.novaco.luxapi.testing.FakeLuxPlayer
import com.novaco.luxapi.testing.LuxTestServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/**
 * Tests the catch bonus hook in isolation.
 */
class CatchBonusTest {

    private val config = DailyConfig()
    private val rewards = DailyRewards(config, DailyRewardMod.wallets) { 1_000_000_000_000L }
    private val bonus = CatchBonus(rewards)
    private lateinit var server: LuxTestServer

    /**
     * Starts an in-memory test server.
     */
    @BeforeEach
    fun start() {
        server = LuxTestServer()
        LuxDatabase.init()
    }

    /**
     * Stops the test server.
     */
    @AfterEach
    fun stop() {
        server.close()
    }

    /**
     * A positive bonus adds coins and notifies the player.
     */
    @Test
    fun `catching a pokemon pays the bonus and tells the player`() {
        val ash = joinAndLoad()

        bonus.reward(ash)

        assertEquals(5L, rewards.balance(ash))
        assertEquals(listOf("+5 coins for your catch"), ash.messages)
    }

    /**
     * Zero bonus sends no message and leaves the balance unchanged.
     */
    @Test
    fun `zero catch bonus sends no message`() {
        config.catchBonus = 0
        val ash = joinAndLoad()

        bonus.reward(ash)

        assertEquals(0L, rewards.balance(ash))
        assertTrue(ash.messages.isEmpty())
    }

    private fun joinAndLoad(): FakeLuxPlayer {
        val ash = server.join("Ash")
        server.scheduler.tickUntil { rewards.balance(ash) != null }
        return ash
    }
}
