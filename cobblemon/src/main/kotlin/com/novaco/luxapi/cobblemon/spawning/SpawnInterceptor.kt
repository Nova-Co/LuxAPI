package com.novaco.luxapi.cobblemon.spawning

import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.events.entity.SpawnEvent
import com.cobblemon.mod.common.api.reactive.ObservableSubscription
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.novaco.luxapi.cobblemon.hooks.subscribeSafely

/**
 * A hook into Cobblemon's natural Pokémon spawning, as opposed to [com.novaco.luxapi.cobblemon.manager.PokemonSpawner]'s
 * direct/manual spawning helpers. Fires for every wild Pokémon spawn attempt Cobblemon's own
 * spawner performs, before the entity is added to the world.
 */
object SpawnInterceptor {

    /**
     * Registers a listener that runs for every natural Pokémon spawn attempt. Call
     * [SpawnInterceptEvent.cancel] from within [listener] to prevent that spawn.
     * Multiple listeners can be registered independently; any one of them cancelling
     * a spawn cancels it for all.
     * The priority only orders listeners of Pokemon spawns among themselves, because Cobblemon derives
     * this event from ENTITY_SPAWN.
     *
     * @param priority When this listener runs. Higher priorities run first.
     * @param listener Runs once per spawn attempt.
     */
    @JvmOverloads
    fun onPokemonSpawn(
        priority: Priority = Priority.NORMAL,
        listener: (SpawnInterceptEvent) -> Unit
    ): ObservableSubscription<SpawnEvent<PokemonEntity>> {
        return CobblemonEvents.POKEMON_ENTITY_SPAWN.subscribeSafely(priority) { event ->
            listener(
                SpawnInterceptEvent(
                    entity = event.entity,
                    world = event.spawnablePosition.world,
                    position = event.spawnablePosition.position,
                    species = event.entity.pokemon.species.name,
                    source = event
                )
            )
        }
    }
}
