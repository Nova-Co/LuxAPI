package com.novaco.luxapi.database.dialect

import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * The databases that `type` in `database.yml` can name.
 */
object DatabaseDialects {

    private val dialects = ConcurrentHashMap<String, DatabaseDialect>()

    init {
        register(SqliteDialect)
        register(H2Dialect)
        register(MySqlDialect)
        register(MariaDbDialect)
    }

    /**
     * Adds [dialect], replacing the one with the same [DatabaseDialect.type].
     */
    fun register(dialect: DatabaseDialect) {
        dialects[dialect.type.uppercase(Locale.ROOT)] = dialect
    }

    /**
     * Finds the dialect for [type], in any letter case.
     *
     * @return The dialect, or null if none is registered.
     */
    fun find(type: String): DatabaseDialect? = dialects[type.uppercase(Locale.ROOT)]

    /**
     * Lists the types that are registered, in upper case.
     */
    fun types(): List<String> = dialects.keys.sorted()
}
