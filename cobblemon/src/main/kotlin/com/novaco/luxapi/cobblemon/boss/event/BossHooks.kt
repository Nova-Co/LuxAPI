package com.novaco.luxapi.cobblemon.boss.event

import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.reactive.ObservableSubscription
import com.novaco.luxapi.cobblemon.hooks.EventChannel
import com.novaco.luxapi.cobblemon.hooks.subscribeSafely

/**
 * A centralized event bus for hooking into the lifecycle of LuxAPI boss encounters.
 * This object provides methods for subscribing to various boss events and is responsible
 * for dispatching those events to all registered listeners.
 * A listener that throws is logged and does not stop the others.
 */
object BossHooks {

    private val spawnListeners = EventChannel<BossSpawnEvent>()
    private val phaseChangeListeners = EventChannel<BossPhaseChangeEvent>()
    private val defeatListeners = EventChannel<BossDefeatEvent>()

    /**
     * Registers a listener that will be executed when a boss spawns.
     *
     * @param priority When this listener runs. Higher priorities run first.
     * @param action The code block to execute with the [BossSpawnEvent].
     * @return The subscription. Call unsubscribe on it to stop listening.
     */
    @JvmOverloads
    fun onBossSpawned(
        priority: Priority = Priority.NORMAL,
        action: (BossSpawnEvent) -> Unit
    ): ObservableSubscription<BossSpawnEvent> = spawnListeners.subscribeSafely(priority, action)

    /**
     * Registers a listener that will be executed when a boss changes its phase.
     *
     * @param priority When this listener runs. Higher priorities run first.
     * @param action The code block to execute with the [BossPhaseChangeEvent].
     * @return The subscription. Call unsubscribe on it to stop listening.
     */
    @JvmOverloads
    fun onPhaseChanged(
        priority: Priority = Priority.NORMAL,
        action: (BossPhaseChangeEvent) -> Unit
    ): ObservableSubscription<BossPhaseChangeEvent> = phaseChangeListeners.subscribeSafely(priority, action)

    /**
     * Registers a listener that will be executed when a boss is defeated.
     *
     * @param priority When this listener runs. Higher priorities run first.
     * @param action The code block to execute with the [BossDefeatEvent].
     * @return The subscription. Call unsubscribe on it to stop listening.
     */
    @JvmOverloads
    fun onBossDefeated(
        priority: Priority = Priority.NORMAL,
        action: (BossDefeatEvent) -> Unit
    ): ObservableSubscription<BossDefeatEvent> = defeatListeners.subscribeSafely(priority, action)

    /**
     * Internal function to dispatch a [BossSpawnEvent] to all subscribed listeners.
     * This should only be called by the LuxAPI's internal boss management system.
     *
     * @param event The [BossSpawnEvent] to be triggered.
     */
    internal fun triggerSpawn(event: BossSpawnEvent) {
        spawnListeners.emit(event)
    }

    /**
     * Internal function to dispatch a [BossPhaseChangeEvent] to all subscribed listeners.
     * This should only be called by the LuxAPI's internal boss management system.
     *
     * @param event The [BossPhaseChangeEvent] to be triggered.
     */
    internal fun triggerPhaseChange(event: BossPhaseChangeEvent) {
        phaseChangeListeners.emit(event)
    }

    /**
     * Internal function to dispatch a [BossDefeatEvent] to all subscribed listeners.
     * This should only be called by the LuxAPI's internal boss management system.
     *
     * @param event The [BossDefeatEvent] to be triggered.
     */
    internal fun triggerDefeat(event: BossDefeatEvent) {
        defeatListeners.emit(event)
    }
}