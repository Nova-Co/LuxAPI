package com.example.dailyreward.fabric

import com.example.dailyreward.DailyRewardMod
import com.novaco.luxapi.commons.init.InitializationTask
import com.novaco.luxapi.fabric.LuxFabricInitializer
import net.fabricmc.loader.api.FabricLoader

/**
 * Starts the mod on Fabric. LuxAPI runs it because `fabric.mod.json` lists it under `luxapi:init`.
 */
class DailyRewardFabric : InitializationTask {

    /**
     * Hands the Fabric config folder and command manager to the shared code.
     */
    override fun run() {
        DailyRewardMod.start(FabricLoader.getInstance().configDir.toFile(), LuxFabricInitializer.commandManager)
    }
}
