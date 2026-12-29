package com.novaco.luxapi.bukkit.event

import com.novaco.luxapi.bukkit.player.BukkitPlayerManager
import com.novaco.luxapi.commons.event.EventBus
import com.novaco.luxapi.commons.event.player.PlayerChatEvent
import com.novaco.luxapi.commons.event.player.PlayerJoinEvent
import com.novaco.luxapi.commons.event.player.PlayerQuitEvent
import com.novaco.luxapi.commons.event.server.ServerStopEvent
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.AsyncPlayerChatEvent
import org.bukkit.event.player.PlayerJoinEvent as BukkitPlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent as BukkitPlayerQuitEvent
import org.bukkit.event.server.PluginDisableEvent
import org.bukkit.plugin.Plugin

/**
 * Bridges native Bukkit player events into the cross-platform LuxAPI [EventBus],
 * mirroring `FabricEventBridge`/`NeoForgeEventBridge`'s role on the modded platforms.
 *
 * @param plugin The owning plugin instance, required to register listeners with Bukkit.
 * @param playerManager The [BukkitPlayerManager] used to resolve/cache [com.novaco.luxapi.commons.player.LuxPlayer] wrappers.
 */
class BukkitEventBridge(private val plugin: Plugin, private val playerManager: BukkitPlayerManager) : Listener {

    @Volatile
    private var stopped = false

    /**
     * Registers this bridge with the Bukkit plugin manager.
     */
    fun register() {
        plugin.server.pluginManager.registerEvents(this, plugin)
    }

    /**
     * Creates the LuxAPI player and fires [PlayerJoinEvent]. Bukkit calls it.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    fun onJoin(event: BukkitPlayerJoinEvent) {
        val luxPlayer = playerManager.login(event.player)
        EventBus.fire(PlayerJoinEvent(luxPlayer))
    }

    /**
     * Fires [PlayerQuitEvent] and then forgets the LuxAPI player. Bukkit calls it.
     * Does nothing after [onDisable], which already did this.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    fun onQuit(event: BukkitPlayerQuitEvent) {
        if (stopped) return
        val luxPlayer = playerManager.getPlayer(event.player.uniqueId)
        if (luxPlayer != null) {
            EventBus.fire(PlayerQuitEvent(luxPlayer))
        }
        playerManager.logout(event.player.uniqueId)
    }

    /**
     * Sends the quit event for everyone still online, then the stop event, while the owning plugin
     * is still enabled. Bukkit removes players only after plugins are disabled, so their own quit
     * events would come too late.
     */
    @EventHandler
    fun onDisable(event: PluginDisableEvent) {
        if (event.plugin != plugin || stopped) return
        stopped = true
        playerManager.getOnlinePlayers().forEach { player ->
            EventBus.fire(PlayerQuitEvent(player))
            playerManager.logout(player.uniqueId)
        }
        EventBus.fire(ServerStopEvent())
    }

    /**
     * Offers chat to LuxAPI listeners after other plugins had their say. Messages that a plugin
     * already cancelled are ignored, and the server delivers everything no listener changed.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onChat(event: AsyncPlayerChatEvent) {
        val luxPlayer = playerManager.getPlayer(event.player.uniqueId) ?: return
        val recipients = event.recipients.mapNotNull { playerManager.getPlayer(it.uniqueId) }.toMutableSet()

        val luxEvent = PlayerChatEvent(luxPlayer, event.message, recipients = recipients)
        EventBus.fire(luxEvent)

        if (!luxEvent.isCancelled && !luxEvent.isModified) return
        event.isCancelled = true
        if (luxEvent.isCancelled) return

        val renderedText = luxEvent.getRenderedMessage()
        luxEvent.recipients.forEach { recipient ->
            (recipient.handle as? Player)?.sendMessage(renderedText)
        }
    }
}
