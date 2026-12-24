package com.novaco.luxapi.bukkit.gui

import com.novaco.luxapi.commons.extensions.colorize
import com.novaco.luxapi.commons.gui.AbstractGui
import com.novaco.luxapi.commons.gui.GuiItem
import com.novaco.luxapi.commons.gui.GuiPane
import com.novaco.luxapi.commons.player.LuxPlayer
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.ItemStack

/**
 * The Bukkit side of a GUI: draws items on a native [Inventory] and opens it. Paging, clicks and
 * viewer tracking live in [AbstractGui]. Needs a registered [BukkitGuiListener].
 */
open class BukkitGui @JvmOverloads constructor(
    title: String,
    rows: Int,
    initialItems: Map<Int, GuiItem>,
    panes: List<GuiPane> = emptyList()
) : AbstractGui<Inventory>(title, rows, initialItems, panes) {

    /**
     * Identifies the first viewer's inventory as belonging to this GUI.
     */
    val holder: LuxGuiHolder get() = inventory.holder as LuxGuiHolder

    /**
     * The native inventory of the first viewer. Shared by every viewer when the GUI has no pages.
     */
    val inventory: Inventory get() = primarySurface

    override fun createSurface(): Inventory {
        val holder = LuxGuiHolder(this)
        return Bukkit.createInventory(holder, rows * 9, title.colorize()).also(holder::bind)
    }

    override fun draw(surface: Inventory, slot: Int, item: GuiItem?) {
        surface.setItem(slot, item?.let(::buildItemStack))
    }

    override fun canView(player: LuxPlayer): Boolean = (player.parent as? Player)?.isOnline == true

    override fun isShowing(player: LuxPlayer): Boolean {
        val holder = (player.parent as? Player)?.openInventory?.topInventory?.holder as? LuxGuiHolder
        return holder?.gui === this
    }

    override fun show(player: LuxPlayer, surface: Inventory) {
        val bukkitPlayer = player.parent as Player
        if (bukkitPlayer.openInventory(surface) == null) viewerLeft(bukkitPlayer)
    }

    override fun sync(player: LuxPlayer) {
        (player.parent as Player).updateInventory()
    }

    override fun hide(player: LuxPlayer) {
        (player.parent as Player).closeInventory()
    }

    /**
     * Converts a [GuiItem] into a native item stack.
     */
    protected fun buildItemStack(guiItem: GuiItem): ItemStack {
        val itemStack = (guiItem.stack as? ItemStack)?.clone() ?: run {
            val material = Material.matchMaterial(guiItem.material ?: "") ?: Material.STONE
            ItemStack(material)
        }

        val meta = itemStack.itemMeta
        if (meta != null) {
            if (guiItem.displayName.isNotEmpty()) {
                meta.setDisplayName(guiItem.displayName.colorize())
            }
            if (guiItem.lore.isNotEmpty()) {
                meta.lore = guiItem.lore.map { it.colorize() }
            }
            if (guiItem.customModelData != 0) {
                meta.setCustomModelData(guiItem.customModelData)
            }
            itemStack.itemMeta = meta
        }

        return itemStack
    }
}
