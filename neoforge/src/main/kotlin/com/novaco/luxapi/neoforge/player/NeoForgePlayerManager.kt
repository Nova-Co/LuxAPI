package com.novaco.luxapi.neoforge.player

import com.novaco.luxapi.core.player.MinecraftLuxPlayer
import com.novaco.luxapi.core.player.MinecraftPlayerManager
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer

/**
 * Finds online players on NeoForge.
 *
 * @param server The running server.
 */
class NeoForgePlayerManager(server: MinecraftServer) : MinecraftPlayerManager(server) {

    override fun wrap(player: ServerPlayer): MinecraftLuxPlayer = NeoForgeLuxPlayer(player)
}
