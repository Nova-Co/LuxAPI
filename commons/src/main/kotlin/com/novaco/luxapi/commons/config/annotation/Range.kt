package com.novaco.luxapi.commons.config.annotation

/**
 * Limits a number field of a config, limits included. A file with a value outside them is refused
 * with a [com.novaco.luxapi.commons.config.exception.ConfigException] that shows the value.
 *
 * A key that is missing in the file keeps its default and is not checked.
 *
 * @property min The lowest value allowed. No limit if left out.
 * @property max The highest value allowed. No limit if left out.
 */
@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.RUNTIME)
annotation class Range(
    val min: Double = Double.NEGATIVE_INFINITY,
    val max: Double = Double.POSITIVE_INFINITY
)
