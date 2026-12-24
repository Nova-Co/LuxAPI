package com.novaco.luxapi.core.player

import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.commons.player.PlayerManager
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * The [PlayerManager] code shared by Fabric and NeoForge. Every player keeps one [LuxPlayer] from
 * [login] to [logout].
 *
 * @param server The running server.
 */
abstract class MinecraftPlayerManager(private val server: MinecraftServer) : PlayerManager {

    private val players = ConcurrentHashMap<UUID, MinecraftLuxPlayer>()

    /**
     * Creates the platform's [LuxPlayer] for a native player.
     */
    protected abstract fun wrap(player: ServerPlayer): MinecraftLuxPlayer

    /**
     * Starts tracking a player who joined.
     */
    fun login(player: ServerPlayer): LuxPlayer = wrap(player).also { players[player.uuid] = it }

    /**
     * Stops tracking a player who left. Call it after the quit event has been sent.
     */
    fun logout(uuid: UUID) {
        players.remove(uuid)
    }

    /**
     * Players between [login] and [logout], including those the server itself has already removed.
     */
    fun getTrackedPlayers(): List<LuxPlayer> = players.values.toList()

    /**
     * Points the tracked [LuxPlayer] at another native player object. Not needed after a respawn,
     * which [MinecraftLuxPlayer] handles already.
     */
    fun updatePlayerInstance(player: ServerPlayer) {
        players[player.uuid]?.updateInstance(player)
    }

    override fun getPlayer(name: String): LuxPlayer? =
        players.values.firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?: server.playerList.getPlayerByName(name)?.let(::find)

    override fun getPlayer(uuid: UUID): LuxPlayer? =
        players[uuid] ?: server.playerList.getPlayer(uuid)?.let(::find)

    override fun getOnlinePlayers(): List<LuxPlayer> = server.playerList.players.map(::find)

    private fun find(player: ServerPlayer): LuxPlayer = players[player.uuid] ?: wrap(player)
}
