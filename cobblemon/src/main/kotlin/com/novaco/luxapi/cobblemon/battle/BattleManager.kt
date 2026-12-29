package com.novaco.luxapi.cobblemon.battle

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.CobblemonNetwork.sendPacket
import com.cobblemon.mod.common.api.battles.model.PokemonBattle
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor
import com.cobblemon.mod.common.net.messages.client.battle.BattleEndPacket
import com.cobblemon.mod.common.net.messages.client.battle.BattleMusicPacket
import com.cobblemon.mod.common.net.serverhandling.battle.SpectateBattleHandler
import com.novaco.luxapi.commons.player.LuxPlayer
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import org.slf4j.LoggerFactory

/**
 * A global utility for managing active battles, spectators, and turn processing pipelines with a solid safety shell.
 */
object BattleManager {

    private val logger = LoggerFactory.getLogger(BattleManager::class.java)

    /**
     * Returns the battle [player] is fighting in, or null if there is none. Watching a battle does not count.
     */
    fun getActiveBattle(player: LuxPlayer): PokemonBattle? {
        val serverPlayer = player.handle as ServerPlayer
        return Cobblemon.battleRegistry.getBattleByParticipatingPlayer(serverPlayer)
    }

    /**
     * Whether [player] is fighting in a battle. Watching one does not count.
     */
    fun isInBattle(player: LuxPlayer): Boolean {
        return getActiveBattle(player) != null
    }

    /**
     * Makes [spectator] watch the battle [target] is fighting in: the battle screen opens with the messages so
     * far, and the battle theme of [target] plays if they have one.
     *
     * Works at any distance, and also when `Cobblemon.config.allowSpectating` is off.
     *
     * @return False if [target] is not in a battle, or if [spectator] is fighting in one. Neither player is told.
     */
    fun forceSpectate(spectator: LuxPlayer, target: LuxPlayer): Boolean {
        val battle = getActiveBattle(target) ?: return false
        if (isInBattle(spectator)) return false
        val targetPlayer = target.handle as ServerPlayer
        val spectatorPlayer = spectator.handle as ServerPlayer

        SpectateBattleHandler.spectateBattle(targetPlayer, spectatorPlayer)
        val theme = (battle.getActor(targetPlayer) as? PlayerBattleActor)?.battleTheme
        if (theme != null) spectatorPlayer.sendPacket(BattleMusicPacket(theme))
        return true
    }

    /**
     * Runs [turnAction] like [runTurnSafely], but also sends every participant a fixed English message when it fails.
     *
     * A failed turn is logged, every participant is told, and [battle] is stopped without a winner.
     * Players leave the battle screen and can start a new battle right away.
     *
     * @param battle The battle the turn belongs to.
     * @param turnAction The turn logic to run.
     */
    @Deprecated("Sends a fixed message to the players. Use runTurnSafely and send your own.", ReplaceWith("runTurnSafely(battle, turnAction)"))
    fun executeCrashSafeTurn(battle: PokemonBattle, turnAction: () -> Unit) {
        try {
            // Execution context bounded by safety shell
            turnAction.invoke()
        } catch (t: RuntimeException) {
            handleTurnFailure(battle, t) { sendFailureMessage(battle) }
        }
    }

    /**
     * Runs [turnAction] and keeps the server alive if it throws a [RuntimeException].
     *
     * A failed turn is logged and [battle] is stopped without a winner. Players leave the battle
     * screen and can start a new battle right away. No message is sent to them.
     *
     * @param battle The battle the turn belongs to.
     * @param turnAction The turn logic to run.
     * @return Whether the turn completed, or the exception it threw.
     */
    fun runTurnSafely(battle: PokemonBattle, turnAction: () -> Unit): TurnResult = try {
        turnAction()
        TurnResult.Completed
    } catch (e: RuntimeException) {
        handleTurnFailure(battle, e)
        TurnResult.Failed(e)
    }

    private fun handleTurnFailure(battle: PokemonBattle, t: Throwable, beforeStop: () -> Unit = {}) {
        val battleId = battle.battleId

        logger.error("Turn engine execution error intercepted! Battle ID: {}", battleId, t)
        BattleInterceptor.unregister(battle)

        // Recover and terminate the compromised battle state safely to prevent full server crashes
        try {
            beforeStop()
            stopOrRelease(battle)
            logger.info("Compromised combat session closed out successfully.")
        } catch (inner: IllegalStateException) {
            logger.warn("Secondary recovery failure - battle already terminated or in invalid state: {}", inner.message)
        } catch (inner: NullPointerException) {
            logger.warn("Secondary recovery failure - missing actor or battle reference: {}", inner.message)
        }
    }

    private fun sendFailureMessage(battle: PokemonBattle) {
        val alertMessage = Component.literal("§c[LuxAPI] Combat processing collapsed due to an underlying engine exception. Combat aborted safely.")

        battle.actors.forEach { actor ->
            try {
                actor.sendMessage(alertMessage)
            } catch (msgEx: NullPointerException) {
                logger.warn("Failed to dispatch error message to actor {}: {}", actor.uuid, msgEx.message)
            } catch (msgEx: IllegalStateException) {
                logger.warn("Failed to dispatch error message to actor {}: {}", actor.uuid, msgEx.message)
            }
        }
    }

    private fun stopOrRelease(battle: PokemonBattle) {
        try {
            battle.stop()
        } catch (e: RuntimeException) {
            logger.warn("Battle {} could not be stopped normally, releasing its players", battle.battleId, e)
            battle.sendUpdate(BattleEndPacket())
            Cobblemon.battleRegistry.closeBattle(battle)
        }
    }
}
