package com.novaco.luxapi.database.migration

import com.novaco.luxapi.database.service.DatabaseService
import com.novaco.luxapi.database.service.commitChanges
import org.slf4j.LoggerFactory
import java.sql.Connection
import java.sql.SQLException
import java.sql.SQLIntegrityConstraintViolationException
import java.util.TreeMap

/**
 * Runs pending [Migration]s registered per module against a shared
 * `schema_migrations(module, version)` ledger table. Modules' version
 * sequences are independent — namespacing by `module` means overlapping
 * version numbers across modules never collide.
 */
object MigrationRunner {

    private val logger = LoggerFactory.getLogger(MigrationRunner::class.java)
    private val registry = LinkedHashMap<String, TreeMap<Int, Migration>>()

    /**
     * Adds migrations for [module]. Call this before [com.novaco.luxapi.database.LuxDatabase.init], which runs them.
     * Registering the same version and description again replaces the migration.
     *
     * @throws IllegalArgumentException If a version is already taken by a migration with another
     *   description. None of [migrations] is added then.
     */
    @Synchronized
    fun register(module: String, vararg migrations: Migration) {
        val steps = TreeMap(registry[module].orEmpty())
        for (migration in migrations) {
            val taken = steps.put(migration.version, migration)
            require(taken == null || taken.description == migration.description) {
                "Migration $module:${migration.version} is registered twice, " +
                    "as '${taken?.description}' and as '${migration.description}'. Give one of them another version"
            }
        }
        registry[module] = steps
    }

    /**
     * Clears all registered migrations. Test-only — prevents state leaking
     * across test runs through this singleton's registry.
     */
    @Synchronized
    internal fun reset() {
        registry.clear()
    }

    /**
     * Runs every registered migration that this database has not seen yet, for each module from the lowest
     * version up. [com.novaco.luxapi.database.LuxDatabase.init] calls it.
     *
     * A migration that throws is rolled back, its exception is passed on, and the ones after it do not run.
     */
    @Synchronized
    fun applyPending(service: DatabaseService) {
        ensureMigrationsTable(service)

        for ((module, migrations) in registry.entries.map { it.key to it.value.values }) {
            val appliedVersions = getAppliedVersions(service, module)

            for (migration in migrations) {
                if (migration.version in appliedVersions) {
                    continue
                }

                applyMigration(service, module, migration)
            }
        }
    }

    private fun ensureMigrationsTable(service: DatabaseService) {
        service.getConnection().use { connection ->
            connection.createStatement().use { statement ->
                statement.execute(
                    """
                    CREATE TABLE IF NOT EXISTS schema_migrations (
                        module VARCHAR(191) NOT NULL,
                        version INTEGER NOT NULL,
                        applied_at BIGINT NOT NULL,
                        PRIMARY KEY (module, version)
                    )
                    """.trimIndent()
                )
            }
            connection.commitChanges()
        }
    }

    private fun getAppliedVersions(service: DatabaseService, module: String): Set<Int> {
        service.getConnection().use { connection ->
            connection.prepareStatement(
                "SELECT version FROM schema_migrations WHERE module = ?"
            ).use { statement ->
                statement.setString(1, module)

                statement.executeQuery().use { resultSet ->
                    val versions = mutableSetOf<Int>()

                    while (resultSet.next()) {
                        versions.add(resultSet.getInt("version"))
                    }

                    return versions
                }
            }
        }
    }

    private fun applyMigration(service: DatabaseService, module: String, migration: Migration) {
        service.getConnection().use { connection ->
            val originalAutoCommit = connection.autoCommit
            val foreignKeysOff = turnOffForeignKeys(connection)

            try {
                connection.autoCommit = false
                val brokenBefore = if (foreignKeysOff) countOldBrokenReferences(connection, module, migration) else null

                migration.apply(connection)

                if (brokenBefore != null && countBrokenReferences(connection) > brokenBefore) {
                    throw SQLIntegrityConstraintViolationException(
                        "Migration $module:${migration.version} leaves rows that reference a missing row. " +
                            "Foreign keys are off during a migration, so ON DELETE CASCADE does nothing: " +
                            "delete the child rows in the migration too"
                    )
                }

                connection.prepareStatement(
                    "INSERT INTO schema_migrations (module, version, applied_at) VALUES (?, ?, ?)"
                ).use { statement ->
                    statement.setString(1, module)
                    statement.setInt(2, migration.version)
                    statement.setLong(3, System.currentTimeMillis())
                    statement.executeUpdate()
                }

                connection.commit()
                logger.info("Applied migration {}:{} - {}", module, migration.version, migration.description)
                restore(connection, originalAutoCommit, foreignKeysOff)
            } catch (e: Throwable) {
                logger.error("Migration {}:{} failed - {}", module, migration.version, migration.description, e)
                undo(connection, originalAutoCommit, foreignKeysOff, e)
                throw e
            }
        }
    }

    /**
     * Turns foreign keys off on SQLite, where dropping a table would delete its child rows. Turns
     * auto-commit on first, because SQLite ignores the setting inside a transaction.
     *
     * @return Whether they were on.
     */
    private fun turnOffForeignKeys(connection: Connection): Boolean {
        if (connection.metaData.databaseProductName != "SQLite") return false
        connection.autoCommit = true
        connection.createStatement().use { statement ->
            val on = statement.executeQuery("PRAGMA foreign_keys").use { it.next() && it.getInt(1) == 1 }
            if (on) statement.execute("PRAGMA foreign_keys=OFF")
            return on
        }
    }

    /**
     * @return The number of rows that already reference a missing row, or null if an older table
     *   has a foreign key that SQLite cannot check.
     */
    private fun countOldBrokenReferences(connection: Connection, module: String, migration: Migration): Int? = try {
        countBrokenReferences(connection)
    } catch (e: SQLException) {
        logger.warn("Foreign keys are not checked after migration {}:{}, because of an older table", module, migration.version, e)
        null
    }

    private fun countBrokenReferences(connection: Connection): Int = connection.createStatement().use { statement ->
        statement.executeQuery("PRAGMA foreign_key_check").use { rows ->
            var count = 0
            while (rows.next()) count++
            count
        }
    }

    private fun restore(connection: Connection, autoCommit: Boolean, foreignKeysOff: Boolean) {
        if (foreignKeysOff) {
            connection.autoCommit = true
            turnOnForeignKeys(connection)
        }
        connection.autoCommit = autoCommit
    }

    private fun turnOnForeignKeys(connection: Connection) {
        connection.createStatement().use { it.execute("PRAGMA foreign_keys=ON") }
    }

    /**
     * Rolls back and only then restores the settings, because turning auto-commit on commits an open
     * transaction. Foreign keys are turned on even if the rollback fails, which cannot commit anything.
     */
    private fun undo(connection: Connection, autoCommit: Boolean, foreignKeysOff: Boolean, failure: Throwable) {
        try {
            connection.rollback()
            restore(connection, autoCommit, foreignKeysOff)
        } catch (e: SQLException) {
            failure.addSuppressed(e)
            try {
                if (foreignKeysOff) turnOnForeignKeys(connection)
            } catch (e: SQLException) {
                failure.addSuppressed(e)
            }
        }
    }
}
