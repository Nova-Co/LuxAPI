package com.novaco.luxapi.core.command

import com.novaco.luxapi.commons.command.injector.CompletingInjector
import com.novaco.luxapi.commons.command.injector.impl.PlayerMessages
import com.novaco.luxapi.commons.command.sender.CommandSender
import com.novaco.luxapi.commons.player.LuxPlayer
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer

/**
 * Lets command methods take a Minecraft [ServerPlayer]. Reads the name of an online player, or `@s`
 * for the player who typed the command, and suggests online names.
 *
 * @param server The server whose players are searched.
 */
class ServerPlayerInjector(private val server: MinecraftServer) : CompletingInjector<ServerPlayer> {

    /** The type this injector creates. */
    override val convertedClass: Class<ServerPlayer> = ServerPlayer::class.java

    /**
     * Finds the player named at [index].
     *
     * @return The player, or null if nothing was typed.
     * @throws com.novaco.luxapi.commons.command.exception.CommandParseException if no such player is
     * online, or if `@s` is used by something that is not a player.
     */
    override fun instantiate(sender: CommandSender, args: Array<String>, index: Int): ServerPlayer? {
        val name = args.getOrNull(index) ?: return null
        if (name == PlayerMessages.SELF) {
            return (sender as? LuxPlayer)?.parent as? ServerPlayer ?: throw PlayerMessages.notAPlayer(sender)
        }
        return server.playerList.getPlayerByName(name) ?: throw PlayerMessages.notFound(sender, name)
    }

    /**
     * Suggests the names of online players that start with the typed text.
     */
    override fun getSuggestions(sender: CommandSender, args: Array<String>, index: Int): List<String> {
        val typed = args.getOrNull(index).orEmpty()
        return server.playerList.players.map { it.scoreboardName }.filter { it.startsWith(typed, ignoreCase = true) }
    }
}
