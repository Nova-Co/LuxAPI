package com.novaco.luxapi.cobblemon.dialogue

import com.cobblemon.mod.common.api.dialogue.ActiveDialogue
import com.cobblemon.mod.common.api.dialogue.Dialogue
import com.cobblemon.mod.common.api.dialogue.input.DialogueNoInput
import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

/**
 * Checks that fixed and dynamic text pages advance and handle ESC in the same way.
 */
class DialogueBuilderPageTest {

    @BeforeEach
    fun setUp() {
        SharedConstants.tryDetectVersion()
        Bootstrap.bootStrap()
    }

    private fun builders(
        nextPageId: String? = null,
        onEnter: ((ActiveDialogue) -> Unit)? = null,
        escapeAction: ((ActiveDialogue) -> Unit)? = null
    ): List<Dialogue> = listOf(
        DialogueBuilder().addPage("first", null, "Hello", nextPageId, onEnter = onEnter, escapeAction = escapeAction),
        DialogueBuilder().addDynamicPage("first", null, { "Hello" }, nextPageId, onEnter = onEnter, escapeAction = escapeAction)
    ).map { it.addPage(id = "second", text = "Bye").buildAndRegister("luxapi:page_test") }

    private fun activeFor(dialogue: Dialogue): ActiveDialogue = mock { on { dialogueReference } doReturn dialogue }

    private fun Dialogue.firstInput() = pages.first().input as DialogueNoInput

    @Test
    fun `page shows its text`() {
        builders().forEach { dialogue ->
            assertEquals("Hello", dialogue.pages.first().lines.single().invoke(activeFor(dialogue)).string)
        }
    }

    @Test
    fun `page runs its action and opens the next page`() {
        var entered = 0
        builders(nextPageId = "second", onEnter = { entered++ }).forEach { dialogue ->
            val active = activeFor(dialogue)
            dialogue.firstInput().action.invoke(active, "")
            verify(active).setPage(dialogue.pages[1])
        }
        assertEquals(2, entered)
    }

    @Test
    fun `page without a next page closes the dialogue`() {
        builders().forEach { dialogue ->
            val active = activeFor(dialogue)
            dialogue.firstInput().action.invoke(active, "")
            verify(active).close()
        }
    }

    @Test
    fun `escape action is optional`() {
        var escaped = 0
        builders(escapeAction = { escaped++ }).forEach { it.pages.first().escapeAction!!.invoke(activeFor(it), "") }
        assertEquals(2, escaped)
        builders().forEach { assertNull(it.pages.first().escapeAction) }
    }
}
