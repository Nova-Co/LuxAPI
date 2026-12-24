package com.novaco.luxapi.fabric

import com.novaco.luxapi.cobblemon.LuxCobblemon
import com.novaco.luxapi.cobblemon.boss.aggro.BossDamageListener
import com.novaco.luxapi.cobblemon.evolution.EvolutionHookManager
import com.novaco.luxapi.cobblemon.npc.event.NPCInteractionListener
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents
import net.fabricmc.fabric.api.event.player.UseEntityCallback
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionResult

/**
 * Connects the `cobblemon` module to Fabric. Kept apart from [LuxFabricInitializer] so that
 * servers without Cobblemon never load a Cobblemon class.
 */
internal object FabricCobblemonSupport {

    /**
     * Starts the `cobblemon` module and listens for the events it needs. Call it only when both
     * Cobblemon and the module are present.
     */
    fun register() {
        LuxCobblemon.init()
        EvolutionHookManager.initialize()

        UseEntityCallback.EVENT.register { player, world, _, target, _ ->
            if (!world.isClientSide && player is ServerPlayer && NPCInteractionListener.onInteract(player, target)) {
                InteractionResult.SUCCESS
            } else {
                InteractionResult.PASS
            }
        }

        ServerLivingEntityEvents.ALLOW_DAMAGE.register { entity, source, amount ->
            BossDamageListener.processDamage(entity, source.directEntity, amount)
            true
        }
    }
}
