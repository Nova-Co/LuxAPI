package com.novaco.luxapi.commons.gui

import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.commons.scheduler.LuxScheduler
import com.novaco.luxapi.testing.FakeGui
import com.novaco.luxapi.testing.FakeLuxPlayer
import com.novaco.luxapi.testing.ManualScheduler
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** This player as a new object, as platforms wrap the native player again on every click. */
fun FakeLuxPlayer.rewrapped(): LuxPlayer = object : LuxPlayer by this {}

/** A [FakeGui] that also tells what it showed to whom. */
class TestGui(title: String, rows: Int, items: Map<Int, GuiItem>, panes: List<GuiPane> = emptyList()) :
    FakeGui(title, rows, items, panes) {

    var showCount = 0
    val surface get() = primarySurface
    val shownTo = mutableMapOf<LuxPlayer, MutableMap<Int, GuiItem>>()

    override fun show(player: LuxPlayer, surface: MutableMap<Int, GuiItem>) {
        showCount++
        shownTo[player] = surface
        super.show(player, surface)
    }
}

/** Builds a [TestGui] and keeps it in [gui]. */
class TestPagedBuilder : PaginatedGuiBuilder() {
    lateinit var gui: TestGui

    override fun build(): PaginatedGui {
        gui = TestGui(title, rows, items, contentPanes())
        return finish(gui)
    }
}

class AbstractGuiTest {

    private lateinit var scheduler: ManualScheduler
    private lateinit var originalScheduler: () -> LuxScheduler

    @BeforeEach
    fun setup() {
        originalScheduler = LuxAPI.schedulerProvider
        scheduler = ManualScheduler()
        LuxAPI.schedulerProvider = { scheduler }
    }

    @AfterEach
    fun tearDown() {
        LuxAPI.schedulerProvider = originalScheduler
    }

    private fun repeating() = scheduler.tasks.filter { it.period > 0 }

    private fun paged(count: Int, onClick: (Int) -> Unit = {}): TestGui = TestPagedBuilder()
        .rows(2)
        .pagedItems(List(count) { index -> GuiItem("item_$index").onClick { onClick(index) } })
        .contentSlots(listOf(0, 1))
        .nextButton(17, GuiItem("next"))
        .previousButton(9, GuiItem("previous"))
        .build() as TestGui

    @Test
    fun `paged items run their click handler on the page being viewed`() {
        val clicked = mutableListOf<Int>()
        val gui = paged(5) { clicked += it }
        val player = FakeLuxPlayer()
        gui.open(player)

        gui.click(player.rewrapped(), 1, ClickType.LEFT)
        gui.setPage(player.rewrapped(), 1)
        gui.click(player.rewrapped(), 0, ClickType.LEFT)

        assertEquals(listOf(1, 2), clicked)
    }

    @Test
    fun `next and previous buttons move through every page for a new wrapper on each click`() {
        val gui = paged(5)
        val player = FakeLuxPlayer()
        gui.open(player)

        repeat(2) { gui.click(player.rewrapped(), 17, ClickType.LEFT) }
        assertEquals(2, gui.getCurrentPage(player.rewrapped()))
        gui.click(player.rewrapped(), 17, ClickType.LEFT)
        assertEquals(2, gui.getCurrentPage(player), "The last page has nowhere further to go.")
        gui.click(player.rewrapped(), 9, ClickType.LEFT)
        assertEquals(1, gui.getCurrentPage(player))
    }

    @Test
    fun `a button that already changes the page itself does not skip a page`() {
        val gui = TestPagedBuilder().rows(1).pagedItems(List(6) { GuiItem("item_$it") }).contentSlots(listOf(0))
            .nextButton(8, GuiItem("next").onClick { event ->
                val menu = event.gui as PaginatedGui
                menu.setPage(event.player, menu.getCurrentPage(event.player) + 1)
            })
            .build() as TestGui
        val player = FakeLuxPlayer()
        gui.open(player)

        gui.click(player, 8, ClickType.LEFT)

        assertEquals(1, gui.getCurrentPage(player))
    }

    @Test
    fun `two viewers keep separate pages and separate surfaces`() {
        val gui = paged(5)
        val first = FakeLuxPlayer()
        val second = FakeLuxPlayer()
        gui.open(first)
        gui.open(second)

        gui.setPage(first, 2)

        assertEquals(0, gui.getCurrentPage(second))
        assertEquals("item_4", gui.shownTo[first]!![0]?.material)
        assertEquals("item_0", gui.shownTo[second]!![0]?.material)
        assertNotSame(gui.shownTo[first], gui.shownTo[second])
    }

    @Test
    fun `a gui without pages shares one surface between viewers`() {
        val gui = TestGui("Shared", 1, mapOf(0 to GuiItem("a")))
        val first = FakeLuxPlayer()
        val second = FakeLuxPlayer()
        gui.open(first)
        gui.open(second)

        gui.setItem(0, GuiItem("b"))

        assertSame(gui.shownTo[first], gui.shownTo[second])
        assertEquals("b", gui.shownTo[second]!![0]?.material)
    }

    @Test
    fun `cells past the last item are empty and not clickable`() {
        val gui = paged(3)
        val player = FakeLuxPlayer()
        gui.open(player)
        gui.setPage(player, 1)

        assertNull(gui.getItem(player, 1))
        assertFalse(gui.surface.containsKey(1))
        assertFalse(gui.click(player, 1, ClickType.LEFT))
    }

    @Test
    fun `opening a different gui of the same size shows it on its own and leaves the first untouched`() {
        val first = TestGui("First", 1, mapOf(0 to GuiItem("a"), 5 to GuiItem("only_first")))
        val second = TestGui("Second", 1, mapOf(0 to GuiItem("b")))
        val player = FakeLuxPlayer()

        first.open(player)
        second.open(player)

        assertEquals("Second", player.screen?.title)
        assertEquals("a", first.getItem(0)?.material)
        assertNull(second.getItem(player, 5))
        assertFalse(first.isViewing(player))
        assertTrue(second.isViewing(player))
    }

    @Test
    fun `opening the gui a player already views starts at the first page without a new screen`() {
        val gui = paged(5)
        val player = FakeLuxPlayer()
        gui.open(player)
        gui.setPage(player, 2)

        gui.open(player)

        assertEquals(1, gui.showCount)
        assertEquals(0, gui.getCurrentPage(player))
        assertTrue(gui.isViewing(player))
    }

    @Test
    fun `onClose runs once for escape, close and moving to another gui`() {
        var closed = 0
        fun build() = TestPagedBuilder().rows(1).onClose { closed++ }.build() as TestGui
        val player = FakeLuxPlayer()

        build().open(player)
        player.screen!!.close()
        assertEquals(1, closed)

        build().also { it.open(player) }.close(player)
        assertEquals(2, closed)

        build().open(player)
        TestGui("Other", 1, emptyMap()).open(player)
        assertEquals(3, closed)
    }

    @Test
    fun `a screen opened from onClose waits for the next tick`() {
        val menu = TestGui("Menu", 1, emptyMap())
        val dialog = TestPagedBuilder().rows(1).onClose { menu.open(it) }.build() as TestGui
        val player = FakeLuxPlayer()
        dialog.open(player)

        player.screen!!.close()
        assertNull(player.screen)
        scheduler.tick()

        assertTrue(menu.isViewing(player))
        assertEquals("Menu", player.screen?.title)
    }

    @Test
    fun `a screen opened from onClose is dropped when the player went offline`() {
        val menu = TestGui("Menu", 1, emptyMap())
        val dialog = TestPagedBuilder().rows(1).onClose { menu.open(it) }.build() as TestGui
        val player = FakeLuxPlayer()
        dialog.open(player)
        player.isOnline = false

        player.screen!!.close()
        scheduler.tick()

        assertFalse(menu.hasViewers())
    }

    @Test
    fun `a failing onClose does not stop the others or the caller`() {
        var ran = false
        val gui = TestPagedBuilder().rows(1).onClose { error("boom") }.onClose { ran = true }.build() as TestGui
        val player = FakeLuxPlayer()
        gui.open(player)

        player.screen!!.close()

        assertTrue(ran)
        assertFalse(gui.hasViewers())
    }

    @Test
    fun `cooldown ignores repeated clicks per player and survives reopening`() {
        var clicks = 0
        val gui = TestGui("Cooldown", 1, mapOf(0 to GuiItem("a").cooldown(60_000).onClick { clicks++ }))
        val player = FakeLuxPlayer()
        val other = FakeLuxPlayer()
        gui.open(player)
        gui.open(other)

        repeat(3) { gui.click(player, 0, ClickType.LEFT) }
        gui.click(other, 0, ClickType.LEFT)
        player.screen!!.close()
        gui.open(player)
        gui.click(player, 0, ClickType.LEFT)

        assertEquals(2, clicks)
    }

    @Test
    fun `single click runs once until the gui is opened again`() {
        var clicks = 0
        val gui = TestGui("Once", 1, mapOf(0 to GuiItem("a").singleClick().onClick { clicks++ }))
        val player = FakeLuxPlayer()
        gui.open(player)

        repeat(3) { gui.click(player, 0, ClickType.LEFT) }
        assertEquals(1, clicks)

        gui.open(player)
        gui.click(player, 0, ClickType.LEFT)
        assertEquals(2, clicks)
    }

    @Test
    fun `async handlers leave the click thread and never release the item`() {
        var ran = false
        val gui = TestGui("Async", 1, mapOf(0 to GuiItem("a").async().onClick { it.isCancelled = false; ran = true }))
        val player = FakeLuxPlayer()
        gui.open(player)

        assertFalse(gui.click(player, 0, ClickType.LEFT))
        assertFalse(ran)
        scheduler.tick()
        assertTrue(ran)
    }

    @Test
    fun `click only releases the item when the handler allows it`() {
        val gui = TestGui("Move", 1, mapOf(0 to GuiItem("a").onClick { it.isCancelled = false }, 1 to GuiItem("b")))
        val player = FakeLuxPlayer()
        gui.open(player)

        assertTrue(gui.click(player, 0, ClickType.LEFT))
        assertFalse(gui.click(player, 1, ClickType.LEFT))
        assertFalse(gui.click(player, 2, ClickType.LEFT))
    }

    @Test
    fun `a click from someone who is not viewing does nothing`() {
        var clicks = 0
        val gui = TestGui("Closed", 1, mapOf(0 to GuiItem("a").onClick { clicks++ }))

        assertFalse(gui.click(FakeLuxPlayer(), 0, ClickType.LEFT))
        assertEquals(0, clicks)
    }

    @Test
    fun `animations run only while someone watches and resume on reopen`() {
        val gui = TestPagedBuilder().rows(1).setAnimatedItem(0, 20L) { GuiItem("clock") }.build() as TestGui
        val player = FakeLuxPlayer()
        assertTrue(repeating().isEmpty())

        gui.open(player)
        assertEquals(1, repeating().size)
        player.screen!!.close()
        assertTrue(repeating()[0].isCancelled)

        gui.open(player)
        assertEquals(2, repeating().size)
        assertFalse(repeating()[1].isCancelled)
    }

    @Test
    fun `an async animation applies its item on the main thread`() {
        var frame = 0
        val gui = TestPagedBuilder().rows(1).setAnimatedItem(0, 20L, async = true) { GuiItem("frame_${frame++}") }.build() as TestGui
        gui.open(FakeLuxPlayer())

        scheduler.tick(20)
        assertEquals("frame_0", gui.getItem(0)?.material)
        scheduler.tick()
        assertEquals("frame_1", gui.getItem(0)?.material)
    }

    @Test
    fun `items outside the gui are ignored`() {
        val gui = TestGui("Small", 1, mapOf(9 to GuiItem("a"), -1 to GuiItem("b")))
        gui.setItem(50, GuiItem("c"))

        assertTrue(gui.surface.isEmpty())
    }

    @Test
    fun `clicking an item on cooldown invokes its cooldown callback with remaining time`() {
        var clicks = 0
        var blockedPlayer: LuxPlayer? = null
        var remaining = -1L
        val item = GuiItem("clock")
            .onClick { clicks++ }
            .cooldown(1_000L) { p, ms ->
                blockedPlayer = p
                remaining = ms
            }
        val gui = TestGui("Cooldown", 1, mapOf(0 to item))
        val player = FakeLuxPlayer()
        gui.open(player)

        gui.click(player, 0, ClickType.LEFT)
        gui.click(player, 0, ClickType.LEFT)

        assertEquals(1, clicks)
        assertSame(player, blockedPlayer)
        assertTrue(remaining in 1..1_000L)
    }

    @Test
    fun `removeItem, clear and replaceItems update viewers in place without reopening`() {
        val gui = TestGui("Live", 1, mapOf(0 to GuiItem("stone"), 1 to GuiItem("dirt")))
        val player = FakeLuxPlayer()
        gui.open(player)
        assertEquals(1, gui.showCount)

        gui.removeItem(0)
        assertNull(gui.getItem(0))
        assertNull(gui.surface[0])
        assertEquals("dirt", gui.surface[1]?.material)

        gui.clear()
        assertTrue(gui.surface.isEmpty())

        gui.replaceItems(mapOf(2 to GuiItem("diamond"), 4 to GuiItem("emerald")))
        assertEquals(1, gui.showCount)
        assertNull(gui.surface[1])
        assertEquals("diamond", gui.surface[2]?.material)
        assertEquals("emerald", gui.surface[4]?.material)
    }

    @Test
    fun `setPagedItems updates items live, clamps viewer page and does not reopen`() {
        val gui = paged(6)
        val player = FakeLuxPlayer()
        gui.open(player)
        gui.setPage(player, 2)
        assertEquals(2, gui.getCurrentPage(player))
        assertEquals(3, gui.getTotalPages())
        val showsBefore = gui.showCount

        gui.setPagedItems(listOf(GuiItem("shiny_0"), GuiItem("shiny_1")))

        assertEquals(showsBefore, gui.showCount)
        assertEquals(1, gui.getTotalPages())
        assertEquals(0, gui.getCurrentPage(player))
        assertEquals("shiny_0", gui.shownTo[player]?.get(0)?.material)
        assertEquals("shiny_1", gui.shownTo[player]?.get(1)?.material)
    }

    @Test
    fun `onPlayerInventoryClick cancels by default and can allow movement`() {
        val clicks = mutableListOf<Pair<Int, ClickType>>()
        val gui = TestPagedBuilder().rows(1)
            .onPlayerInventoryClick { event ->
                clicks += event.slot to event.clickType
                if (event.slot == 5) event.isCancelled = false
            }
            .build() as TestGui
        val player = FakeLuxPlayer()
        gui.open(player)

        assertFalse(gui.clickPlayerInventory(player, 0, ClickType.LEFT))
        assertTrue(gui.clickPlayerInventory(player, 5, ClickType.RIGHT))
        assertEquals(listOf(0 to ClickType.LEFT, 5 to ClickType.RIGHT), clicks)
    }

    @Test
    fun `openWhenIdle opens immediately when player has no open container`() {
        val gui = TestGui("Idle", 1, emptyMap())
        val player = FakeLuxPlayer()

        gui.openWhenIdle(player)

        assertTrue(gui.isViewing(player))
        assertTrue(repeating().isEmpty())
    }

    @Test
    fun `openWhenIdle waits until current container closes then opens`() {
        val first = TestGui("First", 1, emptyMap())
        val second = TestGui("Second", 1, emptyMap())
        val player = FakeLuxPlayer()
        first.open(player)

        second.openWhenIdle(player, timeoutMillis = 500L)
        scheduler.tick(3)
        assertTrue(first.isViewing(player))
        assertFalse(second.isViewing(player))

        first.close(player)
        scheduler.tick(1)
        assertTrue(second.isViewing(player))
        assertTrue(repeating().all { it.isCancelled })
    }

    @Test
    fun `openWhenIdle cancels on timeout, disconnect, or newer openWhenIdle`() {
        val blocker = TestGui("Blocker", 1, emptyMap())
        val timedOut = TestGui("TimedOut", 1, emptyMap())
        val p1 = FakeLuxPlayer()
        blocker.open(p1)
        timedOut.openWhenIdle(p1, timeoutMillis = 150L)
        scheduler.tick(5)
        blocker.close(p1)
        scheduler.tick(2)
        assertFalse(timedOut.isViewing(p1))

        val p2 = FakeLuxPlayer()
        blocker.open(p2)
        timedOut.openWhenIdle(p2, timeoutMillis = 1_000L)
        p2.isOnline = false
        scheduler.tick(2)
        assertFalse(timedOut.isViewing(p2))

        val firstQueued = TestGui("FirstQueued", 1, emptyMap())
        val secondQueued = TestGui("SecondQueued", 1, emptyMap())
        val p3 = FakeLuxPlayer()
        blocker.open(p3)
        firstQueued.openWhenIdle(p3, timeoutMillis = 1_000L)
        secondQueued.openWhenIdle(p3, timeoutMillis = 1_000L)
        blocker.close(p3)
        scheduler.tick(1)
        assertFalse(firstQueued.isViewing(p3))
        assertTrue(secondQueued.isViewing(p3))
    }
}
