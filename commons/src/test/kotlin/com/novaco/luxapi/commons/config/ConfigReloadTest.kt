package com.novaco.luxapi.commons.config

import com.novaco.luxapi.commons.config.annotation.Config
import com.novaco.luxapi.commons.config.exception.ConfigException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

@Config("companion.yml")
class CompanionTestConfig : LuxConfig() {
    var title: String = "Shop"

    companion object {
        val titles = mutableListOf<String>()
    }
}

class ConfigReloadTest {

    @TempDir
    lateinit var tempDir: File

    private val file get() = File(tempDir, "shop.yml")
    private lateinit var config: ShopTestConfig

    @BeforeEach
    fun load() {
        config = ConfigService.load(ShopTestConfig::class.java, tempDir)
    }

    @Test
    fun `tryReload takes over the new values`() {
        file.writeText("stack-limit: 32\n")

        assertTrue(config.tryReload())
        assertEquals(32, config.stackLimit)
    }

    @Test
    fun `tryReload keeps every old value when the file is refused`() {
        file.writeText("title: Market\nstack-limit: 500\n")

        assertFalse(config.tryReload())
        assertEquals("Shop", config.title)
        assertEquals(16, config.stackLimit)
    }

    @Test
    fun `tryReload reports broken yaml`() {
        file.writeText("title: [unterminated\n")

        assertFalse(config.tryReload())
        assertEquals("Shop", config.title)
    }

    @Test
    fun `tryReload of a config without a file throws`() {
        assertThrows(IllegalStateException::class.java) { ShopTestConfig().tryReload() }
    }

    @Test
    fun `reload throws and keeps every old value`() {
        file.writeText("title: Market\nstack-limit: 500\n")

        assertThrows(ConfigException::class.java) { config.reload() }
        assertEquals("Shop", config.title)
    }

    @Test
    fun `onReload runs after the new values are in place`() {
        val seen = mutableListOf<Int>()
        config.onReload { seen += config.stackLimit }
        file.writeText("stack-limit: 32\n")

        config.reload()
        config.tryReload()

        assertEquals(listOf(32, 32), seen)
    }

    @Test
    fun `onReload does not run after a failed reload`() {
        var calls = 0
        config.onReload { calls++ }
        file.writeText("stack-limit: 500\n")

        config.tryReload()

        assertEquals(0, calls)
    }

    @Test
    fun `a callback that throws does not stop the next one`() {
        var calls = 0
        config.onReload { error("broken callback") }
        config.onReload { calls++ }

        assertTrue(config.tryReload())
        assertEquals(1, calls)
    }

    @Test
    fun `a config class with a companion object reloads`() {
        val companion = ConfigService.load(CompanionTestConfig::class.java, tempDir)
        File(tempDir, "companion.yml").writeText("title: Market\n")

        companion.reload()

        assertEquals("Market", companion.title)
    }
}
