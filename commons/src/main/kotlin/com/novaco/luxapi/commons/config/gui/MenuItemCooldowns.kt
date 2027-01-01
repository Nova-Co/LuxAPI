package com.novaco.luxapi.commons.config.gui

import com.novaco.luxapi.commons.data.CooldownManager
import com.novaco.luxapi.commons.event.Subscribe
import com.novaco.luxapi.commons.event.player.PlayerQuitEvent
import com.novaco.luxapi.commons.event.server.ServerStopEvent
import com.novaco.luxapi.commons.player.LuxPlayer
import java.util.UUID

/**
 * Player+cooldownId-keyed cooldowns shared by [CooldownClickAction][com.novaco.luxapi.commons.config.gui.action.CooldownClickAction] and
 * [CooldownDisplayRule][com.novaco.luxapi.commons.config.gui.rule.CooldownDisplayRule] — the `cooldownId` is a config-author-chosen bucket name, so
 * several items can intentionally share one cooldown (e.g. "any crate opening").
 */
object MenuItemCooldowns {

    @Volatile
    private var manager = CooldownManager<Pair<UUID, String>>()

    /**
     * Puts [player] on the cooldown [cooldownId] for [durationMillis], replacing a running one.
     */
    fun start(player: LuxPlayer, cooldownId: String, durationMillis: Long) {
        manager.setCooldown(player.uniqueId to cooldownId, durationMillis)
    }

    /**
     * True if the cooldown [cooldownId] is still running for [player].
     */
    fun isOnCooldown(player: LuxPlayer, cooldownId: String): Boolean =
        manager.isOnCooldown(player.uniqueId to cooldownId)

    /**
     * The milliseconds left of the cooldown [cooldownId] for [player], or 0 if it is not running.
     */
    fun remainingMillis(player: LuxPlayer, cooldownId: String): Long =
        manager.remainingMillis(player.uniqueId to cooldownId)

    /**
     * Old name of [remainingMillis].
     */
    @Deprecated("Renamed.", ReplaceWith("remainingMillis(player, cooldownId)"))
    fun getRemainingMillis(player: LuxPlayer, cooldownId: String): Long = remainingMillis(player, cooldownId)

    /**
     * Removes the expired cooldowns of all players. Running ones stay, so leaving and joining
     * again does not reset them.
     */
    @Subscribe
    internal fun onPlayerQuit(event: PlayerQuitEvent) {
        manager.cleanUp()
    }

    /**
     * Ends all cooldowns, so another world opened in the same game starts without them.
     */
    @Subscribe
    internal fun onServerStop(event: ServerStopEvent) {
        manager = CooldownManager()
    }
}
