package com.novaco.luxapi.commons.config.gui

import com.novaco.luxapi.commons.config.annotation.OldKey
import org.spongepowered.configurate.objectmapping.ConfigSerializable

/** One visual frame of an animated [ConfigMenuItem] — see [ConfigMenuItem.frames]. */
@ConfigSerializable
class MenuItemFrame {
    @OldKey("type")
    var material: String = "minecraft:stone"
    var name: String = ""
    var lore: MutableList<String> = mutableListOf()
    var customModelData: Int = 0

    /**
     * Old name of [material].
     */
    @Deprecated("Renamed.", ReplaceWith("material"))
    var type: String
        get() = material
        set(value) {
            material = value
        }
}
