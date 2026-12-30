package com.novaco.luxapi.database.migration

import com.novaco.luxapi.database.config.DatabaseConfig
import com.novaco.luxapi.database.service.DatabaseService
import com.novaco.luxapi.database.service.impl.HikariDatabaseProvider
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.sql.Connection
import java.sql.SQLException
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

open class MigrationRunnerTest {

    protected open val databaseType = "SQLITE"

    protected lateinit var service: DatabaseService
    private lateinit var folder: File

    @BeforeEach
    fun setUp(@TempDir tempDir: File) {
        MigrationRunner.reset()
        folder = tempDir
        service = openService()
    }

    private fun openService() = HikariDatabaseProvider(DatabaseConfig().apply {
        type = databaseType
        databaseName = "migration_runner_test"
    }, folder)

    @AfterEach
    fun tearDown() {
        MigrationRunner.reset()
        service.close()
    }

    @Test
    fun `test applies pending migrations in version order`() {
        val applied = mutableListOf<Int>()

        MigrationRunner.register(
            "economy",
            Migration(2, "second") { applied.add(2) },
            Migration(1, "first") { applied.add(1) }
        )

        MigrationRunner.applyPending(service)

        assertEquals(listOf(1, 2), applied)
    }

    @Test
    fun `test does not reapply already applied migrations`() {
        var runCount = 0

        MigrationRunner.register("economy", Migration(1, "create table") { runCount++ })

        MigrationRunner.applyPending(service)
        MigrationRunner.applyPending(service)

        assertEquals(1, runCount)
    }

    @Test
    fun `test modules with overlapping version numbers do not collide`() {
        val economyApplied = mutableListOf<Int>()
        val attributeApplied = mutableListOf<Int>()

        MigrationRunner.register("economy", Migration(1, "economy v1") { economyApplied.add(1) })
        MigrationRunner.register("attribute", Migration(1, "attribute v1") { attributeApplied.add(1) })

        MigrationRunner.applyPending(service)

        assertEquals(listOf(1), economyApplied)
        assertEquals(listOf(1), attributeApplied)
    }

    @Test
    open fun `test failed migration rolls back and aborts`() {
        MigrationRunner.register(
            "economy",
            Migration(1, "broken") { conn ->
                conn.createStatement().use { it.execute("CREATE TABLE t (id INTEGER PRIMARY KEY)") }
                throw SQLException("simulated failure")
            }
        )

        assertThrows(SQLException::class.java) {
            MigrationRunner.applyPending(service)
        }

        service.getConnection().use { connection ->
            connection.createStatement().use { statement ->
                val resultSet = statement.executeQuery(
                    "SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name='t'"
                )
                resultSet.next()
                assertEquals(0, resultSet.getInt(1), "Table creation must be rolled back on migration failure.")
            }
        }
    }

    @Test
    fun `test migration that throws a non SQL exception is rolled back`() {
        val failure = IllegalStateException("simulated failure")
        registerFailingInsert(failure)

        val thrown = assertThrows(IllegalStateException::class.java) { MigrationRunner.applyPending(service) }

        assertSame(failure, thrown)
        assertEquals(0, count("t"))
        assertEquals(1, count("schema_migrations"))
    }

    @Test
    fun `test failed rollback neither commits the migration nor hides its exception`() {
        val failure = SQLException("simulated failure")
        val rollbackFailure = SQLException("simulated rollback failure")
        registerFailingInsert(failure)
        val brokenRollback = object : DatabaseService by service {
            override fun getConnection(): Connection {
                val connection = service.getConnection()
                return object : Connection by connection {
                    override fun rollback() = throw rollbackFailure
                }
            }
        }

        val thrown = assertThrows(SQLException::class.java) { MigrationRunner.applyPending(brokenRollback) }

        assertSame(failure, thrown)
        assertEquals(listOf(rollbackFailure), thrown.suppressed.toList())
        assertEquals(0, count("t"))
    }

    @Test
    fun `registering again replaces the step`() {
        val applied = mutableListOf<String>()
        MigrationRunner.register("economy", Migration(1, "create table") { applied += "old" })
        MigrationRunner.register("economy", Migration(1, "create table") { applied += "new" })

        MigrationRunner.applyPending(service)

        assertEquals(listOf("new"), applied)
    }

    @Test
    fun `a version with another description is refused`() {
        val applied = mutableListOf<String>()
        MigrationRunner.register("economy", Migration(1, "a") { applied += "a" })

        val error = assertThrows(IllegalArgumentException::class.java) {
            MigrationRunner.register(
                "economy",
                Migration(2, "b") { applied += "b" },
                Migration(1, "c") { applied += "c" }
            )
        }
        MigrationRunner.applyPending(service)

        assertTrue(error.message!!.contains("economy") && error.message!!.contains("1"), error.message)
        assertEquals(listOf("a"), applied)
    }

    @Test
    fun `modules run in the order they were registered`() {
        val applied = mutableListOf<String>()
        MigrationRunner.register("zeta", Migration(1, "first") { applied += "zeta" })
        MigrationRunner.register("alpha", Migration(1, "first") { applied += "alpha" })
        MigrationRunner.register("zeta", Migration(1, "first") { applied += "zeta" })

        MigrationRunner.applyPending(service)

        assertEquals(listOf("zeta", "alpha"), applied)
    }

    @Test
    fun `modules can register at the same time`() {
        val applied = AtomicInteger()
        together(8) { thread ->
            repeat(100) { MigrationRunner.register("module-$thread-$it", Migration(1, "first") { applied.incrementAndGet() }) }
        }

        MigrationRunner.applyPending(service)

        assertEquals(800, applied.get())
        assertEquals(800, count("schema_migrations"))
    }

    @Test
    fun `two starts at the same time run each step once`() {
        val applied = AtomicInteger()
        MigrationRunner.register("economy", Migration(1, "slow") {
            applied.incrementAndGet()
            Thread.sleep(100)
        })

        together(2) { MigrationRunner.applyPending(service) }

        assertEquals(1, applied.get())
    }

    @Test
    fun `a migration can register another one`() {
        MigrationRunner.register("economy", Migration(1, "first") {
            MigrationRunner.register("late", Migration(1, "first") {})
        })
        MigrationRunner.register("shop", Migration(1, "first") {})

        MigrationRunner.applyPending(service)
        assertEquals(2, count("schema_migrations"))

        MigrationRunner.applyPending(service)
        assertEquals(3, count("schema_migrations"))
    }

    @Test
    fun `a fixed migration continues after a restart`() {
        val applied = mutableListOf<Int>()
        val create = Migration(1, "table") { conn ->
            applied += 1
            conn.createStatement().use { it.execute("CREATE TABLE t (id INTEGER)") }
        }
        MigrationRunner.register("economy", create, Migration(2, "broken") { throw SQLException("simulated failure") })
        assertThrows(SQLException::class.java) { MigrationRunner.applyPending(service) }

        service.close()
        MigrationRunner.reset()
        service = openService()
        MigrationRunner.register("economy", create, Migration(2, "fixed") { applied += 2 })
        MigrationRunner.applyPending(service)

        assertEquals(listOf(1, 2), applied)
    }

    /**
     * Runs [work] on several threads that start at the same moment, and passes on what they throw.
     */
    private fun together(threads: Int, work: (Int) -> Unit) {
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(threads)
        try {
            val results = List(threads) { thread ->
                pool.submit(Callable {
                    start.await()
                    work(thread)
                })
            }
            start.countDown()
            results.forEach { it.get(30, TimeUnit.SECONDS) }
        } finally {
            pool.shutdownNow()
        }
    }

    private fun registerFailingInsert(failure: Exception) {
        MigrationRunner.register(
            "economy",
            Migration(1, "table") { conn -> conn.createStatement().use { it.execute("CREATE TABLE t (id INTEGER)") } },
            Migration(2, "broken") { conn ->
                conn.createStatement().use { it.execute("INSERT INTO t VALUES (1)") }
                throw failure
            }
        )
    }

    protected fun count(table: String): Int = service.getConnection().use { connection ->
        connection.createStatement().executeQuery("SELECT COUNT(*) FROM $table").use { it.next(); it.getInt(1) }
    }
}

/**
 * Runs the migration tests on an H2 file.
 */
class MigrationRunnerH2Test : MigrationRunnerTest() {
    override val databaseType = "H2"

    /**
     * H2 keeps tables created by a failed migration, as MySQL does, but undoes changed rows.
     */
    @Test
    override fun `test failed migration rolls back and aborts`() {
        MigrationRunner.register(
            "economy",
            Migration(1, "table") { conn -> conn.createStatement().use { it.execute("CREATE TABLE t (id INTEGER)") } },
            Migration(2, "broken") { conn ->
                conn.createStatement().use { it.execute("INSERT INTO t VALUES (1)") }
                throw SQLException("simulated failure")
            }
        )

        assertThrows(SQLException::class.java) { MigrationRunner.applyPending(service) }

        assertEquals(0, count("t"))
        assertEquals(1, count("schema_migrations"))
    }
}
