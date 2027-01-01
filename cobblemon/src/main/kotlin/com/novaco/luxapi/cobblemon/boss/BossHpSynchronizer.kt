package com.novaco.luxapi.cobblemon.boss

import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.novaco.luxapi.cobblemon.boss.aggro.BossAggroManager
import com.novaco.luxapi.cobblemon.boss.phase.BossPhaseManager
import com.novaco.luxapi.cobblemon.util.LuxTags
import com.novaco.luxapi.cobblemon.util.isLuxBoss
import com.novaco.luxapi.core.bossbar.BossBarManager
import com.novaco.luxapi.core.bossbar.buildBossBar
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.BossEvent
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.ceil

/**
 * Keeps one health value for a boss. Cobblemon stores the health used in battles apart from the health of the
 * entity, and damage dealt outside a battle only reaches the entity. This object passes that damage on to the
 * Pokemon, then shows the result on the entity and the boss bar and runs the phases.
 */
object BossHpSynchronizer {

    /**
     * A followed boss. [exactHealth] is its battle health with the fraction that Cobblemon cannot store.
     * The other values are those of the last update, to tell damage from other changes.
     */
    private class TrackedBoss(val entity: PokemonEntity) {
        var exactHealth: Double = entity.pokemon.currentHealth.toDouble()
        var battleHealth: Int = entity.pokemon.currentHealth
        var entityHealth: Float = entity.health
        var entityMaxHealth: Float = entity.maxHealth
    }

    private val trackedBosses = ConcurrentHashMap<UUID, TrackedBoss>()
    private val registered = AtomicBoolean()

    /**
     * Follows bosses again when their chunk is loaded or they enter another world, because both create a new
     * entity. A boss bar also returns, even after a restart. Calling it again does nothing.
     */
    internal fun register() {
        if (!registered.compareAndSet(false, true)) return

        CobblemonEvents.POKEMON_ENTITY_LOAD.subscribe { event ->
            val entity = event.pokemonEntity
            if (entity.level() !is ServerLevel || trackedBosses[entity.uuid]?.entity === entity) return@subscribe
            if (!entity.isLuxBoss() && !BossPhaseManager.hasPhases(entity.uuid)) return@subscribe

            entity.tags.firstOrNull { it.startsWith(LuxTags.BOSS_BAR_PREFIX) }
                ?.let { showBossBar(entity, it.removePrefix(LuxTags.BOSS_BAR_PREFIX)) }
            bindToBossBar(entity)
        }
    }

    /**
     * Shows a boss bar with the given title to the players near the boss.
     */
    internal fun showBossBar(bossEntity: PokemonEntity, title: String) {
        val bossBar = buildBossBar(title) {
            color(BossEvent.BossBarColor.RED)
            overlay(BossEvent.BossBarOverlay.NOTCHED_10)
            darkenScreen(true)
            playBossMusic(true)
        }
        BossBarManager.register(bossEntity, bossBar, radius = 50.0)
    }

    /**
     * Starts following a boss on every server tick: its health, its phases and, if it has one, its boss bar.
     * `WildPokemonBuilder` calls it for every boss and for every Pokemon with phases.
     *
     * @param bossEntity The boss Pokemon entity to be tracked.
     */
    fun bindToBossBar(bossEntity: PokemonEntity) {
        trackedBosses[bossEntity.uuid] = TrackedBoss(bossEntity)
    }

    /**
     * Stops tracking a boss entity, effectively unlinking it from the health synchronization process.
     *
     * @param uuid The UUID of the boss entity to unbind.
     */
    fun unbind(uuid: UUID) {
        trackedBosses.remove(uuid)
    }

    /**
     * Updates every followed boss. LuxAPI runs it on every server tick, so you do not need to call it.
     * A boss that died is forgotten together with its phases. One that despawned also loses its boss bar, raid
     * scoreboard, minions and damage ranking. One that was unloaded keeps them until it is loaded again or the
     * server restarts.
     */
    fun tick() {
        for ((uuid, tracked) in trackedBosses) {
            val entity = tracked.entity
            if (entity.isAlive && !entity.isRemoved) {
                syncHealth(entity)
            } else if (trackedBosses.remove(uuid, tracked)) {
                when (entity.removalReason?.shouldDestroy()) {
                    null -> BossPhaseManager.unregister(uuid)
                    true -> {
                        BossDefeatListener.release(entity)
                        BossAggroManager.clearAggro(uuid)
                    }
                    false -> Unit
                }
            }
        }
    }

    /**
     * Updates one boss now. Damage it took outside a battle since the last update lowers the health it has in
     * battles. During a battle, only the battle changes its health. Then the entity health, the boss bar and
     * the phases follow.
     *
     * @param bossEntity The boss Pokemon entity to synchronize.
     */
    fun syncHealth(bossEntity: PokemonEntity) {
        val pokemon = bossEntity.pokemon
        val tracked = trackedBosses[bossEntity.uuid]?.takeIf { it.entity === bossEntity } ?: TrackedBoss(bossEntity)

        if (pokemon.currentHealth != tracked.battleHealth) {
            tracked.exactHealth = pokemon.currentHealth.toDouble()
        } else if (bossEntity.battleId == null && bossEntity.maxHealth == tracked.entityMaxHealth) {
            takeOverworldDamage(tracked)
        }

        val progress = (tracked.exactHealth / pokemon.maxHealth).coerceIn(0.0, 1.0).toFloat()
        bossEntity.health = bossEntity.maxHealth * progress

        tracked.battleHealth = pokemon.currentHealth
        tracked.entityHealth = bossEntity.health
        tracked.entityMaxHealth = bossEntity.maxHealth

        BossBarManager.updateProgress(bossEntity.uuid, progress)
        BossPhaseManager.evaluatePhases(bossEntity, progress)
    }

    /**
     * Lowers the battle health by the share of health the entity lost since the last update. The Pokemon keeps
     * at least 1, because Cobblemon itself knocks it out when the entity dies.
     */
    private fun takeOverworldDamage(tracked: TrackedBoss) {
        val lost = tracked.entityHealth - tracked.entity.health
        if (lost <= 0f) return

        val pokemon = tracked.entity.pokemon
        tracked.exactHealth -= lost.toDouble() / tracked.entityMaxHealth * pokemon.maxHealth
        pokemon.currentHealth = ceil(tracked.exactHealth).toInt().coerceAtLeast(1).coerceAtMost(pokemon.currentHealth)
    }
}
