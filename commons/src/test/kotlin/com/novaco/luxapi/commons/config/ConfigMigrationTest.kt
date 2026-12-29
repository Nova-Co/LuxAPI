package com.novaco.luxapi.commons.config

import com.novaco.luxapi.commons.config.annotation.Config
import com.novaco.luxapi.commons.config.annotation.NotBlank
import com.novaco.luxapi.commons.config.exception.ConfigException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

@Config("versioned.yml")
class VersionedTestConfig : LuxConfig() {
    @NotBlank
    var title: String = "Shop"
    var steps: List<String> = emptyList()

    override fun migrations() = listOf(
        ConfigMigration(2, "record the second step") { root ->
            root.node("steps").setList(String::class.java, root.node("steps").getList(String::class.java, emptyList()) + "second")
        },
        ConfigMigration(1, "rename name to title") { root ->
            root.node("title").set(root.node("name").raw())
            root.removeChild("name")
            root.node("steps").setList(String::class.java, listOf("first"))
        }
    )
}

@Config("failing.yml")
class FailingMigrationTestConfig : LuxConfig() {
    var title: String = "Shop"

    override fun migrations() = listOf(
        ConfigMigration(1, "rename name to title") { root -> root.node("title").set(root.node("name").raw()) },
        ConfigMigration(2, "break on purpose") { error("broken step") }
    )
}

@Config("duplicate.yml")
class DuplicateMigrationTestConfig : LuxConfig() {
    override fun migrations() = listOf(
        ConfigMigration(1, "one") {},
        ConfigMigration(1, "another one") {}
    )
}

@Config("plain.yml")
class PlainTestConfig : LuxConfig() {
    var title: String = "Shop"
}

class ConfigMigrationTest {

    @TempDir
    lateinit var tempDir: File

    private val file get() = File(tempDir, "versioned.yml")

    private fun load() = ConfigService.load(VersionedTestConfig::class.java, tempDir)

    private fun assertRefused(yaml: String, vararg parts: String) {
        file.writeText(yaml)
        val message = assertThrows(ConfigException::class.java) { load() }.message!!

        (parts.toList() + file.path).forEach { assertTrue(message.contains(it), "'$it' is missing in: $message") }
        assertEquals(yaml, file.readText())
        assertEquals(listOf("versioned.yml"), tempDir.list()!!.toList())
    }

    @Test
    fun `a file without a version runs every step in order`() {
        file.writeText("name: Market\n")

        val config = load()

        assertEquals("Market", config.title)
        assertEquals(listOf("first", "second"), config.steps)
        assertTrue(file.readLines().contains("config-version: 2"), file.readText())
        assertFalse(file.readText().contains("name:"))
    }

    @Test
    fun `only the steps after the version of the file run`() {
        file.writeText("config-version: 1\ntitle: Market\n")

        assertEquals(listOf("second"), load().steps)
    }

    @Test
    fun `a current file is not migrated or backed up`() {
        file.writeText("config-version: 2\ntitle: Market\n")

        assertEquals(emptyList<String>(), load().steps)
        assertEquals(listOf("versioned.yml"), tempDir.list()!!.toList())
    }

    @Test
    fun `a new file starts at the current version`() {
        val config = load()

        assertEquals(emptyList<String>(), config.steps)
        assertTrue(file.readLines().contains("config-version: 2"), file.readText())
        assertEquals(listOf("versioned.yml"), tempDir.list()!!.toList())
    }

    @Test
    fun `an empty file is treated as new`() {
        file.writeText("")

        assertEquals("Shop", load().title)
        assertEquals(listOf("versioned.yml"), tempDir.list()!!.toList())
    }

    @Test
    fun `the old file is backed up before it is rewritten`() {
        file.writeText("name: Market\n")

        load()

        assertEquals("name: Market\n", File(tempDir, "versioned.yml.v0.bak").readText())
    }

    @Test
    fun `an older backup is not overwritten`() {
        File(tempDir, "versioned.yml.v0.bak").writeText("older")
        file.writeText("name: Market\n")

        load()

        assertEquals("older", File(tempDir, "versioned.yml.v0.bak").readText())
        assertEquals("name: Market\n", File(tempDir, "versioned.yml.v0-2.bak").readText())
    }

    @Test
    fun `a failed step leaves the file as it was`() {
        val failing = File(tempDir, "failing.yml").apply { writeText("name: Market\n") }

        val message = assertThrows(ConfigException::class.java) {
            ConfigService.load(FailingMigrationTestConfig::class.java, tempDir)
        }.message!!

        listOf(failing.path, "2", "break on purpose").forEach { assertTrue(message.contains(it), message) }
        assertEquals("name: Market\n", failing.readText())
        assertEquals(listOf("failing.yml"), tempDir.list()!!.toList())
    }

    @Test
    fun `a rule that fails after the migration leaves the file as it was`() {
        assertRefused("name: ''\n", "title", "blank")
    }

    @Test
    fun `a file from a newer version is refused`() {
        assertRefused("config-version: 3\ntitle: Market\n", "3", "2")
    }

    @Test
    fun `a version that is not a whole number is refused`() {
        assertRefused("config-version: latest\ntitle: Market\n", "config-version", "latest")
        assertRefused("config-version: -1\ntitle: Market\n", "config-version", "-1")
    }

    @Test
    fun `two steps with one version are refused`() {
        val failure = assertThrows(ConfigException::class.java) {
            ConfigService.load(DuplicateMigrationTestConfig::class.java, tempDir)
        }

        assertTrue(failure.message!!.contains("DuplicateMigrationTestConfig"), failure.message)
    }

    @Test
    fun `a step version starts at one`() {
        assertThrows(IllegalArgumentException::class.java) { ConfigMigration(0, "zero") {} }
    }

    @Test
    fun `save keeps the version`() {
        val config = load()
        config.title = "Market"
        config.save()

        assertTrue(file.readLines().contains("config-version: 2"), file.readText())
        assertEquals("Market", load().title)
    }

    @Test
    fun `a class without migrations writes no version`() {
        ConfigService.load(PlainTestConfig::class.java, tempDir)

        assertFalse(File(tempDir, "plain.yml").readText().contains("config-version"))
    }
}
