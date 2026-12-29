package com.novaco.luxapi.cobblemon.hooks

import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.events.Cancelable
import com.cobblemon.mod.common.api.events.entity.PokemonEntityLoadEvent
import com.cobblemon.mod.common.api.events.entity.PokemonEntitySaveToWorldEvent
import com.cobblemon.mod.common.api.events.fishing.BaitSetEvent
import com.cobblemon.mod.common.api.events.pokemon.HeldItemEvent
import com.cobblemon.mod.common.api.events.pokemon.HyperTrainedIvEvent
import com.cobblemon.mod.common.api.events.pokemon.PokemonRecallEvent
import com.cobblemon.mod.common.api.events.pokemon.PokemonSentEvent
import com.cobblemon.mod.common.api.reactive.Observable
import com.cobblemon.mod.common.api.reactive.ObservableSubscription

/**
 * Subscribes to a Cobblemon event so that a broken [listener] cannot break Cobblemon or stop other
 * listeners. Use it for any event in CobblemonEvents that LuxAPI has no hook for.
 *
 * An exception thrown by [listener] is logged. If the event can be canceled, it is then canceled, so a
 * broken check blocks the action instead of allowing it. Cobblemon calls no later listener once an event
 * is canceled. To decide yourself, catch exceptions inside [listener].
 *
 * These events are never canceled this way, because in Cobblemon a cancel does more harm than the action.
 * Think twice before you cancel them yourself:
 * - [PokemonSentEvent.Pre]: a battle waits for the send out and hangs.
 * - [PokemonRecallEvent.Pre]: the Pokemon can stay in the world, stuck in its recall.
 * - [HeldItemEvent.Pre], [BaitSetEvent] and [HyperTrainedIvEvent.Pre]: the player can lose or duplicate items.
 * - [PokemonEntityLoadEvent] and [PokemonEntitySaveToWorldEvent]: the Pokemon is removed or not saved.
 *
 * @param priority When this listener runs. Higher priorities run first.
 * @param listener Receives each event.
 * @return The subscription. Call unsubscribe on it to stop listening.
 */
fun <T : Any> Observable<T>.subscribeSafely(
    priority: Priority = Priority.NORMAL,
    listener: (T) -> Unit
): ObservableSubscription<T> = subscribe(priority) { event ->
    try {
        listener(event)
    } catch (e: Exception) {
        logHookFailure("${event.javaClass.name.substringAfterLast('.')} listener", e)
        if (event is Cancelable && !isHarmfulToCancel(event)) event.cancel()
    }
}

/**
 * Whether canceling [event] hangs a battle, or loses or duplicates items or Pokemon.
 */
private fun isHarmfulToCancel(event: Cancelable): Boolean = when (event) {
    is PokemonSentEvent.Pre,
    is PokemonRecallEvent.Pre,
    is HeldItemEvent.Pre,
    is HyperTrainedIvEvent.Pre,
    is BaitSetEvent,
    is PokemonEntityLoadEvent,
    is PokemonEntitySaveToWorldEvent -> true
    else -> false
}
