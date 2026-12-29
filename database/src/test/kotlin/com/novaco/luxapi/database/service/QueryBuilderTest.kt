package com.novaco.luxapi.database.service

import com.novaco.luxapi.database.config.DatabaseConfig
import com.novaco.luxapi.database.service.impl.HikariDatabaseProvider
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.sql.SQLException
import java.util.concurrent.TimeUnit

class QueryBuilderTest {

    private lateinit var service: DatabaseService

    @BeforeEach
    fun setUp(@TempDir tempDir: File) {
        val config = DatabaseConfig().apply {
            type = "SQLITE"
            databaseName = "query_builder_test"
        }
        service = HikariDatabaseProvider(config, tempDir)

        service.getConnection().use { connection ->
            connection.createStatement().use { statement ->
                statement.execute("CREATE TABLE wallets (uuid TEXT PRIMARY KEY, balance REAL NOT NULL)")
                statement.execute("INSERT INTO wallets (uuid, balance) VALUES ('a-uuid', 42.5)")
                statement.execute("INSERT INTO wallets (uuid, balance) VALUES ('b-uuid', 10.0)")
            }
        }
    }

    @AfterEach
    fun tearDown() {
        service.close()
    }

    @Test
    fun `test bind and map return matching row`() {
        val results = service.query("SELECT balance FROM wallets WHERE uuid = ?")
            .bind("a-uuid")
            .map { rs -> rs.getDouble("balance") }
            .execute()

        assertEquals(listOf(42.5), results)
    }

    @Test
    fun `test executeOne returns first row or null when missing`() {
        val found = service.query("SELECT balance FROM wallets WHERE uuid = ?")
            .bind("a-uuid")
            .map { rs -> rs.getDouble("balance") }
            .executeOne()

        val missing = service.query("SELECT balance FROM wallets WHERE uuid = ?")
            .bind("missing-uuid")
            .map { rs -> rs.getDouble("balance") }
            .executeOne()

        assertEquals(42.5, found)
        assertNull(missing)
    }

    @Test
    fun `test executeAsync completes with mapped results`() {
        val future = service.query("SELECT balance FROM wallets ORDER BY uuid")
            .map { rs -> rs.getDouble("balance") }
            .executeAsync()

        assertEquals(listOf(42.5, 10.0), future.get(5, TimeUnit.SECONDS))
    }

    @Test
    fun `test execute without map throws IllegalStateException`() {
        assertThrows(IllegalStateException::class.java) {
            service.query("SELECT balance FROM wallets").execute()
        }
    }

    @Test
    fun `test malformed sql returns empty list instead of throwing`() {
        val results = service.query("SELECT * FROM nonexistent_table")
            .map { rs -> rs.getString(1) }
            .execute()

        assertTrue(results.isEmpty())
    }

    @Test
    fun `a strict service throws for a failed query`() {
        val query = StrictDatabaseService(service).query("SELECT * FROM nonexistent_table").map { rs -> rs.getString(1) }

        assertThrows(SQLException::class.java) { query.execute() }
    }

    @Test
    fun `an SQL exception from the mapper gives an empty list`() {
        val results = service.query("SELECT balance FROM wallets")
            .map { rs -> rs.getString("nonexistent_column") }
            .execute()

        assertTrue(results.isEmpty())
    }

    @Test
    fun `failed queries give their connection back`() {
        repeat(5) { service.query("SELECT * FROM nonexistent_table").map { rs -> rs.getString(1) }.execute() }

        assertEquals(2, service.query("SELECT balance FROM wallets").map { rs -> rs.getDouble(1) }.execute().size)
    }

    @Test
    fun `test executeAsync reports any exception from the mapper`() {
        val failure = NullPointerException("simulated failure")

        val future = service.query("SELECT balance FROM wallets")
            .map<Double> { throw failure }
            .executeAsync()

        assertSame(failure, future.handle { _, error -> error }.get(5, TimeUnit.SECONDS))
    }

    @Test
    fun `test executeAsync reports errors such as a missing class`() {
        val failure = NoClassDefFoundError("simulated failure")

        val future = service.query("SELECT balance FROM wallets")
            .map<Double> { throw failure }
            .executeAsync()

        assertSame(failure, future.handle { _, error -> error }.get(5, TimeUnit.SECONDS))
    }
}
