package com.novaco.luxapi.cobblemon.economy

import java.util.UUID

/**
 * Extensible tax hook for GTS purchases. Every registered [TradeTaxCalculator] runs in
 * registration order, each seeing the running tax total from the previous one.
 */
object TradeTaxManager {

    private val calculators = mutableListOf<TradeTaxCalculator>()

    /**
     * Registers a custom tax rule into the global tax chain.
     */
    fun registerTaxCalculator(calculator: TradeTaxCalculator) {
        calculators.add(calculator)
    }

    /**
     * Folds [price] through every registered [TradeTaxCalculator] and returns the final tax
     * amount, clamped to `[0.0, price]` so a misconfigured rule can never invert or exceed
     * the sale price.
     *
     * @throws IllegalArgumentException if [price] is negative or NaN.
     * @throws IllegalStateException if the rules return NaN.
     */
    fun calculateTax(sellerUuid: UUID, price: Double): Double {
        require(price >= 0.0) { "price must not be negative or NaN: $price" }
        var tax = 0.0
        for (calculator in calculators) {
            tax = calculator.calculateTax(sellerUuid, price, tax)
        }
        check(!tax.isNaN()) { "A trade tax rule returned NaN for price $price" }
        return tax.coerceIn(0.0, price)
    }
}

/**
 * Functional interface for custom developer tax rules.
 */
fun interface TradeTaxCalculator {
    /**
     * Returns the new tax for a sale.
     *
     * @param sellerUuid The player who sells.
     * @param price The sale price.
     * @param currentTax The tax after the rules that ran before this one.
     */
    fun calculateTax(sellerUuid: UUID, price: Double, currentTax: Double): Double
}
