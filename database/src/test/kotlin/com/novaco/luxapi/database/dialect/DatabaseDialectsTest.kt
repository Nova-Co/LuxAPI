package com.novaco.luxapi.database.dialect

import com.novaco.luxapi.database.config.DatabaseConfig
import com.novaco.luxapi.database.service.impl.HikariDatabaseProvider
import com.novaco.luxapi.database.store.SqlDataStore
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class DatabaseDialectsTest {

    /**
     * H2 without MySQL syntax, as a consumer would add another database.
     */
    private object PlainH2 : DatabaseDialect("Plain", "org.h2.Driver", "com.h2database:h2") {
        override val isLocalFile = true
        override val poolSize = 1
        override val createDataTable = super.createDataTable.replace("LONGTEXT", "CLOB")
        override val saveData = "MERGE INTO luxapi_data (namespace, data_key, data, updated_at) VALUES (?, ?, ?, ?)"
        override fun url(config: DatabaseConfig, dataFolder: File) = "jdbc:h2:file:${File(dataFolder, "plain").absolutePath}"
    }

    private object NoDriver : DatabaseDialect("NODRIVER", "com.example.Missing", "com.example:missing") {
        override fun url(config: DatabaseConfig, dataFolder: File) = "jdbc:missing:"
    }

    @TempDir
    lateinit var folder: File

    private val opened = mutableListOf<HikariDatabaseProvider>()

    @AfterEach
    fun tearDown() = opened.forEach { it.close() }

    private fun provider(name: String) =
        HikariDatabaseProvider(DatabaseConfig().apply { type = name }, folder).also(opened::add)

    @Test
    fun `unknown type is an error that lists the supported ones`() {
        val error = assertThrows(IllegalArgumentException::class.java) { provider("ORACLE") }
        assertTrue(error.message!!.contains("ORACLE"))
        listOf("H2", "MARIADB", "MYSQL", "SQLITE").forEach { assertTrue(error.message!!.contains(it)) }
    }

    @Test
    fun `missing driver names the dependency`() {
        DatabaseDialects.register(NoDriver)
        val error = assertThrows(IllegalStateException::class.java) { provider("nodriver") }
        assertTrue(error.message!!.contains("com.example:missing"))
    }

    @Test
    fun `only MySQL asks for an encrypted connection`() {
        val config = DatabaseConfig()
        assertEquals(
            "jdbc:mysql://127.0.0.1:3306/lux_data?sslMode=PREFERRED&autoReconnect=true",
            DatabaseDialects.find("MYSQL")!!.url(config, folder)
        )
        assertEquals(
            "jdbc:mariadb://127.0.0.1:3306/lux_data?useSSL=false&autoReconnect=true",
            DatabaseDialects.find("MARIADB")!!.url(config, folder)
        )
    }

    @Test
    fun `registered dialect stores data with its own SQL`() {
        DatabaseDialects.register(PlainH2)
        val store = SqlDataStore(provider("plain"))
        store.save("a", "key", "1").join()
        store.save("a", "key", "2").join()
        assertEquals("2", store.load("a", "key").join())
        assertTrue(File(folder, "plain.mv.db").exists())
    }

    @Test
    fun `H2 keeps a save when the process is killed right after it`() {
        assertSurvivesKill("H2")
        assertFalse(File(folder, "lux_data.trace.db").exists())
    }

    @Test
    fun `SQLite keeps a save when the process is killed right after it`() = assertSurvivesKill("SQLITE")

    private fun assertSurvivesKill(type: String) {
        val process = ProcessBuilder(
            ProcessHandle.current().info().command().get(),
            "-cp", System.getProperty("java.class.path"), SaveAndDie::class.java.name, folder.absolutePath, type
        ).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        assertEquals(SaveAndDie.EXIT_CODE, process.waitFor(), output)

        assertEquals("${SaveAndDie.SAVES - 1}", SqlDataStore(provider(type)).load("a", "key").join())
    }

    /**
     * Saves to a local database and ends the process without any cleanup.
     */
    object SaveAndDie {
        const val SAVES = 200
        const val EXIT_CODE = 9

        @JvmStatic
        fun main(args: Array<String>) {
            val config = DatabaseConfig().apply { type = args[1] }
            val store = SqlDataStore(HikariDatabaseProvider(config, File(args[0])))
            repeat(SAVES) { store.save("a", "key", "$it").join() }
            Runtime.getRuntime().halt(EXIT_CODE)
        }
    }
}
