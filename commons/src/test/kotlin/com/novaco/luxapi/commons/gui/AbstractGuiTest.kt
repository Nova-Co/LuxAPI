package com.novaco.luxapi.commons.gui

import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.math.Vector3D
import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.commons.scheduler.LuxScheduler
import com.novaco.luxapi.commons.scheduler.LuxTask
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.UUID

/** The native side of one online player: which test GUI their screen currently shows. */
class NativeScreen {
    var current: TestGui? = null
    var online = true
}

/** A player whose wrapper can be re-created around the same [NativeScreen], as platforms do on every click. */
class TestPlayer(val screen: NativeScreen = NativeScreen(), override val uniqueId: UUID = UUID.randomUUID()) : LuxPlayer {
    override val handle: Any = screen
    override val locale: String = "en_us"
    override val position: Vector3D = Vector3D(0.0, 0.0, 0.0)
    override val name: String = "Tester"

    override fun sendTitle(title: String, subtitle: String) {}
    override fun kick(reason: String) {}
    override fun sendMessage(message: String) {}
    override fun hasPermission(permission: String): Boolean = false

    fun rewrapped(): TestPlayer = TestPlayer(screen, uniqueId)

    fun pressEscape() {
        val gui = screen.current ?: return
        screen.current = null
        gui.viewerLeft(screen)
    }
}

/** An [AbstractGui] drawing into plain maps, closing the previous screen the way a real server does. */
class TestGui(title: String, rows: Int, items: Map<Int, GuiItem>, panes: List<GuiPane> = emptyList()) :
    AbstractGui<MutableMap<Int, GuiItem>>(title, rows, items, panes), PaginatedGui {

    var showCount = 0
    val surface get() = primarySurface
    val shownTo = mutableMapOf<NativeScreen, MutableMap<Int, GuiItem>>()

    override fun createSurface(): MutableMap<Int, GuiItem> = mutableMapOf()
    override fun draw(surface: MutableMap<Int, GuiItem>, slot: Int, item: GuiItem?) {
        if (item == null) surface.remove(slot) else surface[slot] = item
    }
    override fun canView(player: LuxPlayer): Boolean = (player.handle as NativeScreen).online
    override fun isShowing(player: LuxPlayer): Boolean = (player.handle as NativeScreen).current === this
    override fun show(player: LuxPlayer, surface: MutableMap<Int, GuiItem>) {
        val screen = player.handle as NativeScreen
        val previous = screen.current
        previous?.viewerLeft(screen)
        showCount++
        shownTo[screen] = surface
        screen.current = this
    }
    override fun sync(player: LuxPlayer) {}
    override fun hide(player: LuxPlayer) = (player as TestPlayer).pressEscape()
}

class TestPagedBuilder : PaginatedGuiBuilder() {
    override fun build(): PaginatedGui = finish(TestGui(title, rows, items, contentPanes()))
}

/** Runs async work and next-tick work only when the test says so. */
class ManualScheduler : LuxScheduler {
    val nextTick = mutableListOf<Runnable>()
    val async = mutableListOf<Runnable>()
    val repeating = mutableListOf<Pair<Runnable, LuxTask>>()
    private var ids = 0

    override fun run(runnable: Runnable): LuxTask = MockLuxTaskStub(ids++, false).also { nextTick += runnable }
    override fun runAsync(runnable: Runnable): LuxTask = MockLuxTaskStub(ids++, true).also { async += runnable }
    override fun runLater(delayTicks: Long, runnable: Runnable): LuxTask = run(runnable)
    override fun runLaterAsync(delayTicks: Long, runnable: Runnable): LuxTask = runAsync(runnable)
    override fun runRepeating(delayTicks: Long, periodTicks: Long, runnable: Runnable): LuxTask =
        MockLuxTaskStub(ids++, false).also { repeating += runnable to it }
    override fun runRepeatingAsync(delayTicks: Long, periodTicks: Long, runnable: Runnable): LuxTask =
        MockLuxTaskStub(ids++, true).also { repeating += runnable to it }
    override fun cancelAll() {}

    fun tick() {
        val due = nextTick.toList()
        nextTick.clear()
        due.forEach { it.run() }
    }

    private class MockLuxTaskStub(override val id: Int, override val isAsync: Boolean) : LuxTask {
        override var isCancelled = false
        override fun cancel() { isCancelled = true }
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
        val player = TestPlayer()
        gui.open(player)

        gui.click(player.rewrapped(), 1, ClickType.LEFT)
        gui.setPage(player.rewrapped(), 1)
        gui.click(player.rewrapped(), 0, ClickType.LEFT)

        assertEquals(listOf(1, 2), clicked)
    }

    @Test
    fun `next and previous buttons move through every page for a new wrapper on each click`() {
        val gui = paged(5)
        val player = TestPlayer()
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
        val player = TestPlayer()
        gui.open(player)

        gui.click(player, 8, ClickType.LEFT)

        assertEquals(1, gui.getCurrentPage(player))
    }

    @Test
    fun `two viewers keep separate pages and separate surfaces`() {
        val gui = paged(5)
        val first = TestPlayer()
        val second = TestPlayer()
        gui.open(first)
        gui.open(second)

        gui.setPage(first, 2)

        assertEquals(0, gui.getCurrentPage(second))
        assertEquals("item_4", gui.shownTo[first.screen]!![0]?.material)
        assertEquals("item_0", gui.shownTo[second.screen]!![0]?.material)
        assertNotSame(gui.shownTo[first.screen], gui.shownTo[second.screen])
    }

    @Test
    fun `a gui without pages shares one surface between viewers`() {
        val gui = TestGui("Shared", 1, mapOf(0 to GuiItem("a")))
        val first = TestPlayer()
        val second = TestPlayer()
        gui.open(first)
        gui.open(second)

        gui.setItem(0, GuiItem("b"))

        assertSame(gui.shownTo[first.screen], gui.shownTo[second.screen])
        assertEquals("b", gui.shownTo[second.screen]!![0]?.material)
    }

    @Test
    fun `cells past the last item are empty and not clickable`() {
        val gui = paged(3)
        val player = TestPlayer()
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
        val player = TestPlayer()

        first.open(player)
        second.open(player)

        assertSame(second, player.screen.current)
        assertEquals("a", first.getItem(0)?.material)
        assertNull(second.getItem(player, 5))
        assertFalse(first.isViewing(player))
        assertTrue(second.isViewing(player))
    }

    @Test
    fun `opening the gui a player already views starts at the first page without a new screen`() {
        val gui = paged(5)
        val player = TestPlayer()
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
        val player = TestPlayer()

        build().open(player)
        player.pressEscape()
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
        val player = TestPlayer()
        dialog.open(player)

        player.pressEscape()
        assertNull(player.screen.current)
        scheduler.tick()

        assertSame(menu, player.screen.current)
    }

    @Test
    fun `a screen opened from onClose is dropped when the player went offline`() {
        val menu = TestGui("Menu", 1, emptyMap())
        val dialog = TestPagedBuilder().rows(1).onClose { menu.open(it) }.build() as TestGui
        val player = TestPlayer()
        dialog.open(player)
        player.screen.online = false

        player.pressEscape()
        scheduler.tick()

        assertFalse(menu.hasViewers())
    }

    @Test
    fun `a failing onClose does not stop the others or the caller`() {
        var ran = false
        val gui = TestPagedBuilder().rows(1).onClose { error("boom") }.onClose { ran = true }.build() as TestGui
        val player = TestPlayer()
        gui.open(player)

        player.pressEscape()

        assertTrue(ran)
        assertFalse(gui.hasViewers())
    }

    @Test
    fun `cooldown ignores repeated clicks per player and survives reopening`() {
        var clicks = 0
        val gui = TestGui("Cooldown", 1, mapOf(0 to GuiItem("a").cooldown(60_000).onClick { clicks++ }))
        val player = TestPlayer()
        val other = TestPlayer()
        gui.open(player)
        gui.open(other)

        repeat(3) { gui.click(player, 0, ClickType.LEFT) }
        gui.click(other, 0, ClickType.LEFT)
        player.pressEscape()
        gui.open(player)
        gui.click(player, 0, ClickType.LEFT)

        assertEquals(2, clicks)
    }

    @Test
    fun `single click runs once until the gui is opened again`() {
        var clicks = 0
        val gui = TestGui("Once", 1, mapOf(0 to GuiItem("a").singleClick().onClick { clicks++ }))
        val player = TestPlayer()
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
        val player = TestPlayer()
        gui.open(player)

        assertFalse(gui.click(player, 0, ClickType.LEFT))
        assertFalse(ran)
        scheduler.async.single().run()
        assertTrue(ran)
    }

    @Test
    fun `click only releases the item when the handler allows it`() {
        val gui = TestGui("Move", 1, mapOf(0 to GuiItem("a").onClick { it.isCancelled = false }, 1 to GuiItem("b")))
        val player = TestPlayer()
        gui.open(player)

        assertTrue(gui.click(player, 0, ClickType.LEFT))
        assertFalse(gui.click(player, 1, ClickType.LEFT))
        assertFalse(gui.click(player, 2, ClickType.LEFT))
    }

    @Test
    fun `a click from someone who is not viewing does nothing`() {
        var clicks = 0
        val gui = TestGui("Closed", 1, mapOf(0 to GuiItem("a").onClick { clicks++ }))

        assertFalse(gui.click(TestPlayer(), 0, ClickType.LEFT))
        assertEquals(0, clicks)
    }

    @Test
    fun `animations run only while someone watches and resume on reopen`() {
        val gui = TestPagedBuilder().rows(1).setAnimatedItem(0, 20L) { GuiItem("clock") }.build() as TestGui
        val player = TestPlayer()
        assertTrue(scheduler.repeating.isEmpty())

        gui.open(player)
        assertEquals(1, scheduler.repeating.size)
        player.pressEscape()
        assertTrue(scheduler.repeating[0].second.isCancelled)

        gui.open(player)
        assertEquals(2, scheduler.repeating.size)
        assertFalse(scheduler.repeating[1].second.isCancelled)
    }

    @Test
    fun `an async animation applies its item on the main thread`() {
        var frame = 0
        val gui = TestPagedBuilder().rows(1).setAnimatedItem(0, 20L, async = true) { GuiItem("frame_${frame++}") }.build() as TestGui
        gui.open(TestPlayer())

        scheduler.repeating.single().first.run()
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
}
