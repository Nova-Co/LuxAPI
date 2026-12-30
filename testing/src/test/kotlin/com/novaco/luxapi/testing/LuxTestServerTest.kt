package com.novaco.luxapi.testing

import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.config.gui.MenuItemCooldowns
import com.novaco.luxapi.commons.data.DataStore
import com.novaco.luxapi.commons.economy.EconomyService
import com.novaco.luxapi.commons.event.EventBus
import com.novaco.luxapi.commons.event.LuxEvent
import com.novaco.luxapi.commons.event.player.PlayerJoinEvent
import com.novaco.luxapi.commons.event.player.PlayerQuitEvent
import com.novaco.luxapi.commons.event.server.ServerStopEvent
import com.novaco.luxapi.commons.gui.GuiBuilder
import com.novaco.luxapi.commons.gui.PaginatedGuiBuilder
import com.novaco.luxapi.commons.permission.LuxPermissions
import com.novaco.luxapi.commons.permission.PermissionChecker
import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.commons.player.PlayerLookupService
import com.novaco.luxapi.commons.player.PlayerManager
import com.novaco.luxapi.commons.scheduler.LuxScheduler
import com.novaco.luxapi.commons.service.ServiceManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

class LuxTestServerTest {

    private class ShopEvent(val item: String) : LuxEvent

    private val services = listOf(
        PlayerManager::class.java,
        PlayerLookupService::class.java,
        PermissionChecker::class.java,
        EconomyService::class.java,
        DataStore::class.java
    )

    @Test
    fun `opening installs every fake`() = LuxTestServer().use { server ->
        assertTrue(services.all { ServiceManager.has(it) })
        assertSame(server.economy, LuxAPI.getEconomyService())
        assertSame(server.dataStore, ServiceManager.get(DataStore::class.java))
        assertSame(server.scheduler, LuxAPI.getScheduler())
        assertTrue(LuxAPI.createMenu() is FakeGuiBuilder)
        assertTrue(LuxAPI.createPaginatedMenu() is FakePaginatedGuiBuilder)
        assertTrue(server.players.isEmpty())
    }

    @Test
    fun `a joined player can be found`() = LuxTestServer().use { server ->
        val ash = server.join("Ash")

        assertSame(ash, PlayerManager.getPlayer("Ash"))
        assertSame(ash, PlayerManager.getPlayer("aSH"))
        assertSame(ash, PlayerManager.getPlayer(ash.uniqueId))
        assertEquals(listOf<LuxPlayer>(ash), PlayerManager.getOnlinePlayers())
        assertEquals(listOf(ash), server.players)

        server.quit(ash)

        assertNull(PlayerManager.getPlayer("Ash"))
        assertNull(PlayerManager.getPlayer(ash.uniqueId))
        assertTrue(server.players.isEmpty())
        assertEquals(ash.uniqueId, ServiceManager.get(PlayerLookupService::class.java)!!.resolveUuid("ash"))
    }

    @Test
    fun `join adds the player before the event`() = LuxTestServer().use { server ->
        val found = mutableListOf<LuxPlayer?>()
        EventBus.subscribe<PlayerJoinEvent> { found += PlayerManager.getPlayer(it.player.uniqueId) }

        val ash = server.join("Ash")

        assertEquals(listOf<LuxPlayer?>(ash), found)
    }

    @Test
    fun `quit closes the screen, fires the event and then removes the player`() = LuxTestServer().use { server ->
        val order = mutableListOf<String>()
        val ash = server.join("Ash")
        LuxAPI.createMenu().onClose { order += "close handler" }.build().open(ash)
        EventBus.subscribe<PlayerQuitEvent> {
            order += "quit event"
            assertSame(ash, PlayerManager.getPlayer("Ash"))
            order += "found"
        }

        server.quit(ash)

        assertEquals(listOf("close handler", "quit event", "found"), order)
        assertNull(ash.screen)
        assertFalse(ash.isOnline)
        assertNull(PlayerManager.getPlayer("Ash"))
    }

    @Test
    fun `a gui opened by a quit listener is closed when the player is gone`() = LuxTestServer().use { server ->
        val closed = mutableListOf<LuxPlayer>()
        val menu = LuxAPI.createMenu().onClose { closed += it }.build()
        val ash = server.join("Ash")
        EventBus.subscribe<PlayerQuitEvent> { menu.open(it.player) }

        server.quit(ash)

        assertNull(ash.screen)
        assertFalse(menu.hasViewers())
        assertEquals(listOf<LuxPlayer>(ash), closed)
    }

    @Test
    fun `a new server starts without the menu cooldowns of the old one`() {
        val uuid = UUID.randomUUID()
        LuxTestServer().use { MenuItemCooldowns.start(it.join("Ash", uuid), "daily", 60_000) }

        LuxTestServer().use { assertFalse(MenuItemCooldowns.isOnCooldown(it.join("Ash", uuid), "daily")) }
    }

    @Test
    fun `a player who comes back keeps their UUID`() = LuxTestServer().use { server ->
        val first = server.join("Ash")
        val misty = server.join("Misty")
        server.quit(first)

        val second = server.join("ash")
        assertEquals(first.uniqueId, second.uniqueId)
        assertNotEquals(first.uniqueId, misty.uniqueId)

        server.quit(misty)
        assertSame(misty, server.join(misty))
        assertTrue(misty.isOnline)
        assertEquals(listOf(second, misty), server.players)

        server.quit(second)
        val chosen = UUID.randomUUID()
        assertEquals(chosen, server.join("Ash", chosen).uniqueId)
    }

    @Test
    fun `joining twice is refused`() = LuxTestServer().use { server ->
        val ash = server.join("Ash")

        assertThrows(IllegalArgumentException::class.java) { server.join("ASH") }
        assertThrows(IllegalArgumentException::class.java) { server.join("Misty", ash.uniqueId) }
        assertThrows(IllegalArgumentException::class.java) { server.join(ash) }
        assertThrows(IllegalArgumentException::class.java) { server.quit(FakeLuxPlayer("Misty")) }
        assertEquals(listOf(ash), server.players)
    }

    @Test
    fun `a kicked player leaves the server`() = LuxTestServer().use { server ->
        val quits = server.record<PlayerQuitEvent>()
        val ash = server.join("Ash")

        ash.kick("&cBye")

        assertEquals("&cBye", ash.kickReason)
        assertEquals(listOf<LuxPlayer>(ash), quits.map { it.player })
        assertFalse(ash.isOnline)
        assertTrue(server.players.isEmpty())
    }

    @Test
    fun `a player kicked while joining is offline afterwards`() = LuxTestServer().use { server ->
        val quits = server.record<PlayerQuitEvent>()
        EventBus.subscribe<PlayerJoinEvent> { it.player.kick("Banned") }

        val ash = server.join("Ash")

        assertFalse(ash.isOnline)
        assertEquals("Banned", ash.kickReason)
        assertTrue(server.players.isEmpty())
        assertEquals(1, quits.size)
    }

    @Test
    fun `a kick while leaving does not repeat the quit`() = LuxTestServer().use { server ->
        val quits = server.record<PlayerQuitEvent>()
        val ash = server.join("Ash")
        LuxAPI.createMenu().onClose { it.kick("from the menu") }.build().open(ash)
        server.quit(ash)
        assertEquals(1, quits.size)

        EventBus.subscribe<PlayerQuitEvent> { it.player.kick("from the event") }
        val misty = server.join("Misty")
        server.quit(misty)

        assertEquals("from the event", misty.kickReason)
        assertEquals(listOf<LuxPlayer>(ash, misty), quits.map { it.player })
        assertTrue(server.players.isEmpty())
    }

    @Test
    fun `permissions come from the player`() = LuxTestServer().use { server ->
        val ash = server.join("Ash", permissions = setOf("shop.use"))
        val misty = server.join("Misty")

        assertTrue(LuxPermissions.has(ash, "shop.use"))
        assertFalse(LuxPermissions.has(misty, "shop.use"))
    }

    @Test
    fun `metadata is gone after quitting`() = LuxTestServer().use { server ->
        val ash = server.join("Ash")
        ash.setMetadata("streak", 3)
        assertTrue(ash.hasMetadata("streak"))

        server.quit(ash)

        assertFalse(ash.hasMetadata("streak"))
    }

    @Test
    fun `record lists the events of exactly that class from then on`() = LuxTestServer().use { server ->
        EventBus.fire(ShopEvent("before"))
        val bought = server.record<ShopEvent>()
        val joins = server.record(PlayerJoinEvent::class.java)
        assertTrue(bought.isEmpty())

        EventBus.fire(ShopEvent("potion"))
        EventBus.fire(ShopEvent("ball"))

        assertEquals(listOf("potion", "ball"), bought.map { it.item })
        assertTrue(joins.isEmpty())
    }

    @Test
    fun `closing makes players quit and then stops the server`() {
        val order = mutableListOf<String>()
        LuxTestServer().use { server ->
            EventBus.subscribe<PlayerQuitEvent> { order += it.player.name }
            EventBus.subscribe<ServerStopEvent> { order += "stop, ${server.players.size} online" }
            server.join("Ash")
            server.join("Misty")
        }

        assertEquals(listOf("Ash", "Misty", "stop, 0 online"), order)
    }

    @Test
    fun `nothing is left after close`() = checkNothingIsLeft { server ->
        server.close()
    }

    @Test
    fun `nothing is left after a test that throws`() = checkNothingIsLeft { server ->
        assertThrows(IllegalStateException::class.java) { server.use { error("boom") } }
    }

    @Test
    fun `nothing is left when a close handler fails while closing`() = checkNothingIsLeft { server ->
        LuxAPI.createMenu().onClose { throw AssertionError("wrong") }.build().open(server.join("Misty"))
        val quits = server.record<PlayerQuitEvent>()

        assertEquals("wrong", assertThrows(AssertionError::class.java) { server.close() }.message)
        assertEquals(listOf("Ash", "Misty"), quits.map { it.player.name })
    }

    private fun checkNothingIsLeft(close: (LuxTestServer) -> Unit) {
        val before = Triple(LuxAPI.schedulerProvider, LuxAPI.guiProvider, LuxAPI.paginatedGuiProvider)
        val scheduler: () -> LuxScheduler = { ManualScheduler() }
        val menu: () -> GuiBuilder = { FakeGuiBuilder() }
        val paginated: () -> PaginatedGuiBuilder = { FakePaginatedGuiBuilder() }
        try {
            LuxAPI.schedulerProvider = scheduler
            LuxAPI.guiProvider = menu
            LuxAPI.paginatedGuiProvider = paginated
            var events = 0
            val server = LuxTestServer()
            server.join("Ash")
            server.scheduler.runRepeating(1, 1) { }
            EventBus.subscribe<ShopEvent> { events++ }

            close(server)
            EventBus.fire(ShopEvent("late"))

            assertSame(scheduler, LuxAPI.schedulerProvider)
            assertSame(menu, LuxAPI.guiProvider)
            assertSame(paginated, LuxAPI.paginatedGuiProvider)
            assertTrue(services.none { ServiceManager.has(it) })
            assertEquals(0, events)
            assertTrue(server.scheduler.pendingTasks.isEmpty())
            assertTrue(server.players.isEmpty())
            LuxTestServer().close()
        } finally {
            LuxAPI.schedulerProvider = before.first
            LuxAPI.guiProvider = before.second
            LuxAPI.paginatedGuiProvider = before.third
        }
    }

    @Test
    fun `a second open server is refused`() {
        LuxTestServer().use { first ->
            val refused = assertThrows(IllegalStateException::class.java) { LuxTestServer() }
            assertTrue("close()" in refused.message.orEmpty(), refused.message)

            assertSame(first.join("Ash"), PlayerManager.getPlayer("Ash"))
            assertSame(first.scheduler, LuxAPI.getScheduler())
        }
        LuxTestServer().use { second -> assertNotNull(second.join("Ash")) }
    }

    @Test
    fun `closing twice is safe, and a closed server is refused`() {
        val old = LuxTestServer()
        old.close()
        assertThrows(IllegalStateException::class.java) { old.join("Ash") }
        assertThrows(IllegalStateException::class.java) { old.record<ShopEvent>() }

        LuxTestServer().use { current ->
            val ash = current.join("Ash")
            old.close()
            assertSame(ash, PlayerManager.getPlayer("Ash"))
            assertSame(current.scheduler, LuxAPI.getScheduler())
        }
    }

    @Test
    fun `opening removes services and listeners of an earlier test`() {
        var events = 0
        ServiceManager.register(String::class.java, "left over")
        EventBus.subscribe<ShopEvent> { events++ }

        LuxTestServer().use {
            EventBus.fire(ShopEvent("potion"))

            assertFalse(ServiceManager.has(String::class.java))
            assertEquals(0, events)
        }
    }
}
