package com.novaco.luxapi.commons.config.gui.action

import com.novaco.luxapi.commons.config.gui.ClickAction
import com.novaco.luxapi.commons.config.gui.ConfigGuiRegistries
import com.novaco.luxapi.commons.config.type.ConfigItemStack
import com.novaco.luxapi.commons.gui.GuiClickEvent
import org.spongepowered.configurate.objectmapping.ConfigSerializable

/**
 * Hands the clicking player a physical copy of [item]. Registered under id `"give_item"`.
 *
 * Set [ConfigGuiRegistries.itemGiver] first. Without it, this action does nothing.
 */
@ConfigSerializable
class GiveItemClickAction : ClickAction {

    var item: ConfigItemStack = ConfigItemStack()

    override fun id(): String = "give_item"

    override fun handle(event: GuiClickEvent): Boolean {
        ConfigGuiRegistries.itemGiver?.give(event.player, item)
        return true
    }
}
