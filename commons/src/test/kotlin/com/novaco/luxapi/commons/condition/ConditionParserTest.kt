package com.novaco.luxapi.commons.condition

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * What a rule is checked against in the tests of this package.
 */
internal data class Subject(val level: Double = 0.0, val biome: String? = null, val sneaking: Boolean = false)

/**
 * A parser with one variable of each kind.
 */
internal val rules = ConditionParser<Subject> {
    number("level") { it.level }
    text("biome") { it.biome }
    flag("sneaking") { it.sneaking }
}

/**
 * Rules that are written correctly.
 */
class ConditionParserTest {

    @Test
    fun `compares numbers`() {
        val subject = Subject(level = 50.0)

        assertRule(true, "level == 50", subject)
        assertRule(true, "level >= 50", subject)
        assertRule(true, "level <= 50", subject)
        assertRule(false, "level != 50", subject)
        assertRule(false, "level > 50", subject)
        assertRule(false, "level < 50", subject)
    }

    @Test
    fun `reads negative, decimal and quoted numbers`() {
        val subject = Subject(level = 1.0)

        assertRule(true, "level > -3", subject)
        assertRule(true, "level > 0.5", subject)
        assertRule(true, "level == \"1\"", subject)
    }

    @Test
    fun `a variable that is not a number only differs`() {
        val subject = Subject(level = Double.NaN)

        assertRule(true, "level != 5", subject)
        assertRule(false, "level == 5", subject)
        assertRule(false, "level > 5", subject)
        assertRule(false, "level <= 5", subject)
    }

    @Test
    fun `compares text without upper and lower case`() {
        val subject = Subject(biome = "Plains")

        assertRule(true, "biome == plains", subject)
        assertRule(true, "biome == PLAINS", subject)
        assertRule(true, "biome != desert", subject)
    }

    @Test
    fun `reads ids as one word`() {
        val end = Subject(biome = "minecraft:the_end")

        assertRule(true, "biome == minecraft:the_end", end)
        assertRule(true, "biome == \"minecraft:the_end\"", end)
        assertRule(true, "biome == 7th-isle.a/b", Subject(biome = "7th-isle.a/b"))
    }

    @Test
    fun `text without a value equals nothing`() {
        assertRule(false, "biome == plains", Subject(biome = null))
        assertRule(true, "biome != plains", Subject(biome = null))
    }

    @Test
    fun `reads a quoted text as one value`() {
        assertRule(true, "biome == \"rock and (roll) >= 'x'\"", Subject(biome = "rock and (roll) >= 'x'"))
        assertRule(true, "biome == 'not'", Subject(biome = "not"))
        assertRule(true, "biome == ''", Subject(biome = ""))
    }

    @Test
    fun `reads flags`() {
        val subject = Subject(sneaking = true)

        assertRule(true, "sneaking", subject)
        assertRule(false, "not sneaking", subject)
        assertRule(true, "not not sneaking", subject)
    }

    @Test
    fun `not binds before and, and before or`() {
        val sneaking = Subject(sneaking = true)

        assertRule(true, "sneaking or level > 5 and biome == plains", sneaking)
        assertRule(false, "(sneaking or level > 5) and biome == plains", sneaking)
        assertRule(false, "not sneaking and level > 5", Subject())
        assertRule(true, "not (sneaking and level > 5)", sneaking)
    }

    @Test
    fun `ignores case and spaces`() {
        val subject = Subject(level = 50.0, biome = "plains")

        assertRule(true, "LEVEL>=50 AND NOT Sneaking", subject)
        assertRule(true, "(level>-3)and(biome==\"plains\")", subject)
    }

    @Test
    fun `stops as soon as the result is known`() {
        val parser = ConditionParser<Unit> {
            flag("yes") { true }
            flag("no") { false }
            flag("fail") { error("read") }
        }

        assertTrue(parser.parse("yes or fail")(Unit))
        assertFalse(parser.parse("no and fail")(Unit))
        val failure = assertThrows(IllegalStateException::class.java) { parser.parse("fail or yes")(Unit) }
        assertEquals("read", failure.message)
    }

    @Test
    fun `reads the subject on every call`() {
        val condition = rules.parse("level > 5")

        assertTrue(condition(Subject(level = 9.0)))
        assertFalse(condition(Subject(level = 1.0)))
    }

    @Test
    fun `runs a rule with thousands of parts`() {
        val parts = List(20_000) { "level == 1" }

        assertFalse(rules.parse(parts.joinToString(" or "))(Subject(level = 0.0)))
        assertTrue(rules.parse(parts.joinToString(" and "))(Subject(level = 1.0)))
    }

    @Test
    fun `fits a parameter that takes a function`() {
        val subjects = listOf(Subject(level = 1.0), Subject(level = 9.0))

        assertEquals(listOf(Subject(level = 9.0)), subjects.filter(rules.parse("level > 5")))
    }

    private fun assertRule(expected: Boolean, text: String, subject: Subject) {
        assertEquals(expected, rules.parse(text)(subject), "$text with $subject")
    }
}
