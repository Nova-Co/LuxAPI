package com.novaco.luxapi.commons.command

import com.novaco.luxapi.commons.command.annotation.Async
import com.novaco.luxapi.commons.command.exception.CommandParseException
import com.novaco.luxapi.commons.command.sender.CommandSender
import com.novaco.luxapi.commons.player.LuxPlayer
import java.lang.reflect.Method

/**
 * One command method that can be run, with everything needed to call it.
 *
 * @property target The object the method belongs to.
 * @property method The method to call.
 * @property path The sub-command words that lead to it, empty for the main method.
 * @property permissions Every permission needed to run it, apart from the command's own.
 * @property description The text shown next to it in the list of sub-commands.
 */
internal class CommandEndpoint(
    val target: Any,
    val method: Method,
    val path: List<String>,
    val permissions: List<String>,
    val description: String
) {

    private val senderType: Class<*> = method.parameterTypes[0]
    private val parameters: List<CommandParameter> =
        (1 until method.parameterCount).map { CommandParameter(method, it) }
    private val greedy: CommandParameter? = parameters.lastOrNull()?.takeIf { it.greedy }
    private val valueLimit: Int = if (greedy == null) Int.MAX_VALUE else parameters.lastIndex
    private val requiredCount: Int = parameters.count { it.required }

    val async: Boolean = method.isAnnotationPresent(Async::class.java) ||
        method.declaringClass.isAnnotationPresent(Async::class.java)
    val parameterCount: Int = parameters.size

    init {
        require(parameters.dropLast(1).none { it.greedy }) {
            "Only the last argument of ${method.name} can be greedy."
        }
        require(parameters.dropWhile { it.required }.none { it.required }) {
            "Required arguments of ${method.name} must come before optional ones."
        }
        method.trySetAccessible()
    }

    /**
     * Checks every permission in [permissions].
     */
    fun isAllowed(sender: CommandSender): Boolean = permissions.all { sender.hasPermission(it) }

    /**
     * Returns the full line to type, e.g. `/shop npc edit <name> [amount=1]`.
     */
    fun usage(commandName: String): String =
        (listOf("/$commandName") + path + parameters.map { it.usage }).joinToString(" ")

    /**
     * Counts the arguments in [words], where a greedy argument counts as one.
     */
    fun count(words: List<String>): Int {
        val read = CommandWords.read(words, valueLimit)
        return read.values.size + if (read.rest.isEmpty()) 0 else 1
    }

    /**
     * Tells whether the method can be called with [count] arguments.
     */
    fun accepts(count: Int): Boolean = count in requiredCount..parameterCount

    /**
     * Checks that the method can be run by this kind of sender.
     *
     * @throws CommandParseException if it cannot.
     */
    fun checkSender(sender: CommandSender) {
        if (senderType.isInstance(sender)) return
        throw CommandParseException(
            if (LuxPlayer::class.java.isAssignableFrom(senderType) && sender !is LuxPlayer) {
                CommandMessages.get(sender, "players_only", "§cThis command can only be executed by a player.")
            } else {
                CommandMessages.get(sender, "wrong_sender", "§cThis command cannot be executed from here.")
            }
        )
    }

    /**
     * Converts [words] into the values the method is called with.
     *
     * @throws CommandParseException if a value is missing or not valid.
     */
    fun bind(sender: CommandSender, words: List<String>): Array<Any?> {
        val read = CommandWords.read(words, valueLimit)
        val values = read.values.toMutableList()
        if (greedy != null && read.rest.isNotEmpty()) values += greedy.greedyValues(read.rest)

        val result = arrayOfNulls<Any>(parameterCount + 1)
        result[0] = sender
        parameters.forEachIndexed { index, parameter ->
            result[index + 1] = value(sender, parameter, values, index)
        }
        return result
    }

    private fun value(
        sender: CommandSender,
        parameter: CommandParameter,
        values: MutableList<String>,
        index: Int
    ): Any? {
        val typed = index < values.size
        if (!typed && parameter.default != null) {
            values += if (parameter.greedy) parameter.greedyValues(parameter.default.split(" ")) else listOf(parameter.default)
        } else if (!typed && !parameter.required) {
            values += ""
            return null
        } else if (!typed && !parameter.injectsMissing) {
            throw missing(sender, parameter)
        }

        val value = parameter.inject(sender, values, index)
        if (value == null && !parameter.passesNull) {
            throw if (typed) invalid(sender, parameter, values[index]) else missing(sender, parameter)
        }
        if (index >= values.size) values += ""
        return value
    }

    /**
     * Recognises the error raised when a value that could not be converted reached a parameter that
     * does not accept null.
     *
     * @return The message for the sender, or null if [error] came from the method body.
     */
    fun rejectedNull(sender: CommandSender, error: Throwable?, values: Array<Any?>): String? {
        val prefix = "Parameter specified as non-null is null: method ${method.declaringClass.name}.${method.name},"
        if (error !is NullPointerException || error.message?.startsWith(prefix) != true) return null
        val rejected = parameters.filterIndexed { index, it -> it.passesNull && values[index + 1] == null }.firstOrNull()
        return rejected?.let { missing(sender, it).errorMessage }
    }

    /**
     * Suggests completions for the last word of [words].
     */
    fun suggest(sender: CommandSender, words: List<String>): List<String> {
        val partial = CommandWords.readPartial(words, valueLimit)
        val parameter = parameters.getOrNull(partial.values.size) ?: return emptyList()
        val typed = when (partial.typing) {
            CommandWords.Typing.FINISHED -> return emptyList()
            CommandWords.Typing.GREEDY -> parameter.greedyValues(partial.currentWords)
            else -> listOf(partial.current)
        }
        val suggestions = parameter.suggest(sender, partial.values + typed)
        return if (typed.size > 1) suggestions else suggestions.mapNotNull { completion(it, partial) }
    }

    /**
     * Turns a complete value into the text that replaces the last typed word.
     */
    private fun completion(value: String, partial: CommandWords.Partial): String? {
        val quoted = partial.typing == CommandWords.Typing.QUOTED
        val doneLength = partial.current.lastIndexOf(' ') + 1
        val remaining = when {
            partial.currentWords.size == 1 -> value
            value.startsWith(partial.current, ignoreCase = true) -> value.substring(doneLength)
            else -> return null
        }
        val opening = if (partial.currentWords.size == 1) "\"" else ""
        return when {
            quoted -> "$opening$remaining\""
            partial.typing == CommandWords.Typing.PLAIN && ' ' in value -> "\"$value\""
            else -> remaining
        }
    }

    private fun missing(sender: CommandSender, parameter: CommandParameter) = CommandParseException(
        CommandMessages.get(
            sender, "missing_argument", "§cError: Missing or invalid argument '{name}'.", mapOf("name" to parameter.name)
        )
    )

    private fun invalid(sender: CommandSender, parameter: CommandParameter, value: String) = CommandParseException(
        CommandMessages.get(
            sender, "invalid_argument", "§cError: '{value}' is not a valid {name}.",
            mapOf("name" to parameter.name, "value" to value)
        )
    )
}
