package com.novaco.luxapi.cobblemon.battle

import com.cobblemon.mod.common.api.battles.model.PokemonBattle
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.storage.party.PlayerPartyStore
import com.cobblemon.mod.common.battles.AlreadyInBattleError
import com.cobblemon.mod.common.battles.BattleRegistry
import com.cobblemon.mod.common.battles.BattleSide
import com.cobblemon.mod.common.battles.BattleStartError
import com.cobblemon.mod.common.battles.BattleStartResult
import com.cobblemon.mod.common.battles.BusyError
import com.cobblemon.mod.common.battles.CanceledError
import com.cobblemon.mod.common.battles.ErroredBattleStart
import com.cobblemon.mod.common.battles.InsufficientPokemonError
import com.cobblemon.mod.common.battles.NoPartyError
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor
import com.cobblemon.mod.common.battles.actor.PokemonBattleActor
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon
import com.cobblemon.mod.common.entity.npc.NPCEntity
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.util.party
import com.novaco.luxapi.commons.player.LuxPlayer
import net.minecraft.SharedConstants
import net.minecraft.network.chat.Component
import net.minecraft.server.Bootstrap
import net.minecraft.server.level.ServerPlayer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.mockito.MockedConstruction
import org.mockito.Mockito.CALLS_REAL_METHODS
import org.mockito.Mockito.mockConstruction
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.atLeast
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.UUID

@Suppress("DEPRECATION")
class BattleStartResultTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrapMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    private val parties = mutableMapOf<ServerPlayer, PlayerPartyStore>()
    private val fighter = serverPlayer(healthyPokemon = 1)
    private val npc = mock<NPCEntity>().also {
        whenever(it.uuid).thenReturn(UUID.randomUUID())
        whenever(it.name).thenReturn(Component.literal("Trainer"))
    }
    private val wild = mock<PokemonEntity>().also {
        val pokemon = mock<Pokemon>()
        whenever(it.uuid).thenReturn(UUID.randomUUID())
        whenever(it.name).thenReturn(Component.literal("Snorlax"))
        whenever(it.pokemon).thenReturn(pokemon)
    }

    private fun serverPlayer(healthyPokemon: Int): ServerPlayer {
        val team = List(healthyPokemon) { mock<Pokemon>().also { whenever(it.currentHealth).thenReturn(10) } }
        val party = mock<PlayerPartyStore>()
        whenever(party.iterator()).thenAnswer { team.toMutableList().iterator() }
        val player = mock<ServerPlayer>()
        whenever(player.uuid).thenReturn(UUID.randomUUID())
        whenever(player.name).thenReturn(Component.literal("Player"))
        parties[player] = party
        return player
    }

    private fun builder(player: ServerPlayer) = LuxBattleBuilder(luxPlayer(player))

    private fun luxPlayer(player: ServerPlayer): LuxPlayer =
        mock<LuxPlayer>().also { whenever(it.parent).thenReturn(player) }

    private fun <R> withParties(block: () -> R): R {
        val constructions = listOf(
            BattlePokemon::class.java,
            PlayerBattleActor::class.java,
            PokemonBattleActor::class.java,
            BattleSide::class.java,
            PokemonBattle::class.java
        ).map { mockConstruction(it) as MockedConstruction<*> }
        try {
            return mockStatic(Class.forName("com.cobblemon.mod.common.util.PlayerExtensionsKt")).use { extensions ->
                parties.forEach { (player, party) -> extensions.`when`<Any> { player.party() }.thenReturn(party) }
                block()
            }
        } finally {
            constructions.forEach { it.close() }
        }
    }

    private fun <R> refusingBattles(block: () -> R): R {
        val subscription = CobblemonEvents.BATTLE_STARTED_PRE.subscribe {
            it.reason = Component.literal("not today")
            it.cancel()
        }
        try {
            return block()
        } finally {
            subscription.unsubscribe()
        }
    }

    private fun <R> inBattle(vararg players: ServerPlayer, block: () -> R): R {
        val battle = mock<PokemonBattle>()
        return mockStatic(BattleRegistry::class.java, CALLS_REAL_METHODS).use { registry ->
            players.forEach { player ->
                registry.`when`<PokemonBattle?> { BattleRegistry.getBattleByParticipatingPlayer(player) }.thenReturn(battle)
            }
            refusingBattles { withParties(block) }
        }
    }

    private fun errorsOf(result: BattleStartResult): List<BattleStartError> {
        val errored = result as ErroredBattleStart
        return errored.generalErrors.toList() + errored.participantErrors.values.flatten()
    }

    private fun messagesTo(player: ServerPlayer): List<String> {
        val captor = argumentCaptor<Component>()
        verify(player, atLeast(0)).sendSystemMessage(captor.capture())
        return captor.allValues.map { it.string }
    }

    @Test
    fun `a wild battle without healthy Pokemon names the player who has none`() {
        val player = serverPlayer(healthyPokemon = 0)

        val errors = errorsOf(withParties { builder(player).tryStartAgainstWild(wild) })

        val error = errors.single() as InsufficientPokemonError
        assertSame(player, error.actorEntity)
        assertEquals(0, error.hadCount)
    }

    @Test
    fun `a refused wild battle gives the reason of the listener`() {
        val errors = errorsOf(refusingBattles { withParties { builder(fighter).tryStartAgainstWild(wild) } })

        assertEquals("not today", (errors.single() as CanceledError).reason?.string)
    }

    @Test
    fun `an exception from Cobblemon is part of the result`() {
        val cause = IllegalStateException("broken")
        val subscription = CobblemonEvents.BATTLE_STARTED_PRE.subscribe { throw cause }

        val errors = try {
            errorsOf(withParties { builder(fighter).tryStartAgainstWild(wild) })
        } finally {
            subscription.unsubscribe()
        }

        assertSame(cause, (errors.single() as BattleStartException).cause)
    }

    @Test
    fun `a wild battle reports a player who is already in battle`() {
        val errors = errorsOf(inBattle(fighter) { builder(fighter).tryStartAgainstWild(wild) })

        assertEquals(listOf(AlreadyInBattleError::class), errors.map { it::class })
        assertEquals(fighter.uuid, (errors.single() as AlreadyInBattleError).actorUUID)
    }

    @Test
    fun `a wild battle reports a Pokemon that is already in battle`() {
        whenever(wild.isBattling).thenReturn(true)

        val errors = errorsOf(refusingBattles { withParties { builder(fighter).tryStartAgainstWild(wild) } })

        assertEquals(listOf(BusyError::class), errors.map { it::class })
    }

    @Test
    fun `a player battle reports every player who is already in battle`() {
        val opponent = serverPlayer(healthyPokemon = 1)
        val third = serverPlayer(healthyPokemon = 1)

        val both = errorsOf(inBattle(fighter, opponent) { builder(fighter).tryStartAgainstPlayer(luxPlayer(opponent)) })
        val onlyOpponent = errorsOf(inBattle(opponent) { builder(third).tryStartAgainstPlayer(luxPlayer(opponent)) })

        assertEquals(setOf(fighter.uuid, opponent.uuid), both.map { (it as? AlreadyInBattleError)?.actorUUID }.toSet())
        assertEquals(listOf(opponent.uuid), onlyOpponent.map { (it as? AlreadyInBattleError)?.actorUUID })
    }

    @Test
    fun `a player battle names every player without healthy Pokemon`() {
        val first = serverPlayer(healthyPokemon = 0)
        val second = serverPlayer(healthyPokemon = 0)

        val errors = errorsOf(withParties { builder(first).tryStartAgainstPlayer(luxPlayer(second)) })

        assertEquals(listOf(first, second), errors.map { (it as InsufficientPokemonError).actorEntity })
    }

    @Test
    fun `an NPC battle reports missing Pokemon without messaging the player`() {
        val player = serverPlayer(healthyPokemon = 0)

        val errors = errorsOf(withParties { builder(player).tryStartAgainstNPC(npc) })

        assertSame(player, (errors.single() as InsufficientPokemonError).actorEntity)
        verify(player, never()).sendSystemMessage(any())
    }

    @Test
    fun `an NPC battle reports a player who is already in battle`() {
        val battle = mock<PokemonBattle>()

        val result = mockStatic(BattleRegistry::class.java).use { registry ->
            registry.`when`<PokemonBattle?> { BattleRegistry.getBattleByParticipatingPlayer(fighter) }.thenReturn(battle)
            withParties { builder(fighter).tryStartAgainstNPC(npc) }
        }

        assertEquals(fighter.uuid, (errorsOf(result).single() as AlreadyInBattleError).actorUUID)
    }

    @Test
    fun `an NPC battle reports an NPC that is already in battle`() {
        whenever(npc.isInBattle()).thenReturn(true)

        val errors = errorsOf(withParties { builder(fighter).tryStartAgainstNPC(npc) })

        assertEquals(listOf(BusyError::class), errors.map { it::class })
    }

    @Test
    fun `an NPC battle passes on the errors Cobblemon found without messaging the player`() {
        val errors = errorsOf(withParties { builder(fighter).tryStartAgainstNPC(npc) })

        assertEquals(1, errors.count { it is NoPartyError })
        verify(fighter, never()).sendSystemMessage(any())
    }

    @Test
    fun `the old NPC method still sends its messages`() {
        val player = serverPlayer(healthyPokemon = 0)

        assertNull(withParties { builder(player).startAgainstNPC(npc) })
        assertEquals(listOf("§cYou don't have any conscious Pokemon to battle with!"), messagesTo(player))

        whenever(npc.getPartyForChallenge(any())).thenThrow(IllegalStateException("broken"))
        assertNull(withParties { builder(fighter).startAgainstNPC(npc) })
        assertEquals(listOf("§cThis NPC is currently unavailable for battle."), messagesTo(fighter))
    }
}
