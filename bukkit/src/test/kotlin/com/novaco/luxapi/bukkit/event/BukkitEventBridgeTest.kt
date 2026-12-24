package com.novaco.luxapi.bukkit.event

import com.novaco.luxapi.bukkit.player.BukkitPlayerManager
import com.novaco.luxapi.commons.event.EventBus
import com.novaco.luxapi.commons.event.Subscribe
import com.novaco.luxapi.commons.event.player.PlayerQuitEvent
import com.novaco.luxapi.commons.event.server.ServerStopEvent
import com.novaco.luxapi.commons.player.LuxPlayer
import org.bukkit.event.player.PlayerQuitEvent as BukkitPlayerQuitEvent
import org.bukkit.event.server.PluginDisableEvent
import org.bukkit.plugin.Plugin
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import java.util.UUID

/**
 * Checks what the bridge announces when the server stops.
 */
class BukkitEventBridgeTest {

    private var stops = 0
    private val order = mutableListOf<String>()

    /**
     * Counts stop events.
     */
    @Subscribe
    fun onStop(event: ServerStopEvent) {
        stops++
        order += "stop"
    }

    /**
     * Records who quit.
     */
    @Subscribe
    fun onQuit(event: PlayerQuitEvent) {
        order += event.player.name
    }

    @AfterEach
    fun tearDown() = EventBus.unregister(this)

    @Test
    fun `only the owning plugin being disabled counts as a stop`() {
        val owner = mock<Plugin>()
        val bridge = BukkitEventBridge(owner, mock<BukkitPlayerManager>())
        EventBus.register(this)

        bridge.onDisable(PluginDisableEvent(mock<Plugin>()))
        assertEquals(0, stops)
        bridge.onDisable(PluginDisableEvent(owner))
        assertEquals(1, stops)
    }

    @Test
    fun `players still online quit once, before the stop`() {
        val id = UUID.randomUUID()
        val player = mock<LuxPlayer> {
            on { name } doReturn "Ann"
            on { uniqueId } doReturn id
        }
        val manager = mock<BukkitPlayerManager> {
            on { getOnlinePlayers() } doReturn listOf(player)
            on { getPlayer(any<UUID>()) } doReturn player
        }
        val owner = mock<Plugin>()
        val bridge = BukkitEventBridge(owner, manager)
        EventBus.register(this)

        bridge.onDisable(PluginDisableEvent(owner))
        bridge.onQuit(mock<BukkitPlayerQuitEvent>())

        assertEquals(listOf("Ann", "stop"), order)
        verify(manager).logout(id)
    }
}
