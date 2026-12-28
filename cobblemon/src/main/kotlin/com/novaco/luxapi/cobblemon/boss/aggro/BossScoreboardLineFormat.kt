package com.novaco.luxapi.cobblemon.boss.aggro

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity

/**
 * Builds the text of one line on a boss damage scoreboard.
 */
fun interface BossScoreboardLineFormat {

    /**
     * @param boss The boss the scoreboard belongs to.
     * @param rank The player's place in the damage ranking, starting at 1.
     * @param playerName The player's name, or null if they are offline.
     * @param damage The damage the player dealt so far.
     * @return The text to show. Color codes start with `§`.
     */
    fun format(boss: PokemonEntity, rank: Int, playerName: String?, damage: Double): String
}
