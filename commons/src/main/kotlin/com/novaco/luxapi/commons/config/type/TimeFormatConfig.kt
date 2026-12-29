package com.novaco.luxapi.commons.config.type

import com.novaco.luxapi.commons.time.TimeFormatUtils
import org.spongepowered.configurate.objectmapping.ConfigSerializable
import java.time.Duration
import java.util.concurrent.TimeUnit

/**
 * A config-serializable choice of duration formatting style, delegating the actual formatting
 * to [TimeFormatUtils] rather than reimplementing it.
 */
@ConfigSerializable
class TimeFormatConfig {

    /**
     * How a duration is written: `1d 2h 30m` for SHORT, `1 day, 2 hours, 30 minutes` for LONG, `26:30:00` for DIGITAL.
     */
    enum class Style { SHORT, LONG, DIGITAL }

    /**
     * The style to use.
     */
    var style: Style = Style.SHORT

    /**
     * Formats a duration given in milliseconds.
     */
    fun format(millis: Long): String = when (style) {
        Style.SHORT -> TimeFormatUtils.formatShort(millis)
        Style.LONG -> TimeFormatUtils.formatLong(millis)
        Style.DIGITAL -> TimeFormatUtils.formatDigital(millis)
    }

    /**
     * Formats [duration].
     */
    fun format(duration: Duration): String = format(duration.toMillis())

    /**
     * Formats a duration of [amount] in [unit].
     */
    fun format(amount: Long, unit: TimeUnit): String = format(unit.toMillis(amount))

    companion object {
        /**
         * Creates a config section with [style].
         */
        fun of(style: Style): TimeFormatConfig = TimeFormatConfig().apply { this.style = style }
    }
}
