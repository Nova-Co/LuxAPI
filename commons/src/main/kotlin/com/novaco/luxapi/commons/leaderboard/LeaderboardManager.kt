package com.novaco.luxapi.commons.leaderboard

import java.util.concurrent.ConcurrentHashMap

/**
 * Central registry of named [Leaderboard] instances, so multiple systems (economy,
 * boss DPS, playtime, ...) can each own a leaderboard by id without colliding.
 */
object LeaderboardManager {

    private val leaderboards = ConcurrentHashMap<String, Leaderboard>()

    /**
     * Retrieves an existing leaderboard by id, or creates one if it doesn't exist yet.
     * Without [ascending], the existing leaderboard is returned whatever its order is.
     *
     * @throws IllegalArgumentException If [ascending] is true and the existing one is descending.
     */
    fun getOrCreate(id: String, ascending: Boolean = false): Leaderboard {
        val leaderboard = leaderboards.computeIfAbsent(id) { Leaderboard(id, ascending) }
        require(!ascending || leaderboard.ascending) { "Leaderboard '$id' already exists and is descending" }
        return leaderboard
    }

    /**
     * Retrieves an existing leaderboard by id, or null if none has been created.
     */
    fun get(id: String): Leaderboard? = leaderboards[id]

    /**
     * Removes a leaderboard entirely, freeing its entries.
     */
    fun remove(id: String) {
        leaderboards.remove(id)
    }

    /**
     * Returns a copy of the ids of every currently registered leaderboard. Leaderboards created
     * or removed later do not change it.
     */
    fun getIds(): Set<String> = HashSet(leaderboards.keys)
}
