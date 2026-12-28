package com.novaco.luxapi.cobblemon.boss.minion

import com.cobblemon.mod.common.api.pokemon.PokemonProperties
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.novaco.luxapi.cobblemon.boss.aggro.BossAggroManager
import com.novaco.luxapi.cobblemon.manager.PokemonSpawner
import net.minecraft.server.level.ServerLevel
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.cos
import kotlin.math.sin

/**
 * Manages the lifecycle of minions associated with a boss entity.
 * This includes summoning, target assignment, and cleanup.
 */
object BossMinionManager {

    // Map<BossUUID, List<MinionEntity>>
    private val activeMinions = ConcurrentHashMap<UUID, MutableList<PokemonEntity>>()

    /**
     * Summons a specified number of minions in a circular pattern around a boss, at 0.8 times their normal size.
     *
     * @param bossEntity The central boss entity.
     * @param propertyString A string defining the properties of the minions to be summoned (e.g., "species=zubat level=15").
     * @param amount The number of minions to summon.
     * @param radius The distance from the boss at which to spawn the minions.
     */
    fun summonMinions(bossEntity: PokemonEntity, propertyString: String, amount: Int, radius: Double = 3.0) =
        summonMinions(bossEntity, propertyString, amount, radius, 0.8f)

    /**
     * Summons a specified number of minions in a circular pattern around a boss.
     *
     * @param bossEntity The central boss entity.
     * @param propertyString A string defining the properties of the minions to be summoned (e.g., "species=zubat level=15").
     * @param amount The number of minions to summon.
     * @param radius The distance from the boss at which to spawn the minions.
     * @param scale The size of the minions. 1 is their normal size.
     * @throws IllegalArgumentException if [scale] is not a finite number above zero.
     */
    fun summonMinions(bossEntity: PokemonEntity, propertyString: String, amount: Int, radius: Double = 3.0, scale: Float) {
        require(scale.isFinite() && scale > 0f) { "scale must be a finite number above zero, but was $scale" }
        val level = bossEntity.level() as? ServerLevel ?: return
        val bossUuid = bossEntity.uuid

        val minionList = activeMinions.getOrPut(bossUuid) { mutableListOf() }
        val angleStep = (2 * Math.PI) / amount
        val baseProperties = PokemonProperties.parse(propertyString)

        for (i in 0 until amount) {
            val angle = i * angleStep
            val spawnX = bossEntity.x + (cos(angle) * radius)
            val spawnY = bossEntity.y
            val spawnZ = bossEntity.z + (sin(angle) * radius)

            // Parse Pokemon properties (e.g., "species=zubat level=15")
            val pokemon = baseProperties.create()
            val minionEntity = PokemonEntity(level, pokemon)

            minionEntity.setPos(spawnX, spawnY, spawnZ)

            // Add identifying tags for AI and cleanup
            minionEntity.addTag("lux_is_minion")
            minionEntity.addTag("lux_boss_owner:$bossUuid")

            minionEntity.pokemon.scaleModifier = scale

            if (PokemonSpawner.addToWorld(level, minionEntity)) {
                minionList.add(minionEntity)
            }
        }
    }

    /**
     * Directs all active minions of a specific boss to attack the player with the highest aggro.
     *
     * @param bossEntity The boss whose minions need their targets updated.
     */
    fun updateMinionTargets(bossEntity: PokemonEntity) {
        val bossUuid = bossEntity.uuid
        val minions = activeMinions[bossUuid] ?: return

        // Fetch the player who dealt the most damage
        val topTarget = BossAggroManager.getTopTarget(bossEntity) ?: return

        minions.forEach { minion ->
            if (minion.isAlive) {
                // Set the Vanilla Minecraft target to force the entity to pathfind towards the player
                minion.target = topTarget
            }
        }
    }

    /**
     * Removes and despawns all minions associated with a given boss UUID.
     * This is typically called when a boss is defeated or the encounter resets.
     *
     * @param bossUuid The UUID of the boss whose minions should be cleared.
     */
    fun clearMinions(bossUuid: UUID) {
        val minions = activeMinions.remove(bossUuid) ?: return
        minions.forEach { minion ->
            if (minion.isAlive) {
                minion.discard()
            }
        }
    }

    /**
     * Removes a single minion from the tracking list.
     * This is typically called when a minion is defeated individually.
     *
     * @param bossUuid The UUID of the owner boss.
     * @param minionEntity The specific minion entity to remove.
     */
    fun removeMinionFromTracking(bossUuid: UUID, minionEntity: PokemonEntity) {
        activeMinions[bossUuid]?.remove(minionEntity)
    }
}