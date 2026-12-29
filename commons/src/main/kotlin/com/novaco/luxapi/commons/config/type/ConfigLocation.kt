package com.novaco.luxapi.commons.config.type

import com.novaco.luxapi.commons.math.Vector3D
import com.novaco.luxapi.commons.player.Location
import org.spongepowered.configurate.objectmapping.ConfigSerializable

/**
 * A serializable 3D world location — world name, coordinates, and rotation — for config sections
 * like warps, spawn points, or region markers. Flat fields (not a nested [Vector3D]) so it maps
 * cleanly onto YAML without needing Configurate support on [Vector3D] itself.
 */
@ConfigSerializable
class ConfigLocation {

    var worldName: String = "world"
    var x: Double = 0.0
    var y: Double = 0.0
    var z: Double = 0.0
    var yaw: Float = 0f
    var pitch: Float = 0f

    /**
     * Returns the coordinates without the world and the rotation.
     */
    fun toVector3D(): Vector3D = Vector3D(x, y, z)

    /**
     * Converts this to a [Location], for example to teleport a player.
     *
     * [worldName] is copied as it is. Fabric and NeoForge only find a world by its id, such as
     * `minecraft:overworld`. Bukkit also accepts the world's folder name, such as the default `world`.
     */
    fun toLocation(): Location = Location(worldName, x, y, z, yaw, pitch)

    companion object {
        /**
         * Creates a builder that starts at 0, 0, 0 in the world `world`.
         */
        fun builder(): Builder = Builder()

        /**
         * Creates a config section from [location], for example to save where a player stands.
         */
        fun of(location: Location): ConfigLocation = builder()
            .worldName(location.world)
            .position(location.position)
            .yaw(location.yaw)
            .pitch(location.pitch)
            .build()
    }

    /**
     * Builds a [ConfigLocation]. Get one from [ConfigLocation.builder].
     */
    class Builder internal constructor() {
        private val location = ConfigLocation()

        /**
         * Sets the world, in the form described at [toLocation].
         */
        fun worldName(worldName: String): Builder = apply { location.worldName = worldName }

        /**
         * Sets all three coordinates.
         */
        fun position(vector: Vector3D): Builder = apply {
            location.x = vector.x
            location.y = vector.y
            location.z = vector.z
        }

        /**
         * Sets the x coordinate.
         */
        fun x(x: Double): Builder = apply { location.x = x }

        /**
         * Sets the y coordinate.
         */
        fun y(y: Double): Builder = apply { location.y = y }

        /**
         * Sets the z coordinate.
         */
        fun z(z: Double): Builder = apply { location.z = z }

        /**
         * Sets the horizontal rotation in degrees.
         */
        fun yaw(yaw: Float): Builder = apply { location.yaw = yaw }

        /**
         * Sets the vertical rotation in degrees.
         */
        fun pitch(pitch: Float): Builder = apply { location.pitch = pitch }

        /**
         * Returns the location. It is not a copy, so later calls on this builder change it too.
         */
        fun build(): ConfigLocation = location
    }
}
