package com.novaco.luxapi.commons.command.injector.impl

import com.novaco.luxapi.commons.command.CommandMessages
import com.novaco.luxapi.commons.command.exception.CommandParseException
import com.novaco.luxapi.commons.command.injector.ArgumentInjector
import com.novaco.luxapi.commons.command.sender.CommandSender

/**
 * Reads one kind of number.
 *
 * @param convertedClass The boxed number class.
 * @param parse Converts the typed text, returning null when it is not a valid number.
 */
internal class NumberInjector<T : Number>(
    override val convertedClass: Class<T>,
    private val parse: (String) -> T?
) : ArgumentInjector<T> {

    /**
     * Converts the word at [index].
     *
     * @throws CommandParseException if the word is missing or not a number.
     */
    override fun instantiate(sender: CommandSender, args: Array<String>, index: Int): T {
        val text = args.getOrNull(index) ?: throw CommandParseException(
            CommandMessages.get(sender, "missing_number", "§cError: Please specify a number.")
        )
        return parse(text) ?: throw CommandParseException(
            CommandMessages.get(sender, "invalid_number", "§cError: '{value}' is not a valid number!", mapOf("value" to text))
        )
    }
}
