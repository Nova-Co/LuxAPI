package com.novaco.luxapi.commons

import com.novaco.luxapi.commons.chat.placeholder.DefaultPlayerProvider
import com.novaco.luxapi.commons.chat.placeholder.PlaceholderManager
import com.novaco.luxapi.commons.config.gui.MenuItemCooldowns
import com.novaco.luxapi.commons.config.gui.MenuNavigator
import com.novaco.luxapi.commons.economy.EconomyService
import com.novaco.luxapi.commons.event.EventBus
import com.novaco.luxapi.commons.gui.GuiBuilder
import com.novaco.luxapi.commons.gui.PaginatedGuiBuilder
import com.novaco.luxapi.commons.metadata.PlayerMetadataManager
import com.novaco.luxapi.commons.player.InMemoryPlayerLookupService
import com.novaco.luxapi.commons.player.PlayerLookupRecorder
import com.novaco.luxapi.commons.player.PlayerLookupService
import com.novaco.luxapi.commons.scheduler.LuxScheduler
import com.novaco.luxapi.commons.service.ServiceManager

/**
 * The primary entry point for developers utilizing the LuxAPI framework.
 * Provides global access to cross-platform services and builders.
 */
object LuxAPI {

    /**
     * Registers LuxAPI's built-in placeholder providers (currently just [DefaultPlayerProvider]).
     * Already called by [init] — only call this directly if you need placeholders registered
     * before the rest of [init] runs.
     */
    fun initDefaultPlaceholders() {
        PlaceholderManager.register(DefaultPlayerProvider())
    }

    var guiProvider: () -> GuiBuilder = {
        throw IllegalStateException("LuxAPI GUI Provider has not been initialized by the platform!")
    }

    var paginatedGuiProvider: () -> PaginatedGuiBuilder = {
        throw IllegalStateException("LuxAPI Paginated GUI Provider has not been initialized by the platform!")
    }

    /**
     * Creates a new instance of a cross-platform graphical user interface builder.
     *
     * @return A platform-specific implementation of [GuiBuilder].
     */
    fun createMenu(): GuiBuilder {
        return guiProvider()
    }

    /**
     * Creates a new instance of a cross-platform paginated graphical user interface builder.
     *
     * @return A platform-specific implementation of PaginatedGuiBuilder.
     */
    fun createPaginatedMenu(): PaginatedGuiBuilder {
        return paginatedGuiProvider()
    }

    var schedulerProvider: () -> LuxScheduler = {
        throw IllegalStateException("LuxAPI Scheduler Provider has not been initialized!")
    }

    /**
     * Gets the platform-specific scheduler instance.
     */
    fun getScheduler(): LuxScheduler {
        return schedulerProvider()
    }

    /**
     * Access point for the ServiceManager.
     */
    val serviceManager = ServiceManager

    /**
     * Registers a service using Kotlin's reified type parameters for a cleaner syntax.
     */
    inline fun <reified T : Any> registerService(provider: T) {
        serviceManager.register(T::class.java, provider)
    }

    /**
     * Retrieves a service using Kotlin's reified type parameters.
     * Returns null if the service is not currently registered.
     */
    inline fun <reified T : Any> getService(): T? {
        return serviceManager.get(T::class.java)
    }

    /**
     * Checks if a specific service is available.
     */
    inline fun <reified T : Any> hasService(): Boolean {
        return serviceManager.has(T::class.java)
    }

    /**
     * Retrieves the registered EconomyService.
     * Ensures fail-fast behavior if the server has not provided an economy implementation.
     */
    fun getEconomyService(): EconomyService {
        return getService<EconomyService>()
            ?: throw IllegalStateException("LuxAPI EconomyService has not been registered by any plugin/mod!")
    }

    /**
     * Initializes core LuxAPI services. A [PlayerLookupService] that is already registered stays,
     * otherwise players are remembered in memory.
     * Must be called during server startup by the platform implementation.
     */
    fun init() {
        if (!hasService<PlayerLookupService>()) registerService<PlayerLookupService>(InMemoryPlayerLookupService())
        EventBus.register(PlayerLookupRecorder)
        EventBus.register(PlayerMetadataManager)
        EventBus.register(MenuNavigator)
        EventBus.register(MenuItemCooldowns)
        initDefaultPlaceholders()
    }
}