package com.novaco.luxapi.commons.extensions

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class StringExtensionsTest {

    @Test
    fun `test color code translation`() {
        val rawText = "&aHello &bWorld"
        // Assuming your extension is called colorize() and it replaces '&' with Minecraft's '§'
        val coloredText = rawText.colorize()

        assertEquals("§aHello §bWorld", coloredText, "Ampersands should be translated to section symbols")
    }

    @Test
    fun `test stray ampersand is left untouched`() {
        val rawText = "Fish & Chips"
        val coloredText = rawText.colorize()

        assertEquals("Fish & Chips", coloredText, "An '&' not followed by a valid format code must not be converted")
    }

    @Test
    fun `test strip colors`() {
        val coloredText = "§cWarning! §ePay attention."
        // Assuming stripColors() removes the formatting
        val plainText = coloredText.stripColors()

        assertEquals("Warning! Pay attention.", plainText, "All color formatting should be removed")
    }

    @Test
    fun `strip colors removes ampersand and hex codes`() {
        assertEquals("Sale & more", "&aSale &#FF8800& more&r".stripColors())
    }

    @Test
    fun `strip colors leaves no code behind when codes are nested`() {
        listOf("&&aaHi", "&§aaHi", "§&aaHi", "&&#FF8800aHi", "&#FF&a8800Hi").forEach { typed ->
            val plain = typed.stripColors()

            assertEquals(plain, plain.colorize(), "A code survived in '$typed'")
            assertEquals("Hi", plain, "Wrong text for '$typed'")
        }
    }
}