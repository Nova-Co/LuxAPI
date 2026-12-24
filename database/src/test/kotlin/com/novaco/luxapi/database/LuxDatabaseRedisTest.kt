package com.novaco.luxapi.database

import com.novaco.luxapi.commons.data.DataStore
import com.novaco.luxapi.commons.event.EventBus
import com.novaco.luxapi.commons.service.ServiceManager
import com.novaco.luxapi.database.config.DatabaseConfig
import com.novaco.luxapi.database.config.RedisConfig
import com.novaco.luxapi.database.service.DatabaseService
import com.novaco.luxapi.database.store.RedisDataStore
import com.novaco.luxapi.database.store.RedisTestServer
import com.novaco.luxapi.database.store.SqlDataStore
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.net.ServerSocket

class LuxDatabaseRedisTest {

    @TempDir
    lateinit var folder: File

    @AfterEach
    fun tearDown() {
        LuxDatabase.shutdown()
        ServiceManager.clear()
        EventBus.clear()
    }

    private fun store() = ServiceManager.get(DataStore::class.java)

    @Test
    fun `unreachable Redis is an error and keeps the current store`() {
        LuxDatabase.init(DatabaseConfig(), folder)
        val before = store()
        val closedPort = ServerSocket(0).use { it.localPort }
        val error = assertThrows(IllegalStateException::class.java) {
            LuxDatabase.useRedis(RedisConfig().apply { port = closedPort })
        }
        assertTrue(error.message!!.contains("127.0.0.1:$closedPort"))
        assertSame(before, store())
    }

    @Test
    fun `Redis and SQL work together in either order`() {
        RedisTestServer().use { server ->
            LuxDatabase.init(DatabaseConfig(), folder)
            assertInstanceOf(SqlDataStore::class.java, store())
            LuxDatabase.useRedis(server.config)
            assertInstanceOf(RedisDataStore::class.java, store())
            LuxDatabase.shutdown()
            assertNull(store())

            LuxDatabase.useRedis(server.config)
            LuxDatabase.init(DatabaseConfig(), folder)
            assertInstanceOf(RedisDataStore::class.java, store())
            assertNotNull(ServiceManager.get(DatabaseService::class.java))
            store()!!.save("a:b", "key", "value").join()
            assertEquals("value", server.client.hget("${server.config.keyPrefix}:a:b", "key"))
        }
    }

    @Test
    fun `the first call after an outage works`() {
        RedisTestServer().use { server ->
            LuxDatabase.useRedis(server.config)
            store()!!.save("a", "key", "1").join()
            server.cut()
            assertThrows(RuntimeException::class.java) { store()!!.save("a", "key", "2").join() }
            server.restore()
            assertEquals("1", store()!!.load("a", "key").join())
        }
    }

    @Test
    fun `saves of one key keep their order`() {
        RedisTestServer().use { server ->
            LuxDatabase.useRedis(server.config)
            repeat(500) { store()!!.save("a", "key", "$it") }
            assertEquals("499", store()!!.load("a", "key").join())
        }
    }
}
