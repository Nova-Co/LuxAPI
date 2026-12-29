package com.novaco.luxapi.cobblemon.boss.aggro

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.novaco.luxapi.core.scoreboard.ScoreboardManager
import net.minecraft.SharedConstants
import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.game.ClientboundSetScorePacket
import net.minecraft.server.Bootstrap
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.network.ServerGamePacketListenerImpl
import net.minecraft.server.players.PlayerList
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mockingDetails
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.util.UUID

class BossDamageScoreboardTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrap() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    private val defaultLines = BossDamageListener.scoreboardLines
    private val defaultFormat = BossDamageListener.scoreboardLineFormat
    private val playerList = mock<PlayerList>()
    private val connection = mock<ServerGamePacketListenerImpl>()
    private val boss = mock<PokemonEntity>()
    private val bossId = UUID.randomUUID()

    @BeforeEach
    fun setUp() {
        val server = mock<MinecraftServer>()
        whenever(server.playerList).thenReturn(playerList)
        whenever(boss.uuid).thenReturn(bossId)
        whenever(boss.server).thenReturn(server)
        val viewer = player("Viewer")
        viewer.connection = connection
        ScoreboardManager.getOrCreateScoreboard("raid_$bossId", Component.literal("Raid")).showTo(viewer)
    }

    @AfterEach
    fun tearDown() {
        BossDamageListener.scoreboardLines = defaultLines
        BossDamageListener.scoreboardLineFormat = defaultFormat
        ScoreboardManager.destroyScoreboard("raid_$bossId") { null }
        BossAggroManager.clearAggro(bossId)
    }

    private fun player(name: String, online: Boolean = true): ServerPlayer {
        val id = UUID.randomUUID()
        val player = mock<ServerPlayer>()
        whenever(player.uuid).thenReturn(id)
        whenever(player.name).thenReturn(Component.literal(name))
        if (online) whenever(playerList.getPlayer(id)).thenReturn(player)
        return player
    }

    private fun hit(player: ServerPlayer, damage: Double) = BossDamageListener.recordDamage(boss, player, damage)

    private fun linesOnScreen(): List<String> {
        val lines = sortedMapOf<Int, String>(reverseOrder())
        mockingDetails(connection).invocations.map { it.arguments.firstOrNull() }
            .filterIsInstance<ClientboundSetScorePacket>()
            .forEach { lines[it.score()] = it.display().get().string }
        return lines.values.toList()
    }

    @Test
    fun `the default shows the top five the way it always did`() {
        (6 downTo 1).forEach { hit(player("P$it"), it * 10.0) }

        assertEquals(
            listOf("§e1. P6 - 60 DMG", "§e2. P5 - 50 DMG", "§e3. P4 - 40 DMG", "§e4. P3 - 30 DMG", "§e5. P2 - 20 DMG"),
            linesOnScreen()
        )
    }

    @Test
    fun `an offline player is shown as unknown by default`() {
        hit(player("Gone", online = false), 10.0)

        assertEquals(listOf("§e1. Unknown - 10 DMG"), linesOnScreen())
    }

    @Test
    fun `the number of lines can be changed`() {
        BossDamageListener.scoreboardLines = 2

        (3 downTo 1).forEach { hit(player("P$it"), it * 10.0) }

        assertEquals(listOf("§e1. P3 - 30 DMG", "§e2. P2 - 20 DMG"), linesOnScreen())
    }

    @Test
    fun `the text of a line can be changed`() {
        BossDamageListener.scoreboardLineFormat = BossScoreboardLineFormat { target, rank, name, damage ->
            "${target === boss} $rank $name $damage"
        }

        hit(player("Ash"), 12.5)
        hit(player("Gone", online = false), 2.0)

        assertEquals(listOf("true 1 Ash 12.5", "true 2 null 2.0"), linesOnScreen())
    }

    @Test
    fun `a format that throws does not lose the damage`() {
        BossDamageListener.scoreboardLineFormat = BossScoreboardLineFormat { _, _, _, _ -> error("bad format") }
        val attacker = player("Ash")

        assertDoesNotThrow { hit(attacker, 5.0) }

        assertEquals(listOf(attacker.uuid to 5.0), BossAggroManager.getTopDamagers(boss))
        assertEquals(emptyList<String>(), linesOnScreen())
    }

    @Test
    fun `a line count that does not fit the sidebar is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { BossDamageListener.scoreboardLines = -1 }
        assertThrows(IllegalArgumentException::class.java) { BossDamageListener.scoreboardLines = 16 }
    }
}
