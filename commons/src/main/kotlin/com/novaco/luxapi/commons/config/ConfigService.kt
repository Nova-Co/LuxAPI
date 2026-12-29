package com.novaco.luxapi.commons.config

import com.novaco.luxapi.commons.config.annotation.Comment
import com.novaco.luxapi.commons.config.annotation.Config
import com.novaco.luxapi.commons.config.exception.ConfigException
import org.spongepowered.configurate.ConfigurateException
import java.io.File

/**
 * A centralized service for managing the persistence of LuxConfig objects.
 * Utilizes Sponge Configurate for high-performance YAML processing and
 * supports automatic comment injection via annotations.
 */
object ConfigService {

    /**
     * Loads a configuration instance from the filesystem.
     * If the file does not exist, it will be created with default values
     * (or copied from the class's `@Config(resource = ...)` if set).
     *
     * @param clazz The class type extending LuxConfig to be loaded.
     * @param dataFolder The root directory where the config file should reside.
     * @return A fully populated instance of the specified configuration class.
     * @throws IllegalArgumentException If the class is missing the @Config annotation.
     * @throws ConfigException If the file can't be read, parsed, or its default resource copied.
     */
    fun <T : LuxConfig> load(clazz: Class<T>, dataFolder: File): T {
        val annotation = requireConfigAnnotation(clazz)
        val file = File(dataFolder, annotation.path)
        return load(clazz, file, annotation.resource)
    }

    /**
     * Loads [clazz] from exactly [file], ignoring the `path` of its `@Config` annotation.
     */
    internal fun <T : LuxConfig> loadFile(clazz: Class<T>, file: File): T {
        return load(clazz, file, requireConfigAnnotation(clazz).resource)
    }

    /**
     * Loads every `*.yml` file directly inside [directory] as an instance of [clazz],
     * e.g. a folder of per-arena or per-world configs sharing one shape.
     * The `@Config` annotation's `path` is ignored here (each file supplies its own path);
     * `resource` is still honored per class but has no per-file default to copy from.
     *
     * @throws IllegalArgumentException If the class is missing the @Config annotation.
     * @throws ConfigException If any file fails to load or parse.
     */
    fun <T : LuxConfig> loadAll(clazz: Class<T>, directory: File): List<T> {
        requireConfigAnnotation(clazz)
        if (!directory.exists()) directory.mkdirs()

        return directory.listFiles { file -> file.isFile && file.extension.equals("yml", ignoreCase = true) }
            ?.sortedBy { it.name }
            ?.map { load(clazz, it, "") }
            ?: emptyList()
    }

    /**
     * Persists the provided configuration instance to a YAML file.
     * Automatically applies class-level and field-level comments.
     *
     * @param instance The configuration object to save.
     * @param file The destination file on the disk.
     * @throws ConfigException If the file can't be written.
     */
    fun save(instance: Any, file: File) {
        try {
            val classComment = instance::class.java.getAnnotation(Comment::class.java)?.value
            val fieldComments = ConfigComments.of(instance)

            val loader = ConfigLoaders.create(file.toPath(), instance::class.java)
            val options = if (classComment != null) loader.defaultOptions().header(classComment) else loader.defaultOptions()
            val node = loader.createNode(options)

            node.set(instance::class.java, instance)
            loader.save(node)

            if (fieldComments.isNotEmpty()) {
                ConfigComments.insert(file, fieldComments)
            }
        } catch (e: ConfigurateException) {
            throw ConfigException("Failed to save config to ${file.path}", e)
        }
    }

    private fun <T : LuxConfig> load(clazz: Class<T>, file: File, resource: String): T {
        if (!file.parentFile.exists()) file.parentFile.mkdirs()
        if (!file.exists() && resource.isNotBlank()) {
            copyDefaultResource(clazz, resource, file)
        }

        try {
            val loader = ConfigLoaders.create(file.toPath(), clazz)
            val node = loader.load()
            val instance = node.get(clazz) ?: clazz.getDeclaredConstructor().newInstance()

            instance.attach(file)
            save(instance, file)
            return instance
        } catch (e: ConfigurateException) {
            throw ConfigException("Failed to load config from ${file.path}", e)
        }
    }

    private fun requireConfigAnnotation(clazz: Class<*>): Config {
        return clazz.getAnnotation(Config::class.java)
            ?: throw IllegalArgumentException("Class ${clazz.simpleName} must be annotated with @Config.")
    }

    private fun copyDefaultResource(clazz: Class<*>, resource: String, target: File) {
        val input = clazz.getResourceAsStream("/$resource")
            ?: throw ConfigException("Default resource '$resource' not found on classpath for ${clazz.simpleName}")

        input.use { stream ->
            target.outputStream().use { output -> stream.copyTo(output) }
        }
    }
}
