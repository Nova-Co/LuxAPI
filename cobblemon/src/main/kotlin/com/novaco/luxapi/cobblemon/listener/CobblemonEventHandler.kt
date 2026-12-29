package com.novaco.luxapi.cobblemon.listener

import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.events.pokemon.PokemonCapturedEvent
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor
import com.novaco.luxapi.cobblemon.hooks.HookManager
import com.novaco.luxapi.cobblemon.listener.CobblemonEventHandler.register
import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.commons.player.PlayerManager
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Forwards Cobblemon events to the hooks registered in [HookManager].
 *
 * It sends no messages to players. To announce a catch or a victory, register a hook and send
 * your own message. LuxAPI calls [register] during startup.
 */
object CobblemonEventHandler {

    private val registered = AtomicBoolean()

    /**
     * Subscribes to the Cobblemon events. LuxAPI calls it at startup, and calling it again does
     * nothing.
     */
    fun register() {
        if (!registered.compareAndSet(false, true)) return

        registerCapturePipeline()
        registerBattleVictoryPipeline()
        registerLifecyclePipelines()
    }

    /**
     * Forwards caught Pokémon to the catch hooks.
     */
    private fun registerCapturePipeline() {
        CobblemonEvents.POKEMON_CAPTURED.subscribe { event: PokemonCapturedEvent ->
            onlinePlayer(event.player.uuid)?.let { HookManager.broadcastCatch(it, event.pokemon) }
        }
    }

    /**
     * Forwards battle victories to the defeat hooks, once for each winning player.
     */
    private fun registerBattleVictoryPipeline() {
        CobblemonEvents.BATTLE_VICTORY.subscribe { event ->
            event.winners
                .filterIsInstance<PlayerBattleActor>()
                .mapNotNull { it.entity }
                .forEach { winner -> onlinePlayer(winner.uuid)?.let { HookManager.broadcastDefeat(it, event) } }
        }
    }

    /**
     * Handles standard development lifecycles for internal translation.
     */
    private fun registerLifecyclePipelines() {
        CobblemonEvents.LEVEL_UP_EVENT.subscribe { event ->
            onlinePlayer(event.pokemon.getOwnerUUID())?.let { HookManager.broadcastLevelUp(it, event) }
        }

        CobblemonEvents.EVOLUTION_COMPLETE.subscribe { event ->
            onlinePlayer(event.pokemon.getOwnerUUID())?.let { HookManager.broadcastEvolution(it, event) }
        }

        CobblemonEvents.HATCH_EGG_POST.subscribe { event ->
            onlinePlayer(event.pokemon.getOwnerUUID())?.let { HookManager.broadcastEggHatch(it, event) }
        }
    }

    /**
     * Returns the player with this UUID, or null if there is no UUID or no such player online.
     */
    private fun onlinePlayer(uuid: UUID?): LuxPlayer? =
        uuid?.let { LuxAPI.getService<PlayerManager>()?.getPlayer(it) }
}
