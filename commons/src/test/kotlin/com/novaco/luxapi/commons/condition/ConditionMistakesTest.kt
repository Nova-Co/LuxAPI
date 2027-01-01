package com.novaco.luxapi.commons.condition

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * What a server owner reads when a rule has a mistake.
 */
class ConditionMistakesTest {

    @Test
    fun `an empty rule is refused`() {
        assertMistake("", "Empty condition at position 1 in ''")
        assertMistake("   ", "Empty condition at position 1 in '   '")
    }

    @Test
    fun `an unknown variable lists the known ones`() {
        assertMistake(
            "levl > 50",
            "Unknown variable 'levl' at position 1 in 'levl > 50'. Known: level, biome, sneaking"
        )
    }

    @Test
    fun `an unknown character says how to write it`() {
        assertMistake(
            "level > 50 & sneaking",
            "Unexpected character '&' at position 12 in 'level > 50 & sneaking'. " +
                "Combine with 'and', 'or' and 'not', and put a value with special characters in quotes"
        )
    }

    @Test
    fun `a single equals sign names the right operator`() {
        assertMistake("level = 50", "Unexpected character '=' at position 7 in 'level = 50'. Compare with '=='")
    }

    @Test
    fun `a missing value is named`() {
        assertMistake("level >", "Missing value after '>' at position 8 in 'level >'")
        assertMistake("level > and sneaking", "Missing value after '>' at position 9 in 'level > and sneaking'")
    }

    @Test
    fun `a missing operator is named`() {
        assertMistake("level", "Missing operator after 'level' at position 6 in 'level'")
        assertMistake("level 50", "Missing operator after 'level' at position 7 in 'level 50'")
    }

    @Test
    fun `a missing variable is named`() {
        assertMistake("level > 50 and", "Missing variable at position 15 in 'level > 50 and'")
        assertMistake("()", "Missing variable at position 2 in '()'")
        assertMistake("and sneaking", "Missing variable at position 1 in 'and sneaking'")
    }

    @Test
    fun `a parenthesis without its partner is refused`() {
        assertMistake("(level > 50", "Missing ')' at position 12 in '(level > 50'")
        assertMistake("level > 50)", "Unexpected ')' at position 11 in 'level > 50)'")
    }

    @Test
    fun `text after the rule is refused`() {
        assertMistake("level > 50 sneaking", "Unexpected 'sneaking' at position 12 in 'level > 50 sneaking'")
    }

    @Test
    fun `an open quote is refused`() {
        assertMistake("biome == \"plains", "Quote is not closed at position 10 in 'biome == \"plains'")
    }

    @Test
    fun `an operator or value that does not fit the variable is refused`() {
        assertMistake("level > high", "'high' is not a number at position 9 in 'level > high'")
        assertMistake(
            "biome > plains",
            "'>' does not work with the text variable 'biome' at position 7 in 'biome > plains'. Use '==' or '!='"
        )
        assertMistake(
            "sneaking == true",
            "'==' does not work with the flag variable 'sneaking' at position 10 in 'sneaking == true'. " +
                "Write 'sneaking' or 'not sneaking'"
        )
    }

    @Test
    fun `refuses values that are not plain numbers`() {
        listOf("NaN", "Infinity", "1e3", "50d", "0x10", ".5", "5.", "-").forEach { value ->
            val message = messageOf("level > $value")

            assertTrue(message.contains("is not a number at position 9"), message)
        }
    }

    private fun assertMistake(text: String, expected: String) = assertEquals(expected, messageOf(text))

    private fun messageOf(text: String): String =
        assertThrows(ConditionException::class.java, { rules.parse(text) }, text).message.orEmpty()
}
