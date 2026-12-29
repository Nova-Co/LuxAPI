package com.novaco.luxapi.commons.registry

import java.util.concurrent.ConcurrentHashMap

/**
 * A thread-safe registry that keeps one value per key.
 */
class Registry<K : Any, V : Any> {

    private val entries = ConcurrentHashMap<K, V>()

    /**
     * Registers [value] under [key], overwriting any existing entry.
     */
    fun register(key: K, value: V) {
        entries[key] = value
    }

    /**
     * Retrieves the value registered under [key], or null if none exists.
     */
    fun get(key: K): V? = entries[key]

    /**
     * Checks whether [key] currently has a registered value.
     */
    fun has(key: K): Boolean = entries.containsKey(key)

    /**
     * Removes the entry registered under [key], if any.
     */
    fun unregister(key: K) {
        entries.remove(key)
    }

    /**
     * Returns a read-only snapshot of every currently registered entry.
     */
    fun all(): Map<K, V> = entries.toMap()

    /**
     * The number of currently registered entries.
     */
    fun size(): Int = entries.size

    /**
     * Clears every entry from this registry.
     */
    fun clear() {
        entries.clear()
    }
}
