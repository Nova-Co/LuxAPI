package com.novaco.luxapi.commons.config

import com.novaco.luxapi.commons.config.annotation.Config
import org.junit.jupiter.api.Assertions.assertEquals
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

    @Test
    fun `a config class with a companion object reloads`() {
        val companion = ConfigService.load(CompanionTestConfig::class.java, tempDir)
        File(tempDir, "companion.yml").writeText("title: Market\n")

        companion.reload()

        assertEquals("Market", companion.title)
    }
}
