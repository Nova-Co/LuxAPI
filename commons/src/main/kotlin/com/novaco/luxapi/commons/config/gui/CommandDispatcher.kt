package com.novaco.luxapi.commons.config.gui

import com.novaco.luxapi.commons.player.LuxPlayer

/**
 * Runs commands for the click action
 * [com.novaco.luxapi.commons.config.gui.action.ExecuteCommandsClickAction]. LuxAPI does not come with one: set
 * [ConfigGuiRegistries.commandDispatcher] yourself.
 */
fun interface CommandDispatcher {
    /**
     * Runs [command] as [player].
     */
    fun dispatch(player: LuxPlayer, command: String)
}
