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

    /**
     * Sets the values for the `?` placeholders, in order, replacing earlier ones.
     *
     * Accepts texts, numbers of type Int, Long, Double or Float, booleans, `UUID` (stored as text) and `Instant`.
     * Write [SqlNull] instead of null. Any other value makes the query throw `IllegalArgumentException`.
     */
    fun bind(vararg params: Any?): QueryBuilder<T> =
        QueryBuilder(service, sql, params, mapper, strict)

    /**
     * Sets how a row becomes an object. Read the current row in [mapper], but do not call `next()`.
     */
    fun <R> map(mapper: (ResultSet) -> R): QueryBuilder<R> =
        QueryBuilder(service, sql, params, mapper, strict)

    /**
     * Runs the query on the current thread and returns all rows. If the database reports an error, it is
     * logged and the list is empty.
     *
     * @throws IllegalStateException If [map] was not called.
     */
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

    /**
     * Runs [execute] and returns the first row, or null if there is none. All rows are still read, so add
     * `LIMIT 1` to a query that finds many.
     */
    fun executeOne(): T? = execute().firstOrNull()

    /**
     * Runs [execute] on a database thread. The future always completes, exceptionally if it throws.
     */
    fun executeAsync(): CompletableFuture<List<T>> = DatabaseTasks.async { execute() }

    /**
     * Runs [executeOne] on a database thread. The future always completes, exceptionally if it throws.
     */
    fun executeOneAsync(): CompletableFuture<T?> =
        executeAsync().thenApply { it.firstOrNull() }
}
