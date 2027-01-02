package com.novaco.luxapi.testing

import com.novaco.luxapi.commons.gui.ClickType
import com.novaco.luxapi.commons.gui.GuiItem

/**
 * What one player sees while they have a GUI open. Get it from [FakeLuxPlayer.screen].
 */
class FakeScreen internal constructor(
    internal val gui: FakeGui,
    private val player: FakeLuxPlayer,
    private val surface: Map<Int, GuiItem>
) {

    /**
     * The title as it was set, with color codes still in it.
     */
    val title: String get() = gui.title

    /**
     * The number of rows, from 1 to 6.
     */
    val rows: Int get() = gui.rows

    /**
     * The page this player is on, counted from 0.
     */
    val page: Int get() = gui.getCurrentPage(player)

    /**
     * A copy of the items on the screen, by slot. It holds what was really drawn, so a change that
     * still needs a refresh is not in it.
     */
    val items: Map<Int, GuiItem> get() = surface.toSortedMap()

    /**
     * Clicks a slot. An empty slot does nothing.
     *
     * @return Whether the player could take the item out of the GUI.
     * @throws IllegalArgumentException If [slot] is outside the GUI.
     * @throws IllegalStateException If the player no longer has this screen open.
     */
    @JvmOverloads
    fun click(slot: Int, type: ClickType = ClickType.LEFT): Boolean {
        val lastSlot = rows * 9 - 1
        require(slot in 0..lastSlot) { "Slot $slot is outside the GUI '$title', whose slots are 0 to $lastSlot" }
        check(player.screen === this) { "${player.name} no longer has the GUI '$title' open" }
        return gui.click(player, slot, type)
    }

    /**
     * Clicks a slot (`0..8` hotbar, `9..35` main inventory) in the player's own inventory while
     * this screen is open.
     *
     * @return Whether the player could move the item within their own inventory.
     * @throws IllegalArgumentException If [slot] is outside `0..35`.
     * @throws IllegalStateException If the player no longer has this screen open.
     */
    @JvmOverloads
    fun clickPlayerInventory(slot: Int, type: ClickType = ClickType.LEFT): Boolean {
        require(slot in 0..35) { "Player inventory slot $slot must be between 0 and 35" }
        check(player.screen === this) { "${player.name} no longer has the GUI '$title' open" }
        return gui.clickPlayerInventory(player, slot, type)
    }

    /**
     * Closes the screen as the Escape key does. Does nothing if it is not open anymore.
     */
    fun close() {
        if (player.screen === this) player.closeInventory()
    }
}
