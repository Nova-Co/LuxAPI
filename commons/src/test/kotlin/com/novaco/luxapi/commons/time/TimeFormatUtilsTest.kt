package com.novaco.luxapi.commons.time

import java.util.Locale
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TimeFormatUtilsTest {

    @Test
    fun `test zero or negative time returns ready format`() {
        assertEquals("Ready", TimeFormatUtils.formatDuration(0L, null))
        assertEquals("Ready", TimeFormatUtils.formatDuration(-5000L, null))
    }

    @Test
    fun `test exact time formatting`() {
        // 1 Second = 1000ms
        assertEquals("1s", TimeFormatUtils.formatDuration(1000L, null))

        // 1 Minute, 5 Seconds = 65000ms
        assertEquals("1m 5s", TimeFormatUtils.formatDuration(65000L, null))

        // 1 Hour = 3600000ms
        assertEquals("1h", TimeFormatUtils.formatDuration(3600000L, null))

        // 1 Day, 2 Hours, 30 Minutes = (86400 + 7200 + 1800) * 1000
        val complexTime = (86400L + 7200L + 1800L) * 1000L
        assertEquals("1d 2h 30m", TimeFormatUtils.formatDuration(complexTime, null))
    }

    @Test
    fun `test time formatting without trailing units`() {
        // 2 Minutes exactly (should not show 0s)
        assertEquals("2m", TimeFormatUtils.formatDuration(120000L, null))
    }

    @Test
    fun `digital time uses the same digits for every machine locale`() {
        val original = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag("th-TH-u-nu-thai"))
        try {
            assertEquals("01:05", TimeFormatUtils.formatDigital(65_000L))
            assertEquals("01:00:05", TimeFormatUtils.formatDigital(3_605_000L))
        } finally {
            Locale.setDefault(original)
        }
    }

    @Test
    fun `short time skips empty units and shows zero seconds only alone`() {
        assertEquals("0s", TimeFormatUtils.formatShort(-1L))
        assertEquals("0s", TimeFormatUtils.formatShort(999L))
        assertEquals("1m", TimeFormatUtils.formatShort(60_000L))
        assertEquals("1d 2h 30m 15s", TimeFormatUtils.formatShort(95_415_000L))
        assertEquals("2d 5s", TimeFormatUtils.formatShort(172_805_000L))
    }

    @Test
    fun `long time uses singular and plural units`() {
        assertEquals("0 seconds", TimeFormatUtils.formatLong(0L))
        assertEquals("0 second", TimeFormatUtils.formatLong(999L))
        assertEquals("1 day, 1 hour, 1 minute, 1 second", TimeFormatUtils.formatLong(90_061_000L))
        assertEquals("2 days, 2 hours, 2 minutes, 2 seconds", TimeFormatUtils.formatLong(180_122_000L))
    }

    @Test
    fun `digital time counts days as hours`() {
        assertEquals("00:00", TimeFormatUtils.formatDigital(0L))
        assertEquals("26:30:15", TimeFormatUtils.formatDigital(95_415_000L))
    }

    @Test
    fun `duration under a second shows zero seconds`() {
        assertEquals("0s", TimeFormatUtils.formatDuration(999L))
        assertEquals("1d 2h 30m 15s", TimeFormatUtils.formatDuration(95_415_000L))
    }
}
