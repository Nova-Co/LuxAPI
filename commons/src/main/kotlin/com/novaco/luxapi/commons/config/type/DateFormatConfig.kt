package com.novaco.luxapi.commons.config.type

import org.spongepowered.configurate.objectmapping.ConfigSerializable
import java.text.SimpleDateFormat
import java.time.Instant
import java.util.Date

/**
 * A config-serializable date/time format pattern. Builds a fresh [SimpleDateFormat] per call
 * instead of caching one — [pattern] can be overwritten in place by [com.novaco.luxapi.commons.config.LuxConfig.reload],
 * so a cached formatter would silently go stale after a reload.
 */
@ConfigSerializable
class DateFormatConfig {

    /**
     * The pattern, as [SimpleDateFormat] reads it.
     */
    var pattern: String = "dd/MM/yyyy HH:mm:ss"

    /**
     * Formats [instant] in the time zone of the server.
     *
     * @throws IllegalArgumentException If [pattern] is not valid.
     */
    fun format(instant: Instant): String = format(Date.from(instant))

    /**
     * Formats [date] in the time zone of the server.
     *
     * @throws IllegalArgumentException If [pattern] is not valid.
     */
    fun format(date: Date): String = SimpleDateFormat(pattern).format(date)

    /**
     * Formats a time given in milliseconds, such as `System.currentTimeMillis()`, in the time zone of the server.
     *
     * @throws IllegalArgumentException If [pattern] is not valid.
     */
    fun format(epochMillis: Long): String = format(Date(epochMillis))

    companion object {
        /**
         * Creates a config section with [pattern].
         */
        fun of(pattern: String): DateFormatConfig = DateFormatConfig().apply { this.pattern = pattern }
    }
}
