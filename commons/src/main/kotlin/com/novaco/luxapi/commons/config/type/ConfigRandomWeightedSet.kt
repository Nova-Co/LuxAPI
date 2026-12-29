package com.novaco.luxapi.commons.config.type

import com.novaco.luxapi.commons.math.RandomWeightedSet
import org.spongepowered.configurate.objectmapping.ConfigSerializable

/**
 * A config-serializable list of weighted entries, backed by [RandomWeightedSet] for selection.
 * Rebuilds the underlying [RandomWeightedSet] fresh on every [getRandom] call instead of caching
 * it — [entries] can be overwritten in place by [com.novaco.luxapi.commons.config.LuxConfig.reload],
 * so a cached set would silently go stale after a reload.
 */
@ConfigSerializable
class ConfigRandomWeightedSet<T : Any> {

    /**
     * One value and its weight. An entry without a value is never picked.
     */
    @ConfigSerializable
    class WeightedEntry<T> {
        var value: T? = null
        var weight: Double = 1.0
    }

    var entries: MutableList<WeightedEntry<T>> = mutableListOf()

    /**
     * Adds [value]. It is not checked here that [weight] is greater than zero, but [getRandom] needs it.
     */
    fun add(value: T, weight: Double) {
        entries.add(WeightedEntry<T>().apply {
            this.value = value
            this.weight = weight
        })
    }

    /**
     * Picks a value at random. A value with twice the weight is picked twice as often.
     *
     * @return The value, or null if there is none.
     * @throws IllegalArgumentException If the weight of a value is not greater than zero.
     */
    fun getRandom(): T? {
        val set = RandomWeightedSet<T>()
        entries.forEach { entry -> entry.value?.let { set.add(it, entry.weight) } }
        return set.getRandom()
    }

    /**
     * Whether there are no entries.
     */
    val isEmpty: Boolean
        get() = entries.isEmpty()
}
