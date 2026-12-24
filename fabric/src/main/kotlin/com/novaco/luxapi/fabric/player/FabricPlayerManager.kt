package com.novaco.luxapi.fabric.player

import com.novaco.luxapi.core.player.MinecraftLuxPlayer
import com.novaco.luxapi.core.player.MinecraftPlayerManager
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer

/**
 * Finds online players on Fabric.
 *
 * @param server The running server.
 */
class FabricPlayerManager(server: MinecraftServer) : MinecraftPlayerManager(server) {

    override fun wrap(player: ServerPlayer): MinecraftLuxPlayer = FabricLuxPlayer(player)
}
