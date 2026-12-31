package com.example.dailyreward

import com.novaco.luxapi.commons.command.annotation.Command
import com.novaco.luxapi.commons.command.annotation.SubCommand
import com.novaco.luxapi.commons.command.sender.CommandSender
import com.novaco.luxapi.commons.player.LuxPlayer

/**
 * The command `/daily`.
 */
@Command("daily", description = "Claim your daily reward.")
class DailyCommand(private val menu: DailyMenu, private val config: DailyConfig) {

    /**
     * Opens the menu. The first parameter is a [LuxPlayer], so the console cannot run this.
     */
    @SubCommand("")
    fun open(player: LuxPlayer) {
        if (!menu.open(player)) player.sendMessage("Your data is still loading, try again in a moment")
    }

    /**
     * Reads `daily.yml` again. A file with a mistake changes nothing.
     */
    @SubCommand("reload", permission = "dailyreward.reload", description = "Read the config again.")
    fun reload(sender: CommandSender) {
        sender.sendMessage(if (config.tryReload()) "Config reloaded" else "The config has a mistake, see the log")
    }
}
