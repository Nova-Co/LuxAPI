package com.novaco.luxapi.fabric

import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.chat.placeholder.DefaultPlayerProvider
import com.novaco.luxapi.commons.chat.placeholder.PlaceholderManager
import com.novaco.luxapi.commons.command.injector.InjectorRegistry
import com.novaco.luxapi.commons.event.EventBus
import com.novaco.luxapi.commons.event.server.ServerStopEvent
import com.novaco.luxapi.commons.permission.PermissionChecker
import com.novaco.luxapi.commons.service.ServiceManager
import com.novaco.luxapi.core.command.ServerPlayerInjector
import com.novaco.luxapi.core.server.LuxServerManager
import com.novaco.luxapi.fabric.command.FabricCommandManager
import com.novaco.luxapi.fabric.permission.FabricPermissionChecker
import com.novaco.luxapi.fabric.event.FabricEventBridge
import com.novaco.luxapi.fabric.init.FabricInitializerRunner
import com.novaco.luxapi.fabric.gui.FabricGuiBuilder
import com.novaco.luxapi.fabric.gui.FabricPaginatedGuiBuilder
import com.novaco.luxapi.fabric.player.FabricPlayerManager
import com.novaco.luxapi.commons.player.PlayerLookupService
import com.novaco.luxapi.commons.player.PlayerManager
import com.novaco.luxapi.fabric.scheduler.FabricLuxScheduler
import net.fabricmc.api.ModInitializer
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.loader.api.FabricLoader
import org.slf4j.LoggerFactory

/**
 * The main entry point and initializer for the Fabric platform. Starting it again does nothing, so
 * several mods can list it as an entrypoint.
 */
class LuxFabricInitializer : ModInitializer {

    companion object {
        const val MOD_ID = "luxapi"
        val logger = LoggerFactory.getLogger(MOD_ID)

        init {
            val fabricScheduler = FabricLuxScheduler()
            LuxAPI.schedulerProvider = { fabricScheduler }
            fabricScheduler.registerTickListener()
        }

        val commandManager = FabricCommandManager()

        var playerManager: FabricPlayerManager? = null
            private set

        /**
         * The registered [PlayerLookupService], used to find players who are offline.
         *
         * @throws IllegalStateException If LuxAPI has not started yet.
         */
        val playerLookupService: PlayerLookupService
            get() = LuxAPI.getService<PlayerLookupService>()
                ?: error("LuxAPI has not started yet")

        private var started = false
    }

    override fun onInitialize() {
        if (started) return
        started = true
        logger.info("Initializing LuxAPI for Fabric 1.21.1...")

        LuxAPI.init()

        if (!ServiceManager.has(PermissionChecker::class.java)) {
            ServiceManager.register(PermissionChecker::class.java, FabricPermissionChecker())
        }

        PlaceholderManager.register(DefaultPlayerProvider())

        LuxAPI.guiProvider = { FabricGuiBuilder() }
        LuxAPI.paginatedGuiProvider = { FabricPaginatedGuiBuilder() }

        FabricEventBridge.register()

        if (FabricLoader.getInstance().isModLoaded("cobblemon") && hasCobblemonModule()) {
            FabricCobblemonSupport.register()
        } else {
            logger.info("Cobblemon is not installed or the LuxAPI cobblemon module is not bundled. Cobblemon features are off.")
        }

        val initializedCount = FabricInitializerRunner.runAll()
        logger.info("LuxAPI ran $initializedCount auto-discovered init task(s) via the 'luxapi:init' entrypoint.")

        CommandRegistrationCallback.EVENT.register { dispatcher, _, _ ->
            commandManager.setDispatcher(dispatcher)
        }

        ServerLifecycleEvents.SERVER_STARTING.register { server ->
            LuxServerManager.init(server)

            val manager = FabricPlayerManager(server)
            playerManager = manager
            ServiceManager.register(PlayerManager::class.java, manager)
            InjectorRegistry.registerPlayerInjector(manager)
            InjectorRegistry.registerOfflinePlayerInjector(manager)
            InjectorRegistry.register(ServerPlayerInjector(server))

            logger.info("LuxAPI Player Injector (Fabric) registered successfully!")
        }

        ServerLifecycleEvents.SERVER_STOPPED.register { _ ->
            playerManager?.let(FabricEventBridge::quitAll)
            EventBus.fire(ServerStopEvent())
            ServiceManager.unregister(PlayerManager::class.java)
            LuxServerManager.clear()
            playerManager = null
        }
    }

    private fun hasCobblemonModule(): Boolean = try {
        Class.forName("com.novaco.luxapi.cobblemon.LuxCobblemon", false, javaClass.classLoader)
        true
    } catch (_: ClassNotFoundException) {
        false
    }
}
