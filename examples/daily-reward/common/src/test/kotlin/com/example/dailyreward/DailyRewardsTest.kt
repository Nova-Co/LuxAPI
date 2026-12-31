package com.example.dailyreward

import com.novaco.luxapi.database.LuxDatabase
import com.novaco.luxapi.testing.FakeLuxPlayer
import com.novaco.luxapi.testing.LuxTestServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/**
 * Tests the rules of the daily reward, with a clock set by hand.
 */
class DailyRewardsTest {

    private val day = 24 * 60 * 60 * 1000L
    private val config = DailyConfig()
    private val rewards = DailyRewards(config, DailyRewardMod.wallets) { now }
    private var now = 1_000_000_000_000L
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
     * The amount comes from the config.
     */
    @Test
    fun `the first claim pays the reward of the config`() {
        config.reward = 70
        val ash = joinAndLoad()

        assertTrue(rewards.claim(ash))
        assertEquals(70L, rewards.balance(ash))
    }

    /**
     * One millisecond before the end is still too early.
     */
    @Test
    fun `a second claim pays only when the time is up`() {
        val ash = joinAndLoad()
        rewards.claim(ash)

        now += day - 1
        assertFalse(rewards.claim(ash))
        assertEquals(100L, rewards.balance(ash))
        assertEquals(1L, rewards.timeLeft(ash))

        now += 1
        assertTrue(rewards.claim(ash))
        assertEquals(200L, rewards.balance(ash))
    }

    /**
     * The amount that was added is returned, for the message.
     */
    @Test
    fun `a catch adds the bonus`() {
        val ash = joinAndLoad()

        assertEquals(5, rewards.addCatchBonus(ash))
        assertEquals(5L, rewards.balance(ash))
    }

    /**
     * An owner who turns the bonus off gets no message about it either.
     */
    @Test
    fun `a bonus of zero adds nothing`() {
        config.catchBonus = 0
        val ash = joinAndLoad()

        assertEquals(0, rewards.addCatchBonus(ash))
        assertEquals(0L, rewards.balance(ash))
    }

    /**
     * Leaving saves the wallet, and joining loads it again.
     */
    @Test
    fun `the balance is still there after rejoining`() {
        val before = joinAndLoad()
        rewards.claim(before)
        server.quit(before)

        val ash = joinAndLoad()

        assertEquals(100L, rewards.balance(ash))
        assertFalse(rewards.claim(ash))
    }

    /**
     * The data arrives a moment after the player.
     */
    @Test
    fun `nothing is paid while the data is loading`() {
        val ash = server.join("Ash")

        assertNothingIsPaid(ash)
    }

    /**
     * A failed load must not replace the saved balance with an empty one.
     */
    @Test
    fun `nothing is paid or saved when the storage is down`() {
        server.dataStore.failure = IllegalStateException("down")
        val ash = server.join("Ash")
        server.scheduler.tick(5)

        assertNothingIsPaid(ash)

        server.dataStore.failure = null
        server.quit(ash)
        assertEquals(emptyMap<String, Map<String, String>>(), server.dataStore.entries)
    }

    private fun assertNothingIsPaid(player: FakeLuxPlayer) {
        assertNull(rewards.balance(player))
        assertNull(rewards.timeLeft(player))
        assertFalse(rewards.claim(player))
        assertEquals(0, rewards.addCatchBonus(player))
    }

    private fun joinAndLoad(): FakeLuxPlayer {
        val ash = server.join("Ash")
        server.scheduler.tickUntil { rewards.balance(ash) != null }
        return ash
    }
}
