package com.novaco.luxapi.cobblemon.battle

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.api.battles.model.PokemonBattle
import com.cobblemon.mod.common.battles.BattleBuilder
import com.cobblemon.mod.common.battles.BattleFormat
import com.cobblemon.mod.common.battles.BattleRegistry
import com.cobblemon.mod.common.battles.BattleSide
import com.cobblemon.mod.common.battles.BattleStartError
import com.cobblemon.mod.common.battles.BattleStartResult
import com.cobblemon.mod.common.battles.ErroredBattleStart
import com.cobblemon.mod.common.battles.SuccessfulBattleStart
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor
import com.cobblemon.mod.common.battles.actor.PokemonBattleActor
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon
import com.cobblemon.mod.common.entity.npc.NPCEntity
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.util.party
import com.novaco.luxapi.cobblemon.manager.PokemonSpawner
import com.novaco.luxapi.commons.player.LuxPlayer
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Entity
import org.slf4j.LoggerFactory

/**
 * A fluent builder pattern designed to configure and initiate Pokemon battles effortlessly with active error mitigation.
 */
class LuxBattleBuilder(private val initiator: LuxPlayer) {

    private val logger = LoggerFactory.getLogger(LuxBattleBuilder::class.java)

    private var isDoubleBattle: Boolean = false

    /** Makes the battle a double battle instead of a single battle. */
    fun doubleBattle(isDouble: Boolean): LuxBattleBuilder {
        this.isDoubleBattle = isDouble
        return this
    }

    /** Old name of [doubleBattle]. */
    @Deprecated("Renamed.", ReplaceWith("doubleBattle(isDouble)"))
    fun setDoubleBattle(isDouble: Boolean): LuxBattleBuilder = doubleBattle(isDouble)

    /** Does nothing. */
    @Deprecated("Cobblemon cannot turn spectators off for a single battle. Set Cobblemon.config.allowSpectating for the whole server.")
    @Suppress("UNUSED_PARAMETER")
    fun setSpectatorAllowed(allow: Boolean): LuxBattleBuilder = this

    private fun getBattleReadyParty(player: ServerPlayer): List<BattlePokemon> {
        val party = player.party()
        val battleReadyList = mutableListOf<BattlePokemon>()

        for (pokemon in party) {
            if (pokemon != null && pokemon.currentHealth > 0) {
                battleReadyList.add(BattlePokemon(pokemon))
            }
        }
        return battleReadyList
    }

    /**
     * Starts a battle between the player and a wild Pokemon, like [tryStartAgainstWild], without the reason for a failure.
     *
     * @param wildEntity The wild Pokemon to battle. It must already be in the world.
     * @return The started battle, or null if the player has no healthy Pokemon, a side is already in a battle or the battle was refused.
     */
    fun startAgainstWild(wildEntity: PokemonEntity): PokemonBattle? = tryStartAgainstWild(wildEntity).battleOrNull()

    /**
     * Starts a battle between the player and a wild Pokemon.
     * The entity may have been added to the world in the same tick. No message is sent to the player.
     * It does not start while the player or the Pokemon is already in a battle.
     *
     * @param wildEntity The wild Pokemon to battle. It must already be in the world.
     * @return The started battle, or the errors that prevented it. An exception from Cobblemon is a [BattleStartException].
     */
    fun tryStartAgainstWild(wildEntity: PokemonEntity): BattleStartResult {
        val serverPlayer = initiator.handle as ServerPlayer
        busyError(serverPlayer, wildEntity, wildEntity.isBattling)?.let { return errored(it) }
        val battleParty = getBattleReadyParty(serverPlayer)
        if (battleParty.isEmpty()) return errored(noHealthyPokemon(serverPlayer))
        if (wildEntity.isAlive) PokemonSpawner.linkToEntity(wildEntity)

        return catchingBattleErrors("Wild") {
            val playerSide = BattleSide(PlayerBattleActor(serverPlayer.uuid, battleParty))
            val wildSide = BattleSide(PokemonBattleActor(wildEntity.uuid, BattlePokemon(wildEntity.pokemon), -1F))
            Cobblemon.battleRegistry.startBattle(battleFormat(), playerSide, wildSide)
        }
    }

    /**
     * Starts a battle between two players, like [tryStartAgainstPlayer], without the reason for a failure.
     *
     * @param opponent The player to battle.
     * @return The started battle, or null if a player has no healthy Pokemon, a player is already in a battle or the battle was refused.
     */
    fun startAgainstPlayer(opponent: LuxPlayer): PokemonBattle? = tryStartAgainstPlayer(opponent).battleOrNull()

    /**
     * Starts a battle between two players. No message is sent to them.
     * It does not start while one of them is already in a battle.
     *
     * @param opponent The player to battle.
     * @return The started battle, or the errors that prevented it. An exception from Cobblemon is a [BattleStartException].
     */
    fun tryStartAgainstPlayer(opponent: LuxPlayer): BattleStartResult {
        val players = listOf(initiator.handle as ServerPlayer, opponent.handle as ServerPlayer)
        val alreadyInBattle = players.filter { it.isInBattle() }
        if (alreadyInBattle.isNotEmpty()) return errored(*alreadyInBattle.map { BattleStartError.alreadyInBattle(it) }.toTypedArray())

        val parties = players.map { getBattleReadyParty(it) }
        val withoutPokemon = players.filterIndexed { index, _ -> parties[index].isEmpty() }
        if (withoutPokemon.isNotEmpty()) return errored(*withoutPokemon.map { noHealthyPokemon(it) }.toTypedArray())

        return catchingBattleErrors("PvP") {
            val (side1, side2) = players.zip(parties) { player, party -> BattleSide(PlayerBattleActor(player.uuid, party)) }
            Cobblemon.battleRegistry.startBattle(battleFormat(), side1, side2)
        }
    }

    /**
     * Starts a battle between the player and an NPC, and sends the player a fixed English message on most failures.
     *
     * @param npcEntity The NPC to battle.
     * @return The started battle, or null if it did not start.
     */
    @Deprecated("Sends fixed messages to the player. Use tryStartAgainstNPC and send your own.", ReplaceWith("tryStartAgainstNPC(npcEntity)"))
    fun startAgainstNPC(npcEntity: NPCEntity): PokemonBattle? {
        val serverPlayer = initiator.handle as ServerPlayer
        if (busyError(serverPlayer, npcEntity, npcEntity.isInBattle()) != null) return null
        if (getBattleReadyParty(serverPlayer).isEmpty()) {
            serverPlayer.sendSystemMessage(Component.literal("§cYou don't have any conscious Pokemon to battle with!"))
            return null
        }

        val result = tryStartAgainstNPC(npcEntity)
        if (result is ErroredBattleStart) serverPlayer.sendSystemMessage(Component.literal(legacyMessage(result)))
        return result.battleOrNull()
    }

    /**
     * Starts a battle between the player and an NPC. No message is sent to the player.
     *
     * @param npcEntity The NPC to battle.
     * @return The started battle, or the errors that prevented it. An exception from Cobblemon is a [BattleStartException].
     */
    fun tryStartAgainstNPC(npcEntity: NPCEntity): BattleStartResult {
        val serverPlayer = initiator.handle as ServerPlayer
        busyError(serverPlayer, npcEntity, npcEntity.isInBattle())?.let { return errored(it) }
        if (getBattleReadyParty(serverPlayer).isEmpty()) return errored(noHealthyPokemon(serverPlayer))

        return catchingBattleErrors("NPC") {
            BattleBuilder.pvn(
                player = serverPlayer,
                npcEntity = npcEntity,
                battleFormat = battleFormat(),
                cloneParties = false,
                healFirst = false
            )
        }
    }

    private fun battleFormat(): BattleFormat = if (isDoubleBattle) BattleFormat.GEN_9_DOUBLES else BattleFormat.GEN_9_SINGLES

    private fun errored(vararg errors: BattleStartError) = ErroredBattleStart(mutableSetOf(*errors))

    private fun noHealthyPokemon(player: ServerPlayer): BattleStartError =
        BattleStartError.insufficientPokemon(player, battleFormat().battleType.slotsPerActor, 0)

    private fun ServerPlayer.isInBattle(): Boolean = BattleRegistry.getBattleByParticipatingPlayer(this) != null

    private fun busyError(player: ServerPlayer, target: Entity, targetInBattle: Boolean): BattleStartError? = when {
        player.isInBattle() -> BattleStartError.alreadyInBattle(player)
        targetInBattle -> BattleStartError.targetIsBusy(target.name)
        else -> null
    }

    private fun BattleStartResult.battleOrNull(): PokemonBattle? = (this as? SuccessfulBattleStart)?.battle

    private inline fun catchingBattleErrors(kind: String, start: () -> BattleStartResult): BattleStartResult = try {
        start()
    } catch (e: IllegalStateException) {
        failed(kind, e)
    } catch (e: IllegalArgumentException) {
        failed(kind, e)
    } catch (e: NullPointerException) {
        failed(kind, e)
    } catch (e: ConcurrentModificationException) {
        failed(kind, e)
    }

    private fun failed(kind: String, cause: RuntimeException): BattleStartResult {
        logger.warn("{} battle aborted", kind, cause)
        return errored(BattleStartException(cause))
    }

    private fun legacyMessage(result: ErroredBattleStart): String =
        when (result.errors.filterIsInstance<BattleStartException>().firstOrNull()?.cause) {
            null -> "§cFailed to start battle: " + result.errors.joinToString(", ") { it.javaClass.simpleName }
            is IllegalStateException -> "§cThis NPC is currently unavailable for battle."
            is IllegalArgumentException -> "§cBattle configuration error."
            is NullPointerException -> "§cAn internal data error prevented this NPC battle."
            else -> "§cServer busy, please try again."
        }
}
