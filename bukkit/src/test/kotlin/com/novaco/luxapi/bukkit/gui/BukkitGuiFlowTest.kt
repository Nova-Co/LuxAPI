package com.novaco.luxapi.bukkit.gui

import com.novaco.luxapi.bukkit.player.BukkitLuxPlayer
import com.novaco.luxapi.commons.gui.ClickType as LuxClickType
import com.novaco.luxapi.commons.gui.GuiItem
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.Server
import org.bukkit.entity.Player
import org.bukkit.event.inventory.ClickType
import org.bukkit.event.inventory.InventoryAction
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryCloseEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.InventoryHolder
import org.bukkit.inventory.InventoryView
import org.bukkit.inventory.ItemFactory
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.PlayerInventory
import org.bukkit.inventory.meta.ItemMeta
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.UUID
import java.util.logging.Logger

class BukkitGuiFlowTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun installServer() {
            val server = mock<Server>()
            val itemFactory = mock<ItemFactory>()
            whenever(server.logger).thenReturn(Logger.getLogger("test"))
            whenever(server.itemFactory).thenReturn(itemFactory)
            whenever(itemFactory.getItemMeta(any())).thenAnswer {
                mock<ItemMeta>().also { m -> whenever(m.clone()).thenReturn(m) }
            }
            whenever(itemFactory.asMetaFor(any<ItemMeta>(), any<Material>())).thenAnswer { it.getArgument<ItemMeta>(0) }
            whenever(itemFactory.isApplicable(any<ItemMeta>(), any<Material>())).thenReturn(true)
            whenever(server.createInventory(anyOrNull(), any<Int>(), any<String>())).thenAnswer { call ->
                fakeInventory(call.getArgument(0), call.getArgument(1))
            }
            Bukkit.setServer(server)
        }

        private fun fakeInventory(holder: InventoryHolder?, size: Int): Inventory {
            val contents = arrayOfNulls<ItemStack>(size)
            val inventory = mock<Inventory>()
            whenever(inventory.holder).thenReturn(holder)
            whenever(inventory.size).thenReturn(size)
            whenever(inventory.getItem(any<Int>())).thenAnswer { contents[it.getArgument(0)] }
            doAnswer { contents[it.getArgument(0)] = it.getArgument(1); null }
                .whenever(inventory).setItem(any<Int>(), anyOrNull())
            return inventory
        }
    }

    private val listener = BukkitGuiListener(mock())

    private inner class Viewer {
        val native: Player = mock()
        val playerInventory: PlayerInventory = mock()
        val offhandItem: ItemStack = mock()
        val lux get() = BukkitLuxPlayer(native)
        var top: Inventory? = null

        init {
            whenever(native.uniqueId).thenReturn(UUID.randomUUID())
            whenever(native.isOnline).thenReturn(true)
            whenever(native.inventory).thenReturn(playerInventory)
            whenever(playerInventory.itemInOffHand).thenReturn(offhandItem)
            whenever(native.openInventory).thenAnswer { view() }
            whenever(native.openInventory(any<Inventory>())).thenAnswer { call ->
                closeCurrent()
                top = call.getArgument(0)
                view()
            }
            doAnswer { closeCurrent(); null }.whenever(native).closeInventory()
        }

        private fun view(): InventoryView {
            val current = top
            return mock<InventoryView>().also { whenever(it.topInventory).thenReturn(current) }
        }

        fun closeCurrent() {
            val current = top ?: return
            top = null
            val event = mock<InventoryCloseEvent>()
            whenever(event.inventory).thenReturn(current)
            whenever(event.player).thenReturn(native)
            listener.onClose(event)
        }

        /** Clicks and returns whether the server was told to cancel the move. */
        fun click(
            slot: Int,
            click: ClickType = ClickType.LEFT,
            action: InventoryAction = InventoryAction.PICKUP_ALL,
            inventorySlot: Int = slot
        ): Boolean {
            var cancelled = false
            val event = mock<InventoryClickEvent>()
            whenever(event.inventory).thenReturn(top)
            whenever(event.rawSlot).thenReturn(slot)
            whenever(event.slot).thenReturn(inventorySlot)
            whenever(event.click).thenReturn(click)
            whenever(event.action).thenReturn(action)
            whenever(event.whoClicked).thenReturn(native)
            doAnswer { cancelled = it.getArgument(0); null }.whenever(event).isCancelled = any()
            listener.onClick(event)
            return cancelled
        }
    }

    @Test
    fun `opening another gui does not close the inventory first`() {
        val viewer = Viewer()
        val first = BukkitGui("First", 3, mapOf(0 to GuiItem("minecraft:apple")))
        val second = BukkitGui("Second", 3, emptyMap())
        first.open(viewer.lux)
        second.open(viewer.lux)

        assertSame(second.inventory, viewer.top)
        assertFalse(first.hasViewers())
        assertTrue(second.hasViewers())
        assertEquals(Material.APPLE, first.inventory.getItem(0)?.type)
        verify(viewer.native, never()).closeInventory()
    }

    @Test
    fun `paged items and page buttons react to clicks`() {
        val clicked = mutableListOf<Int>()
        val gui = BukkitPaginatedGuiBuilder().rows(1)
            .pagedItems(List(3) { index -> GuiItem("minecraft:stone").onClick { clicked += index } })
            .contentSlots(listOf(0, 1))
            .nextButton(8, GuiItem("minecraft:arrow"))
            .build() as BukkitPaginatedGui
        val viewer = Viewer()
        gui.open(viewer.lux)

        viewer.click(1)
        viewer.click(8)
        viewer.click(0)

        assertEquals(listOf(1, 2), clicked)
    }

    @Test
    fun `viewers of a paged gui have their own inventory`() {
        val gui = BukkitPaginatedGui("Paged", 1, emptyMap(), listOf(GuiItem("minecraft:apple"), GuiItem("minecraft:stick")), listOf(0))
        val first = Viewer()
        val second = Viewer()
        gui.open(first.lux)
        gui.open(second.lux)

        gui.setPage(first.lux, 1)

        assertNotSame(first.top, second.top)
        assertEquals(Material.STICK, first.top?.getItem(0)?.type)
        assertEquals(Material.APPLE, second.top?.getItem(0)?.type)
    }

    @Test
    fun `items cannot be moved into or out of the gui`() {
        val gui = BukkitGui("Safe", 1, mapOf(0 to GuiItem("minecraft:diamond")))
        val viewer = Viewer()
        gui.open(viewer.lux)

        assertTrue(viewer.click(0))
        assertTrue(viewer.click(5))
        assertTrue(viewer.click(20, ClickType.SHIFT_LEFT, InventoryAction.MOVE_TO_OTHER_INVENTORY))
        assertTrue(viewer.click(20, ClickType.DOUBLE_CLICK, InventoryAction.COLLECT_TO_CURSOR))
        assertFalse(viewer.click(20))
    }

    @Test
    fun `dragging is cancelled only when it touches the gui`() {
        val dragged = BukkitGui("Drag", 1, emptyMap()).inventory

        fun drag(vararg slots: Int): InventoryDragEvent {
            val event = mock<InventoryDragEvent>()
            whenever(event.inventory).thenReturn(dragged)
            whenever(event.rawSlots).thenReturn(slots.toSet())
            listener.onDrag(event)
            return event
        }

        verify(drag(8, 9)).isCancelled = true
        verify(drag(9, 10), never()).isCancelled = true
    }

    @Test
    fun `a failing handler still leaves the click cancelled`() {
        val gui = BukkitGui("Broken", 1, mapOf(0 to GuiItem("minecraft:diamond").onClick { error("boom") }))
        val viewer = Viewer()
        gui.open(viewer.lux)
        val event = mock<InventoryClickEvent>()
        whenever(event.inventory).thenReturn(viewer.top)
        whenever(event.rawSlot).thenReturn(0)
        whenever(event.click).thenReturn(ClickType.LEFT)
        whenever(event.whoClicked).thenReturn(viewer.native)

        runCatching { listener.onClick(event) }

        verify(event).isCancelled = true
        verify(event, never()).isCancelled = false
    }

    @Test
    fun `closing the inventory ends the viewer's session`() {
        var closed = 0
        val gui = BukkitGuiBuilder().rows(1).onClose { closed++ }.build()
        val viewer = Viewer()
        gui.open(viewer.lux)

        viewer.closeCurrent()

        assertFalse(gui.hasViewers())
        assertEquals(1, closed)
    }

    @Test
    fun `an offhand swap the gui blocks resends the offhand slot`() {
        val gui = BukkitGui("Safe", 1, mapOf(0 to GuiItem("minecraft:diamond")))
        val viewer = Viewer()
        gui.open(viewer.lux)

        assertTrue(viewer.click(0, ClickType.SWAP_OFFHAND, InventoryAction.HOTBAR_SWAP))

        verify(viewer.playerInventory).setItemInOffHand(viewer.offhandItem)
    }

    @Test
    fun `a blocked click that closes the gui resends the player inventory`() {
        val gui = BukkitGui("Close", 1, mapOf(0 to GuiItem("minecraft:barrier").onClick { it.gui.close(it.player) }))
        val viewer = Viewer()
        gui.open(viewer.lux)

        assertTrue(viewer.click(0, ClickType.SHIFT_LEFT, InventoryAction.MOVE_TO_OTHER_INVENTORY))

        verify(viewer.native).updateInventory()
    }

    @Test
    fun `a blocked click while the gui stays open sends no extra inventory sync`() {
        val gui = BukkitGui("Safe", 1, mapOf(0 to GuiItem("minecraft:diamond")))
        val viewer = Viewer()
        gui.open(viewer.lux)

        assertTrue(viewer.click(0, ClickType.LEFT))
        assertTrue(viewer.click(0, ClickType.SHIFT_LEFT, InventoryAction.MOVE_TO_OTHER_INVENTORY))

        verify(viewer.native, never()).updateInventory()
        verify(viewer.playerInventory, never()).setItemInOffHand(any())
    }

    @Test
    fun `amount and glowing reach the bukkit item`() {
        val item = GuiItem("minecraft:diamond").amount(9).glowing()
        val gui = BukkitGui("Visual", 1, mapOf(0 to item))
        val stack = gui.inventory.getItem(0)!!

        assertEquals(9, stack.amount)
        verify(stack.itemMeta!!).setEnchantmentGlintOverride(true)
    }

    @Test
    fun `every native click becomes the matching LuxAPI click`() {
        val expected = mapOf(
            ClickType.LEFT to LuxClickType.LEFT,
            ClickType.RIGHT to LuxClickType.RIGHT,
            ClickType.SHIFT_LEFT to LuxClickType.SHIFT_LEFT,
            ClickType.SHIFT_RIGHT to LuxClickType.SHIFT_RIGHT,
            ClickType.MIDDLE to LuxClickType.MIDDLE,
            ClickType.DROP to LuxClickType.DROP,
            ClickType.CONTROL_DROP to LuxClickType.DROP
        )

        ClickType.entries.forEach { click ->
            assertEquals(expected[click] ?: LuxClickType.UNKNOWN, BukkitGuiListener.mapClickType(click), click.name)
        }
    }

    @Test
    fun `onPlayerInventoryClick cancels by default and passes player inventory slot`() {
        val clicked = mutableListOf<Pair<Int, LuxClickType>>()
        val gui = BukkitGuiBuilder().rows(1)
            .onPlayerInventoryClick { event ->
                clicked += event.slot to event.clickType
                if (event.slot == 4) event.isCancelled = false
            }
            .build() as BukkitGui
        val viewer = Viewer()
        gui.open(viewer.lux)

        assertTrue(viewer.click(36, ClickType.LEFT, InventoryAction.PICKUP_ALL, inventorySlot = 0))
        assertFalse(viewer.click(40, ClickType.RIGHT, InventoryAction.PICKUP_HALF, inventorySlot = 4))
        assertTrue(viewer.click(40, ClickType.SHIFT_LEFT, InventoryAction.MOVE_TO_OTHER_INVENTORY, inventorySlot = 4))
        assertEquals(
            listOf(0 to LuxClickType.LEFT, 4 to LuxClickType.RIGHT, 4 to LuxClickType.SHIFT_LEFT),
            clicked
        )
    }

    @Test
    fun `openWhenIdle opens immediately when player has no open container`() {
        val gui = BukkitGui("Idle", 1, emptyMap())
        val viewer = Viewer()

        gui.openWhenIdle(viewer.lux)

        assertTrue(gui.isViewing(viewer.lux))
    }
}
