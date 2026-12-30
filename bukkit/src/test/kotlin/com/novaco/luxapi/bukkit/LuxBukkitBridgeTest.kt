package com.novaco.luxapi.bukkit

import com.novaco.luxapi.commons.player.InMemoryPlayerLookupService
import com.novaco.luxapi.commons.player.PlayerLookupService
import com.novaco.luxapi.commons.service.ServiceManager
import org.bukkit.Server
import org.bukkit.plugin.Plugin
import org.bukkit.plugin.PluginManager
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertSame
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

    @Test
    fun `uses the player lookup of the consumer, or the default one`() {
        val plugins = mock<PluginManager>()
        val server = mock<Server> { on { pluginManager } doReturn plugins }
        val plugin = mock<Plugin> { on { this.server } doReturn server }
        ServiceManager.unregister(PlayerLookupService::class.java)

        LuxBukkitBridge.initialize(plugin)
        val default = ServiceManager.get(PlayerLookupService::class.java)
        assertNotNull(default)
        assertSame(default, LuxBukkitBridge.playerLookupService)

        val own = InMemoryPlayerLookupService()
        ServiceManager.register(PlayerLookupService::class.java, own)
        LuxBukkitBridge.initialize(plugin)
        assertSame(own, LuxBukkitBridge.playerLookupService)
    }
}
