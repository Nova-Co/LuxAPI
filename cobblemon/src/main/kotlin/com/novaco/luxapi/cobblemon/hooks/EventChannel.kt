package com.novaco.luxapi.cobblemon.hooks

import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.reactive.Observable
import com.cobblemon.mod.common.api.reactive.ObservableSubscription
import java.util.concurrent.CopyOnWriteArrayList

/**
 * The listeners of one LuxAPI event. Unlike Cobblemon's own observables, it can be used from several
 * threads at once. Add listeners with [subscribeSafely].
 */
internal class EventChannel<T : Any> : Observable<T> {

    private val subscriptions = Priority.entries.associateWith { CopyOnWriteArrayList<ObservableSubscription<T>>() }

    /**
     * Adds a listener without isolating it.
     */
    override fun subscribe(priority: Priority, handler: (T) -> Unit): ObservableSubscription<T> {
        val subscription = ObservableSubscription(this, handler)
        subscriptions.getValue(priority).add(subscription)
        return subscription
    }

    /**
     * Removes a listener. Does nothing if it was already removed.
     */
    override fun unsubscribe(subscription: ObservableSubscription<T>) {
        subscriptions.values.forEach { it.remove(subscription) }
    }

    /**
     * Passes [event] to every listener, from the highest priority to the lowest.
     */
    fun emit(event: T) {
        Priority.entries.forEach { priority ->
            subscriptions.getValue(priority).forEach { it.handle(event) }
        }
    }
}
