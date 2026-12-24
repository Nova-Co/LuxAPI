package com.novaco.luxapi.neoforge.command

import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.core.command.BrigadierCommandManager
import com.novaco.luxapi.neoforge.player.NeoForgeLuxPlayer
import net.minecraft.server.level.ServerPlayer

/**
 * Registers annotated commands on NeoForge. Players are passed to command methods as [NeoForgeLuxPlayer].
 */
class NeoForgeCommandManager : BrigadierCommandManager() {

    override fun wrapPlayer(player: ServerPlayer): LuxPlayer = NeoForgeLuxPlayer(player)
}
