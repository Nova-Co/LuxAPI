package com.novaco.luxapi.core.scoreboard

import com.novaco.luxapi.core.text.TextUtils
import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.Packet
import net.minecraft.network.protocol.game.ClientboundResetScorePacket
import net.minecraft.network.protocol.game.ClientboundSetDisplayObjectivePacket
import net.minecraft.network.protocol.game.ClientboundSetObjectivePacket
import net.minecraft.network.protocol.game.ClientboundSetScorePacket
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.scores.DisplaySlot
import net.minecraft.world.scores.Objective
import net.minecraft.world.scores.Scoreboard
import net.minecraft.world.scores.criteria.ObjectiveCriteria
import java.util.Optional
import java.util.UUID

/**
 * A packet-based Scoreboard instance.
 */
class LuxScoreboard(val id: String, title: Component) {

    private val dummyScoreboard = Scoreboard()
    private val objective: Objective = dummyScoreboard.addObjective(
        id,
        ObjectiveCriteria.DUMMY,
        title,
        ObjectiveCriteria.RenderType.INTEGER,
        false,
        null
    )

    private val lines = mutableMapOf<Int, String>()
    private val viewers = mutableSetOf<UUID>()

    /**
     * Updates the title of the scoreboard for all current viewers.
     */
    fun setTitle(newTitle: Component, playersProvider: (UUID) -> ServerPlayer?) {
        objective.displayName = newTitle
        broadcastPacket(ClientboundSetObjectivePacket(objective, ClientboundSetObjectivePacket.METHOD_CHANGE), playersProvider)
    }

    /**
     * Sets or updates a specific line on the scoreboard. Several lines can have the same text.
     *
     * @param index The line's score. The highest index is at the top.
     * @param text The text, which can contain color codes such as `&c` and `&#RRGGBB`.
     */
    fun setLine(index: Int, text: String, playersProvider: (UUID) -> ServerPlayer?) {
        lines[index] = text
        broadcastPacket(linePacket(index, text), playersProvider)
    }

    /**
     * Removes a specific line from the scoreboard.
     */
    fun removeLine(index: Int, playersProvider: (UUID) -> ServerPlayer?) {
        lines.remove(index) ?: return
        broadcastPacket(ClientboundResetScorePacket(lineOwner(index), objective.name), playersProvider)
    }

    /**
     * Displays the scoreboard to a specific player's screen.
     */
    fun showTo(player: ServerPlayer) {
        if (viewers.contains(player.uuid)) return
        viewers.add(player.uuid)

        player.connection.send(ClientboundSetObjectivePacket(objective, ClientboundSetObjectivePacket.METHOD_ADD))
        player.connection.send(ClientboundSetDisplayObjectivePacket(DisplaySlot.SIDEBAR, objective))

        lines.forEach { (index, text) ->
            player.connection.send(linePacket(index, text))
        }
    }

    /**
     * Removes the scoreboard from a specific player's screen.
     */
    fun hideFrom(player: ServerPlayer) {
        if (!viewers.contains(player.uuid)) return
        viewers.remove(player.uuid)

        player.connection.send(ClientboundSetObjectivePacket(objective, ClientboundSetObjectivePacket.METHOD_REMOVE))
    }

    /**
     * Internal cleanup method to purge the scoreboard for everyone.
     */
    internal fun destroy(playersProvider: (UUID) -> ServerPlayer?) {
        broadcastPacket(ClientboundSetObjectivePacket(objective, ClientboundSetObjectivePacket.METHOD_REMOVE), playersProvider)
        viewers.clear()
        lines.clear()
    }

    private fun lineOwner(index: Int) = "luxapi_line_$index"

    private fun linePacket(index: Int, text: String) = ClientboundSetScorePacket(
        lineOwner(index),
        objective.name,
        index,
        Optional.of(TextUtils.format(text)),
        Optional.empty()
    )

    /**
     * Utility to send a packet to all active viewers safely.
     */
    private fun broadcastPacket(packet: Packet<*>, playersProvider: (UUID) -> ServerPlayer?) {
        viewers.forEach { uuid ->
            playersProvider(uuid)?.connection?.send(packet)
        }
    }
}
