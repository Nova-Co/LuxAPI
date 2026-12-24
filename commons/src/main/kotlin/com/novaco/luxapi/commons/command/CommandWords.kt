package com.novaco.luxapi.commons.command

/**
 * Typed words grouped into argument values, where `"two words"` counts as one value.
 *
 * @property values The values read so far, without their quotes.
 * @property rest The words left over after the requested number of values.
 */
internal class CommandWords(val values: List<String>, val rest: List<String>) {

    /**
     * How the value being typed was started.
     */
    enum class Typing { PLAIN, QUOTED, GREEDY, FINISHED }

    /**
     * The state of a line that is still being typed.
     *
     * @property values The finished values.
     * @property current The text of the value being typed, without its opening quote.
     * @property currentWords The words that make up [current].
     */
    class Partial(val values: List<String>, val currentWords: List<String>, val typing: Typing) {
        val current: String = currentWords.joinToString(" ").let { if (typing == Typing.QUOTED) it.drop(1) else it }
    }

    companion object {

        /**
         * Reads at most [limit] values. A quote that is never closed is ordinary text.
         */
        fun read(words: List<String>, limit: Int): CommandWords {
            val values = mutableListOf<String>()
            var index = 0
            while (index < words.size && values.size < limit) {
                val end = closingQuote(words, index)
                values += if (end == null) words[index] else unquote(words.subList(index, end + 1))
                index = (end ?: index) + 1
            }
            return CommandWords(values, words.drop(index))
        }

        /**
         * Reads a line whose last word is still being typed. Values after [limit] belong to one
         * greedy value.
         */
        fun readPartial(words: List<String>, limit: Int): Partial {
            val values = mutableListOf<String>()
            var index = 0
            while (true) {
                if (values.size == limit) return Partial(values, words.drop(index), Typing.GREEDY)
                val end = closingQuote(words, index)
                when {
                    end == null && words[index].startsWith(QUOTE) ->
                        return Partial(values, words.drop(index), Typing.QUOTED)
                    end == words.lastIndex -> return Partial(values, emptyList(), Typing.FINISHED)
                    end != null -> values += unquote(words.subList(index, end + 1))
                    index == words.lastIndex -> return Partial(values, words.drop(index), Typing.PLAIN)
                    else -> values += words[index]
                }
                index = (end ?: index) + 1
            }
        }

        private fun closingQuote(words: List<String>, start: Int): Int? {
            val first = words[start]
            if (!first.startsWith(QUOTE)) return null
            if (first.length > 1 && first.endsWith(QUOTE)) return start
            return (start + 1..words.lastIndex).firstOrNull { words[it].endsWith(QUOTE) }
        }

        private fun unquote(words: List<String>): String = words.joinToString(" ").drop(1).dropLast(1)

        private const val QUOTE = "\""
    }
}
