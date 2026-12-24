package com.novaco.luxapi.bukkit.command

import com.novaco.luxapi.bukkit.command.injector.BukkitMaterialInjector
import com.novaco.luxapi.bukkit.command.injector.BukkitPlayerInjector
import com.novaco.luxapi.bukkit.command.injector.BukkitWorldInjector
import com.novaco.luxapi.bukkit.command.tab.BukkitPlayerTabHandler
import com.novaco.luxapi.commons.command.AbstractCommandManager
import com.novaco.luxapi.commons.command.CommandManager
import com.novaco.luxapi.commons.command.CommandProcessor
import com.novaco.luxapi.commons.command.injector.InjectorRegistry
import com.novaco.luxapi.commons.command.tab.TabRegistry
import org.bukkit.Bukkit
import org.bukkit.command.SimpleCommandMap
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin
import java.lang.reflect.Field

/**
 * Bukkit-specific implementation of the [CommandManager].
 * Responsible for dynamically injecting registered commands directly into the server's
 * internal command map, bypassing the need for static declarations in `plugin.yml`.
 * It also automatically initializes platform-specific argument injectors and tab handlers.
 * * @property plugin The Bukkit plugin instance that is registering the commands.
 */
class BukkitCommandManager(private val plugin: Plugin) : AbstractCommandManager() {

    private val commandMap: SimpleCommandMap

    init {
        commandMap = getBukkitCommandMap()
        // Register platform-specific integrations into the core
        InjectorRegistry.register(BukkitPlayerInjector())
        InjectorRegistry.register(BukkitWorldInjector())
        InjectorRegistry.register(BukkitMaterialInjector())
        TabRegistry.register(Player::class.java, BukkitPlayerTabHandler())
    }

    /**
     * Extracts the [SimpleCommandMap] from the Bukkit server using reflection.
     * This enables runtime registration of commands without server restarts.
     *
     * @return The active [SimpleCommandMap] used by the Bukkit server.
     * @throws CommandMapExtractionException If the reflection operation fails to find or access the command map.
     */
    private fun getBukkitCommandMap(): SimpleCommandMap {
        try {
            val server = Bukkit.getServer()
            val commandMapField: Field = server.javaClass.getDeclaredField("commandMap")
            commandMapField.isAccessible = true
            return commandMapField.get(server) as SimpleCommandMap
        } catch (e: ReflectiveOperationException) {
            throw CommandMapExtractionException("Failed to extract Bukkit CommandMap via reflection", e)
        } catch (e: ClassCastException) {
            throw CommandMapExtractionException("Failed to extract Bukkit CommandMap via reflection", e)
        }
    }

    /**
     * Adds a command to the server's command map, under the plugin's name as the fallback prefix.
     *
     * @param processor The command to add.
     */
    override fun registerToPlatform(processor: CommandProcessor) {
        val info = processor.commandInfo
        val bukkitCommand = BukkitCommandWrapper(
            name = info.name,
            description = info.description,
            usageMessage = "/${info.name}",
            aliases = info.aliases.toList(),
            processor = processor
        )
        commandMap.register(plugin.name.lowercase(), bukkitCommand)
    }
}
