package com.novaco.luxapi.commons.gui

/**
 * Represents a functional item displayed within a graphical user interface.
 *
 * [stack] is an escape hatch for a caller that already has a fully-built platform-native item
 * stack (e.g. a Cobblemon `PokemonItem` carrying species/model data) and wants it placed exactly
 * as-is, on top of which [displayName]/[lore] still apply. Typed [Any] because `commons` has no
 * Minecraft/Bukkit dependency and platforms don't share a single `ItemStack` type; each platform's
 * [Gui] implementation casts it to its own native type and falls back to [material] if it doesn't
 * match.
 */
class GuiItem private constructor(
    val material: String?,
    val stack: Any?,
    val displayName: String = "",
    val lore: List<String> = emptyList(),
    val customModelData: Int = 0
) {
    constructor(
        material: String,
        displayName: String = "",
        lore: List<String> = emptyList(),
        customModelData: Int = 0
    ) : this(material, null, displayName, lore, customModelData)

    constructor(
        stack: Any,
        displayName: String = "",
        lore: List<String> = emptyList()
    ) : this(null, stack, displayName, lore, 0)

    var clickHandler: ((GuiClickEvent) -> Unit)? = null

    /**
     * Assigns a click execution block to this specific GUI item.
     */
    fun onClick(handler: (GuiClickEvent) -> Unit): GuiItem {
        this.clickHandler = handler
        return this
    }

    /**
     * How long a player must wait between two clicks on this item, in milliseconds. 0 means no wait.
     */
    var cooldownMillis: Long = 0
        private set

    /**
     * Whether the click handler runs at most once per player until they open the GUI again.
     */
    var isSingleClick: Boolean = false
        private set

    /**
     * Whether the click handler runs away from the main server thread.
     */
    var isAsync: Boolean = false
        private set

    /**
     * Ignores further clicks by the same player for [millis] milliseconds. The wait belongs to the
     * GUI this item is in, so it also holds when that same GUI is closed and opened again.
     */
    fun cooldown(millis: Long): GuiItem {
        require(millis >= 0) { "The cooldown must not be negative" }
        cooldownMillis = millis
        return this
    }

    /**
     * Runs the click handler at most once per player until they open the GUI again. Use it for
     * purchases and other actions a fast double click must not repeat.
     */
    fun singleClick(): GuiItem {
        isSingleClick = true
        return this
    }

    /**
     * Runs the click handler away from the main server thread, for database or web calls. The item
     * can never be taken out of the GUI. Return to the main thread with `LuxAPI.getScheduler().run`
     * before touching the GUI, the player or the world.
     */
    fun async(): GuiItem {
        isAsync = true
        return this
    }

    /**
     * Copies this item with another click handler, leaving the original unchanged.
     */
    internal fun withHandler(handler: (GuiClickEvent) -> Unit): GuiItem {
        val copy = GuiItem(material, stack, displayName, lore, customModelData)
        copy.cooldownMillis = cooldownMillis
        copy.isSingleClick = isSingleClick
        copy.clickHandler = handler
        return copy
    }
}