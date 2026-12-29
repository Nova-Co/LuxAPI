package com.novaco.luxapi.commons

import com.novaco.luxapi.commons.config.gui.ConfigGuiInterface
import com.novaco.luxapi.commons.config.gui.ConfigMenuItem
import com.novaco.luxapi.commons.config.gui.MenuItemCooldowns
import com.novaco.luxapi.commons.config.gui.MenuItemFrame
import com.novaco.luxapi.commons.config.gui.MenuRegistry
import com.novaco.luxapi.commons.config.gui.PaginatedConfigGuiInterface
import com.novaco.luxapi.commons.config.gui.rule.PlaceholderConditionDisplayRule
import com.novaco.luxapi.commons.config.type.ConfigItemStack
import com.novaco.luxapi.commons.data.CooldownManager
import com.novaco.luxapi.commons.data.TimeGateManager
import com.novaco.luxapi.commons.discord.DiscordWebHook
import com.novaco.luxapi.commons.gui.GuiItem
import com.novaco.luxapi.commons.gui.TestGui
import com.novaco.luxapi.commons.gui.TestPagedBuilder
import com.novaco.luxapi.commons.gui.TestPlayer
import com.novaco.luxapi.commons.math.Vector3D
import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.commons.type.ExpiringMap
import com.sun.net.httpserver.HttpServer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

/**
 * Checks that the old names, which leave in 2.0, still work.
 */
@Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
class DeprecatedNamesTest {

    private class OldPlayer(override val parent: Any) : LuxPlayer {
        override val uniqueId: UUID = UUID.randomUUID()
        override val locale: String = "en_us"
        override val position: Vector3D = Vector3D(0.0, 0.0, 0.0)
        override val name: String = "Old"

        override fun sendTitle(title: String, subtitle: String) {}
        override fun kick(reason: String) {}
        override fun sendMessage(message: String) {}
        override fun hasPermission(permission: String): Boolean = false
    }

    @Test
    fun `handle and parent give the same native player`() {
        val native = Any()
        val player = TestPlayer()

        assertSame(native, OldPlayer(native).handle)
        assertSame(player.screen, player.parent)
    }

    @Test
    fun `the old menu names still compile and work`() {
        val menu: ConfigGuiInterface = PaginatedConfigGuiInterface().apply { globalItems.add(ConfigMenuItem()) }

        MenuRegistry.register("deprecated_names_test", menu)

        val found: ConfigGuiInterface? = MenuRegistry.get("deprecated_names_test")
        assertSame(menu, found)
        assertEquals(1, (menu as PaginatedConfigGuiInterface).pagedItems.size)
    }

    @Test
    fun `type and equals set the renamed config fields`() {
        val item = ConfigMenuItem().apply { type = "minecraft:clock" }
        val frame = MenuItemFrame().apply { type = "minecraft:clock" }
        val stack = ConfigItemStack().apply { type = "minecraft:clock" }
        val rule = PlaceholderConditionDisplayRule().apply { equals = "yes" }

        assertEquals(List(3) { "minecraft:clock" }, listOf(item.material, frame.material, stack.material))
        assertEquals(List(3) { "minecraft:clock" }, listOf(item.type, frame.type, stack.type))
        assertEquals("yes", rule.expected)
        assertEquals("yes", rule.equals)
    }

    @Test
    fun `globalItems fills the pages`() {
        val player = TestPlayer()

        val gui = TestPagedBuilder().rows(1).globalItems(listOf(GuiItem("paged"))).contentSlots(listOf(3)).build() as TestGui
        gui.open(player)

        assertEquals("paged", gui.shownTo.getValue(player.screen)[3]?.material)
    }

    @Test
    fun `the old names for the time left still work`() {
        val player = TestPlayer()
        val entries = ExpiringMap<String>().apply { set("key", 60_000L) }
        val cooldowns = CooldownManager<String>().apply { setCooldown("key", 60_000L) }
        val gates = TimeGateManager<String>().apply { setCooldown("kit", "key", 60_000L) }
        MenuItemCooldowns.start(player, "deprecated_names_test", 60_000L)

        val left = listOf(
            entries.remaining("key"),
            cooldowns.getRemainingTime("key"),
            gates.getRemainingTime("kit", "key"),
            MenuItemCooldowns.getRemainingMillis(player, "deprecated_names_test")
        )

        assertTrue(left.all { it in 1L..60_000L }, left.toString())
    }

    @Test
    fun `executeAsync still sends the message`() {
        val received = CompletableFuture<String>()
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/") { exchange ->
            received.complete(exchange.requestBody.readBytes().decodeToString())
            exchange.sendResponseHeaders(204, -1)
            exchange.close()
        }
        server.start()

        try {
            DiscordWebHook("http://${server.address.hostString}:${server.address.port}/").setContent("Hello").executeAsync()

            assertEquals("""{"content":"Hello"}""", received.get(10, TimeUnit.SECONDS))
        } finally {
            server.stop(0)
        }
    }
}
