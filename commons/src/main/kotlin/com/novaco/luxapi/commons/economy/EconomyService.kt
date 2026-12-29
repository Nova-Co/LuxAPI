package com.novaco.luxapi.commons.economy

import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.commons.player.PlayerManager
import java.util.UUID

/**
 * A platform-agnostic interface for handling economy transactions.
 * Servers can implement this using Vault (Paper), Impactor (Fabric), or their own custom economy.
 */
interface EconomyService {

    /** Checks if a player has at least the specified amount of funds. */
    fun hasEnough(player: LuxPlayer, amount: Double): Boolean

    /**
     * Checks if an account has at least [amount], also while the player is offline.
     * By default this compares [amount] with [getBalance].
     *
     * @throws UnsupportedOperationException If the player is offline and this service only knows online players.
     */
    fun hasEnough(uuid: UUID, amount: Double): Boolean = getBalance(uuid) >= amount

    /** Withdraws money from an online player. Returns true if successful. */
    fun withdraw(player: LuxPlayer, amount: Double): Boolean

    /**
     * Withdraws money from an account, also while the player is offline.
     *
     * Every implementation should override this. By default it only works for online players.
     *
     * @return True if successful.
     * @throws UnsupportedOperationException If the player is offline and this service only knows online players.
     */
    fun withdraw(uuid: UUID, amount: Double): Boolean = withdraw(onlinePlayer(uuid), amount)

    /** Deposits money into an account (can be an offline player via UUID). Returns true if successful. */
    fun deposit(uuid: UUID, amount: Double): Boolean

    /** Gets the current balance of a player. */
    fun getBalance(player: LuxPlayer): Double

    /**
     * Gets the current balance of an account, also while the player is offline.
     *
     * Every implementation should override this. By default it only works for online players.
     *
     * @throws UnsupportedOperationException If the player is offline and this service only knows online players.
     */
    fun getBalance(uuid: UUID): Double = getBalance(onlinePlayer(uuid))
}

private fun EconomyService.onlinePlayer(uuid: UUID): LuxPlayer = PlayerManager.getPlayer(uuid)
    ?: throw UnsupportedOperationException("${javaClass.name} does not support offline players.")
