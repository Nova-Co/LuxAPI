package com.novaco.luxapi.cobblemon

import com.novaco.luxapi.cobblemon.battle.BattleManager
import com.novaco.luxapi.cobblemon.battle.LuxBattleBuilder
import com.novaco.luxapi.cobblemon.economy.PokemonPriceCalculator
import com.novaco.luxapi.cobblemon.pokemon.PokemonPropertyManager
import com.novaco.luxapi.cobblemon.starter.StarterManager
import com.novaco.luxapi.cobblemon.validation.PartyValidator
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.lang.reflect.AnnotatedElement

/**
 * Checks that API which leaves in 2.0 is still there and tells its users.
 */
@Suppress("DEPRECATION")
class DeprecatedApiTest {

    private fun method(type: Class<*>, name: String): AnnotatedElement = type.declaredMethods.first { it.name == name }

    @Test
    fun `API that leaves in 2_0 is marked as deprecated`() {
        val leaving = mapOf(
            "PokemonPriceCalculator" to PokemonPriceCalculator::class.java,
            "SMOGON_OU_RULES" to method(PartyValidator::class.java, "getSMOGON_OU_RULES\$annotations"),
            "DRAFT_LEAGUE_RULES" to method(PartyValidator::class.java, "getDRAFT_LEAGUE_RULES\$annotations"),
            "startAgainstNPC" to method(LuxBattleBuilder::class.java, "startAgainstNPC"),
            "forceBattleNPC" to method(Class.forName("com.novaco.luxapi.cobblemon.battle.BattleExtensionsKt"), "forceBattleNPC"),
            "executeCrashSafeTurn" to method(BattleManager::class.java, "executeCrashSafeTurn"),
            "getStarterList" to method(StarterManager::class.java, "getStarterList"),
            "requestStarterChoice" to method(StarterManager::class.java, "requestStarterChoice"),
            "chooseStarter" to method(StarterManager::class.java, "chooseStarter"),
            "setAlpha" to method(PokemonPropertyManager::class.java, "setAlpha"),
            "isAlpha" to method(PokemonPropertyManager::class.java, "isAlpha")
        )

        val unmarked = leaving.filterValues { !it.isAnnotationPresent(java.lang.Deprecated::class.java) && !it.isAnnotationPresent(Deprecated::class.java) }.keys

        assertEquals(emptySet<String>(), unmarked)
    }

    @Test
    fun `the rule presets keep their rules`() {
        assertEquals(listOf("Species Clause", "Item Clause"), PartyValidator.SMOGON_OU_RULES.map { it.ruleName })
        assertEquals(listOf("Species Clause", "No Legendaries"), PartyValidator.DRAFT_LEAGUE_RULES.map { it.ruleName })
    }
}
