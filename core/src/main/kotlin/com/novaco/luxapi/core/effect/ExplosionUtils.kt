package com.novaco.luxapi.core.effect

import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.Level
import net.minecraft.world.level.SimpleExplosionDamageCalculator
import net.minecraft.world.phys.Vec3
import java.util.Optional

/**
 * Utility for triggering explosions with explicit control over terrain and entity damage.
 */
object ExplosionUtils {

    /**
     * Triggers an explosion at [position] that damages and knocks back nearby entities.
     * [affectsBlocks] controls whether terrain is destroyed.
     */
    fun explode(level: ServerLevel, position: Vec3, power: Float, affectsBlocks: Boolean = false) {
        val interaction = if (affectsBlocks) Level.ExplosionInteraction.BLOCK else Level.ExplosionInteraction.NONE
        level.explode(null, position.x, position.y, position.z, power, interaction)
    }

    /**
     * Triggers an explosion at [position]. [affectsBlocks] controls whether terrain is destroyed.
     * With [damagesEntities] set to false, entities are only knocked back, which is safe for
     * arenas and effects.
     */
    fun explode(level: ServerLevel, position: Vec3, power: Float, affectsBlocks: Boolean = false, damagesEntities: Boolean) {
        if (damagesEntities) return explode(level, position, power, affectsBlocks)

        val interaction = if (affectsBlocks) Level.ExplosionInteraction.BLOCK else Level.ExplosionInteraction.NONE
        val calculator = SimpleExplosionDamageCalculator(affectsBlocks, false, Optional.empty(), Optional.empty())
        level.explode(null, null, calculator, position, power, false, interaction)
    }
}
