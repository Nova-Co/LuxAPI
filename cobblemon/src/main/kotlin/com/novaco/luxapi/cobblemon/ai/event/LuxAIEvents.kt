package com.novaco.luxapi.cobblemon.ai.event

import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.reactive.ObservableSubscription
import com.novaco.luxapi.cobblemon.hooks.EventChannel
import com.novaco.luxapi.cobblemon.hooks.subscribeSafely
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.schedule.Activity

/**
 * Central event broker allowing decoupled modules (Quest systems, Web Tech, Webhooks)
 * to monitor live Pokemon intelligence changes without modifying core AI behaviors.
 * A listener that throws is logged and does not stop the others.
 */
object LuxAIEvents {

    private val activityListeners = EventChannel<LuxAIEvent.ActivityChanged>()
    private val targetListeners = EventChannel<LuxAIEvent.TargetAcquired>()

    /**
     * Subscribes an observer lambda to monitor state activity changes.
     *
     * @param priority When this listener runs. Higher priorities run first.
     * @return The subscription. Call unsubscribe on it to stop listening.
     */
    @JvmStatic
    @JvmOverloads
    fun onActivityChanged(
        priority: Priority = Priority.NORMAL,
        listener: (LuxAIEvent.ActivityChanged) -> Unit
    ): ObservableSubscription<LuxAIEvent.ActivityChanged> = activityListeners.subscribeSafely(priority, listener)

    /**
     * Subscribes an observer lambda to detect threat targeting hooks.
     *
     * @param priority When this listener runs. Higher priorities run first.
     * @return The subscription. Call unsubscribe on it to stop listening.
     */
    @JvmStatic
    @JvmOverloads
    fun onTargetAcquired(
        priority: Priority = Priority.NORMAL,
        listener: (LuxAIEvent.TargetAcquired) -> Unit
    ): ObservableSubscription<LuxAIEvent.TargetAcquired> = targetListeners.subscribeSafely(priority, listener)

    /**
     * Old name of [onActivityChanged].
     */
    @Deprecated("Renamed to onActivityChanged.", ReplaceWith("onActivityChanged(listener = listener)"))
    @JvmStatic
    fun subscribeToActivity(listener: (LuxAIEvent.ActivityChanged) -> Unit) {
        onActivityChanged(listener = listener)
    }

    /**
     * Old name of [onTargetAcquired].
     */
    @Deprecated("Renamed to onTargetAcquired.", ReplaceWith("onTargetAcquired(listener = listener)"))
    @JvmStatic
    fun subscribeToTarget(listener: (LuxAIEvent.TargetAcquired) -> Unit) {
        onTargetAcquired(listener = listener)
    }

    /**
     * Internal framework hook called inside custom wrappers to dispatch event changes.
     */
    internal fun postActivityChange(entity: LivingEntity, old: Activity?, new: Activity) {
        val event = LuxAIEvent.ActivityChanged(entity, old, new)
        activityListeners.emit(event)
    }

    /**
     * Internal framework hook called inside custom wrappers to dispatch tracking state changes.
     */
    internal fun postTargetAcquired(entity: LivingEntity, target: LivingEntity) {
        val event = LuxAIEvent.TargetAcquired(entity, target)
        targetListeners.emit(event)
    }
}

/**
 * Old name of [LuxAIEvents].
 */
@Deprecated("Renamed to LuxAIEvents.", ReplaceWith("LuxAIEvents", "com.novaco.luxapi.cobblemon.ai.event.LuxAIEvents"))
typealias LuxAIEventListener = LuxAIEvents
