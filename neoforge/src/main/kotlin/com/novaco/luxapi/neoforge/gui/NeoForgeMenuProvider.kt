package com.novaco.luxapi.neoforge.gui

import net.minecraft.network.chat.Component
import net.minecraft.world.MenuProvider
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu

/**
 * Opens a menu over the current one without telling the client to close it first. The client only
 * moves the cursor back to the center when it is told to close a screen.
 */
internal class NeoForgeMenuProvider(
    private val title: Component,
    private val factory: (containerId: Int, inventory: Inventory) -> AbstractContainerMenu
) : MenuProvider {

    override fun getDisplayName(): Component = title

    override fun createMenu(containerId: Int, inventory: Inventory, player: Player): AbstractContainerMenu =
        factory(containerId, inventory)

    override fun shouldTriggerClientSideContainerClosingOnOpen(): Boolean = false
}
