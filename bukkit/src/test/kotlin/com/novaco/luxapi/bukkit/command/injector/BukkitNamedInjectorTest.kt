package com.novaco.luxapi.bukkit.command.injector

import com.novaco.luxapi.commons.command.exception.CommandParseException
import com.novaco.luxapi.commons.command.injector.CompletingInjector
import com.novaco.luxapi.commons.command.sender.CommandSender
import com.novaco.luxapi.commons.i18n.LanguageManager
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.World
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.mockito.MockedStatic
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.io.File

class BukkitNamedInjectorTest {

    private val sender: CommandSender = mock()
    private val worlds = BukkitWorldInjector()
    private val materials = BukkitMaterialInjector()

    private fun withBukkit(test: (MockedStatic<Bukkit>) -> Unit) = mockStatic(Bukkit::class.java).use(test)

    private fun world(name: String): World = mock<World>().also { whenever(it.name).thenReturn(name) }

    private fun CompletingInjector<*>.failure(vararg args: String): String? =
        assertThrows(CommandParseException::class.java) { instantiate(sender, arrayOf(*args), 0) }.message

    @Test
    fun `finds a loaded world at the given index`() = withBukkit { bukkit ->
        val nether = world("Nether")
        bukkit.`when`<Any> { Bukkit.getWorld("Nether") }.thenReturn(nether)

        assertSame(nether, worlds.instantiate(sender, arrayOf("tp", "Nether"), 1))
    }

    @Test
    fun `explains a missing or unknown world`() = withBukkit {
        assertEquals("§cError: Please specify a world name.", worlds.failure())
        assertEquals("§cError: Could not find world 'moon'.", worlds.failure("moon"))
    }

    @Test
    fun `suggests worlds in any letter case`() = withBukkit { bukkit ->
        val loaded = listOf(world("Nether"), world("spawn"), world("NEW"))
        bukkit.`when`<Any> { Bukkit.getWorlds() }.thenReturn(loaded)

        assertEquals(listOf("Nether", "NEW"), worlds.getSuggestions(sender, arrayOf("Ne"), 0))
        assertEquals(listOf("Nether", "spawn", "NEW"), worlds.getSuggestions(sender, emptyArray(), 0))
    }

    @Test
    fun `finds a material in any letter case`() {
        assertEquals(Material.DIAMOND_SWORD, materials.instantiate(sender, arrayOf("diamond_sword"), 0))
        assertEquals(Material.STONE, materials.instantiate(sender, arrayOf("give", "minecraft:stone"), 1))
    }

    @Test
    fun `explains a missing or unknown material`() {
        assertEquals("§cError: Please specify a material.", materials.failure())
        assertEquals("§cError: Unknown material 'Cheese'.", materials.failure("Cheese"))
    }

    @Test
    fun `suggests materials in any letter case`() {
        assertEquals(
            Material.entries.map { it.name }.filter { it.startsWith("DIAMOND_S") },
            materials.getSuggestions(sender, arrayOf("Diamond_s"), 0)
        )
        assertTrue("DIAMOND_SWORD" in materials.getSuggestions(sender, arrayOf("Diamond_s"), 0))
        assertEquals(Material.entries.size, materials.getSuggestions(sender, emptyArray(), 0).size)
    }

    @Test
    fun `texts come from the language files`(@TempDir folder: File) = withBukkit {
        val file = File(folder, "en_us.json")
        file.writeText(
            """
            {
              "luxapi.command.missing_world": "which world",
              "luxapi.command.world_not_found": "no world {world}",
              "luxapi.command.missing_material": "which material",
              "luxapi.command.material_not_found": "no material {material}"
            }
            """.trimIndent()
        )
        LanguageManager.loadLanguages(folder)
        try {
            assertEquals("which world", worlds.failure())
            assertEquals("no world moon", worlds.failure("moon"))
            assertEquals("which material", materials.failure())
            assertEquals("no material Cheese", materials.failure("Cheese"))
        } finally {
            file.delete()
            LanguageManager.loadLanguages(folder)
        }
    }
}
