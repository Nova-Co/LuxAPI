package com.novaco.luxapi.commons.player

import com.novaco.luxapi.commons.service.ServiceManager
import java.util.UUID

/**
 * Responsible for managing and retrieving online players.
 *
 * Call it directly, as in `PlayerManager.getPlayer("Steve")`, to use the manager of the running
 * platform. It is available once the server is starting.
 */
interface PlayerManager {

    /**
     * Attempts to find an online player by their exact username.
     *
     * @param name The username of the player.
     * @return The [LuxPlayer] instance, or null if the player is offline or doesn't exist.
     */
    fun getPlayer(name: String): LuxPlayer?

    /**
     * Attempts to find an online player by their UUID.
     */
    fun getPlayer(uuid: UUID): LuxPlayer?

    /**
     * Returns a list of all currently online players.
     */
    fun getOnlinePlayers(): List<LuxPlayer>

    companion object {

        private val active: PlayerManager? get() = ServiceManager.get(PlayerManager::class.java)

        /**
         * Finds an online player by name, or returns null if there is none or no server is running.
         */
        fun getPlayer(name: String): LuxPlayer? = active?.getPlayer(name)

        /**
         * Finds an online player by UUID, or returns null if there is none or no server is running.
         */
        fun getPlayer(uuid: UUID): LuxPlayer? = active?.getPlayer(uuid)

        /**
         * Returns every online player, or an empty list if no server is running.
         */
        fun getOnlinePlayers(): List<LuxPlayer> = active?.getOnlinePlayers().orEmpty()
    }
}
