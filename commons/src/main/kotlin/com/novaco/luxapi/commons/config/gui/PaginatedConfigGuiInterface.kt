package com.novaco.luxapi.commons.config.gui

import com.novaco.luxapi.commons.gui.GuiItem
import com.novaco.luxapi.commons.gui.PaginatedGuiBuilder
import com.novaco.luxapi.commons.player.LuxPlayer
import org.slf4j.LoggerFactory
import org.spongepowered.configurate.objectmapping.ConfigSerializable

/**
 * [ConfigGuiInterface] extended with a paginated content pool and navigation buttons, converting
 * into a [PaginatedGuiBuilder] via [populatePaginated].
 */
@ConfigSerializable
class PaginatedConfigGuiInterface : ConfigGuiInterface() {

    var contentPositions: MutableList<Int> = mutableListOf()
    var globalItems: MutableList<ConfigMenuItem> = mutableListOf()
    var nextButtonSlot: Int = -1
    var nextButtonItem: ConfigMenuItem? = null
    var previousButtonSlot: Int = -1
    var previousButtonItem: ConfigMenuItem? = null

    @Transient
    private var warnedAboutButtons: Boolean = false

    /**
     * Does the same as [populate] and adds the paged content and the page buttons. A button slot
     * outside the menu is logged and skipped; `-1` means no button.
     */
    fun populatePaginated(builder: PaginatedGuiBuilder, player: LuxPlayer): PaginatedGuiBuilder {
        populate(builder, player)
        builder.contentSlots(contentPositions)

        val globalGuiItems = globalItems.mapNotNull { it.toGuiItem(player) }
        if (globalGuiItems.isNotEmpty()) {
            builder.globalItems(globalGuiItems)
        }

        val buttonSlots = listOf(nextButtonSlot, previousButtonSlot).filter { it >= 0 }
        val outside = buttonSlots.filterNot(builder::hasSlot)
        if (outside.isNotEmpty() && !warnedAboutButtons) {
            warnedAboutButtons = true
            logger.warn("Menu '{}' has page buttons outside its slots, which were skipped: {}", id.ifBlank { title }, outside)
        }
        buttonFor(nextButtonSlot, nextButtonItem, builder, player)?.let { builder.nextButton(nextButtonSlot, it) }
        buttonFor(previousButtonSlot, previousButtonItem, builder, player)?.let { builder.previousButton(previousButtonSlot, it) }

        return builder
    }

    private fun buttonFor(slot: Int, item: ConfigMenuItem?, builder: PaginatedGuiBuilder, player: LuxPlayer): GuiItem? =
        if (builder.hasSlot(slot)) item?.toGuiItem(player) else null

    private companion object {
        val logger = LoggerFactory.getLogger(PaginatedConfigGuiInterface::class.java)
    }
}
