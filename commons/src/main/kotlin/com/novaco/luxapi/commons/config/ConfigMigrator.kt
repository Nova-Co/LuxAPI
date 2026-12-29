package com.novaco.luxapi.commons.config

import com.novaco.luxapi.commons.config.exception.ConfigException
import org.slf4j.LoggerFactory
import org.spongepowered.configurate.ConfigurationNode
import java.io.File

/**
 * Brings the content of a config file to the current version of its class. Works in memory, so
 * [ConfigService] decides when the file itself changes.
 */
internal object ConfigMigrator {

    private const val VERSION_KEY = "config-version"
    private val logger = LoggerFactory.getLogger(ConfigMigrator::class.java)

    /**
     * Runs the steps of [config] that are newer than [root], the content of [file], from the lowest version up.
     *
     * @return The version the file had, or null if nothing had to change.
     * @throws ConfigException If a step throws, or the version of the file is unknown to [config].
     */
    fun migrate(config: LuxConfig, root: ConfigurationNode, file: File): Int? {
        val steps = config.migrationSteps().sortedBy { it.version }
        if (steps.isEmpty() || root.empty()) return null

        val current = steps.last().version
        val old = readVersion(root, file)
        if (old > current) {
            throw ConfigException("Config ${file.path} has version $old, but this version of the mod only knows up to $current")
        }
        if (old == current) return null

        steps.filter { it.version > old }.forEach { step ->
            try {
                step.apply(root)
            } catch (e: Exception) {
                throw ConfigException("Migration ${step.version} (${step.description}) failed for config ${file.path}: ${e.message}", e)
            }
        }
        root.node(VERSION_KEY).set(current)
        logger.info("Migrated config {} from version {} to {}", file.path, old, current)
        return old
    }

    /**
     * Writes the current version of [config] into [root]. A class without migrations has none.
     */
    fun writeVersion(config: LuxConfig, root: ConfigurationNode) {
        config.migrationSteps().maxOfOrNull { it.version }?.let { root.node(VERSION_KEY).set(it) }
    }

    /**
     * Copies [file] to a new file beside it, such as `config.yml.v0.bak`, and never replaces an older backup.
     */
    fun backUp(file: File, version: Int) {
        val backup = generateSequence(1) { it + 1 }
            .map { number -> File("${file.path}.v$version${if (number == 1) "" else "-$number"}.bak") }
            .first { !it.exists() }
        file.copyTo(backup)
    }

    private fun readVersion(root: ConfigurationNode, file: File): Int {
        val node = root.node(VERSION_KEY)
        if (node.virtual()) return 0
        return (node.raw() as? Int)?.takeIf { it >= 0 }
            ?: throw ConfigException("$VERSION_KEY in ${file.path} must be a whole number of 0 or higher, but is '${node.raw()}'")
    }
}
