package com.novaco.luxapi.database.store

import com.novaco.luxapi.commons.data.DataStore
import com.novaco.luxapi.database.DatabaseTasks
import com.novaco.luxapi.database.config.RedisConfig
import redis.clients.jedis.ConnectionPoolConfig
import redis.clients.jedis.DefaultJedisClientConfig
import redis.clients.jedis.RedisClient
import redis.clients.jedis.SslOptions
import redis.clients.jedis.SslVerifyMode
import redis.clients.jedis.exceptions.JedisException
import java.util.concurrent.CompletableFuture

/**
 * A [DataStore] that keeps each namespace in one Redis hash, `<keyPrefix>:<namespace>`, with the
 * key as the field. Connects when created, and reconnects by itself later.
 */
internal class RedisDataStore(private val config: RedisConfig) : DataStore, AutoCloseable {

    private val client: RedisClient = RedisClient.builder()
        .hostAndPort(config.host, config.port)
        .clientConfig(
            DefaultJedisClientConfig.builder()
                .user(config.username.ifEmpty { null })
                .password(config.password.ifEmpty { null })
                .database(config.database)
                .sslOptions(if (config.ssl) SslOptions.builder().sslVerifyMode(SslVerifyMode.FULL).build() else null)
                .build()
        )
        .poolConfig(ConnectionPoolConfig().apply { testOnBorrow = true })
        .build()

    init {
        try {
            client.ping()
        } catch (e: JedisException) {
            client.close()
            throw IllegalStateException("Could not connect to Redis at ${config.host}:${config.port}", e)
        }
    }

    override fun load(namespace: String, key: String): CompletableFuture<String?> =
        DatabaseTasks.inOrder("$namespace/$key") { client.hget(hash(namespace), key) }

    override fun save(namespace: String, key: String, data: String): CompletableFuture<Void> =
        DatabaseTasks.inOrder("$namespace/$key") { client.hset(hash(namespace), key, data) }.thenRun {}

    override fun close() = client.close()

    private fun hash(namespace: String) = "${config.keyPrefix}:$namespace"
}
