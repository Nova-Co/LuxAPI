package com.novaco.luxapi.core.effect

import net.minecraft.world.entity.Entity

/**
 * Direct per-entity glow outline, independent of scoreboard teams. Use [TeamUtils][com.novaco.luxapi.core.scoreboard.TeamUtils]
 * instead when a specific outline color (rather than the default white) is needed.
 */
object EntityGlowUtils {

    /** Turns the glow outline of [entity] on or off. */
    @Deprecated(
        "Only calls Entity.setGlowingTag. Call it directly.",
        ReplaceWith("entity.setGlowingTag(glowing)")
    )
    fun setGlowing(entity: Entity, glowing: Boolean = true) {
        entity.setGlowingTag(glowing)
    }

    /** Whether [entity] is glowing. */
    @Deprecated(
        "Only calls Entity.isCurrentlyGlowing. Call it directly.",
        ReplaceWith("entity.isCurrentlyGlowing")
    )
    fun isGlowing(entity: Entity): Boolean {
        return entity.isCurrentlyGlowing
    }
}
