package com.novaco.luxapi.commons.condition

import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Declaring the variables of a [ConditionParser].
 */
class ConditionVariablesTest {

    @Test
    fun `refuses a name that is used twice`() {
        val failure = assertThrows(IllegalArgumentException::class.java) {
            ConditionParser<Unit> {
                number("level") { 1 }
                text("Level") { "one" }
            }
        }

        assertTrue(failure.message.orEmpty().contains("Level"), failure.message)
    }

    @Test
    fun `refuses a name a rule could not use`() {
        listOf("", "my level", "1st", "-x", "level>", "and", "OR", "not").forEach { name ->
            assertThrows(IllegalArgumentException::class.java, { ConditionParser<Unit> { flag(name) { true } } }, "'$name'")
        }
    }

    @Test
    fun `accepts every character of a word`() {
        val parser = ConditionParser<Unit> { number("stats.kill-count_1:a/b") { 5 } }

        assertTrue(parser.parse("stats.kill-count_1:a/b == 5")(Unit))
    }

    @Test
    fun `ignores variables declared later`() {
        lateinit var variables: ConditionVariables<Unit>
        val parser = ConditionParser<Unit> {
            flag("early") { true }
            variables = this
        }

        variables.flag("late") { true }

        assertTrue(parser.parse("early")(Unit))
        assertThrows(ConditionException::class.java) { parser.parse("late") }
    }

    @Test
    fun `keeps parsers apart`() {
        val other = ConditionParser<Unit> { flag("open") { true } }

        assertTrue(rules.parse("level > 5")(Subject(level = 9.0)))
        assertThrows(ConditionException::class.java) { other.parse("level > 5") }
    }
}
