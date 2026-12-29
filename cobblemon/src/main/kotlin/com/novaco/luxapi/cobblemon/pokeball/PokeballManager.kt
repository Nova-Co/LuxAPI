package com.novaco.luxapi.cobblemon.pokeball

import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.reactive.ObservableSubscription
import com.cobblemon.mod.common.api.events.pokeball.PokemonCatchRateEvent
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.pokeball.PokeBalls
import com.cobblemon.mod.common.api.pokeball.catching.calculators.CaptureCalculator
import com.cobblemon.mod.common.api.pokeball.catching.calculators.CaptureCalculators
import com.cobblemon.mod.common.pokeball.PokeBall
import com.cobblemon.mod.common.util.cobblemonResource
import com.novaco.luxapi.cobblemon.hooks.subscribeSafely

/**
 * Finds Cobblemon's Poke Balls and changes how catches are calculated.
 *
 * You cannot add a new kind of ball here, because Cobblemon has no way to register one. To change the
 * catch chance, use [onCatchRate] or [registerCaptureCalculator].
 */
object PokeballManager {

    /**
     * Returns every Poke Ball of Cobblemon.
     */
    fun all(): List<PokeBall> = PokeBalls.all().toList()

    /**
     * Looks up a Pokéball by registry name (e.g. "great_ball"), assuming the
     * Cobblemon namespace. For a non-Cobblemon namespaced id, look it up via
     * [PokeBalls.getPokeBall] directly with a full [net.minecraft.resources.ResourceLocation].
     */
    fun get(name: String): PokeBall? = PokeBalls.getPokeBall(cobblemonResource(name))

    /**
     * Finds a capture calculator by its id, ignoring case. Returns null if there is none.
     */
    fun getCaptureCalculator(id: String): CaptureCalculator? = CaptureCalculators.fromId(id)

    /**
     * Registers a listener that runs while a thrown ball's catch rate is calculated.
     *
     * @param priority When this listener runs. Higher priorities run first.
     * @param listener Changes the event's catchRate to make the catch easier or harder.
     */
    @JvmOverloads
    fun onCatchRate(
        priority: Priority = Priority.NORMAL,
        listener: (PokemonCatchRateEvent) -> Unit
    ): ObservableSubscription<PokemonCatchRateEvent> =
        CobblemonEvents.POKEMON_CATCH_RATE.subscribeSafely(priority, listener)

    /**
     * Registers a custom [CaptureCalculator] so it can be selected by id via
     * Cobblemon's own capture-calculator game rule. Note Cobblemon's own registry
     * silently replaces whatever was previously registered under the same
     * (lowercased) [CaptureCalculator.id] — check [getCaptureCalculator] first if
     * that matters.
     */
    fun registerCaptureCalculator(calculator: CaptureCalculator) {
        CaptureCalculators.register(calculator)
    }
}
