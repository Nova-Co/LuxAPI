package com.novaco.luxapi.commons.gui

import com.novaco.luxapi.commons.LuxAPI
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class GuiScreensTest {

    private lateinit var originalProvider: () -> PaginatedGuiBuilder
    private val player = TestPlayer()

    @BeforeEach
    fun setup() {
        originalProvider = LuxAPI.paginatedGuiProvider
        LuxAPI.paginatedGuiProvider = { TestPagedBuilder() }
    }

    @AfterEach
    fun tearDown() {
        LuxAPI.paginatedGuiProvider = originalProvider
    }

    private fun clickItem(material: String) {
        val gui = player.screen.current!!
        val slot = (0 until gui.rows * 9).first { gui.getItem(player, it)?.material == material }
        gui.click(player.rewrapped(), slot, ClickType.LEFT)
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
        assertNull(player.screen.current)
    }

    @Test
    fun `cancel button and escape both cancel once`() {
        var cancelled = 0
        GuiScreens.confirm(player, "Sure?", buttons = buttons, onCancel = { cancelled++ }) {}
        clickItem("no")
        assertEquals(1, cancelled)

        GuiScreens.confirm(player, "Sure?", buttons = buttons, onCancel = { cancelled++ }) {}
        player.pressEscape()
        assertEquals(2, cancelled)
    }

    @Test
    fun `an answer that opens another gui leaves it open`() {
        val next = TestGui("Next", 1, emptyMap())
        GuiScreens.confirm(player, "Sure?", buttons = buttons) { next.open(it) }

        clickItem("yes")

        assertSame(next, player.screen.current)
    }

    @Test
    fun `select one returns the option from a later page`() {
        var picked: Int? = null
        GuiScreens.selectOne(player, "Pick", List(50) { it }, { item("option_$it") }, buttons = buttons) { _, option -> picked = option }

        clickItem("next")
        clickItem("option_47")

        assertEquals(47, picked)
        assertNull(player.screen.current)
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
        val gui = player.screen.current!!

        gui.click(player, 15, ClickType.LEFT)
        gui.click(player, 15, ClickType.LEFT)
        assertEquals("value_20", gui.getItem(player, 13)?.material)
        gui.click(player, 12, ClickType.LEFT)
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
        assertEquals("pvp:false", player.screen.current!!.getItem(player, 0)?.material)
    }
}
