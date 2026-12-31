package com.example.dailyreward

import com.novaco.luxapi.commons.config.ConfigService
import com.novaco.luxapi.database.LuxDatabase
import com.novaco.luxapi.testing.LuxTestServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Tests the answers of `/daily` and `/daily reload`.
 */
class DailyCommandTest {

    @TempDir
    lateinit var folder: File

    private var now = 1_000_000_000_000L
    private lateinit var server: LuxTestServer
    private lateinit var config: DailyConfig
    private lateinit var rewards: DailyRewards
    private lateinit var command: DailyCommand

    /**
     * Starts a server and loads the config from a real file.
     */
    @BeforeEach
    fun start() {
        server = LuxTestServer()
        LuxDatabase.init()
        config = ConfigService.load(DailyConfig::class.java, folder)
        rewards = DailyRewards(config, DailyRewardMod.wallets) { now }
        command = DailyCommand(DailyMenu(rewards), config)
    }

    /**
     * Stops the server.
     */
    @AfterEach
    fun stop() {
        server.close()
    }

    /**
     * A player who types the command right after joining gets an answer.
     */
    @Test
    fun `the command says that the data is still loading`() {
        val ash = server.join("Ash")

        command.open(ash)

        assertEquals(listOf("Your data is still loading, try again in a moment"), ash.messages)
        assertNull(ash.screen)
    }

    /**
     * With the data loaded the menu opens without a message.
     */
    @Test
    fun `the command opens the menu`() {
        val ash = server.join("Ash")
        server.scheduler.tickUntil { rewards.balance(ash) != null }

        command.open(ash)

        assertEquals("Daily Reward", ash.screen?.title)
        assertEquals(emptyList<String>(), ash.messages)
    }

    /**
     * The new time also counts for players who claimed before the reload.
     */
    @Test
    fun `reload applies a shorter cooldown to an earlier claim`() {
        val ash = server.join("Ash")
        server.scheduler.tickUntil { rewards.balance(ash) != null }
        rewards.claim(ash)
        now += TimeUnit.HOURS.toMillis(2)
        File(folder, "daily.yml").writeText("cooldown-hours: 1")

        command.reload(ash)

        assertEquals(listOf("Config reloaded"), ash.messages)
        assertEquals(0L, rewards.timeLeft(ash))
    }

    /**
     * The owner learns about the mistake, and players notice nothing.
     */
    @Test
    fun `reload names a mistake and keeps the old values`() {
        val ash = server.join("Ash")
        File(folder, "daily.yml").writeText("reward: -5")

        command.reload(ash)

        assertEquals(listOf("The config has a mistake, see the log"), ash.messages)
        assertEquals(100, config.reward)
    }
}
