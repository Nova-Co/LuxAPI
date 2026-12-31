package com.example.dailyreward

import com.novaco.luxapi.commons.gui.GuiItem
import com.novaco.luxapi.commons.gui.gui
import com.novaco.luxapi.commons.gui.item
import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.commons.time.toShortTime

/**
 * The menu behind `/daily`: the reward in the middle, the balance on the right.
 */
class DailyMenu(private val rewards: DailyRewards) {

    /**
     * Shows the menu to [player].
     *
     * @return False if their data is not loaded. Nothing opens then.
     */
    fun open(player: LuxPlayer): Boolean {
        val timeLeft = rewards.timeLeft(player) ?: return false
        val balance = rewards.balance(player) ?: return false

        gui("Daily Reward", rows = 1) {
            setItem(4, if (timeLeft == 0L) claimItem() else item("clock", "Come back in ${timeLeft.toShortTime()}"))
            setItem(8, item("gold_ingot", "Balance: $balance coins"))
        }.open(player)
        return true
    }

    private fun claimItem(): GuiItem = item("diamond", "Claim ${rewards.reward} coins") { click ->
        val coins = rewards.reward
        if (rewards.claim(click.player)) {
            click.player.closeInventory()
            click.player.sendMessage("You received $coins coins")
        }
    }
}
