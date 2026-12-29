package com.novaco.luxapi.cobblemon.npc.battle

import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.battles.model.BattleEndResult
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.events.battles.BattleEndedEvent
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor
import com.cobblemon.mod.common.entity.npc.NPCBattleActor
import com.novaco.luxapi.cobblemon.battle.BattleInterceptor
import com.novaco.luxapi.commons.LuxAPI
import org.slf4j.LoggerFactory
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Listens for Cobblemon battle termination events and routes them to [NpcBattleCallbacks].
 */
object BattleEventListener {

    private val logger = LoggerFactory.getLogger(BattleEventListener::class.java)
    private val registered = AtomicBoolean(false)

    /**
     * Subscribes to the Cobblemon event bus. Calls after the first one do nothing.
     */
    fun register() {
        if (!registered.compareAndSet(false, true)) return

        CobblemonEvents.BATTLE_ENDED.subscribe(Priority.NORMAL) { event ->
            BattleInterceptor.unregister(event.battle)
            handleBattleEnd(event)
        }
    }

    private fun handleBattleEnd(event: BattleEndedEvent) {
        val battle = event.battle
        val actors = battle.actors.toList()
        val playerActor = actors.filterIsInstance<PlayerBattleActor>().firstOrNull() ?: return
        val npcActor = actors.filterIsInstance<NPCBattleActor>().firstOrNull() ?: return

        val player = playerActor.entity ?: return
        val npc = npcActor.entity

        val result = when {
            event.result == BattleEndResult.FORFEIT && event.forfeitedBy == playerActor -> BattleResult.FLED
            playerActor in battle.winners -> BattleResult.VICTORY
            playerActor in battle.losers -> BattleResult.DEFEAT
            else -> BattleResult.DRAW
        }

        val callback = NpcBattleCallbacks.get(npc.uuid) ?: return
        LuxAPI.getScheduler().run {
            try {
                callback(player, npc, result)
            } catch (e: Exception) {
                logger.error("Battle end callback for NPC {} failed", npc.uuid, e)
            }
        }
    }
}
