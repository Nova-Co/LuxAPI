package com.novaco.luxapi.neoforge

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
import com.novaco.luxapi.neoforge.command.NeoForgeCommandManager
import com.novaco.luxapi.neoforge.permission.NeoForgePermissionChecker
import com.novaco.luxapi.neoforge.event.NeoForgeEventBridge
import com.novaco.luxapi.neoforge.init.NeoForgeInitScanner
import com.novaco.luxapi.neoforge.gui.NeoForgeGuiBuilder
import com.novaco.luxapi.neoforge.gui.NeoForgePaginatedGuiBuilder
import com.novaco.luxapi.neoforge.player.NeoForgePlayerManager
import com.novaco.luxapi.commons.player.PlayerLookupService
import com.novaco.luxapi.commons.player.PlayerManager
import com.novaco.luxapi.neoforge.scheduler.NeoForgeLuxScheduler
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.ModList
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.RegisterCommandsEvent
import net.neoforged.neoforge.event.server.ServerStartingEvent
import net.neoforged.neoforge.event.server.ServerStoppedEvent
import org.slf4j.LoggerFactory

/**
 * The main entry point and initializer for the NeoForge platform.
 *
 * It starts by itself right after the constructor of the mod it is bundled in. Create one at the top
 * of that constructor to have LuxAPI ready there already. Starting it again does nothing.
 */
class LuxNeoForgeInitializer(modEventBus: IEventBus) {

    companion object {
        const val MOD_ID = "luxapi"
        val logger = LoggerFactory.getLogger(MOD_ID)

        init {
            val neoForgeScheduler = NeoForgeLuxScheduler()
            LuxAPI.schedulerProvider = { neoForgeScheduler }
            neoForgeScheduler.register()

            if (!ServiceManager.has(PermissionChecker::class.java)) {
                val permissionChecker = NeoForgePermissionChecker()
                ServiceManager.register(PermissionChecker::class.java, permissionChecker)
                NeoForge.EVENT_BUS.addListener(permissionChecker::onGatherNodes)
            }
        }

        val commandManager = NeoForgeCommandManager()

        var playerManager: NeoForgePlayerManager? = null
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

    init {
        synchronized(LuxNeoForgeInitializer) {
            if (!started) {
                started = true
                start()
            }
        }
    }

    private fun start() {
        logger.info("Initializing LuxAPI for NeoForge 1.21.1...")

        LuxAPI.init()

        PlaceholderManager.register(DefaultPlayerProvider())

        LuxAPI.guiProvider = { NeoForgeGuiBuilder() }
        LuxAPI.paginatedGuiProvider = { NeoForgePaginatedGuiBuilder() }

        NeoForgeEventBridge.register()

        if (ModList.get().isLoaded("cobblemon") && hasCobblemonModule()) {
            NeoForgeCobblemonSupport.register()
        } else {
            logger.info("Cobblemon is not installed or the LuxAPI cobblemon module is not bundled. Cobblemon features are off.")
        }

        val initializedCount = NeoForgeInitScanner.scanAndRun()
        logger.info("LuxAPI ran $initializedCount auto-discovered init task(s) across all loaded mods.")

        NeoForge.EVENT_BUS.addListener(this::onRegisterCommands)
        NeoForge.EVENT_BUS.addListener(this::onServerStarting)
        NeoForge.EVENT_BUS.addListener(this::onServerStopped)
    }

    private fun hasCobblemonModule(): Boolean = try {
        Class.forName("com.novaco.luxapi.cobblemon.LuxCobblemon", false, javaClass.classLoader)
        true
    } catch (_: ClassNotFoundException) {
        false
    }

    private fun onRegisterCommands(event: RegisterCommandsEvent) {
        commandManager.setDispatcher(event.dispatcher)
        logger.info("LuxAPI connected to NeoForge Command Dispatcher.")
    }

    private fun onServerStarting(event: ServerStartingEvent) {
        val server = event.server

        LuxServerManager.init(server)

        val manager = NeoForgePlayerManager(server)
        playerManager = manager
        ServiceManager.register(PlayerManager::class.java, manager)
        InjectorRegistry.registerPlayerInjector(manager)
        InjectorRegistry.registerOfflinePlayerInjector(manager)
        InjectorRegistry.register(ServerPlayerInjector(server))

        logger.info("LuxAPI Player Injector (NeoForge) registered successfully!")
    }

    private fun onServerStopped(event: ServerStoppedEvent) {
        EventBus.fire(ServerStopEvent())
        ServiceManager.unregister(PlayerManager::class.java)
        LuxServerManager.clear()
        playerManager = null
    }
}
