package com.novaco.luxapi.cobblemon.npc.battle

import com.cobblemon.mod.common.api.battles.model.PokemonBattle
import com.cobblemon.mod.common.api.battles.model.actor.BattleActor
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.battles.model.BattleEndResult
import com.cobblemon.mod.common.api.events.battles.BattleEndedEvent
import com.cobblemon.mod.common.battles.ActiveBattlePokemon
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon
import com.cobblemon.mod.common.entity.npc.NPCBattleActor
import com.cobblemon.mod.common.entity.npc.NPCEntity
import com.cobblemon.mod.common.pokemon.Pokemon
import com.novaco.luxapi.cobblemon.battle.BattleInterceptor
import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.scheduler.LuxScheduler
import com.novaco.luxapi.commons.scheduler.LuxTask
import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import net.minecraft.server.level.ServerPlayer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.UUID

class BattleEventListenerTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrapMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    private val results = mutableListOf<BattleResult>()
    private val playerActor = mock<PlayerBattleActor>()
    private val npcActor = mock<NPCBattleActor>()

    private val scheduled = mutableListOf<Runnable>()
    private val scheduler = mock<LuxScheduler>()
    private val task = mock<LuxTask>()

    @BeforeEach
    fun installScheduler() {
        whenever(scheduler.run(org.mockito.kotlin.any())).thenAnswer {
            scheduled.add(it.getArgument(0))
            task
        }
        LuxAPI.schedulerProvider = { scheduler }
    }

    @AfterEach
    fun cleanUp() {
        NpcBattleCallbacks.clear()
        LuxAPI.schedulerProvider = {
            throw IllegalStateException("LuxAPI Scheduler Provider has not been initialized!")
        }
    }

    private fun endedBattle(
        result: BattleEndResult,
        winners: List<BattleActor> = emptyList(),
        losers: List<BattleActor> = emptyList()
    ): BattleEndedEvent {
        val npc = mock<NPCEntity>()
        whenever(npc.uuid).thenReturn(UUID.randomUUID())
        val player = mock<ServerPlayer>()
        whenever(playerActor.entity).thenReturn(player)
        whenever(npcActor.entity).thenReturn(npc)

        val battle = mock<PokemonBattle>()
        whenever(battle.battleId).thenReturn(UUID.randomUUID())
        whenever(battle.actors).thenReturn(listOf(playerActor, npcActor))
        whenever(battle.winners).thenReturn(winners)
        whenever(battle.losers).thenReturn(losers)

        NpcBattleCallbacks.register(npc.uuid) { _, _, outcome -> results.add(outcome) }

        val event = mock<BattleEndedEvent>()
        whenever(event.battle).thenReturn(battle)
        whenever(event.result).thenReturn(result)
        return event
    }

    private fun end(event: BattleEndedEvent) {
        BattleEventListener.register()
        BattleEventListener.register()
        CobblemonEvents.BATTLE_ENDED.post(event)
        scheduled.forEach { it.run() }
        scheduled.clear()
    }

    @Test
    fun `player in winners reports VICTORY once`() {
        end(endedBattle(BattleEndResult.VICTORY, winners = listOf(playerActor), losers = listOf(npcActor)))

        assertEquals(listOf(BattleResult.VICTORY), results)
    }

    @Test
    fun `player in losers reports DEFEAT once`() {
        end(endedBattle(BattleEndResult.VICTORY, winners = listOf(npcActor), losers = listOf(playerActor)))

        assertEquals(listOf(BattleResult.DEFEAT), results)
    }

    @Test
    fun `player forfeit reports FLED`() {
        val event = endedBattle(BattleEndResult.FORFEIT, winners = listOf(npcActor), losers = listOf(playerActor))
        whenever(event.forfeitedBy).thenReturn(playerActor)

        end(event)

        assertEquals(listOf(BattleResult.FLED), results)
    }

    @Test
    fun `stopped battle reports DRAW`() {
        end(endedBattle(BattleEndResult.STOPPED))

        assertEquals(listOf(BattleResult.DRAW), results)
    }

    @Test
    fun `callback runs after the battle has closed`() {
        BattleEventListener.register()

        CobblemonEvents.BATTLE_ENDED.post(endedBattle(BattleEndResult.STOPPED))

        assertEquals(emptyList<BattleResult>(), results)
        scheduled.forEach { it.run() }
        assertEquals(listOf(BattleResult.DRAW), results)
    }

    @Test
    fun `failing callback does not throw`() {
        val event = endedBattle(BattleEndResult.STOPPED)
        val npcUuid = npcActor.entity!!.uuid
        NpcBattleCallbacks.register(npcUuid) { _, _, _ -> throw IllegalStateException("consumer bug") }
        BattleEventListener.register()
        CobblemonEvents.BATTLE_ENDED.post(event)

        scheduled.forEach { it.run() }
    }

    @Test
    fun `ended battle cancels its health poll task`() {
        whenever(scheduler.runRepeating(org.mockito.kotlin.any(), org.mockito.kotlin.any(), org.mockito.kotlin.any()))
            .thenReturn(task)
        val event = endedBattle(BattleEndResult.STOPPED)
        val pokemon = mock<Pokemon>()
        whenever(pokemon.uuid).thenReturn(UUID.randomUUID())
        val battlePokemon = BattlePokemon(pokemon)
        val battle = event.battle
        val active = ActiveBattlePokemon(mock(), battlePokemon)
        whenever(battle.activePokemon).thenReturn(listOf(active))
        BattleInterceptor.onHealthThreshold(battle, battlePokemon, 0.5F) { _, _ -> }

        end(event)

        verify(task).cancel()
    }
}
