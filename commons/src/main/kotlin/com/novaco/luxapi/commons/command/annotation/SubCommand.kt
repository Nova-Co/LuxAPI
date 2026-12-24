package com.novaco.luxapi.commons.command.annotation

/**
 * Marks a method as a sub-command, or a class as a group of sub-commands.
 *
 * On a class, the name and permission apply to every sub-command inside it. Pass an instance of the
 * class as a group when registering the command.
 *
 * @property name The word typed after the command. Use spaces for nested sub-commands, e.g.
 * `"npc edit"`. An empty name marks the method that runs when no sub-command is typed.
 * @property aliases Alternatives for the last word of [name].
 * @property permission The permission needed to run and to see this sub-command. Empty for none.
 * @property description A short text shown in the list of sub-commands.
 */
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
annotation class SubCommand(
    val name: String,
    val aliases: Array<String> = [],
    val permission: String = "",
    val description: String = ""
)
