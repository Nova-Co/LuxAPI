package com.novaco.luxapi.commons.config.annotation

/**
 * Names the key a config field had before it was renamed. A file that only has the old key still
 * loads, and is saved with the new one.
 */
@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.RUNTIME)
internal annotation class OldKey(val value: String)
