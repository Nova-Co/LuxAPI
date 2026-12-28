package com.novaco.luxapi.database.service

import com.novaco.luxapi.database.DatabaseTasks
import org.slf4j.LoggerFactory
import java.sql.SQLException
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

    fun execute(): Int {
        return try {
            service.getConnection().use { connection ->
                connection.prepareStatement(sql).use { statement ->
                    SqlBinder.bindAll(statement, params)
                    statement.executeUpdate()
                }
            }
        } catch (e: SQLException) {
            if (strict) throw e
            logger.error("Error executing SQL update ({})", sql, e)
            -1
        }
    }

    fun executeInsert(): Long? {
        return try {
            service.getConnection().use { connection ->
                connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS).use { statement ->
                    SqlBinder.bindAll(statement, params)
                    statement.executeUpdate()

                    statement.generatedKeys.use { keys ->
                        if (keys.next()) keys.getLong(1) else null
                    }
                }
            }
        } catch (e: SQLException) {
            if (strict) throw e
            logger.error("Error executing SQL insert ({})", sql, e)
            null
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
