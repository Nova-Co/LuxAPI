package com.novaco.luxapi.commons.config

import java.io.File
import java.lang.reflect.Field
import java.lang.reflect.Modifier

/**
 * The base blueprint for all configuration objects within the LuxAPI framework.
 * Provides essential lifecycle methods such as saving and reloading.
 *
 */
abstract class LuxConfig {

    /**
     * Stores the reference to the physical file on the disk.
     * Marked as @Transient to prevent it from being serialized into the config itself.
     */
    @Transient
    private var configFile: File? = null

    /**
     * Initializes the configuration with a specific file reference.
     *
     * @param file The file location where this configuration is stored.
     */
    @Deprecated("Load the config with ConfigService.load instead, which sets the file")
    fun init(file: File) = attach(file)

    /**
     * Makes [file] the one [save] and [reload] use.
     */
    internal fun attach(file: File) {
        this.configFile = file
    }

    /**
     * Commits the current state of the object variables to the physical file.
     * This method triggers the ConfigService to perform a write operation.
     *
     * @throws IllegalStateException If this instance was not loaded through [ConfigService].
     */
    fun save() {
        ConfigService.save(this, requireFile())
    }

    /**
     * Synchronizes the current object state with the data stored in the file.
     * It updates the fields of THIS instance automatically.
     * The file is always the one this instance was loaded from, also for nested
     * paths and for instances from [ConfigService.loadAll].
     *
     * Skips any field marked `@Transient` (or JVM `transient`) instead of the
     * `configFile` field alone, so a subclass can declare a non-persisted or
     * computed field without it being silently overwritten by `null`/default
     * on every reload. Fields of a companion object are skipped too.
     *
     * Walks the full class hierarchy up to (not including) LuxConfig, so fields
     * declared on an intermediate abstract superclass are synced too, not just
     * the leaf subclass's own fields.
     *
     * @throws IllegalStateException If this instance was not loaded through [ConfigService].
     */
    fun reload() {
        val freshInstance = ConfigService.loadFile(this::class.java, requireFile())

        fieldsUpTo(this::class.java, LuxConfig::class.java).forEach { field ->
            val isSkipped = Modifier.isStatic(field.modifiers) || Modifier.isTransient(field.modifiers) ||
                field.isAnnotationPresent(Transient::class.java)
            if (!isSkipped) {
                field.isAccessible = true
                val freshValue = field.get(freshInstance)
                field.set(this, freshValue)
            }
        }
    }

    private fun requireFile(): File = checkNotNull(configFile) {
        "${this::class.java.simpleName} has no file. Load it with ConfigService.load"
    }

    private fun fieldsUpTo(start: Class<*>, stop: Class<*>): List<Field> {
        val fields = mutableListOf<Field>()
        var current: Class<*>? = start
        while (current != null && current != stop) {
            fields += current.declaredFields
            current = current.superclass
        }
        return fields
    }
}