package com.novaco.luxapi.testing

import com.novaco.luxapi.commons.gui.AbstractGui
import com.novaco.luxapi.commons.gui.GuiItem
import com.novaco.luxapi.commons.gui.GuiPane
import com.novaco.luxapi.commons.gui.PaginatedGui
import com.novaco.luxapi.commons.player.LuxPlayer

/**
 * A GUI that opens as a [FakeScreen] on a [FakeLuxPlayer]. Paging, clicks, cooldowns and close
 * handlers are the same code as on a real server.
 */
open class FakeGui @JvmOverloads constructor(
    title: String,
    rows: Int,
    items: Map<Int, GuiItem>,
    panes: List<GuiPane> = emptyList()
) : AbstractGui<MutableMap<Int, GuiItem>>(title, rows, items, panes), PaginatedGui {

    override fun createSurface(): MutableMap<Int, GuiItem> = mutableMapOf()

    override fun draw(surface: MutableMap<Int, GuiItem>, slot: Int, item: GuiItem?) {
        if (item == null) surface.remove(slot) else surface[slot] = item
    }

    override fun canView(player: LuxPlayer): Boolean = (player.handle as? FakeLuxPlayer)?.isOnline == true

    override fun isShowing(player: LuxPlayer): Boolean = (player.handle as? FakeLuxPlayer)?.screen?.gui === this

    override fun show(player: LuxPlayer, surface: MutableMap<Int, GuiItem>) {
        val viewer = player.handle as FakeLuxPlayer
        viewer.closeInventory()
        if (viewer.isOnline) viewer.screen = FakeScreen(this, viewer, surface) else viewerLeft(viewer)
    }

    override fun sync(player: LuxPlayer) = Unit

    override fun hide(player: LuxPlayer) = (player.handle as FakeLuxPlayer).closeInventory()

    override fun setPagedItems(items: List<GuiItem>) = super<AbstractGui>.setPagedItems(items)
}
