package com.novaco.luxapi.commons.config.gui

import com.novaco.luxapi.commons.registry.Registry

/**
 * Names menus so [OpenMenuClickAction][com.novaco.luxapi.commons.config.gui.action.OpenMenuClickAction] (and [MenuNavigator] generally) can reference one
 * by id instead of holding an object reference. Register each
 * menu once after loading it, e.g. `MenuRegistry.register("hub", hubMenuConfig)`.
 */
object MenuRegistry {

    private val menus = Registry<String, ConfigMenu>()

    /**
     * Registers [menu] under [id], replacing an earlier one.
     */
    fun register(id: String, menu: ConfigMenu) {
        menus.register(id, menu)
    }

    /**
     * Finds a menu by its id. Returns null if there is none.
     */
    fun get(id: String): ConfigMenu? = menus.get(id)
}
