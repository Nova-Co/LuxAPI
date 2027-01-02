package com.novaco.luxapi.neoforge.gui

import com.mojang.authlib.properties.Property
import com.mojang.authlib.properties.PropertyMap
import com.novaco.luxapi.commons.gui.AbstractGui
import com.novaco.luxapi.commons.gui.GuiItem
import com.novaco.luxapi.commons.gui.GuiPane
import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.core.text.TextUtils
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.SimpleContainer
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.CustomModelData
import net.minecraft.world.item.component.ItemLore
import net.minecraft.world.item.component.ResolvableProfile
import java.util.Optional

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
        (player.handle as? ServerPlayer)?.hasDisconnected() == false

    override fun isShowing(player: LuxPlayer): Boolean =
        ((player.handle as? ServerPlayer)?.containerMenu as? NeoForgeMenu)?.gui === this

    override fun hasOpenContainer(player: LuxPlayer): Boolean =
        (player.handle as? ServerPlayer)?.let { it.containerMenu !== it.inventoryMenu } ?: player.hasOpenContainer

    override fun show(player: LuxPlayer, surface: SimpleContainer) {
        val provider = NeoForgeMenuProvider(TextUtils.format(title)) { id, inventory -> NeoForgeMenu(id, inventory, this, surface) }
        (player.handle as ServerPlayer).openMenu(provider)
    }

    override fun sync(player: LuxPlayer) {
        (player.handle as ServerPlayer).containerMenu.sendAllDataToRemote()
    }

    override fun hide(player: LuxPlayer) {
        (player.handle as ServerPlayer).closeContainer()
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

        if (guiItem.amount != 1) {
            itemStack.count = guiItem.amount
        }

        if (guiItem.displayName.isNotEmpty()) {
            itemStack.set(DataComponents.CUSTOM_NAME, TextUtils.format(guiItem.displayName))
        }

        if (guiItem.lore.isNotEmpty()) {
            val loreComponents = TextUtils.formatList(guiItem.lore)
            itemStack.set(DataComponents.LORE, ItemLore(loreComponents))
        }

        if (guiItem.customModelData != 0) {
            itemStack.set(DataComponents.CUSTOM_MODEL_DATA, CustomModelData(guiItem.customModelData))
        }

        if (guiItem.isGlowing) {
            itemStack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true)
        }

        guiItem.skullTexture?.let { base64 ->
            val properties = PropertyMap()
            properties.put("textures", Property("textures", base64))
            itemStack.set(
                DataComponents.PROFILE,
                ResolvableProfile(Optional.empty(), Optional.empty(), properties)
            )
        }

        return itemStack
    }
}
