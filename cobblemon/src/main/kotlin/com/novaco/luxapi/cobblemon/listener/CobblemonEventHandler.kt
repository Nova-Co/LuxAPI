package com.novaco.luxapi.cobblemon.listener

import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.events.pokemon.PokemonCapturedEvent
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor
import com.novaco.luxapi.cobblemon.hooks.HookManager
import com.novaco.luxapi.cobblemon.listener.CobblemonEventHandler.register
import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.player.PlayerManager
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
            val player = event.player
            val pokemon = event.pokemon

            val playerManager = LuxAPI.getService<PlayerManager>()
            val luxPlayer = playerManager?.getPlayer(player.uuid)
            if (luxPlayer != null) {
                HookManager.broadcastCatch(luxPlayer, pokemon)
            }
        }
    }

    /**
     * Forwards battle victories to the defeat hooks, once for each winning player.
     */
    private fun registerBattleVictoryPipeline() {
        CobblemonEvents.BATTLE_VICTORY.subscribe { event ->
            val winners = event.winners
                .filterIsInstance<PlayerBattleActor>()
                .mapNotNull { it.entity }

            val playerManager = LuxAPI.getService<PlayerManager>()

            for (serverPlayer in winners) {
                val luxPlayer = playerManager?.getPlayer(serverPlayer.uuid)
                if (luxPlayer != null) {
                    HookManager.broadcastDefeat(luxPlayer, event)
                }
            }
        }
    }

    /**
     * Handles standard development lifecycles for internal translation.
     */
    private fun registerLifecyclePipelines() {
        // Level Up Pipeline
        CobblemonEvents.LEVEL_UP_EVENT.subscribe { event ->
            val ownerUUID = event.pokemon.getOwnerUUID() ?: return@subscribe
            val luxPlayer = LuxAPI.getService<PlayerManager>()?.getPlayer(ownerUUID)
            if (luxPlayer != null) {
                HookManager.broadcastLevelUp(luxPlayer, event)
            }
        }

        // Evolution Pipeline
        CobblemonEvents.EVOLUTION_COMPLETE.subscribe { event ->
            val ownerUUID = event.pokemon.getOwnerUUID() ?: return@subscribe
            val luxPlayer = LuxAPI.getService<PlayerManager>()?.getPlayer(ownerUUID)
            if (luxPlayer != null) {
                HookManager.broadcastEvolution(luxPlayer, event)
            }
        }

        // Hatching Pipeline
        CobblemonEvents.HATCH_EGG_POST.subscribe { event ->
            val ownerUUID = event.pokemon.getOwnerUUID() ?: return@subscribe
            val luxPlayer = LuxAPI.getService<PlayerManager>()?.getPlayer(ownerUUID)
            if (luxPlayer != null) {
                HookManager.broadcastEggHatch(luxPlayer, event)
            }
        }
    }
}