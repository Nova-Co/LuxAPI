package com.novaco.luxapi.cobblemon.validation

import com.cobblemon.mod.common.util.party
import com.novaco.luxapi.commons.player.LuxPlayer
import net.minecraft.server.level.ServerPlayer

/**
 * Checks the party of a player against a list of [PartyRule]s, for example before a tournament battle.
 */
object PartyValidator {

    /**
     * Common rule presets for easy access. Covers only two clauses, not the full Smogon OU rules.
     */
    @Deprecated("Not the full Smogon OU rules. List the rules you want.", ReplaceWith("listOf(SpeciesClause(), ItemClause())"))
    val SMOGON_OU_RULES = listOf(SpeciesClause(), ItemClause())

    /**
     * A preset for draft leagues: no duplicate species and no legendary Pokemon.
     */
    @Deprecated("League rules differ. List the rules you want.", ReplaceWith("listOf(SpeciesClause(), NoLegendariesRule())"))
    val DRAFT_LEAGUE_RULES = listOf(SpeciesClause(), NoLegendariesRule())

    /**
     * Validates a player's active party against a list of rules.
     *
     * @param player The target player to validate.
     * @param rules A list of PartyRules to check against.
     * @return ValidationResult indicating success or the first failure reason.
     */
    fun validate(player: LuxPlayer, rules: List<PartyRule>): ValidationResult {
        val serverPlayer = player.handle as ServerPlayer
        val party = serverPlayer.party()

        val activeRoster = party.filterNotNull().filter { it.currentHealth > 0 }

        if (activeRoster.isEmpty()) {
            return ValidationResult(false, "Your party has no battle-ready Pokémon.")
        }

        for (rule in rules) {
            val result = rule.validate(activeRoster)
            if (!result.isValid) {
                return result
            }
        }

        return ValidationResult(true)
    }
}