package com.novaco.luxapi.cobblemon.battle

import com.cobblemon.mod.common.api.battles.model.PokemonBattle
import com.cobblemon.mod.common.api.battles.model.actor.BattleActor
import com.cobblemon.mod.common.battles.ActiveBattlePokemon
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon
import com.cobblemon.mod.common.net.messages.client.battle.BattleEndPacket
import com.cobblemon.mod.common.pokemon.Pokemon
import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.scheduler.LuxScheduler
import com.novaco.luxapi.commons.scheduler.LuxTask
import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.isA
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.UUID

@Suppress("DEPRECATION")
class BattleManagerTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrapMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    private val task = mock<LuxTask>()

    @BeforeEach
    fun installScheduler() {
        val scheduler = mock<LuxScheduler>()
        whenever(scheduler.runRepeating(any(), any(), any())).thenReturn(task)
        LuxAPI.schedulerProvider = { scheduler }
    }

    @AfterEach
    fun restoreScheduler() {
        LuxAPI.schedulerProvider = {
            throw IllegalStateException("LuxAPI Scheduler Provider has not been initialized!")
        }
    }

    private fun battleWithHealthTrigger(): PokemonBattle {
        val pokemon = mock<Pokemon>()
        whenever(pokemon.uuid).thenReturn(UUID.randomUUID())
        val battlePokemon = BattlePokemon(pokemon)
        val activePokemon = ActiveBattlePokemon(mock(), battlePokemon)
        val battle = mock<PokemonBattle>()
        whenever(battle.battleId).thenReturn(UUID.randomUUID())
        whenever(battle.activePokemon).thenReturn(listOf(activePokemon))
        whenever(battle.actors).thenReturn(emptyList())
        whenever(battle.onEndHandlers).thenThrow(IllegalStateException("already closed"))
        BattleInterceptor.onHealthThreshold(battle, battlePokemon, 0.5F) { _, _ -> }
        return battle
    }

    @Test
    fun `failed turn cancels the health poll task even when closing the battle fails`() {
        val battle = battleWithHealthTrigger()
        whenever(battle.stop()).thenThrow(IllegalStateException("no engine"))

        BattleManager.executeCrashSafeTurn(battle) { throw IllegalArgumentException("bad turn") }

        verify(task).cancel()
    }

    @Test
    fun `failed turn ends the battle the way Cobblemon does`() {
        val battle = battleWithHealthTrigger()

        BattleManager.executeCrashSafeTurn(battle) { throw IllegalArgumentException("bad turn") }

        verify(battle).stop()
        verify(battle, never()).sendUpdate(any())
    }

    @Test
    fun `failed turn still releases the players when the engine cannot stop the battle`() {
        val battle = battleWithHealthTrigger()
        whenever(battle.stop()).thenThrow(UnsupportedOperationException("engine is down"))

        BattleManager.executeCrashSafeTurn(battle) { throw IllegalArgumentException("bad turn") }

        verify(battle).sendUpdate(isA<BattleEndPacket>())
        verify(battle).onEndHandlers
    }

    @Test
    fun `successful turn keeps the health poll task`() {
        val battle = battleWithHealthTrigger()

        BattleManager.executeCrashSafeTurn(battle) { }

        verify(task, never()).cancel()
        BattleInterceptor.unregister(battle)
    }

    @Test
    fun `runTurnSafely reports the error, stops the battle and messages nobody`() {
        val battle = battleWithHealthTrigger()
        val actor = mock<BattleActor>()
        whenever(battle.actors).thenReturn(listOf(actor))
        val error = IllegalArgumentException("bad turn")

        val result = BattleManager.runTurnSafely(battle) { throw error }

        assertEquals(TurnResult.Failed(error), result)
        verify(battle).stop()
        verify(actor, never()).sendMessage(any())
    }

    @Test
    fun `runTurnSafely reports a completed turn`() {
        val battle = battleWithHealthTrigger()
        var turns = 0

        assertEquals(TurnResult.Completed, BattleManager.runTurnSafely(battle) { turns++ })

        assertEquals(1, turns)
        verify(battle, never()).stop()
        BattleInterceptor.unregister(battle)
    }

    @Test
    fun `executeCrashSafeTurn still tells the participants before it stops the battle`() {
        val battle = battleWithHealthTrigger()
        val actor = mock<BattleActor>()
        whenever(battle.actors).thenReturn(listOf(actor))

        BattleManager.executeCrashSafeTurn(battle) { throw IllegalArgumentException("bad turn") }

        inOrder(actor, battle) {
            verify(actor).sendMessage(any())
            verify(battle).stop()
        }
    }
}
