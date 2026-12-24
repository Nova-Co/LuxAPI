package com.novaco.luxapi.database.dialect

import com.novaco.luxapi.database.config.DatabaseConfig
import java.io.File

/**
 * Tells LuxAPI how to connect to one kind of SQL database and how to store
 * [com.novaco.luxapi.database.attribute.Attributes] in it.
 *
 * SQLite, H2, MySQL and MariaDB are built in. For another database extend this class and pass it
 * to [DatabaseDialects.register] before calling [com.novaco.luxapi.database.LuxDatabase.init].
 *
 * @param type The value of `type` in `database.yml` that selects this dialect, in any letter case.
 *   Use the product name the driver reports, e.g. `"PostgreSQL"`, so the dialect is also found for
 *   a `DatabaseService` you registered yourself.
 * @param driver The class name of the JDBC driver.
 * @param dependency The dependency that contains the driver, named in the error when it is missing.
 */
abstract class DatabaseDialect(val type: String, val driver: String, val dependency: String) {

    /**
     * Whether the data is in a local file, so no username and password are used.
     */
    open val isLocalFile: Boolean = false

    /**
     * The most connections open at once.
     */
    open val poolSize: Int = 10

    /**
     * Extra settings passed to the driver.
     */
    open val driverProperties: Map<String, String> = emptyMap()

    /**
     * Creates the table `luxapi_data` unless it exists: `namespace` (128 characters), `data_key`
     * (191 characters), `data` (long text) and `updated_at` (64-bit number), with `namespace` and
     * `data_key` as the primary key. Keys that differ only in letter case must stay separate.
     */
    open val createDataTable: String =
        "CREATE TABLE IF NOT EXISTS luxapi_data (" +
            "namespace VARCHAR(128) NOT NULL, " +
            "data_key VARCHAR(191) NOT NULL, " +
            "data LONGTEXT NOT NULL, " +
            "updated_at BIGINT NOT NULL, " +
            "PRIMARY KEY (namespace, data_key))"

    /**
     * Inserts or replaces one row of `luxapi_data`. Its four `?` are `namespace`, `data_key`,
     * `data` and `updated_at`, in this order.
     */
    open val saveData: String =
        "REPLACE INTO luxapi_data (namespace, data_key, data, updated_at) VALUES (?, ?, ?, ?)"

    /**
     * Builds the JDBC URL.
     *
     * @param dataFolder The folder for local files. It exists if [isLocalFile] is true.
     */
    abstract fun url(config: DatabaseConfig, dataFolder: File): String
}
