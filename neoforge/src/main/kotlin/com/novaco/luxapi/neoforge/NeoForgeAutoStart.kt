@file:EventBusSubscriber(bus = EventBusSubscriber.Bus.MOD)

package com.novaco.luxapi.neoforge

import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.ModLoadingContext
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.fml.event.lifecycle.FMLConstructModEvent

/**
 * Starts LuxAPI right after the constructor of the mod that bundles it. NeoForge finds this
 * function by its annotations, so the mod does not have to call anything.
 */
@SubscribeEvent
fun startLuxApi(event: FMLConstructModEvent) {
    LuxNeoForgeInitializer(ModLoadingContext.get().activeContainer.eventBus!!)
}
