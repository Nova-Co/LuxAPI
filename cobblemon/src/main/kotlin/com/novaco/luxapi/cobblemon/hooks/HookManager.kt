package com.novaco.luxapi.cobblemon.hooks

import com.cobblemon.mod.common.api.events.battles.BattleVictoryEvent
import com.cobblemon.mod.common.api.events.pokemon.LevelUpEvent
import com.cobblemon.mod.common.api.events.pokemon.evolution.EvolutionEvent
import com.cobblemon.mod.common.api.events.pokemon.HatchEggEvent
import com.cobblemon.mod.common.pokemon.Pokemon
import com.novaco.luxapi.commons.player.LuxPlayer
import java.util.concurrent.CopyOnWriteArrayList

/**
 * A centralized manager for registering and broadcasting custom game event hooks.
 * This registry allows external sub-modules (such as Bukkit/Paper bridges) to listen
 * to translated game activities smoothly.
 * A hook that throws is logged and does not stop the others.
 */
object HookManager {
    private val catchHooks = CopyOnWriteArrayList<Hook<Pokemon>>()
    private val defeatHooks = CopyOnWriteArrayList<Hook<BattleVictoryEvent>>()
    private val levelUpHooks = CopyOnWriteArrayList<Hook<LevelUpEvent>>()
    private val evolutionHooks = CopyOnWriteArrayList<Hook<EvolutionEvent>>()
    private val eggHatchHooks = CopyOnWriteArrayList<Hook<HatchEggEvent>>()

    /** Registers a hook to be triggered when a Pokémon is caught. */
    fun registerCatchHook(hook: Hook<Pokemon>) = catchHooks.add(hook)

    /** Registers a hook to be triggered when a player wins a battle. */
    fun registerDefeatHook(hook: Hook<BattleVictoryEvent>) = defeatHooks.add(hook)

    /** Registers a hook to be triggered when a Pokémon levels up. */
    fun registerLevelUpHook(hook: Hook<LevelUpEvent>) = levelUpHooks.add(hook)

    /** Registers a hook to be triggered when a Pokémon evolves. */
    fun registerEvolutionHook(hook: Hook<EvolutionEvent>) = evolutionHooks.add(hook)

    /**
     * Registers a hook to be triggered when an egg hatches.
     * Cobblemon 1.8.4 never posts this event itself, so the hook only runs if another mod posts it.
     */
    fun registerEggHatchHook(hook: Hook<HatchEggEvent>) = eggHatchHooks.add(hook)

    /** Unregisters a previously registered catch hook. Returns false if it wasn't registered. */
    fun unregisterCatchHook(hook: Hook<Pokemon>): Boolean = catchHooks.remove(hook)

    /** Unregisters a previously registered defeat hook. Returns false if it wasn't registered. */
    fun unregisterDefeatHook(hook: Hook<BattleVictoryEvent>): Boolean = defeatHooks.remove(hook)

    /** Unregisters a previously registered level-up hook. Returns false if it wasn't registered. */
    fun unregisterLevelUpHook(hook: Hook<LevelUpEvent>): Boolean = levelUpHooks.remove(hook)

    /** Unregisters a previously registered evolution hook. Returns false if it wasn't registered. */
    fun unregisterEvolutionHook(hook: Hook<EvolutionEvent>): Boolean = evolutionHooks.remove(hook)

    /** Unregisters a previously registered egg-hatch hook. Returns false if it wasn't registered. */
    fun unregisterEggHatchHook(hook: Hook<HatchEggEvent>): Boolean = eggHatchHooks.remove(hook)

    internal fun broadcastCatch(player: LuxPlayer, pokemon: Pokemon) {
        catchHooks.forEach { runIsolated("catch hook") { it.onTrigger(player, pokemon) } }
    }

    internal fun broadcastDefeat(player: LuxPlayer, event: BattleVictoryEvent) {
        defeatHooks.forEach { runIsolated("defeat hook") { it.onTrigger(player, event) } }
    }

    internal fun broadcastLevelUp(player: LuxPlayer, event: LevelUpEvent) {
        levelUpHooks.forEach { runIsolated("level-up hook") { it.onTrigger(player, event) } }
    }

    internal fun broadcastEvolution(player: LuxPlayer, event: EvolutionEvent) {
        evolutionHooks.forEach { runIsolated("evolution hook") { it.onTrigger(player, event) } }
    }

    internal fun broadcastEggHatch(player: LuxPlayer, event: HatchEggEvent) {
        eggHatchHooks.forEach { runIsolated("egg-hatch hook") { it.onTrigger(player, event) } }
    }
}