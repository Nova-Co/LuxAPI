package com.novaco.luxapi.core.text

import com.novaco.luxapi.commons.extensions.colorize
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.minecraft.network.chat.Style
import net.minecraft.network.chat.TextColor

/**
 * A utility class for handling Minecraft text components and color codes.
 */
object TextUtils {

    private val HEX_TOKEN = Regex("&#([A-Fa-f0-9]{6})")
    private val HEX_COLOR = Regex("(?i)§x((?:§[0-9A-F]){6})")
    private val LEGACY_CODE = Regex("(?i)[&§][0-9A-FK-OR]")

    /**
     * Converts a string with color codes such as `&a`, `&l` and `&#RRGGBB` into a colored Component.
     * An `&` that does not start a color code is kept. A hex color ends earlier formatting such as
     * bold, the same way `&a` does.
     */
    fun format(text: String): Component {
        val colorized = text.colorize()
        val matches = HEX_COLOR.findAll(colorized).toList()
        if (matches.isEmpty()) return Component.literal(colorized)

        val root: MutableComponent = Component.literal(colorized.substring(0, matches.first().range.first))
        matches.forEachIndexed { index, match ->
            val end = matches.getOrNull(index + 1)?.range?.first ?: colorized.length
            val rgb = match.groupValues[1].replace("§", "").toInt(16)
            val style = Style.EMPTY.withColor(rgb)
                .withBold(false).withItalic(false).withUnderlined(false).withStrikethrough(false).withObfuscated(false)
            root.append(Component.literal(colorized.substring(match.range.last + 1, end)).withStyle(style))
        }
        return root
    }

    /**
     * Helper method for converting a list of strings to components.
     */
    fun formatList(lines: List<String>): List<Component> {
        return lines.map { format(it) }
    }

    /**
     * Removes both legacy (&/§) and hex (&#RRGGBB) color codes, leaving plain text.
     */
    fun strip(text: String): String {
        return LEGACY_CODE.replace(HEX_TOKEN.replace(text, ""), "")
    }

    /**
     * Same as [format], which also converts `&#RRGGBB`.
     */
    @Deprecated("Does the same as format.", ReplaceWith("format(text)"))
    fun formatHex(text: String): Component = format(text)

    /**
     * Renders [text] as a smooth per-character color gradient from [from] to [to]. Emoji made of one code point stay whole.
     */
    fun gradient(text: String, from: TextColor, to: TextColor): Component {
        val root: MutableComponent = Component.empty()
        val codePoints = text.codePoints().toArray()
        val lastIndex = (codePoints.size - 1).coerceAtLeast(1)

        codePoints.forEachIndexed { index, codePoint ->
            val ratio = index.toDouble() / lastIndex
            val color = TextColor.fromRgb(lerpColor(from.value, to.value, ratio))
            root.append(Component.literal(Character.toString(codePoint)).withStyle(Style.EMPTY.withColor(color)))
        }
        return root
    }

    private fun lerpChannel(a: Int, b: Int, t: Double): Int {
        return (a + (b - a) * t).toInt().coerceIn(0, 255)
    }

    private fun lerpColor(a: Int, b: Int, t: Double): Int {
        val r = lerpChannel((a shr 16) and 0xFF, (b shr 16) and 0xFF, t)
        val g = lerpChannel((a shr 8) and 0xFF, (b shr 8) and 0xFF, t)
        val bl = lerpChannel(a and 0xFF, b and 0xFF, t)
        return (r shl 16) or (g shl 8) or bl
    }
}