package com.novaco.luxapi.bukkit.event

import com.novaco.luxapi.bukkit.player.BukkitPlayerManager
import com.novaco.luxapi.commons.event.EventBus
import com.novaco.luxapi.commons.event.Subscribe
import com.novaco.luxapi.commons.event.server.ServerStopEvent
import org.bukkit.event.server.PluginDisableEvent
import org.bukkit.plugin.Plugin
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock

/**
 * Checks when the bridge announces a server stop.
 */
class BukkitEventBridgeTest {

    private var stops = 0

    /**
     * Counts stop events.
     */
    @Subscribe
    fun onStop(event: ServerStopEvent) {
        stops++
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
}
