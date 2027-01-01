package com.novaco.luxapi.core.scoreboard

import net.minecraft.SharedConstants
import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.game.ClientboundResetScorePacket
import net.minecraft.network.protocol.game.ClientboundSetObjectivePacket
import net.minecraft.network.protocol.game.ClientboundSetScorePacket
import net.minecraft.server.Bootstrap
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.network.ServerGamePacketListenerImpl
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.mockingDetails
import org.mockito.Mockito.`when`
import java.util.UUID

class LuxScoreboardTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun initMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    private val connection = mock(ServerGamePacketListenerImpl::class.java)
    private val player = mock(ServerPlayer::class.java).also {
        `when`(it.uuid).thenReturn(UUID.randomUUID())
        it.connection = connection
    }
    private val board = LuxScoreboard("board", Component.literal("Title"))

    private fun setLine(index: Int, text: String) = board.setLine(index, text) { player }

    private fun linesOnScreen(): Map<Int, String> {
        val scores = mutableMapOf<String, ClientboundSetScorePacket>()
        mockingDetails(connection).invocations.map { it.arguments.firstOrNull() }.forEach { packet ->
            when (packet) {
                is ClientboundSetScorePacket -> scores[packet.owner()] = packet
                is ClientboundResetScorePacket -> scores.remove(packet.owner())
            }
        }
        return scores.values.associate { it.score() to it.display().map(Component::getString).orElse(it.owner()) }
    }

    private fun objectivePackets(): List<Pair<Int, String>> =
        mockingDetails(connection).invocations.map { it.arguments.firstOrNull() }
            .filterIsInstance<ClientboundSetObjectivePacket>()
            .map { it.method to it.displayName.string }

    @Test
    fun `showing, renaming and hiding send add, change and remove`() {
        board.showTo(player)
        board.setTitle(Component.literal("Renamed")) { player }
        board.hideFrom(player)

        assertEquals(listOf(0 to "Title", 2 to "Renamed", 1 to ""), objectivePackets().map { (method, title) ->
            method to if (method == 1) "" else title
        })
    }

    @Test
    fun `a player who joins after a rename sees the new title`() {
        board.setTitle(Component.literal("Renamed")) { player }
        board.showTo(player)

        assertEquals(listOf(0 to "Renamed"), objectivePackets())
    }

    @Test
    fun `destroying a board removes it from its viewers`() {
        board.showTo(player)
        board.destroy { player }
        board.setTitle(Component.literal("Unseen")) { player }

        assertEquals(listOf(0, 1), objectivePackets().map { it.first })
    }

    @Test
    fun `equal lines are all visible`() {
        board.showTo(player)
        setLine(3, "")
        setLine(2, "Online")
        setLine(1, "")

        assertEquals(mapOf(3 to "", 2 to "Online", 1 to ""), linesOnScreen())
    }

    @Test
    fun `color codes in a line become colors`() {
        board.showTo(player)
        setLine(1, "&aOnline")

        assertEquals(mapOf(1 to "§aOnline"), linesOnScreen())
    }

    @Test
    fun `a player who joins later sees equal lines`() {
        setLine(2, "same")
        setLine(1, "same")
        board.showTo(player)

        assertEquals(mapOf(2 to "same", 1 to "same"), linesOnScreen())
    }

    @Test
    fun `changing or removing a line leaves an equal line alone`() {
        board.showTo(player)
        setLine(3, "same")
        setLine(2, "same")
        setLine(1, "same")
        setLine(3, "changed")
        board.removeLine(2) { player }

        assertEquals(mapOf(3 to "changed", 1 to "same"), linesOnScreen())
    }
}
