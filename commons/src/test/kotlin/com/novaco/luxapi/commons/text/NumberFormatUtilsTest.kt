package com.novaco.luxapi.commons.text

import java.util.Locale
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class NumberFormatUtilsTest {

    @Test
    fun `test comma formatting for large numbers`() {
        assertEquals("1,000", NumberFormatUtils.formatWithCommas(1000))
        assertEquals("1,000,000", NumberFormatUtils.formatWithCommas(1000000))
        assertEquals("999", NumberFormatUtils.formatWithCommas(999))
    }

    @Test
    fun `test compact formatting`() {
        assertEquals("1K", NumberFormatUtils.formatWithSuffix(1000))
        assertEquals("1.5K", NumberFormatUtils.formatWithSuffix(1500))
        assertEquals("2.5M", NumberFormatUtils.formatWithSuffix(2500000))
    }

    @Test
    fun `a number that rounds up to the next unit uses that unit`() {
        assertEquals("1M", NumberFormatUtils.formatWithSuffix(999_999))
        assertEquals("999.99K", NumberFormatUtils.formatWithSuffix(999_990))
        assertEquals("1B", NumberFormatUtils.formatWithSuffix(999_999_999))
        assertEquals("1K", NumberFormatUtils.formatWithSuffix(999.999))
        assertEquals("999", NumberFormatUtils.formatWithSuffix(999))
        assertEquals("-1M", NumberFormatUtils.formatWithSuffix(-999_999))
        assertEquals("1500Q", NumberFormatUtils.formatWithSuffix(1.5e18))
    }

    @Test
    fun `numbers look the same for every machine locale`() {
        val original = Locale.getDefault()
        Locale.setDefault(Locale.GERMANY)
        try {
            assertEquals("1,000.5", NumberFormatUtils.formatWithCommas(1000.5))
            assertEquals("1.5K", NumberFormatUtils.formatWithSuffix(1500))
        } finally {
            Locale.setDefault(original)
        }
    }
}
