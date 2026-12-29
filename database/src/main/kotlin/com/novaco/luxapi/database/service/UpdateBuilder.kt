package com.novaco.luxapi.database.service

import com.novaco.luxapi.database.DatabaseTasks
import org.slf4j.LoggerFactory
import java.sql.Statement
import java.util.concurrent.CompletableFuture

/**
 * Fluent, immutable builder for INSERT/UPDATE/DELETE statements against a [DatabaseService].
 */
class UpdateBuilder internal constructor(
    private val service: DatabaseService,
    private val sql: String,
    private val params: Array<out Any?> = emptyArray(),
    private val strict: Boolean = false
) {

    private val logger = LoggerFactory.getLogger(UpdateBuilder::class.java)

    fun bind(vararg params: Any?): UpdateBuilder =
        UpdateBuilder(service, sql, params, strict)

    fun execute(): Int =
        service.runStatement(sql, params, strict, logger, "update", -1) { it.executeUpdate() }

    fun executeInsert(): Long? =
        service.runStatement(
            sql, params, strict, logger, "insert", null,
            prepare = { it.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS) }
        ) { statement ->
            statement.executeUpdate()

            statement.generatedKeys.use { keys ->
                if (keys.next()) keys.getLong(1) else null
            }
        }

    /**
     * Runs [execute] on a database thread. The future always completes, exceptionally if it throws.
     */
    fun executeAsync(): CompletableFuture<Int> = DatabaseTasks.async { execute() }

    /**
     * Runs [executeInsert] on a database thread. The future always completes, exceptionally if it throws.
     */
    fun executeInsertAsync(): CompletableFuture<Long?> = DatabaseTasks.async { executeInsert() }
}
