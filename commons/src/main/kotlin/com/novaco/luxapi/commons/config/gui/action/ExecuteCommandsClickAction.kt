package com.novaco.luxapi.commons.config.gui.action

import com.novaco.luxapi.commons.chat.placeholder.PlaceholderManager
import com.novaco.luxapi.commons.config.gui.ClickAction
import com.novaco.luxapi.commons.config.gui.ConfigGuiRegistries
import com.novaco.luxapi.commons.gui.GuiClickEvent
import org.spongepowered.configurate.objectmapping.ConfigSerializable

/**
 * Runs a list of commands for the clicking player. Registered under id `"commands"`.
 *
 * Set [ConfigGuiRegistries.commandDispatcher] first. Without it, this action does nothing.
 */
@ConfigSerializable
class ExecuteCommandsClickAction : ClickAction {

    var commands: MutableList<String> = mutableListOf()

    override fun id(): String = "commands"

    override fun handle(event: GuiClickEvent): Boolean {
        val dispatcher = ConfigGuiRegistries.commandDispatcher ?: return true
        commands.forEach { command ->
            dispatcher.dispatch(event.player, PlaceholderManager.replace(event.player, command))
        }
        return true
    }
}
