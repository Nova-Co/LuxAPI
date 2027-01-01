package com.novaco.luxapi.core.bossbar

import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.scheduler.LuxTask
import net.minecraft.server.level.ServerBossEvent
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.LivingEntity
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * An automated tracking engine for entity-bound Boss Bars.
 * It automatically handles progress updates, player tracking (entering/leaving radius),
 * and boss death/removal cleanup.
 */
object BossBarManager {

    /** Internal data class to track the context of an active boss. */
    private data class TrackedBoss(
        val entity: LivingEntity,
        val bossBar: ServerBossEvent,
        val radius: Double
    )

    private val activeBosses = ConcurrentHashMap<UUID, TrackedBoss>()
    private var tickTask: LuxTask? = null

    /**
     * Registers a LivingEntity to be tracked by the manager. The bar then updates on every server tick.
     * It replaces the bar of an entity with the same UUID.
     *
     * @param entity The boss entity.
     * @param bossBar The ServerBossEvent created via BossBarBuilder.
     * @param radius The tracking radius. Players within this radius will see the boss bar.
     */
    fun register(entity: LivingEntity, bossBar: ServerBossEvent, radius: Double = 50.0) {
        val previous = activeBosses.put(entity.uuid, TrackedBoss(entity, bossBar, radius))
        if (previous != null && previous.bossBar !== bossBar) previous.bossBar.removeAllPlayers()
        startTicking()
    }

    /**
     * Starts the repeating update, unless it is already running.
     */
    @Synchronized
    private fun startTicking() {
        if (tickTask?.isCancelled == false) return
        tickTask = LuxAPI.getScheduler().runRepeating(0L, 1L) { tick() }
    }

    /**
     * Unregisters a boss and cleans up its boss bar for all viewers.
     */
    fun unregister(entityUuid: UUID) {
        val tracked = activeBosses.remove(entityUuid)
        tracked?.bossBar?.removeAllPlayers()
    }

    /**
     * Manually updates the progress of a specific boss bar.
     * Useful for external synchronizers (like Battle Engines) to force an update
     * when the physical entity's health hasn't synchronized yet.
     *
     * @param entityUuid The UUID of the tracked boss entity.
     * @param progress The health percentage to set (0.0f to 1.0f).
     */
    fun updateProgress(entityUuid: UUID, progress: Float) {
        activeBosses[entityUuid]?.bossBar?.progress = progress.coerceIn(0.0f, 1.0f)
    }

    /**
     * Updates the health and the viewers of every registered boss.
     * LuxAPI runs it on every server tick, so you do not need to call it.
     */
    fun tick() {
        if (activeBosses.isEmpty()) return

        val toRemove = mutableListOf<UUID>()

        for ((uuid, tracked) in activeBosses) {
            val entity = tracked.entity
            val bossBar = tracked.bossBar

            // Check if the boss is dead or removed from the world
            if (!entity.isAlive || entity.isRemoved) {
                toRemove.add(uuid)
                continue
            }

            // Update health progress
            val healthPercent = entity.health / entity.maxHealth
            bossBar.progress = healthPercent.coerceIn(0.0f, 1.0f)

            // Manage players in range
            val level = entity.level()
            if (!level.isClientSide) {
                // Find players within the tracking radius
                val searchBox = entity.boundingBox.inflate(tracked.radius)
                val playersInRange = level.getEntitiesOfClass(ServerPlayer::class.java, searchBox)

                // Add new players who entered the radius
                playersInRange.forEach { player ->
                    if (!bossBar.players.contains(player)) {
                        bossBar.addPlayer(player)
                    }
                }

                // Remove players who left the radius
                val currentPlayers = bossBar.players.toList()
                currentPlayers.forEach { player ->
                    if (!playersInRange.contains(player)) {
                        bossBar.removePlayer(player)
                    }
                }
            }
        }

        // Clean up dead/removed bosses
        toRemove.forEach { unregister(it) }
    }
}