package com.example.dailyreward

import com.novaco.luxapi.commons.config.ConfigService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * Tests what `daily.yml` holds and refuses.
 */
class DailyConfigTest {

    @TempDir
    lateinit var folder: File

    /**
     * Owners find every setting in the file, with its default.
     */
    @Test
    fun `the first start writes the defaults`() {
        ConfigService.load(DailyConfig::class.java, folder)

        val lines = File(folder, "daily.yml").readLines()
        assertTrue(lines.containsAll(listOf("reward: 100", "catch-bonus: 5", "cooldown-hours: 24")), "$lines")
    }

    /**
     * A mistake in the file does not change a running server.
     */
    @Test
    fun `a negative reward is refused and the old values stay`() {
        val config = ConfigService.load(DailyConfig::class.java, folder)
        File(folder, "daily.yml").writeText("reward: -5")

        assertFalse(config.tryReload())
        assertEquals(100, config.reward)
    }
}
