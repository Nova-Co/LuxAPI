package com.novaco.luxapi.commons.player

/**
 * A copy of a player's main slots, armour and offhand, made by [LuxPlayer.saveInventory].
 *
 * [data] is plain text, so it can be stored in a database or a file and wrapped again later. A
 * snapshot made on Fabric or NeoForge cannot be restored on Bukkit, nor the other way round.
 */
data class InventorySnapshot(val data: String)
