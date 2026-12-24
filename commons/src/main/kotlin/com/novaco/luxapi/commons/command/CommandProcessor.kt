package com.novaco.luxapi.commons.command

import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.command.annotation.Command
import com.novaco.luxapi.commons.command.exception.CommandParseException
import com.novaco.luxapi.commons.command.sender.CommandSender
import com.novaco.luxapi.commons.permission.LuxPermissions
import com.novaco.luxapi.commons.reflection.DirectInvoker
import org.slf4j.LoggerFactory
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method

/**
 * Runs the methods of one annotated command class: finds the method for the typed words, checks
 * permissions, converts the arguments and reports mistakes to the sender.
 *
 * @param commandInstance The object whose class has [Command].
 * @param groups Objects whose class has [com.novaco.luxapi.commons.command.annotation.SubCommand],
 * each adding its sub-commands to this command.
 */
class CommandProcessor @JvmOverloads constructor(
    private val commandInstance: Any,
    groups: List<Any> = emptyList()
) {

    private companion object {
        val logger = LoggerFactory.getLogger(CommandProcessor::class.java)
    }

    val commandInfo: Command = commandInstance.javaClass.getAnnotation(Command::class.java)
        ?: throw IllegalArgumentException("Class ${commandInstance.javaClass.simpleName} is missing the @Command annotation.")

    private val tree = CommandTree(commandInstance, groups)

    /**
     * The sub-command methods by their full path, e.g. `"npc edit"`. Aliases have their own entries.
     * Changing this map has no effect on the command.
     */
    val subCommands: MutableMap<String, Method> = tree.methods.toMutableMap()

    init {
        LuxPermissions.declare(commandInfo.permission)
        tree.endpoints.flatMap { it.permissions }.distinct().forEach { LuxPermissions.declare(it) }
    }

    /**
     * Tells whether the sender may run at least one part of this command. Platforms use it to hide
     * the command from everyone else.
     *
     * @param sender The sender to check.
     */
    fun canUse(sender: CommandSender): Boolean =
        hasCommandPermission(sender) && tree.endpoints.any { it.isAllowed(sender) }

    /**
     * Runs the method that matches the typed words.
     *
     * @param sender The sender who typed the command.
     * @param args The words after the command name.
     */
    fun process(sender: CommandSender, args: Array<String>) {
        try {
            if (!hasCommandPermission(sender)) {
                throw CommandParseException(
                    CommandMessages.get(sender, "no_permission", "§cYou do not have permission to execute this command.")
                )
            }
            dispatch(sender, tree.match(args.asList()))
        } catch (e: CommandParseException) {
            sender.sendMessage(e.errorMessage)
        } catch (e: Exception) {
            logger.error("Unexpected exception while executing command '{}'", commandInfo.name, e)
            sender.sendMessage(CommandMessages.get(sender, "unexpected_error", "§cAn unexpected error occurred."))
        }
    }

    /**
     * Suggests completions for the last word of [args], leaving out sub-commands the sender may not
     * use. Platforms still have to filter the result by what is typed, e.g. with
     * [com.novaco.luxapi.commons.command.tab.TabUtils.filter].
     *
     * @param sender The sender who is typing.
     * @param args The words typed so far. The last one may be empty.
     * @return Texts that can replace the last word.
     */
    fun getSuggestions(sender: CommandSender, args: Array<String>): List<String> {
        return try {
            if (hasCommandPermission(sender)) suggest(sender, args.asList().ifEmpty { listOf("") }) else emptyList()
        } catch (e: Exception) {
            logger.error("Failed to suggest completions for command '{}'", commandInfo.name, e)
            emptyList()
        }
    }

    private fun suggest(sender: CommandSender, words: List<String>): List<String> {
        val match = tree.match(words.dropLast(1))
        val names = if (match.rest.isEmpty()) {
            match.node.children.filterValues { it.allowed(sender).isNotEmpty() }.keys
                .filter { it.startsWith(words.last(), ignoreCase = true) }
        } else {
            emptyList()
        }
        val values = match.node.endpoints
            .filter { it.isAllowed(sender) }
            .flatMap { it.suggest(sender, match.rest + words.last()) }
        return (names + values).distinct()
    }

    private fun hasCommandPermission(sender: CommandSender): Boolean =
        commandInfo.permission.isEmpty() || sender.hasPermission(commandInfo.permission)

    private fun dispatch(sender: CommandSender, match: CommandTree.Match) {
        val node = match.node
        if (node.endpoints.isEmpty()) return listSubCommands(sender, match)

        val allowed = node.endpoints.filter { it.isAllowed(sender) }
        if (allowed.isEmpty()) throw noSubCommandPermission(sender)

        val endpoint = choose(allowed, match.rest)
        when {
            endpoint != null -> run(sender, endpoint, match.rest)
            node.children.isNotEmpty() && allowed.all { it.parameterCount == 0 } -> listSubCommands(sender, match)
            else -> {
                sender.sendMessage(CommandMessages.get(sender, "too_many_arguments", "§cError: Too many arguments."))
                allowed.forEach { sendUsage(sender, it) }
            }
        }
    }

    /**
     * Picks the overload for the number of typed arguments: an exact match first, then one whose
     * defaults cover the rest, then the closest one that needs more.
     */
    private fun choose(endpoints: List<CommandEndpoint>, words: List<String>): CommandEndpoint? {
        return endpoints.firstOrNull { it.count(words) == it.parameterCount }
            ?: endpoints.lastOrNull { it.accepts(it.count(words)) }
            ?: endpoints.lastOrNull { it.count(words) <= it.parameterCount }
    }

    private fun run(sender: CommandSender, endpoint: CommandEndpoint, words: List<String>) {
        endpoint.checkSender(sender)
        val values = try {
            endpoint.bind(sender, words)
        } catch (e: CommandParseException) {
            sender.sendMessage(e.errorMessage)
            sendUsage(sender, endpoint)
            return
        }
        if (!endpoint.async) return invoke(sender, endpoint, values) { it() }

        val scheduler = LuxAPI.getScheduler()
        scheduler.runAsync {
            invoke(sender, endpoint, values) { report -> scheduler.run { report() } }
        }
    }

    /**
     * Calls the method. Problems are sent to the sender from inside [report], which decides the
     * thread.
     */
    private fun invoke(
        sender: CommandSender,
        endpoint: CommandEndpoint,
        values: Array<Any?>,
        report: (() -> Unit) -> Unit
    ) {
        try {
            DirectInvoker.invoke(endpoint.method, endpoint.target, values)
        } catch (e: InvocationTargetException) {
            val cause = e.cause
            val rejected = endpoint.rejectedNull(sender, cause, values)
            when {
                cause is CommandParseException -> report { sender.sendMessage(cause.errorMessage) }
                rejected != null -> report {
                    sender.sendMessage(rejected)
                    sendUsage(sender, endpoint)
                }
                else -> {
                    logger.error("Unhandled exception while executing command '{}'", commandInfo.name, cause)
                    report {
                        sender.sendMessage(
                            CommandMessages.get(sender, "internal_error", "§cAn internal error occurred while executing this command.")
                        )
                    }
                }
            }
        }
    }

    private fun listSubCommands(sender: CommandSender, match: CommandTree.Match) {
        val available = match.node.allowed(sender).filter { it.path.isNotEmpty() }
        if (available.isEmpty()) throw noSubCommandPermission(sender)

        match.rest.firstOrNull()?.let {
            sender.sendMessage(
                CommandMessages.get(sender, "unknown_subcommand", "§cUnknown sub-command '{input}'.", mapOf("input" to it))
            )
        }
        sender.sendMessage(CommandMessages.get(sender, "subcommands", "§7Available sub-commands:"))
        available.sortedBy { it.path.joinToString(" ") }.forEach { endpoint ->
            val usage = endpoint.usage(commandInfo.name)
            sender.sendMessage(
                if (endpoint.description.isEmpty()) {
                    CommandMessages.get(sender, "subcommand", "§e{usage}", mapOf("usage" to usage))
                } else {
                    CommandMessages.get(
                        sender, "subcommand_described", "§e{usage} §7- {description}",
                        mapOf("usage" to usage, "description" to endpoint.description)
                    )
                }
            )
        }
    }

    private fun sendUsage(sender: CommandSender, endpoint: CommandEndpoint) {
        sender.sendMessage(
            CommandMessages.get(sender, "usage", "§7Usage: {usage}", mapOf("usage" to endpoint.usage(commandInfo.name)))
        )
    }

    private fun noSubCommandPermission(sender: CommandSender) = CommandParseException(
        CommandMessages.get(sender, "no_subcommand_permission", "§cYou do not have permission for this sub-command.")
    )
}
