package com.novaco.luxapi.cobblemon.boss

import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.battles.model.PokemonBattle
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.battles.BattleRegistry
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import com.novaco.luxapi.cobblemon.util.isLuxBoss
import java.util.concurrent.atomic.AtomicBoolean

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
 * Optional feedback for a player who throws a Poke Ball at a boss they are fighting.
 * LuxAPI already blocks the catch without it, through `UncatchableManager`.
 *
 * Players cannot join a battle that has already started. When a player outside the battle throws a Poke Ball
 * at the boss, Cobblemon rejects it and sends its own message, so nothing in this object is called.
 */
object BossBallHandler {

    /**
     * Called when a player throws a Poke Ball at the boss they are fighting. The ball is always blocked.
     * Return true to send the player feedback, or false to block it silently.
     * Not called for players outside the battle.
     */
    var onPlayerJoinBossBattle: ((ServerPlayer, PokemonBattle, PokemonEntity) -> Boolean)? = null

    /**
     * Sends the feedback for a blocked Poke Ball or a rejected [joinOngoingBattle] call.
     * A blocked Poke Ball always reports [BossJoinStatus.ALREADY_IN_BATTLE].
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

    private val registered = AtomicBoolean()

    /**
     * Registers the listener that blocks Poke Balls a player throws at the boss they are fighting.
     * LuxAPI does not call this itself. Call it when your mod starts, to use the hooks in this object.
     * Calling it again does nothing.
     * These balls then no longer reach `UncatchableManager.onCaptureBlocked`.
     */
    @Suppress("DEPRECATION")
    fun register() {
        if (!registered.compareAndSet(false, true)) return

        CobblemonEvents.THROWN_POKEBALL_HIT.subscribe(Priority.HIGH) { event ->
            val targetBoss = event.pokemon
            val player = event.pokeBall.owner as? ServerPlayer ?: return@subscribe

            if (targetBoss.isLuxBoss()) {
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

/**
 * Old name of [BossBallHandler].
 */
@Deprecated("Renamed to BossBallHandler.", ReplaceWith("BossBallHandler", "com.novaco.luxapi.cobblemon.boss.BossBallHandler"))
typealias WorldBossBattleAPI = BossBallHandler
