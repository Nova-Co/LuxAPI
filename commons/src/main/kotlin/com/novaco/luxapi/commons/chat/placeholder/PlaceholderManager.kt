package com.novaco.luxapi.commons.chat.placeholder

import com.novaco.luxapi.commons.player.LuxPlayer
import java.util.concurrent.ConcurrentHashMap
import java.util.regex.Pattern

/**
 * The central registry for all placeholders within LuxAPI.
 * Scans strings for patterns like %identifier_params% and replaces them dynamically.
 */
object PlaceholderManager {

    // ConcurrentHashMap since register() can be called from multiple platform init paths
    // while replace()/replaceLines() are already being read from on the command/chat thread.
    private val providers = ConcurrentHashMap<String, PlaceholderProvider>()
    private val PATTERN = Pattern.compile("%([^%]+)%")
    private val FULL_LINE_PATTERN = Pattern.compile("^%([^%]+)%$")

    /**
     * Registers a new placeholder provider into the system.
     */
    fun register(provider: PlaceholderProvider) {
        providers[provider.identifier().lowercase()] = provider
    }

    /**
     * Replaces all recognized placeholders in a string with their actual values.
     *
     * @param player The context player requesting the replacement.
     * @param text The raw string containing placeholders.
     * @return The formatted string.
     */
    fun replace(player: LuxPlayer?, text: String): String {
        val matcher = PATTERN.matcher(text)
        val sb = StringBuilder()
        var lastEnd = 0

        while (matcher.find()) {
            sb.append(text, lastEnd, matcher.start())
            val (provider, params) = resolve(matcher.group(1))
            sb.append(provider?.onPlaceholderRequest(player, params) ?: matcher.group(0))
            lastEnd = matcher.end()
        }
        sb.append(text.substring(lastEnd))
        return sb.toString()
    }

    /**
     * Expands a list of lines, resolving placeholders in each. A line that is *entirely* a
     * single placeholder token (e.g. "%player_stats%") is handed to that provider's
     * [MultiLinePlaceholderProvider.onMultiLinePlaceholderRequest] if it implements that
     * interface, and can expand into any number of output lines. Every other line — including
     * a full-line placeholder whose provider isn't multi-line-aware — goes through the
     * existing single-line [replace] unchanged.
     *
     * Useful for GUI lore or book pages, where one placeholder can stand in for a whole block.
     *
     * @param player The context player requesting the replacement.
     * @param lines The raw lines, each possibly containing placeholders.
     * @return The expanded lines.
     */
    fun replaceLines(player: LuxPlayer?, lines: List<String>): List<String> {
        return lines.flatMap { line ->
            expandFullLine(player, line) ?: listOf(replace(player, line))
        }
    }

    private fun expandFullLine(player: LuxPlayer?, line: String): List<String>? {
        val matcher = FULL_LINE_PATTERN.matcher(line.trim())
        if (!matcher.matches()) return null

        val (provider, params) = resolve(matcher.group(1))
        return (provider as? MultiLinePlaceholderProvider)?.onMultiLinePlaceholderRequest(player, params)
    }

    /**
     * Splits the text between two percent signs into its provider, if one is registered, and its parameters.
     */
    private fun resolve(content: String): Pair<PlaceholderProvider?, String> =
        providers[content.substringBefore('_').lowercase()] to content.substringAfter('_', "")
}