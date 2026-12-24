package com.novaco.luxapi.database.attribute

import com.novaco.luxapi.database.LuxDatabase
import com.novaco.luxapi.database.store.RedisTestServer
import org.junit.jupiter.api.AfterEach

/**
 * Runs the attribute tests on a real Redis server.
 */
class AttributesRedisTest : AttributesTest() {

    private val server = RedisTestServer()

    override fun start() = LuxDatabase.useRedis(server.config)
    override fun breakStorage() = server.cut()
    override fun repairStorage() = server.restore()
    override fun rows(): Int =
        server.client.keys("${server.config.keyPrefix}:*").sumOf { server.client.hlen(it) }.toInt()

    @AfterEach
    fun closeServer() = server.close()
}
