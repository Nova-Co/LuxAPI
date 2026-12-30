package com.novaco.luxapi.database.service

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import java.io.File
import java.sql.Connection
import java.util.concurrent.CompletableFuture

/**
 * A consumer's own pool whose connections have auto-commit off.
 */
class ManualCommitService(type: String, folder: File) : DatabaseService, AutoCloseable {

    private val pool = HikariDataSource(HikariConfig().apply {
        jdbcUrl = when (type) {
            "H2" -> "jdbc:h2:file:${File(folder, "manual").absolutePath};MODE=MySQL"
            else -> "jdbc:sqlite:${File(folder, "manual.db").absolutePath}"
        }
        isAutoCommit = false
        maximumPoolSize = 1
    })

    override fun getConnection(): Connection = pool.connection

    override fun executeAsync(query: (Connection) -> Unit): CompletableFuture<Void> =
        CompletableFuture.runAsync { getConnection().use(query) }

    override fun close() = pool.close()
}
