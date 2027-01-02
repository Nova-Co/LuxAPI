package com.novaco.luxapi.fabric.gui

import com.novaco.luxapi.commons.gui.GuiItem
import com.novaco.luxapi.fabric.player.FabricLuxPlayer
import net.fabricmc.fabric.api.screenhandler.v1.FabricScreenHandlerFactory
import net.minecraft.SharedConstants
import net.minecraft.core.component.DataComponents
import net.minecraft.server.Bootstrap
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.MenuProvider
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.flag.FeatureFlags
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.ClickType
import net.minecraft.world.inventory.InventoryMenu
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.Level
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.UUID

/**
 * Drives real menus: opening builds the menu through the provider handed to the server, and clicks
 * go through the menu the way a packet would.
 */
class FabricGuiFlowTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun initMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    private class Viewer {
        val native: ServerPlayer = mock()
        val inventory = Inventory(native)
        val inventoryMenu: InventoryMenu = mock()
        val lux get() = FabricLuxPlayer(native)
        val opened = mutableListOf<MenuProvider>()
        val menu get() = native.containerMenu as LuxMenu

        init {
            whenever(native.uuid).thenReturn(UUID.randomUUID())
            val level = mock<Level>()
            whenever(level.enabledFeatures()).thenReturn(FeatureFlags.DEFAULT_FLAGS)
            whenever(native.level()).thenReturn(level)
            Player::class.java.getField("inventoryMenu").apply { isAccessible = true }.set(native, inventoryMenu)
            setMenu(mock())
            doAnswer { call ->
                val provider = call.getArgument<MenuProvider>(0)
                opened += provider
                (native.containerMenu as? LuxMenu)?.removed(native)
                setMenu(provider.createMenu(opened.size, inventory, native)!!)
                null
            }.whenever(native).openMenu(any())
            doAnswer { setMenu(inventoryMenu) }.whenever(native).closeContainer()
        }

        private fun setMenu(menu: AbstractContainerMenu) {
            ServerPlayer::class.java.getField("containerMenu").set(native, menu)
        }

        fun click(slot: Int, type: ClickType = ClickType.PICKUP, button: Int = 0) = menu.clicked(slot, button, type, native)
    }

    private fun name(menu: LuxMenu, slot: Int): String = menu.getSlot(slot).item.item.toString()

    @Test
    fun `opening another gui of any size never asks the client to close and shows its own title`() {
        val viewer = Viewer()
        FabricGui("First", 3, mapOf(0 to GuiItem("minecraft:apple"), 5 to GuiItem("minecraft:stick"))).open(viewer.lux)
        FabricGui("Second", 3, mapOf(0 to GuiItem("minecraft:diamond"))).open(viewer.lux)
        FabricGui("Third", 6, emptyMap()).open(viewer.lux)

        assertEquals(listOf("First", "Second", "Third"), viewer.opened.map { it.displayName.string })
        assertTrue(viewer.opened.none { (it as FabricScreenHandlerFactory).shouldCloseCurrentScreen() })
        verify(viewer.native, never()).closeContainer()
    }

    @Test
    fun `nothing from the previous gui is left behind`() {
        val viewer = Viewer()
        val first = FabricGui("First", 1, mapOf(0 to GuiItem("minecraft:apple"), 5 to GuiItem("minecraft:stick")))
        first.open(viewer.lux)
        FabricGui("Second", 1, mapOf(0 to GuiItem("minecraft:diamond"))).open(viewer.lux)

        assertEquals("minecraft:diamond", name(viewer.menu, 0))
        assertTrue(viewer.menu.getSlot(5).item.isEmpty)
        assertFalse(first.hasViewers())
        assertEquals("minecraft:apple", first.container.getItem(0).item.toString())
    }

    @Test
    fun `paged items and page buttons react to real clicks`() {
        val clicked = mutableListOf<Int>()
        val gui = FabricPaginatedGuiBuilder().rows(1)
            .pagedItems(List(5) { index -> GuiItem("minecraft:stone").onClick { clicked += index } })
            .contentSlots(listOf(0, 1))
            .nextButton(8, GuiItem("minecraft:arrow"))
            .build() as FabricPaginatedGui
        val viewer = Viewer()
        gui.open(viewer.lux)

        viewer.click(1)
        viewer.click(8)
        viewer.click(8)
        viewer.click(0)

        assertEquals(listOf(1, 4), clicked)
        assertEquals(2, gui.getCurrentPage(viewer.lux))
        assertTrue(viewer.menu.getSlot(1).item.isEmpty)
    }

    @Test
    fun `viewers of a paged gui have their own page and container`() {
        val gui = FabricPaginatedGui(
            "Paged", 1, emptyMap(), listOf(GuiItem("minecraft:apple"), GuiItem("minecraft:stick")), listOf(0)
        )
        val first = Viewer()
        val second = Viewer()
        gui.open(first.lux)
        gui.open(second.lux)

        gui.setPage(first.lux, 1)

        assertEquals("minecraft:stick", name(first.menu, 0))
        assertEquals("minecraft:apple", name(second.menu, 0))
        assertNotSame(first.menu.container, second.menu.container)
    }

    @Test
    fun `viewers of a gui without pages share its container`() {
        val gui = FabricGui("Shared", 1, emptyMap())
        val first = Viewer()
        val second = Viewer()
        gui.open(first.lux)
        gui.open(second.lux)

        assertSame(gui.container, first.menu.container)
        assertSame(gui.container, second.menu.container)
    }

    @Test
    fun `a double click in the player's inventory cannot collect items out of the gui`() {
        val gui = FabricGui("Safe", 1, mapOf(0 to GuiItem("minecraft:diamond")))
        val viewer = Viewer()
        gui.open(viewer.lux)
        viewer.menu.carried = ItemStack(Items.DIAMOND)

        viewer.click(20, ClickType.PICKUP_ALL)

        assertEquals(1, viewer.menu.carried.count)
        assertEquals(1, gui.container.getItem(0).count)
    }

    @Test
    fun `a shift click in the player's inventory does not move the item into the gui`() {
        val gui = FabricGui("Safe", 1, emptyMap())
        val viewer = Viewer()
        gui.open(viewer.lux)
        viewer.menu.getSlot(20).set(ItemStack(Items.DIAMOND))

        viewer.click(20, ClickType.QUICK_MOVE)

        assertEquals(Items.DIAMOND, viewer.menu.getSlot(20).item.item)
        assertTrue(gui.container.isEmpty)
    }

    @Test
    fun `the double click that follows two clicks does not run the handler again`() {
        var clicks = 0
        val gui = FabricGui("Once", 1, mapOf(0 to GuiItem("minecraft:diamond").onClick { clicks++ }))
        val viewer = Viewer()
        gui.open(viewer.lux)

        viewer.click(0, ClickType.PICKUP_ALL)

        assertEquals(0, clicks)
    }

    @Test
    fun `an item the handler releases can be taken`() {
        val gui = FabricGui("Loot", 1, mapOf(0 to GuiItem("minecraft:diamond").onClick { it.isCancelled = false }))
        val viewer = Viewer()
        gui.open(viewer.lux)

        viewer.click(0)

        assertEquals(Items.DIAMOND, viewer.menu.carried.item)
        assertTrue(gui.container.getItem(0).isEmpty)
    }

    @Test
    fun `an offhand swap the gui blocks is undone on the client`() {
        val gui = FabricGui("Safe", 1, mapOf(0 to GuiItem("minecraft:diamond")))
        val viewer = Viewer()
        gui.open(viewer.lux)

        viewer.click(0, ClickType.SWAP, Inventory.SLOT_OFFHAND)

        verify(viewer.inventoryMenu).sendAllDataToRemote()
    }

    @Test
    fun `an offhand swap that opens another gui is undone on the client`() {
        val next = FabricGui("Next", 1, emptyMap())
        val gui = FabricGui("First", 1, mapOf(0 to GuiItem("minecraft:diamond").onClick { next.open(it.player) }))
        val viewer = Viewer()
        gui.open(viewer.lux)

        viewer.click(0, ClickType.SWAP, Inventory.SLOT_OFFHAND)

        verify(viewer.inventoryMenu).sendAllDataToRemote()
    }

    @Test
    fun `an item moved by the click that closes the gui is removed from the client's inventory`() {
        val gui = FabricGui("Close", 1, mapOf(0 to GuiItem("minecraft:barrier").onClick { it.gui.close(it.player) }))

        listOf(ClickType.SWAP, ClickType.QUICK_MOVE).forEach { type ->
            val viewer = Viewer()
            gui.open(viewer.lux)

            viewer.click(0, type)

            verify(viewer.inventoryMenu).sendAllDataToRemote()
        }
    }

    @Test
    fun `a blocked click the open menu can undo itself sends nothing extra`() {
        val gui = FabricGui("Safe", 1, mapOf(0 to GuiItem("minecraft:diamond")))
        val viewer = Viewer()
        gui.open(viewer.lux)

        viewer.click(0)
        viewer.click(0, ClickType.SWAP, 3)
        viewer.click(0, ClickType.QUICK_MOVE)

        verify(viewer.inventoryMenu, never()).sendAllDataToRemote()
    }

    @Test
    fun `custom model data reaches the native item`() {
        val gui = FabricGui("Model", 1, mapOf(0 to GuiItem("minecraft:paper", customModelData = 42)))

        assertEquals(42, gui.container.getItem(0).get(DataComponents.CUSTOM_MODEL_DATA)?.value())
    }

    @Test
    fun `amount, glowing and skullTexture reach the native item`() {
        val item = GuiItem("minecraft:player_head").amount(7).glowing().skullTexture("abc123")
        val gui = FabricGui("Visual", 1, mapOf(0 to item))
        val stack = gui.container.getItem(0)

        assertEquals(7, stack.count)
        assertEquals(true, stack.get(DataComponents.ENCHANTMENT_GLINT_OVERRIDE))
        assertEquals("abc123", stack.get(DataComponents.PROFILE)?.properties()?.get("textures")?.firstOrNull()?.value())
    }

    @Test
    fun `onPlayerInventoryClick intercepts player inventory slots with player slot index`() {
        val clicked = mutableListOf<Pair<Int, com.novaco.luxapi.commons.gui.ClickType>>()
        val gui = FabricGuiBuilder().rows(1)
            .onPlayerInventoryClick { event -> clicked += event.slot to event.clickType }
            .build() as FabricGui
        val viewer = Viewer()
        viewer.inventory.setItem(0, ItemStack(Items.DIAMOND))
        viewer.inventory.setItem(9, ItemStack(Items.APPLE))
        gui.open(viewer.lux)

        viewer.click(36, ClickType.PICKUP, 0)
        viewer.click(9, ClickType.PICKUP, 1)

        assertEquals(
            listOf(0 to com.novaco.luxapi.commons.gui.ClickType.LEFT, 9 to com.novaco.luxapi.commons.gui.ClickType.RIGHT),
            clicked
        )
        assertEquals(Items.DIAMOND, viewer.inventory.getItem(0).item)
        assertEquals(Items.APPLE, viewer.inventory.getItem(9).item)
    }

    @Test
    fun `hasOpenContainer reflects whether containerMenu differs from inventoryMenu`() {
        val viewer = Viewer()
        assertTrue(viewer.lux.hasOpenContainer)

        viewer.native.closeContainer()
        assertFalse(viewer.lux.hasOpenContainer)

        FabricGui("Open", 1, emptyMap()).open(viewer.lux)
        assertTrue(viewer.lux.hasOpenContainer)
    }
}
