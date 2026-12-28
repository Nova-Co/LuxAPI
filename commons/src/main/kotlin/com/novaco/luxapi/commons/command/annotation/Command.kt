package com.novaco.luxapi.commons.command.annotation

/**
 * Marks a class as a registrable command.
 *
 * @property name The primary name of the command.
 * @property aliases Alternative names for the command.
 * @property permission The permission node required to use this command.
 * @property description A brief description of the command's behavior.
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
annotation class Command(
    val name: String,
    val aliases: Array<String> = [],
    val permission: String = "",
    val description: String = "No description provided."
)