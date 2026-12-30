package com.novaco.luxapi.database.service

import org.slf4j.Logger
import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.SQLException

/**
 * Prepares [sql], binds [params] and runs [action], then closes the statement and its connection.
 * Changes are committed even if the connection has auto-commit off.
 * An [SQLException] is thrown if [strict]; otherwise it is logged and [fallback] is returned.
 *
 * @param kind The word for this statement in the log, such as "query".
 */
internal fun <R> DatabaseService.runStatement(
    sql: String,
    params: Array<out Any?>,
    strict: Boolean,
    logger: Logger,
    kind: String,
    fallback: R,
    prepare: (Connection) -> PreparedStatement = { it.prepareStatement(sql) },
    action: (PreparedStatement) -> R
): R = try {
    getConnection().use { connection ->
        prepare(connection).use { statement ->
            SqlBinder.bindAll(statement, params)
            action(statement)
        }.also { connection.commitChanges() }
    }
} catch (e: SQLException) {
    if (strict) throw e
    logger.error("Error executing SQL {} ({})", kind, sql, e)
    fallback
}

/**
 * Commits what this connection changed. Does nothing if auto-commit is on, which already did it.
 */
internal fun Connection.commitChanges() {
    if (!autoCommit) commit()
}
