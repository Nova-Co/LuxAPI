package com.example.dailyreward

/**
 * What the mod saves for each player.
 *
 * @property coins The balance.
 * @property lastClaim When the player last claimed the daily reward, in milliseconds. 0 if never.
 */
data class Wallet(var coins: Long = 0, var lastClaim: Long = 0)
