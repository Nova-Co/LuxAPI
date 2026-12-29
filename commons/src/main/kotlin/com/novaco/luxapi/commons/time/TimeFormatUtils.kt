package com.novaco.luxapi.commons.time

import com.novaco.luxapi.commons.i18n.LanguageManager
import com.novaco.luxapi.commons.player.LuxPlayer
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * A utility class designed to convert raw milliseconds into human-readable time strings.
 * Provides various formatting styles for different UX requirements (e.g., chat vs. scoreboards).
 */
object TimeFormatUtils {

    /**
     * Formats milliseconds into a short, concise string (e.g., "1d 2h 30m 15s").
     * Empty units (like 0 days or 0 hours) are automatically omitted for cleaner output.
     *
     * @param millis The time duration in milliseconds.
     * @return The formatted short time string.
     */
    fun formatShort(millis: Long): String {
        if (millis <= 0) return "0s"

        return joinUnits(millis, "d", "h", "m", "s")
    }

    /**
     * Formats milliseconds into a fully expanded, descriptive string
     * (e.g., "1 day, 2 hours, 30 minutes, 15 seconds").
     *
     * @param millis The time duration in milliseconds.
     * @return The formatted long time string.
     */
    fun formatLong(millis: Long): String {
        if (millis <= 0) return "0 seconds"

        val (days, hours, minutes, seconds) = TimeParts.of(millis)

        val parts = mutableListOf<String>()
        if (days > 0) parts.add("$days day${if (days > 1) "s" else ""}")
        if (hours > 0) parts.add("$hours hour${if (hours > 1) "s" else ""}")
        if (minutes > 0) parts.add("$minutes minute${if (minutes > 1) "s" else ""}")
        if (seconds > 0 || parts.isEmpty()) parts.add("$seconds second${if (seconds > 1) "s" else ""}")

        return parts.joinToString(", ")
    }

    /**
     * Formats milliseconds into a digital clock format (e.g., "01:30:15").
     * Ideal for scoreboards, action bars, or active countdowns.
     *
     * @param millis The time duration in milliseconds.
     * @return The formatted digital time string (HH:MM:SS or MM:SS).
     */
    fun formatDigital(millis: Long): String {
        if (millis <= 0) return "00:00"

        val (days, hours, minutes, seconds) = TimeParts.of(millis)
        val totalHours = days * 24 + hours

        return if (totalHours > 0) {
            String.format(Locale.ROOT, "%02d:%02d:%02d", totalHours, minutes, seconds)
        } else {
            String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
        }
    }

    /**
     * Converts milliseconds into a formatted string (e.g., "1h 30m" or "1 ชม. 30 นาที").
     *
     * @param millis The time in milliseconds.
     * @param player The target player used to determine the correct language locale.
     * @return A formatted string representation.
     */
    fun formatDuration(millis: Long, player: LuxPlayer? = null): String {
        if (millis <= 0) {
            return LanguageManager.getTranslation(player, "time.format.ready", "Ready")
        }

        return joinUnits(
            millis,
            LanguageManager.getTranslation(player, "time.format.day", "d"),
            LanguageManager.getTranslation(player, "time.format.hour", "h"),
            LanguageManager.getTranslation(player, "time.format.minute", "m"),
            LanguageManager.getTranslation(player, "time.format.second", "s")
        )
    }

    private fun joinUnits(millis: Long, day: String, hour: String, minute: String, second: String): String {
        val (days, hours, minutes, seconds) = TimeParts.of(millis)

        val builder = StringBuilder()
        if (days > 0) builder.append("$days$day ")
        if (hours > 0) builder.append("$hours$hour ")
        if (minutes > 0) builder.append("$minutes$minute ")
        if (seconds > 0 || builder.isEmpty()) builder.append("$seconds$second")

        return builder.toString().trim()
    }

    /**
     * A duration split into whole days and the hours, minutes and seconds left over.
     */
    private data class TimeParts(val days: Long, val hours: Long, val minutes: Long, val seconds: Long) {
        companion object {
            fun of(millis: Long) = TimeParts(
                days = TimeUnit.MILLISECONDS.toDays(millis),
                hours = TimeUnit.MILLISECONDS.toHours(millis) % 24,
                minutes = TimeUnit.MILLISECONDS.toMinutes(millis) % 60,
                seconds = TimeUnit.MILLISECONDS.toSeconds(millis) % 60
            )
        }
    }
}

/**
 * Extension function to convert a Long (representing milliseconds) directly into a short time string.
 */
fun Long.toShortTime(): String = TimeFormatUtils.formatShort(this)

/**
 * Extension function to convert a Long (representing milliseconds) directly into an expanded time string.
 */
fun Long.toLongTime(): String = TimeFormatUtils.formatLong(this)

/**
 * Extension function to convert a Long (representing milliseconds) directly into a digital clock string.
 */
fun Long.toDigitalTime(): String = TimeFormatUtils.formatDigital(this)