package com.novaco.luxapi.cobblemon.boss.reward

import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.reactive.ObservableSubscription
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.novaco.luxapi.cobblemon.boss.aggro.BossAggroManager
import com.novaco.luxapi.cobblemon.boss.event.BossHooks
import com.novaco.luxapi.cobblemon.hooks.EventChannel
import com.novaco.luxapi.cobblemon.hooks.subscribeSafely
import com.novaco.luxapi.cobblemon.util.LuxTags
import net.minecraft.server.level.ServerPlayer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Manages the registration and execution of boss reward pools.
 */
object BossRewardManager {

    private val rewardPools = mutableMapOf<String, BossRewardPool>()
    private val interceptors = EventChannel<RewardDistributionEvent>()
    private val registered = AtomicBoolean()

    /**
     * Fired before a reward pool's grants are resolved, whether triggered automatically
     * on boss defeat or via a manual [distributeTo]/[distributeRaidRewards] call.
     * Set [RewardDistributionEvent.isCanceled] to true to skip the grant for this call.
     *
     * @property poolId The reward pool being resolved.
     * @property bossEntity The boss entity involved, if known (null for [distributeTo]).
     * @property players The players eligible to receive rewards from this call.
     */
    class RewardDistributionEvent(
        val poolId: String,
        val bossEntity: PokemonEntity?,
        val players: List<ServerPlayer>
    ) {
        /** Whether the grant is skipped for this call. */
        var isCanceled: Boolean = false

        /** Old name of [isCanceled]. */
        @Deprecated("Renamed to isCanceled.", ReplaceWith("isCanceled"))
        var cancelled: Boolean
            get() = isCanceled
            set(value) {
                isCanceled = value
            }
    }

    /**
     * Opens a DSL builder to create and register a reward pool for a specific boss ID.
     *
     * @param bossId The unique identifier of the boss (matches "lux_boss_id" tag).
     * @param block The configuration block.
     */
    fun createPool(bossId: String, block: LuxBossRewardBuilder.() -> Unit) {
        val builder = LuxBossRewardBuilder(bossId)
        builder.block()
        rewardPools[bossId] = builder.build()
    }

    /**
     * Registers a listener invoked before rewards are granted for any pool, on both the
     * automatic defeat path and manual distribution calls.
     * A listener that throws is logged and does not stop the reward.
     *
     * @param priority When this listener runs. Higher priorities run first.
     * @param action The code block to execute with the [RewardDistributionEvent].
     * @return The subscription. Call unsubscribe on it to stop listening.
     */
    @JvmOverloads
    fun onBeforeRewardDistributed(
        priority: Priority = Priority.NORMAL,
        action: (RewardDistributionEvent) -> Unit
    ): ObservableSubscription<RewardDistributionEvent> = interceptors.subscribeSafely(priority, action)

    /**
     * Resolves and grants a single player's participation reward for the given pool.
     * Rank-based (exact/range) rewards are not evaluated here since no boss/damage
     * context is available — use [distributeRaidRewards] for tiered payouts.
     *
     * @param player The player to grant the reward to.
     * @param poolId The reward pool to resolve against.
     */
    fun distributeTo(player: ServerPlayer, poolId: String) {
        val pool = rewardPools[poolId] ?: return

        val event = RewardDistributionEvent(poolId, null, listOf(player))
        interceptors.emit(event)
        if (event.isCanceled) return

        pool.participationReward?.invoke(player)
    }

    /**
     * Resolves and distributes tiered/participation rewards to all eligible raid
     * participants for the given boss, based on the current damage-aggro standings.
     * The standings are cleared once the defeat hooks have run, so after a defeat call this
     * from inside [BossHooks.onBossDefeated].
     *
     * @param bossEntity The boss entity whose damage standings should be used.
     * @param poolId The reward pool to resolve against.
     */
    fun distributeRaidRewards(bossEntity: PokemonEntity, poolId: String) {
        val pool = rewardPools[poolId] ?: return
        val topDamagers = BossAggroManager.getTopDamagers(bossEntity)

        val server = bossEntity.server
        val players = if (server != null) {
            topDamagers.mapNotNull { (uuid, _) -> server.playerList.getPlayer(uuid) }
        } else {
            emptyList()
        }

        val event = RewardDistributionEvent(poolId, bossEntity, players)
        interceptors.emit(event)
        if (event.isCanceled) return

        pool.distribute(bossEntity, topDamagers)
    }

    /**
     * Initializes the manager by subscribing to the Boss Defeat Hook.
     * This should be called during the plugin/mod initialization phase. Calling it again does nothing.
     */
    fun register() {
        if (!registered.compareAndSet(false, true)) return

        BossHooks.onBossDefeated { event ->
            val bossEntity = event.bossEntity

            // Extract the boss ID from the tags
            val bossIdTag = bossEntity.tags.find { it.startsWith(LuxTags.BOSS_ID_PREFIX) }
            val bossId = bossIdTag?.substringAfter(LuxTags.BOSS_ID_PREFIX) ?: return@onBossDefeated

            // Only auto-resolve pools that opted into automatic distribution.
            val pool = rewardPools[bossId] ?: return@onBossDefeated
            if (!pool.autoDistribute) return@onBossDefeated

            distributeRaidRewards(bossEntity, bossId)
        }
    }
}
