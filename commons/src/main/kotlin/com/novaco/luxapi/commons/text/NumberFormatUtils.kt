package com.novaco.luxapi.commons.text

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.pow

/**
 * A utility class designed to parse and format raw numerical values into human-readable strings.
 * Ideal for displaying economy balances, player statistics, and damage indicators.
 * The output is the same for every server locale: a comma between thousands, a dot before decimals.
 */
object NumberFormatUtils {

    private val SUFFIXES = arrayOf("", "K", "M", "B", "T", "Q")

    /**
     * Formats a raw number by inserting commas for standard readability.
     * Example: 1500000.5 -> "1,500,000.5"
     *
     * @param value The numerical value to format (Int, Double, Float, Long).
     * @return The formatted string with commas.
     */
    fun formatWithCommas(value: Number): String {
        return format("#,###.##", value.toDouble())
    }

    /**
     * Shortens a large number to at most two decimals, rounded, and appends a suffix.
     * Example: 1500000 -> "1.5M", 2500 -> "2.5K"
     *
     * @param value The numerical value to format.
     * @return The abbreviated string with the appropriate suffix.
     */
    fun formatWithSuffix(value: Number): String {
        val num = value.toDouble()

        if (num.isNaN() || num.isInfinite()) return num.toString()
        if (num < 0) return "-" + formatWithSuffix(-num)

        var index = 0
        while (index < SUFFIXES.lastIndex && roundsToNextUnit(num / divisor(index))) index++
        if (index == 0) return formatWithCommas(num)

        return format("#.##", num / divisor(index)) + SUFFIXES[index]
    }

    private fun divisor(index: Int): Double = 10.0.pow(index * 3)

    private fun roundsToNextUnit(value: Double): Boolean =
        BigDecimal(value).setScale(2, RoundingMode.HALF_EVEN) >= BigDecimal(1000)

    private fun format(pattern: String, value: Double): String =
        DecimalFormat(pattern, DecimalFormatSymbols(Locale.ROOT)).format(value)
}

/**
 * Extension function to instantly format any Number type with commas.
 * Usage: val display = playerBalance.toCommas()
 */
fun Number.toCommas(): String = NumberFormatUtils.formatWithCommas(this)

/**
 * Extension function to instantly abbreviate any Number type with a suffix.
 * Usage: val display = damageOutput.toSuffix()
 */
fun Number.toSuffix(): String = NumberFormatUtils.formatWithSuffix(this)