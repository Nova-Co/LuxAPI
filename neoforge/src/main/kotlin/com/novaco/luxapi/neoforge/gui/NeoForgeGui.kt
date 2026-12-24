package com.novaco.luxapi.neoforge.gui

import com.novaco.luxapi.commons.gui.AbstractGui
import com.novaco.luxapi.commons.gui.GuiItem
import com.novaco.luxapi.commons.gui.GuiPane
import com.novaco.luxapi.commons.player.LuxPlayer
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.SimpleContainer
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.CustomModelData
import net.minecraft.world.item.component.ItemLore

/**
 * The NeoForge side of a GUI: draws items on a native container and opens it. Paging, clicks and
 * viewer tracking live in [AbstractGui].
 */
open class NeoForgeGui @JvmOverloads constructor(
    title: String,
    rows: Int,
    initialItems: Map<Int, GuiItem>,
    panes: List<GuiPane> = emptyList()
) : AbstractGui<SimpleContainer>(title, rows, initialItems, panes) {

    /**
     * The native container of the first viewer. Shared by every viewer when the GUI has no pages.
     */
    val container: SimpleContainer get() = primarySurface

    override fun createSurface(): SimpleContainer = SimpleContainer(rows * 9)

    override fun draw(surface: SimpleContainer, slot: Int, item: GuiItem?) {
        surface.setItem(slot, item?.let(::buildItemStack) ?: ItemStack.EMPTY)
    }

    override fun canView(player: LuxPlayer): Boolean =
        (player.parent as? ServerPlayer)?.hasDisconnected() == false

    override fun isShowing(player: LuxPlayer): Boolean =
        ((player.parent as? ServerPlayer)?.containerMenu as? NeoForgeMenu)?.gui === this

    override fun show(player: LuxPlayer, surface: SimpleContainer) {
        val provider = NeoForgeMenuProvider(Component.literal(title)) { id, inventory -> NeoForgeMenu(id, inventory, this, surface) }
        (player.parent as ServerPlayer).openMenu(provider)
    }

    override fun sync(player: LuxPlayer) {
        (player.parent as ServerPlayer).containerMenu.sendAllDataToRemote()
    }

    override fun hide(player: LuxPlayer) {
        (player.parent as ServerPlayer).closeContainer()
    }

    /**
     * Called by [NeoForgeMenu.removed] when the native screen closes for any reason.
     */
    internal fun onViewerRemoved(serverPlayer: ServerPlayer) {
        viewerLeft(serverPlayer)
    }

    /**
     * Converts a [GuiItem] into a native item stack.
     */
    protected fun buildItemStack(guiItem: GuiItem): ItemStack {
        val itemStack = (guiItem.stack as? ItemStack)?.copy() ?: run {
            val resourceLocation = ResourceLocation.tryParse(guiItem.material ?: "")
                ?: ResourceLocation.withDefaultNamespace("stone")
            ItemStack(BuiltInRegistries.ITEM.get(resourceLocation))
        }

        if (guiItem.displayName.isNotEmpty()) {
            itemStack.set(DataComponents.CUSTOM_NAME, Component.literal(guiItem.displayName))
        }

        if (guiItem.lore.isNotEmpty()) {
            val loreComponents = guiItem.lore.map { Component.literal(it) }
            itemStack.set(DataComponents.LORE, ItemLore(loreComponents))
        }

        if (guiItem.customModelData != 0) {
            itemStack.set(DataComponents.CUSTOM_MODEL_DATA, CustomModelData(guiItem.customModelData))
        }

        return itemStack
    }
}
