package com.novaco.luxapi.database.service.impl

import com.novaco.luxapi.database.DatabaseTasks
import com.novaco.luxapi.database.config.DatabaseConfig
import com.novaco.luxapi.database.dialect.DatabaseDialect
import com.novaco.luxapi.database.dialect.DatabaseDialects
import com.novaco.luxapi.database.dialect.SqliteDialect
import com.novaco.luxapi.database.service.DatabaseService
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.slf4j.LoggerFactory
import java.io.File
import java.sql.Connection
import java.sql.SQLException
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
        hikariConfig.connectionTimeout = CONNECTION_TIMEOUT_MILLIS
        hikariConfig.leakDetectionThreshold = LEAK_DETECTION_MILLIS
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
     * Runs [query] on a database thread and closes the connection afterwards.
     *
     * @param query The SQL operation to execute.
     * @return A future that always completes, exceptionally if [query] throws.
     */
    override fun executeAsync(query: (Connection) -> Unit): CompletableFuture<Void> = DatabaseTasks.async {
        try {
            getConnection().use(query)
        } catch (e: Throwable) {
            logger.error("An error occurred during an asynchronous database operation", e)
            throw e
        }
        null
    }

    /**
     * Moves the newest SQLite data from the `-wal` file into the database file, so a copy of the
     * database file alone is complete. Does nothing on other databases. A failure is only logged,
     * because the data is safe in the `-wal` file.
     */
    internal fun checkpoint() {
        if (dialect !== SqliteDialect) return
        try {
            val busy = getConnection().use { connection ->
                connection.createStatement().use { statement ->
                    statement.queryTimeout = CHECKPOINT_TIMEOUT_SECONDS
                    statement.executeQuery("PRAGMA wal_checkpoint(TRUNCATE)").use { it.next() && it.getInt(1) != 0 }
                }
            }
            if (busy) logger.warn(CHECKPOINT_FAILED)
        } catch (e: SQLException) {
            logger.warn(CHECKPOINT_FAILED, e)
        }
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
        const val CONNECTION_TIMEOUT_MILLIS = 10_000L
        const val LEAK_DETECTION_MILLIS = 5_000L
        const val CHECKPOINT_TIMEOUT_SECONDS = 2
        const val CHECKPOINT_FAILED =
            "The newest data is still in the -wal file beside the SQLite database. It is not lost. " +
                "For a backup, stop the server and copy both files"
    }
}
