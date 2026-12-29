package com.novaco.luxapi.cobblemon.boss.reward

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.novaco.luxapi.cobblemon.boss.aggro.BossAggroManager
import com.novaco.luxapi.cobblemon.boss.event.BossDefeatEvent
import com.novaco.luxapi.cobblemon.boss.event.BossHooks
import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.players.PlayerList
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.util.UUID

class BossRewardManagerTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrap() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    private val poolId = "pool-${UUID.randomUUID()}"
    private val bossId = UUID.randomUUID()
    private val boss = mock<PokemonEntity>()
    private val player = mock<ServerPlayer>()
    private var rewards = 0

    @BeforeEach
    fun setUp() {
        val playerId = UUID.randomUUID()
        val playerList = mock<PlayerList>()
        val server = mock<MinecraftServer>()
        whenever(server.playerList).thenReturn(playerList)
        whenever(player.uuid).thenReturn(playerId)
        whenever(playerList.getPlayer(playerId)).thenReturn(player)
        whenever(boss.uuid).thenReturn(bossId)
        whenever(boss.server).thenReturn(server)
        whenever(boss.tags).thenReturn(mutableSetOf("lux_boss_id:$poolId"))
        BossRewardManager.createPool(poolId) { participationReward { rewards++ } }
        BossAggroManager.addDamage(boss, player, 10.0)
    }

    @AfterEach
    fun tearDown() = BossAggroManager.clearAggro(bossId)

    private fun breakInterceptor() = BossRewardManager.onBeforeRewardDistributed {
        if (it.poolId == poolId) throw IllegalStateException("broken interceptor")
    }

    @Test
    fun `a failing interceptor does not stop the raid rewards`() {
        breakInterceptor()

        BossRewardManager.distributeRaidRewards(boss, poolId)

        assertEquals(1, rewards)
    }

    @Test
    fun `a failing interceptor does not stop a single reward or a later cancel`() {
        breakInterceptor()
        BossRewardManager.distributeTo(player, poolId)
        assertEquals(1, rewards)

        BossRewardManager.onBeforeRewardDistributed { if (it.poolId == poolId) it.isCanceled = true }
        BossRewardManager.distributeTo(player, poolId)
        assertEquals(1, rewards)
    }

    @Test
    fun `registering twice pays the reward once`() {
        BossRewardManager.register()
        BossRewardManager.register()

        BossHooks.triggerDefeat(BossDefeatEvent(boss, BossAggroManager.getTopDamagers(boss)))

        assertEquals(1, rewards)
    }

    @Test
    fun `a reward listener stops after unsubscribe`() {
        val subscription = BossRewardManager.onBeforeRewardDistributed {
            if (it.poolId == poolId) it.isCanceled = true
        }

        BossRewardManager.distributeTo(player, poolId)
        assertEquals(0, rewards)

        subscription.unsubscribe()
        BossRewardManager.distributeTo(player, poolId)
        assertEquals(1, rewards)
    }
}
