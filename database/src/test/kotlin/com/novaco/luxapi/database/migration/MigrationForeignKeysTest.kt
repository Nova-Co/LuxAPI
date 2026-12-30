package com.novaco.luxapi.database.migration

import com.novaco.luxapi.database.config.DatabaseConfig
import com.novaco.luxapi.database.dialect.SqliteDialect
import com.novaco.luxapi.database.service.DatabaseService
import com.novaco.luxapi.database.service.impl.HikariDatabaseProvider
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.sql.Connection
import java.sql.SQLException
import java.sql.SQLIntegrityConstraintViolationException

class MigrationForeignKeysTest {

    @TempDir
    lateinit var folder: File

    private lateinit var service: DatabaseService

    @BeforeEach
    fun setUp() {
        MigrationRunner.reset()
        service = HikariDatabaseProvider(DatabaseConfig(), folder)
        execute(
            "PRAGMA foreign_keys=ON",
            "CREATE TABLE parent (id INTEGER PRIMARY KEY)",
            "CREATE TABLE child (parent_id INTEGER REFERENCES parent(id) ON DELETE CASCADE)",
            "INSERT INTO parent VALUES (1)",
            "INSERT INTO child VALUES (1)"
        )
    }

    @AfterEach
    fun tearDown() {
        MigrationRunner.reset()
        service.close()
    }

    private fun Connection.run(vararg sql: String) =
        createStatement().use { statement -> sql.forEach { statement.execute(it) } }

    private fun Connection.number(sql: String): Int =
        createStatement().use { statement -> statement.executeQuery(sql).use { it.next(); it.getInt(1) } }

    private fun execute(vararg sql: String) = service.getConnection().use { it.run(*sql) }

    private fun executeWithoutForeignKeys(vararg sql: String) =
        execute("PRAGMA foreign_keys=OFF", *sql, "PRAGMA foreign_keys=ON")

    private fun count(table: String) = service.getConnection().use { it.number("SELECT COUNT(*) FROM $table") }

    private fun register(vararg sql: String) =
        MigrationRunner.register("economy", Migration(7, "change") { it.run(*sql) })

    private fun registerRebuild() = register(
        "CREATE TABLE parent_new (id INTEGER PRIMARY KEY)",
        "INSERT INTO parent_new SELECT id FROM parent",
        "DROP TABLE parent",
        "ALTER TABLE parent_new RENAME TO parent"
    )

    private fun assertForeignKeysAreOn() {
        val connections = mutableListOf<Connection>()
        try {
            repeat(SqliteDialect.poolSize) { connections += service.getConnection() }
            connections.forEach { assertEquals(1, it.number("PRAGMA foreign_keys")) }
        } finally {
            connections.forEach { it.close() }
        }
    }

    /**
     * A consumer's own service, which prepares each connection and looks at it again before it is closed.
     */
    private fun consumerService(prepare: (Connection) -> Unit, beforeClose: (Connection) -> Unit) =
        object : DatabaseService by service {
            override fun getConnection(): Connection {
                val connection = service.getConnection().also(prepare)
                return object : Connection by connection {
                    override fun close() {
                        beforeClose(connection)
                        connection.close()
                    }
                }
            }
        }

    @Test
    fun `rebuilding a table keeps its child rows`() {
        registerRebuild()
        MigrationRunner.applyPending(service)

        assertEquals(1, count("child"))
        assertForeignKeysAreOn()
    }

    @Test
    fun `a migration that breaks a reference is rolled back`() {
        register("DELETE FROM parent")

        val error = assertThrows(SQLIntegrityConstraintViolationException::class.java) {
            MigrationRunner.applyPending(service)
        }

        listOf("economy", "7", "Foreign keys are off during a migration").forEach {
            assertTrue(error.message!!.contains(it), error.message)
        }
        assertEquals(1, count("parent"))
        assertEquals(1, count("child"))
        assertEquals(0, count("schema_migrations"))
        assertForeignKeysAreOn()
    }

    @Test
    fun `a migration that ends the transaction itself leaves foreign keys on`() {
        register("CREATE TABLE early (id INTEGER)", "COMMIT")

        assertThrows(SQLException::class.java) { MigrationRunner.applyPending(service) }

        assertForeignKeysAreOn()
    }

    @Test
    fun `older broken references do not block a migration`() {
        executeWithoutForeignKeys("INSERT INTO child VALUES (99)")
        register("CREATE TABLE unrelated (id INTEGER)")

        MigrationRunner.applyPending(service)

        assertEquals(1, count("schema_migrations"))
        assertEquals(2, count("child"))
    }

    @Test
    fun `an older schema that cannot be checked does not block a migration`() {
        executeWithoutForeignKeys(
            "CREATE TABLE other (id INTEGER)",
            "CREATE TABLE bad (other_id INTEGER REFERENCES other(id))",
            "INSERT INTO bad VALUES (1)"
        )
        register("CREATE TABLE unrelated (id INTEGER)")

        MigrationRunner.applyPending(service)

        assertEquals(1, count("schema_migrations"))
    }

    @Test
    fun `a service with foreign keys off keeps them off`() {
        val settings = mutableListOf<Int>()
        val consumer = consumerService(
            prepare = { it.run("PRAGMA foreign_keys=OFF") },
            beforeClose = { settings += it.number("PRAGMA foreign_keys") }
        )
        register("DELETE FROM parent")

        MigrationRunner.applyPending(consumer)

        assertEquals(0, count("parent"))
        assertEquals(1, count("schema_migrations"))
        assertEquals(setOf(0), settings.toSet())
    }

    @Test
    fun `connections with auto-commit off keep child rows too`() {
        val settings = mutableListOf<Boolean>()
        val consumer = consumerService(
            prepare = { it.autoCommit = false },
            beforeClose = { settings += it.autoCommit }
        )
        registerRebuild()

        MigrationRunner.applyPending(consumer)

        assertEquals(1, count("child"))
        assertEquals(1, count("schema_migrations"))
        assertEquals(setOf(false), settings.toSet())
        assertForeignKeysAreOn()
    }
}
