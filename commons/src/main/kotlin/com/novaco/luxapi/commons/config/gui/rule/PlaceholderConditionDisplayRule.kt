package com.novaco.luxapi.commons.config.gui.rule

import com.novaco.luxapi.commons.chat.placeholder.PlaceholderManager
import com.novaco.luxapi.commons.config.annotation.OldKey
import com.novaco.luxapi.commons.config.gui.ConfigMenuItem
import com.novaco.luxapi.commons.config.gui.ItemDisplayRule
import com.novaco.luxapi.commons.player.LuxPlayer
import org.spongepowered.configurate.objectmapping.ConfigSerializable

/**
 * Compares [placeholder], resolved for the viewer, with [expected] and swaps to [elseItem]
 * (or hides, if unset) on a mismatch. Lets server owners gate on their own plugin's state via a
 * placeholder instead of writing Kotlin. Registered under id `"placeholder_equals"`.
 */
@ConfigSerializable
class PlaceholderConditionDisplayRule : ItemDisplayRule {

    var placeholder: String = ""
    @OldKey("equals")
    var expected: String = ""
    var elseItem: ConfigMenuItem? = null

    /**
     * Old name of [expected].
     */
    @Deprecated("Renamed.", ReplaceWith("expected"))
    var equals: String
        get() = expected
        set(value) {
            expected = value
        }

    override fun id(): String = "placeholder_equals"

    override fun resolve(player: LuxPlayer, current: ConfigMenuItem): ConfigMenuItem? {
        val resolved = PlaceholderManager.replace(player, placeholder)
        return if (resolved == expected) current else elseItem
    }
}
