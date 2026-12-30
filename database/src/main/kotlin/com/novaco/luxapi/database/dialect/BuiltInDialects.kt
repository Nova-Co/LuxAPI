package com.novaco.luxapi.database.dialect

import com.novaco.luxapi.database.config.DatabaseConfig
import java.io.File

/**
 * SQLite in a local file. Reads run at the same time, and writes wait for each other. Transactions
 * take the write lock when they begin, because one that reads first and writes later can fail. There is
 * a connection for every database thread, so slow queries do not hold up player data.
 */
internal object SqliteDialect : DatabaseDialect("SQLITE", "org.sqlite.JDBC", "org.xerial:sqlite-jdbc") {
    override val isLocalFile = true
    override val poolSize = 8
    override val driverProperties = mapOf(
        "journal_mode" to "WAL",
        "transaction_mode" to "IMMEDIATE",
        "foreign_keys" to "true",
        "busy_timeout" to "10000"
    )

    override fun url(config: DatabaseConfig, dataFolder: File) =
        "jdbc:sqlite:${File(dataFolder, "${config.databaseName}.db").absolutePath}"
}

/**
 * H2 in a local file. It accepts MySQL syntax such as `REPLACE INTO`, writes every commit to disk
 * at once, and stays open while the server saves during shutdown.
 */
internal object H2Dialect : DatabaseDialect("H2", "org.h2.Driver", "com.h2database:h2") {
    private const val OPTIONS = "MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;" +
        "DB_CLOSE_ON_EXIT=FALSE;WRITE_DELAY=0"

    override val isLocalFile = true
    override val saveData =
        "MERGE INTO luxapi_data (namespace, data_key, data, updated_at) KEY (namespace, data_key) VALUES (?, ?, ?, ?)"

    override fun url(config: DatabaseConfig, dataFolder: File) =
        "jdbc:h2:file:${File(dataFolder, config.databaseName).absolutePath};$OPTIONS"
}

/**
 * What MySQL and MariaDB have in common.
 */
internal abstract class MySqlFamilyDialect(
    type: String,
    driver: String,
    dependency: String,
    private val protocol: String,
    private val encryption: String
) : DatabaseDialect(type, driver, dependency) {
    override val driverProperties = mapOf(
        "cachePrepStmts" to "true",
        "prepStmtCacheSize" to "250",
        "prepStmtCacheSqlLimit" to "2048"
    )
    override val createDataTable = super.createDataTable + " DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_bin"

    override fun url(config: DatabaseConfig, dataFolder: File) =
        "jdbc:$protocol://${config.host}:${config.port}/${config.databaseName}?$encryption&autoReconnect=true"
}

/**
 * A MySQL server. The connection is encrypted when the server supports it, which the default login of
 * MySQL 8 needs. The certificate is not checked.
 */
internal object MySqlDialect :
    MySqlFamilyDialect("MYSQL", "com.mysql.cj.jdbc.Driver", "com.mysql:mysql-connector-j", "mysql", "sslMode=PREFERRED")

/**
 * A MariaDB server.
 */
internal object MariaDbDialect :
    MySqlFamilyDialect("MARIADB", "org.mariadb.jdbc.Driver", "org.mariadb.jdbc:mariadb-java-client", "mariadb", "useSSL=false")
