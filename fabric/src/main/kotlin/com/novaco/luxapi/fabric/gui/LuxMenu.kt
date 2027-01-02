package com.novaco.luxapi.fabric.gui

import com.novaco.luxapi.commons.gui.ClickType as LuxClickType
import com.novaco.luxapi.fabric.player.FabricLuxPlayer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.SimpleContainer
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.ChestMenu
import net.minecraft.world.inventory.ClickType as NativeClickType
import net.minecraft.world.inventory.MenuType
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack

/**
 * A custom implementation of ChestMenu designed to intercept and manage
 * inventory click packets safely within the LuxAPI architecture.
 */
class LuxMenu @JvmOverloads constructor(
    containerId: Int,
    playerInventory: Inventory,
    val gui: FabricGui,
    surface: SimpleContainer = gui.container
) : ChestMenu(
    getMenuType(gui.rows),
    containerId,
    playerInventory,
    surface,
    gui.rows
) {

    /**
     * Intercepts the click action before the game processes the item movement.
     * Triggers the defined lambda functions inside the GuiItem and enforces UI protection.
     *
     * The client shows the result of a click before the server answers. The open menu corrects that for its own
     * slots. The whole inventory is sent again for what it cannot correct: the offhand, which is not one of its
     * slots, and any slot once the click has closed the menu.
     */
    override fun clicked(
        slotId: Int,
        button: Int,
        clickType: NativeClickType,
        player: Player
    ) {
        if (slotId in 0 until (gui.rows * 9)) {
            if (clickType == NativeClickType.PICKUP_ALL) return
            val luxPlayer = FabricLuxPlayer(player as ServerPlayer)
            val mayMove = gui.click(luxPlayer, slotId, mapClickType(clickType, button))
            if (!mayMove || player.containerMenu !== this) {
                val offhandSwap = clickType == NativeClickType.SWAP && button == Inventory.SLOT_OFFHAND
                if (offhandSwap || player.containerMenu === player.inventoryMenu) player.inventoryMenu.sendAllDataToRemote()
                return
            }
        } else if (slotId in (gui.rows * 9) until slots.size) {
            if (gui.hasPlayerInventoryClickHandler) {
                if (clickType == NativeClickType.PICKUP_ALL) return
                val luxPlayer = FabricLuxPlayer(player as ServerPlayer)
                val playerSlot = getSlot(slotId).containerSlot
                val mayMove = gui.clickPlayerInventory(luxPlayer, playerSlot, mapClickType(clickType, button))
                if (!mayMove || clickType == NativeClickType.QUICK_MOVE || player.containerMenu !== this) {
                    val offhandSwap = clickType == NativeClickType.SWAP && button == Inventory.SLOT_OFFHAND
                    if (offhandSwap || player.containerMenu === player.inventoryMenu) player.inventoryMenu.sendAllDataToRemote()
                    return
                }
            } else if (clickType == NativeClickType.QUICK_MOVE) {
                return
            }
        } else if (clickType == NativeClickType.QUICK_MOVE) {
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
     * Fired by vanilla when this menu closes for [player], whether via [FabricGui.close] or a
     * client-initiated close (ESC, inventory swap, disconnect). Keeps [FabricGui]'s viewer
     * tracking accurate without requiring [FabricGui.close] to have been the one that closed it.
     */
    override fun removed(player: Player) {
        super.removed(player)
        (player as? ServerPlayer)?.let { gui.onViewerRemoved(it) }
    }

    companion object {
        /**
         * Resolves the appropriate native MenuType based on the required row count.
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
         * Translates native Minecraft click interactions into the universal LuxAPI format.
         */
        fun mapClickType(clickType: NativeClickType, button: Int): LuxClickType {
            return when (clickType) {
                NativeClickType.PICKUP -> if (button == 0) LuxClickType.LEFT else LuxClickType.RIGHT
                NativeClickType.QUICK_MOVE -> if (button == 0) LuxClickType.SHIFT_LEFT else LuxClickType.SHIFT_RIGHT
                NativeClickType.CLONE -> LuxClickType.MIDDLE
                NativeClickType.THROW -> LuxClickType.DROP
                else -> LuxClickType.UNKNOWN
            }
        }
    }
}