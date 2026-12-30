package com.novaco.luxapi.testing

import com.novaco.luxapi.commons.gui.GuiItem
import com.novaco.luxapi.commons.math.Vector3D
import com.novaco.luxapi.commons.player.Location
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FakeLuxPlayerTest {

    private val ash = FakeLuxPlayer("Ash")

    private fun menu() = FakeGui("Menu", 1, mapOf(0 to GuiItem("stone")))

    @Test
    fun `records what was sent to the player`() {
        ash.sendMessage("&aHello")
        ash.sendActionBar("&b+10")
        ash.sendTitle("Hi", "")
        ash.sendTitle("Level up", "&a5", 1, 2, 3)
        ash.playSound("minecraft:entity.player.levelup", 0.5f, 2f)
        ash.runCommand("/spawn")

        assertEquals("Ash", ash.name)
        assertTrue(ash.isPlayer())
        assertEquals(listOf("&aHello"), ash.messages)
        assertEquals(listOf("&b+10"), ash.actionBars)
        assertEquals(listOf(SentTitle("Hi", "", 10, 70, 20), SentTitle("Level up", "&a5", 1, 2, 3)), ash.titles)
        assertEquals(listOf(PlayedSound("minecraft:entity.player.levelup", 0.5f, 2f)), ash.sounds)
        assertEquals(listOf("/spawn"), ash.commands)
    }

    @Test
    fun `has only the given permissions`() {
        assertFalse(ash.hasPermission("shop.use"))
        assertTrue(FakeLuxPlayer("Misty", permissions = setOf("shop.use")).hasPermission("shop.use"))

        ash.permissions = setOf("shop.use")

        assertTrue(ash.hasPermission("shop.use"))
        assertFalse(ash.hasPermission("shop.admin"))
    }

    @Test
    fun `teleport changes the location`() {
        val target = Location("minecraft:the_nether", 1.0, 2.0, 3.0, 90f)

        assertTrue(ash.teleport(target))

        assertEquals(target, ash.location)
        assertEquals(Vector3D(1.0, 2.0, 3.0), ash.position)
    }

    @Test
    fun `an inventory snapshot can be restored`() {
        assertEquals(36, ash.freeSlots)
        ash.inventory = "sword"
        val snapshot = ash.saveInventory()
        ash.inventory = ""

        ash.restoreInventory(snapshot)

        assertEquals("sword", ash.inventory)
    }

    @Test
    fun `restoring an inventory closes the screen`() {
        menu().open(ash)
        assertNotNull(ash.screen)
        ash.restoreInventory(ash.saveInventory())
        assertNull(ash.screen)

        menu().open(ash)
        assertNotNull(ash.screen)
        ash.closeInventory()
        assertNull(ash.screen)
    }

    @Test
    fun `kick records the reason, closes the screen and takes the player offline`() {
        var closed = 0
        FakeGuiBuilder().title("Shop").onClose { closed++ }.build().open(ash)
        assertTrue(ash.isOnline)
        assertNull(ash.kickReason)

        ash.kick("&cBanned")

        assertEquals("&cBanned", ash.kickReason)
        assertNull(ash.screen)
        assertFalse(ash.isOnline)
        assertEquals(1, closed)
    }

    @Test
    fun `handle is the player itself`() {
        assertSame(ash, ash.handle)
    }
}
