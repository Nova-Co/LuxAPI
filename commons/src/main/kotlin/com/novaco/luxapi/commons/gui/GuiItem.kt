package com.novaco.luxapi.commons.gui

import com.novaco.luxapi.commons.player.LuxPlayer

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
     * Stack size displayed for this item, from 1 to 64. Defaults to 1.
     */
    var amount: Int = 1
        private set

    /**
     * Whether the item displays the enchantment glint effect.
     */
    var isGlowing: Boolean = false
        private set

    /**
     * Base64 skin texture value applied when the item is a player head, or null if none.
     */
    var skullTexture: String? = null
        private set

    /**
     * How long a player must wait between two clicks on this item, in milliseconds. 0 means no wait.
     */
    var cooldownMillis: Long = 0
        private set

    /**
     * Optional callback invoked when a player clicks this item while its cooldown is still active,
     * receiving the player and the remaining time in milliseconds.
     */
    var onCooldownHandler: ((LuxPlayer, Long) -> Unit)? = null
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
     * Sets the stack size displayed for this item.
     *
     * @param count Stack size from 1 to 64.
     */
    fun amount(count: Int): GuiItem {
        require(count in 1..64) { "The item amount must be between 1 and 64" }
        amount = count
        return this
    }

    /**
     * Controls whether this item displays the enchantment glint effect.
     */
    fun glowing(glowing: Boolean = true): GuiItem {
        isGlowing = glowing
        return this
    }

    /**
     * Sets a base64 skin texture value for a player head item.
     * Ignored when the underlying item is not a player head or the value is not a valid skin.
     */
    fun skullTexture(base64Texture: String): GuiItem {
        skullTexture = base64Texture
        return this
    }

    /**
     * Ignores further clicks by the same player for [millis] milliseconds. The wait belongs to the
     * GUI this item is in, so it also holds when that same GUI is closed and opened again.
     */
    fun cooldown(millis: Long): GuiItem {
        require(millis >= 0) { "The cooldown must not be negative" }
        cooldownMillis = millis
        onCooldownHandler = null
        return this
    }

    /**
     * Ignores further clicks by the same player for [millis] milliseconds and calls [onCooldown]
     * with the player and the remaining milliseconds whenever a click is blocked by the cooldown.
     */
    fun cooldown(millis: Long, onCooldown: (LuxPlayer, Long) -> Unit): GuiItem {
        require(millis >= 0) { "The cooldown must not be negative" }
        cooldownMillis = millis
        onCooldownHandler = onCooldown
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
        copy.amount = amount
        copy.isGlowing = isGlowing
        copy.skullTexture = skullTexture
        copy.cooldownMillis = cooldownMillis
        copy.onCooldownHandler = onCooldownHandler
        copy.isSingleClick = isSingleClick
        copy.isAsync = isAsync
        copy.clickHandler = handler
        return copy
    }
}
