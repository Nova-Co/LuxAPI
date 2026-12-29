package com.novaco.luxapi.commons.config

import com.novaco.luxapi.commons.config.annotation.OldKey
import com.novaco.luxapi.commons.config.annotation.ScalarSerializers
import com.novaco.luxapi.commons.config.exception.ConfigException
import com.novaco.luxapi.commons.config.serializer.ConfigTypeSerializerRegistry
import org.spongepowered.configurate.objectmapping.ObjectMapper
import org.spongepowered.configurate.objectmapping.meta.NodeResolver
import org.spongepowered.configurate.serialize.TypeSerializer
import org.spongepowered.configurate.serialize.TypeSerializerCollection
import org.spongepowered.configurate.util.NamingSchemes
import org.spongepowered.configurate.yaml.NodeStyle
import org.spongepowered.configurate.yaml.YamlConfigurationLoader
import java.lang.reflect.ParameterizedType
import java.nio.file.Path

/**
 * Builds the YAML loaders of [ConfigService], including the serializers each config class needs.
 */
internal object ConfigLoaders {

    /**
     * Configurate's default object mapper, which also reads the keys named by [OldKey] and checks the
     * rules of [ConfigConstraints].
     */
    private val mappers = ConfigConstraints.addTo(ObjectMapper.factoryBuilder())
        .addNodeResolver { name, field ->
            field.getAnnotation(OldKey::class.java)?.let { oldKey ->
                val key = NamingSchemes.LOWER_CASE_DASHED.coerce(name)
                NodeResolver { parent ->
                    val old = parent.node(oldKey.value)
                    if (parent.node(key).virtual() && !old.virtual()) old else parent.node(key)
                }
            }
        }
        .build()

    /**
     * Configures and builds a YAML loader with standardized settings, folding in any
     * serializers registered via [ConfigTypeSerializerRegistry] on top of Configurate's
     * defaults, plus any [ScalarSerializers] declared on [clazz] itself. [clazz] needs no
     * `@ConfigSerializable`; nested classes still do.
     *
     * @param path The NIO Path to the target file.
     * @param clazz The config class being loaded/saved, also read for its `@ScalarSerializers`.
     * @return A configured YamlConfigurationLoader.
     */
    fun create(path: Path, clazz: Class<*>): YamlConfigurationLoader {
        return YamlConfigurationLoader.builder()
            .path(path)
            .nodeStyle(NodeStyle.BLOCK)
            .indent(2)
            .defaultOptions { options ->
                options.shouldCopyDefaults(true)
                    .serializers { builder ->
                        ConfigTypeSerializerRegistry.getAll().forEach { (type, serializer) ->
                            registerErased<Any>(builder, type, serializer)
                        }
                        resolveScalarSerializers(clazz).forEach { (type, serializer) ->
                            registerErased<Any>(builder, type, serializer)
                        }
                        registerErased<Any>(builder, clazz, mappers.asTypeSerializer())
                        builder.registerAnnotatedObjects(mappers)
                    }
            }
            .build()
    }

    /**
     * Uses `registerExact` (not `register`) deliberately: `register` matches by assignability,
     * so a serializer registered under a base interface (e.g. a [com.novaco.luxapi.commons.config.serializer.PolymorphicConfigRegistry]
     * entry) would also match every concrete implementation. That's fatal for a polymorphic
     * serializer specifically, since its own `serialize()` calls `node.set(concreteClass, obj)`
     * to fall through to the default ObjectMapper serialization — with assignable matching, that
     * call re-matches the same serializer instead, recursing until a StackOverflowError.
     */
    @Suppress("UNCHECKED_CAST")
    private fun <T> registerErased(builder: TypeSerializerCollection.Builder, type: Class<*>, serializer: TypeSerializer<*>) {
        builder.registerExact(type as Class<T>, serializer as TypeSerializer<T>)
    }

    private fun resolveScalarSerializers(clazz: Class<*>): List<Pair<Class<*>, TypeSerializer<*>>> {
        val annotation = clazz.getAnnotation(ScalarSerializers::class.java) ?: return emptyList()
        return annotation.value.map { kClass ->
            val serializerClass = kClass.java
            resolveTargetType(serializerClass) to instantiateSerializer(serializerClass)
        }
    }

    /**
     * A [ScalarSerializers] entry must directly implement `TypeSerializer<T>` with a concrete
     * type argument — this doesn't walk further up the hierarchy to find it.
     */
    private fun resolveTargetType(serializerClass: Class<out TypeSerializer<*>>): Class<*> {
        val parameterized = serializerClass.genericInterfaces
            .filterIsInstance<ParameterizedType>()
            .firstOrNull { it.rawType == TypeSerializer::class.java }
            ?: throw ConfigException("${serializerClass.simpleName} must directly implement TypeSerializer<T> with a concrete type argument to be used with @ScalarSerializers")

        return parameterized.actualTypeArguments[0] as? Class<*>
            ?: throw ConfigException("${serializerClass.simpleName}'s TypeSerializer type argument must be a concrete class")
    }

    /** Supports both a Kotlin `object` singleton (via its JVM `INSTANCE` field) and a plain no-arg-constructor class. */
    private fun instantiateSerializer(serializerClass: Class<out TypeSerializer<*>>): TypeSerializer<*> {
        return runCatching { serializerClass.getField("INSTANCE").get(null) as TypeSerializer<*> }
            .getOrElse { serializerClass.getDeclaredConstructor().newInstance() }
    }
}
