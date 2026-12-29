package com.novaco.luxapi.commons.config.gui

import com.novaco.luxapi.commons.config.type.ConfigItemStack
import com.novaco.luxapi.commons.player.LuxPlayer

/**
 * Gives items to players for the click action
 * [com.novaco.luxapi.commons.config.gui.action.GiveItemClickAction]. LuxAPI does not come with one: set
 * [ConfigGuiRegistries.itemGiver] yourself.
 */
fun interface ItemGiver {
    /**
     * Gives [item] to [player].
     */
    fun give(player: LuxPlayer, item: ConfigItemStack)
}
