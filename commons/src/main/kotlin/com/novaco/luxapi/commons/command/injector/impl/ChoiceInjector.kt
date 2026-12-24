package com.novaco.luxapi.commons.command.injector.impl

import com.novaco.luxapi.commons.command.CommandMessages
import com.novaco.luxapi.commons.command.exception.CommandParseException
import com.novaco.luxapi.commons.command.injector.CompletingInjector
import com.novaco.luxapi.commons.command.sender.CommandSender

/**
 * Reads a value from a fixed list, ignoring upper and lower case, and suggests the whole list.
 *
 * @param convertedClass The class of the values.
 * @param choices The values by the lower-case name typed for them.
 */
internal class ChoiceInjector<T : Any>(
    override val convertedClass: Class<T>,
    private val choices: Map<String, T>
) : CompletingInjector<T> {

    /**
     * Converts the word at [index].
     *
     * @throws CommandParseException if the word is missing or not one of the choices.
     */
    override fun instantiate(sender: CommandSender, args: Array<String>, index: Int): T {
        val text = args.getOrNull(index).orEmpty()
        return choices[text.lowercase()] ?: throw CommandParseException(
            CommandMessages.get(
                sender, "invalid_choice", "§cError: '{value}' is not one of: {choices}.",
                mapOf("value" to text, "choices" to choices.keys.joinToString(", "))
            )
        )
    }

    /**
     * Suggests the choices that start with the typed text.
     */
    override fun getSuggestions(sender: CommandSender, args: Array<String>, index: Int): List<String> =
        choices.keys.filter { it.startsWith(args.getOrNull(index).orEmpty(), ignoreCase = true) }
}
