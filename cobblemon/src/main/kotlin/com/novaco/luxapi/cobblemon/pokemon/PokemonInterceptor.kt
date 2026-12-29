package com.novaco.luxapi.cobblemon.pokemon

import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.events.pokemon.EvGainedEvent
import com.cobblemon.mod.common.api.events.pokemon.ExperienceGainedEvent
import com.cobblemon.mod.common.api.events.pokemon.HeldItemEvent
import com.cobblemon.mod.common.api.events.pokemon.PokemonSentEvent
import com.cobblemon.mod.common.api.events.pokemon.ShinyChanceCalculationEvent
import com.cobblemon.mod.common.api.events.storage.ReleasePokemonEvent
import com.cobblemon.mod.common.api.reactive.ObservableSubscription
import com.novaco.luxapi.cobblemon.hooks.subscribeSafely

/**
 * Hooks that let a server mod change or cancel what happens to a Pokemon. Each function returns the
 * subscription; call unsubscribe on it to stop listening.
 */
object PokemonInterceptor {

    /**
     * Runs when the shiny odds of a new Pokemon are calculated. The value is a "1 in N" rate, so lower
     * means shinier, but a rate of 0 or less is never shiny. Change it with the event's addModifier or addModificationFunction.
     *
     * @param priority When this listener runs. Higher priorities run first.
     */
    @JvmOverloads
    fun onShinyChance(
        priority: Priority = Priority.NORMAL,
        listener: (ShinyChanceCalculationEvent) -> Unit
    ): ObservableSubscription<ShinyChanceCalculationEvent> =
        CobblemonEvents.SHINY_CHANCE_CALCULATION.subscribeSafely(priority, listener)

    /**
     * Runs before a Pokemon gains experience. Change the event's experience, or cancel the event.
     *
     * @param priority When this listener runs. Higher priorities run first.
     */
    @JvmOverloads
    fun onExperienceGain(
        priority: Priority = Priority.NORMAL,
        listener: (ExperienceGainedEvent.Pre) -> Unit
    ): ObservableSubscription<ExperienceGainedEvent.Pre> =
        CobblemonEvents.EXPERIENCE_GAINED_EVENT_PRE.subscribeSafely(priority, listener)

    /**
     * Runs before a Pokemon gains EVs. Change the event's amount, or cancel the event.
     *
     * @param priority When this listener runs. Higher priorities run first.
     */
    @JvmOverloads
    fun onEvGain(
        priority: Priority = Priority.NORMAL,
        listener: (EvGainedEvent.Pre) -> Unit
    ): ObservableSubscription<EvGainedEvent.Pre> =
        CobblemonEvents.EV_GAINED_EVENT_PRE.subscribeSafely(priority, listener)

    /**
     * Runs before a player releases a Pokemon. Cancel the event to keep it.
     *
     * @param priority When this listener runs. Higher priorities run first.
     */
    @JvmOverloads
    fun onRelease(
        priority: Priority = Priority.NORMAL,
        listener: (ReleasePokemonEvent.Pre) -> Unit
    ): ObservableSubscription<ReleasePokemonEvent.Pre> =
        CobblemonEvents.POKEMON_RELEASED_EVENT_PRE.subscribeSafely(priority, listener)

    /**
     * Runs before a Pokemon is sent out into the world. Cancel the event to stop it. Do not cancel a
     * switch during a battle: Cobblemon waits for the send out, so the battle hangs until it is stopped.
     * A listener that throws does not cancel the send out.
     *
     * @param priority When this listener runs. Higher priorities run first.
     */
    @JvmOverloads
    fun onSendOut(
        priority: Priority = Priority.NORMAL,
        listener: (PokemonSentEvent.Pre) -> Unit
    ): ObservableSubscription<PokemonSentEvent.Pre> =
        CobblemonEvents.POKEMON_SENT_PRE.subscribeSafely(priority, listener)

    /**
     * Runs before a Pokemon's held item changes. Change the event's receiving or returning stack. Do not
     * cancel the event: Cobblemon then gives the player's own stack back to them, which loses or duplicates
     * items. A listener that throws does not cancel the change.
     *
     * @param priority When this listener runs. Higher priorities run first.
     */
    @JvmOverloads
    fun onHeldItemChange(
        priority: Priority = Priority.NORMAL,
        listener: (HeldItemEvent.Pre) -> Unit
    ): ObservableSubscription<HeldItemEvent.Pre> =
        CobblemonEvents.HELD_ITEM_PRE.subscribeSafely(priority, listener)
}
