package com.novaco.luxapi.testing

import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.gui.ClickType
import com.novaco.luxapi.commons.gui.GuiClickEvent
import com.novaco.luxapi.commons.gui.GuiItem
import com.novaco.luxapi.commons.player.LuxPlayer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class FakeGuiTest {

    private val scheduler = ManualScheduler()
    private val schedulerBefore = LuxAPI.schedulerProvider
    private val menuBefore = LuxAPI.guiProvider
    private val paginatedBefore = LuxAPI.paginatedGuiProvider
    private val ash = FakeLuxPlayer("Ash")
    private val misty = FakeLuxPlayer("Misty")

    @BeforeEach
    fun setUp() {
        LuxAPI.schedulerProvider = { scheduler }
        LuxAPI.guiProvider = { FakeGuiBuilder() }
        LuxAPI.paginatedGuiProvider = { FakePaginatedGuiBuilder() }
    }

    @AfterEach
    fun tearDown() {
        LuxAPI.schedulerProvider = schedulerBefore
        LuxAPI.guiProvider = menuBefore
        LuxAPI.paginatedGuiProvider = paginatedBefore
    }

    private fun oneItem(item: GuiItem) = FakeGui("Menu", 1, mapOf(0 to item))

    @Test
    fun `opening shows title, rows and items, and clicking runs the handler`() {
        val clicks = mutableListOf<GuiClickEvent>()
        val menu = LuxAPI.createMenu().title("&6Shop").rows(2)
            .setItem(10, GuiItem("diamond").onClick { clicks += it })
            .setItem(3, GuiItem("stone"))
            .build()
        assertNull(ash.screen)

        menu.open(ash)
        val screen = ash.screen!!
        screen.click(10, ClickType.RIGHT)

        assertEquals("&6Shop", screen.title)
        assertEquals(2, screen.rows)
        assertEquals(0, screen.page)
        assertEquals(listOf(3 to "stone", 10 to "diamond"), screen.items.map { (slot, item) -> slot to item.material })
        assertEquals(listOf(GuiClickEvent(ash, 10, ClickType.RIGHT, menu)), clicks)
    }

    @Test
    fun `click returns whether the item could be taken`() {
        FakeGui("Move", 1, mapOf(0 to GuiItem("a").onClick { it.isCancelled = false }, 1 to GuiItem("b"))).open(ash)
        val screen = ash.screen!!

        assertTrue(screen.click(0))
        assertFalse(screen.click(1))
        assertFalse(screen.click(2))
    }

    @Test
    fun `a slot outside the gui and a closed screen are refused`() {
        oneItem(GuiItem("a")).open(ash)
        val screen = ash.screen!!
        assertThrows(IllegalArgumentException::class.java) { screen.click(-1) }
        assertThrows(IllegalArgumentException::class.java) { screen.click(9) }

        screen.close()
        screen.close()

        assertThrows(IllegalStateException::class.java) { screen.click(0) }
    }

    @Test
    fun `an old screen does not close or click the new one`() {
        oneItem(GuiItem("a")).open(ash)
        val old = ash.screen!!
        oneItem(GuiItem("b")).open(ash)
        val current = ash.screen

        old.close()

        assertSame(current, ash.screen)
        assertThrows(IllegalStateException::class.java) { old.click(0) }
    }

    @Test
    fun `pages change with the buttons, and each player has their own`() {
        val menu = LuxAPI.createPaginatedMenu().rows(1)
            .pagedItems(List(3) { GuiItem("item_$it") })
            .contentSlots(listOf(0, 1))
            .previousButton(7, GuiItem("previous"))
            .nextButton(8, GuiItem("next"))
            .build()
        menu.open(ash)
        menu.open(misty)

        ash.screen!!.click(8)

        assertEquals(1, ash.screen!!.page)
        assertEquals("item_2", ash.screen!!.items[0]?.material)
        assertNull(ash.screen!!.items[1])
        assertEquals(0, misty.screen!!.page)
        assertEquals("item_0", misty.screen!!.items[0]?.material)

        ash.screen!!.click(7)
        assertEquals("item_0", ash.screen!!.items[0]?.material)
    }

    @Test
    fun `items shows what was drawn`() {
        val offers = mutableListOf("old")
        val menu = LuxAPI.createPaginatedMenu().rows(1).pane(0, 0, 9, 1) { pages(offers) { GuiItem(it) } }.build()
        menu.open(ash)
        val before = ash.screen!!.items

        offers[0] = "new"
        assertEquals("old", ash.screen!!.items[0]?.material)
        menu.refresh(ash)

        assertEquals("new", ash.screen!!.items[0]?.material)
        assertEquals("old", before[0]?.material)
    }

    @Test
    fun `closing runs the close handlers, like Escape`() {
        val closed = mutableListOf<LuxPlayer>()
        val menu = LuxAPI.createMenu().onClose { closed += it }.build()
        menu.open(ash)

        ash.screen!!.close()

        assertNull(ash.screen)
        assertEquals(listOf<LuxPlayer>(ash), closed)
        assertFalse(menu.hasViewers())

        menu.open(ash)
        menu.close(ash)
        assertNull(ash.screen)
        assertEquals(2, closed.size)
    }

    @Test
    fun `opening another gui closes the first`() {
        var closed = 0
        LuxAPI.createMenu().title("First").onClose { closed++ }.build().open(ash)

        LuxAPI.createMenu().title("Second").build().open(ash)

        assertEquals(1, closed)
        assertEquals("Second", ash.screen!!.title)
    }

    @Test
    fun `a gui opened from a close handler appears on the next tick`() {
        val menu = LuxAPI.createMenu().title("Menu").build()
        LuxAPI.createMenu().title("Dialog").onClose { menu.open(it) }.build().open(ash)

        ash.screen!!.close()
        assertNull(ash.screen)
        scheduler.tick()

        assertEquals("Menu", ash.screen!!.title)
    }

    @Test
    fun `a player who goes offline while the old gui closes gets no new screen`() {
        LuxAPI.createMenu().onClose { it.kick("Bye") }.build().open(ash)
        val second = LuxAPI.createMenu().build()

        second.open(ash)

        assertNull(ash.screen)
        assertFalse(second.hasViewers())
    }

    @Test
    fun `an async click handler runs on the next tick`() {
        var clicks = 0
        oneItem(GuiItem("a").async().onClick { clicks++ }).open(ash)

        ash.screen!!.click(0)
        assertEquals(0, clicks)
        scheduler.tick()

        assertEquals(1, clicks)
    }

    @Test
    fun `cooldown and single click work as on a server`() {
        var cooldown = 0
        var single = 0
        FakeGui(
            "Limits", 1,
            mapOf(
                0 to GuiItem("a").cooldown(60_000).onClick { cooldown++ },
                1 to GuiItem("b").singleClick().onClick { single++ }
            )
        ).open(ash)

        repeat(2) {
            ash.screen!!.click(0)
            ash.screen!!.click(1)
        }

        assertEquals(1, cooldown)
        assertEquals(1, single)
    }

    @Test
    fun `a wrapper around the player counts as the same player`() {
        val wrapper = object : LuxPlayer by ash {}
        val menu = oneItem(GuiItem("a"))

        menu.open(wrapper)

        assertTrue(menu.isViewing(ash))
        assertEquals("Menu", ash.screen!!.title)
        menu.close(wrapper)
        assertNull(ash.screen)
    }

    @Test
    fun `a gui closes for a wrapper that cannot close screens itself`() {
        val wrapper = object : LuxPlayer by ash {
            override fun closeInventory() = throw UnsupportedOperationException("closeInventory")
        }
        val menu = oneItem(GuiItem("a"))
        menu.open(wrapper)

        menu.close(wrapper)

        assertNull(ash.screen)
        assertFalse(menu.hasViewers())
    }

    @Test
    fun `an offline player cannot open a gui`() {
        ash.isOnline = false
        val menu = oneItem(GuiItem("a"))

        menu.open(ash)

        assertNull(ash.screen)
        assertFalse(menu.hasViewers())
    }

    @Test
    fun `clickPlayerInventory invokes registered handler and validates slot bounds`() {
        val clicked = mutableListOf<Pair<Int, ClickType>>()
        val menu = LuxAPI.createMenu().rows(1)
            .onPlayerInventoryClick { event ->
                clicked += event.slot to event.clickType
                if (event.slot == 8) event.isCancelled = false
            }
            .build()
        menu.open(ash)

        assertFalse(ash.screen!!.clickPlayerInventory(0, ClickType.LEFT))
        assertTrue(ash.screen!!.clickPlayerInventory(8, ClickType.RIGHT))
        assertEquals(listOf(0 to ClickType.LEFT, 8 to ClickType.RIGHT), clicked)
    }
}
