package com.example.dailyreward

import com.novaco.luxapi.cobblemon.hooks.HookManager
import com.novaco.luxapi.commons.command.CommandManager
import com.novaco.luxapi.commons.config.ConfigService
import com.novaco.luxapi.commons.service.ServiceManager
import com.novaco.luxapi.database.LuxDatabase
import com.novaco.luxapi.database.attribute.Attribute
import com.novaco.luxapi.database.attribute.Attributes
import com.novaco.luxapi.database.config.DatabaseConfig
import com.novaco.luxapi.database.service.DatabaseService
import org.slf4j.LoggerFactory
import java.io.File
import java.util.UUID

/**
 * The part of the mod that both loaders share.
 */
object DailyRewardMod {

    private val logger = LoggerFactory.getLogger("dailyreward")

    /**
     * The saved data of every player. The id starts with the mod's name, because all mods share one database.
     */
    val wallets: Attribute<UUID, Wallet> = Attributes.player("dailyreward:wallet") { Wallet() }

    /**
     * Starts the mod. Each loader calls this once from its `InitializationTask`.
     *
     * @param configFolder The config folder of the server.
     * @param commandManager The command manager of the loader.
     */
    fun start(configFolder: File, commandManager: CommandManager) {
        val config = ConfigService.load(DailyConfig::class.java, File(configFolder, "dailyreward"))
        openDatabase(configFolder)

        val rewards = DailyRewards(config, wallets)
        commandManager.register(DailyCommand(DailyMenu(rewards), config))
        HookManager.registerCatchHook(CatchBonus(rewards))
        logger.info("Daily Reward is ready.")
    }

    /**
     * Opens the database in `config/luxapi`, unless another mod has already opened it.
     */
    internal fun openDatabase(configFolder: File) {
        if (ServiceManager.has(DatabaseService::class.java)) return
        LuxDatabase.init(DatabaseConfig(), File(configFolder, "luxapi"))
    }
}
