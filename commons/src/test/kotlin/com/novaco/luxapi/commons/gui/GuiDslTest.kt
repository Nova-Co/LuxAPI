package com.novaco.luxapi.commons.gui

import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.testing.FakeLuxPlayer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class GuiDslTest {

    private lateinit var originalProvider: () -> PaginatedGuiBuilder

    @BeforeEach
    fun setup() {
        originalProvider = LuxAPI.paginatedGuiProvider
        LuxAPI.paginatedGuiProvider = { TestPagedBuilder() }
    }

    @AfterEach
    fun tearDown() {
        LuxAPI.paginatedGuiProvider = originalProvider
    }

    @Test
    fun `a shop with a border, a paged pane and buttons`() {
        val bought = mutableListOf<String>()
        val products = List(30) { "product_$it" }
        val shop = gui("Shop", rows = 6) {
            border(item("black_stained_glass_pane"))
            pane(x = 1, y = 1, width = 7, height = 4) {
                pages(products) { product -> item(product) { bought += product } }
            }
            nextButton(53, item("arrow"))
            previousButton(45, item("arrow"))
        }
        val player = FakeLuxPlayer()
        shop.open(player)

        assertEquals(2, shop.getTotalPages())
        assertEquals("product_7", shop.getItem(player, 19)?.material)
        assertEquals("black_stained_glass_pane", shop.getItem(player, 0)?.material)

        (shop as TestGui).click(player, 53, ClickType.LEFT)
        shop.click(player, 10, ClickType.LEFT)
        assertEquals(listOf("product_28"), bought)
    }

    @Test
    fun `refresh shows the current contents and state of a paged list`() {
        val names = mutableListOf("a", "b")
        var suffix = ""
        val menu = gui("Live", rows = 1) { pane(0, 0, 9, 1) { pages(names) { item(it + suffix) } } }
        val player = FakeLuxPlayer()
        menu.open(player)

        names.removeAt(0)
        suffix = "!"
        menu.refresh(player)

        assertEquals("b!", menu.getItem(player, 0)?.material)
        assertNull(menu.getItem(player, 1))
    }

    @Test
    fun `a page that disappears moves its viewer to the last page left`() {
        val names = MutableList(3) { "item_$it" }
        val menu = gui("Shrinking", rows = 1) { pane(0, 0, 1, 1) { pages(names) { item(it) } } }
        val player = FakeLuxPlayer()
        menu.open(player)
        menu.setPage(player, 2)

        names.removeAt(2)
        menu.refresh(player)

        assertEquals(1, menu.getCurrentPage(player))
        assertEquals("item_1", menu.getItem(player, 0)?.material)
    }

    @Test
    fun `a pane positions items by its own corner and fills the cells its page leaves empty`() {
        val menu = gui("Panes", rows = 3) {
            pane(x = 1, y = 1, width = 2, height = 1) { setItem(1, 0, item("static")) }
            pane(x = 4, y = 1, width = 2, height = 1) {
                fill(item("filler"))
                pages(listOf(item("only")))
            }
        }
        val player = FakeLuxPlayer()
        menu.open(player)

        assertEquals("static", menu.getItem(player, 11)?.material)
        assertEquals("only", menu.getItem(player, 13)?.material)
        assertEquals("filler", menu.getItem(player, 14)?.material)
    }

    @Test
    fun `a pane inside a pane counts from its own corner and can have pages`() {
        val menu = gui("Nested", rows = 6) {
            pane(x = 1, y = 1, width = 7, height = 4) {
                fill(item("filler"))
                setItem(0, 0, item("title"))
                pane(x = 1, y = 1, width = 5, height = 2) {
                    pane(x = 1, y = 1, width = 2, height = 1) { pages(List(3) { "entry_$it" }) { item(it) } }
                    setItem(0, 0, item("inner"))
                }
            }
        }
        val player = FakeLuxPlayer()
        menu.open(player)

        assertEquals("title", menu.getItem(player, 10)?.material)
        assertEquals("inner", menu.getItem(player, 20)?.material)
        assertEquals("filler", menu.getItem(player, 21)?.material)
        assertEquals("entry_0", menu.getItem(player, 30)?.material)
        assertEquals("entry_1", menu.getItem(player, 31)?.material)
        assertEquals("filler", menu.getItem(player, 32)?.material)

        menu.setPage(player, 1)
        assertEquals("entry_2", menu.getItem(player, 30)?.material)
        assertNull(menu.getItem(player, 31))
    }

    @Test
    fun `a pane inside a pane must fit and cannot page inside another paged pane`() {
        assertThrows(IllegalArgumentException::class.java) {
            gui("Wide", rows = 3) { pane(1, 1, 3, 2) { pane(1, 0, 3, 1) {} } }
        }
        assertThrows(IllegalArgumentException::class.java) {
            gui("Pages in pages", rows = 3) {
                pane(0, 0, 3, 2) {
                    pages(listOf(item("a")))
                    pane(0, 0, 1, 1) { pages(listOf(item("b"))) }
                }
            }
        }
    }

    @Test
    fun `panes outside the gui or over another paged pane are rejected`() {
        assertThrows(IllegalArgumentException::class.java) { gui("Wide", rows = 1) { pane(5, 0, 5, 1) {} } }
        assertThrows(IllegalArgumentException::class.java) { gui("Tall", rows = 1) { pane(0, 0, 1, 2) {} } }
        assertThrows(IllegalArgumentException::class.java) {
            gui("Overlap", rows = 1) {
                pane(0, 0, 3, 1) { pages(listOf(item("a"))) }
                pane(2, 0, 3, 1) { pages(listOf(item("b"))) }
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            gui("Cell", rows = 1) { pane(0, 0, 2, 1) { setItem(2, 0, item("a")) } }
        }
    }
}
