package com.novaco.luxapi.commons.command.injector.impl

import com.novaco.luxapi.commons.command.exception.CommandParseException
import com.novaco.luxapi.commons.command.injector.CompletingInjector
import com.novaco.luxapi.commons.command.sender.CommandSender
import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.commons.player.PlayerLookupService
import com.novaco.luxapi.commons.player.PlayerManager
import com.novaco.luxapi.commons.service.ServiceManager

/**
 * An [ArgumentInjector][com.novaco.luxapi.commons.command.injector.ArgumentInjector] responsible for parsing a player's name from a command string
 * and resolving it into a [LuxPlayer] object. Also a [CompletingInjector], so any command
 * taking a [LuxPlayer] parameter gets tab-completion over online player names for free.
 *
 * @param playerManager The service used to look up players by their name or UUID.
 * @param lookupService Cache to record successful resolutions in, so a later
 * [OfflinePlayerInjector] lookup for the same player can succeed even after they log off.
 * Null uses the one registered with [ServiceManager].
 */
class PlayerInjector(
    private val playerManager: PlayerManager,
    private val lookupService: PlayerLookupService? = null
) : CompletingInjector<LuxPlayer> {

    /**
     * The target class type that this injector handles, which is [LuxPlayer].
     */
    override val convertedClass: Class<LuxPlayer> = LuxPlayer::class.java

    /**
     * Instantiates a [LuxPlayer] from the command arguments by looking up their name. `@s` means the
     * player who typed the command.
     *
     * @param sender The entity that executed the command.
     * @param args The array of string arguments from the command.
     * @param index The specific index in the args array to parse as a player name.
     * @return The resolved [LuxPlayer] object.
     * @throws CommandParseException if the player name argument is missing or if the player cannot be found.
     */
    override fun instantiate(sender: CommandSender, args: Array<String>, index: Int): LuxPlayer {
        val targetName = args.getOrNull(index)
            ?: throw PlayerMessages.missing(sender)

        val resolved = if (targetName == PlayerMessages.SELF) {
            sender as? LuxPlayer ?: throw PlayerMessages.notAPlayer(sender)
        } else {
            playerManager.getPlayer(targetName) ?: throw PlayerMessages.notFound(sender, targetName)
        }

        (lookupService ?: ServiceManager.get(PlayerLookupService::class.java))
            ?.record(resolved.uniqueId, resolved.name)
        return resolved
    }

    /**
     * Suggests online player names starting with the partial token being typed.
     */
    override fun getSuggestions(sender: CommandSender, args: Array<String>, index: Int): List<String> =
        playerManager.onlineNamesMatching(args.getOrNull(index))
}