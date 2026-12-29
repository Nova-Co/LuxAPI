package com.novaco.luxapi.cobblemon.npc.manager

import com.cobblemon.mod.common.entity.npc.NPCEntity
import net.minecraft.server.level.ServerPlayer
import java.util.concurrent.ConcurrentHashMap

/**
 * Holds what happens when a player clicks an NPC, by interaction id.
 *
 * An NPC runs the handler whose id is in its tag `lux_interact:<id>`. The tag is saved with the NPC, but
 * the handlers are not. For an NPC that must work after a restart, add the tag to it yourself and
 * register the handler under the same id every time the server starts.
 */
object InteractionRegistry {

    private val interactions = ConcurrentHashMap<String, (ServerPlayer, NPCEntity) -> Unit>()

    /**
     * Registers what happens when a player clicks an NPC with [interactId], replacing an earlier handler.
     *
     * @param interactId The id from the tag of the NPC, without `lux_interact:`.
     * @param action Runs with the player and the NPC.
     */
    fun register(interactId: String, action: (ServerPlayer, NPCEntity) -> Unit) {
        interactions[interactId] = action
    }

    /**
     * Returns the handler registered under [interactId], or null if there is none.
     */
    fun get(interactId: String): ((ServerPlayer, NPCEntity) -> Unit)? {
        return interactions[interactId]
    }

    /**
     * Removes every handler, including the ones set with `NPCBuilder.onInteract`.
     */
    fun clear() {
        interactions.clear()
    }
}