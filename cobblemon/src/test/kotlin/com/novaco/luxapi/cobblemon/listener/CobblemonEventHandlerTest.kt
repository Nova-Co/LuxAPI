package com.novaco.luxapi.cobblemon.listener

import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.events.battles.BattleVictoryEvent
import com.cobblemon.mod.common.api.events.pokemon.PokemonCapturedEvent
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.pokemon.Species
import com.novaco.luxapi.cobblemon.hooks.Hook
import com.novaco.luxapi.cobblemon.hooks.HookManager
import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.commons.player.PlayerManager
import com.novaco.luxapi.commons.service.ServiceManager
import net.minecraft.SharedConstants
import net.minecraft.network.chat.Component
import net.minecraft.server.Bootstrap
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.players.PlayerList
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.UUID

class CobblemonEventHandlerTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun registerHandler() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
            CobblemonEventHandler.register()
        }
    }

    private val playerList = mock<PlayerList>()
    private val player = mock<ServerPlayer>()
    private val luxPlayer = mock<LuxPlayer>()
    private val caught = mutableListOf<Pair<LuxPlayer, Pokemon>>()
    private val victories = mutableListOf<Pair<LuxPlayer, BattleVictoryEvent>>()

    private val catchHook = object : Hook<Pokemon> {
        override fun onTrigger(player: LuxPlayer, data: Pokemon) {
            caught.add(player to data)
        }
    }

    private val defeatHook = object : Hook<BattleVictoryEvent> {
        override fun onTrigger(player: LuxPlayer, data: BattleVictoryEvent) {
            victories.add(player to data)
        }
    }

    @BeforeEach
    fun setUp() {
        val id = UUID.randomUUID()
        val server = mock<MinecraftServer>()
        val players = mock<PlayerManager>()
        whenever(server.playerList).thenReturn(playerList)
        whenever(player.uuid).thenReturn(id)
        whenever(player.name).thenReturn(Component.literal("Novaco"))
        whenever(player.getServer()).thenReturn(server)
        ServerPlayer::class.java.getField("server").apply { isAccessible = true }.set(player, server)
        whenever(players.getPlayer(id)).thenReturn(luxPlayer)
        ServiceManager.register(PlayerManager::class.java, players)
        HookManager.registerCatchHook(catchHook)
        HookManager.registerDefeatHook(defeatHook)
    }

    @AfterEach
    fun tearDown() {
        HookManager.unregisterCatchHook(catchHook)
        HookManager.unregisterDefeatHook(defeatHook)
        ServiceManager.unregister(PlayerManager::class.java)
    }

    private fun assertNoMessageSent() {
        verify(playerList, never()).broadcastSystemMessage(any(), any<Boolean>())
        verify(player, never()).sendSystemMessage(any())
    }

    @Test
    fun `a shiny catch reaches the hooks without a server broadcast`() {
        val species = mock<Species>()
        val pokemon = mock<Pokemon>()
        whenever(species.name).thenReturn("pikachu")
        whenever(pokemon.species).thenReturn(species)
        whenever(pokemon.shiny).thenReturn(true)
        val event = mock<PokemonCapturedEvent>()
        whenever(event.pokemon).thenReturn(pokemon)
        whenever(event.player).thenReturn(player)

        CobblemonEvents.POKEMON_CAPTURED.post(event)

        assertEquals(listOf(luxPlayer to pokemon), caught)
        assertNoMessageSent()
    }

    @Test
    fun `a battle victory reaches the hooks without a message to the winner`() {
        val winner = mock<PlayerBattleActor>()
        whenever(winner.entity).thenReturn(player)
        val event = BattleVictoryEvent(mock(), listOf(winner), emptyList(), false)

        CobblemonEvents.BATTLE_VICTORY.post(event)

        assertEquals(listOf(luxPlayer to event), victories)
        assertNoMessageSent()
    }

    @Test
    fun `registering again does not fire the hooks twice`() {
        CobblemonEventHandler.register()
        val pokemon = mock<Pokemon>()
        val event = mock<PokemonCapturedEvent>()
        whenever(event.pokemon).thenReturn(pokemon)
        whenever(event.player).thenReturn(player)

        CobblemonEvents.POKEMON_CAPTURED.post(event)

        assertEquals(listOf(luxPlayer to pokemon), caught)
    }
}
