package com.novaco.luxapi.cobblemon.boss

import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.battles.model.PokemonBattle
import com.cobblemon.mod.common.api.battles.model.actor.BattleActor
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.reactive.ObservableSubscription
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.novaco.luxapi.cobblemon.boss.aggro.BossAggroManager
import com.novaco.luxapi.cobblemon.boss.aggro.BossDamageListener
import com.novaco.luxapi.cobblemon.boss.event.BossDefeatEvent
import com.novaco.luxapi.cobblemon.boss.event.BossHooks
import com.novaco.luxapi.cobblemon.boss.minion.BossMinionManager
import com.novaco.luxapi.cobblemon.boss.phase.BossPhaseManager
import com.novaco.luxapi.cobblemon.hooks.EventChannel
import com.novaco.luxapi.cobblemon.hooks.subscribeSafely
import com.novaco.luxapi.cobblemon.util.LuxTags
import com.novaco.luxapi.cobblemon.util.isLuxBoss
import com.novaco.luxapi.core.bossbar.BossBarManager
import com.novaco.luxapi.core.scoreboard.ScoreboardManager
import net.minecraft.server.level.ServerPlayer
import java.util.Collections
import java.util.UUID
import java.util.WeakHashMap

/**
 * Follows bosses to their defeat, in a battle or by hits in the overworld.
 * It credits the damage players deal to a boss in battle, detects when the boss has been defeated,
 * executes cleanup logic, and fires relevant events and developer hooks.
 */
object BossDefeatListener {

    private val defeatHooks = EventChannel<BattleDefeat>()

    /**
     * What a callback added through [onBossDefeated] receives.
     */
    private class BattleDefeat(
        val bossEntity: PokemonEntity,
        val players: List<ServerPlayer>,
        val battle: PokemonBattle
    )

    /**
     * A running battle against a boss, with the boss health seen on the last tick.
     */
    private class TrackedBossBattle(
        val battle: PokemonBattle,
        val bossActor: BattleActor,
        val bossPokemon: BattlePokemon,
        val bossEntity: PokemonEntity
    ) {
        var lastHealth: Int = bossPokemon.health
        var fainted: Boolean = false
    }

    /**
     * Boss actor/entity captured at [CobblemonEvents.BATTLE_STARTED_POST] time, keyed by battle ID.
     * `BattlePokemon.entity` (a live-lookup through the `Pokemon` data object) goes stale by the time
     * `BATTLE_VICTORY` posts, since `PokemonBattle.end()` runs synchronously beforehand and detaches
     * the entity from its `Pokemon` data during the heal/recall pass. Snapshotting here, while the
     * entity is still attached, avoids re-deriving it from a reference that's no longer reliable.
     */
    private val trackedBossBattles = mutableMapOf<UUID, TrackedBossBattle>()

    /**
     * Bosses whose defeat has been handled. Cobblemon can report the same boss as fainted again while
     * it dies: ending a battle heals the boss, and a pending faint of that battle then empties its health.
     */
    private val defeatedBosses = Collections.newSetFromMap(WeakHashMap<PokemonEntity, Boolean>())

    /**
     * Registers a custom callback to be executed when players defeat a boss by winning a battle.
     * It is not called for a boss killed in the overworld, which has no battle to report.
     * Use [BossHooks.onBossDefeated] to handle every defeat.
     *
     * @param priority When this listener runs. Higher priorities run first.
     * @param action The lambda to execute, providing the defeated boss, participating players, and the battle context.
     * @return The subscription. Call unsubscribe on it to stop listening.
     */
    @JvmOverloads
    fun onBossDefeated(
        priority: Priority = Priority.NORMAL,
        action: (PokemonEntity, List<ServerPlayer>, PokemonBattle) -> Unit
    ): ObservableSubscription<*> =
        defeatHooks.subscribeSafely(priority) { action(it.bossEntity, it.players, it.battle) }

    /**
     * Initializes the listener by subscribing to Cobblemon's battle and faint events.
     * A boss is defeated when it loses a battle, or when it faints without one.
     * Fainting first runs the phases the boss had not reached yet.
     */
    fun register() {
        CobblemonEvents.BATTLE_STARTED_POST.subscribe { event ->
            val battle = event.battle

            // Entities are still attached to their Pokemon data here, so this lookup is reliable.
            val bossActor = battle.actors.find { actor ->
                actor.pokemonList.any { pkmn -> pkmn.entity?.isLuxBoss() == true }
            } ?: return@subscribe

            val (bossPokemon, bossEntity) = bossActor.pokemonList.firstNotNullOfOrNull { pkmn ->
                pkmn.entity
                    ?.takeIf { it.isLuxBoss() }
                    ?.let { pkmn to it }
            } ?: return@subscribe

            trackedBossBattles[battle.battleId] = TrackedBossBattle(battle, bossActor, bossPokemon, bossEntity)
        }

        CobblemonEvents.BATTLE_VICTORY.subscribe { event ->
            val battle = event.battle
            val winners = event.winners

            val tracked = trackedBossBattles.remove(battle.battleId) ?: return@subscribe

            // Check if the boss was on the losing side
            if (!winners.contains(tracked.bossActor)) {
                try {
                    runBattleDefeatHooks(tracked.bossEntity, playersIn(battle), battle)
                    handleDefeatSequence(tracked.bossEntity)
                } finally {
                    tracked.bossEntity.discard()
                }
            }
        }

        CobblemonEvents.POKEMON_FAINTED.subscribe { event ->
            val bossEntity = event.pokemon.entity ?: return@subscribe
            BossPhaseManager.evaluatePhases(bossEntity, 0f)
            if (!bossEntity.isLuxBoss()) return@subscribe

            val tracked = trackedBossBattles.values.find { it.bossEntity.uuid == bossEntity.uuid }
            if (tracked != null) {
                creditDamage(tracked)
                tracked.fainted = true
            } else {
                handleDefeatSequence(bossEntity)
            }
        }
    }

    /**
     * Completes the defeat of bosses that fainted in a battle which then ended without a winner, and
     * credits the health each boss lost in battle since the last tick to the players fighting it.
     * Must be called on every server tick: Cobblemon heals the boss before it reports the victory.
     */
    internal fun tick() {
        val ended = trackedBossBattles.values.filter { it.battle.ended }
        trackedBossBattles.values.removeAll(ended)
        ended.filter { it.fainted }.forEach { handleDefeatSequence(it.bossEntity) }

        trackedBossBattles.values.forEach(::creditDamage)
    }

    /**
     * Credits the health a boss lost since the last call to the players in its battle.
     * Cobblemon does not report who dealt the damage, so several players share it evenly.
     * Runs on every tick, and when the boss faints, because its battle can be stopped before the next tick.
     */
    private fun creditDamage(tracked: TrackedBossBattle) {
        val health = tracked.bossPokemon.health
        val damage = tracked.lastHealth - health
        tracked.lastHealth = health
        if (damage <= 0) return

        val players = playersIn(tracked.battle)
        players.forEach { player ->
            BossDamageListener.recordDamage(tracked.bossEntity, player, damage.toDouble() / players.size)
        }
    }

    /**
     * Returns the online players taking part in a battle.
     */
    private fun playersIn(battle: PokemonBattle): List<ServerPlayer> =
        battle.actors.filterIsInstance<PlayerBattleActor>().mapNotNull { it.entity }

    /**
     * Runs the callbacks added through [onBossDefeated].
     *
     * @param bossEntity The PokemonEntity of the defeated boss.
     * @param players A list of players who participated in the battle.
     * @param battle The final battle object for context.
     */
    private fun runBattleDefeatHooks(bossEntity: PokemonEntity, players: List<ServerPlayer>, battle: PokemonBattle) {
        defeatHooks.emit(BattleDefeat(bossEntity, players, battle))
    }

    /**
     * Orchestrates the cleanup after a boss is confirmed to be defeated: UI, phases, minions and the final event.
     * Does nothing for a boss that has already been defeated.
     * The entity is left in the world, because a boss killed in the overworld drops its loot while it dies.
     *
     * @param bossEntity The PokemonEntity of the defeated boss.
     */
    private fun handleDefeatSequence(bossEntity: PokemonEntity) {
        if (!defeatedBosses.add(bossEntity)) return

        release(bossEntity)

        // Fire the official API event with damage data
        val topDamagers = BossAggroManager.getTopDamagers(bossEntity)
        BossHooks.triggerDefeat(BossDefeatEvent(bossEntity, topDamagers))
        BossAggroManager.clearAggro(bossEntity.uuid)
    }

    /**
     * Removes what belongs to a boss that is gone: its boss bar, its health tracking, its phases, its raid
     * scoreboard and its minions. The damage ranking stays, because the defeat event still needs it.
     */
    internal fun release(bossEntity: PokemonEntity) {
        // Clean up associated UI and tracking elements
        BossBarManager.unregister(bossEntity.uuid)
        BossHpSynchronizer.unbind(bossEntity.uuid)
        BossPhaseManager.unregister(bossEntity.uuid)

        // Destroy the raid scoreboard
        val server = bossEntity.server
        if (server != null) {
            ScoreboardManager.destroyScoreboard(LuxTags.raidScoreboardId(bossEntity.uuid)) { uuid ->
                server.playerList.getPlayer(uuid)
            }
        }

        // Remove any active minions
        BossMinionManager.clearMinions(bossEntity.uuid)
    }
}