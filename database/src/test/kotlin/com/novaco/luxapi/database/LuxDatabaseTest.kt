package com.novaco.luxapi.database

import com.novaco.luxapi.commons.service.ServiceManager
import com.novaco.luxapi.database.config.DatabaseConfig
import com.novaco.luxapi.database.migration.Migration
import com.novaco.luxapi.database.migration.MigrationRunner
import com.novaco.luxapi.database.service.DatabaseService
import com.novaco.luxapi.database.service.impl.HikariDatabaseProvider
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class LuxDatabaseTest {

    @AfterEach
    fun tearDown() {
        MigrationRunner.reset()
        ServiceManager.clear()
    }

    @Test
    fun `test database module initializes without exception`() {
        // Should securely register the manager to the EventBus without throwing errors
        assertDoesNotThrow {
            LuxDatabase.init()
        }
    }

    @Test
    fun `test init runs pending migrations when a DatabaseService is registered`(@TempDir tempDir: File) {
        val config = DatabaseConfig().apply {
            type = "SQLITE"
            databaseName = "lux_database_init_test"
        }
        val service = HikariDatabaseProvider(config, tempDir)
        ServiceManager.register(DatabaseService::class.java, service)

        var migrationRan = false
        MigrationRunner.register("test-module", Migration(1, "marker") { migrationRan = true })

        LuxDatabase.init()

        assertTrue(migrationRan, "LuxDatabase.init() must run pending migrations when a DatabaseService is registered.")

        service.close()
    }

    @Test
    fun `test shutdown waits for async work that has started`(@TempDir tempDir: File) {
        LuxDatabase.init(DatabaseConfig().apply { databaseName = "async_shutdown_test" }, tempDir)
        val service = ServiceManager.get(DatabaseService::class.java)!!
        val started = CountDownLatch(1)

        val future = service.executeAsync { connection ->
            started.countDown()
            Thread.sleep(300)
            connection.createStatement().use { it.execute("CREATE TABLE t (id INTEGER)") }
        }
        assertTrue(started.await(5, TimeUnit.SECONDS))
        LuxDatabase.shutdown()

        assertTrue(future.isDone, "shutdown() must not close the database while async work is running.")
        assertDoesNotThrow { future.join() }
    }
}
