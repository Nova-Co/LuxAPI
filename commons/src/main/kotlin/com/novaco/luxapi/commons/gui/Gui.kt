package com.novaco.luxapi.commons.gui

import com.novaco.luxapi.commons.player.LuxPlayer

/**
 * Represents a cross-platform graphical user interface container.
 */
interface Gui {

    /**
     * Opens this graphical user interface for the specified player.
     */
    fun open(player: LuxPlayer)

    /**
     * Opens this GUI as soon as [player] has no other container open. If they are already idle, it
     * opens immediately; otherwise it waits until their current container closes, cancelling
     * automatically if [timeoutMillis] elapses, the player disconnects, or another GUI is opened or
     * queued for them.
     */
    fun openWhenIdle(player: LuxPlayer, timeoutMillis: Long = 10_000L) {
        open(player)
    }

    /**
     * Closes this graphical user interface for the specified player.
     */
    fun close(player: LuxPlayer)

    /**
     * Updates or sets a specific item in the graphical user interface.
     */
    fun setItem(slot: Int, item: GuiItem)

    /**
     * Removes any static item at [slot] and clears it on every active view.
     * Slots outside the GUI or owned by a paged pane are ignored.
     */
    fun removeItem(slot: Int) {}

    /**
     * Removes every static item from this GUI and clears those slots on every active view.
     */
    fun clear() {}

    /**
     * Replaces all static items with [newItems] in place and refreshes every active viewer without
     * opening a new screen.
     */
    fun replaceItems(newItems: Map<Int, GuiItem>) {
        clear()
        newItems.forEach(::setItem)
        refreshAll()
    }

    /**
     * Retrieves the item currently set at the specified slot.
     */
    fun getItem(slot: Int): GuiItem?

    /**
     * Retrieves the item [player] sees at the specified slot, including items of their current page.
     */
    fun getItem(player: LuxPlayer, slot: Int): GuiItem? = getItem(slot)

    /**
     * Refreshes the items currently displayed in the GUI without closing the container.
     * Useful for real-time data updates or animations.
     */
    fun refresh(player: LuxPlayer)

    /**
     * Refreshes the items currently displayed for every player currently viewing this GUI,
     * without the caller needing to know who they are. Used by [GuiBuilder]'s animated slots.
     */
    fun refreshAll()

    /**
     * True if at least one player currently has this GUI open. Used by animated slots to stop
     * their repeating scheduler task once nobody's watching anymore.
     */
    fun hasViewers(): Boolean

    /**
     * True if [player] currently has this GUI open. Implementations that don't track individual
     * players answer with [hasViewers].
     */
    fun isViewing(player: LuxPlayer): Boolean = hasViewers()

    /**
     * Changes when an implementation reuses this instance for a different screen, which stops the
     * animations started before. LuxAPI's own GUIs never do this, so theirs is always 0.
     */
    val generation: Int get() = 0
}