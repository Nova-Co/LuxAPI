package com.novaco.luxapi.commons.config

import org.spongepowered.configurate.ConfigurationNode

/**
 * One change to the shape of a config file, for example a renamed key. Return the steps of a config
 * from [LuxConfig.migrations].
 *
 * @property version The version the file has after this step, 1 or higher and unique in its config.
 * @property description What the step does, for the log.
 * @property apply Changes the content of the file, passed as its root node. Keys are written as in the
 * file, such as `stack-limit`. If it throws, the config does not load and the file stays as it was.
 */
class ConfigMigration(
    val version: Int,
    val description: String,
    val apply: (ConfigurationNode) -> Unit
) {
    init {
        require(version >= 1) { "The version of a config migration must be 1 or higher, but is $version" }
    }
}
