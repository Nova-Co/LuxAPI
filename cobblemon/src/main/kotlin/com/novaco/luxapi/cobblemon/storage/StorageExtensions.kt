package com.novaco.luxapi.cobblemon.storage

import com.cobblemon.mod.common.pokemon.Pokemon
import com.novaco.luxapi.commons.player.LuxPlayer

/**
 * Extension functions mapping directly to the [PCStorageManager].
 * These functions provide a fluid, idiomatic Kotlin syntax for interacting
 * with a player's PC storage directly from the [LuxPlayer] object.
 */

/**
 * Searches the player's PC for Pokémon matching the specific condition.
 * Usage: val charizards = player.findInPC { it.species.name == "charizard" }
 */
fun LuxPlayer.findInPC(predicate: (Pokemon) -> Boolean): List<Pokemon> {
    return PCStorageManager.find(this, predicate)
}

/**
 * Retrieves all shiny Pokémon currently stored in the player's PC.
 */
fun LuxPlayer.getShinyPokemonInPC(): List<Pokemon> {
    return PCStorageManager.getShinies(this)
}

/**
 * Retrieves all Legendary, Mythical, and Ultra Beasts from the player's PC.
 */
fun LuxPlayer.getSpecialRarityInPC(): List<Pokemon> {
    return PCStorageManager.getSpecialRarity(this)
}

/**
 * Old name of [getSpecialRarityInPC].
 */
@Deprecated("Renamed to getSpecialRarityInPC.", ReplaceWith("getSpecialRarityInPC()", "com.novaco.luxapi.cobblemon.storage.getSpecialRarityInPC"))
fun LuxPlayer.getLegendariesInPC(): List<Pokemon> = getSpecialRarityInPC()

/**
 * Permanently releases all Pokémon from the PC that match the condition.
 * Usage: val deleted = player.massReleaseFromPC { it.level < 10 }
 * * @return The number of Pokémon deleted.
 */
fun LuxPlayer.massReleaseFromPC(predicate: (Pokemon) -> Boolean): Int {
    return PCStorageManager.massRelease(this, predicate)
}

/**
 * Retrieves a statistical summary of the player's PC, including total count,
 * shinies, special rarities, and flawless Pokémon.
 */
fun LuxPlayer.getPCSummary(): PCSummary {
    return PCStorageManager.getSummary(this)
}

/**
 * Calculates and retrieves the average IV percentage of all Pokémon in the player's PC.
 */
fun LuxPlayer.getAverageIvPercentageInPC(): Double {
    return PCStorageManager.getAverageIvPercentage(this)
}

/**
 * Old name of [getAverageIvPercentageInPC].
 */
@Deprecated("Renamed to getAverageIvPercentageInPC.", ReplaceWith("getAverageIvPercentageInPC()", "com.novaco.luxapi.cobblemon.storage.getAverageIvPercentageInPC"))
fun LuxPlayer.getPCAverageIVs(): Double = getAverageIvPercentageInPC()

/**
 * Organizes the player's PC by moving or swapping a Pokémon between specific slots.
 * * @param fromBox Source box index (0-based).
 * @param fromSlot Source slot index (0-based).
 * @param toBox Destination box index (0-based).
 * @param toSlot Destination slot index (0-based).
 * @return True if the move was successful, false if out of bounds.
 */
fun LuxPlayer.movePokemonInPC(fromBox: Int, fromSlot: Int, toBox: Int, toSlot: Int): Boolean {
    return PCStorageManager.move(this, fromBox, fromSlot, toBox, toSlot)
}

/**
 * Deposits the Pokémon in the given party slot into the player's PC.
 * See [PCStorageManager.depositToPC] for the full contract, including the
 * fail-loud behavior on an occupied explicit target and the
 * `preventCompletePartyDeposit` server config guard.
 */
fun LuxPlayer.depositPokemonToPC(partySlot: Int, toBox: Int? = null, toSlot: Int? = null): Boolean {
    return PCStorageManager.depositToPC(this, partySlot, toBox, toSlot)
}

/**
 * Withdraws the Pokémon at the given PC box/slot into the player's party.
 * See [PCStorageManager.withdrawFromPC] for the full contract, including the
 * fail-loud behavior on an occupied explicit target.
 */
fun LuxPlayer.withdrawPokemonFromPC(box: Int, slot: Int, toPartySlot: Int? = null): Boolean {
    return PCStorageManager.withdrawFromPC(this, box, slot, toPartySlot)
}