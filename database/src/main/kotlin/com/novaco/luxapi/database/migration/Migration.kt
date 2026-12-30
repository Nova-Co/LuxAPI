package com.novaco.luxapi.database.migration

import java.sql.Connection

/**
 * A single ordered schema change within one module's migration sequence.
 *
 * @param version Ascending, unique within its module's registered migrations.
 * @param apply Runs inside a transaction; throwing any exception rolls back that migration and
 *   aborts startup. H2, MySQL and MariaDB cannot undo table changes such as `CREATE TABLE`, so put
 *   each one in its own migration there.
 *   SQLite foreign keys are off while it runs, so a table can be dropped and rebuilt. `ON DELETE CASCADE`
 *   does nothing then, so delete child rows yourself. A migration that leaves broken references fails.
 */
data class Migration(
    val version: Int,
    val description: String,
    val apply: (Connection) -> Unit
)
