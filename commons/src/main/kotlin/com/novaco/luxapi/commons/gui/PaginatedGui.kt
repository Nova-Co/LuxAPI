package com.novaco.luxapi.commons.gui

import com.novaco.luxapi.commons.player.LuxPlayer

/**
 * A [Gui] with several pages.
 * Automatically handles page switching and item chunking.
 */
interface PaginatedGui : Gui {

    /**
     * Navigates the view to a specific page index.
     */
    fun setPage(player: LuxPlayer, page: Int)

    /**
     * Retrieves the current page index being viewed by the specific player.
     */
    fun getCurrentPage(player: LuxPlayer): Int

    /**
     * Calculates the total number of pages based on global item count.
     */
    fun getTotalPages(): Int

    /**
     * Replaces the paged items in place, clamps every viewer's current page into the new page
     * range, and refreshes all active viewers without opening a new screen.
     */
    fun setPagedItems(items: List<GuiItem>) {}
}