package com.novaco.luxapi.cobblemon.progression

import com.novaco.luxapi.commons.player.LuxPlayer
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * An in-memory tracker for consecutive Pokémon captures (Catch Streaks).
 * This system is highly useful for implementing Shiny Hunting mechanics,
 * where catching the same species repeatedly increases shiny odds or guarantees perfect IVs.
 *
 * LuxAPI does not count catches by itself: call [registerCatch] from your own catch hook, for example
 * one added with `HookManager.registerCatchHook`. Streaks stay in memory until you remove them with
 * [resetStreak] or [removeInactive].
 */
object CatchStreakManager {

    private class Streak(val species: String, val count: Int, val lastCatch: Long)

    /**
     * Internal map storing the player's UUID, their current streak target (species name),
     * the consecutive catch count and the time of the last catch.
     */
    private val activeStreaks = ConcurrentHashMap<UUID, Streak>()

    /**
     * Registers a new capture event for the player and updates their streak.
     * If the player catches a different species, the streak resets to 1.
     *
     * @param player The player who caught the Pokémon.
     * @param caughtSpecies The name of the captured species.
     * @return The current streak count after this capture.
     */
    fun registerCatch(player: LuxPlayer, caughtSpecies: String): Int {
        val species = caughtSpecies.lowercase()
        val streak = activeStreaks.compute(player.uniqueId) { _, current ->
            val previous = if (current?.species == species) current.count else 0
            Streak(species, previous + 1, System.currentTimeMillis())
        }
        return streak!!.count
    }

    /**
     * Retrieves the player's current ongoing catch streak count.
     *
     * @param player The target player.
     * @return The current consecutive catch count. Returns 0 if no streak exists.
     */
    fun getCurrentStreakCount(player: LuxPlayer): Int {
        return activeStreaks[player.uniqueId]?.count ?: 0
    }

    /**
     * Retrieves the name of the Pokémon species the player is currently streaking.
     *
     * @param player The target player.
     * @return The species name, or null if there is no active streak.
     */
    fun getCurrentStreakSpecies(player: LuxPlayer): String? {
        return activeStreaks[player.uniqueId]?.species
    }

    /**
     * Manually resets a player's catch streak (e.g., when they disconnect or fail a quest).
     *
     * @param player The target player.
     */
    fun resetStreak(player: LuxPlayer) {
        activeStreaks.remove(player.uniqueId)
    }

    /**
     * Removes the streaks of all players whose last catch was at least [maxIdleMillis] ago. Call it
     * from time to time, so players who never come back do not stay in memory.
     *
     * @throws IllegalArgumentException If [maxIdleMillis] is negative.
     */
    fun removeInactive(maxIdleMillis: Long) {
        require(maxIdleMillis >= 0) { "maxIdleMillis must not be negative" }
        val now = System.currentTimeMillis()
        activeStreaks.values.removeIf { now - it.lastCatch >= maxIdleMillis }
    }
}
