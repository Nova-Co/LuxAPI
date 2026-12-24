package com.novaco.luxapi.neoforge.gui

import com.novaco.luxapi.commons.gui.ClickType
import com.novaco.luxapi.neoforge.player.NeoForgeLuxPlayer
import net.minecraft.world.SimpleContainer
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.ChestMenu
import net.minecraft.world.inventory.MenuType
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack

/**
 * A custom implementation of ChestMenu designed to intercept and manage
 * inventory click packets safely within the NeoForge platform.
 */
class NeoForgeMenu @JvmOverloads constructor(
    containerId: Int,
    playerInventory: net.minecraft.world.entity.player.Inventory,
    val gui: NeoForgeGui,
    surface: SimpleContainer = gui.container
) : ChestMenu(
    getMenuType(gui.rows),
    containerId,
    playerInventory,
    surface,
    gui.rows
) {

    /**
     * Intercepts the click before the game moves any item and hands it to the GUI.
     */
    override fun clicked(
        slotId: Int,
        button: Int,
        clickType: net.minecraft.world.inventory.ClickType,
        player: Player
    ) {
        if (slotId in 0 until (gui.rows * 9)) {
            if (clickType == net.minecraft.world.inventory.ClickType.PICKUP_ALL) return
            val luxPlayer = NeoForgeLuxPlayer(player as net.minecraft.server.level.ServerPlayer)
            val mayMove = gui.click(luxPlayer, slotId, mapClickType(clickType, button))
            if (!mayMove || player.containerMenu !== this) return
        } else if (clickType == net.minecraft.world.inventory.ClickType.QUICK_MOVE) {
            return
        }

        super.clicked(slotId, button, clickType, player)
    }

    /**
     * Keeps a double click in the player's own inventory from collecting matching items out of the GUI.
     */
    override fun canTakeItemForPickAll(stack: ItemStack, slot: Slot): Boolean =
        slot.container !== container && super.canTakeItemForPickAll(stack, slot)

    /**
     * Fired by vanilla when this menu closes for [player], whether via [NeoForgeGui.close] or a
     * client-initiated close (ESC, inventory swap, disconnect). Keeps [NeoForgeGui]'s viewer
     * tracking accurate without requiring [NeoForgeGui.close] to have been the one that closed it.
     */
    override fun removed(player: Player) {
        super.removed(player)
        (player as? net.minecraft.server.level.ServerPlayer)?.let { gui.onViewerRemoved(it) }
    }

    companion object {
        /**
         * Resolves the native menu type for a number of rows.
         */
        fun getMenuType(rows: Int): MenuType<ChestMenu> {
            return when (rows) {
                1 -> MenuType.GENERIC_9x1
                2 -> MenuType.GENERIC_9x2
                3 -> MenuType.GENERIC_9x3
                4 -> MenuType.GENERIC_9x4
                5 -> MenuType.GENERIC_9x5
                6 -> MenuType.GENERIC_9x6
                else -> MenuType.GENERIC_9x3
            }
        }

        /**
         * Translates a native click into LuxAPI's [ClickType].
         */
        fun mapClickType(clickType: net.minecraft.world.inventory.ClickType, button: Int): ClickType {
            return when (clickType) {
                net.minecraft.world.inventory.ClickType.PICKUP -> if (button == 0) ClickType.LEFT else ClickType.RIGHT
                net.minecraft.world.inventory.ClickType.QUICK_MOVE -> if (button == 0) ClickType.SHIFT_LEFT else ClickType.SHIFT_RIGHT
                net.minecraft.world.inventory.ClickType.CLONE -> ClickType.MIDDLE
                net.minecraft.world.inventory.ClickType.THROW -> ClickType.DROP
                else -> ClickType.UNKNOWN
            }
        }
    }
}