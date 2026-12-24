package com.novaco.luxapi.database.service.impl

import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.database.config.DatabaseConfig
import com.novaco.luxapi.database.dialect.DatabaseDialect
import com.novaco.luxapi.database.dialect.DatabaseDialects
import com.novaco.luxapi.database.service.DatabaseService
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.slf4j.LoggerFactory
import java.io.File
import java.sql.Connection
import java.util.concurrent.CompletableFuture

/**
 * The HikariCP implementation of the DatabaseService.
 * Connects as the [DatabaseDialect] named by [DatabaseConfig.type] says.
 *
 * @throws IllegalArgumentException If no dialect is registered for the type.
 * @throws IllegalStateException If the JDBC driver is missing.
 */
class HikariDatabaseProvider(
    config: DatabaseConfig,
    dataFolder: File
) : DatabaseService {

    private val logger = LoggerFactory.getLogger(HikariDatabaseProvider::class.java)
    private val dataSource: HikariDataSource

    /**
     * The kind of database this connects to.
     */
    internal val dialect: DatabaseDialect = requireNotNull(DatabaseDialects.find(config.type)) {
        "Unknown database type '${config.type}'. Supported types: ${DatabaseDialects.types().joinToString()}"
    }

    init {
        if (dialect.isLocalFile) dataFolder.mkdirs()

        val hikariConfig = HikariConfig()
        try {
            hikariConfig.driverClassName = dialect.driver
        } catch (e: RuntimeException) {
            throw IllegalStateException(
                "The driver for ${dialect.type} is missing. Add the dependency ${dialect.dependency} to your mod", e
            )
        }
        hikariConfig.jdbcUrl = dialect.url(config, dataFolder)
        if (!dialect.isLocalFile) {
            hikariConfig.username = config.username
            hikariConfig.password = config.password
        }
        dialect.driverProperties.forEach(hikariConfig::addDataSourceProperty)
        hikariConfig.maximumPoolSize = dialect.poolSize
        hikariConfig.minimumIdle = minOf(MINIMUM_IDLE, dialect.poolSize)
        hikariConfig.connectionTimeout = 10000
        hikariConfig.leakDetectionThreshold = 5000
        hikariConfig.poolName = "LuxAPI-DbPool"

        this.dataSource = HikariDataSource(hikariConfig)
    }

    /**
     * Retrieves an active connection from the Hikari pool.
     *
     * @return A valid SQL Connection object.
     */
    override fun getConnection(): Connection {
        return dataSource.connection
    }

    /**
     * Executes a database query asynchronously using LuxAPI's cross-platform async scheduler.
     *
     * @param query The SQL operation to execute.
     * @return A CompletableFuture representing the async execution.
     */
    override fun executeAsync(query: (Connection) -> Unit): CompletableFuture<Void> {
        val future = CompletableFuture<Void>()

        LuxAPI.getScheduler().runAsync {
            try {
                getConnection().use { connection ->
                    query(connection)
                }
                future.complete(null)
            } catch (e: java.sql.SQLException) {
                logger.error("An error occurred during an asynchronous database operation", e)
                future.completeExceptionally(e)
            }
        }

        return future
    }

    /**
     * Safely shuts down the connection pool, closing all active connections.
     */
    override fun close() {
        if (!dataSource.isClosed) {
            dataSource.close()
        }
    }

    private companion object {
        const val MINIMUM_IDLE = 2
    }
}
