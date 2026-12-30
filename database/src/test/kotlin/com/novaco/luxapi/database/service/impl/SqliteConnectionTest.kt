package com.novaco.luxapi.database.service.impl

import com.novaco.luxapi.database.config.DatabaseConfig
import com.novaco.luxapi.database.dialect.SqliteDialect
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTimeoutPreemptively
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.sql.Connection
import java.time.Duration
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class SqliteConnectionTest {

    @TempDir
    lateinit var folder: File

    private lateinit var provider: HikariDatabaseProvider

    @BeforeEach
    fun setUp() {
        provider = HikariDatabaseProvider(DatabaseConfig(), folder)
    }

    @AfterEach
    fun tearDown() = provider.close()

    private fun Connection.execute(sql: String) = createStatement().use { it.execute(sql) }

    private fun Connection.text(sql: String): String = createStatement().use { statement ->
        statement.executeQuery(sql).use { it.next(); it.getString(1) }
    }

    private fun createCounter() = provider.getConnection().use {
        it.execute("CREATE TABLE counter (value INTEGER)")
        it.execute("INSERT INTO counter VALUES (0)")
    }

    @Test
    fun `every pooled connection has the settings`() {
        provider.checkpoint()
        val connections = mutableListOf<Connection>()
        try {
            repeat(SqliteDialect.poolSize) { connections += provider.getConnection() }
            connections.forEach { connection ->
                assertEquals("wal", connection.text("PRAGMA journal_mode"))
                assertEquals("1", connection.text("PRAGMA foreign_keys"))
                assertEquals("10000", connection.text("PRAGMA busy_timeout"))
                assertEquals("2", connection.text("PRAGMA synchronous"))
            }
        } finally {
            connections.forEach { it.close() }
        }
    }

    @Test
    fun `transactions that read and then write all succeed`() {
        createCounter()
        val threads = Executors.newFixedThreadPool(THREADS)
        try {
            val results = List(THREADS) {
                threads.submit(Callable { repeat(TRANSACTIONS) { increment() } })
            }
            results.forEach { it.get(60, TimeUnit.SECONDS) }
        } finally {
            threads.shutdownNow()
        }
        assertEquals("${THREADS * TRANSACTIONS}", provider.getConnection().use { it.text("SELECT value FROM counter") })
    }

    private fun increment() = provider.getConnection().use { connection ->
        connection.autoCommit = false
        val value = connection.text("SELECT value FROM counter").toInt()
        connection.execute("UPDATE counter SET value = ${value + 1}")
        connection.commit()
    }

    @Test
    fun `a read does not wait for another open read or write`() {
        createCounter()
        provider.getConnection().use { reader ->
            reader.createStatement().use { statement ->
                statement.executeQuery("SELECT value FROM counter").use { open ->
                    open.next()
                    assertTimeoutPreemptively(Duration.ofSeconds(5)) {
                        provider.getConnection().use { writer ->
                            writer.autoCommit = false
                            writer.execute("UPDATE counter SET value = 1")
                            provider.getConnection().use { assertEquals("0", it.text("SELECT value FROM counter")) }
                            writer.rollback()
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `a connection can be opened while holding another`() {
        provider.getConnection().use {
            assertTimeoutPreemptively(Duration.ofSeconds(5)) {
                provider.getConnection().use { inner -> assertEquals("1", inner.text("SELECT 1")) }
            }
        }
    }

    private companion object {
        const val THREADS = 8
        const val TRANSACTIONS = 50
    }
}
