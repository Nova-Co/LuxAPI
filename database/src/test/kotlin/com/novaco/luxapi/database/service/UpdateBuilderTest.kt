package com.novaco.luxapi.database.service

import com.novaco.luxapi.database.config.DatabaseConfig
import com.novaco.luxapi.database.service.impl.HikariDatabaseProvider
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.sql.Connection
import java.sql.SQLException
import java.util.concurrent.TimeUnit

class UpdateBuilderTest {

    private lateinit var service: DatabaseService

    @BeforeEach
    fun setUp(@TempDir tempDir: File) {
        val config = DatabaseConfig().apply {
            type = "SQLITE"
            databaseName = "update_builder_test"
        }
        service = HikariDatabaseProvider(config, tempDir)

        service.getConnection().use { connection ->
            connection.createStatement().use { statement ->
                statement.execute(
                    "CREATE TABLE wallets (id INTEGER PRIMARY KEY AUTOINCREMENT, uuid TEXT NOT NULL, balance REAL NOT NULL)"
                )
            }
        }
    }

    @AfterEach
    fun tearDown() {
        service.close()
    }

    @Test
    fun `changes are kept when auto-commit is off`(@TempDir folder: File) {
        ManualCommitService("SQLITE", folder).use { manual ->
            manual.update("CREATE TABLE wallets (id INTEGER PRIMARY KEY AUTOINCREMENT, uuid TEXT)").execute()
            assertEquals(1, manual.update("INSERT INTO wallets (uuid) VALUES (?)").bind("a").execute())
            assertEquals(2L, manual.update("INSERT INTO wallets (uuid) VALUES (?)").bind("b").executeInsert())
        }
        ManualCommitService("SQLITE", folder).use { manual ->
            assertEquals(listOf("a", "b"), manual.query("SELECT uuid FROM wallets ORDER BY id").map { it.getString(1) }.execute())
        }
    }

    @Test
    fun `test execute returns rows affected`() {
        val inserted = service.update("INSERT INTO wallets (uuid, balance) VALUES (?, ?)")
            .bind("a-uuid", 50.0)
            .execute()

        assertEquals(1, inserted)

        val updated = service.update("UPDATE wallets SET balance = ? WHERE uuid = ?")
            .bind(75.0, "a-uuid")
            .execute()

        assertEquals(1, updated)
    }

    @Test
    fun `test executeInsert returns generated key`() {
        val key = service.update("INSERT INTO wallets (uuid, balance) VALUES (?, ?)")
            .bind("b-uuid", 10.0)
            .executeInsert()

        assertNotNull(key)
        assertEquals(1L, key)
    }

    @Test
    fun `test executeAsync completes with rows affected`() {
        val future = service.update("INSERT INTO wallets (uuid, balance) VALUES (?, ?)")
            .bind("c-uuid", 5.0)
            .executeAsync()

        assertEquals(1, future.get(5, TimeUnit.SECONDS))
    }

    @Test
    fun `test malformed sql returns negative one instead of throwing`() {
        val result = service.update("UPDATE nonexistent_table SET balance = ? WHERE uuid = ?")
            .bind(1.0, "a-uuid")
            .execute()

        assertEquals(-1, result)
    }

    @Test
    fun `test executeInsert on malformed sql returns null`() {
        val key = service.update("INSERT INTO nonexistent_table (uuid) VALUES (?)")
            .bind("z-uuid")
            .executeInsert()

        assertNull(key)
    }

    @Test
    fun `a strict service throws for a failed update or insert`() {
        val update = StrictDatabaseService(service).update("INSERT INTO nonexistent_table (uuid) VALUES (?)").bind("a-uuid")

        assertThrows(SQLException::class.java) { update.execute() }
        assertThrows(SQLException::class.java) { update.executeInsert() }
    }

    @Test
    fun `a bad parameter throws even when the service is not strict`() {
        val update = service.update("INSERT INTO wallets (uuid, balance) VALUES (?, ?)").bind(null, 1.0)

        assertThrows(IllegalArgumentException::class.java) { update.execute() }
        assertThrows(IllegalArgumentException::class.java) { update.executeInsert() }
    }

    @Test
    fun `failed statements give their connection back`() {
        repeat(5) {
            service.update("DELETE FROM nonexistent_table").execute()
            service.update("INSERT INTO nonexistent_table (uuid) VALUES (?)").bind("a-uuid").executeInsert()
        }

        assertEquals(0, service.update("DELETE FROM wallets").execute())
    }

    @Test
    fun `test executeInsertAsync completes with generated key`() {
        val future = service.update("INSERT INTO wallets (uuid, balance) VALUES (?, ?)")
            .bind("d-uuid", 5.0)
            .executeInsertAsync()

        assertEquals(1L, future.get(5, TimeUnit.SECONDS))
    }

    @Test
    fun `test async updates report any exception`() {
        val failure = UnsupportedOperationException("simulated failure")
        val broken = object : DatabaseService by service {
            override fun getConnection(): Connection = throw failure
        }
        val update = UpdateBuilder(broken, "DELETE FROM wallets")

        val updateError = update.executeAsync().handle { _, error -> error }
        val insertError = update.executeInsertAsync().handle { _, error -> error }

        assertSame(failure, updateError.get(5, TimeUnit.SECONDS))
        assertSame(failure, insertError.get(5, TimeUnit.SECONDS))
    }
}
