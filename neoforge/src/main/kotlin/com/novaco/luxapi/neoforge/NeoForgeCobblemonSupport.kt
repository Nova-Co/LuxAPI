package com.novaco.luxapi.neoforge

import com.novaco.luxapi.cobblemon.LuxCobblemon
import com.novaco.luxapi.cobblemon.boss.aggro.BossDamageListener
import com.novaco.luxapi.cobblemon.evolution.EvolutionHookManager
import com.novaco.luxapi.cobblemon.npc.event.NPCInteractionListener
import net.minecraft.server.level.ServerPlayer
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent

/**
 * Connects the `cobblemon` module to NeoForge. Kept apart from [LuxNeoForgeInitializer] so that
 * servers without Cobblemon never load a Cobblemon class.
 */
internal object NeoForgeCobblemonSupport {

    /**
     * Starts the `cobblemon` module and listens for the events it needs. Call it only when both
     * Cobblemon and the module are present.
     */
    fun register() {
        LuxCobblemon.init()
        EvolutionHookManager.initialize()
        NeoForge.EVENT_BUS.register(this)
    }

    @SubscribeEvent
    fun onEntityDamaged(event: LivingDamageEvent.Post) {
        BossDamageListener.processDamage(event.entity, event.source.directEntity, event.newDamage)
    }

    @SubscribeEvent
    fun onEntityInteract(event: PlayerInteractEvent.EntityInteract) {
        val player = event.entity as? ServerPlayer ?: return
        if (NPCInteractionListener.onInteract(player, event.target)) {
            event.isCanceled = true
        }
    }
}
