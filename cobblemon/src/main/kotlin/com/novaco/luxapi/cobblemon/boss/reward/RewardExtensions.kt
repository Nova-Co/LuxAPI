package com.novaco.luxapi.cobblemon.boss.reward

import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import org.slf4j.LoggerFactory

private val logger = LoggerFactory.getLogger("LuxAPI Rewards")

/**
 * Safely gives an item to a player. If their inventory is full, drops it on the ground.
 *
 * @param itemId The namespaced ID of the item (e.g., "minecraft:diamond", "cobblemon:rare_candy").
 * @param amount The quantity to give.
 */
fun ServerPlayer.giveItem(itemId: String, amount: Int = 1) {
    val location = ResourceLocation.tryParse(itemId)
    if (location == null) {
        logger.warn("'{}' is not a validly-formatted item id, cannot give to {}", itemId, this.name.string)
        return
    }

    val itemType = BuiltInRegistries.ITEM.get(location)

    if (itemType == Items.AIR && itemId != "minecraft:air") {
        logger.warn("Could not find item '{}' to give to {}", itemId, this.name.string)
        return
    }

    val itemStack = ItemStack(itemType, amount)

    if (!this.inventory.add(itemStack)) {
        this.drop(itemStack, false)
    }
}