package com.novaco.luxapi.commons.command

import com.novaco.luxapi.commons.command.annotation.Arg
import com.novaco.luxapi.commons.command.annotation.TabComplete
import com.novaco.luxapi.commons.command.exception.CommandParseException
import com.novaco.luxapi.commons.command.injector.CompletingInjector
import com.novaco.luxapi.commons.command.injector.InjectorRegistry
import com.novaco.luxapi.commons.command.sender.CommandSender
import com.novaco.luxapi.commons.command.tab.TabHandler
import com.novaco.luxapi.commons.command.tab.TabRegistry
import java.lang.reflect.Method

/**
 * One argument of a command method.
 *
 * @param method The command method.
 * @param index The position of the parameter in [method].
 */
internal class CommandParameter(method: Method, index: Int) {

    private val rawType: Class<*> = method.parameterTypes[index]
    private val type: Class<out Any> = rawType.kotlin.javaObjectType
    private val arg: Arg? = method.parameterAnnotations[index].filterIsInstance<Arg>().firstOrNull()
    private val tabHandler: TabHandler? by lazy {
        method.parameterAnnotations[index].filterIsInstance<TabComplete>()
            .firstOrNull()?.value?.java?.getDeclaredConstructor()?.newInstance()
    }

    val name: String = arg?.name ?: defaultName()
    val default: String? = arg?.default?.takeIf { it.isNotEmpty() }
    val greedy: Boolean = arg?.greedy == true
    val required: Boolean = arg == null || (default == null && !arg.optional)

    /** True when the injector decides what a missing value means, which only applies without [Arg]. */
    val injectsMissing: Boolean = arg == null

    /** True when a null from the injector is passed on, so a nullable parameter can receive it. */
    val passesNull: Boolean = arg == null && !rawType.isPrimitive

    /** The argument as shown in usage messages, e.g. `<player>` or `[amount=1]`. */
    val usage: String = buildString {
        append(if (required) '<' else '[').append(name)
        if (greedy) append("...")
        if (default != null) append('=').append(default)
        append(if (required) '>' else ']')
    }

    init {
        require(required || default != null || !rawType.isPrimitive) {
            "Argument '$name' of ${method.name} is optional without a default, so its type must be nullable."
        }
    }

    /**
     * Splits the text of a greedy argument the way its type expects: one value for a `String`,
     * separate words for anything else.
     */
    fun greedyValues(words: List<String>): List<String> =
        if (type == String::class.java) listOf(words.joinToString(" ")) else words

    /**
     * Converts the value at [index].
     *
     * @return The converted value, or null if the injector could not convert it.
     * @throws CommandParseException if the value is not valid.
     */
    fun inject(sender: CommandSender, values: List<String>, index: Int): Any? {
        val injector = InjectorRegistry.getInjector(type)
            ?: throw IllegalStateException("No ArgumentInjector found for type: ${type.simpleName}")
        return injector.instantiate(sender, values.toTypedArray(), index)
    }

    /**
     * Suggests complete values for the last element of [values].
     */
    fun suggest(sender: CommandSender, values: List<String>): List<String> {
        val typed = values.toTypedArray()
        tabHandler?.let { return it.getSuggestions(sender, typed) }
        arg?.suggestions?.takeIf { it.isNotEmpty() }?.let { return it.asList() }
        TabRegistry.getHandler(type)?.let { return it.getSuggestions(sender, typed) }
        return (InjectorRegistry.getInjector(type) as? CompletingInjector<*>)
            ?.getSuggestions(sender, typed, typed.lastIndex)
            .orEmpty()
    }

    private fun defaultName(): String = when {
        type.simpleName.endsWith("Player") -> "player"
        Number::class.java.isAssignableFrom(type) -> "number"
        type == String::class.java -> "text"
        type == Boolean::class.javaObjectType -> "true|false"
        else -> type.simpleName.lowercase()
    }
}
