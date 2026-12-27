package com.novaco.luxapi.cobblemon.gts

import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.Tag
import net.minecraft.server.MinecraftServer
import net.minecraft.util.datafix.DataFixTypes
import net.minecraft.world.level.saveddata.SavedData
import java.util.UUID

/**
 * Keeps the active trade listings in the world save, in the order they were made.
 * Call [setDirty] when changing [listings], otherwise the change is not written.
 */
internal class TradeListingData : SavedData() {

    val listings: MutableMap<UUID, TradeListing> = linkedMapOf()

    /**
     * Writes every listing. The Pokemon is stored as bytes because NBT text is limited to 65535 bytes.
     */
    override fun save(tag: CompoundTag, registries: HolderLookup.Provider): CompoundTag {
        val list = ListTag()
        listings.values.forEach { listing ->
            val entry = CompoundTag()
            entry.putUUID("Id", listing.listingId)
            entry.putUUID("Seller", listing.sellerUuid)
            entry.putString("SellerName", listing.sellerName)
            entry.putByteArray("Pokemon", listing.pokemonBase64.toByteArray())
            entry.putDouble("Price", listing.price)
            entry.putLong("CreatedAt", listing.createdAt)
            list.add(entry)
        }
        tag.put("Listings", list)
        return tag
    }

    companion object {
        private const val FILE_NAME = "luxapi_trade_listings"
        private val factory = Factory(::TradeListingData, { tag, _ -> load(tag) }, DataFixTypes.SAVED_DATA_COMMAND_STORAGE)

        /**
         * Returns the listings of the world [server] is running, loading them on first use.
         */
        fun of(server: MinecraftServer): TradeListingData =
            server.overworld().dataStorage.computeIfAbsent(factory, FILE_NAME)

        private fun load(tag: CompoundTag): TradeListingData {
            val data = TradeListingData()
            tag.getList("Listings", Tag.TAG_COMPOUND.toInt()).forEach {
                val entry = it as CompoundTag
                val listing = TradeListing(
                    listingId = entry.getUUID("Id"),
                    sellerUuid = entry.getUUID("Seller"),
                    sellerName = entry.getString("SellerName"),
                    pokemonBase64 = String(entry.getByteArray("Pokemon")),
                    price = entry.getDouble("Price"),
                    createdAt = entry.getLong("CreatedAt")
                )
                data.listings[listing.listingId] = listing
            }
            return data
        }
    }
}
