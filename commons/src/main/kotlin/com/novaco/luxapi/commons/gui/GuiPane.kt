package com.novaco.luxapi.commons.gui

/**
 * Marks LuxAPI's GUI builders, so a block inside another one cannot call the outer builder by accident.
 */
@DslMarker
annotation class GuiDsl

/**
 * A rectangular area of a GUI with its own coordinates, counted from its top-left corner. Holds
 * fixed items, a list spread over pages, or both.
 */
@GuiDsl
class GuiPane internal constructor(slots: List<Int>, private val width: Int) {

    internal val slots: List<Int> = slots.distinct()
    private val fixedItems = mutableMapOf<Int, GuiItem>()
    private var entryCount: (() -> Int)? = null
    private var entryAt: (Int) -> GuiItem? = { null }

    internal val isPaged: Boolean get() = entryCount != null

    internal val pageCount: Int
        get() {
            val entries = entryCount?.invoke() ?: 0
            if (entries == 0 || slots.isEmpty()) return 1
            return (entries + slots.size - 1) / slots.size
        }

    /**
     * Places an item at column [x] and row [y] of this pane, both counted from 0.
     */
    fun setItem(x: Int, y: Int, item: GuiItem): GuiPane {
        val index = y * width + x
        require(x in 0 until width && index in slots.indices) { "($x, $y) is outside this pane" }
        fixedItems[index] = item
        return this
    }

    /**
     * Fills every cell of this pane that has no item yet. In a paged pane, these are the items
     * shown where the current page has nothing.
     */
    fun fill(item: GuiItem): GuiPane {
        slots.indices.forEach { fixedItems.putIfAbsent(it, item) }
        return this
    }

    /**
     * Spreads ready-made items over as many pages as they need.
     */
    fun pages(items: List<GuiItem>): GuiPane = pages(items) { it }

    /**
     * Spreads [entries] over as many pages as they need, turning each one into an item with
     * [render]. The list is read again on every page change and refresh, so changing it and
     * calling [Gui.refresh] updates the screen. Change it on the main thread only.
     */
    fun <T> pages(entries: List<T>, render: (T) -> GuiItem): GuiPane {
        entryCount = { entries.size }
        entryAt = { index -> if (index in entries.indices) render(entries[index]) else null }
        return this
    }

    internal fun itemAt(index: Int, page: Int): GuiItem? = entryAt(page * slots.size + index) ?: fixedItems[index]

    internal fun fixedItemsBySlot(): Map<Int, GuiItem> = fixedItems.mapKeys { (index, _) -> slots[index] }

    companion object {
        /**
         * Creates a paged pane over any set of [slots], filled in the order given.
         */
        fun of(slots: List<Int>, items: List<GuiItem>): GuiPane = GuiPane(slots, 9).pages(items.toList())
    }
}
