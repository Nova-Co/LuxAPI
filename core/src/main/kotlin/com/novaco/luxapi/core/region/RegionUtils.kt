package com.novaco.luxapi.core.region

import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.phys.Vec3

/**
 * Utility for working with cuboid regions and safe-spot lookups on a [ServerLevel].
 */
object RegionUtils {

    /**
     * Iterates every block position in the axis-aligned cuboid between [from] and [to] (inclusive).
     * Corner order doesn't matter.
     */
    fun blocksBetween(from: BlockPos, to: BlockPos): Iterable<BlockPos> {
        return BlockPos.betweenClosed(from, to)
    }

    /**
     * Checks whether [position] is within [radius] blocks of [center] (straight-line distance).
     */
    fun isWithinRadius(center: Vec3, position: Vec3, radius: Double): Boolean {
        return center.distanceToSqr(position) <= radius * radius
    }

    /**
     * Finds the first position at or above [start] that has two air blocks with solid ground
     * beneath, scanning upward. Returns null if none is found within [maxHeight] blocks.
     *
     * Ground is a block without fluid that a player can stand on across its full width, such as
     * stone, leaves or a slab. Blocks that hurt when stood on, such as magma, still count as ground.
     */
    fun findSafeSpot(level: ServerLevel, start: BlockPos, maxHeight: Int = 16): BlockPos? {
        var pos = start
        repeat(maxHeight) {
            val below = pos.below()
            val groundSolid = isGround(level, below)
            val feetClear = level.isEmptyBlock(pos)
            val headClear = level.isEmptyBlock(pos.above())
            if (groundSolid && feetClear && headClear) return pos
            pos = pos.above()
        }
        return null
    }

    private fun isGround(level: ServerLevel, pos: BlockPos): Boolean {
        val state = level.getBlockState(pos)
        if (!state.fluidState.isEmpty) return false
        val shape = state.getCollisionShape(level, pos)
        if (shape.isEmpty) return false
        val bounds = shape.bounds()
        return bounds.minX <= 0.0 && bounds.maxX >= 1.0 && bounds.minZ <= 0.0 && bounds.maxZ >= 1.0 && bounds.maxY <= 1.0
    }
}
