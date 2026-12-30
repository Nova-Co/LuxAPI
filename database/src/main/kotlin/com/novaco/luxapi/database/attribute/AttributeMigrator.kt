package com.novaco.luxapi.database.attribute

import com.google.gson.JsonObject
import com.google.gson.JsonParseException

/**
 * Brings the stored JSON of an attribute to the current version, which is kept inside the JSON
 * object. Works in memory, so [Attribute] decides when to save.
 *
 * @throws IllegalArgumentException If two steps have the same version.
 */
internal class AttributeMigrator(migrations: List<AttributeMigration>) {

    private val steps = migrations.sortedBy { it.version }
    private val current = steps.lastOrNull()?.version ?: 0

    init {
        steps.zipWithNext { a, b ->
            require(a.version != b.version) {
                "Two attribute migrations have version ${a.version}: '${a.description}' and '${b.description}'"
            }
        }
    }

    /**
     * Whether the attribute has upgrade steps.
     */
    val hasSteps: Boolean get() = steps.isNotEmpty()

    /**
     * Quickly tells if [json] can have a version, without parsing it.
     */
    fun mayHaveVersion(json: String): Boolean = "\"$VERSION_KEY\"" in json

    /**
     * Removes the version from [root] and runs the steps that are newer, from the lowest version up.
     *
     * @return Whether any step ran.
     * @throws JsonParseException If a step throws, or the version is unknown.
     */
    fun upgrade(root: JsonObject): Boolean {
        val old = removeVersion(root)
        if (old > current) {
            throw JsonParseException("The stored value has version $old, but this version of the mod only knows up to $current")
        }
        val newer = steps.filter { it.version > old }
        newer.forEach { step ->
            try {
                step.apply(root)
            } catch (e: Exception) {
                throw JsonParseException("Attribute migration ${step.version} (${step.description}) failed: ${e.message}", e)
            }
        }
        return newer.isNotEmpty()
    }

    /**
     * Writes the current version into [root].
     */
    fun writeVersion(root: JsonObject) = root.addProperty(VERSION_KEY, current)

    private fun removeVersion(root: JsonObject): Int {
        val version = root.remove(VERSION_KEY) ?: return 0
        return version.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }
            ?.asString?.toIntOrNull()?.takeIf { it >= 0 }
            ?: throw JsonParseException("$VERSION_KEY must be a whole number of 0 or higher, but is $version")
    }

    private companion object {
        const val VERSION_KEY = "luxapi:version"
    }
}
