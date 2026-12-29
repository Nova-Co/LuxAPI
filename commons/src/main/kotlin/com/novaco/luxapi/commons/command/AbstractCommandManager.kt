package com.novaco.luxapi.commons.command

import com.novaco.luxapi.commons.command.annotation.Command
import java.util.concurrent.ConcurrentHashMap

/**
 * The base implementation of the Command Manager.
 * It stores and organizes commands, waiting for platform-specific
 * modules (Fabric/NeoForge) to register them into the game engine.
 */
abstract class AbstractCommandManager : CommandManager {

    protected val registeredCommands = ConcurrentHashMap<String, CommandProcessor>()

    /**
     * Registers a command instance by wrapping it in a CommandProcessor.
     *
     * @param commandInstance An object annotated with [Command].
     */
    override fun register(commandInstance: Any) = register(commandInstance, *emptyArray())

    /**
     * Registers a command whose sub-commands are spread over several classes.
     *
     * @param command An object annotated with [Command].
     * @param groups Objects whose class is annotated with
     * [com.novaco.luxapi.commons.command.annotation.SubCommand]. The name and permission of that
     * annotation apply to every sub-command in the class.
     */
    fun register(command: Any, vararg groups: Any) {
        val processor = CommandProcessor(command, groups.asList())
        val annotation = processor.commandInfo

        registeredCommands[annotation.name.lowercase()] = processor

        registerToPlatform(processor)
    }

    /**
     * Abstract method to be implemented by Fabric/NeoForge modules.
     * This handles the actual registration into the Minecraft command dispatcher.
     *
     * @param processor The prepared CommandProcessor containing all logic.
     */
    abstract fun registerToPlatform(processor: CommandProcessor)

    /**
     * Retrieves a processor for a specific command name.
     * * @param name The command name (e.g., "luxapi").
     * @return The CommandProcessor if found, otherwise null.
     */
    fun getCommand(name: String): CommandProcessor? {
        return registeredCommands[name.lowercase()]
    }

    /**
     * Returns a copy of all registered command names, in lowercase. Commands registered later are
     * not added to it.
     */
    fun getRegisteredCommandNames(): Set<String> {
        return HashSet(registeredCommands.keys)
    }
}