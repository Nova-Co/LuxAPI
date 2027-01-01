package com.novaco.luxapi.commons.condition

/**
 * Thrown by [ConditionParser.parse] when a rule has a mistake. The message names the problem, its
 * position and the whole rule, so it can be shown to the server owner as it is.
 */
class ConditionException(message: String) : RuntimeException(message)

/**
 * Builds the exception for a [problem] in the rule [text]. The [position] counts from 1, and [hint]
 * says how to fix it.
 */
internal fun mistake(text: String, problem: String, position: Int, hint: String? = null): ConditionException =
    ConditionException("$problem at position $position in '$text'" + hint?.let { ". $it" }.orEmpty())
