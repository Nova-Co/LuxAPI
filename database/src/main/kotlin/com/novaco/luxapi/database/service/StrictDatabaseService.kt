package com.novaco.luxapi.database.service

/**
 * Wraps a [DatabaseService] so that failed queries and updates throw instead of returning an empty
 * result, which callers could mistake for "no data yet".
 */
internal class StrictDatabaseService(private val service: DatabaseService) : DatabaseService by service {

    override fun query(sql: String): QueryBuilder<Nothing> = QueryBuilder(service, sql, strict = true)

    override fun update(sql: String): UpdateBuilder = UpdateBuilder(service, sql, strict = true)
}
