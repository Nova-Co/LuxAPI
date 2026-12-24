package com.novaco.luxapi.fabric.player

import com.novaco.luxapi.core.player.MinecraftLuxPlayer
import com.novaco.luxapi.fabric.permission.FabricPermissionChecker
import net.minecraft.server.level.ServerPlayer

/**
 * A player on Fabric. Permissions come from `fabric-permissions-api`.
 *
 * @param serverPlayer The native player to wrap.
 */
class FabricLuxPlayer(serverPlayer: ServerPlayer) : MinecraftLuxPlayer(serverPlayer) {

    override fun hasPermission(permission: String): Boolean {
        return FabricPermissionChecker.check(
            serverPlayer.createCommandSourceStack(),
            permission,
            FabricPermissionChecker.PLAYER_FLOOR_LEVEL
        )
    }
}
