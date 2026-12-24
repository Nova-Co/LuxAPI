package com.novaco.luxapi.database

import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.data.DataStore
import com.novaco.luxapi.commons.event.EventBus
import com.novaco.luxapi.commons.service.ServiceManager
import com.novaco.luxapi.database.attribute.AttributeManager
import com.novaco.luxapi.database.config.DatabaseConfig
import com.novaco.luxapi.database.migration.MigrationRunner
import com.novaco.luxapi.database.service.DatabaseService
import com.novaco.luxapi.database.service.impl.HikariDatabaseProvider
import com.novaco.luxapi.database.store.SqlDataStore
import org.slf4j.LoggerFactory
import java.io.File

/**
 * The main entry point for the lux-database module.
 */
object LuxDatabase {

    private val logger = LoggerFactory.getLogger(LuxDatabase::class.java)
    private var ownService: DatabaseService? = null

    /**
     * Connects to the database and starts the module. Call this once during startup.
     *
     * @param config The connection settings. The defaults use a local SQLite file, no setup needed.
     * @param dataFolder The folder for the SQLite file. Created if missing.
     */
    fun init(config: DatabaseConfig, dataFolder: File) {
        shutdown()
        val service = HikariDatabaseProvider(config, dataFolder)
        ServiceManager.register(DatabaseService::class.java, service)
        ownService = service
        init()
    }

    /**
     * Starts the module on a [DatabaseService] you registered yourself: runs pending migrations
     * registered via [DatabaseService.registerMigrations], registers a [DataStore] unless you
     * registered your own, and starts loading and saving attributes.
     */
    fun init() {
        EventBus.unregister(AttributeManager)
        EventBus.register(AttributeManager)

        LuxAPI.getService<DatabaseService>()?.let { service ->
            MigrationRunner.applyPending(service)

            val store = LuxAPI.getService<DataStore>()
            if (store == null || store is SqlDataStore) {
                ServiceManager.register(DataStore::class.java, SqlDataStore(service))
            }
        }

        logger.info("Database module initialized.")
    }

    /**
     * Saves all attributes, waits for the database, and closes the connection if
     * [init] with a config opened it. Call this from `onDisable()` on Bukkit. Fabric and NeoForge
     * do not need it: data is saved when the server stops, and the connection stays open for the
     * next world.
     */
    fun shutdown() {
        AttributeManager.stop()
        EventBus.unregister(AttributeManager)

        val service = ownService ?: return
        ownService = null
        service.close()
        if (LuxAPI.getService<DatabaseService>() === service) {
            ServiceManager.unregister(DatabaseService::class.java)
            if (LuxAPI.getService<DataStore>() is SqlDataStore) ServiceManager.unregister(DataStore::class.java)
        }
    }
}
