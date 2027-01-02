package com.novaco.luxapi.cobblemon.evolution

import com.cobblemon.mod.common.api.events.CobblemonEvents
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

/**
 * A central registry for intercepting and enforcing custom rules on Pokemon evolutions.
 * Listens to native Cobblemon events and applies registered hooks seamlessly.
 */
object EvolutionHookManager {

    private val hooks = CopyOnWriteArrayList<EvolutionHook>()
    private val initialized = AtomicBoolean()

    /**
     * Registers a new custom evolution hook into the system.
     *
     * @param hook The hook implementation containing the custom conditions.
     */
    fun register(hook: EvolutionHook) {
        hooks.add(hook)
    }

    /**
     * Registers the evolution event listener.
     * LuxAPI calls it at startup, and calling it again does nothing.
     */
    fun register() {
        if (!initialized.compareAndSet(false, true)) return

        CobblemonEvents.EVOLUTION_ACCEPTED.subscribe { event ->
            val pokemon = event.pokemon
            val player = pokemon.getOwnerPlayer()

            if (player != null) {
                for (hook in hooks) {
                    if (hook.sourceSpecies.equals(pokemon.species.name, ignoreCase = true)) {
                        val canEvolve = hook.checkConditions(pokemon, player)

                        if (!canEvolve) {
                            event.cancel()
                            hook.onFailure(pokemon, player)
                        }
                    }
                }
            }
        }
    }

    /**
     * Old name of [register].
     */
    @Deprecated("Renamed to register.", ReplaceWith("register()"))
    fun initialize() = register()
}
