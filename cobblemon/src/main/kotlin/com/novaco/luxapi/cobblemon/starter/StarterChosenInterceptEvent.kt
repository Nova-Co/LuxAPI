package com.novaco.luxapi.cobblemon.starter

import com.cobblemon.mod.common.api.events.starter.StarterChosenEvent
import com.cobblemon.mod.common.api.pokemon.PokemonProperties
import com.cobblemon.mod.common.pokemon.Pokemon
import net.minecraft.server.level.ServerPlayer

/**
 * A simplified view of a Cobblemon [StarterChosenEvent], as delivered by
 * [StarterInterceptor.onStarterChosen].
 *
 * @property player The player who chose the starter.
 * @property properties The [PokemonProperties] string the choice was resolved from.
 */
class StarterChosenInterceptEvent internal constructor(
    val player: ServerPlayer,
    val properties: PokemonProperties,
    private val source: StarterChosenEvent
) {
    /**
     * The [Pokemon] about to be given to [player]. After [replacePokemon] it is the replacement.
     */
    val pokemon: Pokemon
        get() = source.pokemon

    /** Returns [player], for destructuring. */
    operator fun component1(): ServerPlayer = player

    /** Returns [properties], for destructuring. */
    operator fun component2(): PokemonProperties = properties

    /** Returns [pokemon], for destructuring. */
    operator fun component3(): Pokemon = pokemon

    /** Whether this event has been canceled, by this listener or an earlier one. */
    val isCanceled: Boolean
        get() = source.isCanceled

    /** Prevents this starter from being given to [player] at all. */
    fun cancel() {
        source.cancel()
    }

    /**
     * Replaces the Pokémon [player] will actually receive, overriding their choice.
     * Cobblemon's own [StarterChosenEvent.pokemon] is a `var` specifically to support this.
     */
    fun replacePokemon(newPokemon: Pokemon) {
        source.pokemon = newPokemon
    }
}
