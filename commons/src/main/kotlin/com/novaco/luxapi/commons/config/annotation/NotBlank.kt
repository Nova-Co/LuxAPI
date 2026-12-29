package com.novaco.luxapi.commons.config.annotation

/**
 * Refuses a config file where this text field is empty or only has spaces, with a
 * [com.novaco.luxapi.commons.config.exception.ConfigException].
 *
 * A key that is missing in the file keeps its default and is not checked.
 */
@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.RUNTIME)
annotation class NotBlank
