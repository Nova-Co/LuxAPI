package com.novaco.luxapi.commons.gui

import com.novaco.luxapi.commons.player.LuxPlayer

/**
 * A specialized builder for creating multi-page graphical user interfaces.
 * Automatically distributes a list of items across multiple pages.
 */
abstract class PaginatedGuiBuilder : GuiBuilder() {

    protected val pagedItemList = mutableListOf<GuiItem>()

    /**
     * Old name of [pagedItemList].
     */
    @Deprecated("Renamed.", ReplaceWith("pagedItemList"))
    protected val globalItemList: MutableList<GuiItem>
        get() = pagedItemList

    protected val contentSlotList = mutableListOf<Int>()
    protected var nextButtonSlot: Int = -1
    protected var previousButtonSlot: Int = -1
    private val panes = mutableListOf<GuiPane>()

    internal override val pageSteps: Map<Int, Int>
        get() = mapOf(nextButtonSlot to 1, previousButtonSlot to -1)

    override fun title(title: String): PaginatedGuiBuilder {
        super.title(title)
        return this
    }

    override fun rows(rows: Int): PaginatedGuiBuilder {
        super.rows(rows)
        return this
    }

    override fun setItem(slot: Int, item: GuiItem): PaginatedGuiBuilder {
        super.setItem(slot, item)
        return this
    }

    override fun fillBorder(item: GuiItem): PaginatedGuiBuilder {
        super.fillBorder(item)
        return this
    }

    override fun fillEmpty(item: GuiItem): PaginatedGuiBuilder {
        super.fillEmpty(item)
        return this
    }

    override fun border(item: GuiItem): PaginatedGuiBuilder = fillBorder(item)

    override fun setAnimatedItem(
        slot: Int,
        period: Long,
        initialDelay: Long,
        async: Boolean,
        supplier: () -> GuiItem
    ): PaginatedGuiBuilder {
        super.setAnimatedItem(slot, period, initialDelay, async, supplier)
        return this
    }

    override fun onClose(handler: (LuxPlayer) -> Unit): PaginatedGuiBuilder {
        super.onClose(handler)
        return this
    }

    override fun onPlayerInventoryClick(handler: (GuiClickEvent) -> Unit): PaginatedGuiBuilder {
        super.onPlayerInventoryClick(handler)
        return this
    }

    /**
     * Adds a rectangular area with its own coordinates. Set the number of rows first. Panes with
     * pages all follow the same page number.
     *
     * @param x The left column of the area, from 0 to 8.
     * @param y The top row of the area, counted from 0.
     */
    fun pane(x: Int, y: Int, width: Int, height: Int, block: GuiPane.() -> Unit): PaginatedGuiBuilder {
        val pane = GuiPane(GuiPane.area(x, y, width, height, 9, rows), width).apply(block)
        if (pane.isPaged) {
            addPaged(pane)
        } else {
            pane.fixedItemsBySlot().forEach { (slot, item) -> setItem(slot, item) }
        }
        pane.pagedChildren.forEach(::addPaged)
        return this
    }

    private fun addPaged(pane: GuiPane) {
        require(panes.none { other -> other.slots.any { it in pane.slots } }) { "Paged panes must not overlap" }
        panes += pane
    }

    /**
     * Every paged area of this GUI, including the one made from [pagedItems] and [contentSlots].
     */
    protected fun contentPanes(): List<GuiPane> =
        if (contentSlotList.isEmpty()) panes.toList() else panes + GuiPane.of(contentSlotList.toList(), pagedItemList)

    /**
     * Adds a list of items to be distributed across pages.
     */
    fun pagedItems(items: List<GuiItem>): PaginatedGuiBuilder {
        this.pagedItemList.addAll(items)
        return this
    }

    /**
     * Old name of [pagedItems].
     */
    @Deprecated("Renamed.", ReplaceWith("pagedItems(items)"))
    fun globalItems(items: List<GuiItem>): PaginatedGuiBuilder = pagedItems(items)

    /**
     * Defines the specific slots where the paged items should be displayed.
     */
    fun contentSlots(slots: List<Int>): PaginatedGuiBuilder {
        this.contentSlotList.addAll(slots)
        return this
    }

    /**
     * Sets the slot and item of the button that shows the next page. The page changes by itself;
     * a click handler on [item] runs first, for example to play a sound.
     */
    fun nextButton(slot: Int, item: GuiItem): PaginatedGuiBuilder {
        this.nextButtonSlot = slot
        this.setItem(slot, item)
        return this
    }

    /**
     * Sets the slot and item of the button that shows the previous page. The page changes by itself;
     * a click handler on [item] runs first, for example to play a sound.
     */
    fun previousButton(slot: Int, item: GuiItem): PaginatedGuiBuilder {
        this.previousButtonSlot = slot
        this.setItem(slot, item)
        return this
    }

    /**
     * Builds the platform-specific paginated interface.
     */
    abstract override fun build(): PaginatedGui
}