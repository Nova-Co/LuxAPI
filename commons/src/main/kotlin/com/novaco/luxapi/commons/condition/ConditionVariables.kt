package com.novaco.luxapi.commons.condition

/**
 * The variables a rule may use, declared in the block of a [ConditionParser].
 *
 * A name is one word: it starts with a letter and goes on with letters, digits and `_ - . : /`. Upper
 * and lower case are the same. A name that is used twice, or is `and`, `or` or `not`, throws an
 * [IllegalArgumentException].
 */
class ConditionVariables<T> internal constructor() {

    private val declared = LinkedHashMap<String, ConditionVariable<T>>()

    /**
     * Declares a number, used as in `level > 50`. Rules compare it with `==`, `!=`, `>`, `>=`, `<` and `<=`.
     */
    fun number(name: String, read: (T) -> Number) = declare(ConditionVariable.OfNumber(name, read))

    /**
     * Declares a text, used as in `biome == plains`. Rules compare it with `==` and `!=`, and ignore
     * upper and lower case. Return null from [read] for "no value": it equals nothing.
     */
    fun text(name: String, read: (T) -> String?) = declare(ConditionVariable.OfText(name, read))

    /**
     * Declares a yes or no, used alone as in `sneaking` or `not sneaking`.
     */
    fun flag(name: String, read: (T) -> Boolean) = declare(ConditionVariable.OfFlag(name, read))

    /**
     * A copy of the variables declared so far, keyed by their name in lower case.
     */
    internal fun snapshot(): Map<String, ConditionVariable<T>> = declared.toMap()

    private fun declare(variable: ConditionVariable<T>) {
        val name = variable.name
        require(name.firstOrNull()?.isLetter() == true && name.all(::isWordCharacter)) {
            "'$name' is not a variable name: use one word that starts with a letter"
        }
        require(!isKeyword(name)) { "'$name' is a keyword and not a variable name" }
        require(declared.putIfAbsent(name.lowercase(), variable) == null) { "The variable '$name' is declared twice" }
    }
}

/**
 * A declared variable: its [name] as written by the developer, and how to read it.
 */
internal sealed interface ConditionVariable<T> {

    val name: String

    class OfNumber<T>(override val name: String, val read: (T) -> Number) : ConditionVariable<T>

    class OfText<T>(override val name: String, val read: (T) -> String?) : ConditionVariable<T>

    class OfFlag<T>(override val name: String, val read: (T) -> Boolean) : ConditionVariable<T>
}
