package com.novaco.luxapi.cobblemon.validation

import com.cobblemon.mod.common.pokemon.Pokemon

/**
 * Represents the result of a party validation check.
 */
data class ValidationResult(val isValid: Boolean, val reason: String? = null)

/**
 * The base interface for all competitive party rules.
 * Developers can create custom rules by implementing this interface.
 */
interface PartyRule {
    /**
     * The name of the rule, for example to show to players.
     */
    val ruleName: String

    /**
     * Checks [party] against this rule.
     *
     * @param party The Pokemon to check. [PartyValidator] leaves out empty slots and fainted Pokemon.
     * @return Whether the party is allowed, with the reason if it is not.
     */
    fun validate(party: List<Pokemon>): ValidationResult
}