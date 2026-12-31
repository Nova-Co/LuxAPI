package com.example.dailyreward

import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.database.attribute.Attribute
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * The rules of the daily reward. Nothing here needs Minecraft, so unit tests can run all of it.
 *
 * @param config Read again on every call, so a reload counts right away.
 * @param wallets The saved data.
 * @param now The current time in milliseconds.
 */
class DailyRewards(
    private val config: DailyConfig,
    private val wallets: Attribute<UUID, Wallet>,
    private val now: () -> Long = System::currentTimeMillis
) {

    /**
     * The coins that the next claim pays.
     */
    val reward: Int get() = config.reward

    /**
     * The coins of [player], or null while their data is not loaded.
     */
    fun balance(player: LuxPlayer): Long? = wallets[player]?.coins

    /**
     * The milliseconds until [player] can claim, 0 if they can now, or null while their data is not loaded.
     */
    fun timeLeft(player: LuxPlayer): Long? = wallets[player]?.let { wallet ->
        (wallet.lastClaim + TimeUnit.HOURS.toMillis(config.cooldownHours.toLong()) - now()).coerceAtLeast(0)
    }

    /**
     * Pays the reward if it is ready.
     *
     * @return False if it is too early or the data of [player] is not loaded.
     */
    fun claim(player: LuxPlayer): Boolean {
        if (timeLeft(player) != 0L) return false
        val wallet = wallets[player] ?: return false
        wallet.coins += reward
        wallet.lastClaim = now()
        return true
    }

    /**
     * Pays the bonus for a caught Pokemon.
     *
     * @return The coins that were added. 0 if the bonus is off or the data of [player] is not loaded.
     */
    fun addCatchBonus(player: LuxPlayer): Int {
        val wallet = wallets[player] ?: return 0
        wallet.coins += config.catchBonus
        return config.catchBonus
    }
}
