package com.novaco.luxapi.cobblemon.battle

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.api.battles.model.PokemonBattle
import com.cobblemon.mod.common.net.messages.client.battle.BattleEndPacket
import com.novaco.luxapi.commons.player.LuxPlayer
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import org.slf4j.LoggerFactory

/**
 * A global utility for managing active battles, spectators, and turn processing pipelines with a solid safety shell.
 */
object BattleManager {

    private val logger = LoggerFactory.getLogger(BattleManager::class.java)

    fun getActiveBattle(player: LuxPlayer): PokemonBattle? {
        val serverPlayer = player.parent as ServerPlayer
        return Cobblemon.battleRegistry.getBattleByParticipatingPlayer(serverPlayer)
    }

    fun isInBattle(player: LuxPlayer): Boolean {
        return getActiveBattle(player) != null
    }

    fun forceSpectate(spectator: LuxPlayer, target: LuxPlayer): Boolean {
        val targetBattle = getActiveBattle(target) ?: return false
        val spectatorPlayer = spectator.parent as ServerPlayer

        targetBattle.spectators.add(spectatorPlayer.uuid)
        return true
    }

    /**
     * Runs [turnAction] and keeps the server alive if it throws a [RuntimeException].
     *
     * A failed turn is logged, every participant is told, and [battle] is stopped without a winner.
     * Players leave the battle screen and can start a new battle right away.
     *
     * @param battle The battle the turn belongs to.
     * @param turnAction The turn logic to run.
     */
    fun executeCrashSafeTurn(battle: PokemonBattle, turnAction: () -> Unit) {
        try {
            // Execution context bounded by safety shell
            turnAction.invoke()
        } catch (t: RuntimeException) {
            handleTurnFailure(battle, t)
        }
    }

    private fun handleTurnFailure(battle: PokemonBattle, t: Throwable) {
        val battleId = battle.battleId

        logger.error("Turn engine execution error intercepted! Battle ID: {}", battleId, t)
        BattleInterceptor.unregister(battle)

        // Recover and terminate the compromised battle state safely to prevent full server crashes
        try {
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

            stopOrRelease(battle)
            logger.info("Compromised combat session closed out successfully.")
        } catch (inner: IllegalStateException) {
            logger.warn("Secondary recovery failure - battle already terminated or in invalid state: {}", inner.message)
        } catch (inner: NullPointerException) {
            logger.warn("Secondary recovery failure - missing actor or battle reference: {}", inner.message)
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
