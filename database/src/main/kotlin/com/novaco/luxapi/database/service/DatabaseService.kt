package com.novaco.luxapi.database.service

import com.novaco.luxapi.database.migration.Migration
import com.novaco.luxapi.database.migration.MigrationRunner
import java.sql.Connection
import java.util.concurrent.CompletableFuture

/**
 * A central service interface for managing database connections and operations.
 * Modules can retrieve this service via LuxAPI.getService(DatabaseService::class.java).
 */
interface DatabaseService {

    /**
     * Retrieves an active connection from the database pool.
     * Ensure this is used within a try-with-resources block (or Kotlin's .use { }) to prevent memory leaks.
     *
     * @return A valid SQL Connection object.
     */
    fun getConnection(): Connection

    /**
     * Runs [query] on a database thread, so the server thread is not blocked.
     *
     * @param query The SQL query or operation to execute.
     * @return A future that always completes, exceptionally if [query] throws.
     */
    fun executeAsync(query: (Connection) -> Unit): CompletableFuture<Void>

    /**
     * Shuts down the database connection pool safely.
     */
    fun close()

    /**
     * Starts a fluent, typed SELECT query against this service's connection pool.
     * Call `.map { rs -> ... }` before `.execute()`/`.executeAsync()`.
     */
    fun query(sql: String): QueryBuilder<Nothing> = QueryBuilder(this, sql)

    /**
     * Starts a fluent INSERT/UPDATE/DELETE statement against this service's connection pool.
     */
    fun update(sql: String): UpdateBuilder = UpdateBuilder(this, sql)

    /**
     * Registers migrations for [module]. Call before [com.novaco.luxapi.database.LuxDatabase.init]
     * runs so they're picked up on startup. Registering the same version and description again
     * replaces the migration.
     *
     * @throws IllegalArgumentException If a version is already taken by a migration with another description.
     */
    fun registerMigrations(module: String, vararg migrations: Migration) {
        MigrationRunner.register(module, *migrations)
    }
}