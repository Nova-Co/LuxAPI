package com.novaco.luxapi.cobblemon.boss.aggro

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.minecraft.server.level.ServerPlayer
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Tracks the aggro (threat) of players towards bosses and the damage they dealt.
 * Aggro decides who the boss targets. Damage decides the reward ranking.
 */
object BossAggroManager {

    // Map<BossUUID, Map<PlayerUUID, AggroValue>>
    private val aggroTables = ConcurrentHashMap<UUID, ConcurrentHashMap<UUID, Double>>()
    private val damageTables = ConcurrentHashMap<UUID, ConcurrentHashMap<UUID, Double>>()

    /**
     * Adds a specified amount of aggro for a player towards a boss.
     * Use it for threat that is not damage, such as a taunt. For damage, call [addDamage].
     *
     * @param bossEntity The boss Pokemon entity.
     * @param player The player generating the aggro.
     * @param amount The amount of aggro to add.
     */
    fun addAggro(bossEntity: PokemonEntity, player: ServerPlayer, amount: Double) {
        aggroTables.computeIfAbsent(bossEntity.uuid) { ConcurrentHashMap() }.merge(player.uuid, amount, Double::plus)
    }

    /**
     * Records damage a player dealt to a boss. It counts toward the reward ranking and adds the
     * same amount of aggro.
     *
     * @param bossEntity The boss Pokemon entity.
     * @param player The player who dealt the damage.
     * @param amount The damage dealt.
     */
    fun addDamage(bossEntity: PokemonEntity, player: ServerPlayer, amount: Double) {
        damageTables.computeIfAbsent(bossEntity.uuid) { ConcurrentHashMap() }.merge(player.uuid, amount, Double::plus)
        addAggro(bossEntity, player, amount)
    }

    /**
     * Reduces a player's aggro towards a boss by a specified amount.
     * This can be used for abilities that reduce threat or upon player death.
     * The damage the player dealt, and so their reward rank, does not change.
     *
     * @param bossEntity The boss Pokemon entity.
     * @param player The player whose aggro is to be reduced.
     * @param amount The amount of aggro to reduce.
     */
    fun reduceAggro(bossEntity: PokemonEntity, player: ServerPlayer, amount: Double) {
        aggroTables[bossEntity.uuid]?.computeIfPresent(player.uuid) { _, aggro -> (aggro - amount).coerceAtLeast(0.0) }
    }

    /**
     * Determines and returns the online player with the highest aggro for a specific boss.
     * This player should be the primary target for the boss's attacks.
     *
     * @param bossEntity The boss Pokemon entity.
     * @return The ServerPlayer with the highest aggro, or null if no online player has aggro.
     */
    fun getTopTarget(bossEntity: PokemonEntity): ServerPlayer? {
        val bossTable = aggroTables[bossEntity.uuid] ?: return null
        val server = bossEntity.server ?: return null

        return bossTable.entries
            .map { it.key to it.value }
            .sortedByDescending { it.second }
            .firstNotNullOfOrNull { server.playerList.getPlayer(it.first) }
    }

    /**
     * Retrieves a sorted list of players based on the damage they dealt, from highest to lowest.
     * This can be used for displaying damage meters or for rewards based on the damage ranking.
     *
     * @param bossEntity The boss Pokemon entity.
     * @return A list of pairs, each containing a player's UUID and their total damage, sorted in descending order.
     */
    fun getTopDamagers(bossEntity: PokemonEntity): List<Pair<UUID, Double>> {
        val bossTable = damageTables[bossEntity.uuid] ?: return emptyList()
        return bossTable.entries.map { it.key to it.value }.sortedByDescending { it.second }
    }

    /**
     * Clears all aggro and damage data associated with a specific boss.
     * This should be called when the boss is defeated, despawns, or the encounter resets.
     *
     * @param bossUuid The UUID of the boss whose data should be cleared.
     */
    fun clearAggro(bossUuid: UUID) {
        aggroTables.remove(bossUuid)
        damageTables.remove(bossUuid)
    }
}