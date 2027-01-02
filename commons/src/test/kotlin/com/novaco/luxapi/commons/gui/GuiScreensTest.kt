package com.novaco.luxapi.commons.gui

import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.event.EventBus
import com.novaco.luxapi.commons.event.player.PlayerChatEvent
import com.novaco.luxapi.commons.event.player.PlayerQuitEvent
import com.novaco.luxapi.commons.scheduler.LuxScheduler
import com.novaco.luxapi.testing.FakeLuxPlayer
import com.novaco.luxapi.testing.ManualScheduler
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class GuiScreensTest {

    private lateinit var originalProvider: () -> PaginatedGuiBuilder
    private lateinit var originalScheduler: () -> LuxScheduler
    private lateinit var scheduler: ManualScheduler
    private val player = FakeLuxPlayer()
    private lateinit var builder: TestPagedBuilder

    @BeforeEach
    fun setup() {
        originalProvider = LuxAPI.paginatedGuiProvider
        originalScheduler = LuxAPI.schedulerProvider
        scheduler = ManualScheduler()
        LuxAPI.paginatedGuiProvider = { TestPagedBuilder().also { builder = it } }
        LuxAPI.schedulerProvider = { scheduler }
    }

    @AfterEach
    fun tearDown() {
        EventBus.clear()
        LuxAPI.paginatedGuiProvider = originalProvider
        LuxAPI.schedulerProvider = originalScheduler
    }

    private fun clickItem(material: String) {
        val slot = player.screen!!.items.entries.first { it.value.material == material }.key
        builder.gui.click(player.rewrapped(), slot, ClickType.LEFT)
    }

    private val buttons = ScreenButtons(
        confirm = item("yes"), cancel = item("no"), next = item("next"), previous = item("previous")
    )

    @Test
    fun `confirm answers once and closes`() {
        val answers = mutableListOf<String>()
        GuiScreens.confirm(player, "Sure?", buttons = buttons, onCancel = { answers += "no" }) { answers += "yes" }

        clickItem("yes")

        assertEquals(listOf("yes"), answers)
        assertNull(player.screen)
    }

    @Test
    fun `cancel button and escape both cancel once`() {
        var cancelled = 0
        GuiScreens.confirm(player, "Sure?", buttons = buttons, onCancel = { cancelled++ }) {}
        clickItem("no")
        assertEquals(1, cancelled)

        GuiScreens.confirm(player, "Sure?", buttons = buttons, onCancel = { cancelled++ }) {}
        player.screen!!.close()
        assertEquals(2, cancelled)
    }

    @Test
    fun `an answer that opens another gui leaves it open`() {
        val next = TestGui("Next", 1, emptyMap())
        GuiScreens.confirm(player, "Sure?", buttons = buttons) { next.open(it) }

        clickItem("yes")

        assertTrue(next.isViewing(player))
        assertEquals("Next", player.screen?.title)
    }

    @Test
    fun `select one returns the option from a later page`() {
        var picked: Int? = null
        GuiScreens.selectOne(player, "Pick", List(50) { it }, { item("option_$it") }, buttons = buttons) { _, option -> picked = option }

        clickItem("next")
        clickItem("option_47")

        assertEquals(47, picked)
        assertNull(player.screen)
    }

    @Test
    fun `select many toggles options and returns them in order`() {
        var picked: Set<String>? = null
        GuiScreens.selectMany(
            player, "Pick", listOf("a", "b", "c"), { option, on -> item(if (on) "$option+" else option) },
            selected = setOf("b"), buttons = buttons
        ) { _, options -> picked = options }

        clickItem("c")
        clickItem("b+")
        clickItem("a")
        clickItem("yes")

        assertEquals(listOf("a", "c"), picked?.toList())
    }

    @Test
    fun `number stays inside its range`() {
        var amount: Int? = null
        GuiScreens.number(
            player, "Amount", initial = 5, range = 1..20, steps = listOf(1, 10),
            render = { item("value_$it") }, buttons = buttons
        ) { _, value -> amount = value }
        val screen = player.screen!!

        screen.click(15)
        screen.click(15)
        assertEquals("value_20", screen.items[13]?.material)
        screen.click(12)
        clickItem("yes")

        assertEquals(19, amount)
    }

    @Test
    fun `toggle reports the new state and redraws it`() {
        val on = mutableSetOf("pvp")
        GuiScreens.toggle(
            player, "Settings", listOf("pvp", "chat"), { it in on }, { option, enabled -> item("$option:$enabled") }
        ) { _, option, enabled -> if (enabled) on += option else on -= option }

        clickItem("pvp:true")
        clickItem("chat:false")

        assertEquals(setOf("chat"), on)
        assertEquals("pvp:false", player.screen!!.items[0]?.material)
    }

    @Test
    fun `textInput closes open gui, prompts player, captures next chat without broadcast and delivers on main thread`() {
        TestGui("Shop", 1, emptyMap()).open(player)
        val received = mutableListOf<String>()
        var cancelled = 0

        GuiScreens.textInput(player, "Enter price:", onCancel = { cancelled++ }) { _, text -> received += text }

        assertNull(player.screen)
        assertEquals(listOf("Enter price:"), player.messages)

        val other = FakeLuxPlayer(name = "Misty")
        val otherChat = PlayerChatEvent(other, "hello", recipients = mutableSetOf(player, other))
        EventBus.fire(otherChat)
        assertFalse(otherChat.isCancelled)

        val reply = PlayerChatEvent(player, "2500", recipients = mutableSetOf(player, other))
        EventBus.fire(reply)
        assertTrue(reply.isCancelled)
        assertTrue(received.isEmpty())

        scheduler.tick(1)
        assertEquals(listOf("2500"), received)
        assertEquals(0, cancelled)

        val followUp = PlayerChatEvent(player, "normal chat", recipients = mutableSetOf(player, other))
        EventBus.fire(followUp)
        assertFalse(followUp.isCancelled)
    }

    @Test
    fun `textInput cancels on keyword, timeout, quit, or newer prompt`() {
        var cancelled = 0
        var inputs = 0
        GuiScreens.textInput(player, "Search:", cancelKeyword = "cancel", onCancel = { cancelled++ }) { _, _ -> inputs++ }
        val cancelChat = PlayerChatEvent(player, " CANCEL ", recipients = mutableSetOf(player))
        EventBus.fire(cancelChat)
        assertTrue(cancelChat.isCancelled)
        scheduler.tick(1)
        assertEquals(1, cancelled)
        assertEquals(0, inputs)

        GuiScreens.textInput(player, "Search:", timeoutMillis = 200L, onCancel = { cancelled++ }) { _, _ -> inputs++ }
        scheduler.tick(4)
        assertEquals(2, cancelled)

        GuiScreens.textInput(player, "Search:", onCancel = { cancelled++ }) { _, _ -> inputs++ }
        EventBus.fire(PlayerQuitEvent(player))
        assertEquals(3, cancelled)

        GuiScreens.textInput(player, "First:", onCancel = { cancelled++ }) { _, _ -> inputs++ }
        GuiScreens.textInput(player, "Second:", onCancel = { cancelled++ }) { _, _ -> inputs++ }
        assertEquals(4, cancelled)
        EventBus.fire(PlayerChatEvent(player, "pikachu", recipients = mutableSetOf(player)))
        scheduler.tick(1)
        assertEquals(1, inputs)
    }
}
