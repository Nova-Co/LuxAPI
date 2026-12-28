package com.novaco.luxapi.core.text

import com.novaco.luxapi.commons.extensions.colorize
import net.minecraft.SharedConstants
import net.minecraft.network.chat.TextColor
import net.minecraft.server.Bootstrap
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test

class TextUtilsTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun initMinecraft() {
            // Bootstraps Minecraft's internal registries so Component.literal() works properly in a test environment.
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    @Test
    fun `test basic color formatting`() {
        val raw = "&cError: &fSomething went wrong"
        val component = TextUtils.format(raw)

        // The & should be replaced with the section sign §
        val expectedText = "§cError: §fSomething went wrong"
        assertEquals(expectedText, component.string, "The legacy ampersand codes must be correctly converted to section signs.")
    }

    @Test
    fun `an ampersand that starts no color code is kept`() {
        assertEquals("Fish & Chips §aok", TextUtils.format("Fish & Chips &aok").string)
    }

    @Test
    fun `hex colors become real component colors and end earlier formatting`() {
        for (raw in listOf("&lA&#FF8800B&lC&#00ff00D", "&lA&#FF8800B&lC&#00ff00D".colorize())) {
            val parts = TextUtils.format(raw)
            assertEquals("§lAB§lCD", parts.string)
            assertEquals(listOf(0xFF8800, 0x00FF00), parts.siblings.map { it.style.color?.value })
            assertEquals(listOf(false, false), parts.siblings.map { it.style.isBold || it.style.isItalic })
            assertEquals(parts, TextUtils.formatHex(raw))
        }
    }

    @Test
    fun `test format list logic`() {
        val rawList = listOf("&aLine 1", "&bLine 2")
        val components = TextUtils.formatList(rawList)

        assertEquals(2, components.size, "List should retain its size.")
        assertEquals("§aLine 1", components[0].string)
        assertEquals("§bLine 2", components[1].string)
    }

    @Test
    fun `test formatting string without color codes remains unchanged`() {
        val raw = "Plain text message"
        val component = TextUtils.format(raw)

        assertEquals(raw, component.string, "Strings without ampersands should render exactly as input.")
    }

    @Test
    fun `a gradient keeps emoji in one piece`() {
        val parts = TextUtils.gradient("a\uD83D\uDE00b", TextColor.fromRgb(0x000000), TextColor.fromRgb(0x0000C8)).siblings

        assertEquals(listOf("a", "\uD83D\uDE00", "b"), parts.map { it.string })
        assertEquals(listOf(0, 100, 200), parts.map { it.style.color?.value })
    }
}
