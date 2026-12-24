package com.novaco.luxapi.commons.player

import com.novaco.luxapi.commons.math.Vector3D

/**
 * A place in a world and the direction to look at.
 *
 * @property world The world id, such as `minecraft:overworld`. Bukkit also accepts the world's folder name.
 * @property yaw The horizontal look direction in degrees.
 * @property pitch The vertical look direction in degrees, from -90 (up) to 90 (down).
 */
data class Location @JvmOverloads constructor(
    val world: String,
    val x: Double,
    val y: Double,
    val z: Double,
    val yaw: Float = 0f,
    val pitch: Float = 0f
) {

    /**
     * The coordinates without the world and look direction.
     */
    val position: Vector3D get() = Vector3D(x, y, z)
}
