package com.novaco.luxapi.cobblemon.cooking

import com.cobblemon.mod.common.api.berry.Berries
import com.cobblemon.mod.common.api.berry.Berry
import com.cobblemon.mod.common.api.conditional.RegistryLikeIdentifierCondition
import com.cobblemon.mod.common.api.cooking.Flavour
import com.cobblemon.mod.common.api.cooking.Seasoning
import com.cobblemon.mod.common.api.cooking.Seasonings
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.ItemStack

/**
 * Finds Cobblemon's berries and adds seasonings, the ingredients that give cooked food its flavours.
 *
 * Berries come from data packs, so you cannot add one here. For mulch, use
 * [com.cobblemon.mod.common.api.mulch.MulchVariant] directly.
 */
object CookingManager {

    /**
     * Finds a berry of Cobblemon by its path, such as `oran_berry`. Returns null if there is none.
     */
    fun getBerry(name: String): Berry? = Berries.getByName(name)

    /**
     * Returns every berry Cobblemon has loaded.
     */
    fun allBerries(): List<Berry> = Berries.all()

    /**
     * Returns the combined flavour profile Cobblemon would use for [stack] in a curry
     * or Poké Puff (registered [Seasoning] plus any inherent item flavour component),
     * or null if [stack] has no flavour data at all.
     */
    fun getFlavours(stack: ItemStack): Map<Flavour, Int>? = Seasonings.getFlavoursFromItemStack(stack)

    /**
     * Registers a new [Seasoning] for the item at [itemId] via Cobblemon's own
     * (unencapsulated) [Seasonings.seasonings] list. Unlike a proper registry,
     * Cobblemon performs no duplicate check here — registering the same [itemId]
     * twice adds two entries, and [Seasonings.getFromItemStack] returns whichever
     * matches first.
     */
    fun registerSeasoning(itemId: ResourceLocation, flavours: Map<Flavour, Int>, colour: DyeColor): Seasoning {
        val seasoning = Seasoning(
            ingredient = RegistryLikeIdentifierCondition(itemId),
            flavours = flavours,
            colour = colour
        )
        Seasonings.seasonings.add(seasoning)
        return seasoning
    }
}
