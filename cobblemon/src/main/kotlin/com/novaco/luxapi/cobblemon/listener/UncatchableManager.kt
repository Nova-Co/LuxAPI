package com.novaco.luxapi.cobblemon.listener

import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.minecraft.server.level.ServerPlayer
import com.novaco.luxapi.cobblemon.util.LuxTags

/**
 * Blocks Poké Balls thrown at bosses and uncatchable Pokémon, in and out of battle.
 * Applies to entities tagged `lux_uncatchable`, `lux_is_boss` or `lux_is_world_boss`.
 * A ball blocked in battle uses the player's turn, unless Cobblemon's own `uncatchable` property
 * rejects it first.
 */
object UncatchableManager {

    private val BLOCKED_TAGS = LuxTags.BOSS_TAGS + LuxTags.UNCATCHABLE

    /**
     * Optional callback allowing developers to define custom feedback (e.g., messages, sounds, particles)
     * when a capture attempt is successfully blocked.
     */
    var onCaptureBlocked: ((ServerPlayer, PokemonEntity) -> Unit)? = null

    // Prevent multiple registrations
    private var isRegistered = false

    /**
     * Initializes the listener. Must be called during the mod's initialization phase.
     */
    fun register() {
        if (isRegistered) return

        CobblemonEvents.THROWN_POKEBALL_HIT.subscribe { event ->
            val targetEntity = event.pokemon

            if (targetEntity.tags.any { it in BLOCKED_TAGS }) {
                event.cancel()

                val player = event.pokeBall.owner as? ServerPlayer
                if (player != null) {
                    onCaptureBlocked?.invoke(player, targetEntity)
                }
            }
        }
        isRegistered = true
    }
}