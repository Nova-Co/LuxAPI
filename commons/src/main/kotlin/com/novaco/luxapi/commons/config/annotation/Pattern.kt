package com.novaco.luxapi.commons.config.annotation

/**
 * Makes a text field of a config match a regular expression from start to end. A file with another
 * value is refused with a [com.novaco.luxapi.commons.config.exception.ConfigException] that shows
 * the value, so do not use this on passwords or tokens.
 *
 * A key that is missing in the file keeps its default and is not checked.
 *
 * @property value The regular expression, for example `[a-z_]+`.
 */
@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.RUNTIME)
annotation class Pattern(val value: String)
