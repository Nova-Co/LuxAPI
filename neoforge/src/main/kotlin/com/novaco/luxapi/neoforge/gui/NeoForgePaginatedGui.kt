package com.novaco.luxapi.neoforge.gui

import com.novaco.luxapi.commons.gui.GuiItem
import com.novaco.luxapi.commons.gui.GuiPane
import com.novaco.luxapi.commons.gui.PaginatedGui

/**
 * The NeoForge side of a GUI with pages. Every viewer has their own page and their own container.
 */
class NeoForgePaginatedGui(
    title: String,
    rows: Int,
    staticItems: Map<Int, GuiItem>,
    panes: List<GuiPane>
) : NeoForgeGui(title, rows, staticItems, panes), PaginatedGui {

    /**
     * Creates a GUI that spreads [pagedItems] over [contentSlots].
     */
    constructor(
        title: String,
        rows: Int,
        staticItems: Map<Int, GuiItem>,
        pagedItems: List<GuiItem>,
        contentSlots: List<Int>
    ) : this(title, rows, staticItems, listOf(GuiPane.of(contentSlots, pagedItems)))

    override fun setPagedItems(items: List<GuiItem>) = super<NeoForgeGui>.setPagedItems(items)
}
