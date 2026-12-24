package com.novaco.luxapi.bukkit.gui

import com.novaco.luxapi.bukkit.player.BukkitLuxPlayer
import com.novaco.luxapi.commons.gui.ClickType
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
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
     */
    @EventHandler
    fun onClick(event: InventoryClickEvent) {
        val gui = (event.inventory.holder as? LuxGuiHolder)?.gui ?: return
        val slot = event.rawSlot

        if (slot < 0) return
        if (slot >= gui.rows * 9) {
            if (event.action == InventoryAction.MOVE_TO_OTHER_INVENTORY || event.action == InventoryAction.COLLECT_TO_CURSOR) {
                event.isCancelled = true
            }
            return
        }

        event.isCancelled = true
        if (event.click == org.bukkit.event.inventory.ClickType.DOUBLE_CLICK) return
        val player = event.whoClicked as? Player ?: return
        event.isCancelled = !gui.click(BukkitLuxPlayer(player), slot, mapClickType(event.click))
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
        fun mapClickType(clickType: org.bukkit.event.inventory.ClickType): ClickType {
            return when (clickType) {
                org.bukkit.event.inventory.ClickType.LEFT -> ClickType.LEFT
                org.bukkit.event.inventory.ClickType.RIGHT -> ClickType.RIGHT
                org.bukkit.event.inventory.ClickType.SHIFT_LEFT -> ClickType.SHIFT_LEFT
                org.bukkit.event.inventory.ClickType.SHIFT_RIGHT -> ClickType.SHIFT_RIGHT
                org.bukkit.event.inventory.ClickType.MIDDLE -> ClickType.MIDDLE
                org.bukkit.event.inventory.ClickType.DROP, org.bukkit.event.inventory.ClickType.CONTROL_DROP -> ClickType.DROP
                else -> ClickType.UNKNOWN
            }
        }
    }
}
