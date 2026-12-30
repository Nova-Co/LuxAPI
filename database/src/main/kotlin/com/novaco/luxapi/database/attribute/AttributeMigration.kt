package com.novaco.luxapi.database.attribute

import com.google.gson.JsonObject

/**
 * One change to the shape of saved data, for example a renamed field. Pass the steps to
 * [Attributes.player] or [Attributes.shared].
 *
 * @property version The version the data has after this step, 1 or higher and unique in its attribute.
 * @property description What the step does, for error messages.
 * @property apply Changes the stored JSON of one value. Runs on the main thread when the value loads.
 * If it throws, the value does not load and the stored data stays as it was.
 */
class AttributeMigration(
    val version: Int,
    val description: String,
    val apply: (JsonObject) -> Unit
) {
    init {
        require(version >= 1) { "The version of an attribute migration must be 1 or higher, but is $version" }
    }
}
