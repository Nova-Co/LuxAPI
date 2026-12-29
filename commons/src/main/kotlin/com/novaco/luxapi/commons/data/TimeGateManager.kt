package com.novaco.luxapi.commons.data

import com.novaco.luxapi.commons.type.ExpiringSet
import java.util.concurrent.ConcurrentHashMap

/**
 * A global, category-based manager for handling time gates and cooldowns.
 * Designed to support multiple cooldown types (e.g., "heal", "daily_reward") concurrently.
 *
 * @param T The type of the key used to track the cooldown (e.g., java.util.UUID).
 */
class TimeGateManager<T> {

    private val gates = ConcurrentHashMap<String, ExpiringSet<T>>()

    /**
     * Sets a cooldown for the specified key within a category.
     *
     * @param category The identifier for the type of cooldown (e.g., "kit_starter").
     * @param key The identifier to apply the cooldown to (e.g., Player UUID).
     * @param durationMillis The duration of the cooldown in milliseconds.
     */
    fun setCooldown(category: String, key: T, durationMillis: Long) {
        gates.getOrPut(category) { ExpiringSet() }.set(key, durationMillis)
    }

    /**
     * Checks if the specified key is currently on cooldown for a given category.
     * Automatically cleans up expired entries upon checking.
     *
     * @param category The cooldown category.
     * @param key The identifier to check.
     * @return True if the cooldown is still active, false otherwise.
     */
    fun isOnCooldown(category: String, key: T): Boolean = gates[category]?.isActive(key) ?: false

    /**
     * Calculates the remaining cooldown time for the specified key.
     *
     * @param category The cooldown category.
     * @param key The identifier to check.
     * @return The remaining time in milliseconds, or 0 if the cooldown has expired.
     */
    fun remainingMillis(category: String, key: T): Long = gates[category]?.remainingMillis(key) ?: 0L

    /**
     * Old name of [remainingMillis].
     */
    @Deprecated("Renamed.", ReplaceWith("remainingMillis(category, key)"))
    fun getRemainingTime(category: String, key: T): Long = remainingMillis(category, key)

    /**
     * Clears the cooldown for a specific key manually.
     *
     * @param category The cooldown category.
     * @param key The identifier to clear.
     */
    fun clearCooldown(category: String, key: T) {
        gates[category]?.clear(key)
    }

    /**
     * Cleans up all expired cooldowns from memory to prevent memory leaks over time.
     * Recommended to be called periodically via a scheduler.
     */
    fun cleanUp() {
        gates.values.forEach { it.cleanUp() }
    }
}
