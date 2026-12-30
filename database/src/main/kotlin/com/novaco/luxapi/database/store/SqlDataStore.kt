package com.novaco.luxapi.database.store

import com.novaco.luxapi.commons.data.DataStore
import com.novaco.luxapi.database.DatabaseTasks
import com.novaco.luxapi.database.dialect.DatabaseDialects
import com.novaco.luxapi.database.dialect.MySqlDialect
import com.novaco.luxapi.database.service.DatabaseService
import com.novaco.luxapi.database.service.commitChanges
import com.novaco.luxapi.database.service.impl.HikariDatabaseProvider
import java.util.concurrent.CompletableFuture

/**
 * A [DataStore] that keeps everything in one table, `luxapi_data`, which it creates by itself.
 * Works on every database in [DatabaseDialects].
 *
 * @param service The database to store into.
 */
class SqlDataStore(private val service: DatabaseService) : DataStore {

    private val saveData: String

    init {
        service.getConnection().use { connection ->
            val dialect = (service as? HikariDatabaseProvider)?.dialect
                ?: DatabaseDialects.find(connection.metaData.databaseProductName)
                ?: MySqlDialect
            connection.createStatement().use { it.execute(dialect.createDataTable) }
            connection.commitChanges()
            saveData = dialect.saveData
        }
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
                connection.prepareStatement(saveData).use { statement ->
                    statement.setString(1, namespace)
                    statement.setString(2, key)
                    statement.setString(3, data)
                    statement.setLong(4, System.currentTimeMillis())
                    statement.executeUpdate()
                }
                connection.commitChanges()
            }
        }.thenRun {}

    private fun orderKey(namespace: String, key: String) = "$namespace/$key"

    private companion object {
        const val NAMESPACE_LENGTH = 128
        const val KEY_LENGTH = 191
        const val SELECT = "SELECT data FROM luxapi_data WHERE namespace = ? AND data_key = ?"
    }
}
