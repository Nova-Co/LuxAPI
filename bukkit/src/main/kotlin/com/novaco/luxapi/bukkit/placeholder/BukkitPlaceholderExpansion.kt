package com.novaco.luxapi.bukkit.placeholder

import com.novaco.luxapi.bukkit.player.BukkitPlayerManager
import com.novaco.luxapi.commons.chat.placeholder.PlaceholderManager
import me.clip.placeholderapi.expansion.PlaceholderExpansion
import org.bukkit.entity.Player

/**
 * Soft-dependency bridge exposing LuxAPI's own [PlaceholderManager] registry as a
 * PlaceholderAPI expansion (`%lux_<identifier>_<params>%`), so placeholders registered
 * through LuxAPI's platform-agnostic [com.novaco.luxapi.commons.chat.placeholder.PlaceholderProvider]
 * work in any other plugin that resolves via PlaceholderAPI, not just LuxAPI's own text pipeline.
 *
 * This class only loads when PlaceholderAPI is installed, so check for the plugin before using it.
 * [com.novaco.luxapi.bukkit.LuxBukkitBridge.initialize] does this and registers it for you.
 */
class BukkitPlaceholderExpansion(private val playerManager: BukkitPlayerManager) : PlaceholderExpansion() {

    override fun getIdentifier(): String = "lux"
    override fun getAuthor(): String = "LuxAPI"
    override fun getVersion(): String = "1.0"
    override fun persist(): Boolean = true

    override fun onPlaceholderRequest(player: Player?, params: String): String? {
        val luxPlayer = player?.let { playerManager.getPlayer(it.uniqueId) }
        val token = "%$params%"
        val result = PlaceholderManager.replace(luxPlayer, token)
        return if (result == token) null else result
    }

    companion object {
        /**
         * Registers this expansion with PlaceholderAPI. Call it only when that plugin is installed.
         *
         * @return Whether PlaceholderAPI accepted the expansion.
         */
        fun register(playerManager: BukkitPlayerManager): Boolean {
            return BukkitPlaceholderExpansion(playerManager).register()
        }
    }
}
