package com.novaco.luxapi.cobblemon.npc.battle

/**
 * Represents the outcome of a battle between a player and an NPC. FLED means the player forfeited.
 * DRAW means the battle was stopped without a winner, for example by a command or a disconnect.
 */
enum class BattleResult {
    VICTORY,
    DEFEAT,
    DRAW,
    FLED
}