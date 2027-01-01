package com.novaco.luxapi.cobblemon.util

import net.minecraft.world.entity.Entity
import java.util.UUID

/**
 * The entity tags and scoreboard IDs that LuxAPI uses to recognize its own bosses and NPCs.
 */
internal object LuxTags {

    const val BOSS = "lux_is_boss"
    const val WORLD_BOSS = "lux_is_world_boss"
    const val BOSS_ID_PREFIX = "lux_boss_id:"
    const val BOSS_BAR_PREFIX = "lux_boss_bar:"
    const val UNCATCHABLE = "lux_uncatchable"
    const val INTERACT_PREFIX = "lux_interact:"
    const val LOOK_AT_INTERACTOR = "lux_look_at_interactor"

    /**
     * The tags that make a Pokémon a boss.
     */
    val BOSS_TAGS = setOf(BOSS, WORLD_BOSS)

    /**
     * Returns the ID of the damage scoreboard of a boss.
     */
    fun raidScoreboardId(bossUuid: UUID): String = "raid_$bossUuid"
}

/**
 * Whether this entity has one of the [LuxTags.BOSS_TAGS].
 */
internal fun Entity.isLuxBoss(): Boolean = tags.any { it in LuxTags.BOSS_TAGS }
