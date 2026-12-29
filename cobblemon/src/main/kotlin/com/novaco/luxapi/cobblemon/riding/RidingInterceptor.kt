package com.novaco.luxapi.cobblemon.riding

import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.events.pokemon.RidePokemonEvent
import com.cobblemon.mod.common.api.reactive.ObservableSubscription
import com.novaco.luxapi.cobblemon.hooks.subscribeSafely

/**
 * A hook into Cobblemon's native riding lifecycle — ride attempts, completed mounts, and
 * per-tick stamina consumption. For read-only queries of a Pokémon's *current* riding state
 * (is it being ridden right now, by whom, at what stamina), see [RidingQuery] instead.
 */
object RidingInterceptor {

    /**
     * Registers a listener that runs for every ride attempt, before it succeeds. Call
     * [RideAttemptEvent.cancel] from within [listener] to prevent that ride. Multiple listeners
     * can be registered independently; any one of them cancelling a ride cancels it for all.
     *
     * @param priority When this listener runs. Higher priorities run first.
     * @param listener Runs once per ride attempt.
     */
    @JvmOverloads
    fun onRideAttempt(
        priority: Priority = Priority.NORMAL,
        listener: (RideAttemptEvent) -> Unit
    ): ObservableSubscription<RidePokemonEvent.Pre> {
        return CobblemonEvents.RIDE_EVENT_PRE.subscribeSafely(priority) { event ->
            listener(RideAttemptEvent(event.player, event.pokemon, event))
        }
    }

    /**
     * Registers a listener that runs after a player has started riding a Pokémon.
     *
     * @param priority When this listener runs. Higher priorities run first.
     * @param listener Runs once per completed ride start.
     */
    @JvmOverloads
    fun onRideCompleted(
        priority: Priority = Priority.NORMAL,
        listener: (RideCompletedEvent) -> Unit
    ): ObservableSubscription<RidePokemonEvent.Post> {
        return CobblemonEvents.RIDE_EVENT_POST.subscribeSafely(priority) { event ->
            listener(RideCompletedEvent(event.player, event.pokemon))
        }
    }

    /**
     * Registers a listener that runs every tick stamina is being consumed while a Pokémon is
     * ridden. Modify [RideStaminaEvent.stamina] (or call [RideStaminaEvent.setInfiniteStamina])
     * from within [listener] to change how much is used.
     *
     * @param priority When this listener runs. Higher priorities run first.
     * @param listener Runs once per stamina-consuming tick.
     */
    @JvmOverloads
    fun onStaminaApply(
        priority: Priority = Priority.NORMAL,
        listener: (RideStaminaEvent) -> Unit
    ): ObservableSubscription<RidePokemonEvent.ApplyStamina> {
        return CobblemonEvents.RIDE_EVENT_APPLY_STAMINA.subscribeSafely(priority) { event ->
            listener(RideStaminaEvent(event.player, event.pokemon, event))
        }
    }
}
