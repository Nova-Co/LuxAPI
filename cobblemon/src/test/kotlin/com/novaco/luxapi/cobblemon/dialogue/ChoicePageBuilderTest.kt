package com.novaco.luxapi.cobblemon.dialogue

import com.cobblemon.mod.common.api.dialogue.input.DialogueOptionSetInput
import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class ChoicePageBuilderTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrap() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    private fun page() = ChoicePageBuilder("page", null, "Pick one")

    private fun values(builder: ChoicePageBuilder): List<String> =
        (builder.build().input as DialogueOptionSetInput).options.map { it.value }

    @Test
    fun `an input field after options is rejected`() {
        val builder = page().option("Yes")

        assertThrows<IllegalStateException> { builder.appendInputField("Name") { _, _, _ -> } }
    }

    @Test
    fun `an option after an input field is rejected`() {
        val builder = page().appendInputField("Name") { _, _, _ -> }

        assertThrows<IllegalStateException> { builder.option("Yes") }
    }

    @Test
    fun `options with the same text get different values`() {
        val values = values(page().option("Buy It").option("buy it").option("Buy it 2").option("Leave"))

        assertEquals(listOf("buy_it", "leave"), listOf(values.first(), values.last()))
        assertEquals(4, values.toSet().size)
    }
}
