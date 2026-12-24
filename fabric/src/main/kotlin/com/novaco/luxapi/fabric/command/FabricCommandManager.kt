package com.novaco.luxapi.fabric.command

import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.core.command.BrigadierCommandManager
import com.novaco.luxapi.fabric.player.FabricLuxPlayer
import net.minecraft.server.level.ServerPlayer

/**
 * Registers annotated commands on Fabric. Players are passed to command methods as [FabricLuxPlayer].
 */
class FabricCommandManager : BrigadierCommandManager() {

    override fun wrapPlayer(player: ServerPlayer): LuxPlayer = FabricLuxPlayer(player)
}
