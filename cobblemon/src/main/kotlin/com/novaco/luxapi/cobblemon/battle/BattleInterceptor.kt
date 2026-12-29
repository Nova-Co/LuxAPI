package com.novaco.luxapi.cobblemon.battle

import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.events.battles.BattleEndedEvent
import com.cobblemon.mod.common.api.battles.model.PokemonBattle
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.events.battles.BattleFleeAttemptEvent
import com.cobblemon.mod.common.api.reactive.ObservableSubscription
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon
import com.novaco.luxapi.cobblemon.hooks.subscribeSafely
import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.scheduler.LuxTask
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * A one-shot action tied to a specific Pokemon's health ratio dropping to or below [healthThreshold]
 * during a battle. [isTriggered] ensures it only fires once, same semantics as
 * [com.novaco.luxapi.cobblemon.boss.phase.BossPhase].
 */
data class BattleHealthTrigger(
    val targetUuid: UUID,
    val healthThreshold: Float,
    val action: (PokemonBattle, BattlePokemon) -> Unit,
    var isTriggered: Boolean = false
)

/**
 * Health-threshold triggers and forced battle termination for in-progress Cobblemon battles.
 * Cobblemon has no HP-changed event for in-battle Pokemon, so thresholds are evaluated by polling
 * once per second via LuxAPI's scheduler for the lifetime of each battle that has active triggers.
 */
object BattleInterceptor {

    private val activeTriggers = ConcurrentHashMap<UUID, MutableList<BattleHealthTrigger>>()
    private val pollTasks = ConcurrentHashMap<UUID, LuxTask>()

    /**
     * Registers a one-shot action that fires when [target]'s health ratio drops to or below
     * [threshold] (0.0-1.0) during [battle]. Starts a per-battle poll task on first use.
     * An action may add more triggers. They are checked from the next poll on.
     */
    fun onHealthThreshold(
        battle: PokemonBattle,
        target: BattlePokemon,
        threshold: Float,
        action: (PokemonBattle, BattlePokemon) -> Unit
    ) {
        val triggers = activeTriggers.getOrPut(battle.battleId) { CopyOnWriteArrayList() }
        triggers.add(BattleHealthTrigger(target.originalPokemon.uuid, threshold, action))

        pollTasks.getOrPut(battle.battleId) {
            LuxAPI.getScheduler().runRepeating(20L, 20L) {
                evaluate(battle)
            }
        }
    }

    /** Forcefully ends the battle via Cobblemon's own teardown (fainted/evolution bookkeeping included). */
    fun stopBattle(battle: PokemonBattle) {
        battle.stop()
    }

    /**
     * Registers a listener that runs whenever a player flees a battle. Not cancelable —
     * [BattleFleeAttemptEvent] carries no cancel state, so this is a notification hook
     * only, same shape as [com.novaco.luxapi.cobblemon.apricorn.ApricornManager.onApricornHarvested].
     *
     * @param priority When this listener runs. Higher priorities run first.
     * @param listener Runs once per flee.
     */
    @JvmOverloads
    fun onBattleFlee(
        priority: Priority = Priority.NORMAL,
        listener: (BattleFleeAttemptEvent) -> Unit
    ): ObservableSubscription<BattleFleeAttemptEvent> {
        return CobblemonEvents.BATTLE_FLEE_ATTEMPT.subscribeSafely(priority, listener)
    }

    /**
     * Registers a listener that runs when any battle ends, however it ended.
     *
     * @param priority When this listener runs. Higher priorities run first.
     * @param listener Reads the outcome from the event's result, and the battle's winners and losers.
     */
    @JvmOverloads
    fun onBattleEnded(
        priority: Priority = Priority.NORMAL,
        listener: (BattleEndedEvent) -> Unit
    ): ObservableSubscription<BattleEndedEvent> =
        CobblemonEvents.BATTLE_ENDED.subscribeSafely(priority, listener)

    /** Stops this battle's poll task (if any) and clears its registered triggers. Call on battle end. */
    fun unregister(battle: PokemonBattle) {
        pollTasks.remove(battle.battleId)?.cancel()
        activeTriggers.remove(battle.battleId)
    }

    private fun evaluate(battle: PokemonBattle) {
        val triggers = activeTriggers[battle.battleId] ?: return

        for (activePokemon in battle.activePokemon) {
            val battlePokemon = activePokemon.battlePokemon ?: continue
            val pokemon = battlePokemon.originalPokemon
            val maxHealth = pokemon.maxHealth
            if (maxHealth <= 0) continue
            val ratio = pokemon.currentHealth.toFloat() / maxHealth.toFloat()

            for (trigger in triggers) {
                if (!trigger.isTriggered && trigger.targetUuid == pokemon.uuid && ratio <= trigger.healthThreshold) {
                    trigger.isTriggered = true
                    trigger.action(battle, battlePokemon)
                }
            }
        }
    }
}
