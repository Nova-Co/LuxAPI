package com.novaco.luxapi.bukkit.command.injector

import com.novaco.luxapi.commons.command.injector.CompletingInjector
import com.novaco.luxapi.commons.command.sender.CommandSender
import org.bukkit.Bukkit
import org.bukkit.World

/**
 * Platform-specific argument injector for Bukkit's native [World] class.
 * Resolves a world name argument into the matching loaded [World].
 */
class BukkitWorldInjector : CompletingInjector<World> {

    override val convertedClass: Class<World> = World::class.java

    override fun instantiate(sender: CommandSender, args: Array<String>, index: Int): World =
        findNamed(
            sender, args, index, "world",
            missing = "§cError: Please specify a world name.",
            notFound = "§cError: Could not find world '{world}'.",
            find = Bukkit::getWorld
        )

    override fun getSuggestions(sender: CommandSender, args: Array<String>, index: Int): List<String> =
        suggestNames(Bukkit.getWorlds().map { it.name }, args, index)
}
