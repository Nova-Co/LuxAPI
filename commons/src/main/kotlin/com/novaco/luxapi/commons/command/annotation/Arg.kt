package com.novaco.luxapi.commons.command.annotation

/**
 * Describes one argument of a command method. Arguments without this annotation are required.
 *
 * ```kotlin
 * @SubCommand("give")
 * fun give(
 *     sender: CommandSender,
 *     @Arg("player") target: LuxPlayer,
 *     @Arg("amount", default = "1") amount: Int,
 *     @Arg("reason", optional = true, greedy = true) reason: String?
 * )
 * ```
 *
 * @property name The name shown in usage messages.
 * @property default The text used when the argument is left out, read the same way as typed text.
 * Empty means there is no default.
 * @property optional Allows the argument to be left out. Without a [default] the method receives
 * null, so the parameter must be nullable.
 * @property greedy Takes the rest of the line. Only the last argument can be greedy. A `String`
 * receives the text as one value; a custom injector receives the remaining words.
 * @property suggestions Fixed values offered on tab completion.
 */
@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
annotation class Arg(
    val name: String,
    val default: String = "",
    val optional: Boolean = false,
    val greedy: Boolean = false,
    val suggestions: Array<String> = []
)
