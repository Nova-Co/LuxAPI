package com.novaco.luxapi.commons.config

import com.novaco.luxapi.commons.config.annotation.NotBlank
import com.novaco.luxapi.commons.config.annotation.Pattern
import com.novaco.luxapi.commons.config.annotation.Range
import com.novaco.luxapi.commons.config.exception.ConfigException
import io.leangen.geantyref.GenericTypeReflector
import org.spongepowered.configurate.objectmapping.ObjectMapper
import org.spongepowered.configurate.objectmapping.meta.Constraint
import org.spongepowered.configurate.serialize.SerializationException
import java.lang.reflect.Type

/**
 * Teaches the object mapper of [ConfigLoaders] the rules [Range], [NotBlank] and [Pattern].
 */
internal object ConfigConstraints {

    /**
     * Adds every rule to [builder].
     */
    fun addTo(builder: ObjectMapper.Factory.Builder): ObjectMapper.Factory.Builder = builder
        .addConstraint(Range::class.java) { rule, type ->
            requireField(rule, type, Number::class.java)
            constraint { value ->
                val number = (value as Number).toDouble()
                if (number >= rule.min && number <= rule.max) null else "must be ${describe(rule)}, but is $value"
            }
        }
        .addConstraint(NotBlank::class.java) { rule, type ->
            requireField(rule, type, String::class.java)
            constraint { value -> if ((value as String).isBlank()) "must not be blank, but is '$value'" else null }
        }
        .addConstraint(Pattern::class.java) { rule, type ->
            requireField(rule, type, String::class.java)
            val regex = Regex(rule.value)
            constraint { value -> if (regex.matches(value as String)) null else "must match ${rule.value}, but is '$value'" }
        }

    /**
     * Skips a missing value, because the field keeps its default then. [problem] returns null for a valid value.
     */
    private fun constraint(problem: (Any) -> String?) = Constraint<Any> { value ->
        value?.let(problem)?.let { throw SerializationException(it) }
    }

    private fun requireField(rule: Annotation, type: Type, expected: Class<*>) {
        if (!expected.isAssignableFrom(GenericTypeReflector.erase(GenericTypeReflector.box(type)))) {
            throw ConfigException(
                "@${rule.annotationClass.simpleName} only works on ${expected.simpleName} fields, not on ${type.typeName}"
            )
        }
    }

    private fun describe(rule: Range): String = when {
        rule.min == Double.NEGATIVE_INFINITY -> "at most ${plain(rule.max)}"
        rule.max == Double.POSITIVE_INFINITY -> "at least ${plain(rule.min)}"
        else -> "between ${plain(rule.min)} and ${plain(rule.max)}"
    }

    private fun plain(limit: Double): String = limit.toString().removeSuffix(".0")
}
