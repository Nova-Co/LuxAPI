package com.novaco.luxapi.testing

import com.novaco.luxapi.commons.economy.EconomyService
import com.novaco.luxapi.commons.player.LuxPlayer
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * An economy that keeps balances in memory. Every account starts at 0 and also works while its
 * player is offline.
 *
 * Negative, infinite and NaN amounts are refused and change nothing.
 */
class InMemoryEconomyService : EconomyService {

    private val balances = ConcurrentHashMap<UUID, Double>()

    override fun getBalance(uuid: UUID): Double = balances[uuid] ?: 0.0

    override fun getBalance(player: LuxPlayer): Double = getBalance(player.uniqueId)

    override fun hasEnough(uuid: UUID, amount: Double): Boolean = isValid(amount) && getBalance(uuid) >= amount

    override fun hasEnough(player: LuxPlayer, amount: Double): Boolean = hasEnough(player.uniqueId, amount)

    override fun deposit(uuid: UUID, amount: Double): Boolean {
        if (!isValid(amount)) return false
        balances.merge(uuid, amount, Double::plus)
        return true
    }

    override fun withdraw(uuid: UUID, amount: Double): Boolean {
        if (!isValid(amount)) return false
        var paid = false
        balances.compute(uuid) { _, current ->
            val balance = current ?: 0.0
            paid = balance >= amount
            if (paid) balance - amount else current
        }
        return paid
    }

    override fun withdraw(player: LuxPlayer, amount: Double): Boolean = withdraw(player.uniqueId, amount)

    private fun isValid(amount: Double) = amount.isFinite() && amount >= 0
}
