package com.novaco.luxapi.bukkit.gui

import com.novaco.luxapi.bukkit.player.BukkitLuxPlayer
import com.novaco.luxapi.commons.gui.ClickType
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.inventory.ClickType as NativeClickType
import org.bukkit.event.inventory.InventoryAction
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryCloseEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.plugin.Plugin

/**
 * Single global listener that intercepts clicks inside any [BukkitGui]-backed inventory,
 * identified via [LuxGuiHolder], and routes them into the item's registered click handler —
 * the Bukkit equivalent of `LuxMenu`'s packet interception on Fabric/NeoForge.
 *
 * @param plugin The owning plugin instance, required to register this listener with Bukkit.
 */
class BukkitGuiListener(private val plugin: Plugin) : Listener {

    /**
     * Starts listening. Call it once.
     */
    fun register() {
        plugin.server.pluginManager.registerEvents(this, plugin)
    }

    /**
     * Sends clicks on the GUI's own slots to the GUI, and cancels clicks in the player's inventory
     * that would move items into or out of it.
     *
     * The client shows the result of a click before the server answers. When a blocked click swaps
     * with the offhand or closes the menu, the player's inventory is sent again so no ghost item remains.
     */
    @EventHandler
    fun onClick(event: InventoryClickEvent) {
        val gui = (event.inventory.holder as? LuxGuiHolder)?.gui ?: return
        val slot = event.rawSlot

        if (slot < 0) return
        if (slot >= gui.rows * 9) {
            val protectTop = event.action == InventoryAction.MOVE_TO_OTHER_INVENTORY || event.action == InventoryAction.COLLECT_TO_CURSOR
            if (gui.hasPlayerInventoryClickHandler) {
                event.isCancelled = true
                if (event.click == NativeClickType.DOUBLE_CLICK) return
                val player = event.whoClicked as? Player ?: return
                val mayMove = gui.clickPlayerInventory(BukkitLuxPlayer(player), event.slot, mapClickType(event.click))
                val cancelled = !mayMove || protectTop
                event.isCancelled = cancelled
                if (cancelled) {
                    if (event.click == NativeClickType.SWAP_OFFHAND) {
                        player.inventory.setItemInOffHand(player.inventory.itemInOffHand)
                    }
                    if (player.openInventory.topInventory !== event.inventory) {
                        player.updateInventory()
                    }
                }
            } else if (protectTop) {
                event.isCancelled = true
            }
            return
        }

        event.isCancelled = true
        if (event.click == NativeClickType.DOUBLE_CLICK) return
        val player = event.whoClicked as? Player ?: return
        val mayMove = gui.click(BukkitLuxPlayer(player), slot, mapClickType(event.click))
        event.isCancelled = !mayMove
        if (!mayMove) {
            if (event.click == NativeClickType.SWAP_OFFHAND) {
                player.inventory.setItemInOffHand(player.inventory.itemInOffHand)
            }
            if (player.openInventory.topInventory !== event.inventory) {
                player.updateInventory()
            }
        }
    }

    /**
     * Cancels dragging items over any of the GUI's own slots.
     */
    @EventHandler
    fun onDrag(event: InventoryDragEvent) {
        val gui = (event.inventory.holder as? LuxGuiHolder)?.gui ?: return
        if (event.rawSlots.any { it < gui.rows * 9 }) event.isCancelled = true
    }

    /**
     * Tells the GUI that a viewer left, however the inventory was closed.
     */
    @EventHandler
    fun onClose(event: InventoryCloseEvent) {
        (event.inventory.holder as? LuxGuiHolder)?.gui?.viewerLeft(event.player)
    }

    companion object {
        /**
         * Translates native Bukkit click interactions into the universal LuxAPI format.
         */
        fun mapClickType(clickType: NativeClickType): ClickType {
            return when (clickType) {
                NativeClickType.LEFT -> ClickType.LEFT
                NativeClickType.RIGHT -> ClickType.RIGHT
                NativeClickType.SHIFT_LEFT -> ClickType.SHIFT_LEFT
                NativeClickType.SHIFT_RIGHT -> ClickType.SHIFT_RIGHT
                NativeClickType.MIDDLE -> ClickType.MIDDLE
                NativeClickType.DROP, NativeClickType.CONTROL_DROP -> ClickType.DROP
                else -> ClickType.UNKNOWN
            }
        }
    }
}
