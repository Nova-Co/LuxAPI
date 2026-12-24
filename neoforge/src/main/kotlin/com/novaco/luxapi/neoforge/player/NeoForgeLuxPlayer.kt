package com.novaco.luxapi.neoforge.player

import com.novaco.luxapi.commons.permission.LuxPermissions
import com.novaco.luxapi.core.player.MinecraftLuxPlayer
import net.minecraft.server.level.ServerPlayer

/**
 * A player on NeoForge. Permissions come from the registered permission checker, or from the
 * operator level if there is none.
 *
 * @param serverPlayer The native player to wrap.
 */
class NeoForgeLuxPlayer(serverPlayer: ServerPlayer) : MinecraftLuxPlayer(serverPlayer) {

    override fun hasPermission(permission: String): Boolean {
        return LuxPermissions.has(this, permission) { serverPlayer.createCommandSourceStack().hasPermission(4) }
    }
}
