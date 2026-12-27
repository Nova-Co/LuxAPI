package com.novaco.luxapi.cobblemon.battle

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.api.battles.model.PokemonBattle
import com.cobblemon.mod.common.battles.BattleFormat
import com.cobblemon.mod.common.battles.BattleRegistry
import com.cobblemon.mod.common.battles.BattleSide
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
import org.slf4j.LoggerFactory

/**
 * A fluent builder pattern designed to configure and initiate Pokemon battles effortlessly with active error mitigation.
 */
class LuxBattleBuilder(private val initiator: LuxPlayer) {

    private val logger = LoggerFactory.getLogger(LuxBattleBuilder::class.java)

    private var isDoubleBattle: Boolean = false
    private var allowSpectators: Boolean = true

    fun setDoubleBattle(isDouble: Boolean): LuxBattleBuilder {
        this.isDoubleBattle = isDouble
        return this
    }

    fun setSpectatorAllowed(allow: Boolean): LuxBattleBuilder {
        this.allowSpectators = allow
        return this
    }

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
     * Starts a battle between the player and a wild Pokemon.
     * The entity may have been added to the world in the same tick.
     *
     * @param wildEntity The wild Pokemon to battle. It must already be in the world.
     * @return The started battle, or null if the player has no healthy Pokemon or the battle was refused.
     */
    fun startAgainstWild(wildEntity: PokemonEntity): PokemonBattle? {
        val serverPlayer = initiator.parent as ServerPlayer
        val battleParty = getBattleReadyParty(serverPlayer)
        if (battleParty.isEmpty()) return null
        if (wildEntity.isAlive) PokemonSpawner.linkToEntity(wildEntity)

        val format = if (isDoubleBattle) BattleFormat.GEN_9_DOUBLES else BattleFormat.GEN_9_SINGLES
        val p1Side = BattleSide(PlayerBattleActor(serverPlayer.uuid, battleParty))
        val wildBattlePokemon = BattlePokemon(wildEntity.pokemon)
        val p2Side = BattleSide(PokemonBattleActor(wildEntity.uuid, wildBattlePokemon, -1F))

        var activeBattle: PokemonBattle? = null

        try {
            Cobblemon.battleRegistry.startBattle(format, p1Side, p2Side).ifSuccessful { battle ->
                activeBattle = battle
            }
        } catch (e: IllegalStateException) {
            logger.warn("Wild battle aborted - Entity or Player state invalid (already in battle/despawned): {}", e.message)
        } catch (e: IllegalArgumentException) {
            logger.warn("Wild battle aborted - Invalid battle format or actor configuration: {}", e.message)
        } catch (e: NullPointerException) {
            logger.warn("Wild battle aborted - Target entity/pokemon data missing or null: {}", e.message)
        } catch (e: ConcurrentModificationException) {
            logger.warn("Wild battle aborted - Concurrency conflict in BattleRegistry: {}", e.message)
        }

        return activeBattle
    }

    fun startAgainstPlayer(opponent: LuxPlayer): PokemonBattle? {
        val p1 = initiator.parent as ServerPlayer
        val p2 = opponent.parent as ServerPlayer

        val p1Party = getBattleReadyParty(p1)
        val p2Party = getBattleReadyParty(p2)
        if (p1Party.isEmpty() || p2Party.isEmpty()) return null

        val format = if (isDoubleBattle) BattleFormat.GEN_9_DOUBLES else BattleFormat.GEN_9_SINGLES
        val p1Side = BattleSide(PlayerBattleActor(p1.uuid, p1Party))
        val p2Side = BattleSide(PlayerBattleActor(p2.uuid, p2Party))

        var activeBattle: PokemonBattle? = null

        try {
            Cobblemon.battleRegistry.startBattle(format, p1Side, p2Side).ifSuccessful { battle ->
                activeBattle = battle
            }
        } catch (e: IllegalStateException) {
            logger.warn("PvP battle aborted - One of the players is in an invalid state or already battling: {}", e.message)
        } catch (e: IllegalArgumentException) {
            logger.warn("PvP battle aborted - Invalid battle configuration: {}", e.message)
        } catch (e: NullPointerException) {
            logger.warn("PvP battle aborted - Player session or party data was null: {}", e.message)
        } catch (e: ConcurrentModificationException) {
            logger.warn("PvP battle aborted - Registry conflict during battle registration: {}", e.message)
        }

        return activeBattle
    }

    fun startAgainstNPC(npcEntity: NPCEntity): PokemonBattle? {
        val serverPlayer = initiator.parent as ServerPlayer

        if (npcEntity.isInBattle() || BattleRegistry.getBattleByParticipatingPlayer(serverPlayer) != null) {
            return null
        }

        val p1Party = getBattleReadyParty(serverPlayer)
        if (p1Party.isEmpty()) {
            serverPlayer.sendSystemMessage(Component.literal("§cYou don't have any conscious Pokemon to battle with!"))
            return null
        }

        val format = if (isDoubleBattle) BattleFormat.GEN_9_DOUBLES else BattleFormat.GEN_9_SINGLES
        var activeBattle: PokemonBattle? = null

        try {
            com.cobblemon.mod.common.battles.BattleBuilder.pvn(
                player = serverPlayer,
                npcEntity = npcEntity,
                battleFormat = format,
                cloneParties = false,
                healFirst = false
            ).ifSuccessful { battle ->
                activeBattle = battle
            }.ifErrored { error ->
                val errorMsg = error.errors.joinToString(", ") { it.javaClass.simpleName }
                serverPlayer.sendSystemMessage(Component.literal("§cFailed to start battle: $errorMsg"))
            }
        } catch (e: IllegalStateException) {
            logger.warn("NPC battle aborted - NPC or Player in invalid state: {}", e.message)
            serverPlayer.sendSystemMessage(Component.literal("§cThis NPC is currently unavailable for battle."))
        } catch (e: IllegalArgumentException) {
            logger.warn("NPC battle aborted - Format or configuration mismatch: {}", e.message)
            serverPlayer.sendSystemMessage(Component.literal("§cBattle configuration error."))
        } catch (e: NullPointerException) {
            logger.warn("NPC battle aborted - NPC party/data was null: {}", e.message)
            serverPlayer.sendSystemMessage(Component.literal("§cAn internal data error prevented this NPC battle."))
        } catch (e: ConcurrentModificationException) {
            logger.warn("NPC battle aborted - BattleRegistry concurrent modification: {}", e.message)
            serverPlayer.sendSystemMessage(Component.literal("§cServer busy, please try again."))
        }

        return activeBattle
    }
}