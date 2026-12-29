package com.novaco.luxapi.cobblemon.npc

import com.cobblemon.mod.common.api.npc.NPCClass
import com.cobblemon.mod.common.api.npc.configuration.NPCBattleConfiguration
import net.minecraft.nbt.CompoundTag

/**
 * Copies this class so that changes to the copy do not reach the registered class.
 * The interaction and party provider are the same objects as in the original: replace them, do not modify them.
 */
internal fun NPCClass.separateCopy(): NPCClass {
    val clone = NPCClass()
    clone.id = id
    clone.resourceIdentifier = resourceIdentifier
    clone.names = names.toMutableList()
    clone.aspects = aspects.toMutableSet()
    clone.hitbox = hitbox
    clone.modelScale = modelScale
    clone.battleConfiguration = battleConfiguration.separateCopy()
    clone.interaction = interaction
    clone.canDespawn = canDespawn
    clone.variations = variations.toMutableMap()
    clone.config = config.toMutableList()
    clone.variables = variables.toMutableMap()
    clone.party = party
    clone.skill = skill
    clone.autoHealParty = autoHealParty
    clone.randomizePartyOrder = randomizePartyOrder
    clone.battleTheme = battleTheme
    clone.behaviours = behaviours.toMutableList()
    clone.isMovable = isMovable
    clone.isInvulnerable = isInvulnerable
    clone.isLeashable = isLeashable
    clone.allowProjectileHits = allowProjectileHits
    clone.hideNameTag = hideNameTag
    return clone
}

/**
 * Returns a separate configuration with the same values.
 */
internal fun NPCBattleConfiguration.separateCopy(): NPCBattleConfiguration {
    val values = CompoundTag()
    saveToNBT(values)
    return NPCBattleConfiguration().also { it.loadFromNBT(values) }
}
