package com.novaco.luxapi.commons.gui

import com.novaco.luxapi.commons.LuxAPI

/**
 * Builds a GUI for the current platform.
 *
 * ```kotlin
 * gui("Shop", rows = 6) {
 *     border(item("black_stained_glass_pane"))
 *     pane(x = 1, y = 1, width = 7, height = 4) { pages(products) { productItem(it) } }
 *     nextButton(53, item("arrow", "Next"))
 *     previousButton(45, item("arrow", "Previous"))
 *     onClose { player -> save(player) }
 * }.open(player)
 * ```
 *
 * @param title The title shown at the top of the screen.
 * @param rows The number of rows, from 1 to 6.
 */
fun gui(title: String, rows: Int = 3, block: PaginatedGuiBuilder.() -> Unit): PaginatedGui =
    LuxAPI.createPaginatedMenu().title(title).rows(rows).apply(block).build()

/**
 * Creates a GUI item.
 *
 * @param material The item id. The `minecraft:` prefix may be left out.
 * @param onClick Runs when a player clicks the item.
 */
fun item(
    material: String,
    name: String = "",
    lore: List<String> = emptyList(),
    customModelData: Int = 0,
    onClick: ((GuiClickEvent) -> Unit)? = null
): GuiItem = GuiItem(material, name, lore, customModelData).also { it.clickHandler = onClick }
