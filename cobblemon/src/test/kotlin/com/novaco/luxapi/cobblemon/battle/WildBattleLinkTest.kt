package com.novaco.luxapi.cobblemon.battle

import com.cobblemon.mod.common.api.battles.model.PokemonBattle
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.storage.party.PlayerPartyStore
import com.cobblemon.mod.common.battles.BattleSide
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor
import com.cobblemon.mod.common.battles.actor.PokemonBattleActor
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.pokemon.activestate.SentOutState
import com.cobblemon.mod.common.util.party
import com.novaco.luxapi.commons.player.LuxPlayer
import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import net.minecraft.server.level.ServerPlayer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.MockedConstruction
import org.mockito.Mockito.mockConstruction
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.util.UUID

/**
 * Checks that a wild Pokemon knows its entity before its battle starts, even in the tick it was added to the world.
 */
class WildBattleLinkTest {

    private lateinit var serverPlayer: ServerPlayer
    private lateinit var player: LuxPlayer
    private lateinit var wildPokemon: Pokemon
    private lateinit var wildEntity: PokemonEntity
    private val steps = mutableListOf<String>()

    @BeforeEach
    fun setUp() {
        SharedConstants.tryDetectVersion()
        Bootstrap.bootStrap()
        serverPlayer = mock()
        whenever(serverPlayer.uuid).thenReturn(UUID.randomUUID())
        player = mock()
        whenever(player.parent).thenReturn(serverPlayer)
        wildPokemon = mock()
        doAnswer { steps += "link"; null }.whenever(wildPokemon).state = any()
        wildEntity = mock()
        whenever(wildEntity.uuid).thenReturn(UUID.randomUUID())
        whenever(wildEntity.pokemon).thenReturn(wildPokemon)
        whenever(wildEntity.isAlive).thenReturn(true)
    }

    @Test
    fun `wild Pokemon without a link is linked before the battle starts`() {
        startBattle()

        assertEquals(listOf("link", "start"), steps)
    }

    @Test
    fun `wild Pokemon that is already linked keeps its link`() {
        whenever(wildPokemon.entity).thenReturn(wildEntity)

        startBattle()

        assertEquals(listOf("start"), steps)
    }

    @Test
    fun `wild Pokemon whose entity is gone is not linked`() {
        whenever(wildEntity.isAlive).thenReturn(false)

        startBattle()

        assertEquals(listOf("start"), steps)
    }

    private fun startBattle() {
        val healthy = mock<Pokemon>()
        whenever(healthy.currentHealth).thenReturn(10)
        val party = mock<PlayerPartyStore>()
        whenever(party.iterator()).thenAnswer { mutableListOf(healthy).iterator() }

        val constructions = listOf(
            BattlePokemon::class.java,
            PlayerBattleActor::class.java,
            PokemonBattleActor::class.java,
            BattleSide::class.java,
            PokemonBattle::class.java,
            SentOutState::class.java
        ).map { mockConstruction(it) as MockedConstruction<*> }
        val subscription = CobblemonEvents.BATTLE_STARTED_PRE.subscribe {
            steps += "start"
            it.cancel()
        }

        try {
            mockStatic(Class.forName("com.cobblemon.mod.common.util.PlayerExtensionsKt")).use { extensions ->
                extensions.`when`<Any> { serverPlayer.party() }.thenReturn(party)
                LuxBattleBuilder(player).startAgainstWild(wildEntity)
            }
        } finally {
            subscription.unsubscribe()
            constructions.forEach { it.close() }
        }
    }
}
