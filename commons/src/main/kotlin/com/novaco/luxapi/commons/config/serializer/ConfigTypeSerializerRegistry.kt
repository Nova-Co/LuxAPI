package com.novaco.luxapi.commons.config.serializer

import org.spongepowered.configurate.serialize.TypeSerializer

/**
 * Central registry for custom Configurate [TypeSerializer]s used by [com.novaco.luxapi.commons.config.ConfigService].
 * Consumers register a serializer once (e.g. on plugin init) so any config field of that type
 * is handled automatically across every load/save call.
 */
object ConfigTypeSerializerRegistry {

    private val registry = LinkedHashMap<Class<*>, TypeSerializer<*>>()

    /**
     * Registers [serializer] for config fields of [type], replacing an earlier one.
     */
    fun <T : Any> register(type: Class<T>, serializer: TypeSerializer<T>) {
        registry[type] = serializer
    }

    /**
     * Returns the serializer registered for exactly [type], or null if there is none.
     */
    fun get(type: Class<*>): TypeSerializer<*>? = registry[type]

    /**
     * Returns a copy of all registered serializers by type.
     */
    fun getAll(): Map<Class<*>, TypeSerializer<*>> = registry.toMap()
}
