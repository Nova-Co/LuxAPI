package com.novaco.luxapi.bukkit.gui

import com.novaco.luxapi.commons.gui.GuiItem
import com.novaco.luxapi.commons.gui.GuiPane
import com.novaco.luxapi.commons.gui.PaginatedGui

/**
 * The Bukkit side of a GUI with pages. Every viewer has their own page and their own inventory.
 */
class BukkitPaginatedGui(
    title: String,
    rows: Int,
    staticItems: Map<Int, GuiItem>,
    panes: List<GuiPane>
) : BukkitGui(title, rows, staticItems, panes), PaginatedGui {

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

    override fun setPagedItems(items: List<GuiItem>) = super<BukkitGui>.setPagedItems(items)
}
