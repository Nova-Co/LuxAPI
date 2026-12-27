package com.novaco.luxapi.cobblemon.boss

import com.cobblemon.mod.common.api.battles.model.PokemonBattle
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.battles.BattleRegistry
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer

/**
 * Indicates the result of a player attempting to join a boss battle.
 */
enum class BossJoinStatus {
    SUCCESS,
    ALREADY_IN_BATTLE,
    INVALID_SIDE,
    ERROR
}

/**
 * Handles players who throw a Poke Ball at a boss that is already in battle.
 * Joining a running battle is not supported by Cobblemon, so every attempt is rejected with feedback.
 */
object WorldBossBattleAPI {

    /**
     * A customizable event hook that is triggered when a player attempts to join an ongoing boss battle.
     * Return true to send the player the join result, or false to handle the attempt silently.
     */
    var onPlayerJoinBossBattle: ((ServerPlayer, PokemonBattle, PokemonEntity) -> Boolean)? = null

    /**
     * The global default feedback handler for join attempts.
     */
    var joinFeedbackHandler: (ServerPlayer, BossJoinStatus) -> Unit = { player, status ->
        val message = when (status) {
            BossJoinStatus.SUCCESS -> "§aYou have joined the raid!"
            BossJoinStatus.ALREADY_IN_BATTLE -> "§cYou are already in this battle!"
            BossJoinStatus.INVALID_SIDE -> "§cFailed to find a valid side to join!"
            BossJoinStatus.ERROR -> "§cYou cannot join a battle that has already started!"
        }
        player.sendSystemMessage(Component.literal(message))
    }

    /**
     * Registers the listener that blocks Poke Balls thrown at a boss in battle and tells the player why.
     */
    @Suppress("DEPRECATION")
    fun register() {
        CobblemonEvents.THROWN_POKEBALL_HIT.subscribe { event ->
            val targetBoss = event.pokemon
            val player = event.pokeBall.owner as? ServerPlayer ?: return@subscribe

            if (targetBoss.tags.contains("lux_is_world_boss") || targetBoss.tags.contains("lux_is_boss")) {
                if (targetBoss.isBattling && targetBoss.battleId != null) {
                    val activeBattle = BattleRegistry.getBattle(targetBoss.battleId!!) ?: return@subscribe

                    event.cancel()

                    val shouldJoin = onPlayerJoinBossBattle?.invoke(player, activeBattle, targetBoss) ?: true
                    if (shouldJoin) {
                        joinOngoingBattle(player, activeBattle)
                    }
                }
            }
        }
    }

    /**
     * Rejects the join, because Cobblemon cannot add a player to a battle that has already started.
     *
     * Reports [BossJoinStatus.ALREADY_IN_BATTLE] if the player is in the battle, otherwise [BossJoinStatus.ERROR].
     * The battle and the player are never changed.
     *
     * @param player The player who tried to join.
     * @param battle The ongoing battle.
     * @param onFeedback Receives the result.
     */
    @Deprecated("Cobblemon cannot add a player to a running battle. Add every player before the battle starts.")
    fun joinOngoingBattle(
        player: ServerPlayer,
        battle: PokemonBattle,
        onFeedback: ((ServerPlayer, BossJoinStatus) -> Unit) = joinFeedbackHandler
    ) {
        val alreadyInBattle = battle.actors.any { it.isForPlayer(player) }
        onFeedback(player, if (alreadyInBattle) BossJoinStatus.ALREADY_IN_BATTLE else BossJoinStatus.ERROR)
    }
}
