package com.novaco.luxapi.cobblemon.boss.aggro

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.players.PlayerList
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.util.UUID
import kotlin.concurrent.thread

class BossAggroManagerTest {

    companion object {
        private const val THREADS = 8
        private const val HITS = 5000

        @JvmStatic
        @BeforeAll
        fun bootstrap() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    private val playerList = mock<PlayerList>()
    private val boss = mock<PokemonEntity>()
    private val bossId = UUID.randomUUID()

    @BeforeEach
    fun setUp() {
        val server = mock<MinecraftServer>()
        whenever(server.playerList).thenReturn(playerList)
        whenever(boss.uuid).thenReturn(bossId)
        whenever(boss.server).thenReturn(server)
    }

    @AfterEach
    fun tearDown() = BossAggroManager.clearAggro(bossId)

    private fun player(online: Boolean = true): ServerPlayer {
        val id = UUID.randomUUID()
        val player = mock<ServerPlayer>()
        whenever(player.uuid).thenReturn(id)
        if (online) whenever(playerList.getPlayer(id)).thenReturn(player)
        return player
    }

    @Test
    fun `parallel hits are all counted`() {
        val id = UUID.randomUUID()
        val attacker = mock<ServerPlayer>(stubOnly = true)
        val target = mock<PokemonEntity>(stubOnly = true)
        whenever(attacker.uuid).thenReturn(id)
        whenever(target.uuid).thenReturn(bossId)

        List(THREADS) { thread { repeat(HITS) { BossAggroManager.addDamage(target, attacker, 1.0) } } }.forEach { it.join() }

        assertEquals(listOf(id to (THREADS * HITS).toDouble()), BossAggroManager.getTopDamagers(boss))
    }

    @Test
    fun `the next online player is the target when the top player is offline`() {
        val online = player()
        BossAggroManager.addAggro(boss, player(online = false), 100.0)
        BossAggroManager.addAggro(boss, online, 10.0)
        BossAggroManager.addAggro(boss, player(), 5.0)

        assertSame(online, BossAggroManager.getTopTarget(boss))
    }

    @Test
    fun `there is no target when every player is offline`() {
        BossAggroManager.addAggro(boss, player(online = false), 100.0)

        assertNull(BossAggroManager.getTopTarget(boss))
    }

    @Test
    fun `reducing aggro changes the target but not the damage ranking`() {
        val first = player()
        val second = player()
        BossAggroManager.addDamage(boss, first, 100.0)
        BossAggroManager.addDamage(boss, second, 50.0)

        BossAggroManager.reduceAggro(boss, first, 80.0)

        assertSame(second, BossAggroManager.getTopTarget(boss))
        assertEquals(listOf(first.uuid to 100.0, second.uuid to 50.0), BossAggroManager.getTopDamagers(boss))
    }

    @Test
    fun `extra aggro is not counted as damage`() {
        val tank = player()

        BossAggroManager.addAggro(boss, tank, 100.0)

        assertSame(tank, BossAggroManager.getTopTarget(boss))
        assertTrue(BossAggroManager.getTopDamagers(boss).isEmpty())
    }

    @Test
    fun `clearing removes damage and aggro`() {
        BossAggroManager.addDamage(boss, player(), 100.0)

        BossAggroManager.clearAggro(bossId)

        assertNull(BossAggroManager.getTopTarget(boss))
        assertTrue(BossAggroManager.getTopDamagers(boss).isEmpty())
    }
}
