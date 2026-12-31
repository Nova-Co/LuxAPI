package com.example.dailyreward

import com.novaco.luxapi.commons.service.ServiceManager
import com.novaco.luxapi.database.LuxDatabase
import com.novaco.luxapi.database.service.DatabaseService
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.sql.Connection
import java.util.concurrent.CompletableFuture

/**
 * Tests which database the mod uses.
 */
class DailyRewardModTest {

    @TempDir
    lateinit var folder: File

    /**
     * Closes the file, or the folder cannot be deleted on Windows.
     */
    @AfterEach
    fun closeDatabase() {
        LuxDatabase.shutdown()
        ServiceManager.clear()
    }

    /**
     * Every mod that uses LuxAPI opens the same file, whichever starts first.
     */
    @Test
    fun `the database is kept in the folder that all mods share`() {
        DailyRewardMod.openDatabase(folder)

        assertTrue(ServiceManager.has(DatabaseService::class.java))
        assertTrue(File(folder, "luxapi/lux_data.db").exists())
    }

    /**
     * Opening it again would close the database of the other mod.
     */
    @Test
    fun `a database that another mod opened is kept`() {
        val opened = OtherDatabase()
        ServiceManager.register(DatabaseService::class.java, opened)

        DailyRewardMod.openDatabase(folder)

        assertSame(opened, ServiceManager.get(DatabaseService::class.java))
        assertEquals(emptyList<String>(), folder.list()!!.toList())
    }

    private class OtherDatabase : DatabaseService {
        override fun getConnection(): Connection = error("not used")
        override fun executeAsync(query: (Connection) -> Unit): CompletableFuture<Void> = error("not used")
        override fun close() = Unit
    }
}
