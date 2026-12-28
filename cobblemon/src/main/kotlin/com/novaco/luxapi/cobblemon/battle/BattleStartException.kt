package com.novaco.luxapi.cobblemon.battle

import com.cobblemon.mod.common.battles.BattleStartError
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.minecraft.world.entity.Entity

/**
 * A battle that did not start because Cobblemon threw [cause].
 *
 * @property cause The exception. LuxAPI has already logged it.
 */
class BattleStartException(val cause: RuntimeException) : BattleStartError {

    /**
     * Returns a short English text without technical details. Nothing sends it for you.
     */
    override fun getMessageFor(entity: Entity): MutableComponent = Component.literal("The battle could not be started.")
}
