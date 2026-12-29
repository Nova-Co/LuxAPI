package com.novaco.luxapi.core.effect

import it.unimi.dsi.fastutil.ints.IntArrayList
import it.unimi.dsi.fastutil.ints.IntList
import net.minecraft.core.component.DataComponents
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.projectile.FireworkRocketEntity
import net.minecraft.world.item.Items
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.FireworkExplosion
import net.minecraft.world.item.component.Fireworks

/**
 * A fluent builder for firework explosion effects, independent of any launched rocket item.
 */
class FireworkBuilder {

    private var shape: FireworkExplosion.Shape = FireworkExplosion.Shape.SMALL_BALL
    private val colors: IntList = IntArrayList()
    private val fadeColors: IntList = IntArrayList()
    private var trail = false
    private var twinkle = false
    private var flightLevel = 1

    /**
     * Sets the shape of the explosion. The default is a small ball.
     */
    fun shape(shape: FireworkExplosion.Shape) = apply { this.shape = shape }

    /**
     * Sets the colors as RGB numbers, such as `0xFF0000` for red, replacing earlier ones.
     */
    fun colors(vararg rgb: Int) = apply { colors.clear(); colors.addAll(rgb.toList()) }

    /**
     * Sets the colors the explosion fades to, as RGB numbers, replacing earlier ones.
     */
    fun fadeColors(vararg rgb: Int) = apply { fadeColors.clear(); fadeColors.addAll(rgb.toList()) }

    /**
     * Sets whether the stars leave a trail.
     */
    fun trail(value: Boolean = true) = apply { this.trail = value }

    /**
     * Sets whether the stars twinkle.
     */
    fun twinkle(value: Boolean = true) = apply { this.twinkle = value }

    /**
     * Sets how far the rocket flies, the same as the amount of gunpowder in a crafted rocket (1 to 3).
     * Each level adds about half a second of flight.
     *
     * @throws IllegalArgumentException if [level] is not between 0 and 255.
     */
    fun flightLevel(level: Int) = apply {
        require(level in 0..255) { "Flight level must be between 0 and 255, but was $level" }
        this.flightLevel = level
    }

    /**
     * Sets the flight level. Despite its name, [ticks] was never a number of ticks.
     */
    @Deprecated("The value is a flight level, not ticks.", ReplaceWith("flightLevel(ticks)"))
    fun flightDuration(ticks: Int) = apply { this.flightLevel = ticks }

    /**
     * Builds the firework rocket ItemStack (data only — use [spawn] to actually launch it).
     */
    fun build(): ItemStack {
        val explosion = FireworkExplosion(shape, colors, fadeColors, trail, twinkle)
        val stack = ItemStack(Items.FIREWORK_ROCKET)
        stack.set(DataComponents.FIREWORKS, Fireworks(flightLevel, listOf(explosion)))
        return stack
    }

    /**
     * Builds and immediately launches the firework at the given position.
     */
    fun spawn(level: ServerLevel, x: Double, y: Double, z: Double) {
        level.addFreshEntity(FireworkRocketEntity(level, x, y, z, build()))
    }
}
