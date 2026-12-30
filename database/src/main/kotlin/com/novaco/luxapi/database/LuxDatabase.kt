package com.novaco.luxapi.database

import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.data.DataStore
import com.novaco.luxapi.commons.event.EventBus
import com.novaco.luxapi.commons.service.ServiceManager
import com.novaco.luxapi.database.attribute.PersistentAttributes
import com.novaco.luxapi.database.config.DatabaseConfig
import com.novaco.luxapi.database.config.RedisConfig
import com.novaco.luxapi.database.migration.MigrationRunner
import com.novaco.luxapi.database.service.DatabaseService
import com.novaco.luxapi.database.service.impl.HikariDatabaseProvider
import com.novaco.luxapi.database.store.RedisDataStore
import com.novaco.luxapi.database.store.SqlDataStore
import org.slf4j.LoggerFactory
import java.io.File

/**
 * The main entry point for the lux-database module.
 */
object LuxDatabase {

    private val logger = LoggerFactory.getLogger(LuxDatabase::class.java)
    private var ownService: HikariDatabaseProvider? = null
    private var ownRedis: RedisDataStore? = null

    /**
     * Connects to the database and starts the module. Call this once during startup.
     *
     * @param config The connection settings. The defaults use a local SQLite file, no setup needed.
     * @param dataFolder The folder for the SQLite or H2 file. Created if missing.
     */
    fun init(config: DatabaseConfig, dataFolder: File) {
        stopAttributes()
        closeDatabase()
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
        startAttributes()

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
     * Keeps [com.novaco.luxapi.database.attribute.Attributes] in Redis instead of the SQL database.
     * Call this once during startup, before or after [init], or without [init] if you need no SQL.
     * Needs the dependency `redis.clients:jedis` in your mod.
     *
     * @throws IllegalStateException If Jedis is missing or Redis cannot be reached.
     */
    fun useRedis(config: RedisConfig) {
        val store = try {
            RedisDataStore(config)
        } catch (e: NoClassDefFoundError) {
            throw IllegalStateException("The Redis client is missing. Add the dependency redis.clients:jedis to your mod", e)
        }
        stopAttributes()
        closeRedis()
        ownRedis = store
        ServiceManager.register(DataStore::class.java, store)
        startAttributes()
    }

    /**
     * Saves all attributes, waits for the database, and closes the connections that
     * [init] with a config and [useRedis] opened. Call this from `onDisable()` on Bukkit. Fabric
     * and NeoForge do not need it: data is saved when the server stops, and the connections stay
     * open for the next world.
     */
    fun shutdown() {
        stopAttributes()
        closeDatabase()
        closeRedis()
    }

    /**
     * Completes the SQLite file that [init] with a config opened. See [HikariDatabaseProvider.checkpoint].
     */
    internal fun checkpoint() {
        ownService?.checkpoint()
    }

    private fun startAttributes() {
        EventBus.unregister(PersistentAttributes)
        EventBus.register(PersistentAttributes)
    }

    private fun stopAttributes() {
        PersistentAttributes.stop()
        EventBus.unregister(PersistentAttributes)
    }

    private fun closeDatabase() {
        val service = ownService ?: return
        ownService = null
        service.close()
        if (LuxAPI.getService<DatabaseService>() === service) {
            ServiceManager.unregister(DatabaseService::class.java)
            if (LuxAPI.getService<DataStore>() is SqlDataStore) ServiceManager.unregister(DataStore::class.java)
        }
    }

    private fun closeRedis() {
        val store = ownRedis ?: return
        ownRedis = null
        store.close()
        if (LuxAPI.getService<DataStore>() === store) ServiceManager.unregister(DataStore::class.java)
    }
}
