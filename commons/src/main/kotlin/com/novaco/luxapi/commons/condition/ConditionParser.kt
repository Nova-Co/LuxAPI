package com.novaco.luxapi.commons.condition

/**
 * Turns a rule written as text, such as one from a config file, into a function.
 *
 * ```kotlin
 * val rules = ConditionParser<ServerPlayer> {
 *     number("level") { it.experienceLevel }
 *     text("biome") { biomeOf(it) }
 *     flag("sneaking") { it.isShiftKeyDown }
 * }
 *
 * val canBuy = rules.parse("level > 50 and biome == plains")
 * if (canBuy(player)) openShop(player)
 * ```
 *
 * Combine with `not`, `and` and `or`, which bind in this order, and group with parentheses. Put a value
 * with spaces in quotes.
 *
 * A parser and its functions never change, so any thread may use them. What the variables read must be
 * safe on the thread that calls the function.
 *
 * @param T What a rule is checked against, such as a player.
 * @param declare Declares the variables a rule may use.
 */
class ConditionParser<T>(declare: ConditionVariables<T>.() -> Unit) {

    private val variables = ConditionVariables<T>().apply(declare).snapshot()

    /**
     * Reads the rule [text] and returns a function that checks it. Call this when the config loads, so
     * that a mistake shows up then and not when a player needs the rule.
     *
     * @throws ConditionException if the rule has a mistake or is empty.
     */
    fun parse(text: String): (T) -> Boolean = ConditionReader(text, variables).read()
}

private val NUMBER = Regex("-?\\d+(\\.\\d+)?")
private val TEXT_OPERATORS = setOf("==", "!=")

/**
 * Reads one rule from left to right, with one function for each level of binding.
 */
private class ConditionReader<T>(private val text: String, private val variables: Map<String, ConditionVariable<T>>) {

    private val tokens = tokenize(text)
    private var index = 0
    private val next get() = tokens[index]

    fun read(): (T) -> Boolean {
        if (next.kind == TokenKind.END) throw mistake(text, "Empty condition", 1)
        val condition = or()
        if (next.kind != TokenKind.END) fail("Unexpected '${next.text}'")
        return condition
    }

    private fun or(): (T) -> Boolean {
        val parts = separatedBy("or") { and() }
        return parts.singleOrNull() ?: { subject -> parts.any { it(subject) } }
    }

    private fun and(): (T) -> Boolean {
        val parts = separatedBy("and") { not() }
        return parts.singleOrNull() ?: { subject -> parts.all { it(subject) } }
    }

    private fun not(): (T) -> Boolean {
        var negated = false
        while (skip("not")) negated = !negated
        val condition = if (next.kind == TokenKind.OPEN) group() else comparison()
        return if (negated) { subject -> !condition(subject) } else condition
    }

    private fun group(): (T) -> Boolean {
        index++
        val condition = or()
        if (next.kind != TokenKind.CLOSE) fail("Missing ')'")
        index++
        return condition
    }

    private fun comparison(): (T) -> Boolean {
        if (next.kind != TokenKind.WORD || isKeyword(next.text)) fail("Missing variable")
        val variable = variables[next.text.lowercase()]
            ?: fail("Unknown variable '${next.text}'", "Known: ${variables.values.joinToString { it.name }}")
        index++
        return when (variable) {
            is ConditionVariable.OfFlag -> readFlag(variable)
            is ConditionVariable.OfNumber -> compareNumber(variable)
            is ConditionVariable.OfText -> compareText(variable)
        }
    }

    private fun readFlag(variable: ConditionVariable.OfFlag<T>): (T) -> Boolean {
        if (next.kind == TokenKind.OPERATOR) {
            fail(
                "'${next.text}' does not work with the flag variable '${variable.name}'",
                "Write '${variable.name}' or 'not ${variable.name}'"
            )
        }
        return variable.read
    }

    private fun compareNumber(variable: ConditionVariable.OfNumber<T>): (T) -> Boolean {
        val operator = operatorAfter(variable)
        checkValueAfter(operator)
        if (!NUMBER.matches(next.text)) fail("'${next.text}' is not a number")
        val value = take().text.toDouble()
        val read = { subject: T -> variable.read(subject).toDouble() }
        return when (operator) {
            "==" -> { subject -> read(subject) == value }
            "!=" -> { subject -> read(subject) != value }
            ">" -> { subject -> read(subject) > value }
            ">=" -> { subject -> read(subject) >= value }
            "<" -> { subject -> read(subject) < value }
            else -> { subject -> read(subject) <= value }
        }
    }

    private fun compareText(variable: ConditionVariable.OfText<T>): (T) -> Boolean {
        if (next.kind == TokenKind.OPERATOR && next.text !in TEXT_OPERATORS) {
            fail("'${next.text}' does not work with the text variable '${variable.name}'", "Use '==' or '!='")
        }
        val operator = operatorAfter(variable)
        checkValueAfter(operator)
        val value = take().text
        val equal = operator == "=="
        return { subject -> variable.read(subject).equals(value, ignoreCase = true) == equal }
    }

    private fun separatedBy(keyword: String, part: () -> (T) -> Boolean): List<(T) -> Boolean> {
        val parts = mutableListOf(part())
        while (skip(keyword)) parts += part()
        return parts
    }

    private fun skip(keyword: String): Boolean {
        val found = next.kind == TokenKind.WORD && next.text.equals(keyword, ignoreCase = true)
        if (found) index++
        return found
    }

    private fun operatorAfter(variable: ConditionVariable<T>): String {
        if (next.kind != TokenKind.OPERATOR) fail("Missing operator after '${variable.name}'")
        return take().text
    }

    private fun checkValueAfter(operator: String) {
        val isValue = next.kind == TokenKind.QUOTED || next.kind == TokenKind.WORD && !isKeyword(next.text)
        if (!isValue) fail("Missing value after '$operator'")
    }

    private fun take(): ConditionToken = tokens[index++]

    private fun fail(problem: String, hint: String? = null): Nothing = throw mistake(text, problem, next.position, hint)
}
