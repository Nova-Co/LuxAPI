package com.novaco.luxapi.bukkit

import org.bukkit.Server
import org.bukkit.plugin.Plugin
import org.bukkit.plugin.PluginManager
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

/**
 * Checks that the bridge starts on a server without optional plugins.
 */
class LuxBukkitBridgeTest {

    @Test
    fun `starts without PlaceholderAPI`() {
        val plugins = mock<PluginManager>()
        val server = mock<Server> { on { pluginManager } doReturn plugins }
        val plugin = mock<Plugin> { on { this.server } doReturn server }

        assertDoesNotThrow { LuxBukkitBridge.initialize(plugin) }
    }
}
