package com.novaco.luxapi.cobblemon.listener

import com.cobblemon.mod.common.api.battles.model.PokemonBattle
import com.cobblemon.mod.common.api.battles.model.actor.BattleActor
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.events.battles.BattleStartedEvent
import com.cobblemon.mod.common.api.events.entity.PokemonEntityLoadEvent
import com.cobblemon.mod.common.api.events.pokeball.ThrownPokeballHitEvent
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon
import com.cobblemon.mod.common.entity.pokeball.EmptyPokeBallEntity
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.pokemon.Species
import com.novaco.luxapi.commons.command.sender.CommandSender
import com.novaco.luxapi.commons.permission.PermissionChecker
import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.commons.player.PlayerManager
import com.novaco.luxapi.commons.service.ServiceManager
import net.minecraft.SharedConstants
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.Bootstrap
import net.minecraft.server.level.ServerPlayer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.UUID

class WildPokemonRulesTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun register() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
            WildPokemonRules.register()
        }
    }

    private val granted = mutableSetOf<String>()
    private val player = mock<ServerPlayer>()
    private val wild = mock<PokemonEntity>()

    @BeforeEach
    fun setUp() {
        val id = UUID.randomUUID()
        val luxPlayer = mock<LuxPlayer>()
        val players = mock<PlayerManager>()
        whenever(player.uuid).thenReturn(id)
        whenever(players.getPlayer(id)).thenReturn(luxPlayer)
        whenever(wild.tags).thenReturn(mutableSetOf("lux_permission:raid.enter"))
        ServiceManager.register(PlayerManager::class.java, players)
        ServiceManager.register(PermissionChecker::class.java, object : PermissionChecker {
            override fun has(sender: CommandSender, node: String) = sender === luxPlayer && node in granted
        })
    }

    @AfterEach
    fun tearDown() {
        ServiceManager.unregister(PlayerManager::class.java)
        ServiceManager.unregister(PermissionChecker::class.java)
    }

    private fun battleEvent(): BattleStartedEvent.Pre {
        val playerActor = mock<PlayerBattleActor>()
        whenever(playerActor.entity).thenReturn(player)
        whenever(playerActor.pokemonList).thenReturn(mutableListOf())
        val species = mock<Species>()
        whenever(species.name).thenReturn("Pidgey")
        val pokemon = mock<Pokemon>()
        whenever(pokemon.species).thenReturn(species)
        val battlePokemon = mock<BattlePokemon>()
        whenever(battlePokemon.entity).thenReturn(wild)
        whenever(battlePokemon.originalPokemon).thenReturn(pokemon)
        val wildActor = mock<BattleActor>()
        whenever(wildActor.pokemonList).thenReturn(mutableListOf(battlePokemon))
        val battle = mock<PokemonBattle>()
        whenever(battle.actors).thenReturn(listOf(playerActor, wildActor))
        val event = mock<BattleStartedEvent.Pre>()
        whenever(event.battle).thenReturn(battle)
        return event
    }

    private fun ballEvent(): ThrownPokeballHitEvent {
        val ball = mock<EmptyPokeBallEntity>()
        whenever(ball.owner).thenReturn(player)
        val event = mock<ThrownPokeballHitEvent>()
        whenever(event.pokeBall).thenReturn(ball)
        whenever(event.pokemon).thenReturn(wild)
        return event
    }

    @Test
    fun `player without the permission cannot start a battle`() {
        val event = battleEvent()

        CobblemonEvents.BATTLE_STARTED_PRE.post(event)

        verify(event).cancel()
    }

    @Test
    fun `player with the permission can start a battle`() {
        granted.add("raid.enter")
        val event = battleEvent()

        CobblemonEvents.BATTLE_STARTED_PRE.post(event)

        verify(event, never()).cancel()
    }

    @Test
    fun `player without the permission cannot catch the Pokemon`() {
        val event = ballEvent()

        CobblemonEvents.THROWN_POKEBALL_HIT.post(event)

        verify(event).cancel()
    }

    @Test
    fun `player with the permission can catch the Pokemon`() {
        granted.add("raid.enter")
        val event = ballEvent()

        CobblemonEvents.THROWN_POKEBALL_HIT.post(event)

        verify(event, never()).cancel()
    }

    @Test
    fun `Pokemon without a permission is open to everyone`() {
        whenever(wild.tags).thenReturn(mutableSetOf())
        val battle = battleEvent()
        val ball = ballEvent()

        CobblemonEvents.BATTLE_STARTED_PRE.post(battle)
        CobblemonEvents.THROWN_POKEBALL_HIT.post(ball)

        verify(battle, never()).cancel()
        verify(ball, never()).cancel()
    }

    @Test
    fun `disabled experience still applies after the entity is loaded again`() {
        whenever(wild.tags).thenReturn(mutableSetOf("lux_no_exp"))
        val event = mock<PokemonEntityLoadEvent>()
        whenever(event.pokemonEntity).thenReturn(wild)
        whenever(event.nbt).thenReturn(CompoundTag())

        CobblemonEvents.POKEMON_ENTITY_LOAD.post(event)

        verify(wild).skipDropExperience()
    }
}
