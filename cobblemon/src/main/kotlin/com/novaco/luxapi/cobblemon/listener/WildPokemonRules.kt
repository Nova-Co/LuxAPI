package com.novaco.luxapi.cobblemon.listener

import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.novaco.luxapi.commons.permission.LuxPermissions
import com.novaco.luxapi.commons.player.PlayerManager
import net.minecraft.server.level.ServerPlayer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Enforces the options of `WildPokemonBuilder` that must keep working after the Pokemon has spawned.
 * They are stored as entity tags, so they also survive a restart.
 */
internal object WildPokemonRules {

    const val NO_EXPERIENCE_TAG = "lux_no_exp"
    const val PERMISSION_TAG_PREFIX = "lux_permission:"

    private val registered = AtomicBoolean()

    /**
     * Subscribes to the Cobblemon events. Calling it again does nothing.
     */
    fun register() {
        if (!registered.compareAndSet(false, true)) return

        CobblemonEvents.BATTLE_STARTED_PRE.subscribe { event ->
            val actors = event.battle.actors
            val players = actors.filterIsInstance<PlayerBattleActor>().mapNotNull { it.entity }
            val pokemon = actors.flatMap { it.pokemonList }.mapNotNull { it.entity }
            if (pokemon.any { target -> players.any { !mayFace(it, target) } }) event.cancel()
        }

        CobblemonEvents.THROWN_POKEBALL_HIT.subscribe { event ->
            val player = event.pokeBall.owner as? ServerPlayer ?: return@subscribe
            if (!mayFace(player, event.pokemon)) event.cancel()
        }

        CobblemonEvents.POKEMON_ENTITY_LOAD.subscribe { event ->
            val entity = event.pokemonEntity
            if (NO_EXPERIENCE_TAG in entity.tags) entity.skipDropExperience()
        }
    }

    /**
     * Returns whether [player] holds every permission [target] asks for. A player LuxAPI does not
     * know is refused.
     */
    private fun mayFace(player: ServerPlayer, target: PokemonEntity): Boolean {
        val nodes = target.tags.filter { it.startsWith(PERMISSION_TAG_PREFIX) }.map { it.removePrefix(PERMISSION_TAG_PREFIX) }
        if (nodes.isEmpty()) return true
        val luxPlayer = PlayerManager.getPlayer(player.uuid) ?: return false
        return nodes.all { LuxPermissions.has(luxPlayer, it) }
    }
}
