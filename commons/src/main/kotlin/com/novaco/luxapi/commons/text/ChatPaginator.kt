package com.novaco.luxapi.commons.text

import com.novaco.luxapi.commons.player.LuxPlayer
import kotlin.math.ceil

/**
 * Splits a long list of text into chat pages. Everything it adds uses `&` color codes, the format
 * [LuxPlayer.sendMessage] reads. The footer shows the command of the previous and next page.
 *
 * @param items The lines to split, in order.
 * @param linesPerPage How many lines one page holds.
 * @param header The first line of every page.
 * @param commandPrefix The command that shows a page when a page number follows it, e.g. `/shop list`.
 */
class ChatPaginator(
    private val items: List<String>,
    private val linesPerPage: Int = 8,
    private val header: String = "&6--- &lMenu&r &6---",
    private val commandPrefix: String
) {

    /**
     * Calculates the total number of pages required to display all items.
     */
    val totalPages: Int
        get() = maxOf(1, ceil(items.size.toDouble() / linesPerPage).toInt())

    /**
     * Computes the content lines for a specific page (header + item lines, or the
     * empty-state line) without sending anything anywhere. Decoupled from [LuxPlayer.sendMessage]
     * so non-chat surfaces (GUI lore, books) can reuse the same page-slicing logic.
     *
     * @param pageNumber The page number to compute (1-based index, coerced into range).
     */
    fun getPageLines(pageNumber: Int): List<String> {
        val validPage = pageNumber.coerceIn(1, totalPages)
        val startIndex = (validPage - 1) * linesPerPage
        val endIndex = minOf(startIndex + linesPerPage, items.size)

        val lines = mutableListOf(header)
        if (items.isEmpty()) {
            lines.add("&7&oNo entries found.")
        } else {
            for (i in startIndex until endIndex) {
                lines.add(items[i])
            }
        }
        return lines
    }

    /**
     * Computes the footer for a specific page, without sending it anywhere: the page indicator and
     * the commands of the previous and next page.
     *
     * @param pageNumber The page number to build the footer for (1-based index, coerced into range).
     */
    fun getFooterLine(pageNumber: Int): String = buildFooter(pageNumber.coerceIn(1, totalPages))

    /**
     * Sends a specific page of text to the player, complete with header and footer.
     *
     * @param player The target player to receive the messages.
     * @param pageNumber The page number to display (1-based index).
     */
    fun sendPage(player: LuxPlayer, pageNumber: Int) {
        getPageLines(pageNumber).forEach(player::sendMessage)
        player.sendMessage(getFooterLine(pageNumber))
    }

    private fun buildFooter(currentPage: Int): String {
        val previous = if (currentPage > 1) "&a<<< $commandPrefix ${currentPage - 1}" else "&8<<<"
        val next = if (currentPage < totalPages) "&a$commandPrefix ${currentPage + 1} >>>" else "&8>>>"
        return "$previous &ePage $currentPage of $totalPages $next"
    }
}