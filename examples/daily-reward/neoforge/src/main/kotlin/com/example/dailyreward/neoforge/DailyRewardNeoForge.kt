package com.example.dailyreward.neoforge

import com.example.dailyreward.DailyRewardMod
import com.novaco.luxapi.commons.init.InitializationTask
import com.novaco.luxapi.neoforge.LuxNeoForgeInitializer
import net.neoforged.fml.loading.FMLPaths

/**
 * Starts the mod on NeoForge. LuxAPI finds it by itself.
 */
class DailyRewardNeoForge : InitializationTask {

    /**
     * Hands the NeoForge config folder and command manager to the shared code.
     */
    override fun run() {
        DailyRewardMod.start(FMLPaths.CONFIGDIR.get().toFile(), LuxNeoForgeInitializer.commandManager)
    }
}
