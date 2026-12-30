package com.novaco.luxapi.commons.event

/**
 * A function registered with [EventBus.subscribe].
 */
fun interface EventSubscription {

    /**
     * Stops the function from receiving further events. Safe to call twice.
     */
    fun unsubscribe()
}
