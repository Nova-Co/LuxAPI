package com.novaco.luxapi.database.store

import com.novaco.luxapi.database.config.RedisConfig
import org.junit.jupiter.api.Assumptions.assumeTrue
import redis.clients.jedis.RedisClient
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread

/**
 * The Redis server named by the environment variable `LUXAPI_TEST_REDIS` (`host:port`), reached
 * through a relay that can be cut. Tests that create it are skipped when the variable is not set.
 */
class RedisTestServer : AutoCloseable {

    private val address = System.getenv("LUXAPI_TEST_REDIS").orEmpty().also {
        assumeTrue(it.isNotEmpty(), "LUXAPI_TEST_REDIS is not set")
    }
    private val host = address.substringBeforeLast(':')
    private val port = address.substringAfterLast(':').toInt()
    private val relay = ServerSocket(0, 50, InetAddress.getLoopbackAddress())
    private val sockets: MutableSet<Socket> = ConcurrentHashMap.newKeySet()

    @Volatile
    private var isCut = false

    /**
     * Settings that go through the relay, with a prefix no other test uses.
     */
    val config = RedisConfig().also {
        it.port = relay.localPort
        it.keyPrefix = "luxapi-test-${UUID.randomUUID()}"
    }

    /**
     * A direct connection that is never cut.
     */
    val client: RedisClient = RedisClient.create(host, port)

    init {
        thread(isDaemon = true) {
            while (!relay.isClosed) {
                try {
                    accept(relay.accept())
                } catch (_: IOException) {
                    continue
                }
            }
        }
    }

    /**
     * Drops all connections and refuses new ones.
     */
    fun cut() {
        isCut = true
        sockets.forEach(Socket::close)
    }

    /**
     * Lets connections through again.
     */
    fun restore() {
        isCut = false
    }

    override fun close() {
        client.keys("${config.keyPrefix}:*").forEach(client::del)
        client.close()
        relay.close()
        cut()
    }

    private fun accept(incoming: Socket) {
        if (isCut) return incoming.close()
        val outgoing = Socket(host, port)
        sockets += incoming
        sockets += outgoing
        copy(incoming, outgoing)
        copy(outgoing, incoming)
    }

    private fun copy(from: Socket, to: Socket) = thread(isDaemon = true) {
        try {
            from.use { source -> to.use { source.getInputStream().copyTo(it.getOutputStream()) } }
        } catch (_: IOException) {
        } finally {
            sockets -= from
            sockets -= to
        }
    }
}
