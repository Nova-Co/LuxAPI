package com.novaco.luxapi.cobblemon.storage

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.api.storage.party.PartyPosition
import com.cobblemon.mod.common.api.storage.party.PlayerPartyStore
import com.cobblemon.mod.common.api.storage.pc.PCPosition
import com.cobblemon.mod.common.api.storage.pc.PCStore
import com.cobblemon.mod.common.api.storage.pc.POKEMON_PER_BOX
import com.cobblemon.mod.common.pokemon.Pokemon
import com.novaco.luxapi.cobblemon.pokemon.getIVPercentage
import com.novaco.luxapi.cobblemon.pokemon.getParty
import com.novaco.luxapi.cobblemon.util.PokemonInfoUtils
import com.novaco.luxapi.commons.player.LuxPlayer
import net.minecraft.server.level.ServerPlayer

/**
 * A data representation holding summarized statistics of a player's PC.
 * Highly useful for building UI dashboards or player stat checking.
 */
data class PCSummary(
    val totalPokemon: Int,
    val shinyCount: Int,
    val specialRarityCount: Int,
    val flawlessCount: Int
)

/**
 * An advanced management engine for handling the player's PC storage.
 * This provides highly optimized search, filter, summary, and mass-action capabilities,
 * eliminating the need for developers to write boilerplate iteration loops.
 */
object PCStorageManager {

    /**
     * Safely retrieves the player's complete PC store from the Cobblemon Storage API.
     *
     * @param player The target player.
     * @return The [PCStore] instance associated with the player.
     */
    fun getPC(player: LuxPlayer): PCStore {
        val serverPlayer = player.handle as ServerPlayer
        return Cobblemon.storage.getPC(serverPlayer)
    }

    /**
     * Scans the entire PC storage and returns a list of Pokémon that match the given predicate.
     *
     * @param player The target player.
     * @param predicate A lambda function defining the search condition.
     * @return A list of [Pokemon] matching the exact criteria.
     */
    fun find(player: LuxPlayer, predicate: (Pokemon) -> Boolean): List<Pokemon> {
        val pc = getPC(player)
        val results = mutableListOf<Pokemon>()

        for (pokemon in pc) {
            if (pokemon != null && predicate(pokemon)) {
                results.add(pokemon)
            }
        }

        return results
    }

    /**
     * Executes a mass-release operation, permanently deleting all Pokémon from the PC
     * that match the given condition. This is highly useful for "Trash Bins" or
     * automatic inventory management systems.
     *
     * @param player The target player.
     * @param predicate A lambda function defining which Pokémon should be released.
     * @return The total number of Pokémon that were successfully released.
     */
    fun massRelease(player: LuxPlayer, predicate: (Pokemon) -> Boolean): Int {
        val pc = getPC(player)
        val toRelease = mutableListOf<Pokemon>()

        for (pokemon in pc) {
            if (pokemon != null && predicate(pokemon)) {
                toRelease.add(pokemon)
            }
        }

        for (pokemon in toRelease) {
            pc.remove(pokemon)
        }

        return toRelease.size
    }

    /**
     * Pre-built filter: Retrieves all Shiny Pokémon stored in the PC.
     *
     * @param player The target player.
     * @return A list of shiny [Pokemon].
     */
    fun getShinies(player: LuxPlayer): List<Pokemon> {
        return find(player) { it.shiny }
    }

    /**
     * Pre-built filter: Retrieves all Legendary, Mythical, or Ultra Beast Pokémon.
     *
     * @param player The target player.
     * @return A list of special rarity [Pokemon].
     */
    fun getSpecialRarity(player: LuxPlayer): List<Pokemon> {
        return find(player) { PokemonInfoUtils.isSpecialRarity(it) }
    }

    /**
     * Pre-built filter: Retrieves all flawless Pokémon (100% IVs).
     *
     * @param player The target player.
     * @return A list of flawless [Pokemon].
     */
    fun getFlawless(player: LuxPlayer): List<Pokemon> {
        return find(player) { it.getIVPercentage() >= 100.0 }
    }

    /**
     * Scans the PC in a single optimized loop and generates a summary of its contents.
     * Perfect for rendering player profile menus or leaderboards.
     *
     * @param player The target player.
     * @return A [PCSummary] data object containing the aggregated statistics.
     */
    fun getSummary(player: LuxPlayer): PCSummary {
        var total = 0
        var shinies = 0
        var specials = 0
        var flawless = 0

        for (pokemon in getPC(player)) {
            if (pokemon == null) continue

            total++
            if (pokemon.shiny) shinies++
            if (PokemonInfoUtils.isSpecialRarity(pokemon)) specials++
            if (pokemon.getIVPercentage() >= 100.0) flawless++
        }

        return PCSummary(total, shinies, specials, flawless)
    }

    /**
     * Calculates the overall average IV percentage of all Pokémon stored in the PC.
     * Useful for administrative checks or server-wide power scaling.
     *
     * @param player The target player.
     * @return The average IV percentage (0.0 to 100.0). Returns 0.0 if the PC is empty.
     */
    fun getAverageIvPercentage(player: LuxPlayer): Double {
        var totalPercentage = 0.0
        var count = 0

        for (pokemon in getPC(player)) {
            if (pokemon == null) continue
            totalPercentage += pokemon.getIVPercentage()
            count++
        }

        return if (count == 0) 0.0 else totalPercentage / count
    }

    /**
     * Old name of [getAverageIvPercentage].
     */
    @Deprecated("Renamed to getAverageIvPercentage.", ReplaceWith("getAverageIvPercentage(player)"))
    fun getStats(player: LuxPlayer): Double = getAverageIvPercentage(player)

    /**
     * Moves (or swaps) a Pokémon between specific coordinates within the PC.
     * If the target slot is already occupied, the Pokémon will swap places.
     *
     * @param player The target player.
     * @param fromBox The zero-based index of the source box.
     * @param fromSlot The zero-based index of the slot within the source box (0-29).
     * @param toBox The zero-based index of the destination box.
     * @param toSlot The zero-based index of the slot within the destination box (0-29).
     * @return True if the move was successful, false if the coordinates were out of bounds.
     */
    fun move(player: LuxPlayer, fromBox: Int, fromSlot: Int, toBox: Int, toSlot: Int): Boolean {
        val pc = getPC(player)
        val boxes = pc.boxes

        // Validate box boundaries
        if (fromBox !in boxes.indices || toBox !in boxes.indices) return false

        // Validate slot boundaries
        if (fromSlot !in 0 until POKEMON_PER_BOX || toSlot !in 0 until POKEMON_PER_BOX) return false

        // Delegate to PCStore.swap so the client is properly synced via packets
        pc.swap(PCPosition(fromBox, fromSlot), PCPosition(toBox, toSlot))

        return true
    }

    /**
     * Deposits the Pokémon in [partySlot] into the PC. If [toBox]/[toSlot] are both
     * given, deposits there specifically and fails (returns false, nothing is moved)
     * if that slot is already occupied — this deliberately does not fall back to the
     * first available slot the way Cobblemon's own PC screen does, since a caller who
     * specified coordinates should get either exactly that result or a clear failure.
     * If both are omitted, deposits into the first available PC slot.
     *
     * Respects the server's `preventCompletePartyDeposit` config option: if enabled,
     * this fails when [partySlot] holds the player's last remaining party Pokémon.
     *
     * @return True if the deposit succeeded.
     * @throws IllegalArgumentException If only one of [toBox] and [toSlot] is given.
     */
    fun depositToPC(player: LuxPlayer, partySlot: Int, toBox: Int? = null, toSlot: Int? = null): Boolean {
        return depositToPCCore(player.getParty(), getPC(player), partySlot, toBox, toSlot)
    }

    /**
     * Withdraws the Pokémon at PC ([box], [slot]) into the player's party. If
     * [toPartySlot] is given, withdraws there specifically and fails (returns false,
     * nothing is moved) if that slot is already occupied — same fail-loud contract as
     * [depositToPC]. If omitted, withdraws into the first available party slot, and
     * fails if the party is full.
     *
     * @return True if the withdrawal succeeded.
     */
    fun withdrawFromPC(player: LuxPlayer, box: Int, slot: Int, toPartySlot: Int? = null): Boolean {
        return withdrawFromPCCore(player.getParty(), getPC(player), box, slot, toPartySlot)
    }
}

/**
 * Core deposit logic operating directly on the stores, independent of [LuxPlayer]
 * resolution so it can be unit tested without a running server. See
 * [PCStorageManager.depositToPC] for the public, [LuxPlayer]-facing entry point.
 */
internal fun depositToPCCore(party: PlayerPartyStore, pc: PCStore, partySlot: Int, toBox: Int?, toSlot: Int?): Boolean {
    require((toBox == null) == (toSlot == null)) { "Give both toBox and toSlot, or neither" }

    val pokemon = party.get(partySlot) ?: return false

    if (Cobblemon.config.preventCompletePartyDeposit && party.occupied() == 1) {
        return false
    }

    val position: PCPosition
    if (toBox != null && toSlot != null) {
        if (toBox !in pc.boxes.indices || toSlot !in 0 until POKEMON_PER_BOX) return false
        val candidate = PCPosition(toBox, toSlot)
        if (pc[candidate] != null) return false
        position = candidate
    } else {
        position = pc.getFirstAvailablePosition() ?: return false
    }

    party.remove(pokemon)
    pc[position] = pokemon
    return true
}

/**
 * Core withdraw logic operating directly on the stores, independent of [LuxPlayer]
 * resolution so it can be unit tested without a running server. See
 * [PCStorageManager.withdrawFromPC] for the public, [LuxPlayer]-facing entry point.
 */
internal fun withdrawFromPCCore(party: PlayerPartyStore, pc: PCStore, box: Int, slot: Int, toPartySlot: Int?): Boolean {
    if (box !in pc.boxes.indices || slot !in 0 until POKEMON_PER_BOX) return false
    val source = PCPosition(box, slot)
    val pokemon = pc[source] ?: return false

    val position: PartyPosition
    if (toPartySlot != null) {
        if (toPartySlot !in 0 until party.size()) return false
        if (party.get(toPartySlot) != null) return false
        position = PartyPosition(toPartySlot)
    } else {
        position = party.getFirstAvailablePosition() ?: return false
    }

    pc.remove(source)
    party[position] = pokemon
    return true
}