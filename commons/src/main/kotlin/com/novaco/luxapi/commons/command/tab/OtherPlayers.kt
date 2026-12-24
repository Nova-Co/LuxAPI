package com.novaco.luxapi.commons.command.tab

import com.novaco.luxapi.commons.command.sender.CommandSender
import com.novaco.luxapi.commons.player.PlayerManager

/**
 * Suggests every online player except the one typing, for commands such as paying or inviting:
 *
 * ```kotlin
 * @SubCommand("pay")
 * fun pay(player: LuxPlayer, @Arg("player") @TabComplete(OtherPlayers::class) target: LuxPlayer)
 * ```
 *
 * Only the suggestions change. The sender can still type their own name, so check for it in the command.
 */
class OtherPlayers : TabHandler {

    override fun getSuggestions(sender: CommandSender, args: Array<String>): List<String> =
        TabUtils.filter(PlayerManager.getOnlinePlayers().filter { it.uniqueId != sender.uniqueId }.map { it.name }, args)
}
