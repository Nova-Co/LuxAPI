package com.novaco.luxapi.bukkit.command.injector

import com.novaco.luxapi.commons.command.CommandMessages
import com.novaco.luxapi.commons.command.exception.CommandParseException
import com.novaco.luxapi.commons.command.sender.CommandSender

/**
 * Reads the name at [index] and looks it up with [find].
 *
 * @param kind What is looked up, such as `world`. The language keys are `missing_<kind>` and
 * `<kind>_not_found`, and `{<kind>}` in the second text is the typed name.
 * @param missing The default text when no name was typed.
 * @param notFound The default text when [find] returns null.
 * @throws CommandParseException If the name is missing or unknown.
 */
internal fun <T : Any> findNamed(
    sender: CommandSender,
    args: Array<String>,
    index: Int,
    kind: String,
    missing: String,
    notFound: String,
    find: (String) -> T?
): T {
    val name = args.getOrNull(index)
        ?: throw CommandParseException(CommandMessages.get(sender, "missing_$kind", missing))

    return find(name)
        ?: throw CommandParseException(CommandMessages.get(sender, "${kind}_not_found", notFound, mapOf(kind to name)))
}

/** Returns the [names] that start with the text typed at [index], in any letter case. */
internal fun suggestNames(names: List<String>, args: Array<String>, index: Int): List<String> {
    val partial = args.getOrNull(index)?.lowercase() ?: ""
    return names.filter { it.lowercase().startsWith(partial) }
}
