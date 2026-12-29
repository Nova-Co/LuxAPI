package com.novaco.luxapi.commons.config.gui

import com.novaco.luxapi.commons.config.ConfigService
import com.novaco.luxapi.commons.config.LuxConfig
import com.novaco.luxapi.commons.config.annotation.Config
import com.novaco.luxapi.commons.config.gui.action.GiveItemClickAction
import com.novaco.luxapi.commons.gui.TestGui
import com.novaco.luxapi.commons.gui.TestPagedBuilder
import com.novaco.luxapi.commons.gui.TestPlayer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

@Config("menu.yml")
class MenuFileConfig : LuxConfig() {
    var menu: PaginatedConfigGuiInterface = PaginatedConfigGuiInterface()
}

/**
 * Checks that menu files written before 1.11 still load.
 */
class OldConfigKeysTest {

    @TempDir
    lateinit var folder: File

    private val player = TestPlayer()

    @BeforeEach
    fun registerTypes() = ConfigGuiRegistries.init()

    @Test
    fun `an old menu file shows the same items`() {
        val menu = load(OLD_MENU)

        val item = menu.items.single()
        val gui = menu.populatePaginated(TestPagedBuilder(), player).build() as TestGui
        gui.open(player)

        assertEquals("minecraft:clock", item.toGuiItem(player)?.material)
        assertEquals("minecraft:compass", item.nextFrameGuiItem(player)?.material)
        assertEquals("minecraft:apple", (item.clickActions.single() as GiveItemClickAction).item.type)
        assertEquals("minecraft:paper", gui.shownTo.getValue(player.screen)[9]?.material)
    }

    @Test
    fun `an old placeholder rule compares with the same value`() {
        val menu = load(
            """
            menu:
              items:
              - type: minecraft:emerald
                display-rules:
                - type: placeholder_equals
                  placeholder: ready
                  equals: ready
              - type: minecraft:emerald
                display-rules:
                - type: placeholder_equals
                  placeholder: ready
                  equals: other
                  else-item:
                    type: minecraft:coal
            """
        )

        assertEquals(listOf("minecraft:emerald", "minecraft:coal"), menu.items.map { it.toGuiItem(player)?.material })
    }

    private fun load(yaml: String): PaginatedConfigGuiInterface {
        File(folder, "menu.yml").writeText(yaml.trimIndent())
        return ConfigService.load(MenuFileConfig::class.java, folder).menu
    }

    private companion object {
        const val OLD_MENU = """
            menu:
              rows: 2
              content-positions: [9]
              global-items:
              - type: minecraft:paper
              items:
              - type: minecraft:clock
                positions: [0]
                frames:
                - type: minecraft:compass
                click-actions:
                - type: give_item
                  item:
                    type: minecraft:apple
        """
    }
}
