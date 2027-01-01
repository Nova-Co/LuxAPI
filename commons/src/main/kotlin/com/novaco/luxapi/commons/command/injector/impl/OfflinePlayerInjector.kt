package com.novaco.luxapi.commons.command.injector.impl

import com.novaco.luxapi.commons.command.CommandMessages
import com.novaco.luxapi.commons.command.exception.CommandParseException
import com.novaco.luxapi.commons.command.injector.CompletingInjector
import com.novaco.luxapi.commons.command.sender.CommandSender
import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.commons.player.OfflinePlayer
import com.novaco.luxapi.commons.player.PlayerLookupService
import com.novaco.luxapi.commons.player.PlayerManager
import com.novaco.luxapi.commons.service.ServiceManager

/**
 * An [ArgumentInjector][com.novaco.luxapi.commons.command.injector.ArgumentInjector] that resolves a player's name into an [OfflinePlayer], succeeding
 * whether or not the target is currently online. Prefer [PlayerInjector] when the command
 * only makes sense for an online player (e.g. it needs to send them a message directly).
 * `@s` means the player who typed the command.
 * Also a [CompletingInjector]; suggestions only cover currently-online players since
 * [PlayerLookupService] has no enumeration, so an offline target still resolves on submit even
 * though tab-complete won't surface it.
 *
 * @param playerManager Checked first, so a currently-online player always resolves even if
 * they haven't been recorded in [lookupService] yet.
 * @param lookupService Cache of previously-seen name/UUID pairs, used when the target isn't online.
 * Null uses the one registered with [ServiceManager].
 */
class OfflinePlayerInjector(
    private val playerManager: PlayerManager,
    lookupService: PlayerLookupService? = null
) : CompletingInjector<OfflinePlayer> {

    private val fixedLookup = lookupService
    private val lookup: PlayerLookupService?
        get() = fixedLookup ?: ServiceManager.get(PlayerLookupService::class.java)

    override val convertedClass: Class<OfflinePlayer> = OfflinePlayer::class.java

    override fun instantiate(sender: CommandSender, args: Array<String>, index: Int): OfflinePlayer {
        val targetName = args.getOrNull(index)
            ?: throw PlayerMessages.missing(sender)

        if (targetName == PlayerMessages.SELF) {
            val self = sender as? LuxPlayer ?: throw PlayerMessages.notAPlayer(sender)
            return OfflinePlayer(self.uniqueId, self.name)
        }

        playerManager.getPlayer(targetName)?.let { online ->
            lookup?.record(online.uniqueId, online.name)
            return OfflinePlayer(online.uniqueId, online.name)
        }

        val uuid = lookup?.resolveUuid(targetName)
            ?: throw CommandParseException(
                CommandMessages.get(
                    sender, "player_never_joined", "§cError: '{player}' has never joined this server.",
                    mapOf("player" to targetName)
                )
            )

        return OfflinePlayer(uuid, lookup?.resolveName(uuid) ?: targetName)
    }

    override fun getSuggestions(sender: CommandSender, args: Array<String>, index: Int): List<String> =
        playerManager.onlineNamesMatching(args.getOrNull(index))
}
