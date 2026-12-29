package com.novaco.luxapi.commons.config

import com.novaco.luxapi.commons.config.exception.ConfigException
import org.slf4j.LoggerFactory
import java.io.File
import java.lang.reflect.Field
import java.lang.reflect.Modifier
import java.util.concurrent.CopyOnWriteArrayList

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

    @Transient
    private val reloadCallbacks = CopyOnWriteArrayList<() -> Unit>()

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
     * If the file cannot be loaded, every field keeps its old value. Runs the [onReload] callbacks at the end.
     *
     * @throws IllegalStateException If this instance was not loaded through [ConfigService].
     * @throws ConfigException If the file cannot be loaded, for the reasons listed at [ConfigService.load].
     *   Use [tryReload] to only log it.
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
        reloadCallbacks.forEach(::runCallback)
    }

    /**
     * Reloads like [reload], but logs a file that cannot be loaded instead of throwing. Use it for a reload
     * command, so a typo in the file does not break a running server.
     *
     * @return `false` if the file could not be loaded. Every field then keeps its old value.
     * @throws IllegalStateException If this instance was not loaded through [ConfigService].
     */
    fun tryReload(): Boolean {
        val file = requireFile()
        return try {
            reload()
            true
        } catch (e: Exception) {
            logger.error("Could not reload config {}, the old values stay", file.path, e)
            false
        }
    }

    /**
     * Runs [action] after every successful [reload] or [tryReload] of this instance, when the new values are
     * in place. It runs on the thread that reloads. An exception from [action] is logged, and the callbacks
     * after it still run.
     */
    fun onReload(action: () -> Unit) {
        reloadCallbacks += action
    }

    /**
     * Override this to check rules that `@Range`, `@NotBlank` and `@Pattern` cannot, such as two fields that
     * depend on each other. Runs on every load, after the fields are filled. Throw to refuse the file, for
     * example with [require]: the message becomes part of the [ConfigException].
     */
    protected open fun validate() {
    }

    /**
     * Override this to change files written by older versions of your mod. Each step runs once per file, from
     * the lowest version up, and the file remembers its version in the key `config-version`. A file without
     * that key has version 0. Never change or remove a step you have released, add a new one.
     *
     * Called on every load and save, also before the fields are filled, so always return the same steps.
     */
    protected open fun migrations(): List<ConfigMigration> = emptyList()

    /**
     * Lets [ConfigService] call [validate].
     */
    internal fun runValidation() = validate()

    /**
     * Lets [ConfigMigrator] read [migrations].
     *
     * @throws ConfigException If two steps have the same version.
     */
    internal fun migrationSteps(): List<ConfigMigration> {
        val steps = migrations()
        if (steps.distinctBy { it.version }.size != steps.size) {
            throw ConfigException("${this::class.java.simpleName} has two migrations with the same version")
        }
        return steps
    }

    private fun runCallback(action: () -> Unit) {
        try {
            action()
        } catch (e: Exception) {
            logger.error("A reload callback of {} failed", this::class.java.simpleName, e)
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

    private companion object {
        val logger = LoggerFactory.getLogger(LuxConfig::class.java)
    }
}