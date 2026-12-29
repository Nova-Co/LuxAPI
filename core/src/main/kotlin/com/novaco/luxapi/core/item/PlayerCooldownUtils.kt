package com.novaco.luxapi.core.item

import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item

/**
 * Wraps the native per-item use cooldown (the same system behind ender pearls/chorus fruit).
 * Distinct from the arbitrary-key cooldowns in `commons`' CooldownManager.
 */
object PlayerCooldownUtils {

    /** Whether [player] has to wait before using [item] again. */
    @Deprecated(
        "Only calls ItemCooldowns.isOnCooldown. Call it directly.",
        ReplaceWith("player.cooldowns.isOnCooldown(item)")
    )
    fun isOnCooldown(player: Player, item: Item): Boolean {
        return player.cooldowns.isOnCooldown(item)
    }

    /**
     * Returns how far through its cooldown [item] is, from 1.0 (just used) to 0.0 (ready).
     */
    @Deprecated(
        "Only calls ItemCooldowns.getCooldownPercent. Call it directly.",
        ReplaceWith("player.cooldowns.getCooldownPercent(item, partialTick)")
    )
    fun getCooldownPercent(player: Player, item: Item, partialTick: Float = 0f): Float {
        return player.cooldowns.getCooldownPercent(item, partialTick)
    }

    /** Starts a cooldown of [ticks] for [item]. */
    @Deprecated(
        "Only calls ItemCooldowns.addCooldown. Call it directly.",
        ReplaceWith("player.cooldowns.addCooldown(item, ticks)")
    )
    fun setCooldown(player: Player, item: Item, ticks: Int) {
        player.cooldowns.addCooldown(item, ticks)
    }

    /** Ends the cooldown of [item]. */
    @Deprecated(
        "Only calls ItemCooldowns.removeCooldown. Call it directly.",
        ReplaceWith("player.cooldowns.removeCooldown(item)")
    )
    fun clearCooldown(player: Player, item: Item) {
        player.cooldowns.removeCooldown(item)
    }
}
