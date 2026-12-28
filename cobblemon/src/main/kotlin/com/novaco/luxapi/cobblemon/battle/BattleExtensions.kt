package com.novaco.luxapi.cobblemon.battle

import com.cobblemon.mod.common.entity.npc.NPCEntity
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.novaco.luxapi.commons.player.LuxPlayer

/**
 * Extension functions to streamline battle initiations and status checks.
 */

/**
 * Instantly initiates a standard 1v1 battle against a wild Pokemon entity.
 *
 * @param wildEntity The target wild Pokemon.
 */
fun LuxPlayer.forceBattleWild(wildEntity: PokemonEntity) {
    LuxBattleBuilder(this).startAgainstWild(wildEntity)
}

/**
 * Instantly initiates a standard 1v1 PvP battle against another player.
 *
 * @param opponent The targeted opponent player.
 */
fun LuxPlayer.forceBattlePlayer(opponent: LuxPlayer) {
    LuxBattleBuilder(this).startAgainstPlayer(opponent)
}

/**
 * Instantly initiates a standard 1v1 battle against an NPC Trainer.
 * Sends the player a fixed English message on most failures.
 *
 * @param npcEntity The targeted NPC Trainer.
 */
@Deprecated(
    "Sends fixed messages to the player. Use LuxBattleBuilder.tryStartAgainstNPC and send your own.",
    ReplaceWith("LuxBattleBuilder(this).tryStartAgainstNPC(npcEntity)")
)
@Suppress("DEPRECATION")
fun LuxPlayer.forceBattleNPC(npcEntity: NPCEntity) {
    LuxBattleBuilder(this).startAgainstNPC(npcEntity)
}

/**
 * Property extension to quickly check if the player is currently in a battle.
 */
val LuxPlayer.isBattling: Boolean
    get() = BattleManager.isInBattle(this)