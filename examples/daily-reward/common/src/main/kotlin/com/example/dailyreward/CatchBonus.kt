package com.example.dailyreward

import com.cobblemon.mod.common.pokemon.Pokemon
import com.novaco.luxapi.cobblemon.hooks.Hook
import com.novaco.luxapi.commons.player.LuxPlayer

/**
 * Pays players for each Pokemon they catch.
 */
class CatchBonus(private val rewards: DailyRewards) : Hook<Pokemon> {

    /**
     * Adds the bonus and tells the player, unless there was nothing to add.
     */
    override fun onTrigger(player: LuxPlayer, data: Pokemon) = reward(player)

    internal fun reward(player: LuxPlayer) {
        val coins = rewards.addCatchBonus(player)
        if (coins > 0) player.sendMessage("+$coins coins for your catch")
    }
}
