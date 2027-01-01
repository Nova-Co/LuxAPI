package com.novaco.luxapi.commons.condition

/**
 * The kinds of [ConditionToken].
 */
internal enum class TokenKind { WORD, QUOTED, OPERATOR, OPEN, CLOSE, END }

/**
 * One piece of a rule. The [position] of its first character counts from 1, and a quoted [text] comes
 * without its quotes.
 */
internal data class ConditionToken(val kind: TokenKind, val text: String, val position: Int)

private val OPERATORS = listOf("==", "!=", ">=", "<=", ">", "<")
private val KEYWORDS = setOf("and", "or", "not")

/**
 * Whether [character] can be part of a name or a value without quotes.
 */
internal fun isWordCharacter(character: Char): Boolean = character.isLetterOrDigit() || character in "_-.:/"

/**
 * Whether [word] is `and`, `or` or `not`.
 */
internal fun isKeyword(word: String): Boolean = word.lowercase() in KEYWORDS

/**
 * Splits the rule [text] into tokens. The last one is always [TokenKind.END], one position after the text.
 */
internal fun tokenize(text: String): List<ConditionToken> {
    val tokens = mutableListOf<ConditionToken>()
    var index = 0
    while (index < text.length) {
        val character = text[index]
        if (character.isWhitespace()) {
            index++
            continue
        }
        val position = index + 1
        val operator = OPERATORS.firstOrNull { text.startsWith(it, index) }
        when {
            operator != null -> {
                tokens += ConditionToken(TokenKind.OPERATOR, operator, position)
                index += operator.length
            }
            character == '(' || character == ')' -> {
                tokens += ConditionToken(if (character == '(') TokenKind.OPEN else TokenKind.CLOSE, "$character", position)
                index++
            }
            character == '"' || character == '\'' -> {
                val end = text.indexOf(character, index + 1)
                if (end < 0) throw mistake(text, "Quote is not closed", position)
                tokens += ConditionToken(TokenKind.QUOTED, text.substring(index + 1, end), position)
                index = end + 1
            }
            isWordCharacter(character) -> {
                val start = index
                while (index < text.length && isWordCharacter(text[index])) index++
                tokens += ConditionToken(TokenKind.WORD, text.substring(start, index), position)
            }
            else -> throw mistake(text, "Unexpected character '$character'", position, hintFor(character))
        }
    }
    return tokens + ConditionToken(TokenKind.END, "", text.length + 1)
}

private fun hintFor(character: Char): String =
    if (character == '=') "Compare with '=='"
    else "Combine with 'and', 'or' and 'not', and put a value with special characters in quotes"
