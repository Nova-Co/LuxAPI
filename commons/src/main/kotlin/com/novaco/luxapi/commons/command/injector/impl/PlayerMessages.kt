package com.novaco.luxapi.commons.command.injector.impl

import com.novaco.luxapi.commons.command.CommandMessages
import com.novaco.luxapi.commons.command.exception.CommandParseException
import com.novaco.luxapi.commons.command.sender.CommandSender

/**
 * Errors shared by every injector that reads a player, so all platforms word them the same way.
 */
object PlayerMessages {

    /** What a player types to mean themselves. */
    const val SELF = "@s"

    /**
     * The error for a player name that was left out.
     */
    fun missing(sender: CommandSender) = CommandParseException(
        CommandMessages.get(sender, "missing_player", "§cError: Please specify a player name.")
    )

    /**
     * The error for a player who is not online.
     */
    fun notFound(sender: CommandSender, name: String) = CommandParseException(
        CommandMessages.get(
            sender, "player_not_found", "§cError: Could not find player '{player}'. They might be offline.",
            mapOf("player" to name)
        )
    )

    /**
     * The error for using [SELF] from the console or a command block.
     */
    fun notAPlayer(sender: CommandSender) = CommandParseException(
        CommandMessages.get(sender, "self_needs_player", "§cError: Only a player can use @s.")
    )
}
