package com.novaco.luxapi.commons.config.type

import org.spongepowered.configurate.objectmapping.ConfigSerializable

/**
 * A config-serializable text progress bar — renders a filled/empty character run from a
 * 0.0-1.0 percentage, for chat, scoreboards, or lore lines.
 */
@ConfigSerializable
class ProgressBar {

    /**
     * The number of characters in the bar, without the prefixes.
     */
    var length: Int = 10

    /**
     * The character for the part that is done.
     */
    var filledChar: Char = '█'

    /**
     * The character for the part that is left.
     */
    var emptyChar: Char = '▒'

    /**
     * Text before the filled part, for example a color code.
     */
    var filledPrefix: String = ""

    /**
     * Text before the empty part, for example a color code.
     */
    var emptyPrefix: String = ""

    /**
     * Draws the bar.
     *
     * @param percentage From 0.0 to 1.0. Values outside are limited to that range.
     */
    fun render(percentage: Double): String {
        val clamped = percentage.coerceIn(0.0, 1.0)
        val filled = (length * clamped).toInt().coerceIn(0, length)
        val empty = length - filled

        return buildString {
            append(filledPrefix)
            repeat(filled) { append(filledChar) }
            append(emptyPrefix)
            repeat(empty) { append(emptyChar) }
        }
    }

    /**
     * Draws the bar for [progress] out of [total]. It is empty if [total] is not greater than zero.
     */
    fun render(progress: Double, total: Double): String {
        if (total <= 0.0) return render(0.0)
        return render(progress / total)
    }
}
