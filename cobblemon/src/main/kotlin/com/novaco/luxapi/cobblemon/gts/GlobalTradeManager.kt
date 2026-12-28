package com.novaco.luxapi.cobblemon.gts

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.api.storage.party.PlayerPartyStore
import com.cobblemon.mod.common.api.storage.pc.PCStore
import com.cobblemon.mod.common.pokemon.Pokemon
import com.novaco.luxapi.cobblemon.economy.TradeTaxManager
import com.novaco.luxapi.cobblemon.pokemon.getParty
import com.novaco.luxapi.cobblemon.serialization.PokemonSerializer
import com.novaco.luxapi.cobblemon.storage.PCStorageManager
import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.economy.EconomyService
import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.core.server.LuxServerManager
import org.slf4j.LoggerFactory
import java.util.UUID

private val logger = LoggerFactory.getLogger(GlobalTradeManager::class.java)

/**
 * Manages all operations for the Global Trade System (GTS), including listing and purchasing
 * Pokémon. Listing removes the Pokémon from the seller's party immediately (via real NBT
 * serialization, not a placeholder), and purchasing grants the real deserialized Pokémon to
 * the buyer — no duplication, no data loss.
 *
 * Listings are kept in the world save, so they survive a restart and each world has its own. They
 * are written when the world saves. If the server process is killed, a Pokémon listed since the
 * last save can be lost, and a listing sold or cancelled since then can come back. Use this object
 * on the main server thread, after the server has started.
 *
 * This package only gets fixes, no new features. In 2.0 it moves to its own optional module.
 */
object GlobalTradeManager {

    /**
     * Returns the listings that can be purchased or cancelled right now, oldest first. Pass a
     * listing's [TradeListing.listingId] to [purchaseListing] or [cancelListing]. A seller's
     * newest listing is the last one with their [TradeListing.sellerUuid].
     *
     * The list is a copy: later listings, sales and cancellations do not change it.
     *
     * @throws IllegalStateException if no server is running.
     */
    fun getActiveListings(): List<TradeListing> =
        TradeListingData.of(LuxServerManager.getServer()).listings.values.toList()

    /**
     * Returns the stored listings for changing, and marks them to be written with the next world save.
     */
    internal fun editListings(): MutableMap<UUID, TradeListing> =
        TradeListingData.of(LuxServerManager.getServer()).also { it.setDirty() }.listings

    /**
     * Creates a new listing for a Pokémon on the GTS. The Pokémon is serialized and immediately
     * removed from [seller]'s party — it does not exist anywhere else until the listing is
     * purchased ([purchaseListing]) or cancelled ([cancelListing]).
     *
     * Fails (returns `false`, nothing is changed) if [price] is not a finite number above zero, if
     * [pokemon] isn't actually in [seller]'s party, or if removing it would leave the server's
     * `preventCompletePartyDeposit` config guard violated.
     */
    fun listPokemon(seller: LuxPlayer, pokemon: Pokemon, price: Double): Boolean {
        return listPokemonCore(seller.getParty(), pokemon, seller.uniqueId, seller.name, price, editListings())
    }

    /**
     * Executes the purchase of a Pokémon listing. Deserializes the real listed Pokémon and
     * verifies the buyer has room for it *before* any funds move, so a buyer is never charged
     * for a trade that can't complete. On success, the seller receives the price minus
     * [TradeTaxManager]'s computed tax, and the buyer receives the actual listed Pokémon
     * (not a blank placeholder).
     *
     * If the seller cannot be paid, because the economy service returns `false` or throws, the
     * buyer is refunded, the listing stays for sale and the result is a [TradeResult.Failure]. If
     * the refund fails as well, the buyer keeps the Pokémon they paid for, and the amount owed to
     * the seller is logged as an error. An economy service must therefore not throw after it has
     * already moved the money.
     *
     * If the Pokémon cannot be handed over after the payment, for example because the buyer's
     * storage filled up during it, nobody is refunded and the result is a
     * [TradeResult.Failure]. The listing then belongs to the buyer, who collects the Pokémon with
     * [cancelListing]. Until then it stays for sale at the same price, paid to the buyer.
     */
    fun purchaseListing(buyer: LuxPlayer, listingId: UUID): TradeResult {
        return purchaseListingCore(
            buyer, buyer.getParty(), PCStorageManager.getPC(buyer), listingId, editListings(), LuxAPI.getEconomyService()
        )
    }

    /**
     * Cancels an active listing and returns the Pokémon to [seller] (party, falling back to
     * PC). Fails if the listing doesn't exist, [seller] isn't the original lister, or the
     * seller has no room to receive it back — the listing is only removed once the Pokémon
     * has actually been handed back, never before.
     */
    fun cancelListing(seller: LuxPlayer, listingId: UUID): Boolean {
        return cancelListingCore(seller, seller.getParty(), PCStorageManager.getPC(seller), listingId, editListings())
    }
}

/**
 * Core listing logic operating directly on the party store, independent of [LuxPlayer]
 * resolution so it can be unit tested without a running server. See
 * [GlobalTradeManager.listPokemon] for the public, [LuxPlayer]-facing entry point.
 */
internal fun listPokemonCore(
    party: PlayerPartyStore,
    pokemon: Pokemon,
    sellerUuid: UUID,
    sellerName: String,
    price: Double,
    listings: MutableMap<UUID, TradeListing>,
    serialize: (Pokemon) -> String = PokemonSerializer::serializeToBase64
): Boolean {
    if (!isValidPrice(price)) return false
    if (party.get(pokemon.uuid) == null) return false
    if (Cobblemon.config.preventCompletePartyDeposit && party.occupied() == 1) return false

    val base64Data = serialize(pokemon)
    party.remove(pokemon)

    val listing = TradeListing(
        sellerUuid = sellerUuid,
        sellerName = sellerName,
        pokemonBase64 = base64Data,
        price = price
    )
    listings[listing.listingId] = listing

    return true
}

/**
 * Returns whether a Pokémon can be sold for [price]: a finite number above zero.
 */
private fun isValidPrice(price: Double): Boolean = price.isFinite() && price > 0.0

/**
 * Places [pokemon] into [party] if it has room, otherwise falls back to [pc]. Returns `false`
 * only if both are full. Used by [GlobalTradeManager.purchaseListing] and
 * [GlobalTradeManager.cancelListing] to hand a deserialized Pokémon back to a player.
 */
internal fun grantPokemon(party: PlayerPartyStore, pc: PCStore, pokemon: Pokemon): Boolean {
    if (party.getFirstAvailablePosition() != null) {
        return party.add(pokemon)
    }
    return pc.add(pokemon)
}

/**
 * Core purchase logic operating directly on the buyer's stores and the economy service,
 * independent of platform resolution so it can be unit tested without a running server. See
 * [GlobalTradeManager.purchaseListing] for the public, [LuxPlayer]-facing entry point.
 */
internal fun purchaseListingCore(
    buyer: LuxPlayer,
    party: PlayerPartyStore,
    pc: PCStore,
    listingId: UUID,
    listings: MutableMap<UUID, TradeListing>,
    economyService: EconomyService,
    deserialize: (String) -> Pokemon? = PokemonSerializer::deserializeFromBase64
): TradeResult {
    val listing = listings[listingId]
        ?: return TradeResult.Failure("This listing no longer exists or was already sold.")

    if (buyer.uniqueId == listing.sellerUuid) {
        return TradeResult.Failure("You cannot buy your own listing.")
    }

    if (!isValidPrice(listing.price)) {
        return TradeResult.Failure("This listing has an invalid price and cannot be purchased.")
    }

    val pokemon = deserialize(listing.pokemonBase64)
        ?: return TradeResult.Failure("This listing's data is corrupted and cannot be purchased.")

    if (party.getFirstAvailablePosition() == null && pc.getFirstAvailablePosition() == null) {
        return TradeResult.Failure("Your party and PC are both full.")
    }

    if (!economyService.hasEnough(buyer, listing.price)) {
        return TradeResult.Failure("Insufficient funds.")
    }

    val payout = listing.price - TradeTaxManager.calculateTax(listing.sellerUuid, listing.price)

    if (!economyService.withdraw(buyer, listing.price)) {
        return TradeResult.Failure("Failed to process payment. Transaction aborted.")
    }

    listings.remove(listingId)

    if (payout > 0.0 && !economyService.tryDeposit(listing.sellerUuid, payout)) {
        if (economyService.tryDeposit(buyer.uniqueId, listing.price)) {
            restoreListing(listings, listing)
            return TradeResult.Failure("The seller could not be paid. You have been refunded.")
        }
        logger.error(
            "Listing {} was sold to {}, but seller {} ({}) could not be paid and is owed {}",
            listingId, buyer.uniqueId, listing.sellerName, listing.sellerUuid, payout
        )
    }

    if (!grantPokemon(party, pc, pokemon)) {
        restoreListing(listings, listing.copy(sellerUuid = buyer.uniqueId, sellerName = buyer.name))
        logger.error(
            "Listing {} was paid for by {} ({}), but the Pokemon could not be handed over. It is now their listing",
            listingId, buyer.name, buyer.uniqueId
        )
        return TradeResult.Failure("You paid for this Pokémon but have no room for it. Cancel the listing to collect it.")
    }

    return TradeResult.Success(pokemon)
}

/**
 * Deposits [amount] and returns whether it worked. An exception from the economy service is logged
 * and counts as a failed deposit.
 */
private fun EconomyService.tryDeposit(uuid: UUID, amount: Double): Boolean = try {
    deposit(uuid, amount)
} catch (e: Exception) {
    logger.error("Economy service failed to deposit {} to {}", amount, uuid, e)
    false
}

/**
 * Puts [listing] back for sale, in front of the listings made after it.
 */
private fun restoreListing(listings: MutableMap<UUID, TradeListing>, listing: TradeListing) {
    val newer = listings.values.filter { it.createdAt > listing.createdAt }
    listings[listing.listingId] = listing
    newer.forEach {
        listings.remove(it.listingId)
        listings[it.listingId] = it
    }
}

/**
 * Core cancellation logic operating directly on the seller's stores, independent of platform
 * resolution so it can be unit tested without a running server. See
 * [GlobalTradeManager.cancelListing] for the public, [LuxPlayer]-facing entry point.
 */
internal fun cancelListingCore(
    seller: LuxPlayer,
    party: PlayerPartyStore,
    pc: PCStore,
    listingId: UUID,
    listings: MutableMap<UUID, TradeListing>,
    deserialize: (String) -> Pokemon? = PokemonSerializer::deserializeFromBase64
): Boolean {
    val listing = listings[listingId] ?: return false
    if (listing.sellerUuid != seller.uniqueId) return false

    val pokemon = deserialize(listing.pokemonBase64) ?: return false

    if (!grantPokemon(party, pc, pokemon)) return false

    listings.remove(listingId)
    return true
}
