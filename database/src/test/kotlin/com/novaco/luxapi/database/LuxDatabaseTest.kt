package com.novaco.luxapi.database

import com.novaco.luxapi.commons.data.DataStore
import com.novaco.luxapi.commons.event.EventBus
import com.novaco.luxapi.commons.event.server.ServerStopEvent
import com.novaco.luxapi.commons.service.ServiceManager
import com.novaco.luxapi.database.config.DatabaseConfig
import com.novaco.luxapi.database.migration.Migration
import com.novaco.luxapi.database.migration.MigrationRunner
import com.novaco.luxapi.database.service.DatabaseService
import com.novaco.luxapi.database.service.impl.HikariDatabaseProvider
import com.novaco.luxapi.database.store.SqlDataStore
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTimeout
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.time.Duration
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class LuxDatabaseTest {

    @AfterEach
    fun tearDown() {
        LuxDatabase.shutdown()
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

    private fun store() = ServiceManager.get(DataStore::class.java)!!

    @Test
    fun `the database file alone has all data after a server stop`(@TempDir folder: File, @TempDir backup: File) {
        LuxDatabase.init(DatabaseConfig(), folder)
        store().save("a", "key", "1").join()

        EventBus.fire(ServerStopEvent())
        File(folder, "lux_data.db").copyTo(File(backup, "lux_data.db"))

        val copy = HikariDatabaseProvider(DatabaseConfig(), backup)
        try {
            assertEquals("1", SqlDataStore(copy).load("a", "key").join())
        } finally {
            copy.close()
        }
    }

    @Test
    fun `slow queries do not hold up saving and loading`(@TempDir folder: File) {
        LuxDatabase.init(DatabaseConfig(), folder)
        val service = ServiceManager.get(DatabaseService::class.java)!!
        val end = CountDownLatch(1)
        val started = CountDownLatch(4)
        try {
            repeat(4) {
                service.executeAsync {
                    started.countDown()
                    end.await()
                }
            }
            assertTrue(started.await(5, TimeUnit.SECONDS))

            store().save("a", "key", "1").get(5, TimeUnit.SECONDS)
            assertEquals("1", store().load("a", "key").get(5, TimeUnit.SECONDS))
        } finally {
            end.countDown()
        }
    }

    @Test
    fun `a read left open does not hold up the server stop`(@TempDir folder: File) {
        LuxDatabase.init(DatabaseConfig(), folder)
        store().save("a", "key", "1").join()
        ServiceManager.get(DatabaseService::class.java)!!.getConnection().use { reader ->
            val open = reader.createStatement().executeQuery("SELECT data FROM luxapi_data")
            assertTrue(open.next())
            store().save("a", "key", "2").join()

            assertTimeout(Duration.ofSeconds(5)) { EventBus.fire(ServerStopEvent()) }
        }

        LuxDatabase.shutdown()
        LuxDatabase.init(DatabaseConfig(), folder)
        assertEquals("2", store().load("a", "key").join())
    }
}
