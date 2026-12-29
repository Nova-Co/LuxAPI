package com.novaco.luxapi.database.service

import com.novaco.luxapi.database.DatabaseTasks
import org.slf4j.LoggerFactory
import java.sql.ResultSet
import java.util.concurrent.CompletableFuture

/**
 * Fluent, immutable builder for SELECT queries against a [DatabaseService].
 * Each mutator (`bind`, `map`) returns a new instance; the receiver is left untouched.
 */
class QueryBuilder<T> internal constructor(
    private val service: DatabaseService,
    private val sql: String,
    private val params: Array<out Any?> = emptyArray(),
    private val mapper: ((ResultSet) -> T)? = null,
    private val strict: Boolean = false
) {

    private val logger = LoggerFactory.getLogger(QueryBuilder::class.java)

    fun bind(vararg params: Any?): QueryBuilder<T> =
        QueryBuilder(service, sql, params, mapper, strict)

    fun <R> map(mapper: (ResultSet) -> R): QueryBuilder<R> =
        QueryBuilder(service, sql, params, mapper, strict)

    fun execute(): List<T> {
        val currentMapper = mapper
            ?: throw IllegalStateException("QueryBuilder requires map() to be called before execute()")

        return service.runStatement(sql, params, strict, logger, "query", emptyList()) { statement ->
            statement.executeQuery().use { resultSet ->
                val results = mutableListOf<T>()

                while (resultSet.next()) {
                    results.add(currentMapper(resultSet))
                }

                results
            }
        }
    }

    fun executeOne(): T? = execute().firstOrNull()

    /**
     * Runs [execute] on a database thread. The future always completes, exceptionally if it throws.
     */
    fun executeAsync(): CompletableFuture<List<T>> = DatabaseTasks.async { execute() }

    fun executeOneAsync(): CompletableFuture<T?> =
        executeAsync().thenApply { it.firstOrNull() }
}
