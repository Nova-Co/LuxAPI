package com.novaco.luxapi.cobblemon.trade

import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.events.pokemon.TradeEvent
import com.cobblemon.mod.common.api.reactive.ObservableSubscription
import com.novaco.luxapi.cobblemon.hooks.subscribeSafely

/**
 * A hook into Cobblemon's native player-to-player trade system (`TradeManager`), as opposed to
 * [com.novaco.luxapi.cobblemon.gts.GlobalTradeManager]'s asynchronous GTS listings. Fires for
 * every direct trade attempt between two online players.
 */
object TradeInterceptor {

    /**
     * Registers a listener that runs for every player-to-player trade attempt, before it
     * completes. Call [TradeInterceptEvent.cancel] from within [listener] to prevent that
     * trade. Multiple listeners can be registered independently; any one of them cancelling a
     * trade cancels it for all.
     *
     * @param priority When this listener runs. Higher priorities run first.
     * @param listener Runs once per trade attempt.
     */
    @JvmOverloads
    fun onTradeAttempt(
        priority: Priority = Priority.NORMAL,
        listener: (TradeInterceptEvent) -> Unit
    ): ObservableSubscription<TradeEvent.Pre> {
        return CobblemonEvents.TRADE_EVENT_PRE.subscribeSafely(priority) { event ->
            listener(
                TradeInterceptEvent(
                    participant1Uuid = event.tradeParticipant1.uuid,
                    participant1Pokemon = event.tradeParticipant1Pokemon,
                    participant2Uuid = event.tradeParticipant2.uuid,
                    participant2Pokemon = event.tradeParticipant2Pokemon,
                    source = event
                )
            )
        }
    }

    /**
     * Registers a listener that runs after a player-to-player trade has already completed.
     *
     * @param priority When this listener runs. Higher priorities run first.
     * @param listener Runs once per completed trade.
     */
    @JvmOverloads
    fun onTradeCompleted(
        priority: Priority = Priority.NORMAL,
        listener: (TradeCompletedEvent) -> Unit
    ): ObservableSubscription<TradeEvent.Post> {
        return CobblemonEvents.TRADE_EVENT_POST.subscribeSafely(priority) { event ->
            listener(
                TradeCompletedEvent(
                    participant1Uuid = event.tradeParticipant1.uuid,
                    participant1Pokemon = event.tradeParticipant1Pokemon,
                    participant2Uuid = event.tradeParticipant2.uuid,
                    participant2Pokemon = event.tradeParticipant2Pokemon
                )
            )
        }
    }
}
