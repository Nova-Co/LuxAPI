package com.novaco.luxapi.cobblemon.spawning

import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.events.habitats.HabitatSpawnActivatedEvent
import com.cobblemon.mod.common.api.events.habitats.SaveHabitatBlockSettingsEvent
import com.cobblemon.mod.common.api.reactive.ObservableSubscription
import com.novaco.luxapi.cobblemon.hooks.subscribeSafely

/**
 * A hook into the habitat block's spawn-activation and settings-save lifecycle.
 */
object HabitatBlockInterceptor {

    /**
     * Registers a listener that runs when a habitat block is about to attempt a spawn.
     * Call [HabitatSpawnActivatedEvent.cancel] from within [listener] to prevent the
     * habitat block from spawning anything for this activation.
     *
     * @param priority When this listener runs. Higher priorities run first.
     * @param listener Runs once per spawn activation.
     */
    @JvmOverloads
    fun onSpawnActivated(
        priority: Priority = Priority.NORMAL,
        listener: (HabitatSpawnActivatedEvent) -> Unit
    ): ObservableSubscription<HabitatSpawnActivatedEvent> {
        return CobblemonEvents.HABITAT_SPAWN_ACTIVATED.subscribeSafely(priority, listener)
    }

    /**
     * Registers a listener that runs before a player's habitat block settings are saved.
     * Call [SaveHabitatBlockSettingsEvent.Pre.cancel] from within [listener] to block the
     * save.
     *
     * @param priority When this listener runs. Higher priorities run first.
     * @param listener Runs once per save attempt.
     */
    @JvmOverloads
    fun onSettingsSaving(
        priority: Priority = Priority.NORMAL,
        listener: (SaveHabitatBlockSettingsEvent.Pre) -> Unit
    ): ObservableSubscription<SaveHabitatBlockSettingsEvent.Pre> {
        return CobblemonEvents.HABITAT_SETTINGS_SAVED_PRE.subscribeSafely(priority, listener)
    }

    /**
     * Registers a listener that runs after a player's habitat block settings have been
     * saved. Not cancelable — [SaveHabitatBlockSettingsEvent.Post] carries no cancel
     * state, so this is a notification hook only.
     *
     * @param priority When this listener runs. Higher priorities run first.
     * @param listener Runs once per completed save.
     */
    @JvmOverloads
    fun onSettingsSaved(
        priority: Priority = Priority.NORMAL,
        listener: (SaveHabitatBlockSettingsEvent.Post) -> Unit
    ): ObservableSubscription<SaveHabitatBlockSettingsEvent.Post> {
        return CobblemonEvents.HABITAT_SETTINGS_SAVED_POST.subscribeSafely(priority, listener)
    }
}
