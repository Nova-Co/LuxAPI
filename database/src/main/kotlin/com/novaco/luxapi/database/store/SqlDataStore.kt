package com.novaco.luxapi.database.store

import com.novaco.luxapi.commons.data.DataStore
import com.novaco.luxapi.database.DatabaseTasks
import com.novaco.luxapi.database.service.DatabaseService
import java.sql.Connection
import java.util.concurrent.CompletableFuture

/**
 * A [DataStore] that keeps everything in one table, `luxapi_data`, which it creates by itself.
 * Works on SQLite, MySQL and MariaDB.
 *
 * @param service The database to store into.
 */
class SqlDataStore(private val service: DatabaseService) : DataStore {

    init {
        service.getConnection().use(::createTable)
    }

    override fun load(namespace: String, key: String): CompletableFuture<String?> =
        DatabaseTasks.inOrder(orderKey(namespace, key)) {
            service.getConnection().use { connection ->
                connection.prepareStatement(SELECT).use { statement ->
                    statement.setString(1, namespace)
                    statement.setString(2, key)
                    statement.executeQuery().use { if (it.next()) it.getString(1) else null }
                }
            }
        }

    override fun save(namespace: String, key: String, data: String): CompletableFuture<Void> =
        DatabaseTasks.inOrder(orderKey(namespace, key)) {
            require(namespace.length <= NAMESPACE_LENGTH) { "Namespace is longer than $NAMESPACE_LENGTH characters: $namespace" }
            require(key.length <= KEY_LENGTH) { "Key is longer than $KEY_LENGTH characters: $key" }
            service.getConnection().use { connection ->
                connection.prepareStatement(REPLACE).use { statement ->
                    statement.setString(1, namespace)
                    statement.setString(2, key)
                    statement.setString(3, data)
                    statement.setLong(4, System.currentTimeMillis())
                    statement.executeUpdate()
                }
            }
        }.thenRun {}

    private fun orderKey(namespace: String, key: String) = "$namespace/$key"

    private fun createTable(connection: Connection) {
        val isSqlite = connection.metaData.databaseProductName.equals("SQLite", ignoreCase = true)
        val options = if (isSqlite) "" else " DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_bin"
        connection.createStatement().use { it.execute(CREATE + options) }
    }

    private companion object {
        const val NAMESPACE_LENGTH = 128
        const val KEY_LENGTH = 191
        const val CREATE = "CREATE TABLE IF NOT EXISTS luxapi_data (" +
            "namespace VARCHAR($NAMESPACE_LENGTH) NOT NULL, " +
            "data_key VARCHAR($KEY_LENGTH) NOT NULL, " +
            "data LONGTEXT NOT NULL, " +
            "updated_at BIGINT NOT NULL, " +
            "PRIMARY KEY (namespace, data_key))"
        const val SELECT = "SELECT data FROM luxapi_data WHERE namespace = ? AND data_key = ?"
        const val REPLACE = "REPLACE INTO luxapi_data (namespace, data_key, data, updated_at) VALUES (?, ?, ?, ?)"
    }
}
